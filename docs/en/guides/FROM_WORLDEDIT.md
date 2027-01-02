# Coming from WorldEdit and FAWE

On the first day, type the commands you know. After that, this page explains why BuildPali's own form is easier, what is added or done differently, and what is missing. Coming from Axiom? See [its own page](FROM_AXIOM.md). The arguments of each command are in the [command guide](COMMAND_GUIDE.md).

## 1. Day one: the commands you know

### 1.1 Just type them

```bash
//wand
//pos1 10,64,-3
//set 50%stone,50%dirt
//replace stone,dirt glass
//copy -e
//paste -a
//stack 3 north -a
/br sphere stone 5
//undo
```

An alias set that takes WorldEdit names, `we_compat`, comes with the mod and is on. It also converts masks, patterns and formulas written the WorldEdit way.

Each time, one line shows the command that really ran, so you pick up the `/bp` form as you go.

```text
//set 50%stone,50%dirt
→ /bp edit set weight(50,stone),weight(50,dirt)
```

It is shown the first three times per alias. Use `/bp system configuration output.alias_expand always` to see it every time, or `off` to hide it.

### 1.2 With WorldEdit installed too

- `we_compat` starts off. `//set` is run by WorldEdit, and BuildPali is used with `/bp …`. `/bp custom preset list` shows why it is off.
- To turn it on anyway: `/bp custom preset on we_compat`. Names WorldEdit already owns stay WorldEdit's; under `/bp`, as in `/bp set stone`, the alias runs.
- History is separate: `/bp history undo` for BuildPali edits, `//undo` for WorldEdit edits. See [Mod Compatibility](MOD_COMPATIBILITY.md).
- If you do not want these names at all: `/bp custom preset off we_compat`.

### 1.3 Which names are taken

| Group | Name → path |
|---|---|
| Selection | `wand` → `tool give selection`; `hpos1`/`hpos2` → `selection pos1 aim`/`selection pos2 aim`; `pos1` `pos2` `chunk` `expand` `contract` `shift` `outset` `inset` `trim` `size` → `selection …`; `desel` `deselect` → `selection clear`; `count` `distr` → `selection count`/`selection distribution`; `sel` → `selection wand mode …` (table below) |
| Editing | `set` `replace` (also `re` `rep`) `walls` `faces` (also `outline`) `center` (also `middle`) `line` `hollow` `stack` `move` (also `mv`; 1 if the number is left out) `naturalize` `overlay` `green` `snow` `thaw` `smooth` `snowsmooth` `deform` `regen` `update` (also `fixblocks`) `generate` (also `gen` `g`) `ores` `caves` `fall` `revolve` → `edit …`; `relight` `fixlighting` → `edit light relight` |
| Shapes | `sphere` `cyl` (1 high if left out) `cylinder` `pyramid` `cone` `torus` `dome` `ellipsoid` `feature` `structure` → `generate …`; `hsphere` `hcyl` `hpyramid` → the same with `hollow=true`; `curve` → `generate path line` |
| Clipboard | `copy` (also `cp`) `lazycopy` `cut` `paste` `rotate` `flip` (also `mirror`) → `clipboard …`; `clearclipboard` `clearclip` → `clipboard clear` |
| History | `undo` `redo` → `history …`; `clearhistory` → `history clear`; `snapshot` `snap` → `history snapshot`; `restore` → `history snapshot restore` |
| Tools | `brush` `br` → `tool brush`; `range` `tracemask` → `tool range`/`tool tracemask`; `none` `unbind` → `tool unbind`; `tool` `repl` `flood` (also `floodfill`) `deltree` `tree` `cycler` `stacker` `lrbuild` `navwand` `farwand` `selwand` `superpickaxe` (also `sp` `pickaxe`) → `tool bind …` |
| Around you, world | `drain` `ex` `ext` `extinguish` `forestgen` `pumpkins` → `near …`; `fixwater` `fixlava` → `near fix water/lava`; `butcher` → `near remove mobs`; `removeabove` `removebelow` → `near remove above/below`; `removenear` → `near remove block`; `replacenear` → `near replace`; `remove` (also `rem` `rement`) → `near remove entity`; `forest` `flora` → `edit …` (densities of 0 to 100 become 0 to 1, also for `forestgen` and `pumpkins`); `setbiome` → `edit biome set`; `biomelist` (also `biomels` `listbiomes`) → `world biome list`; `biomeinfo` → `world biome info`; `calc` `calculate` `eval` `evaluate` `solve` → `system calculate`; `searchitem` (also `search` `l`) → `system searchitem`; `confirm` `cancel` → `system job confirm/cancel` |
| Moving | `jumpto` `j` `thru` `up` `ascend` (also `asc`) `descend` (also `desc`) `ceil` `unstuck` → `navigate …` |
| Schematics | `schemload` `schemsave` `schemdelete` `schemlist` → `schematic …`; `schem` → `schematic` |

