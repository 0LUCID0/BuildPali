# Server Administration Guide

Configure permissions, survival mode safeguards, land-protection integrations, volume limits, and async performance tuning for multiplayer Fabric servers running BuildPali.

---

## 1. Permission System (Fabric Permissions API + LuckPerms)

BuildPali bundles `fabric-permissions-api` directly inside the mod jar—no extra library install is required.

**Evaluation Order:**

1. If a permissions mod (such as LuckPerms) explicitly returns **allow** or **deny**, BuildPali follows it strictly (explicit denies override OP).
2. Otherwise, BuildPali falls back to the default OP level listed below.
3. **Survival Safety**: Survival and Adventure players—even OPs—cannot use BuildPali tools or commands unless explicitly granted `buildpali.survival` via a permissions mod.

| Permission Node | Default OP | Scope |
|---|---|---|
| `buildpali.survival` | None (explicit grant only) | Allow BuildPali usage in Survival/Adventure mode |
| `buildpali.config` | 4 | Server config changes, `/bp system reload`, `/bp system report`, AI/MCP server toggles |
| `buildpali.selection` | 2 | Selections (`/bp selection`) |
| `buildpali.edit` | 2 | Edits (`/bp edit`) and objects (`/bp object`) |
| `buildpali.generate` | 2 | Generation (`/bp generate`) |
| `buildpali.clipboard` | 2 | Clipboard (`/bp clipboard`) |
| `buildpali.schematic` | 2 | Schematics (`/bp schematic`) |
| `buildpali.brush` | 2 | Brushes & bound tools (`/bp tool`) |
| `buildpali.history` | 2 | Personal undo/redo/snapshots (`/bp history`) |
| `buildpali.history.list.others` / `find.others` / `rollback.others` | 3 | Inspect & roll back other players' edits |
| `buildpali.editor` | 2 | Open Editor GUI |
| `buildpali.ai` | 2 | AI commands & MCP connections (cannot run `/op` or server config commands) |
| `buildpali.blockentity.privileged` | 2 | Unrestricted block-entity/entity NBT (command blocks, command signs, TNT) |
| `buildpali.preset.manage` | 2 | Manage server-wide preset packs |
| `buildpali.custom` | 2 | All of `/bp custom`: your own aliases, macros, server-wide argument shortcuts (the two nodes below need it as well) |
| `buildpali.alias.manage` | 2 | Remove and run the aliases of other players |
| `buildpali.args.global` | 2 | Server-wide argument shortcuts |
| `buildpali.region.read` | 2 | An outside program reading blocks (asked of its owner) |
| `buildpali.command` | 2 | An outside program running `/bp` commands (asked of its owner; each command also asks for its own node) |
| `buildpali.bypass.protection` | 4 | Bypass land-protection region checks |

### LuckPerms Examples

```bash
/lp group builder permission set buildpali.edit true
/lp group builder permission set buildpali.history true
/lp user Steve permission set buildpali.edit false
/lp group builder permission set buildpali.survival true
```

Tested on a real server with LuckPerms 5.4.140: allowing and denying the nodes of the command areas, `buildpali.survival` and the group limits all take effect for players who are already online. Other permission mods were not checked.

### Custom Node Remapping (`config/buildpali/permissions.csv`)

Map BuildPali nodes onto an existing server permission schema using one `buildpali.node,server.node` entry per line:

```csv
# BuildPali node,Server node
buildpali.edit,server.region.edit
buildpali.history,server.region.undo
```

---

## 2. Safeguards, Limits & Async Tuning

- **Volume & Brush Caps**: Selection copy volume (`maxSelectionVolume`, default 10M blocks), brush radius cap (default 64), and confirmation thresholds prevent accidental server overload. Large pending edits pause until confirmed via `/bp system job confirm`.
- **MSPT Budgeted Async Queue**: Large edits plan asynchronously and commit on the server thread within a configurable per-tick budget, keeping TPS steady while players keep building. Monitor or cancel jobs anytime with `/bp system job list` and `/bp system job cancel`.
- **Land Protection Integration**: Respects land-claim mods automatically per player; operators can override only with `buildpali.bypass.protection`. Tested on a real server with Flan 1.12.9 and Open Parties and Claims 0.34.1; FTB Chunks, ItsOurs and others were not checked.
- **Diagnostics**: Generate a self-contained environment report via `/bp system report` or inspect active threads with `/bp system threads`.

---

## Related Guides

- [Automation & World Guide](AUTOMATION_AND_WORLD_GUIDE.md) — Job queue commands & server output settings
- [Schematic & History Guide](SCHEMATIC_AND_HISTORY_GUIDE.md) — Player edit investigation (`find`) and `rollback`
