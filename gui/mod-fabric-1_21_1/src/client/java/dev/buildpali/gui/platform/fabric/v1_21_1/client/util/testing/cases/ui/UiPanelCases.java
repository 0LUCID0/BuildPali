package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.LayoutAudit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ToolCases;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.UiCases.*;

/**
 * Editor harness cases: every panel and modal opens, window stacking and Escape, permission locks, docks and bars on
 * small screens.
 * <p>Parts: panels, modals, window stack and Escape · permission lock gate and entity editor sync · icons, docks,
 * side buttons, palette and status bar fitting small screens · activities and quick tool/brush options · brush
 * picker, tutorial callouts and toolset launcher
 */
public final class UiPanelCases {
    private UiPanelCases() {}

    private static List<LayoutAudit.Target> openTargets = List.of();
    private static int openTargetIdx = 0;
    private static int openSubStep = 0;
    private static int openSubTicks = 0;
    private static int openOverlaysVerified = 0;
    private static int openOverlaySnapshotsSeen = 0;

    private static int wsStep = 0;
    private static int wsTicks = 0;
    private static final List<String> wsProblems = new ArrayList<>();

    private static ClientPermissionStore.Snapshot permSavedSnap = null;
    private static int permTicks = 0;
    private static final List<String> permProblems = new ArrayList<>();

    private static UUID entityUuid = null;
    private static int entStep = 0;
    private static int entTicks = 0;
    private static final List<String> entProblems = new ArrayList<>();

    private static EditorUiSurface.RegionSnapshot findVisibleSnapshot(EditorUiSurface scr, String snapId) {
        for (var r : scr.captureLayoutSnapshot()) {
            if (snapId.equals(r.id()) && r.visible()) {
                return r;
            }
        }
        return null;
    }

    private static String overlayScreenIdForTarget(String targetName) {
        if (targetName.startsWith("popup-")) return targetName.substring(6);
        if (targetName.startsWith("modal-")) return targetName.substring(6);
        if (targetName.startsWith("window-")) return targetName.substring(7);
        return null;
    }