A `/name` that the game or another mod already uses is left alone (for example vanilla `/fill`). `/bp custom alias root list` shows which were left out and why; `/bp <name>` always works.

Where the words differ, the set converts them.

| Typed in WorldEdit or FAWE | What runs |
|---|---|
| `//set 35:14`, `//replace 1 50%35:14,50%5` | Number IDs become today's names: `red_wool`, `stone`, `oak_planks`. In a mask, a number alone (`53`) matches every state |
| `//set =x%16` | `/bp edit set expr(x%16)`. The result is read as a number ID; a number with no block leaves that block as it is |
| `//set slot5` | `/bp edit set slot(5)`. The block in that inventory slot, counted from 0 as the game does: 0 to 8 is the hotbar, 9 to 35 the rows above |
| `//replace #clipboard air` | `/bp edit replace clipboard() air`. Compared at the place you copied from: only blocks that are still the same block and state match |
| `//set #anglecolor[4]` | `/bp edit set anglecolor(4)`. Shades by the slope across 4 blocks on each side |
| `//copy -be -m stone`, `//cut 35:14 -m stone` | `… -be mask=stone`, `… fill=red_wool mask=stone` |
| `//paste -ab -m stone`, `//paste -n` | `… -ab mask=stone`, `… selectonly=true` |
| `//expand vert` | `/bp selection expand max vertical` |
| `//sel cyl`, `//sel poly`, `//sel convex`, `//sel fuzzy`, `//sel` | `selection wand mode cylinder`, `selection lasso`, `selection lasso3d`, `selection connected`, `selection clear` |
| `//curve stone 2` | `/bp generate path line stone 0.5 2`. Mark the points first with `/bp generate path point` |
| `/br s 35:14 5`, `/brush cyl -h stone 5 3` | `tool brush sphere red_wool 5`, `tool brush cylinder stone 5 3 -h` |
| `/tool repl stone`, `/tool farwand`, `/tool none` | `tool bind replace stone`, `tool bind selection`, `tool unbind` |

The public manuals do not say where `slot5` starts counting, nor where in the world the `#clipboard` mask is compared. The meanings above are BuildPali's choice.

With `//copy -m`, WorldEdit stores air for blocks that do not match. Here they are not copied, so pasting leaves what was there.

For a command the set does not have, use the path in 2.1 or add an alias. Your own aliases can have arguments:

```bash
/bp custom alias add hs "bp generate sphere $block $radius -h" block=pattern(default=stone) radius=integer(default=8)
/bp hs glass 12           # → /bp generate sphere glass 12 -h
```

Aliases, flags and pattern presets can be exported as a preset pack and imported on another server.

## 2. Why the `/bp` form is easier

Instead of hundreds of names there is one rule: `/bp <category> <action> <arguments> option=value`. Tab shows what can come next, and a wrong value is pointed out before anything runs.

### 2.1 Categories

