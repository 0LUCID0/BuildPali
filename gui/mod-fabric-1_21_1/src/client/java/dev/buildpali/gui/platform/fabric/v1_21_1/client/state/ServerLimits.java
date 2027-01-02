package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The connected server's limits (core EditLimits, answered to a "limits" request): the radius limits by cost, the
 * volume, clipboard and history sizes. The sliders and Ctrl+wheel stop here, so the editor offers what the server
 * will do; before the answer, the server's own defaults.
 */
public final class ServerLimits {

    private static final String KIND = "limits";

    static {
        RegistryIdStore.listen(kind -> {
            // ImGui renders live limits directly every frame; no widget tree rebuild needed.
        });
    }

    private ServerLimits() {}

    /** Asks the server, once per connection (the editor's open asks; a reply already here is kept). */
    public static void request() {
        if (!RegistryIdStore.has(KIND)) RegistryIdStore.request(KIND);
    }

    private static Map<String, Integer> values() {
        Map<String, Integer> m = new HashMap<>();
        List<String> lines = RegistryIdStore.get(KIND);
        for (String l : lines) {
            int eq = l.indexOf('=');
            if (eq <= 0) continue;
            try {
                m.put(l.substring(0, eq).trim(), Integer.parseInt(l.substring(eq + 1).trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return m;
    }

    private static int get(String key, int fallback) {
        Integer v = values().get(key);
        return v != null && v > 0 ? v : fallback;
    }

    /** A brush painted by dragging (terrain, sphere, feature, structure brushes). */
    public static int brushRadius() {
        return get("brush_radius", 64);
    }

    /** A shape placed with one click. */
    public static int shapeRadius() {
        return get("shape_radius", 64);
    }

    public static int biomeRadius() {
        return get("biome_radius", 64);
    }

    /** A search radius around a point (e.g. history find, near remove mobs). */
    public static int searchRadius() {
        return get("search_radius", 128);
    }

    /** A workload-bounded tool radius or count (flood, stacker). */
    public static int workloadRadius() {
        return get("workload_radius", 256);
    }

    public static int maxVolume() {
        return get("max_volume", 10_000_000);
    }

    public static int clipboardMax() {
        return get("clipboard_max", 500_000);
    }

    public static int historyMax() {
        return get("history_max", 20);
    }

    public static int undoMax() {
        return get("undo_max", 20);
    }
}
