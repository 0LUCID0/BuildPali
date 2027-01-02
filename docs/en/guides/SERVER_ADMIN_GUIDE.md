# Server Administration Guide

Configure permissions, survival mode safeguards, land-protection integrations, volume limits, and async performance tuning for multiplayer Fabric servers running BuildPali.

---

## Permission System (Fabric Permissions API + LuckPerms)

BuildPali bundles `fabric-permissions-api` directly inside the mod jar—no extra library install is required.

**Evaluation Order:**

1. If a permissions mod (such as LuckPerms) explicitly returns **allow** or **deny**, BuildPali follows it strictly (explicit denies override OP).
2. Otherwise, BuildPali falls back to the default OP level listed below.
3. **Survival Safety**: Survival and Adventure players—even OPs—cannot use BuildPali tools or commands unless explicitly granted `buildpali.survival` via a permissions mod.

| Permission Node | Default OP | Scope |
|---|---|---|
| `buildpali.survival` | None (explicit grant only) | Allow BuildPali usage in Survival/Adventure mode |
| `buildpali.config` | 4 | Server settings in `/bp system configuration`, `/bp system reload`, `/bp system report`, AI/MCP server toggles |
| `buildpali.selection` | 2 | Selections (`/bp selection`) |
| `buildpali.edit` | 2 | Edits (`/bp edit`) and objects (`/bp object`) |
| `buildpali.generate` | 2 | Generation (`/bp generate`) |
| `buildpali.clipboard` | 2 | Clipboard (`/bp clipboard`) |
| `buildpali.schematic` | 2 | Schematics (`/bp schematic`) |
| `buildpali.brush` | 2 | Brushes & bound tools (`/bp tool`) |
| `buildpali.history` | 2 | Personal undo/redo/snapshots (`/bp history`) |
| `buildpali.history.list.others` / `find.others` / `rollback.others` | 3 | Inspect & roll back other players' edits |
| `buildpali.editor` | 2 | Open Editor GUI |
| `buildpali.ai` | 2 | AI commands (in preparation) & MCP connections (cannot run `/op` or server config commands) |
| `buildpali.blockentity.privileged` | 2 | Unrestricted block-entity/entity NBT (command blocks, command signs, TNT) |
| `buildpali.preset.manage` | 2 | Manage server-wide preset packs |
| `buildpali.custom` | 2 | All of `/bp custom`: your own aliases, macros, server-wide argument shortcuts (alias and argument permissions need it as well) |
| `buildpali.alias.manage` | 2 | Remove and run the aliases of other players |
| `buildpali.args.global` | 2 | Server-wide argument shortcuts |
| `buildpali.region.read` | 2 | An outside program reading blocks (asked of its owner) |
| `buildpali.command` | 2 | An outside program running `/bp` commands (asked of its owner; each command also asks for its own node) |
| `buildpali.bypass.protection` | 4 | Bypass land-protection region checks |
| `buildpali.navigate` | 2 | Movement (`/bp navigate`), compass and `/bp system speed` |
| `buildpali.sculpt` | 2 | Sculpting |
| `buildpali.alias.global` / `buildpali.alias.unglobal` | 2 | Publish or withdraw an alias |
| `buildpali.alias.listall` | 2 | List everyone's aliases |
| `buildpali.alias.admin` | 2 | Run and manage other players' aliases |
| `buildpali.tutorial.apply` | 4 | Apply tutorial edits to a multiplayer world |

In Survival and Adventure, axes, compasses and bound items work normally. The editor stays locked too. Granting `buildpali.survival` lifts only the game mode restriction. Deny it explicitly for groups with `buildpali.*` if needed. Creative, Spectator, the console and management of aliases, variables, presets and server settings are exempt.

Personal settings and viewing settings need no config grant. Players can inspect packs without pack management rights. Without privileged block data access, only checked values are allowed. AI requests always use those checks. An external connection (`/bp ai mcp key`, in preparation) inherits its owner's limits.

### LuckPerms Examples

```bash
/lp group builder permission set buildpali.edit true
/lp group builder permission set buildpali.history true
/lp user Steve permission set buildpali.edit false
/lp group builder permission set buildpali.survival true
```

Tested on a real server with LuckPerms: allowing and denying the nodes of the command areas, `buildpali.survival` and the group limits all take effect for players who are already online. Other permission mods were not checked.

### Custom Node Remapping (`config/buildpali/permissions.csv`)

Map BuildPali nodes onto an existing server permission schema using one `buildpali.node,server.node` entry per line:

```csv
# BuildPali node,Server node
buildpali.edit,server.region.edit
buildpali.history,server.region.undo
```

The server reads this file at startup. It skips comments starting with # and malformed rows. Set permissions under the new names. Decisions are cached for two seconds (minimum 100 ms, `-Dbp.perm.cache.ttl_ms=2000`). Editor locks refresh every two seconds. AI, 3D I/O and terrain can take twice as long.

In single player the Creative world owner can build with cheats off unless explicitly denied. LAN guests follow the table.

### Land protection (`landProtection`)

