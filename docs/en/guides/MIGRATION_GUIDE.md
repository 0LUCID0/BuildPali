# Coming from WorldEdit, FAWE & Axiom

Already fluent in WorldEdit, FAWE, or Axiom? Start building immediately with your existing muscle memory, then adopt BuildPali's unified category grammar and GUI ↔ CLI workflow at your own pace.

---

## 1. Coming from WorldEdit & FAWE

### Day One: Your Commands Just Work (`we_compat`)

BuildPali ships with a built-in **`we_compat`** preset pack enabled by default (automatically disabled if WorldEdit is installed side-by-side):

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

Each time you run a compatibility alias, BuildPali displays the canonical `/bp` command underneath (first 3 times per alias; customize via `/bp system configuration output.alias_expand always|first|off`):

```text
//set 50%stone,50%dirt
→ /bp edit set weight(50,stone),weight(50,dirt)
```

Toggle the preset anytime with `/bp custom preset on we_compat` or `/bp custom preset off we_compat`.

### Category Mapping Cheat Sheet

| WorldEdit / FAWE | BuildPali Category | Canonical Examples |
|---|---|---|
| `//wand`, `//pos1`, `//expand`, `//sel`, `//distr` | `selection` · `tool` | `/bp tool give selection`, `/bp selection expand 10 up`, `/bp selection distribution` |
| `//set`, `//replace`, `//walls`, `//smooth`, `//stack`, `//deform`, `//ores`, `//caves` | `edit` | `/bp edit set`, `/bp edit remap material`, `/bp edit light place`, `/bp edit caves` |
| `//sphere`, `//cyl`, `//pyramid`, `//hsphere` | `generate` | `/bp generate sphere glass 12 -h`, `/bp generate maze`, `/bp generate image` |
| `//copy`, `//cut`, `//paste`, `//rotate`, `//flip`, `//lazycopy` | `clipboard` | `/bp clipboard copy lazy=true`, `/bp clipboard paste -a` |
| `/schem save\|load\|list` | `schematic` | `/bp schematic save`, `/bp schematic export`, `/bp schematic code` |
| `//undo`, `//redo`, `/snapshot`, `//rollback` | `history` | `/bp history undo`, `/bp history branch list`, `/bp history rollback` |
| `/br`, `/none`, `/range`, `/tracemask`, `//sp` | `tool` | `/bp tool brush sphere`, `/bp tool primary`, `/bp tool symmetry` |
| `//drain`, `//fixwater`, `//replacenear`, `/butcher` | `near` | `/bp near drain`, `/bp near fix water`, `/bp near sculpt raise` |
| `//gmask`, `//gsmask`, `//gtransform`, `//gtexture` | `mask` | `/bp mask set`, `/bp mask source`, `/bp mask transform`, `/bp mask texture` |
| `/jumpto`, `/thru`, `/ascend`, `/descend`, `/up` | `navigate` | `/bp navigate jumpto`, `/bp navigate through`, `/bp navigate ascend` |

---

## 2. Coming from Axiom

### Familiar Controls Out of the Box

- **Toggle Editor**: ++rshift++ (automatically switches to ++b++ when Axiom is installed alongside BuildPali).
- **Familiar Workspace**: Left-drag orbit, right-click tool application, dockable/floating panels, Box/Magic/Lasso/Freehand select with boolean Union/Intersect/Subtract, Gizmo move/rotate/scale, Ghost Paste Preview, Blueprint Browser, Saved Views, and Annotations.
- **Schematics**: Export Axiom builds as `.schem` and load them directly via `/bp schematic load` (with `buildpali-3dio`).

### What BuildPali Adds Beyond Visual Editing

| Capability | How BuildPali Works |
|---|---|
| **1:1 GUI ↔ CLI Parity** | Every GUI button, gizmo drag, and brush stroke executes a canonical `/bp` command shown in the status bar—copy it into aliases, macros, or `for=` loops immediately. |
| **Deterministic Reproducibility** | Attach `seed=` to any random pattern, cave, or maze, or loop variations with `for=(i=1..N)` in one undo step. |
| **World Objectification** | `/bp object scan` splits trees and buildings off terrain for arbitrary-angle rotation and species swaps without damaging the ground. |
| **AI Agent & MCP Server** | Plan and approve builds in natural language (`/bp ai`) or connect Claude Desktop/Cursor with scoped trust levels (`/bp ai mcp`). |

---

## Related Guides

- [Installation & 5-Minute Quickstart](GETTING_STARTED.md)
- [Editor GUI Guide](EDITOR_GUI_GUIDE.md)
- [Edit & Mask Guide](EDIT_GUIDE.md)
