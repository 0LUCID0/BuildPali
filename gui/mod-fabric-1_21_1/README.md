# BuildPali GUI (Fabric 1.21.1)

The client editor of BuildPali: a Dear ImGui editor screen over the game viewport, its world overlays and input, and the in-game regression harness.

The package map is in [gui/README.md](../README.md); what each package and file is for lives in the code itself and is listed in the generated [file map](../../docs/files/gui.md). The target screen structure is the [GUI screen spec](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md).

## Design principles

- **Split by reason to change, not by line count.** A class is split when it has more than one reason to change. Size is a review signal (typically 100-300 lines; past ~500, check for mixed responsibilities), not a cap. No pure forwarding layers: if most of a class's methods are one-line delegations, callers reach the owner directly ([docs/STRUCTURE.md](../../docs/STRUCTURE.md), rule 4).
- **GUI and commands have no border.** Every action the editor takes is one `/bp` command sent through the `bp_command` packet (`gui.integration`), so a GUI action can be typed, aliased and recorded like any other command.
- **No allocation in the render loop.** Raycasts and viewport overlays reuse mutable positions and cached vectors.
- **The harness drives screens by ID.** Harness cases open and operate editor screens through `EditorScreenId` and `EditorUiSurface`, not through widget internals, so they survive a change of UI library.

## Entry points

- Client initializer: `GuiClientInitializer` (registered in `fabric.mod.json`).
- The editor screen: `BuildPaliEditorScreen`, opened through `GuiManager`.

## Quick verify

```powershell
.\gradlew.bat :gui:mod-fabric-1_21_1:compileClientJava
.\gradlew.bat :gui:common:test
```