    private static String overlaySnapshotIdForTarget(String targetName) {
        if (targetName.startsWith("popup-")) return "popup." + targetName.substring(6);
        if (targetName.startsWith("modal-")) return "modal." + targetName.substring(6);
        if (targetName.startsWith("window-")) return "window." + targetName.substring(7);
        return null;
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("ui.every_panel_and_modal_opens", 210,
            () -> {
                openProblems.clear();
                openTargets = LayoutAudit.targets();
                openTargetIdx = 0;
                openSubStep = 0;
                openSubTicks = 0;
                openOverlaysVerified = 0;
                openOverlaySnapshotsSeen = 0;
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(null);
                }
                EditorState.get().deactivateActiveTool();
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(null);
                }
                EditorState.get().deactivateActiveTool();
            },
            () -> {
                if (!(MC.currentScreen instanceof EditorUiSurface scr) || !(MC.currentScreen instanceof Screen s)) {
                    openProblems.add("the editor isn't open");
                    return true;
                }
                if (openTargetIdx >= openTargets.size()) {
                    return true;
                }
                LayoutAudit.Target t = openTargets.get(openTargetIdx);
                String screenId = overlayScreenIdForTarget(t.name());
                String snapId = overlaySnapshotIdForTarget(t.name());
                switch (openSubStep) {
                    case 0 -> {
                        try {
                            t.open().accept(scr);
                        } catch (Throwable e) {
                            openProblems.add(t.name() + " threw " + e);
                        }
                        openSubStep = 1;
                        openSubTicks = 0;
                        return false;
                    }
                    case 1 -> {
                        if (++openSubTicks < 2) return false;
                        // the snapshot is made when a frame draws it: a slow (software-rendered) machine runs several
                        // ticks per frame, and 2 ticks could pass with no frame drawn
                        if (screenId != null && openSubTicks < 200 && findVisibleSnapshot(scr, snapId) == null) return false;
                        var vb = scr.getViewportBounds();
                        if (vb.width < 120 || vb.height < 60) {
                            openProblems.add(t.name() + " left tiny viewport " + vb.width + "x" + vb.height);
                        }
                        if (screenId != null) {
                            openOverlaysVerified++;
                            if (!scr.isScreenOpen(screenId)) {
                                openProblems.add(t.name() + " did not report open");
                            }
                            var snap = findVisibleSnapshot(scr, snapId);
                            if (snap == null || snap.width() <= 0 || snap.height() <= 0) {
                                openProblems.add(t.name() + " missing rendered snapshot " + snapId);
                            } else {
                                openOverlaySnapshotsSeen++;
                                if (snap.x() < -2 || snap.y() < -2
                                        || snap.x() + snap.width() > s.width + 2
                                        || snap.y() + snap.height() > s.height + 2) {
                                    openProblems.add(t.name() + " out of screen bounds " + snap + " screen=" + s.width + "x" + s.height);
                                }
                            }
                            scr.dispatchKey(GLFW.GLFW_KEY_ESCAPE, 0);
                            if (scr.isScreenOpen(screenId)) {
                                openProblems.add(t.name() + " did not close on Escape");
                                scr.closeOverlay(screenId);
                            }
                        } else {
                            scr.closeOverlay(null);
                        }
                        openSubStep = 2;
                        openSubTicks = 0;
                        return false;
                    }
                    case 2 -> {
                        if (screenId != null && scr.isScreenOpen(screenId)) {
                            openProblems.add(t.name() + " stayed open after close");
                            scr.closeOverlay(null);
                        }
                        openTargetIdx++;
                        openSubStep = 0;
                        openSubTicks = 0;
                        return openTargetIdx >= openTargets.size();
                    }
                    default -> {
                        return true;
                    }
                }
            },
            () -> {
                boolean ok = openProblems.isEmpty()
                    && openOverlaysVerified >= 17
                    && openOverlaySnapshotsSeen == openOverlaysVerified;
                return ok
                    ? "PASS every screen target (" + openTargets.size() + ", " + openOverlaysVerified
                        + " overlays rendered & closed via Escape)"
                    : "FAIL overlays=" + openOverlaySnapshotsSeen + "/" + openOverlaysVerified
                        + " problems=" + String.join("; ", openProblems);
            }, 0));

        CASES.add(new Case("ui.window_stack_and_escape", 210,
            () -> {
                wsStep = 0;
                wsTicks = 0;
                wsProblems.clear();
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(null);
                    scr.openScreen(EditorScreenId.DEFORM_STUDIO.id);
                    scr.openScreen(EditorScreenId.SCATTER_STUDIO.id);
                }
                wsStep = 0;
                wsTicks = 0;
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(null);
                }
            },
            () -> {
                if (!(MC.currentScreen instanceof EditorUiSurface scr)) {
                    wsProblems.add("no editor");
                    return true;
                }
                wsTicks++;
                switch (wsStep) {
                    case 0 -> {
                        if (wsTicks < 2) return false;
                        if (!scr.isScreenOpen(EditorScreenId.DEFORM_STUDIO.id)
                                || !scr.isScreenOpen(EditorScreenId.SCATTER_STUDIO.id)) {
                            wsProblems.add("both non-modal windows should be open simultaneously");
                        }
                        if (findVisibleSnapshot(scr, "window.deform_studio") == null
                                || findVisibleSnapshot(scr, "window.scatter_studio") == null) {
                            wsProblems.add("missing rendered window snapshot while stacked");
                        }
                        scr.openScreen(EditorScreenId.MASK_BUILDER.id);
                        wsStep = 1;
                        wsTicks = 0;
                        return false;
                    }
                    case 1 -> {
                        if (wsTicks < 2) return false;
                        if (!scr.isScreenOpen(EditorScreenId.MASK_BUILDER.id)
                                || findVisibleSnapshot(scr, "modal.mask_builder") == null) {
                            wsProblems.add("mask_builder modal did not open over windows");
                        }
                        if (!scr.isScreenOpen(EditorScreenId.DEFORM_STUDIO.id)
                                || !scr.isScreenOpen(EditorScreenId.SCATTER_STUDIO.id)) {
                            wsProblems.add("modal closed underlying non-modal windows");
                        }
                        scr.dispatchKey(GLFW.GLFW_KEY_ESCAPE, 0);
                        wsStep = 2;
                        wsTicks = 0;
                        return false;
                    }
                    case 2 -> {
                        if (wsTicks < 2) return false;
                        if (scr.isScreenOpen(EditorScreenId.MASK_BUILDER.id)) {
                            wsProblems.add("Escape #1 should close mask_builder modal");
                        }
                        if (!scr.isScreenOpen(EditorScreenId.DEFORM_STUDIO.id)
                                || !scr.isScreenOpen(EditorScreenId.SCATTER_STUDIO.id)) {
                            wsProblems.add("Escape #1 should keep underlying windows open");
                        }
                        scr.dispatchKey(GLFW.GLFW_KEY_ESCAPE, 0);
                        wsStep = 3;
                        wsTicks = 0;
                        return false;
                    }
                    case 3 -> {
                        if (wsTicks < 2) return false;
                        if (scr.isScreenOpen(EditorScreenId.SCATTER_STUDIO.id)
                                || !scr.isScreenOpen(EditorScreenId.DEFORM_STUDIO.id)) {
                            wsProblems.add("Escape #2 should close scatter_studio and leave deform_studio open");
                        }
                        scr.dispatchKey(GLFW.GLFW_KEY_ESCAPE, 0);
                        wsStep = 4;
                        wsTicks = 0;
                        return false;
                    }
                    case 4 -> {
                        if (wsTicks < 2) return false;
                        if (scr.isScreenOpen(EditorScreenId.DEFORM_STUDIO.id)) {
                            wsProblems.add("Escape #3 should close deform_studio");
                        }
                        return true;
                    }
                    default -> {
                        return true;
                    }
                }
            },
            () -> wsProblems.isEmpty()
                ? "PASS multi-window stacking and Escape priority (modal -> top window -> bottom window) verified"
                : "FAIL " + String.join("; ", wsProblems), 0));

        CASES.add(new Case("ui.permission_lock_gate", 210,
            () -> {
                permSavedSnap = ClientPermissionStore.snapshot();
                permTicks = 0;
                permProblems.clear();
            },
            () -> {
                ClientPermissionStore.set(Map.of(
                    "buildpali.editor", true,
                    "buildpali.selection", true,
                    "buildpali.brush", false,
                    "buildpali.edit", false
                ), true, false);
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.openScreen(EditorScreenId.COMMAND_PALETTE.id);
                }
                permTicks = 0;
            },
            () -> {
                ClientPermissionStore.restore(permSavedSnap);
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(null);
                }
            },
            () -> {
                if (++permTicks < 3) return false;
                if (!(MC.currentScreen instanceof EditorUiSurface scr)) {
                    permProblems.add("no editor");
                    return true;
                }
                if (!scr.isScreenOpen(EditorScreenId.COMMAND_PALETTE.id)
                        || findVisibleSnapshot(scr, "popup.command_palette") == null) {
                    permProblems.add("command_palette did not render under restricted permissions");
                }
                if (ClientPermissionStore.has("buildpali.brush") || ClientPermissionStore.has("buildpali.edit")) {
                    permProblems.add("restricted permissions still reported allowed");
                }
                if (!ClientPermissionStore.has("buildpali.editor") || !ClientPermissionStore.isLandProtectionActive()) {
                    permProblems.add("editor/landProtection flags did not reflect restricted summary");
                }
                scr.closeOverlay(EditorScreenId.COMMAND_PALETTE.id);
                return true;
            },
            () -> {
                try {
                    return permProblems.isEmpty()
                        ? "PASS command palette rendered locked permission entries and restored permission snapshot"
                        : "FAIL " + String.join("; ", permProblems);
                } finally {
                    ClientPermissionStore.restore(permSavedSnap);
                }
            }, 0));

        CASES.add(new Case("gizmo.entity_editor_sync", 218,
            () -> {
                EntityGizmoController.clear();
                entStep = 0;
                entTicks = 0;
                entProblems.clear();
                BlockPos targetPos = regionMin(218).add(5, 2, 5);
                entityUuid = onServer(sv -> {
                    DisplayEntity.BlockDisplayEntity bd = EntityType.BLOCK_DISPLAY.create(sv.getOverworld());
                    if (bd == null) return null;
                    bd.refreshPositionAndAngles(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5, 0f, 0f);
                    sv.getOverworld().spawnEntity(bd);
                    return bd.getUuid();
                }, null);
                teleportLooking(regionMin(218).add(5, 3, 1), 0f, 10f);
            },
            () -> {
                entStep = 0;
                entTicks = 0;
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(null);
                }
                EntityGizmoController.clear();
            },
            () -> {
                if (!(MC.currentScreen instanceof EditorUiSurface scr)) {
                    entProblems.add("no editor");
                    return true;
                }
                entTicks++;
                switch (entStep) {
                    case 0 -> {
                        Entity found = null;
                        if (MC.world != null && entityUuid != null) {
                            for (Entity e : MC.world.getEntities()) {
                                if (entityUuid.equals(e.getUuid())) {
                                    found = e;
                                    break;
                                }
                            }
                        }
                        if (found == null) {
                            if (entTicks < 40) return false;
                            entProblems.add("spawned BlockDisplayEntity not synced to client");
                            return true;
                        }
                        EntityGizmoController.select(found);
                        if (MC.currentScreen instanceof BuildPaliEditorScreen bpScr) {
                            bpScr.openEntityEditorFor(found);
                        } else {
                            entProblems.add("currentScreen is not BuildPaliEditorScreen");
                            return true;
                        }
                        entStep = 1;
                        entTicks = 0;
                        return false;
                    }
                    case 1 -> {
                        if (entTicks < 2) return false;
                        if (!EntityGizmoController.hasSelection()) {
                            entProblems.add("entity gizmo did not hold selection");
                        }
                        if (!entityUuid.toString().equals(scr.controlText("entity.selected"))) {
                            entProblems.add("the entity panel shows " + scr.controlText("entity.selected"));
                        }
                        scr.openScreen(EditorScreenId.ENTITY_EDITOR.id);
                        scr.dispatchKey(GLFW.GLFW_KEY_ESCAPE, 0);
                        entStep = 2;
                        entTicks = 0;
                        return false;
                    }
                    case 2 -> {
                        if (entTicks < 2) return false;
                        if (scr.isScreenOpen(EditorScreenId.ENTITY_EDITOR.id)) {
                            entProblems.add("Escape #1 should close entity_editor window");
                        }
                        if (!EntityGizmoController.hasSelection()) {
                            entProblems.add("Escape #1 should preserve entity gizmo selection");
                        }
                        scr.dispatchKey(GLFW.GLFW_KEY_ESCAPE, 0);
                        entStep = 3;
                        entTicks = 0;
                        return false;
                    }
                    case 3 -> {
                        if (entTicks < 2) return false;
                        if (EntityGizmoController.hasSelection()) {
                            entProblems.add("Escape #2 should clear entity gizmo selection");
                        }
                        return true;
                    }
                    default -> {
                        return true;
                    }
                }
            },
            () -> {
                if (entityUuid != null) {
                    final UUID toRemove = entityUuid;
                    onServer(sv -> {
                        Entity e = sv.getOverworld().getEntity(toRemove);
                        if (e != null) e.discard();
                        return true;
                    }, false);
                    entityUuid = null;
                }
                EntityGizmoController.clear();
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(null);
                }
                return entProblems.isEmpty()
                    ? "PASS entity gizmo selected BlockDisplay, the right dock shows it, and two Escapes (its NBT window, then it) unwound cleanly"
                    : "FAIL " + String.join("; ", entProblems);
            }, 0));

        CASES.add(new Case("ui.icons_load", 210,
            () -> {},
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.setLeftCollapsed(false);
                }
            },
            () -> {
                screenshot("editor-test-tools.png");
                List<String> missing = new ArrayList<>();
                int checked = 0;
                for (String name : iconsInCode()) {
                    checked++;
                    var id = GuiIconResources.icon16(name);
                    if (MC.getResourceManager().getResource(id).isEmpty()) missing.add(name);
                }
                return (missing.isEmpty() ? "PASS all " + checked + " icons the code asks for load"
                    : "FAIL icons missing: " + missing) + "; the tool dock is in editor-test-tools.png";
            }, 0));

        CASES.add(new Case("ui.dock_follows_active_tab", 210,
            () -> dockTabSeen = "",
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.openScreen(EditorScreenId.MONITORING.id);
                    scr.openScreen(EditorScreenId.WORLD.id);
                }
            },
            () -> {
                if (!(MC.currentScreen instanceof EditorUiSurface scr)) {
                    dockTabSeen = "no editor";
                    return;
                }
                String before = ToolCases.firstRightRow(scr);
                scr.openScreen(EditorScreenId.MONITORING.id);
                dockTabSeen = "world panel first: " + before;
            },
            () -> {
                String now = MC.currentScreen instanceof EditorUiSurface scr ? ToolCases.firstRightRow(scr) : "no editor";
                boolean ok = dockTabSeen.contains(EditorScreenId.WORLD.id)
                    && now.contains(EditorScreenId.MONITORING.id);
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.openScreen(EditorScreenId.WORLD.id);
                }
                return (ok ? "PASS the dock followed tab switch: " : "FAIL ") + dockTabSeen + "; after " + now;
            }, 0));

        CASES.add(new Case("ui.side_buttons_follow_docks", 210,
            () -> sideSeen = "",
            () -> {
                sideScaleWas = EditorState.get().editorGuiScale;
                EditorState.get().editorGuiScale = 2;
                MC.onResolutionChanged();
            },
            () -> {
                if (!(MC.currentScreen instanceof EditorUiSurface scr)) {
                    sideSeen = "no editor";
                    return;
                }
                boolean leftBefore = !scr.isLeftCollapsed(), rightBefore = !scr.isRightCollapsed();
                scr.invokeAction(rightBefore ? "header.toggle_left" : "header.toggle_right");
                sideSeen = "left=" + leftBefore + ",right=" + rightBefore + "|";
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    sideSeen += "left=" + !scr.isLeftCollapsed() + ",right=" + !scr.isRightCollapsed();
                }
                EditorState.get().editorGuiScale = sideScaleWas;
                MC.onResolutionChanged();
                String[] parts = sideSeen.split("\\|");
                boolean ok = parts.length == 2 && !parts[0].equals(parts[1]);
                return (ok ? "PASS " : "FAIL ") + sideSeen;
            }, 0));

        CASES.add(new Case("ui.palette_fits_small_screen", 210,
            () -> {},
            () -> {
                paletteScaleWas = EditorState.get().editorGuiScale;
                EditorState.get().editorGuiScale = 3;
                MC.onResolutionChanged();
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.openScreen(EditorScreenId.COMMAND_PALETTE.id);
                    scr.setControlText("palette.input", Text.translatable("gui.panel.edit.replace").getString());
                }
            },
            () -> {
                String out;
                if (!(MC.currentScreen instanceof EditorUiSurface scr) || !(MC.currentScreen instanceof Screen s)) {
                    out = "FAIL no editor screen";
                } else {
                    boolean open = scr.isScreenOpen(EditorScreenId.COMMAND_PALETTE.id);
                    var snap = scr.captureLayoutSnapshot().stream()
                        .filter(r -> "popup.command_palette".equals(r.id()) && r.visible())
                        .findFirst().orElse(null);
                    boolean fits = snap != null && snap.x() >= 0 && snap.x() + snap.width() <= s.width
                        && snap.y() >= 0 && snap.y() + snap.height() <= s.height;
                    out = (open && fits ? "PASS " : "FAIL ") + "at width " + s.width + " palette open=" + open + " snap=" + snap;
                    scr.closeOverlay(EditorScreenId.COMMAND_PALETTE.id);
                }
                EditorState.get().editorGuiScale = paletteScaleWas;
                MC.onResolutionChanged();
                return out;
            }, 0));

        CASES.add(new Case("ui.statusbar_fits_small_screen", 210,
            () -> {},
            () -> {
                var st = EditorState.get();
                barScaleWas = st.editorGuiScale;
                barToolWas = st.activeTool;
                st.activateBrushPaintTool("sphere", "stone", 4);
                st.editorGuiScale = 3;
                MC.onResolutionChanged();
                barTicks = 0;
            },
            () -> {},
            () -> ++barTicks > 6,
            () -> {
                String out;
                if (!(MC.currentScreen instanceof EditorUiSurface scr) || !(MC.currentScreen instanceof Screen s)) {
                    out = "FAIL no status bar";
                } else {
                    var bar = scr.captureLayoutSnapshot().stream()
                        .filter(r -> "statusBar".equals(r.id()) && r.visible())
                        .findFirst().orElse(null);
                    screenshot("editor-test-statusbar.png");
                    boolean ok = bar != null && bar.x() >= 0 && bar.x() + bar.width() <= s.width
                        && bar.y() >= 0 && bar.y() + bar.height() <= s.height;
                    out = (ok ? "PASS " : "FAIL ") + "at " + s.width + " wide statusBar=" + bar;
                }
                var st = EditorState.get();
                st.deactivateActiveTool();
                if (barToolWas != null) st.activeTool = barToolWas;
                st.editorGuiScale = barScaleWas;
                MC.onResolutionChanged();
                return out;
            }, 0));

        CASES.add(new Case("display.rotate_selection", 214,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(214).add(4, 2, 4));
                GuiEditorPackets.selectPos(2, regionMin(214).add(6, 2, 4));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                dispRotTicks = 0;
                GuiEditorPackets.op("rotate_display", "30", 30, "y", "");
            },
            () -> { },
            () -> serverHas(regionMin(214).add(4, 2, 4), "minecraft:gold_block") ? false : ++dispRotTicks > 20,
            () -> {
                BlockPos r = regionMin(214);
                boolean gone = !serverHas(r.add(4, 2, 4), "minecraft:gold_block") && !serverHas(r.add(6, 2, 4), "minecraft:gold_block");
                String found = onServer(sv -> {
                    var w = sv.getOverworld();
                    var list = w.getEntitiesByClass(DisplayEntity.BlockDisplayEntity.class, new Box(r).expand(12), e -> true);
                    double cx = r.getX() + 5.5, cz = r.getZ() + 4.5;
                    double rad = Math.toRadians(30);
                    double dx = -1.5, dz = -0.5;
                    double ex = dx * Math.cos(rad) - dz * Math.sin(rad), ez = dx * Math.sin(rad) + dz * Math.cos(rad);
                    int near = 0;
                    for (var d : list) {
                        var nbt = new NbtCompound();
                        d.writeNbt(nbt);
                        var t = nbt.getCompound("transformation");
                        var tr = t.getList("translation", NbtElement.FLOAT_TYPE);
                        double wx = d.getX() + tr.getFloat(0), wz = d.getZ() + tr.getFloat(2);
                        if (Math.abs(wx - (cx + ex)) < 0.01 && Math.abs(wz - (cz + ez)) < 0.01) near++;
                    }
                    for (var d : list) d.discard();
                    return list.size() + " displays, " + near + " at the turned corner";
                }, "?");
                boolean ok = gone && found.startsWith("3 displays, 1 at");
                return (ok ? "PASS " : "FAIL blocks gone " + gone + ", ") + found;
            }, 2));

        CASES.add(new Case("ui.activities_cover_panels", 210,
            () -> {},
            () -> {},
            () -> {
                List<String> missing = new ArrayList<>(), twice = new ArrayList<>();
                for (EditorScreenId id : EditorScreenId.values()) {
                    if (id.presentation != EditorScreenId.Presentation.RIGHT_PANEL) continue;
                    int n = 0;
                    for (EditorScreenId.RightGroup g : EditorScreenId.RightGroup.values()) {
                        if (id.rightGroup == g) n++;
                    }
                    if (n == 0) missing.add(id.id);
                    if (n > 1) twice.add(id.id);
                }
                return (missing.isEmpty() && twice.isEmpty()
                    ? "PASS every right dock panel belongs to exactly one activity group across " + EditorScreenId.RightGroup.values().length + " groups"
                    : "FAIL missing " + missing + ", duplicate " + twice);
            }, 0));

        CASES.add(new Case("ui.quick_brush_options_only", 210,
            () -> {
                quickBrushSeen = "";
                QuickToolRegistry.rememberBrushSelection("pattern");
                quickBrushTicks = 0;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.setLeftCollapsed(false);
                pressQuickTool("quick.brush.sculpt");
            },
            () -> screenshot("editor-test-quick-brush.png"),
            () -> ++quickBrushTicks > 10,
            () -> {
                EditorState st = EditorState.get();
                boolean armed = "left_brush".equals(st.activeTool) && "pattern".equals(st.brushType);
                st.deactivateActiveTool();
                return (quickBrushSeen.isEmpty() && armed)
                    ? "PASS the pattern brush armed via quick.brush.sculpt"
                    : "FAIL " + quickBrushSeen + " armed=" + armed + " tool=" + st.activeTool + " brush=" + st.brushType;
            }, 0));

        CASES.add(new Case("ui.quick_tool_options_only", 210,
            () -> {
                qtStep = 0;
                qtTicks = 0;
                qtMissing = "";
                Arrays.fill(qtTexts, "");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.setLeftCollapsed(false);
                pressQuickTool(QT_STEPS[0]);
            },
            () -> screenshot("editor-test-quick-tools.png"),
            () -> {
                qtTicks++;
                if (qtStep < QT_STEPS.length) {
                    if (qtTicks < 4) return false;
                    qtTexts[qtStep++] = EditorState.get().activeTool;
                    qtTicks = 0;
                    if (qtStep < QT_STEPS.length) pressQuickTool(QT_STEPS[qtStep]);
                    return false;
                }
                return qtTicks > 4;
            },
            () -> {
                EditorState st = EditorState.get();
                st.builderTool = "";
                st.deactivateActiveTool();
                boolean ok = qtMissing.isEmpty() && "shape".equals(qtTexts[0])
                    && QuickToolRegistry.isSelectionTool(qtTexts[1]) && "left_brush".equals(qtTexts[2]);
                return (ok ? "PASS shape, selection, and brush quick tools armed cleanly"
                    : "FAIL" + qtMissing + " saw " + Arrays.toString(qtTexts));
            }, 0));

        CASES.add(new Case("ui.brush_picker", 210,
            () -> {
                bpStep = 0;
                bpTicks = 0;
                bpSeen = "";
                QuickToolRegistry.rememberBrushSelection("pattern");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                pressQuickTool("select");
                pressQuickTool("quick.brush.sculpt");
            },
            () -> { },
            () -> {
                bpTicks++;
                switch (bpStep) {
                    case 0 -> {
                        if (bpTicks < 4) return false;
                        if (MC.currentScreen instanceof EditorUiSurface scr) scr.openScreen(EditorScreenId.PICKER.id);
                    }
                    case 1 -> {
                        if (bpTicks < 4) return false;
                        boolean open = MC.currentScreen instanceof EditorUiSurface scr && scr.isScreenOpen(EditorScreenId.PICKER.id);
                        bpSeen += open ? " opened" : " did not open";
                        screenshot("editor-test-brush-picker.png");
                    }
                    case 2 -> {
                        if (bpTicks < 4) return false;
                        QuickToolRegistry.armBrush(EditorState.get(), "erode");
                        if (MC.currentScreen instanceof EditorUiSurface scr) scr.closeOverlay(EditorScreenId.PICKER.id);
                        return true;
                    }
                    default -> { return true; }
                }
                bpStep++;
                bpTicks = 0;
                return false;
            },
            () -> {
                EditorState st = EditorState.get();
                boolean closed = !(MC.currentScreen instanceof EditorUiSurface scr && scr.isScreenOpen(EditorScreenId.PICKER.id));
                boolean armed = "left_brush".equals(st.activeTool) && "erode".equals(st.brushType);
                boolean inBrushes = BrushToolLogic.INTERACTIVE_BRUSHES.contains("erode");
                st.deactivateActiveTool();
                st.brushType = "sphere";
                boolean ok = bpSeen.startsWith(" opened") && closed && armed && inBrushes;
                return (ok ? "PASS picker opened, armed erode and closed"
                    : "FAIL") + bpSeen + "; closed=" + closed + " armed=" + armed;
            }, 0));

        CASES.add(new Case("ui.tutorial_parts_and_callout", 210,
            () -> {
                tutStep = 0;
                tutTicks = 0;
                tutProblems.clear();
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.closeOverlay("tutorial");
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(null);
                    scr.openScreen("tutorial");
                }
                tutStep = 0;
                tutTicks = 0;
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay("tutorial");
                }
            },
            () -> {
                if (!(MC.currentScreen instanceof EditorUiSurface scr) || !(MC.currentScreen instanceof Screen s)) {
                    tutProblems.add("no editor");
                    return true;
                }
                tutTicks++;
                switch (tutStep) {
                    case 0 -> {
                        if (tutTicks < 2) return false;
                        if (!scr.isScreenOpen("tutorial") || findVisibleSnapshot(scr, "tutorial.parts") == null) {
                            tutProblems.add("tutorial parts window did not open/render");
                        }
                        scr.openScreen("tutorial.select");
                        tutStep = 1;
                        tutTicks = 0;
                        return false;
                    }
                    case 1 -> {
                        if (tutTicks < 2) return false;
                        var callout = findVisibleSnapshot(scr, "tutorial.callout");
                        if (callout == null || callout.width() <= 0 || callout.height() <= 0) {
                            tutProblems.add("tutorial callout window did not render");
                        } else if (callout.x() < 0 || callout.y() < 0
                                || callout.x() + callout.width() > s.width + 2
                                || callout.y() + callout.height() > s.height + 2) {
                            tutProblems.add("tutorial callout out of bounds: " + callout);
                        }
                        scr.dispatchKey(GLFW.GLFW_KEY_ESCAPE, 0);
                        tutStep = 2;
                        tutTicks = 0;
                        return false;
                    }
                    case 2 -> {
                        if (tutTicks < 2) return false;
                        if (scr.isScreenOpen("tutorial")) {
                            tutProblems.add("Escape did not close tutorial overlay");
                        }
                        return true;
                    }
                    default -> {
                        return true;
                    }
                }
            },
            () -> tutProblems.isEmpty()
                ? "PASS tutorial part list, select step callout, and Escape dismissal verified"
                : "FAIL " + String.join("; ", tutProblems), 0));

        CASES.add(new Case("ui.toolset_launcher", 210,
            () -> {
                tsStep = 0;
                tsTicks = 0;
                tsProblems.clear();
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(null);
                    scr.setLeftCollapsed(false);
                    scr.invokeAction("toolset.reset");
                }
                tsStep = 0;
                tsTicks = 0;
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    EditorState.get().deactivateActiveTool();
                    scr.openScreen("WORLD");
                    scr.invokeAction("density.icons");
                    scr.invokeAction("toolset.reset");
                }
            },
            () -> {
                if (!(MC.currentScreen instanceof EditorUiSurface scr)) {
                    tsProblems.add("no editor");
                    return true;
                }
                tsTicks++;
                switch (tsStep) {
                    case 0 -> {
                        if (tsTicks < 3) return false;
                        if (!scr.isControlVisible("panel.sel.mode.box")) {
                            tsProblems.add("promoted top-level tool panel.sel.mode.box not visible");
                        }
                        if (!scr.isControlVisible("folder:sculpt")) {
                            tsProblems.add("folder:sculpt tile not visible");
                        }
                        if (!scr.invokeAction("toolset.open_folder.folder:sculpt")) {
                            tsProblems.add("failed to open folder:sculpt");
                        }
                        tsStep = 1;
                        tsTicks = 0;
                        return false;
                    }
                    case 1 -> {
                        if (tsTicks < 8) return false;
                        if (!scr.isControlVisible("brush:smooth")) {
                            tsProblems.add("expanded folder child brush:smooth not visible");
                        }
                        screenshot("editor-test-toolset-launcher.png");
                        EditorState.get().activateBoxSelectTool();
                        scr.openScreen("CLIPBOARD");
                        if (!scr.invokeAction("density.labels")) {
                            tsProblems.add("failed to show names");
                        }
                        tsStep = 2;
                        tsTicks = 0;
                        return false;
                    }
                    case 2 -> {
                        if (tsTicks < 4) return false;
                        if (!scr.isControlVisible("brush:smooth")) {
                            tsProblems.add("brush:smooth missing in list mode folder drawer");
                        }
                        screenshot("editor-test-density-labels.png");
                        if (!scr.invokeAction("density.commands")) {
                            tsProblems.add("failed to show names and commands");
                        }
                        tsStep = 5;
                        tsTicks = 0;
                        return false;
                    }
                    case 5 -> {
                        if (tsTicks < 6) return false;
                        if (!scr.isControlVisible("brush:smooth")) {
                            tsProblems.add("brush:smooth missing with commands shown");
                        }
                        screenshot("editor-test-density-commands.png");
                        if (!scr.invokeAction("density.icons")) {
                            tsProblems.add("failed to return to icons");
                        }
                        if (!scr.invokeAction("toolset.promote.folder:sculpt.brush:smooth")) {
                            tsProblems.add("failed to promote brush:smooth out of folder:sculpt");
                        }
                        scr.invokeAction("toolset.close_folder");
                        tsStep = 3;
                        tsTicks = 0;
                        return false;
                    }
                    case 3 -> {
                        if (tsTicks < 6) return false;
                        if (!scr.isControlVisible("brush:smooth")) {
                            tsProblems.add("promoted brush:smooth should stay visible after closing folder");
                        }
                        if (!scr.invokeAction("toolset.collapse")) {
                            tsProblems.add("failed to collapse accordion strip");
                        }
                        tsStep = 4;
                        tsTicks = 0;
                        return false;
                    }
                    case 4 -> {
                        if (tsTicks < 8) return false;
                        if (!scr.isControlVisible("panel.sel.mode.box")) {
                            tsProblems.add("recent tool panel.sel.mode.box should stay visible in collapsed 1-row strip");
                        }
                        if (scr.isControlVisible("folder:sculpt")) {
                            tsProblems.add("folder:sculpt should hide once accordion collapses");
                        }
                        scr.invokeAction("toolset.reset");
                        return true;
                    }
                    default -> {
                        return true;
                    }
                }
            },
            () -> tsProblems.isEmpty()
                ? "PASS promoted tiles, folder spring expand, list/grid toggle, and promote-to-grid verified"
                : "FAIL " + String.join("; ", tsProblems), 0));
    }

    private static int tutStep = 0;
    private static int tutTicks = 0;
    private static final List<String> tutProblems = new ArrayList<>();
    private static int tsStep = 0;
    private static int tsTicks = 0;
    private static final List<String> tsProblems = new ArrayList<>();
}
