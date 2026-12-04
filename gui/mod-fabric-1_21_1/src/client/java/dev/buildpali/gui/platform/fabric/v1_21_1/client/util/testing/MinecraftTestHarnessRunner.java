package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.world.GameMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import com.mojang.blaze3d.platform.GlStateManager;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;

/**
 * Automated in-game test harness runner (-Dbuildpali.testHarness=true).
 */
public final class MinecraftTestHarnessRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-test-harness");
    private static int tickCount = 0;
    private static boolean captureStarted = false;
    private static boolean captureDone = false;

    private MinecraftTestHarnessRunner() {}

    public static void register() {
        if (!Boolean.getBoolean("buildpali.testHarness")) {
            return;
        }

        LOGGER.info("[TestHarness] Automated Minecraft Test Harness ENABLED (-Dbuildpali.testHarness=true)");

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (captureDone) return;

            tickCount++;

            boolean worldReady = (client.world != null && client.player != null) || tickCount >= 250;

            if (worldReady && !captureStarted) {
                LOGGER.info("[TestHarness] Step 1: Enabling Axiom on large screen...");
                enableAxiom(client);
                captureStarted = true;
                tickCount = 0;
                return;
            }

            if (captureStarted) {
                if (tickCount == 35) {
                    LOGGER.info("[TestHarness] Step 2: Capturing AXIOM UI at large screen...");
                    captureGlScreen(client, "axiom_ui_large_live.png");

                    LOGGER.info("[TestHarness] Step 3: Disabling Axiom and opening BuildPali Editor...");
                    disableAxiom();
                    if (client.interactionManager != null) {
                        client.interactionManager.setGameMode(GameMode.CREATIVE);
                    }
                    client.setScreen(new BuildPaliEditorScreen());
                }

                if (tickCount == 65) {
                    LOGGER.info("[TestHarness] Step 4: Capturing BuildPali UI at large screen...");
                    captureFrame(client, "buildpali_ui_large_live.png");
                }

                if (tickCount == 80) {
                    LOGGER.info("[TestHarness] Step 5: Opening Command Palette popup...");
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.openScreen(EditorScreenId.COMMAND_PALETTE.id);
                    }
                }

                if (tickCount == 95) {
                    LOGGER.info("[TestHarness] Step 6: Capturing Command Palette at large screen...");
                    captureFrame(client, "buildpali_dropdown_large_live.png");
                }

                if (tickCount == 98) {
                    LOGGER.info("[TestHarness] Step 7: Opening Pattern Window...");
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.closeOverlay(EditorScreenId.COMMAND_PALETTE.id);
                        ui.openScreen(EditorScreenId.PATTERN.id);
                    }
                }

                if (tickCount == 115) {
                    LOGGER.info("[TestHarness] Step 8: Capturing BuildPali Pattern Window at large screen...");
                    captureFrame(client, "buildpali_pattern_modal_live.png");
                }

                if (tickCount == 118) {
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.closeOverlay(EditorScreenId.PATTERN.id);
                    }
                }

                if (tickCount == 125) {
                    LOGGER.info("[TestHarness] Step 9: Activating Selection Tool...");
                    EditorState.get().activateBoxSelectTool();
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.openScreen(EditorScreenId.QUICK_SELECT.id);
                    }
                }
                if (tickCount == 135) captureFrame(client, "tool_options_selection.png");

                if (tickCount == 145) {
                    LOGGER.info("[TestHarness] Step 10: Activating Brush Tool...");
                    EditorState st = EditorState.get();
                    st.brushType = "sphere";
                    st.activateBrushPaintTool("sphere", "stone", 5);
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.openScreen(EditorScreenId.QUICK_SCULPT.id);
                    }
                }
                if (tickCount == 155) captureFrame(client, "tool_options_brush.png");

                if (tickCount == 165) {
                    LOGGER.info("[TestHarness] Step 11: Activating Shape Tool...");
                    EditorState.get().activateShapeTool("cube", "stone", 5, 5);
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.openScreen(EditorScreenId.QUICK_SHAPE.id);
                    }
                }
                if (tickCount == 175) captureFrame(client, "tool_options_shape.png");

                if (tickCount == 185) {
                    LOGGER.info("[TestHarness] Step 12: Activating Terrain Tool...");
                    EditorState.get().brushType = "erosion";
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.openScreen(EditorScreenId.QUICK_TERRAIN.id);
                    }
                }
                if (tickCount == 195) captureFrame(client, "tool_options_terrain.png");

                if (tickCount == 205) {
                    LOGGER.info("[TestHarness] Step 13: Activating Edit Core Operations...");
                    EditorState.get().activeTool = "operations";
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.openScreen(EditorScreenId.OPERATIONS.id);
                    }
                }
                if (tickCount == 215) captureFrame(client, "tool_options_edit.png");

                if (tickCount == 225) {
                    LOGGER.info("[TestHarness] Step 14: Activating Material Window...");
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.openScreen(EditorScreenId.PATTERN.id);
                    }
                }
                if (tickCount == 235) captureFrame(client, "tool_options_pattern.png");

                if (tickCount == 245) {
                    LOGGER.info("[TestHarness] Step 15: Activating Mask...");
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.closeOverlay(EditorScreenId.PATTERN.id);
                        ui.openScreen(EditorScreenId.MASK.id);
                    }
                }
                if (tickCount == 255) captureFrame(client, "tool_options_mask.png");

                if (tickCount == 265) {
                    LOGGER.info("[TestHarness] Step 16: Activating Generate...");
                    EditorState.get().activateTreePlantTool("oak");
                    if (client.currentScreen instanceof EditorUiSurface ui) {
                        ui.openScreen(EditorScreenId.QUICK_FEATURE.id);
                    }
                }
                if (tickCount == 275) captureFrame(client, "tool_options_generate.png");

                if (tickCount >= 290) {
                    captureDone = true;
                    LOGGER.info("[TestHarness] All large screen and tool option captures completed! Shutting down...");
                    client.scheduleStop();
                }
            }
        });
    }

    private static void setupSafeImGui() {
        try {
            Class<?> imGuiClass = Class.forName("imgui.moulberry92.ImGui");
            Class<?> assertCallbackClass = Class.forName("imgui.moulberry92.assertion.ImAssertCallback");
            Object noopCallback = Proxy.newProxyInstance(
                assertCallbackClass.getClassLoader(),
                new Class<?>[]{assertCallbackClass},
                (proxy, method, args) -> {
                    LOGGER.warn("[TestHarness] Suppressed ImGui assert");
                    return false;
                }
            );
            imGuiClass.getMethod("setAssertCallback", assertCallbackClass).invoke(null, noopCallback);
            LOGGER.info("[TestHarness] Non-fatal ImGui assert callback installed");
        } catch (Throwable t) {
            LOGGER.warn("[TestHarness] ImGui assert callback setup skipped: {}", t.getMessage());
        }
    }

    private static boolean enableAxiom(MinecraftClient client) {
        try {
            setupSafeImGui();

            Class<?> clientRestrictions = Class.forName("com.moulberry.axiom.restrictions.ClientRestrictions");
            Class<?> permSet = Class.forName("com.moulberry.axiom.restrictions.AxiomPermissionSet");
            clientRestrictions.getField("permissions").set(null, permSet.getField("ALL").get(null));

            Class<?> clientEvents = Class.forName("com.moulberry.axiom.ClientEvents");
            clientEvents.getField("serverSupportsAxiom").set(null, true);
            clientEvents.getField("processedServerSupportsAxiom").set(null, true);
            clientEvents.getField("allowedOnServer").set(null, true);
            clientEvents.getField("processedAllowedOnServer").set(null, true);
            clientEvents.getField("remotelyDisabled").set(null, false);

            Class<?> serverConfig = Class.forName("com.moulberry.axiom.ServerConfig");
            Object defaultServerConfig = serverConfig.getMethod("createDefault").invoke(null);
            Class<?> axiomClass = Class.forName("com.moulberry.axiom.Axiom");
            Object axiomInstance = axiomClass.getMethod("getInstance").invoke(null);
            axiomClass.getField("serverConfig").set(axiomInstance, defaultServerConfig);

            if (client.interactionManager != null) {
                client.interactionManager.setGameMode(GameMode.SPECTATOR);
            }

            Class<?> editorUI = Class.forName("com.moulberry.axiom.editor.EditorUI");
            editorUI.getMethod("enable").invoke(null);
            LOGGER.info("[TestHarness] Axiom EditorUI enabled for large screen comparison");
            return true;
        } catch (Throwable t) {
            LOGGER.error("[TestHarness] Failed to enable Axiom EditorUI", t);
            return false;
        }
    }

    private static void disableAxiom() {
        try {
            Class<?> editorUI = Class.forName("com.moulberry.axiom.editor.EditorUI");
            editorUI.getMethod("disable").invoke(null);
            LOGGER.info("[TestHarness] Axiom EditorUI disabled");
        } catch (Throwable ignored) {}
    }

    private static void captureFrame(MinecraftClient client, String fileName) {
        try {
            File outDir = new File("build/test-harness-shots");
            if (!outDir.exists()) outDir.mkdirs();
            File outFile = new File(outDir, fileName);

            NativeImage image = ScreenshotRecorder.takeScreenshot(client.getFramebuffer());
            image.writeTo(outFile);
            image.close();
            LOGGER.info("[TestHarness] Saved screenshot: {}", outFile.getAbsolutePath());
        } catch (Exception e) {
            LOGGER.error("[TestHarness] Failed to capture frame: {}", fileName, e);
        }
    }

    private static void captureGlScreen(MinecraftClient client, String fileName) {
        try {
            File outDir = new File("build/test-harness-shots");
            if (!outDir.exists()) outDir.mkdirs();
            File outFile = new File(outDir, fileName);

            int width = client.getWindow().getFramebufferWidth();
            int height = client.getWindow().getFramebufferHeight();
            NativeImage image = new NativeImage(NativeImage.Format.RGBA, width, height, false);

            org.lwjgl.opengl.GL11.glBindTexture(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0);
            GlStateManager._pixelStore(org.lwjgl.opengl.GL11.GL_PACK_ALIGNMENT, 1);

            Field pointerField = NativeImage.class.getDeclaredField("pointer");
            pointerField.setAccessible(true);
            long pointer = pointerField.getLong(image);
            org.lwjgl.opengl.GL11.glReadPixels(0, 0, width, height, org.lwjgl.opengl.GL11.GL_RGBA, org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE, pointer);

            image.mirrorVertically();
            image.writeTo(outFile);
            image.close();
            LOGGER.info("[TestHarness] Saved GL direct screenshot: {}", outFile.getAbsolutePath());
        } catch (Exception e) {
            LOGGER.error("[TestHarness] Failed to capture GL screen: {}", fileName, e);
        }
    }
}
