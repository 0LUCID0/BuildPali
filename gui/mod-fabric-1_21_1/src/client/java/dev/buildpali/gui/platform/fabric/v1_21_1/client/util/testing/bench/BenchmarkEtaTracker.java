package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Tracks action bar progress messages and calculates ETA accuracy metrics during benchmarks.
 */
public final class BenchmarkEtaTracker {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-bench");
    private static final Pattern BAR = Pattern.compile("(\\d+)%.*ETA:(--:--|(?:(\\d+):)?(\\d+):(\\d+))");

    /** {ms since the command, progress %, ETA in s or -1 for none}. */
    private static final List<double[]> BARS = Collections.synchronizedList(new ArrayList<>());

    private BenchmarkEtaTracker() {}

    public static void clear() {
        BARS.clear();
    }

    public static void recordActionBar(String messageText, long opStart) {
        var m = BAR.matcher(messageText.replaceAll("§.", ""));
        if (!m.find()) return;
        double eta = m.group(2).equals("--:--") ? -1
            : (m.group(3) == null ? 0 : Integer.parseInt(m.group(3)) * 3600) + Integer.parseInt(m.group(4)) * 60 + Integer.parseInt(m.group(5));
        BARS.add(new double[]{(System.nanoTime() - opStart) / 1e6, Integer.parseInt(m.group(1)), eta});
    }

    public static String etaRow(EditSpeedBenchmark.Step s, double ms) {
        List<double[]> bars;
        synchronized (BARS) {
            bars = new ArrayList<>(BARS);
        }
        double firstEta = -1, lastPct = -1, topPct = 0;
        int back = 0;
        StringBuilder curve = new StringBuilder();
        double nextAt = 0;
        for (double[] b : bars) {
            if (b[0] < nextAt) continue;
            curve.append(String.format(" %.1fs %.0f%% eta %.0f;", b[0] / 1000, b[1], b[2]));
            nextAt = b[0] + 1000;
        }
        LOGGER.info("[Bench] {} {} bars over {} ms:{}", s.engine(), s.name(), String.format("%.0f", ms), curve);
        for (double[] b : bars) {
            if (firstEta < 0 && b[2] >= 0) firstEta = b[0];
            if (b[1] < lastPct) back++;
            lastPct = b[1];
            topPct = Math.max(topPct, b[1]);
        }
        StringBuilder errs = new StringBuilder();
        for (double f : new double[]{0.25, 0.5, 0.75}) {
            double[] shown = null;
            for (double[] b : bars) if (b[0] <= ms * f && b[2] >= 0) shown = b;
            errs.append(String.format(" %8s", shown == null ? "-" : String.format("%+.1f s", shown[2] - (ms - shown[0]) / 1000.0)));
        }
        return String.format("  %-10s %-16s %5d %12s%s %6.0f%% %5d", s.engine(), s.name(), bars.size(),
            firstEta < 0 ? "never" : String.format("%.1f s", firstEta / 1000.0), errs, topPct, back);
    }

    public static double median(double[] v) {
        if (v == null || v.length == 0) return 0;
        int m = v.length / 2;
        return v.length % 2 == 1 ? v[m] : (v[m - 1] + v[m]) / 2;
    }
}

