# Server & Personal Configuration Reference (`config/buildpali-core.json`)

Server-wide settings live in `config/buildpali-core.json` and can be inspected or changed live via `/bp system configuration <key> <value>` (requires OP level 4 or `buildpali.config`). Personal session keys (`fast`, `output.*`, `performance.*`, etc.) are adjustable by every player without admin permissions.

---

## 1. Server Settings (`config/buildpali-core.json`)

### 1.1 Tools, Raycast & Localization

| Key | Type | Default | Range / Behavior |
|---|---|---|---|
| `wandItemId` | string | `"minecraft:wooden_axe"` | Default selection wand item |
| `navWandItemId` | string | `"minecraft:compass"` | Default navigation wand item |
| `rayTraceDistance` | double | `256.0` | Long-range wand/aim distance (`16.0..1024.0` blocks) |
| `includeFluids` | boolean | `false` | Whether raycasts hit water/lava |
| `enableLocalization` | boolean | `true` | Enable per-client translated messages |
| `fallbackLocale` | string | `"en_us"` | Fallback locale for missing keys |

### 1.2 Performance, Tick Budget & Client Packet Pacing

| Key | Type | Default | Range / Behavior |
|---|---|---|---|
| `tickTimeBudgetMs` | int | `40` | Server-thread ms budget per tick for edits (`5..45` ms) |
| `maxClientChunksPerTick` | int | `64` | Max edited chunks flushed per tick to watching clients (`1..256`, floor 16 for slow clients) |
| `maxClientBytesPerTick` | int | `1048576` (1 MiB) | Max estimated packet bytes flushed per tick (`16384..16777216`) |
| `fastEdits` | boolean | `true` | Enable direct chunk-section fast placement by default |
| `maxSelectionVolume` | int | `10000000` (10M) | Max copy/selection volume limit |
| `maxConcurrentJobs` | int | `4` | Max simultaneous running/queued jobs per player |
| `landProtection` | boolean | `true` | Skip blocks protected by installed land-claim mods |

### 1.3 History & Clipboard Storage

| Key | Type | Default | Range / Behavior |
|---|---|---|---|
| `historyPersistenceMode` | enum | `HYBRID` | `MEMORY` (RAM only), `HYBRID` (recent in RAM, older on disk), `DISK` |
| `historyDiskPath` | string | `"buildpali/history"` | Disk directory for history & snapshots |
| `historyMaxSize` / `historyMaxUndoCount` | int | `20` | Retained undo steps per player |
| `historyMaxInMemory` | int | `4` | Recent steps kept in memory in `HYBRID` mode (`1..1000`) |
| `historyMaxMemoryMb` | int | `32` | History RAM cap (`4..2048` MiB) |
| `historyMaxDiskMb` | int | `1024` | Disk cap per world (`16..1048576` MiB; snapshots get an equal separate cap) |
| `historyKeepDays` | int | `30` | Disk history retention days (`1..3650`) |
| `clipboardMaxBlocks` | int | `500000` | Max blocks per clipboard |
| `clipboardDiskThreshold` | int | `100000` | Clipboards above this block count spill to disk |

### 1.4 Legacy Schematics & Group Limits

| Key | Type | Default | Behavior |
|---|---|---|---|
| `unknownMappingPolicy` | enum | `WARN_AND_FALLBACK` | Policy when legacy `.schematic` numeric IDs cannot map |
| `unknownMappingFallback` | string | `"minecraft:air"` | Fallback block ID for unmapped legacy blocks |
| `groupLimits` | object | `{}` | Limits per group (`buildpali.limits.<group>`): `maxBlocksPerEdit`, `maxBrushRadius`, `maxShapeRadius`, `maxSearchRadius`, `maxWorkloadRadius`, `maxBiomeRadius`, `maxUndoSteps`, `maxJobs`. Left out: the server's value. Several groups: the largest. `maxBlocksPerEdit` holds for every block edit (paste, schematic, brush, forest, regenerate, snapshot); one that is bigger changes nothing. Undo and redo are free. `/bp run`, sculpting, light, biome and entity edits are not counted: withhold their permission instead |

---

Grant `buildpali.limits.builder` through a permissions mod. OP level alone does not assign a group. With no group, the server defaults apply and there is no group cap on blocks per edit or on running and queued jobs. For example, add this group to the existing configuration.

```json
{
  "groupLimits": {
    "builder": { "maxBlocksPerEdit": 2000000, "maxBrushRadius": 32, "maxUndoSteps": 50, "maxJobs": 4 }
  }
}
```

## 2. Personal Session Keys (`/bp system configuration <key> [value]`)

| Key | Allowed Values | Behavior |
|---|---|---|
| `fast` / `physics` | `on` \| `off` \| `toggle` | Toggle personal fast placement or block physics |
| `limit` | `<blocks>` (up to 20M) \| `unlimited` | Personal safety block-count cap |
| `timeout` | `<ms>` (`0..3600000`) | Personal edit timeout |
| `placement` | `toggle` \| `player` \| `pos1` \| `min` \| `max` \| `world` | Default anchor for shape generation |
| `performance.lighting` | `on` \| `off` \| `delayed` | Lighting update timing during edits |
| `performance.neighbors` / `update` / `validation` / `entity_ai` / `all` | `on` \| `off` | Toggle individual placement side effects |
| `output` | `reset` | Show or reset personal output preferences |
| `output.alias_expand` | `first` \| `always` \| `off` | Show expanded canonical `/bp` command for aliases |
| `output.result` | `summary` \| `verbose` \| `off` | Completion message verbosity |
| `output.progress` | `actionbar` \| `chat` \| `off` | Async job progress display location |
| `output.coalesce` / `output.error_hints` | `on` \| `off` \| `toggle` | Coalesce repeated actionbar lines / append valid-option hints |

---

Inspect the settings, change the tick budget or adjust your own messages. Use `/bp system reload` after editing the configuration file.

```text
/bp system configuration
/bp system configuration tickTimeBudgetMs 25
/bp system configuration output.progress actionbar
/bp system configuration output.coalesce on
/bp system reload
```

## Related Docs

- [Server Administration Guide](../guides/SERVER_ADMIN_GUIDE.md)
- [Automation, World, Navigation & System Guide](../guides/AUTOMATION_AND_WORLD_GUIDE.md) — manage background edits with `/bp system job`