| Category | What it does | WorldEdit commands it covers |
|---|---|---|
| `selection` | Make, change and inspect the selection | `//pos1` `//hpos1` `//expand` `//contract` `//shift` `//outset` `//inset` `//size` `//count` `//distr` `//chunk` `//sel` `//desel` (→ `selection clear`) |
| `edit` | Edit the selection | `//set` `//replace` `//walls` `//faces` `//overlay` `//center` `//stack` `//move` `//smooth` `//naturalize` `//regen` `//deform` `//hollow` `//line` `//forest` `//flora` `//snow` `//thaw` `//green` `//generate` `//setbiome`, FAWE `//ore` `//ores` `//caves` |
| `generate` | Build something new at a point: shapes, images, trees, vanilla features | `//sphere` `//cyl` `//pyramid` (hollow with `-h`), `//curve` (→ `generate path line`) |
| `clipboard` | Clipboard | `//copy` `//cut` `//paste` `//rotate` `//flip` `/clearclipboard` (→ `clipboard clear`), FAWE `//lazycopy` |
| `schematic` | Schematic files | `/schem save/load/list/delete/formats` |
| `history` | Undo, history, snapshots | `//undo` `//redo` `//clearhistory` `/snapshot …` `/restore`, FAWE `/history` `//rollback` |
| `tool` | Give wands and bind click actions to the held item, brushes included | `//wand` (→ `tool give selection`) `/brush …` `/tool …` `//sp` `/none` `/range` `/tracemask` |
| `near` | Change the area around you without a selection | `//drain` `//fixwater` `//fixlava` `//removeabove` `//removebelow` `//removenear` `//replacenear` `//fill` `//fillr` `/butcher` `/remove` `/ex` `/forestgen` `/pumpkins` |
| `world` | World state: biomes, light | `/biomelist` `/biomeinfo` `//fixlighting` |
| `mask` | Global mask and transform for your next edits | `//gmask`, FAWE `//gsmask` `//gtransform` `//gtexture` |
| `navigate` | Moving | `/ascend` `/descend` `/ceil` `/thru` `/jumpto` `/up` `/unstuck` |
| `system` | Server and player settings, jobs | `//limit` `//timeout` `//perf` `//fast` `/searchitem` `//calc` |
| `object` | Treat a group of blocks in the world as one object | (BuildPali only) |
| `ai` | AI plans, approval and the MCP tool server | (BuildPali only) |

The category tells apart actions with the same name: `selection sphere` selects a sphere and `generate sphere` builds one; `edit rotate` turns the selection in place and `clipboard rotate` turns the clipboard.

Help is always near: `/bp help <category> <action>`, or type `/bp <category>` or `/bp <category> <action>` without arguments.

### 2.2 One path per command

WorldEdit has several names for one thing, such as `//cyl` and `//cylinder`. The `/bp` tree has one path for each (`cylinder`, `sphere`, `extinguish`, `jumpto`, `superpickaxe`); the aliases in section 1 take the short names.

### 2.3 Options: `name=value` and one-letter flags

Options go at the end of the command. The full form is `name=value`; a one-letter flag is short for it.

```bash
/bp clipboard paste skipair=true origin=true
/bp clipboard paste -ao           # the same. So are -oa and -a -o
/bp generate sphere stone 10 -h   # = hollow=true (WorldEdit's //hsphere)
/bp edit move 5 up -as            # = skipair=true moveselection=true
```

A built-in letter means the same thing in every command.

| Letter | Full form | Similar in WorldEdit |
|---|---|---|
| `-s` | `moveselection=true` | `//move -s`, `//stack -s` |
| `-a` | `skipair=true` | `//paste -a`, `//move -a` |
| `-e` | `entities=true` | `//copy -e` |
| `-b` | `biomes=true` | `//copy -b`, `//paste -b` (write it in both to move biomes) |
| `-h` | `hollow=true` | `//hsphere`, `//hcyl`, `//hpyramid`, `/brush sphere -h` |
| `-f` | `filled=true` | Filled circle brush |
| `-c` | `copy=true` | Copy an object instead of moving it |
| `-d` | `states=true` | `//distr -d` |
| `-r` | `armorstands=true` | `/butcher -r` |

Differences from WorldEdit:

- **Any order, any grouping.**
- **An option the command does not have is refused**, and you are told which one. No option is accepted and then ignored.
- **Options with a value are written by name**, such as `algo=prim shape=circle levels=3` for `edit maze` or `from=clipboard` for `selection distribution`.
- **Your own flags.** A letter the built-in list does not use can stand for a group of options: after `/bp custom flag set m algo=prim shape=circle loops=0.2`, `-m` is those three. Manage them with `custom flag list` and `custom flag delete`.
- The editor and the history keep the full form, so a copied command gives the same result for someone else.

### 2.4 Brushes are `/bp tool brush`

A brush binds a click action to the held item, just as a tool does, so both are managed in one place.

