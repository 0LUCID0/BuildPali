# BuildPali GUI (Fabric 1.21.1)

This module provides the integrated IDE-style editor client for BuildPali, built on top of `owo-lib` UI primitives.

## Architecture & Design Principles

Following the project-wide **SOLID / Single Responsibility Principle (SRP)** and **Level 3 Clean Architecture**:
- **Split by reason to change, not by line count**: a class is split when it has more than one reason to change. Size is a review signal (typical 100–300 lines; past ~500, check for mixed responsibilities), not a cap — a cohesive algorithm may stay longer. No pure forwarding layers: if most of a class's methods are one-line delegations, callers should reach the owner directly (see [docs/STRUCTURE.md](../../docs/STRUCTURE.md), rule 4).
- **View - Presenter / Controller Separation**: UI rendering components (`AiChatView`, `SelectionGrabHandler`) delegate events, data binding, and packet generation to dedicated controllers (`AiChatInputController`, `SelectionGrabDragController`).
- **Zero-Allocation Render Loop**: Raycasting and viewport overlays reuse mutable positions (`BlockPos.Mutable`), cached static unit vectors, and primitive calculations to minimize GC allocation.
- **Dedicated Sub-Managers**: The main window (`BuildPaliOwoMainScreen`) delegates rendering, input routing, modal management, layout building, and lifecycle teardown to dedicated sub-managers.

## Key Subsystems & Package Structure

```text
dev.buildpali.gui.platform.fabric.v1_21_1.client
├── screen/                         # Main screen & modal dialogs
│   ├── BuildPaliOwoMainScreen      # Main IDE container screen (499 lines)
│   ├── MainScreenLayoutBuilder     # Root flow layout & dock container injection
│   ├── MainScreenModalDelegate     # Modal opening, closing, and toggling
│   ├── MainScreenInputCoordinator  # Mouse & keyboard event dispatching
│   ├── MainScreenLifecycleCoordinator # Screen shutdown, perspective restore, state flush
│   ├── EditorCameraFlightHandler   # Editor camera flight & position interpolation
│   ├── DockSplitterHandler         # Left/Right docking width dragging
│   ├── DockNavigationCoordinator   # Left/Right tool/panel context switching
│   ├── BuildPaliModalCoordinator   # Primary modal coordinator
│   ├── CreativeStudioModalCoordinator, ToolModalCoordinator, DialogModalCoordinator # the modals BuildPaliModalCoordinator hands out
│   ├── BlockPatternEntryListView   # Pattern entry list view
│   ├── BlockCatalogGridView        # Block catalog grid view
│   ├── ScreenDimRenderer           # Dimming overlay & modal window renderer
│   ├── modal/                      # Decision & prompt modal screens
│   └── settings/                   # Multi-category modal settings panels
├── view/                           # High-level workspace views
│   ├── AiChatView                  # Pure AI & OmniChat UI layout (286 lines)
│   ├── AiChatInputController       # Chat input, hotkeys & autocomplete controller (123 lines)
│   ├── AiChatMessageStreamBuilder  # Chat stream & quick recommendation chips (55 lines)
│   ├── AiChatMessageCardRenderer   # Chat message card & player head renderer (380 lines)
│   ├── OmniChatChannelView         # Direct message & group channels view (239 lines)
│   ├── BPViewBuilder               # Shared UI component view builder (394 lines)
│   └── BPDropdownBuilder           # Collapsible inline dropdown builder (115 lines)
├── gizmo/                          # 3D In-world handles & gizmos
│   ├── SelectionGrabHandler        # Selection grab event facade & hit testing (253 lines)
│   ├── SelectionGrabDragController # Motion accumulation, transform & packet dispatcher (231 lines)
│   ├── SelectionGrabRayHelper      # Zero-allocation raycasting & line projection (187 lines)
│   ├── SelectionGrabCollisionHandler # Terrain collision detection & overlap modal (144 lines)
│   └── SelectionGrabPreviewHelper  # Ghost & axis preview formatting (151 lines)
├── chat/                           # OmniChat networking & parsers
│   ├── OmniChatManager             # Multi-channel chat manager (467 lines)
│   ├── OmniChatPatternParser       # Chat message pattern matching (108 lines)
│   └── OmniChatPrefixHelper        # Channel prefix & shortcut mapping (95 lines)
├── input/                          # Input routing & gestures
│   ├── GuiInputDispatcher          # Top-level input facade (88 lines)
│   ├── MouseInputRouter            # Pure mouse click, drag, scroll, dolly, orbit
│   ├── KeyboardInputRouter         # Hotkey dispatching & search typing
│   ├── SculptModeHandler           # Real-time world sculpting brush gestures
│   └── inventory/                  # Inventory drag, drop, split handlers
├── state/                          # Shared editor singleton & state hierarchy
│   ├── EditorState                 # Job queue, server execution history, singleton entry (89 lines)
│   ├── EditorToolState             # Active tool, brush parameters, mesh deform, biome paint
│   ├── EditorSelectionState        # Primary selection (Pos1/Pos2), multi-region bounds
│   ├── EditorSettingsState         # Persistent modal settings & resetDefaults()
│   ├── GuiStateManager             # Camera perspective & HUD states
│   └── TabStateManager             # Dock tab configurations & persistence
├── render/                         # Custom world & HUD renderers
│   ├── GuiRenderDispatcher         # Master client render loop
│   ├── GhostBlockRenderer          # Zero-allocation translucent placement ghost preview (490 lines)
│   ├── ClipboardPasteGhostRenderer # Paste wireframe & fill cube renderer (112 lines)
│   ├── SelectionBoxRenderer        # Primary & multi-selection wireframes
│   └── BrushCircleRenderer         # Ground-projected brush radius circle
├── panel/                          # Dockable workspace panels
│   ├── ComponentEditor             # Item component editor panel (422 lines)
│   ├── ItemComponentBindingHelper  # DataComponent load & apply binding (152 lines)
│   ├── DockablePanel               # Abstract dockable panel base
│   └── FunctionalBlocksPanel       # Enchanting, crafting, stonecutting quick panels
└── util/                           # Client utilities
    ├── EditSpeedBenchmark          # Benchmark harness runner (498 lines)
    ├── EditSpeedBenchmarkReport    # Benchmark report generation & file writer (147 lines)
    ├── MacroManager                # Command macro recording & replay
    ├── MirrorModeManager           # Multi-axis reflection operations
    └── ModuleAvailabilityRegistry  # Optional module discovery (AI, Terrain, 3D-IO)
```

## Entry points

- **Keybind flow**: `B` key opens the IDE (`GuiEventHandler`)
- **Main Screen**: `BuildPaliOwoMainScreen` (accessed via `GuiManager.openMainGui()`)

## Quick verify

```powershell
.\gradlew.bat :gui:mod-fabric-1_21_1:compileClientJava --no-daemon
.\gradlew.bat :gui:common:test --no-daemon
```
