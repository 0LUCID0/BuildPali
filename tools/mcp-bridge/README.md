# BuildPali MCP stdio-to-HTTP Bridge

Bridge for stdio-only MCP clients (Claude Desktop, Cursor, Codex, etc.) to connect to BuildPali's local loopback HTTP MCP v1 server (`http://127.0.0.1:25580/mcp`).

## Quick Start

1. Start the MCP server inside Minecraft:
   ```
   /bp ai mcp start
   ```
2. Let the client in and copy its key (shown once): `/bp ai mcp key add claude`. Save it in a file only you can read.
3. Build `:ai:logic:jar` once (`./gradlew :ai:logic:jar`), then run:
   ```powershell
   .\tools\mcp-bridge\buildpali-mcp-stdio.ps1 -KeyFile "<path-to-key.txt>"
   ```

## MCP Client JSON Config Example

```json
{
  "mcpServers": {
    "buildpali": {
      "command": "pwsh",
      "args": [
        "-File",
        "C:/path/to/buildpali/tools/mcp-bridge/buildpali-mcp-stdio.ps1",
        "-Url", "http://127.0.0.1:25580/mcp",
        "-KeyFile", "C:/path/to/key.txt"
      ]
    }
  }
}
```
