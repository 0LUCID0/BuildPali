package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.testing.EditorTestPlan;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.GameRules;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.LOGGER;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.RESULTS;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.activeShard;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.harnessError;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.levelOf;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.phase;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.runCycleWas;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.runTimeWas;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.runWeatherCycleWas;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.waitTicks;

/**
 * Formats and writes the regression report and closing screenshot, then transitions
 * the harness to {@link EditorInteractionTestHarness.Phase#QUIT}.
 */
final class HarnessReportWriter {
    private HarnessReportWriter() {}

    static void writeReport(MinecraftClient client) {
        MinecraftServer timeServer = client.getServer();
        if (timeServer != null && runTimeWas >= 0) {
            timeServer.execute(() -> {
                timeServer.getOverworld().getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(runCycleWas, timeServer);
                timeServer.getOverworld().setTimeOfDay(runTimeWas);
                timeServer.getOverworld().getGameRules().get(GameRules.DO_WEATHER_CYCLE).set(runWeatherCycleWas, timeServer);
            });
        }
        StringBuilder sb = new StringBuilder();
        sb.append("BuildPali Editor Interaction Regression Report\n");
        sb.append("=============================================\n");
        int pass = 0, restoredCount = 0;
        Map<EditorInteractionTestHarness.Level, int[]> perLevel = new EnumMap<>(EditorInteractionTestHarness.Level.class);
        EditorInteractionTestHarness.Level shown = null;
        for (EditorInteractionTestHarness.Result r : RESULTS) {
            EditorInteractionTestHarness.Level level = levelOf(r.name());
            if (level != shown) {
                sb.append("[").append(level.key()).append("]\n");
                shown = level;
            }
            int[] n = perLevel.computeIfAbsent(level, l -> new int[2]);
            n[1]++;
            if (r.applied()) {
                pass++;
                n[0]++;
            }
            if (r.restored()) restoredCount++;
            sb.append(String.format("  %-22s apply=%-5s undo=%-5s  %s%n",
                r.name(), r.applied(), r.restored(), r.detail()));
        }
        sb.append("---------------------------------------------\n");
        for (var e : perLevel.entrySet()) {
            sb.append(String.format("  %-9s: %d / %d%n", e.getKey().key(), e.getValue()[0], e.getValue()[1]));
        }
        sb.append(String.format("  applied  : %d / %d%n", pass, RESULTS.size()));
        sb.append(String.format("  restored : %d / %d (non-destructive)%n", restoredCount, RESULTS.size()));
        if (activeShard != null) {
            sb.append("  shard    : ").append(activeShard).append('\n');
        }
        if (harnessError != null) sb.append("  HARNESS ERROR: ").append(harnessError).append('\n');
        if (RESULTS.isEmpty()) sb.append("  NO CASES RAN\n");

        String text = sb.toString();
        for (String line : text.split("\n")) LOGGER.info("[EditorTest] {}", line);

        try {
            String reportName = EditorTestPlan.reportFileName(
                System.getProperty("buildpali.editorTest.report", ""), activeShard);
            File out = new File(reportName);
            Files.write(out.toPath(), text.getBytes(StandardCharsets.UTF_8));
            LOGGER.info("[EditorTest] report written: {}", out.getAbsolutePath());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] could not write report file: {}", t.toString());
        }

        try {
            NativeImage img = ScreenshotRecorder.takeScreenshot(client.getFramebuffer());
            File shot = new File(EditorTestPlan.screenshotFileName(activeShard));
            img.writeTo(shot);
            img.close();
            LOGGER.info("[EditorTest] screenshot: {}", shot.getAbsolutePath());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] screenshot failed: {}", t.toString());
        }

        phase = EditorInteractionTestHarness.Phase.QUIT;
        waitTicks = 20;
    }
}
