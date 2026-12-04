package dev.buildpali.core.platform.fabric.v1_21_1.command;
import java.util.ArrayList;
import java.util.List;


/**
 * Navigation limits (raycast reach, thru distance, safe-spot and nearby radii), each overridable by a bp.nav.* system property.
 */
public final class NavConfig {
    private NavConfig() {}

    private static int parseIntProp(String key, int def) {
        String s = System.getProperty(key);
        if (s == null) return def;
        try { return Integer.parseInt(s); } catch (Exception ignored) { return def; }
    }

    public static int getRaycastMax() { return parseIntProp("bp.nav.raycast.max", 256); }
    public static int getThruMaxDist() { return parseIntProp("bp.nav.maxdist", 256); }
    public static int getThruAsyncThreshold() { return parseIntProp("bp.nav.async.threshold", 128); }
    public static int getVerticalSearchDistance() { return parseIntProp("bp.nav.vertical.search", 512); }
    public static int getVerticalDownWindow() { return parseIntProp("bp.nav.vertical.downWindow", 6); }

    public static int getMinSafeRadius() { return parseIntProp("bp.nav.safe.minRadius", 16); }
    public static int getDefaultSafeRadius() { return parseIntProp("bp.nav.safe.defaultRadius", 512); }

    public static int getNearbyHorizontalRadius() { return parseIntProp("bp.nav.nearby.horizRadius", 2); }
    public static int getNearbyVerticalRadiusUp() { return parseIntProp("bp.nav.nearby.vertUp", 2); }
    public static int getNearbyVerticalRadiusDown() { return parseIntProp("bp.nav.nearby.vertDown", 1); }

    // Returns a small ordered horizontal offset array preferring 0, ±1, ±2 ... up to configured radius
    public static int[] getNearbyHorizontalOffsets() {
        int r = getNearbyHorizontalRadius();
        List<Integer> list = new ArrayList<>();
        list.add(0);
        for (int i = 1; i <= r; i++) {
            list.add(i);
            list.add(-i);
        }
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    // Returns a small vertical offsets array preferring same level, then down, then up, then further down/up
    public static int[] getNearbyVerticalOffsets() {
        int up = getNearbyVerticalRadiusUp();
        int down = getNearbyVerticalRadiusDown();
        List<Integer> list = new ArrayList<>();
        list.add(0);
        for (int i = 1; i <= down; i++) list.add(-i);
        for (int i = 1; i <= up; i++) list.add(i);
        // add one more layer if configured
        if (down < up) {
            for (int i = down + 1; i <= up; i++) list.add(-i);
        }
        return list.stream().mapToInt(Integer::intValue).toArray();
    }
}