Look for `Land protection check` in the startup log. Claims reported through the Common Protection API are respected. Open Parties and Claims uses a separate connection. If that connection fails, check the log and admin chat.

- Flan and Open Parties and Claims were tested with block edits, pastes, shapes, brushes, sculpting, schematics, regeneration, object moves, undo, redo, entities, `/bp navigate up` and external edits on behalf of a player. FTB Chunks and ItsOurs are unverified.
- Protected blocks are skipped, counted and left out of `/bp history undo`. Entity edits respect claims too. Vanilla commands through `/bp run` have the same protections as typing them in chat. BuildPali adds no claim check there.
- Protection defaults to `true` in `config/buildpali-core.json`. Only use `/bp system configuration landProtection false` if you want to disable it server-wide. Players with `buildpali.bypass.protection` (OP 4 by default) bypass it.

## Server and player versions

Players can join with a different BuildPali version. If the two cannot communicate, only the editor is unavailable. The player gets directions to the server's version and can still use `/bp`.

## Using other mods

- Sodium works alongside BuildPali. ScalableLux reduces lighting memory use.
- For aliases that overlap with WorldEdit commands, use `/bp <name>`.
- Read Litematica's `.litematic` files with 3D I/O. Open saved `.nbt` files with a structure block or Litematica.
- Lighting edits and free camera were checked with Moonrise. Chunk pregeneration, saving on exit and loading during large edits remain unverified. Check [mod compatibility](MOD_COMPATIBILITY.md) before installing.

## Job confirmation and limits

The default selection copy limit is 10 million blocks (`maxSelectionVolume`). Check the area before answering a prompt with `/bp system job confirm`. With several `buildpali.limits.<group>` grants, the largest value for each setting in `groupLimits` wins. Confirmation cannot override these limits.

Large edits run in batches across ticks. Check `/bp system job list` and use `/bp system job cancel` to stop a job. Inspect threads with `/bp system threads` or generate a diagnostic report with `/bp system report`.

Choose a single example to check access. Hold an item for tool bindings. Export requires 3D I/O and a saved schematic.

```text
/bp system speed 2
/bp navigate up 3
/bp tool bind flood stone 4
/bp tool bind stacker 4 stone
/bp schematic export tower
```

## Undo retention

By default, backing up the world also backs up `buildpali/history`. Undo and named snapshots survive restarts. When undoing a pre-restart edit, blocks changed since then are skipped and counted. If a damaged step is skipped, undo again to reach the preceding edit. Restore snapshots in their original dimension.

Use `/bp system configuration` to inspect these settings.

- `historyMaxDiskMb` defaults to 1024 MiB across players. Oldest edits go first. The newest step survives even if oversized. Snapshots have a separate allowance of the same size. When full, new snapshots are refused and existing ones stay.
- `historyKeepDays` defaults to 30 days. Expired edits are removed on world load and when editing.
- `historyMaxUndoCount` defaults to 20 steps per player.
- `historyPersistenceMode` defaults to `HYBRID`. Choose `MEMORY` to keep edits off disk.

## Logs

For more than the startup summary, set `-Dbuildpali.log=edit:debug,history:trace` in the launch options. Use `*:debug` for all `buildpali-<area>` loggers.

| Level | What to look for |
|---|---|
| ERROR | Failed request or risk of data loss |
| WARN | A fallback was used |
| INFO | Session summary |
| DEBUG | Individual actions |
| TRACE | Batches, chunks and ticks |

## Stored files (`config/`)

| File | Contents |
|---|---|
| `buildpali_aliases.json` | Personal, public and shared aliases |
| `buildpali_args.json` | `$variables` |
| `buildpali/presets/` | Default alias presets |
| `buildpali/alias_exports/` | Exported aliases |
| `buildpali/selections.json` | Selections restored on join, up to 1,000 players for 30 days |
| `buildpali/permissions.csv` | Permission names |
| `buildpali-core.json` | Radius defaults and ranges for brushes `maxBrushRadius` 64 (1–128), shapes `maxShapeRadius` 64 (1–64), biomes `maxBiomeRadius` 64 (1–256), searches `maxSearchRadius` 128 (1–512) and tool workloads `maxWorkloadRadius` 256 (1–512). Server limits also apply to `/bp tool brush`, `/bp tool bind flood`, `/bp tool bind stacker`, `/bp near` and editor controls, including `maxSelectionVolume`, `clipboardMaxBlocks` and history limits. |
| `buildpali/mcp/keys.json` | Connection names, owners, levels and key hashes. Deleting it revokes all connections. |
| `buildpali/schematics/` | Saves use structure `.nbt`. With 3D I/O you can also read `.schem`, `.schematic` and `.litematic`. Files in `config/worldedit/schematics` are listed but cannot be deleted here. Only `/bp schematic export` writes there. |

## Related guides

- [Job management](AUTOMATION_AND_WORLD_GUIDE.md)
- [Schematics and history](SCHEMATIC_AND_HISTORY_GUIDE.md)
- [Server settings](../reference/SERVER_CONFIG_REFERENCE.md)
