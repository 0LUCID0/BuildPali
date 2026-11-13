package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliPanelDropdownHeader;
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
 * 자동화 인게임 마인크래프트 테스트 하네스 러너.
 * JVM 옵션 -Dbuildpali.testHarness=true 가 활성화되었을 때만 작동하여
 * Axiom 및 BuildPali UI를 인게임에서 실제로 활성화하고 화면을 캡처한 후 종료한다.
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

            // 월드가 로드되었거나, 250틱 이상 경과 시
            boolean worldReady = (client.world != null && client.player != null) || tickCount >= 250;

            if (worldReady && !captureStarted) {
                LOGGER.info("[TestHarness] Step 1: Enabling Axiom on large screen...");
                enableAxiom(client);
                captureStarted = true;
                tickCount = 0;
                return;
            }

            if (captureStarted) {
                // (the edit speed benchmark is -PeditorTest -PeditorTestFlag=bench: EditSpeedBenchmark)

                // Step 2: Axiom 실사 캡처
                if (tickCount == 35) {
                    LOGGER.info("[TestHarness] Step 2: Capturing AXIOM UI at large screen...");
                    captureGlScreen(client, "axiom_ui_large_live.png");

                    LOGGER.info("[TestHarness] Step 3: Disabling Axiom and opening BuildPali Editor...");
                    disableAxiom();
                    if (client.interactionManager != null) {
                        client.interactionManager.setGameMode(GameMode.CREATIVE);
                    }
                    client.setScreen(new BuildPaliOwoMainScreen());
                }

                // Step 4: BuildPali 에디터 대형 화면 캡처
                if (tickCount == 65) {
                    LOGGER.info("[TestHarness] Step 4: Capturing BuildPali UI at large screen...");
                    captureFrame(client, "buildpali_ui_large_live.png");
                }

                // Step 5: BuildPali 드롭다운 오픈 캡처
                if (tickCount == 80) {
                    LOGGER.info("[TestHarness] Step 5: Opening BuildPali dropdown...");
                    BuildPaliPanelDropdownHeader.setDropdownOpen(true);
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.rebuildAllDockTabs();
                    }
                }

                if (tickCount == 95) {
                    LOGGER.info("[TestHarness] Step 6: Capturing BuildPali dropdown open at large screen...");
                    captureFrame(client, "buildpali_dropdown_large_live.png");
                }

                if (tickCount == 98) {
                    LOGGER.info("[TestHarness] Step 7: Opening Pattern Modal...");
                    BuildPaliPanelDropdownHeader.setDropdownOpen(false);
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.modals().openPatternModal();
                    }
                }

                if (tickCount == 115) {
                    LOGGER.info("[TestHarness] Step 8: Capturing BuildPali Pattern Modal at large screen...");
                    captureFrame(client, "buildpali_pattern_modal_live.png");
                }

                if (tickCount == 118) {
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.modals().closePatternModal();
                    }
                }

                // Step 9: Selection Tool Options
                if (tickCount == 125) {
                    LOGGER.info("[TestHarness] Step 9: Activating Selection Tool...");
                    EditorState st = EditorState.get();
                    st.activateBoxSelectTool();
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SELECTION);
                        bpScreen.rebuildAllDockTabs();
                    }
                }
                if (tickCount == 135) {
                    LOGGER.info("[TestHarness] Capturing Selection Tool Options...");
                    captureFrame(client, "tool_options_selection.png");
                }

                // Step 10: Brush Sculpt Options
                if (tickCount == 145) {
                    LOGGER.info("[TestHarness] Step 10: Activating Brush Tool...");
                    EditorState st = EditorState.get();
                    st.brushType = "sphere";
                    st.activateBrushPaintTool("sphere", "stone", 5);
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT);
                        bpScreen.rebuildAllDockTabs();
                    }
                }
                if (tickCount == 155) {
                    LOGGER.info("[TestHarness] Capturing Brush Tool Options...");
                    captureFrame(client, "tool_options_brush.png");
                }

                // Step 11: Shape Stamp Options
                if (tickCount == 165) {
                    LOGGER.info("[TestHarness] Step 11: Activating Shape Tool...");
                    EditorState st = EditorState.get();
                    st.activateShapeTool("cube", "stone", 5, 5);
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP);
                        bpScreen.rebuildAllDockTabs();
                    }
                }
                if (tickCount == 175) {
                    LOGGER.info("[TestHarness] Capturing Shape Tool Options...");
                    captureFrame(client, "tool_options_shape.png");
                }

                // Step 12: Terrain Options
                if (tickCount == 185) {
                    LOGGER.info("[TestHarness] Step 12: Activating Terrain Tool...");
                    EditorState st = EditorState.get();
                    st.brushType = "erosion";
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.TERRAIN);
                        bpScreen.rebuildAllDockTabs();
                    }
                }
                if (tickCount == 195) {
                    LOGGER.info("[TestHarness] Capturing Terrain Tool Options...");
                    captureFrame(client, "tool_options_terrain.png");
                }

                // Step 13: Edit Core / Operations Options
                if (tickCount == 205) {
                    LOGGER.info("[TestHarness] Step 13: Activating Edit Core Operations...");
                    EditorState st = EditorState.get();
                    st.activeTool = "operations";
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                        bpScreen.rebuildAllDockTabs();
                    }
                }
                if (tickCount == 215) {
                    LOGGER.info("[TestHarness] Capturing Edit Core Options...");
                    captureFrame(client, "tool_options_edit.png");
                }

                // Step 14: Material Paint Options
                if (tickCount == 225) {
                    LOGGER.info("[TestHarness] Step 14: Activating Material Paint...");
                    EditorState st = EditorState.get();
                    st.activeTool = "pattern";
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.MATERIAL_PAINT);
                        bpScreen.rebuildAllDockTabs();
                    }
                }
                if (tickCount == 235) {
                    LOGGER.info("[TestHarness] Capturing Material Paint Options...");
                    captureFrame(client, "tool_options_pattern.png");
                }

                // Step 15: Mask Options
                if (tickCount == 245) {
                    LOGGER.info("[TestHarness] Step 15: Activating Mask...");
                    EditorState st = EditorState.get();
                    st.activeTool = "mask";
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.MASK);
                        bpScreen.rebuildAllDockTabs();
                    }
                }
                if (tickCount == 255) {
                    LOGGER.info("[TestHarness] Capturing Mask Options...");
                    captureFrame(client, "tool_options_mask.png");
                }

                // Step 16: Generate Options
                if (tickCount == 265) {
                    LOGGER.info("[TestHarness] Step 16: Activating Generate...");
                    EditorState st = EditorState.get();
                    st.activateTreePlantTool("oak");
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen bpScreen) {
                        bpScreen.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.GENERATE);
                        bpScreen.rebuildAllDockTabs();
                    }
                }
                if (tickCount == 275) {
                    LOGGER.info("[TestHarness] Capturing Generate Options...");
                    captureFrame(client, "tool_options_generate.png");
                }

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
            File outDir = new File("C:/Users/kjm28/.gemini/antigravity/brain/66f18eb3-cb76-4c27-b4b3-561c09c65b3d");
            if (!outDir.exists()) {
                outDir.mkdirs();
            }
            File outFile = new File(outDir, fileName);

            NativeImage img = ScreenshotRecorder.takeScreenshot(client.getFramebuffer());
            img.writeTo(outFile);
            img.close();
            LOGGER.info("[TestHarness] Saved framebuffer screenshot: {}", outFile.getAbsolutePath());
        } catch (Throwable t) {
            LOGGER.error("[TestHarness] Failed to capture framebuffer screenshot: " + fileName, t);
        }
    }

    private static void captureGlScreen(MinecraftClient client, String fileName) {
        try {
            File outDir = new File("C:/Users/kjm28/.gemini/antigravity/brain/66f18eb3-cb76-4c27-b4b3-561c09c65b3d");
            if (!outDir.exists()) {
                outDir.mkdirs();
            }
            File outFile = new File(outDir, fileName);

            int[] wArr = new int[1];
            int[] hArr = new int[1];
            org.lwjgl.glfw.GLFW.glfwGetFramebufferSize(client.getWindow().getHandle(), wArr, hArr);
            int w = wArr[0];
            int h = hArr[0];
            if (w <= 0 || h <= 0) {
                w = client.getWindow().getFramebufferWidth();
                h = client.getWindow().getFramebufferHeight();
            }
            if (w <= 0 || h <= 0) {
                LOGGER.warn("[TestHarness] Framebuffer size invalid: {}x{}", w, h);
                return;
            }

            NativeImage image = new NativeImage(w, h, false);
            Field pointerField = NativeImage.class.getDeclaredField("pointer");
            pointerField.setAccessible(true);
            long pointer = pointerField.getLong(image);

            GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30C.GL_FRAMEBUFFER, 0);
            org.lwjgl.opengl.GL11C.glReadBuffer(org.lwjgl.opengl.GL11C.GL_BACK);
            org.lwjgl.opengl.GL11C.glReadPixels(0, 0, w, h, org.lwjgl.opengl.GL11C.GL_RGBA, org.lwjgl.opengl.GL11C.GL_UNSIGNED_BYTE, pointer);

            image.mirrorVertically();
            image.writeTo(outFile);
            image.close();
            LOGGER.info("[TestHarness] Saved OpenGL screen capture: {} ({}x{})", outFile.getAbsolutePath(), w, h);
        } catch (Throwable t) {
            LOGGER.error("[TestHarness] Failed OpenGL screen capture: " + fileName, t);
        }
    }

}
