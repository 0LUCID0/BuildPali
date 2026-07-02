/**
 * {{dev.buildpali.gui}}
 *
 * <h2>📦 GUI Module (Client-side UI)</h2>
 * <p><strong>Minecraft Fabric client-side GUI framework</strong> | Java 21 | Render thread
 *
 * <h3>📁 Sub-packages</h3>
 * <ul>
 * <li><strong>editor/</strong> - Editor tools & toolbox panels
 *   <ul>
 *   <li>Tool selection, hotkeys, inspector
 *   </ul>
 * <li><strong>fabric/</strong> - Fabric mod integration (event handlers, initialization)
 * <li><strong>integration/</strong> - Cross-module integration (command builders, event routing)
 * <li><strong>panels/</strong> - Feature panels (Ai, Clipboard, History, I/O, Selection, Settings, Shape, Terrain)
 * <li><strong>platform/</strong> - Fabric platform-specific implementations
 *   <ul>
 *   <li>client/ - Client rendering, screen management
 *   <li>client/camera/ - Camera position & orientation control
 *   <li>client/contextmenu/ - Right-click context menu system
 *   <li>client/creative/ - Creative mode inventory integration
 *   <li>client/docking/ - Dockable panel manager (drag, resize, float)
 *   <li>client/i18n/ - Localization & translations
 *   <li>client/input/ - Keyboard & mouse input handling
 *   <li>client/inventory/ - Inventory UI overlay
 *   <li>client/layout/ - Layout engine (panels, rows, columns)
 *   <li>client/lifecycle/ - Screen open/close lifecycle
 *   <li>client/menu/ - Menu bar & menus
 *   <li>client/mixin/ - Fabric mixins for Minecraft classes
 *   <li>client/render/ - Rendering utilities & mesh builders
 *   <li>client/screen/ - Main screen & subscreens
 *   <li>client/state/ - GUI state management
 *   <li>client/tab/ - Tab system for multi-panel views
 *   <li>client/ui/ - UI theme, colors, animations
 *   </ul>
 * <li><strong>widgets/</strong> - Reusable UI widgets (Button, Dropdown, TextInput, Slider, etc.)
 * </ul>
 *
 * <h3>🎯 Purpose</h3>
 * <p>Complete client-side GUI system for BuildPali:
 * - Dockable panel interface (like professional editors)
 * - Feature-specific panels (shape, selection, clipboard, etc.)
 * - Real-time rendering & camera control
 * - Input handling & hotkey system
 * - Theme customization & internationalization</p>
 *
 * <h3>⚙️ Key Classes</h3>
 * <ul>
 * <li><code>GuiManager</code> — Main GUI toggle facade ({@link dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen} opener)
 * <li><code>UIThemeManager</code> — Color scheme &amp; theme system
 * </ul>
 *
 * <p>See {@code docs/guides/gui-development/AXIOM_UNIFICATION_PLAN.md} for the
 * migration roadmap. The legacy {@code MainGuiScreen}/{@code BasePanel} and
 * the vanilla {@code BuildPaliGuiScreen} entry screen have been removed;
 * {@code BuildPaliOwoMainScreen} is now the single top-level screen and
 * internally reuses the {@code DockablePanel} docking infrastructure for the
 * remaining hosted panels.</p>
 *
 */
package dev.buildpali.gui;