| WorldEdit / FAWE | BuildPali |
|---|---|
| `/brush sphere stone 5`, `/br s …` | `/bp tool brush sphere stone 5` |
| `/brush cylinder …`, `/br cyl …` | `/bp tool brush cylinder …` |
| `/brush smooth` `raise` `lower` `gravity` `paint` `set` `clipboard` `extinguish` `erode` `morph`, `/brush apply` | `/bp tool brush <same name>`, `/bp tool apply` |
| A forest of oaks | `/bp tool brush feature minecraft:oak 8 0.1` |
| `/brush splatter stone 5` | `/bp tool brush scatter stone 5 0.5 cells=all edge=5` |
| `/brush butcher`, `/brush dilate`, FAWE `populateschematic` | `/bp tool brush removemobs`, `… fillgaps`, `… scatterclipboard` |
| FAWE `scatter` `spline` `catenary` `surfacespline` `heightmap` `image` `shatter` `line` `sweep` `stencil` `cliff` | `/bp tool brush <same name>` |
| `/size` `/mask` `/material`, FAWE `/transform` | `/bp tool size`, `tool mask`, `tool transform` |
| `/none` | `/bp tool unbind` |
| `/tool tree` `deltree` `lrbuild` `cycler` `info` `repl` `stacker` `floodfill` | `/bp tool bind tree`, `tool bind deletetree`, `tool bind replace` … `/bp tool bind flood` |
| `//sp single/area/recursive` | `/bp tool bind superpickaxe single/area/recursive` |

The full list is in the [Brush Guide](BRUSH_GUIDE.md) and `/bp help tool brush`. Save a brush setup with `custom brush save` and bring it back with `custom brush load`.

### 2.5 Masks and patterns

- `/bp` masks and patterns use Minecraft's own notation with logic and functions added: masks like `above(stone)`, `solid()`, `stone|dirt`; patterns like `weight(3,stone),dirt`, `noise(simplex,stone,dirt,size=10)`, `gradient(y,stone,dirt)`. Typed the WorldEdit way, they are refused with the corrected form; the `we_compat` aliases convert them for you. See [Patterns](../reference/PATTERNS_REFERENCE.md) and [Masks](../reference/MASKS_REFERENCE.md).
- A named value is called with `$name`.
- Global masks are in the `mask` category: `//gmask` → `/bp mask set`, `//gsmask` → `/bp mask source`, `//gtransform` → `/bp mask transform`, `//gtexture` → `/bp mask texture`.

## 3. What is added or different

### 3.1 Editing by asking (AI)

The AI module is in preparation. Use `/bp ai agent "Build a stone arch"` to request a plan. Check it before approving. You can undo the build and connect external tools over MCP. See the [AI guide](AI_AGENT_GUIDE.md).

### 3.2 The same command gives the same result

- Add `seed=` to a random edit to get the same result again: `/bp edit caves 0.4 seed=7`.
- The editor and the history keep the full command, ready to copy into a macro or send to someone.
- `for=(i=1..5)` repeats a line with a changing value, and one undo takes it all back.

### 3.3 Edits that do not stop the server

FAWE works on large edits off the server thread. WorldEdit places everything at once. BuildPali makes each edit a **job**.

- Heavy calculation (shapes, formulas, mazes) runs off the server thread, and blocks are written within a fixed time at the end of each tick.
- Jobs wait in one queue for the whole server. One person's large fill does not hold up someone working elsewhere, and your own edits are applied in the order you sent them. Work whose area is not known in advance, such as undo and paste, waits its turn.
- Control them with `/bp system job status|list|pause|resume|stop|cancel [id|all]`. `stop` keeps what has changed; `cancel` takes it back.
- An edit over the limit asks for confirmation first (`system job confirm`).
- Every edit can be undone, even while it is still running or waiting.

How fast this is compared with FAWE is in the [benchmark](../BENCHMARK.md).

### 3.4 Undo and history

- `history undo [auto|block|selection|all] [times]` also undoes selection changes. The default (`auto`) undoes whatever you did last.
- There is a history list and search (`history list`, `history find`), rollback by area (`history rollback`) and snapshots (`history snapshot …`). WorldEdit snapshots are read from world backups; BuildPali's from areas you saved earlier.
- When several people changed the same block, undo works differently. Say A places stone, B changes it to gold, and A undoes.

