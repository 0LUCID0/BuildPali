# AI Agent, Local LLM & MCP Server Guide (`ai`)

> The AI features are still in preparation. Commands and settings may change.

With the optional **AI module (`buildpali-ai`)**, BuildPali connects natural-language build planning—powered by **local models (Ollama, LM Studio)** or cloud APIs (OpenAI)—directly to BuildPali's undoable command engine, and exposes a scoped **MCP server** for external tools like Claude Desktop and Cursor.

---

## 1. Connecting a Local LLM (Recommended — Free & Private)

=== "Ollama"

    1. Install Ollama and pull a model (for example `ollama pull mistral`).
    2. Create `config/buildpali/ai/config.json`:

    ```json
    {
      "useLocalLlm": true,
      "localLlmUrl": "http://localhost:11434/api/chat",
      "localLlmModel": "mistral",
      "temperature": 0.4,
      "maxTokens": 512,
      "autoExecute": false
    }
    ```

=== "LM Studio"

    1. Load a model in LM Studio and start the local server (default `http://localhost:1234/v1/chat/completions`).
    2. Point `localLlmUrl` in `config/buildpali/ai/config.json` to that endpoint.

=== "In-Game Configuration"

    ```bash
    /bp ai configuration
    /bp ai configuration uselocal on
    /bp ai configuration localmodel mistral
    /bp ai configuration autoexecute off
    /bp ai reload
    ```

---

## 2. Natural-Language Agent & Multi-Step Planner

Every AI build proposes concrete `/bp` commands, respects your permissions (never running server admin commands like `/op`), and records cleanly into history:

```bash
# Propose and approve a build
/bp ai agent "Build a two-story medieval oak cottage with a stone chimney"
/bp ai approve
/bp ai reject

# Multi-step build planner for larger projects
/bp ai plan start "Hilltop watchtower with courtyard wall"
/bp ai plan refine "Make the roof deepslate tiles instead of oak"
/bp ai plan finalize
/bp ai plan execute
/bp ai plan next
/bp ai plan status

# Modular pipelines & quality evaluation
/bp ai module list
/bp ai pipeline list
/bp ai evaluate
/bp ai history undo 1
```

---

## 3. Built-in MCP Server (`/bp ai mcp`)

Connect external AI clients (Claude Desktop, Cursor, or custom scripts) to collaborate in your live world. Each connected client acts with its own key, stays strictly within its owner's permissions, and runs only while its owner is online.

```bash
/bp ai mcp start 25580                 # Start localhost-only MCP HTTP server
/bp ai mcp key add cursor propose      # Issue a one-time API key (click to copy)
/bp ai mcp key list
/bp ai mcp key level cursor selection  # Adjust trust level
/bp ai mcp proposals                   # Inspect pending proposals
/bp ai mcp apply 1                     # Approve and execute a proposal
/bp ai mcp undo cursor 1               # Undo the external client's last edit
/bp ai mcp key remove cursor
/bp ai mcp stop
```

| Trust Level | Permissions |
|---|---|
| `look` | Read-only world inspection |
| `propose` (default) | Submits proposals; executes only after owner approval |
| `selection` | Auto-executes inside owner's active selection; proposes outside |
| `owner` | Executes directly within the owner's BuildPali permissions |

---

## Related Guides

- [Server Admin Guide](SERVER_ADMIN_GUIDE.md) — `buildpali.ai` permission and safety guarantees
- [Schematic & History Guide](SCHEMATIC_AND_HISTORY_GUIDE.md) — Rolling back AI or MCP edits
