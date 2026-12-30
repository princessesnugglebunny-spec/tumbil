package com.tumbil.bridge

import com.tumbil.core.bridge.BridgeHost
import com.tumbil.core.bridge.BridgeMcpServer
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicInteger

/**
 * The loopback MCP server inside the patched host app.
 *
 * Tumbil's MCP client connects to `http://127.0.0.1:38571`. The server is
 * started once per process and only exposes tools with real handlers.
 */
object McpService {

    /** Loopback port for Messenger. */
    const val PORT = 38571

    /** Loopback port for the Facebook app, so both can serve at once. */
    const val KATANA_PORT = 38572

    @Volatile
    private var started = false

    /** Max simultaneous MCP connections (bounds local DoS). */
    private const val MAX_CONNECTIONS = 4

    /** Max request body size in bytes. */
    private const val MAX_BODY_BYTES = 64 * 1024

    private val connections = Semaphore(MAX_CONNECTIONS)
    private val executor = Executors.newFixedThreadPool(MAX_CONNECTIONS) { runnable ->
        Thread(runnable, "tumbil-bridge-conn-${AtomicInteger(0).incrementAndGet()}").apply { isDaemon = true }
    }

    /** Whether the notification hook is installed in this process. */
    @Volatile
    var hooksInstalled: Boolean = false

    /** Last thread opened in this process, from its ThreadKey. */
    @Volatile
    var lastThread: String = ""

    /** Whether the thread-view hooks are installed: none, ok or failed. */
    @Volatile
    var threadHook: String = "none"

    /** Field-length probe of the last Message built, for mapping. */
    @Volatile
    var lastMessage: String = "none"

    /** Starts the server for [host], once. */
    fun start(host: BridgeHost, version: () -> String = { "unknown" }) {
        if (started) return
        val handlers = when (host) {
            BridgeHost.ORCA -> mapOf(
                "orca.threads" to { NotificationBuffer.lines().joinToString("\n") },
                "orca.ack" to { "Acknowledged ${NotificationBuffer.ack()} event(s)." },
                "orca.diagnostics" to { report(host, version()) },
            )
            BridgeHost.KATANA -> mapOf(
                "katana.threads" to { NotificationBuffer.lines().joinToString("\n") },
                "katana.diagnostics" to { report(host, version()) },
            )
        }
        if (handlers.isEmpty()) return
        started = true
        NotificationBuffer.attach(context()?.filesDir)
        android.util.Log.i("TumbilBridge", "starting MCP for $host")
        val server = BridgeMcpServer(handlers)
        val port = if (host == BridgeHost.ORCA) PORT else KATANA_PORT
        Thread({ serve(server, port) }, "tumbil-bridge").start()
    }

    /** One line of host, module and hook state. */
    private fun report(host: BridgeHost, version: String): String {
        val name = when (host) {
            BridgeHost.ORCA -> "com.facebook.orca"
            BridgeHost.KATANA -> "com.facebook.katana"
        }
        val token = if (requiredToken() != null) "on" else "off"
        return "host=$name version=$version module=${BuildConfig.VERSION_NAME} " +
            "hooks=$hooksInstalled seen=${NotificationBuffer.seenCount()} " +
            "buffered=${NotificationBuffer.lines().size} " +
            "thread=${lastThread.ifEmpty { "none" }} threadHook=$threadHook " +
            "msg=$lastMessage token=$token"
    }

    /** The host application context, for private storage. */
    private fun context(): android.content.Context? = runCatching {
        Class.forName("android.app.ActivityThread")
            .getMethod("currentApplication")
            .invoke(null) as? android.content.Context
    }.getOrNull()

    /** Required bearer token, or null when token auth is not configured. */
    private fun requiredToken(): String? {
        val file = context()?.filesDir?.resolve("bridge_token.txt") ?: return null
        return runCatching { file.readText().trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    /** Accepts connections forever (until the process dies). */
    private fun serve(server: BridgeMcpServer, port: Int) {
        try {
            // The Android JVM opens dual-stack sockets even for an IPv4 address, and
            // an IPv4 connection to a ::ffff:127.0.0.1 bind never completes here. The
            // IPv6 wildcard accepts both families; non-loopback peers are dropped.
            ServerSocket(port, 4, InetAddress.getByName("::")).use { socket ->
                android.util.Log.i("TumbilBridge", "MCP listening on $port")
                while (true) {
                    val client = socket.accept()
                    if (!client.inetAddress.isLoopbackAddress) {
                        client.close()
                        continue
                    }
                    if (!connections.tryAcquire()) {
                        android.util.Log.w("TumbilBridge", "rejecting connection: limit reached")
                        client.close()
                        continue
                    }
                    android.util.Log.i("TumbilBridge", "connection from ${client.inetAddress}")
                    executor.execute {
                        try {
                            client.use { handle(it, server) }
                        } finally {
                            connections.release()
                        }
                    }
                }
            }
        } catch (error: Exception) {
            android.util.Log.w("TumbilBridge", "MCP server stopped", error)
        }
    }

    /** Reads one HTTP request, answers with the JSON-RPC reply. */
    private fun handle(client: Socket, server: BridgeMcpServer) {
        try {
            client.soTimeout = 10_000
            answer(client, server)
        } catch (error: Exception) {
            android.util.Log.w("TumbilBridge", "MCP request failed", error)
        }
    }

    /** Reads one request and writes the reply. */
    private fun answer(client: Socket, server: BridgeMcpServer) {
        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
        val requestLine = reader.readLine() ?: return
        android.util.Log.i("TumbilBridge", "request: ${requestLine.take(60)}")
        if (!requestLine.startsWith("POST")) return
        var length = 0
        var auth: String? = null
        while (true) {
            val header = reader.readLine() ?: break
            if (header.isEmpty()) break
            if (header.startsWith("Content-Length:", ignoreCase = true)) {
                length = header.substringAfter(':').trim().toIntOrNull() ?: 0
            }
            if (header.startsWith("Authorization:", ignoreCase = true)) {
                auth = header.substringAfter(':').trim()
            }
        }
        val expected = requiredToken()
        if (expected != null && auth != "Bearer $expected") {
            android.util.Log.w("TumbilBridge", "unauthorized bridge request")
            writeJson(client, """{"jsonrpc":"2.0","id":null,"error":{"code":401,"message":"Unauthorized: bridge token mismatch"}}""", 401)
            return
        }
        if (length <= 0 || length > MAX_BODY_BYTES) {
            android.util.Log.w("TumbilBridge", "rejecting request with length=$length")
            return
        }
        val chars = CharArray(length)
        var read = 0
        while (read < length) {
            val count = reader.read(chars, read, length - read)
            if (count < 0) break
            read += count
        }
        val body = String(chars, 0, read)
        val reply = server.handle(body) ?: "{}"
        android.util.Log.i("TumbilBridge", "replying with ${reply.length} chars")
        writeJson(client, reply, 200)
    }
    /** Writes a JSON HTTP response. */
    private fun writeJson(client: Socket, body: String, status: Int) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val reason = if (status == 401) "Unauthorized" else "OK"
        val writer = client.getOutputStream()
        writer.write(
            ("HTTP/1.1 $status $reason\r\nContent-Type: application/json\r\n" +
                "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.UTF_8),
        )
        writer.write(bytes)
        writer.flush()
    }
}
