package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The world panel's game rules as the server last sent them (core's world-rules receiver calls
 * {@link #set} by reflection), so its levers show where each rule stands. A lever that is flipped
 * shows its new side at once ({@link #assume}); the server's answer then has the last word.
 */
public final class WorldRuleStore {

    private static final Map<String, String> values = new HashMap<>();
    private static long version = 0;

    private WorldRuleStore() {}

    public static synchronized void set(List<String> rules) {
        values.clear();
        if (rules != null) {
            for (String r : rules) {
                int eq = r == null ? -1 : r.indexOf('=');
                if (eq > 0) values.put(r.substring(0, eq), r.substring(eq + 1));
            }
        }
        version++;
    }

    /** Whether {@code rule} is on (a number rule: above 0), or null before the server has said. */
    public static synchronized Boolean on(String rule) {
        String v = values.get(rule);
        if (v == null) return null;
        if (v.equals("true") || v.equals("false")) return v.equals("true");
        try {
            return Integer.parseInt(v) > 0;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** A number rule's value (randomTickSpeed, spawnRadius...), or null before the server has said or for an on/off rule. */
    public static synchronized Integer number(String rule) {
        try {
            return Integer.valueOf(values.get(rule));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Show {@code rule} as {@code value} until the server answers. */
    public static synchronized void assume(String rule, String value) {
        values.put(rule, value);
    }

    /** Bumps on every answer (the harness waits on it). */
    public static synchronized long version() {
        return version;
    }

    /** Returns a sorted snapshot of all game rules reported by the server. */
    public static synchronized Map<String, String> snapshot() {
        return new java.util.TreeMap<>(values);
    }
}
