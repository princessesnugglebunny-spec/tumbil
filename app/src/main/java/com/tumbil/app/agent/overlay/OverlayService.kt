package com.tumbil.app.agent.overlay

import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.R
import com.tumbil.app.TumbilApplication
import com.tumbil.app.agent.AgentEngine
import com.tumbil.app.agent.ConfirmChoice
import com.tumbil.app.agent.LlmClient
import com.tumbil.app.agent.voice.VoiceManager
import com.tumbil.core.agent.SessionTrust
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Floating assistant.
 *
 * A draggable-free bubble opens a small command panel. Commands are planned by
 * [AgentEngine] and every risky step shows a confirmation dialog first.
 */
class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var panelView: View? = null
    private var statusView: TextView? = null
    private var inputView: EditText? = null
    private var busy = false
    private var spokenCommand = false
    private val trust = SessionTrust()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val voice by lazy { VoiceManager(this) }
    private val container by lazy { (application as TumbilApplication).container }
    private val llm by lazy { LlmClient(container.agentSettings) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(NOTIFICATION_ID, notification())
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        panelView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        panelView = null
        voice.shutdown()
        scope.cancel()
        super.onDestroy()
    }

    /** Builds the ongoing notification. */
    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_LOW),
        )
        return Notification.Builder(this, CHANNEL)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(R.drawable.ic_stat_tumbil)
            .setOngoing(true)
            .build()
    }

    /** Adds the round bubble at the right edge. */
    private fun showBubble() {
        val size = dp(56)
        val bubble = TextView(this).apply {
            text = "T"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 20f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(BrandColors.Oxide.toArgb())
            }
            setOnClickListener { togglePanel() }
        }
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = dp(12)
            y = dp(200)
        }
        windowManager.addView(bubble, params)
        bubbleView = bubble
    }

    /** Opens or closes the command panel. */
    @Suppress("DEPRECATION") // ADJUST_RESIZE is still how an overlay EditText moves above the keyboard.
    private fun togglePanel() {
        panelView?.let {
            runCatching { windowManager.removeView(it) }
            panelView = null
            statusView = null
            inputView = null
            return
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BrandColors.Paper.toArgb())
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val title = TextView(this).apply {
            text = "Tumbil"
            setTextColor(BrandColors.Stone.toArgb())
            textSize = 18f
        }
        val status = TextView(this).apply {
            text = "Give a command. Anything that changes the screen asks first."
            setTextColor(BrandColors.Muted.toArgb())
            textSize = 13f
        }
        val input = EditText(this).apply {
            hint = "e.g. open Marketplace and search for fridges"
            imeOptions = EditorInfo.IME_ACTION_SEND
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val run = Button(this).apply {
            text = "Run"
            setOnClickListener {
                spokenCommand = false
                runCommand(input.text.toString())
            }
        }
        val speak = Button(this).apply {
            text = "Speak"
            setOnClickListener {
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                        this@OverlayService,
                        android.Manifest.permission.RECORD_AUDIO,
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    status.text = "Allow the microphone in Tumbil's settings first"
                    runCatching {
                        startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:$packageName"),
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                    return@setOnClickListener
                }
                voice.listen(
                    onResult = {
                        input.setText(it)
                        spokenCommand = true
                    },
                    onError = { status.text = it },
                )
            }
        }
        val close = Button(this).apply {
            text = "Close"
            setOnClickListener { togglePanel() }
        }
        row.addView(run)
        row.addView(speak)
        row.addView(close)
        panel.addView(title)
        panel.addView(status)
        panel.addView(input)
        panel.addView(row)

        val params = WindowManager.LayoutParams(
            dp(320),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(12)
            y = dp(80)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        windowManager.addView(panel, params)
        panelView = panel
        statusView = status
        inputView = input
    }

    /** Plans and runs [command] on the agent, with confirmation. */
    private fun runCommand(command: String) {
        if (command.isBlank() || busy) return
        busy = true
        statusView?.text = "Thinking\u2026"
        scope.launch {
            val engine = AgentEngine(
                this@OverlayService,
                llm,
                skills = container.skills,
                trust = trust,
            ) { message, type -> confirm(message, type) }
            val result = engine.run(command) { state -> statusView?.text = state }
            val message = result.fold({ it }, { error -> error.message ?: "Failed" })
            statusView?.text = message
            if (spokenCommand) {
                voice.speak(message)
                spokenCommand = false
            }
            busy = false
            inputView?.setText("")
        }
    }

    /**
     * Shows an overlay confirmation dialog and suspends until answered.
     *
     * "Always" trusts this action type for the rest of the session.
     */
    private suspend fun confirm(message: String, actionType: String): ConfirmChoice =
        suspendCancellableCoroutine { continuation ->
            val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Allow ${actionType.replace('_', ' ')}?")
                .setMessage(message)
                .setPositiveButton("Allow") { _, _ ->
                    if (continuation.isActive) continuation.resume(ConfirmChoice.ALLOW)
                }
                .setNeutralButton("Always") { _, _ ->
                    if (continuation.isActive) continuation.resume(ConfirmChoice.ALWAYS)
                }
                .setNegativeButton("Cancel") { _, _ ->
                    if (continuation.isActive) continuation.resume(ConfirmChoice.DENY)
                }
                .setOnCancelListener {
                    if (continuation.isActive) continuation.resume(ConfirmChoice.DENY)
                }
                .create()
            dialog.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
            dialog.show()
        }

    /** Converts dp to pixels. */
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val CHANNEL = "tumbil_assistant"
        const val NOTIFICATION_ID = 42
    }
}