| Order | WorldEdit and FAWE | BuildPali |
|---|---|---|
| A undoes | The recorded earlier block is written back, so B's gold is gone | Only A's edit is taken out: B's gold stays |
| Then B undoes | The stone A had undone comes back | The block from before both edits (air) comes back |
| A undoes, then redoes | Overwrites the block | Overwrites it like a new edit; undoing again brings B's gold back |

`history rollback <player>` (FAWE: `//history rollback -u <name>`) works the same way: blocks other people changed afterward stay, and the rollback itself can be undone. When we measured FAWE, its rollback also removed blocks others had placed later and could not be undone with `//undo`; we did not test `//history restore`. BuildPali tells you how many blocks it left alone or overwrote. Changes that are not in the history, such as blocks broken by hand, are not considered.

### 3.5 Selections

Besides the WorldEdit shapes:

- **Combine selections** with `selection union`, `selection intersect` and `selection subtract`; select connected blocks with `selection connected`; draw a lasso with `selection lasso`.
- **Trim to a mask**: `selection trim [mask]` shrinks the box to the matching blocks.
- **Refine any shape**: `selection refine grow|shrink|smooth|distort|box|convex`. Only the selection changes, not the blocks.
- Save a selection with `selection region save`.

### 3.6 And more

- **Editor**: move and rotate with a gizmo, push faces, an editing camera, a block palette and a job monitor. Every action can be written as one `/bp` command and copied. See the [Editor GUI Guide](EDITOR_GUI_GUIDE.md).
- **Generation**: mazes, procedural trees, vanilla features and structures (`generate feature`, `generate structure`), images, heightmaps, color and gradient patterns.
- **Clipboard**: rotation by any angle, scaling, numbered history slots and a paste preview.
- **Aliases, macros, your own flags and pattern presets**, exported together as a pack.
- **Permissions**: one node per category (`buildpali.<category>`). See the [Server Admin Guide](SERVER_ADMIN_GUIDE.md).

## 4. Missing or different

### 4.1 Schematic files

- WorldEdit's `.schem` is read and written, and the older `.schematic` is read. Both need the 3DIO module.
- BuildPali's own format is the vanilla structure file, `.nbt`. Files in WorldEdit's folder (`config/worldedit/schematics`) appear in BuildPali's list as read-only, and `/bp schematic export` writes a `.schem` there.

### 4.2 Left out on purpose

| WorldEdit / FAWE | Why |
|---|---|
| `/delchunks`, FAWE offline region file work | It cannot be undone, and every BuildPali edit must be |
| `//reorder`, `//watchdog` | The job queue does this (3.3) |
| `/world` | Only the world you are in is edited |
| `/drawsel`, WorldEdit CUI | The editor draws the selection itself |
| CraftScripts | Use macros (`/bp custom macro record`, `play`) and aliases (`/bp custom alias`) |
| FAWE history import, web upload and download | There is no web service |
| FAWE `#fullcopy` | It places the whole copy at every block, changing blocks outside the selection. The area cannot be known in advance, which does not fit undo, job size and protected areas. To scatter copies, use `/bp tool brush scatterclipboard <radius> <count> <spacing>` |
| Forge and other Minecraft versions | Only Fabric and one Minecraft version are supported for now |

### 4.3 At a glance

| | WorldEdit / FAWE | BuildPali |
|---|---|---|
| Commands | Hundreds of flat names such as `//set`, `/brush sphere`, `//sp` | All under `/bp <category> <action>` |
| Options | Letters chosen per command | `name=value`; a one-letter flag is short for it and means the same everywhere |
| Brushes | `/brush …` binds to the held item | Bound to the item too, as a kind of tool: `/bp tool brush …` |
| Large edits | FAWE works off the server thread; WorldEdit places everything at once | A job that uses a fixed time per tick and can be paused, resumed or canceled |
| Undo | Edits only | Edits and selection changes, also while an edit is running |
| Screen | Commands and a wand (selection display needs a separate CUI mod) | Commands and an editor; every editor action is one `/bp` command |
| Short names | The commands themselves are short | One full name in the tree; short names are aliases |
