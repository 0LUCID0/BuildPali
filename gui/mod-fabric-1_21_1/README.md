# BuildPali GUI (Fabric 1.21.1)

This module now uses an external GUI library (`owo-lib`) for the editor entry screen.

## What changed

- GUI entry switched from vanilla-style `MainGuiScreen` to `AxiomOwoScreen`
- Added dependency:
  - `io.wispforest:owo-lib:0.12.15+1.21`
- Added mod dependency in `fabric.mod.json`:
  - `"owo": ">=0.12.15"`

## Entry points

- Keybind flow: `B` key (registered in `GuiEventHandler`)
- Manager: `GuiManager.openMainGui()`
- Current default screen: `AxiomOwoScreen`

## AXIOM-style command deck

`AxiomOwoScreen` exposes module/category actions from one place.

Core `/bp` category coverage:

- `sel`
- `edit`
- `shape`
- `brush`
- `gen`
- `clip`
- `history`
- `tool`
- `schem`
- `util`
- `macro`
- `args`
- `nav`
- `sys`
- `job`

Module palettes:

- `bp terrain ...`
- `bp ai ...`
- `bp 3dio ...`

It includes:

- category palette buttons (prefilled chat command prefixes)
- one-click quick actions for common workflows
- AXIOM workflow rows (operations/pattern/brush/generate/mask/region/biome)
- AI workflow row (`ai status`, `ai chat ...`, `ai history list`)
- scenario presets row (multi-command starter packs)
- searchable palette row (filter chips + matching command buttons)
- live search box (`TextBoxComponent`) for real-time command filtering
- favorites row (pinned frequent commands)
- recent command strip (last executed commands for fast replay)
- parameter-form rows (block/radius/biome selectors + generated actions)
- parameter form uses `TextBoxComponent` (`block`, `biome`) and `DiscreteSliderComponent` (`radius`)
- generated workflow row (Terraform/Builder/Biome batch from current form values)
- fallback button to open legacy workspace (`MainGuiScreen`)
- execution status row with `Retry Last` and `Retry Failed` actions

Quick actions are mapped to currently registered core command categories to reduce dead-button cases.

## User presets

- `My Presets` row provides 3 user slots.
- `Set1/Set2/Set3` saves the top result of the current filter into that slot.
- Form selections (`block`, `radius`, `biome`) are also persisted.
- Presets are persisted to:
  - `<minecraft-run-dir>/config/buildpali-axiom-presets.json`

## Quick verify

```powershell
cd "C:\Users\kjm28\아무거나\Workspace\projects\buildpali"
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot"
.\gradlew.bat :gui:mod-fabric-1_21_1:compileClientJava
```

## Notes

- Some command categories depend on server-side command registration in `core` module.
- This module now uses external UI primitives through `owo-lib`, not vanilla-only widgets, for the main editor launcher screen.

