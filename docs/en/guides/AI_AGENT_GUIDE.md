# AI Agent, Planner and MCP Server

> The AI features are still in preparation. Commands and settings may change.

With the optional AI module, you describe a build in words and BuildPali turns it into `/bp` commands. Connect a model first: see [Connecting an AI Model](LOCAL_LLM_GUIDE.md).

---

## 1. Asking for a build

```bash
/bp ai agent "Build a two-story oak house"     # makes a plan and shows it
/bp ai approve                                 # builds it
/bp ai reject                                  # throws the plan away
```

- Nothing is built until you approve. To build without asking, use `/bp ai configuration autoexecute on`; this also needs the `buildpali.ai.autoexecute` permission.
- The AI only uses `/bp` commands you are allowed to run yourself. It cannot run server commands such as `/op`.
- To keep it inside an area, make a selection first.
- Just want to talk? `/bp ai chat "Which blocks go with deepslate?"` answers without building.

Short, exact requests work best: give the size, the material and the place.

---

## 2. Undoing what the AI built

```bash
/bp ai history undo          # the whole last AI build
/bp ai history undo 3        # the last three AI commands (1 to 50)
/bp ai history redo          # run the undone one again
/bp ai history list          # recent AI commands
/bp ai history clear         # empty the list
```

Each player has a separate list of up to 100 commands. AI edits are also in the normal history, so `/bp history undo` works too.

---

## 3. Larger builds, step by step

```bash
/bp ai plan start "Watchtower on the hill with a courtyard wall"
/bp ai plan refine "Make the roof deepslate tiles"     # change the plan
/bp ai plan finalize                                   # settle it
/bp ai plan execute                                    # build this step
/bp ai plan next                                       # go to the next step
/bp ai plan status                                     # where you are
/bp ai plan auto on                                    # run the steps one after another
```

For one part of a building, such as the walls or the roof, run a single module; a pipeline runs several in order.

```bash
/bp ai module list
/bp ai module run <id> <goal>
/bp ai pipeline list
/bp ai pipeline run <preset> <goal>
```

`/bp ai evaluate` rates the building in your selection.

---

## 4. Connecting other programs (MCP server) { #mcp }

AI programs such as Claude Desktop and Cursor, or your own tools, can connect over MCP and build with you. Each one acts as a separate player with its own name, can do no more than the person who allowed it (the owner), and works only while the owner is in the game.

```bash
/bp ai mcp start                       # accept connections from this computer only (port 25580)
/bp ai mcp key add cursor propose      # allow a program; the key is shown once (click to copy)
/bp ai mcp key list                    # programs you allowed
/bp ai mcp key level cursor selection  # change its level
/bp ai mcp proposals                   # proposals waiting for you
/bp ai mcp apply 1                     # approve and build a proposal
/bp ai mcp reject 1                    # refuse it
/bp ai mcp undo cursor                 # undo that program's last edit
/bp ai mcp key remove cursor           # disconnect it
/bp ai mcp stop
```

| Level | What it does by itself |
|---|---|
| `look` | Only reads blocks |
| `propose` (default) | Proposes edits; they are built when you approve |
| `selection` | Edits inside your selection; proposes anything outside it |
| `owner` | Edits as far as you could yourself |

Undo a program's edits before you disconnect it. Afterward its name can no longer be found.

---

## Troubleshooting

- **Nothing happens, or an API key is asked for**: check the connection with `/bp ai status`, then see [Troubleshooting](LOCAL_LLM_GUIDE.md#troubleshooting).
- **The plan is not what you wanted**: `/bp ai reject`, then ask again with sizes and materials.
- **A wrong build**: `/bp ai history undo`.

## Related guides

- [Connecting an AI Model](LOCAL_LLM_GUIDE.md)
- [Server Admin Guide](SERVER_ADMIN_GUIDE.md): the `buildpali.ai` permission
- [Schematic & History Guide](SCHEMATIC_AND_HISTORY_GUIDE.md): more ways to undo
- [Command guide](COMMAND_GUIDE.md): every `/bp ai` command
