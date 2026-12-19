# MCP tools

Tumbil includes a Model Context Protocol client for **Streamable HTTP** servers. Open
**More → MCP tools**, enter the server URL (and a bearer token if it needs one), tap
**Connect**, then run any advertised tool with a JSON arguments object.

## What it speaks

- JSON-RPC 2.0: `initialize`, `notifications/initialized`, `tools/list`, `tools/call`.
- Responses as `application/json` or `text/event-stream` (the last `data:` payload is used).
- Session ids returned in `Mcp-Session-Id` are echoed on later requests.
- Protocol shaping lives in `core/mcp/McpProtocol.kt`; the HTTP transport is
  `app/mcp/McpClient.kt`.

## What it does not do

- **stdio** servers: a phone app has no shell to spawn them, so a stdio server must be
  bridged to HTTP (for example with a small proxy on a computer or in Termux).
- OAuth flows: only a bearer token is supported.
- Automatic tool use is operator-gated: the Copilot's tool loop can call MCP tools
  (`mcp.<name>`) alongside the built-in CRM tools and skills, but every MCP call asks in a
  confirmation dialog before it runs.

## Example: a Marketplace MCP server

`facebook-marketplace-mcp` (a TypeScript MCP server that searches Marketplace through
Facebook's internal GraphQL with a Chrome session) runs over **stdio** and extracts
cookies on macOS. It cannot run inside Tumbil. It can still be used from Tumbil if you:

1. Run it on a computer that has your Chrome session.
2. Put it behind an HTTP MCP bridge.
3. Expose that URL (LAN or Tailscale) and add it in **More → MCP tools**.

Treat any MCP server as fully trusted: its tools run with your authority and can read or
change whatever you give them. Tokens are stored in encrypted preferences, never in the
workspace or its backups.
