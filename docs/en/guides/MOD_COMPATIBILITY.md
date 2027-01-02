# Using BuildPali with Other Mods

> For Fabric

Which mods work with BuildPali, where they clash and what BuildPali does about it.

---

## 1. Summary

| Mod | Version | State | Where they clash | What is done |
|---|---|---|---|---|
| Fabric API | 0.115.6+1.21.1 (used in development) | Required | The range Moonrise asks for | Use 0.110 to 0.115.x |
| Fabric Permissions API | 0.3.1 | Included in the jar | 0.3.2 and later call a method that only 1.21.2 and later have | Kept at 0.3.1 |
| LuckPerms and other permission mods | — | Supported | — | Asked through the Permissions API |
| Sodium | 0.8.13 | Supported | Replaces `WorldRenderer.setupTerrain` completely | One GUI mixin is left out |
| ScalableLux | 0.1.0.1 | Supported | Has no sky light surface data | The missing data is handled |
| Moonrise | 0.1.0-beta.15 | Basic use checked | Replaces the light engine and the player chunk loader | Fallback paths and mixins of its own |
| Litematica | 0.19.61 | Files work | Its bit arrays differ from vanilla | The 3DIO module reads them Litematica's way (one value can span two longs) |
| WorldEdit | 7.3.8 | Can be installed together | Command names, the `//` root | BuildPali makes no `//` root commands |

"Supported" means we installed the mod alongside and checked it in the game.

- **Moonrise:** when the editor's free camera flies far away, only the chunks around the player are loaded. Pregenerating chunks and saving at server shutdown have not been checked with it yet.
- **ScalableLux:** using it lowers memory allocation (by about half, measured at a view distance of 32 chunks).

---

## 2. Permission mods

- BuildPali ships with `me.lucko:fabric-permissions-api` **0.3.1** inside its jar. It works without a permission mod.
- **Do not use 0.3.2 or later.** Those versions call `getCommandSource`, which exists from 1.21.2 on. On 1.21.1 the server stops with a `NoSuchMethodError` as soon as WorldEdit checks a permission. The mod's metadata does not mention this limit.
- How permissions are decided, and the list of nodes: [Server Admin Guide](SERVER_ADMIN_GUIDE.md).

---

## 3. Using WorldEdit too

- The commands do not overlap: BuildPali uses `/bp ...`, WorldEdit uses `//...` and `/...`.
- **Aliases at the root:** an alias always runs as `/bp <name>`. The root command `/<name>` is added only when that name is free. With WorldEdit installed, no `//<name>` commands are made at all.
- `/bp custom alias root list` shows which aliases were not added at the root, and why.
- **Schematics:** `.schem` files in WorldEdit's folder (`config/worldedit/schematics`) also appear in BuildPali's list, read-only, and `/bp schematic export` writes a `.schem` there. Both need the 3DIO module. BuildPali itself saves vanilla structure files (`.nbt`), which structure blocks and tools like Litematica can open.
- **Selections and undo are separate.** Undo BuildPali edits with `/bp history undo` and WorldEdit edits with `//undo`.
