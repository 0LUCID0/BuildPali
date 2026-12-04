package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure multi-stop gradient ordering logic.
 */
public final class MultiGradientLogic {

    public static final class GradientStop {
        public String blockId;
        public int positionPercent;

        public GradientStop(String blockId, int positionPercent) {
            this.blockId = blockId;
            this.positionPercent = positionPercent;
        }
    }

    private MultiGradientLogic() {}

    /** Filters blank stops and returns block IDs sorted by {@code positionPercent}. */
    public static List<String> buildOrderedStopIds(List<GradientStop> stops) {
        if (stops == null || stops.isEmpty()) return List.of();
        List<GradientStop> filtered = new ArrayList<>();
        for (GradientStop s : stops) {
            if (s != null && s.blockId != null && !s.blockId.isBlank()) {
                filtered.add(s);
            }
        }
        filtered.sort(Comparator.comparingInt(s -> s.positionPercent));
        List<String> ids = new ArrayList<>(filtered.size());
        for (GradientStop s : filtered) ids.add(s.blockId.trim());
        return ids;
    }
}
