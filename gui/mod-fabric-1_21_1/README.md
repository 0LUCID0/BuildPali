# BuildPali GUI (Fabric 1.21.1)

The client editor of BuildPali: a Dear ImGui editor screen over the game viewport, its world overlays and input, and the in-game regression harness.

The package map is in [gui/README.md](../README.md); what each package and file is for lives in the code itself and is listed in the generated [file map](../../docs/files/gui.md). The target screen structure is the [GUI screen spec](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md).

## Design principles

- Class boundaries follow [architecture rule 4](../../docs/STRUCTURE.md#아키텍처-규칙).
- **GUI and commands have no border.** Editor actions and commands share editing operations. The integration layer sends textual commands through `bp_command` and structured operations such as fill through the `op` packet. Local interactions such as moving a panel stay on the client.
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
