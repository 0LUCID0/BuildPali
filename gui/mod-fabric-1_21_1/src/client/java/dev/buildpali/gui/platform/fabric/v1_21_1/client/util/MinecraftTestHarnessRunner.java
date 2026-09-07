package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;

/**
 * 자동화 인게임 마인크래프트 테스트 하네스 러너.
 * JVM 옵션 -Dbuildpali.testHarness=true 가 활성화되었을 때만 작동하여
 * 설정 모달을 자동으로 열고 OpenGL 프레임버퍼 캡처를 수행한 후 안전하게 종료한다.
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

            // 월드가 로드되었거나, 250틱 이상 경과 시(타이틀 화면 폴백)
            boolean readyForModal = (client.world != null && client.player != null) || tickCount >= 250;

            if (readyForModal && !captureStarted) {
                LOGGER.info("[TestHarness] Step 1: Opening BuildPali Settings Modal (world: {}, tick: {})",
                        client.world != null ? "loaded" : "null", tickCount);
                BuildPaliOwoMainScreen.openWithSettingsModal(client);
                captureStarted = true;
                tickCount = 0; // 모달 렌더링 타이머로 리셋
                return;
            }

            if (captureStarted) {
                // 모달 열린 후 40틱(약 2초) 대기하여 3D 월드 및 UI가 완벽히 렌더링된 프레임 캡처
                if (tickCount == 40) {
                    LOGGER.info("[TestHarness] Step 2: Capturing live 3D world + Settings Modal frame...");
                    captureFrame(client, "settings_modal_live_capture.png");
                }

                // 60틱 시점에 테스트 완료 및 클라이언트 정상 종료
                if (tickCount >= 60) {
                    captureDone = true;
                    LOGGER.info("[TestHarness] Step 3: All captures completed successfully! Shutting down client...");
                    client.scheduleStop();
                }
            }
        });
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
            LOGGER.info("[TestHarness] Saved screenshot: {}", outFile.getAbsolutePath());
        } catch (Throwable t) {
            LOGGER.error("[TestHarness] Failed to capture screenshot: " + fileName, t);
        }
    }
}
