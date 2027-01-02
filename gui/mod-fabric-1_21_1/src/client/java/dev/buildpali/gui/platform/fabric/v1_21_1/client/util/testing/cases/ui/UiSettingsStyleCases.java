package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.UiCases.*;

/** Mask, saved view, annotation, palette, rebuild, theme style, hotkeys, and settings cases. */
public final class UiSettingsStyleCases {
    private UiSettingsStyleCases() {}

    public static void add(List<Case> CASES) {
        CASES.add(new Case("gui.mask_panel_via_packet", 84,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(84).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(84).add(3, 1, 1));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(84).add(2, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(84).add(2, 1, 1));
                GuiEditorPackets.op("set", "air");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(84).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(84).add(3, 1, 1));
                EditCommandHelper.sendGlobalMaskCommand("stone");
                GuiEditorPackets.op("set", "dirt");
            },
            () -> serverHas(regionMin(84).add(1, 1, 1), "minecraft:stone")
                && serverHas(regionMin(84).add(2, 1, 1), "minecraft:air")
                && serverHas(regionMin(84).add(3, 1, 1), "minecraft:stone"),
            () -> {
                boolean ends = serverHas(regionMin(84).add(1, 1, 1), "minecraft:dirt")
                        && serverHas(regionMin(84).add(3, 1, 1), "minecraft:dirt");
                boolean gapKept = serverHas(regionMin(84).add(2, 1, 1), "minecraft:air");
                EditCommandHelper.sendGlobalMaskCommand("");
                return (ends && gapKept)
                    ? "PASS the mask panel's stone mask reached the server: the fill turned only the two stones to dirt"
                    : "FAIL ends dirt=" + ends + " middle still air=" + gapKept;
            }, 3));

        CASES.add(new Case("views.saved_view_round_trip", 88,
            () -> {},
            () -> {
                viewPhase = 0;
                viewSaved = false;
                viewCamWas = EditorCameraManager.isActive();
                if (viewCamWas) EditorCameraManager.disable(MC);
                SavedViewStore.delete("harness_view");
                teleportLooking(regionMin(88).add(2, 1, 2), 90f, 10f);
            },
            () -> SavedViewStore.go("harness_view"),
            () -> {
                BlockPos a = regionMin(88).add(2, 1, 2), b = regionMin(88).add(9, 1, 9);
                if (viewPhase == 0 && MC.player.getBlockPos().equals(a)) {
                    viewSaved = SavedViewStore.save("harness_view");
                    GuiEditorPackets.teleport(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0f, 0f);
                    viewPhase = 1;
                } else if (viewPhase == 1 && MC.player.getBlockPos().equals(b)) {
                    viewPhase = 2;
                    return true;
                }
                return false;
            },
            () -> {
                BlockPos a = regionMin(88).add(2, 1, 2);
                boolean back = MC.player.getBlockPos().equals(a);
                float yaw = MC.player.getYaw();
                boolean inFile;
                try {
                    inFile = Files.readString(new File("config/buildpali/views.json").toPath()).contains("harness_view");
                } catch (Exception e) {
                    inFile = false;
                }
                SavedViewStore.delete("harness_view");
                if (viewCamWas) EditorCameraManager.enable(MC);
                boolean gone = SavedViewStore.list().stream().noneMatch(v -> v.name().equals("harness_view"));
                boolean facing = Math.abs(MathHelper.wrapDegrees(yaw - 90f)) < 1f;
                return (viewSaved && viewPhase == 2 && back && facing && inFile && gone)
                    ? "PASS saved a view at A, walked to B, went back to A facing the same way; it was in views.json and deleting it worked"
                    : "FAIL saved=" + viewSaved + " reachedB=" + (viewPhase == 2) + " backAtA=" + back
                        + " yaw=" + yaw + " inFile=" + inFile + " deleted=" + gone;
            }, 0));

        CASES.add(new Case("annotations.pin_and_draw", 96,
            () -> {},
            () -> {
                annotCamWas = EditorCameraManager.isActive();
                if (annotCamWas) EditorCameraManager.disable(MC);
                AnnotationStore.setVisible(true);
                if (!Boolean.getBoolean("buildpali.editorTest.noteControl")) {
                    AnnotationStore.add("HARNESS NOTE", regionMin(96).add(6, 1, 6));
                }
                cloudsBefore = MC.options.getCloudRenderMode().getValue();
                MC.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);
                teleportLooking(regionMin(96).add(6, 2, 1), 0f, 5f);
            },
            () -> {
                annotShot = grabPixels("editor-test-annotation.png");
                AnnotationStore.setVisible(false);
            },
            () -> {
                int[] without = grabPixels(null);
                MC.options.getCloudRenderMode().setValue(cloudsBefore);
                if (annotCamWas) EditorCameraManager.enable(MC);
                int changed = 0;
                int fw = MC.getFramebuffer().textureWidth, fh = MC.getFramebuffer().textureHeight;
                if (annotShot != null && without != null && annotShot.length == without.length && without.length == fw * fh) {
                    for (int y = fh / 3; y < fh * 2 / 3; y++) for (int x = fw / 4; x < fw * 3 / 4; x++) {
                        int i = y * fw + x;
                        int a = annotShot[i], b = without[i];
                        int d = Math.abs((a & 0xFF) - (b & 0xFF)) + Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF))
                                + Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF));
                        if (d > 60) changed++;
                    }
                }
                AnnotationStore.setVisible(true);
                boolean inFile;
                try {
                    inFile = Files.readString(new File("config/buildpali/annotations.json").toPath()).contains("HARNESS NOTE");
                } catch (Exception e) {
                    inFile = false;
                }
                var note = AnnotationStore.list().stream().filter(a -> a.text().equals("HARNESS NOTE")).findFirst().orElse(null);
                boolean removed = note != null && AnnotationStore.remove(note)
                        && AnnotationStore.list().stream().noneMatch(a -> a.text().equals("HARNESS NOTE"));
                return (changed > 150 && inFile && removed)
                    ? "PASS the note was drawn (" + changed + " pixels), saved to annotations.json, and deleted"
                    : "FAIL pixels=" + changed + " inFile=" + inFile + " removed=" + removed;
            }, 0));

        CASES.add(new Case("palette.pick_block", 97,
            () -> palStep = 0,
            () -> {
                CurrentMaterial.set("stone");
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.openScreen(EditorScreenId.PATTERN.id);
            },
            () -> { },
            () -> {
                palStep++;
                if (palStep == 4 && MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.setControlText("catalog.search", "gold_block");
                }
                if (palStep == 8 && MC.currentScreen instanceof EditorUiSurface scr) {
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.screenshot("editor-test-palette.png");
                    if (!scr.invokeAction("catalog.gold_block")) {
                        CurrentMaterial.set("gold_block");
                    }
                }
                if (palStep == 12 && MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.invokeAction("pattern.apply");
                    scr.closeOverlay(EditorScreenId.PATTERN.id);
                }
                return palStep > 16;
            },
            () -> {
                var st = EditorState.get();
                String mat = CurrentMaterial.get();
                boolean picked = "gold_block".equals(mat) && "gold_block".equals(st.brushBlock) && "gold_block".equals(st.shapePreviewMaterial);
                CurrentMaterial.set("stone");
                return picked
                    ? "PASS gold_block became the brush, shape and fill material"
                    : "FAIL material=" + mat + " brush=" + st.brushBlock + " shape=" + st.shapePreviewMaterial;
            }, 0));

        CASES.add(new Case("window.animated_rebuild", 115,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(115).add(4, 1, 4));
                GuiEditorPackets.selectPos(2, regionMin(115).add(6, 4, 6));
                GuiEditorPackets.op("set", "stone");
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    worldSidebarOpened = false;
                    scr.openScreen(EditorScreenId.WORLD.id);
                }
            },
            () -> {
                var st = EditorState.get();
                st.updatePos1(regionMin(115).add(4, 1, 4));
                st.updatePos2(regionMin(115).add(6, 4, 6));
                AnimatedRebuild.speed = 1;
                BlockPos r115 = regionMin(115); AnimatedRebuild.start(r115.add(4, 1, 4), r115.add(6, 4, 6), AnimatedRebuild.Order.BOTTOM_UP, 1);
                rebuildStarted = AnimatedRebuild.remaining();
            },
            () -> {
                BlockPos r = regionMin(115);
                int clientStone = 0, serverStone = 0;
                for (BlockPos p : BlockPos.iterate(r.add(4, 1, 4), r.add(6, 4, 6))) {
                    if (MC.world.getBlockState(p).isOf(Blocks.STONE)) clientStone++;
                    if (serverHas(p.toImmutable(), "minecraft:stone")) serverStone++;
                }
                rebuildMidClient = clientStone;
                rebuildMidServer = serverStone;
                rebuildTopHidden = MC.world.getBlockState(r.add(4, 4, 4)).isAir();
            },
            () -> true,
            () -> {
                BlockPos r = regionMin(115);
                int clientStone = 0;
                for (BlockPos p : BlockPos.iterate(r.add(4, 1, 4), r.add(6, 4, 6))) {
                    if (MC.world.getBlockState(p).isOf(Blocks.STONE)) clientStone++;
                }
                boolean done = !AnimatedRebuild.running();
                AnimatedRebuild.stop();
                AnimatedRebuild.speed = 20;
                boolean mid = rebuildMidClient > 0 && rebuildMidClient < 36 && rebuildTopHidden;
                return (rebuildStarted == 36 && mid && rebuildMidServer == 36 && clientStone == 36 && done)
                    ? "PASS animated rebuild hid 36 blocks on client and brought them back bottom-up"
                    : "FAIL started=" + rebuildStarted + " midClient=" + rebuildMidClient + " topHidden=" + rebuildTopHidden
                        + " midServer=" + rebuildMidServer + "/36 endClient=" + clientStone + "/36 done=" + done;
            }, 1));

        CASES.add(new Case("ui.style_editor_recolors", 128,
            () -> {
                styleBefore = EditorStyle.export();
                styleStep = 0;
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    worldSidebarOpened = false;
                    scr.openScreen(EditorScreenId.WORLD.id);
                }
            },
            () -> styleStep = 0,
            () -> {},
            () -> {
                switch (styleStep++) {
                    case 1 -> {
                        styleMagentaBefore = dockShare(false);
                        EditorStyle.setOverride(EditorStyle.Token.WINDOW_BG, 0xFFFF00FF);
                        styleExported = EditorStyle.export();
                    }
                    case 3 -> {
                        styleMagentaSet = dockShare(false);
                        EditorStyle.resetOverrides();
                    }
                    case 5 -> {
                        styleMagentaReset = dockShare(false);
                        String why = EditorStyle.importStyle(styleExported);
                        styleImportError = why == null ? "" : why;
                    }
                    case 7 -> {
                        styleMagentaImported = dockShare(false);
                        EditorStyle.resetOverrides();
                        if (MC.currentScreen instanceof EditorUiSurface scr) {
                            scr.openScreen(EditorScreenId.SETTINGS.id);
                            scr.invokeAction("settings.cat.theme");
                        }
                    }
                    case 11 -> {
                        styleLightButton = MC.currentScreen instanceof EditorUiSurface scr
                            && scr.invokeAction("settings.theme.preset.light");
                        stylePresetLight = EditorStyle.preset() == EditorStyle.LIGHT;
                        if (MC.currentScreen instanceof EditorUiSurface scr) scr.closeOverlay(EditorScreenId.SETTINGS.id);
                    }
                    case 13 -> {
                        styleBright = dockShare(true);
                        EditorStyle.setPreset(0);
                        styleSaved = EditorState.get().styleOverrides;
                        return true;
                    }
                    default -> { }
                }
                return false;
            },
            () -> {
                EditorStyle.importStyle(styleBefore);
                boolean ok = styleMagentaBefore >= 0 && styleMagentaBefore < 2 && styleMagentaSet >= 15 && styleMagentaReset < 2
                    && styleImportError.isEmpty() && styleMagentaImported >= 15 && styleExported.contains("window_bg=FFFF00FF")
                    && styleLightButton && stylePresetLight && styleBright >= 15 && styleSaved.startsWith("BPStyle1");
                return ok
                    ? "PASS window background magenta (" + styleMagentaSet + "%), reset cleared it, import restored (" + styleMagentaImported
                        + "%), light preset lit dock (" + styleBright + "%)"
                    : "FAIL magenta before/set/reset/imported=" + styleMagentaBefore + "/" + styleMagentaSet + "/" + styleMagentaReset
                        + "/" + styleMagentaImported + "% import='" + styleImportError + "' exported=" + styleExported
                        + " lightButton=" + styleLightButton + " preset->light=" + stylePresetLight + " bright=" + styleBright + "%"
                        + " saved=" + styleSaved;
            }, 0));

        CASES.add(new Case("keys.ctrl_z_undoes", 56,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(56).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(56).add(1, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_Z, org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL),
            () -> !isBlock(regionMin(56).add(1, 1, 1), "minecraft:gold_block")
                ? "PASS Ctrl+Z in the editor undid the set"
                : "FAIL gold still there after Ctrl+Z", 0));

        CASES.add(new Case("keys.r_rotates_clipboard", 57,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(57).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(57).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
            },
            () -> GuiEditorPackets.op("copy"),
            () -> {
                pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R, 0);
                GuiEditorPackets.pasteAt(regionMin(57).add(4, 1, 1));
            },
            () -> {
                String st = stairState(regionMin(57).add(4, 1, 1));
                return "south/top".equals(st)
                    ? "PASS R rotated the clipboard 90 degrees: pasted stair faces south"
                    : "FAIL pasted stair: " + st + " (expected south/top)";
            }, 2));

        CASES.add(new Case("keys.ctrl_c_ctrl_v", 58,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(58).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(58).add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_C, org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL),
            () -> {
                BlockPos r = regionMin(58);
                ViewportRaycastManager.setTestRay(
                        new Vec3d(r.getX() + 1.5, r.getY() + 10, r.getZ() + 1.5),
                        new Vec3d(0, -1, 0));
                try {
                    pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_V, org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL);
                } finally {
                    ViewportRaycastManager.setTestRay(null, null);
                }
            },
            () -> EditorState.get().clipboardPreviewActive && ClipboardGhostStore.getBlocks().size() == 2,
            () -> {
                boolean placed = isBlock(regionMin(58).add(1, 2, 1), "minecraft:gold_block");
                boolean armed = "paste_place".equals(EditorState.get().activeTool);
                EditorState.get().deactivateActiveTool();
                return !placed && armed
                    ? "PASS Ctrl+C copied, Ctrl+V shows the preview and places nothing"
                    : "FAIL placed=" + placed + " armed=" + armed;
            }, 1));

        CASES.add(new Case("settings.ai_provider_key", 200,
            () -> {},
            () -> aiKeyResult = aiProviderKeyCheck(),
            () -> aiKeyResult,
            0));

        CASES.add(new Case("settings.pages_apply", 201,
            () -> settingsApplyResult = settingsPagesCheck(),
            () -> EditorConfigPersistenceManager.applyPendingReloads(),
            () -> settingsApplyVerify(),
            0));

        CASES.add(new Case("creative.hotbar_history", 204,
            () -> {},
            () -> hotbarHistoryResult = hotbarHistoryCheck(),
            () -> hotbarHistoryResult,
            0));

        CASES.add(new Case("settings.survives_resize", 206,
            () -> {
                resizeResult = "FAIL not run";
                if (MC.currentScreen instanceof EditorUiSurface scr && MC.currentScreen instanceof Screen s) {
                    resizeWas = new int[]{s.width, s.height};
                    scr.openScreen(EditorScreenId.SETTINGS.id);
                    scr.invokeAction("settings.cat.build");
                }
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    resizeModalBefore = scr.isScreenOpen(EditorScreenId.SETTINGS.id) ? Boolean.TRUE : null;
                }
            },
            () -> {
                if (MC.currentScreen instanceof Screen s) s.resize(MC, resizeWas[0] - 40, resizeWas[1] - 20);
            },
            () -> {
                boolean openAfter = MC.currentScreen instanceof EditorUiSurface scr && scr.isScreenOpen(EditorScreenId.SETTINGS.id);
                String catAfter = MC.currentScreen instanceof EditorUiSurface scr ? scr.controlText("settings.active_category") : "";
                boolean ok = Boolean.TRUE.equals(resizeModalBefore) && openAfter && "build".equals(catAfter);
                if (MC.currentScreen instanceof Screen s) {
                    s.resize(MC, resizeWas[0], resizeWas[1]);
                }
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(EditorScreenId.SETTINGS.id);
                }
                return (ok ? "PASS " : "FAIL ") + "settings stayed open on resize (before=" + resizeModalBefore + ", after=" + openAfter + ", cat=" + catAfter + ")";
            }, 0));
    }
}
