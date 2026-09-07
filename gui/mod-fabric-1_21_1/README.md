# BuildPali GUI (Fabric 1.21.1)

This module provides the integrated IDE-style editor client for BuildPali, built on top of `owo-lib` UI primitives.

## Architecture & Design Principles

Following the project-wide **SOLID / Single Responsibility Principle (SRP)** refactoring:
- Every class is kept under **500 lines**.
- The main window (`BuildPaliOwoMainScreen`) delegates rendering, input routing, modal management, and lifecycle teardown to dedicated sub-managers.
- Every Java file's declared package strictly matches its directory location on disk.

## Key Subsystems & Package Structure

```text
dev.buildpali.gui.platform.fabric.v1_21_1.client
├── screen/                 # Main screen & modal dialogs
│   ├── BuildPaliOwoMainScreen        # Main IDE container screen (413 lines)
│   ├── MainScreenInputCoordinator    # Mouse & keyboard event dispatching
│   ├── MainScreenLifecycleCoordinator# Screen shutdown, perspective restore, state flush
│   ├── DockSplitterHandler           # Left/Right docking width dragging
│   ├── DockNavigationCoordinator     # Left/Right tool/panel context switching
│   ├── ScreenDimRenderer             # Dimming overlay & modal window renderer
│   ├── modal/                        # Decision & prompt modal screens
│   └── settings/                     # Multi-category modal settings panels
├── input/                  # Input routing & gestures
│   ├── GuiInputDispatcher            # Top-level input facade (88 lines)
│   ├── MouseInputRouter              # Pure mouse click, drag, scroll, dolly, orbit
│   ├── KeyboardInputRouter           # Hotkey dispatching & search typing
│   ├── SculptModeHandler             # Real-time world sculpting brush gestures
│   └── inventory/                    # Inventory drag, drop, split handlers
├── state/                  # Shared editor singleton & state hierarchy
│   ├── EditorState                   # Job queue, server execution history, singleton entry (65 lines)
│   ├── EditorToolState               # Active tool, brush parameters, mesh deform, biome paint
│   ├── EditorSelectionState          # Primary selection (Pos1/Pos2), multi-region bounds
│   ├── EditorSettingsState           # Persistent modal settings & resetDefaults()
│   ├── GuiStateManager               # Camera perspective & HUD states
│   └── TabStateManager               # Dock tab configurations & persistence
├── render/                 # Custom world & HUD renderers
│   ├── GuiRenderDispatcher           # Master client render loop
│   ├── GhostBlockRenderer            # Translucent placement ghost preview
│   ├── SelectionBoxRenderer          # Primary & multi-selection wireframes
│   ├── BrushCircleRenderer           # Ground-projected brush radius circle
│   └── creative/                     # Feature & palette widget renderers
├── panel/                  # Dockable workspace panels
│   ├── DockablePanel                 # Abstract dockable panel base
│   ├── DockablePanelContentRenderer  # Content dispatching (Creative, Monitoring, WorldEditor)
│   └── FunctionalBlocksPanel         # Enchanting, crafting, stonecutting quick panels
└── util/                   # Client utilities
    ├── MacroManager                  # Command macro recording & replay
    ├── MirrorModeManager             # Multi-axis reflection operations
    ├── ModuleAvailabilityRegistry    # Optional module discovery (AI, Terrain, 3D-IO)
    └── ToolPresetManager             # Numeric preset slots (1-9 hotkeys)
```

## Entry points

- **Keybind flow**: `B` key opens the IDE (`GuiEventHandler`)
- **Main Screen**: `BuildPaliOwoMainScreen` (accessed via `GuiManager.openMainGui()`)

## Quick verify

```powershell
.\gradlew.bat :gui:mod-fabric-1_21_1:compileClientJava
.\gradlew.bat test
```
