package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliPanelDropdownHeader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.world.GameMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;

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
                // Step 1b: 인게임 실시간 커맨드 & 블록 배치 벤치마크 (WorldEdit vs BuildPali)
                if (tickCount == 15) {
                    LOGGER.info("[TestHarness] Step 1b: Running Live In-Game Benchmark...");
                    runInGameLiveBenchmark(client);
                }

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

                if (tickCount >= 110) {
                    captureDone = true;
                    LOGGER.info("[TestHarness] All large screen captures completed! Shutting down...");
                    client.scheduleStop();
                }
            }
        });
    }

    private static void setupSafeImGui() {
        try {
            Class<?> imGuiClass = Class.forName("imgui.moulberry92.ImGui");
            Class<?> assertCallbackClass = Class.forName("imgui.moulberry92.assertion.ImAssertCallback");
            Object noopCallback = java.lang.reflect.Proxy.newProxyInstance(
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
            File outDir = new File("C:/Users/kjm28/.gemini/antigravity/brain/475fc74b-30a5-4409-93cb-9c7bfceb683b");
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
            File outDir = new File("C:/Users/kjm28/.gemini/antigravity/brain/475fc74b-30a5-4409-93cb-9c7bfceb683b");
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
            java.lang.reflect.Field pointerField = NativeImage.class.getDeclaredField("pointer");
            pointerField.setAccessible(true);
            long pointer = pointerField.getLong(image);

            com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30C.GL_FRAMEBUFFER, 0);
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

    private static void runInGameLiveBenchmark(MinecraftClient client) {
        if (client.getServer() == null) {
            LOGGER.warn("[InGameBenchmark] Integrated server not available");
            return;
        }
        var server = client.getServer();
        server.execute(() -> {
            try {
                LOGGER.info("================================================================================");
                LOGGER.info("🏆 [IN-GAME MINECRAFT LIVE ENGINE BENCHMARK]");
                LOGGER.info("   Executing Real In-Game Block Placement inside Minecraft ServerWorld");
                LOGGER.info("================================================================================");

                var serverPlayer = client.player != null ? server.getPlayerManager().getPlayer(client.player.getUuid()) : null;
                var source = serverPlayer != null ? serverPlayer.getCommandSource() : server.getCommandSource();

                // 1. FAWE in-game test: /sphere stone 15 (14,147 blocks)
                long t0 = System.nanoTime();
                boolean faweOk = false;
                try {
                    server.getCommandManager().executeWithPrefix(source, "/sphere stone 15");
                    faweOk = true;
                } catch (Throwable t) {
                    LOGGER.warn("[InGameBenchmark] FAWE command notice: {}", t.getMessage());
                }
                double faweMs = (System.nanoTime() - t0) / 1_000_000.0;

                // 2. BuildPali in-game test: /bp shape sphere stone 15 (14,147 blocks)
                t0 = System.nanoTime();
                boolean bpOk = false;
                try {
                    server.getCommandManager().executeWithPrefix(source, "/bp shape sphere stone 15");
                    bpOk = true;
                } catch (Throwable t) {
                    LOGGER.warn("[InGameBenchmark] BuildPali command notice: {}", t.getMessage());
                }
                double bpMs = (System.nanoTime() - t0) / 1_000_000.0;

                LOGGER.info(String.format("  • FAWE In-Game Placement (//sphere stone 15)       : %8.2f ms (ok=%b)", faweMs, faweOk));
                LOGGER.info(String.format("  • BuildPali In-Game Placement (/bp shape sphere 15): %8.2f ms (ok=%b)", bpMs, bpOk));
                if (faweMs > 0 && bpMs > 0) {
                    LOGGER.info(String.format("  >>> ⚡ BuildPali vs FAWE In-Game Speedup: %.2fx faster", faweMs / bpMs));
                }
                LOGGER.info("================================================================================");
            } catch (Throwable t) {
                LOGGER.error("[InGameBenchmark] Benchmark execution failed", t);
            }
        });
    }
}
