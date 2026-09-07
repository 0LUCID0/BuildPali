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

            // 월드가 로드되었거나, 250틱 이상 경과 시
            boolean worldReady = (client.world != null && client.player != null) || tickCount >= 250;

            if (worldReady && !captureStarted) {
                LOGGER.info("[TestHarness] Step 0: Capturing raw 3D world frame...");
                captureFrame(client, "raw_world_live.png");
                
                LOGGER.info("[TestHarness] Step 1: Opening BuildPali Editor Main Screen");
                client.setScreen(new BuildPaliOwoMainScreen());
                captureStarted = true;
                tickCount = 0;
                return;
            }

            if (captureStarted) {
                // 에디터 메인 화면이 렌더링된 후 캡처 (중앙 뷰포트 레거시 검은 화면 여부 검증)
                if (tickCount == 30) {
                    LOGGER.info("[TestHarness] Step 2: Capturing Editor Main Screen (central viewport test)...");
                    captureFrame(client, "editor_main_screen_live.png");

                    LOGGER.info("[TestHarness] Step 3: Opening Settings Modal on top of editor...");
                    if (client.currentScreen instanceof BuildPaliOwoMainScreen mainScreen) {
                        mainScreen.openSettingsModal();
                    }
                }

                // 모달 렌더링 후 캡처
                if (tickCount == 60) {
                    LOGGER.info("[TestHarness] Step 4: Capturing Settings Modal on live world...");
                    captureFrame(client, "settings_modal_live_capture.png");
                }

                // 80틱 시점에 테스트 완료 및 클라이언트 정상 종료
                if (tickCount >= 80) {
                    captureDone = true;
                    LOGGER.info("[TestHarness] All captures completed successfully! Shutting down client...");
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
