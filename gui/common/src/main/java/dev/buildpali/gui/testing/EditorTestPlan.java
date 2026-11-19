package dev.buildpali.gui.testing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Pure-logic planner for splitting the in-game editor regression harness into
 * domain suites ({@code -PeditorTestSuite=...}) and deterministic contiguous
 * shards ({@code -PeditorTestShard=k/N}).
 *
 * <p>Contiguous slicing preserves intra-level execution order, and cut points
 * snap to nearby case-prefix boundaries so dependent adjacent cases (such as
 * {@code schem.browser_folder_pick} and its neighbours) stay in the same shard.</p>
 */
public final class EditorTestPlan {

    private static final int PREFIX_SNAP_WINDOW = 6;

    private EditorTestPlan() {}

    /** Logical domain suites for targeted in-game regression runs. */
    public enum Suite {
        CONTRACT("contract",
                "commands.", "help.", "ui.icons_load", "ui.activities_cover_panels"),
        CORE_EDIT("core-edit",
                "edit.", "selection.", "sel.", "history.", "mask.", "pattern.",
                "state.", "block.", "blockentity.", "physics.", "light.", "sync.",
                "object.", "ghost.", "builder.", "wand.", "display."),
        GEN_BRUSH("gen-brush",
                "brush.", "shape.", "gen.", "tool.", "tools.", "fawe.", "biome.", "bench."),
        SCHEM_CLIP("schem-clip",
                "schem.", "clipboard.", "clip.", "format.", "nbt.", "entities."),
        WORLD_UTIL("world-util",
                "util.", "world.", "chat.", "cmd.", "sys.", "alias.", "perm.", "chunk.",
                "mods.", "pack.", "axiom.", "face.", "fps.", "jobs.", "doc.", "capabilities."),
        AI_MCP("ai-mcp",
                "mcp.", "gen.ai_", "settings.ai_"),
        UI_INTERACTION("ui-interaction",
                "ui.", "gui.", "gizmo.", "mouse.", "camera.", "views.", "keys.", "viewport.",
                "window.", "palette.", "annotations.", "settings.", "creative."),
        TOOL_SWEEP("tool-sweep",
                "row.");

        private final String key;
        private final String[] matchers;

        Suite(String key, String... matchers) {
            this.key = key;
            this.matchers = matchers;
        }

        public String key() {
            return key;
        }

        public boolean matches(String caseName) {
            if (caseName == null || caseName.isEmpty()) {
                return false;
            }
            for (String m : matchers) {
                if (m.endsWith(".") || m.endsWith("_")) {
                    if (caseName.startsWith(m)) {
                        return true;
                    }
                } else if (caseName.equals(m)) {
                    return true;
                }
            }
            return false;
        }

        public static Suite fromKey(String raw) {
            if (raw == null) {
                return null;
            }
            String normalized = raw.trim().toLowerCase(Locale.ROOT).replace('_', '-');
            for (Suite s : values()) {
                if (s.key.equals(normalized)) {
                    return s;
                }
            }
            return null;
        }

        public static String availableKeys() {
            StringBuilder sb = new StringBuilder();
            Suite[] all = values();
            for (int i = 0; i < all.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append(all[i].key);
            }
            return sb.toString();
        }
    }

    /** 1-based shard specification {@code index/total}. */
    public static final class ShardSpec {
        private final int index;
        private final int total;

        public ShardSpec(int index, int total) {
            if (total < 1) {
                throw new IllegalArgumentException("shard total must be >= 1, got " + total);
            }
            if (index < 1 || index > total) {
                throw new IllegalArgumentException(
                        "shard index must be in 1.." + total + ", got " + index);
            }
            this.index = index;
            this.total = total;
        }

        public int index() {
            return index;
        }

        public int total() {
            return total;
        }

        public String label() {
            return index + "of" + total;
        }

        @Override
        public String toString() {
            return index + "/" + total;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ShardSpec other)) return false;
            return index == other.index && total == other.total;
        }

        @Override
        public int hashCode() {
            return Objects.hash(index, total);
        }
    }

    /**
     * Parses a comma-separated list of suite keys (e.g. {@code "contract,ai-mcp"}).
     *
     * @throws IllegalArgumentException if any token does not match a known {@link Suite}
     */
    public static Set<Suite> parseSuites(String csv) {
        if (csv == null || csv.trim().isEmpty()) {
            return Collections.emptySet();
        }
        Set<Suite> result = EnumSet.noneOf(Suite.class);
        for (String part : csv.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;
            Suite suite = Suite.fromKey(trimmed);
            if (suite == null) {
                throw new IllegalArgumentException(
                        "unknown test suite '" + trimmed + "' (" + Suite.availableKeys() + ")");
            }
            result.add(suite);
        }
        return result;
    }

    /** Returns {@code true} if {@code caseName} matches any suite in {@code suites}. */
    public static boolean matchesAnySuite(String caseName, Set<Suite> suites) {
        if (suites == null || suites.isEmpty()) {
            return true;
        }
        for (Suite suite : suites) {
            if (suite.matches(caseName)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Parses {@code "k/N"} (1-based). Returns {@code null} when input is null or blank.
     *
     * @throws IllegalArgumentException if the format is invalid or out of range
     */
    public static ShardSpec parseShard(String spec) {
        if (spec == null || spec.trim().isEmpty()) {
            return null;
        }
        String trimmed = spec.trim();
        int slash = trimmed.indexOf('/');
        if (slash <= 0 || slash >= trimmed.length() - 1 || trimmed.indexOf('/', slash + 1) >= 0) {
            throw new IllegalArgumentException(
                    "invalid shard '" + trimmed + "' (expected <index>/<total>, e.g. 1/4)");
        }
        try {
            int index = Integer.parseInt(trimmed.substring(0, slash).trim());
            int total = Integer.parseInt(trimmed.substring(slash + 1).trim());
            return new ShardSpec(index, total);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "invalid shard '" + trimmed + "' (expected integers <index>/<total>)", e);
        }
    }

    /**
     * Computes contiguous shard boundaries {@code cuts[0..total]} over {@code items}
     * such that {@code cuts[0] == 0}, {@code cuts[total] == items.size()}, and each
     * interior cut snaps to a nearby case-prefix boundary when possible so related
     * adjacent cases stay together.
     */
    public static <T> int[] computeShardCuts(List<T> items, int total, Function<T, String> nameFn) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(nameFn, "nameFn");
        if (total < 1) {
            throw new IllegalArgumentException("total must be >= 1");
        }
        int n = items.size();
        int[] cuts = new int[total + 1];
        cuts[0] = 0;
        cuts[total] = n;
        if (total == 1 || n == 0) {
            Arrays.fill(cuts, 1, total + 1, n);
            return cuts;
        }

        for (int s = 1; s < total; s++) {
            int ideal = (int) Math.round((double) n * s / total);
            int minCut = cuts[s - 1];
            int maxCut = n;
            // Ensure remaining shards can still have items if n >= total
            if (n >= total) {
                minCut = Math.max(minCut + 1, cuts[s - 1]);
                maxCut = Math.min(n - (total - s), n);
            }
            ideal = Math.max(minCut, Math.min(maxCut, ideal));
            cuts[s] = snapToPrefixBoundary(items, nameFn, ideal, minCut, maxCut);
        }
        return cuts;
    }

    private static <T> int snapToPrefixBoundary(
            List<T> items, Function<T, String> nameFn, int ideal, int minCut, int maxCut) {
        if (ideal <= 0 || ideal >= items.size()) {
            return ideal;
        }
        if (isPrefixBoundary(items, nameFn, ideal)) {
            return ideal;
        }
        for (int delta = 1; delta <= PREFIX_SNAP_WINDOW; delta++) {
            int forward = ideal + delta;
            if (forward <= maxCut && isPrefixBoundary(items, nameFn, forward)) {
                return forward;
            }
            int backward = ideal - delta;
            if (backward >= minCut && isPrefixBoundary(items, nameFn, backward)) {
                return backward;
            }
        }
        return ideal;
    }

    private static <T> boolean isPrefixBoundary(List<T> items, Function<T, String> nameFn, int index) {
        if (index <= 0 || index >= items.size()) {
            return true;
        }
        String left = prefixOf(nameFn.apply(items.get(index - 1)));
        String right = prefixOf(nameFn.apply(items.get(index)));
        return !left.equals(right);
    }

    static String prefixOf(String caseName) {
        if (caseName == null) return "";
        int dot = caseName.indexOf('.');
        return dot > 0 ? caseName.substring(0, dot) : caseName;
    }

    /** Selects the slice belonging to {@code shard} from {@code items}. */
    public static <T> List<T> selectShard(List<T> items, ShardSpec shard, Function<T, String> nameFn) {
        Objects.requireNonNull(items, "items");
        if (shard == null) {
            return new ArrayList<>(items);
        }
        int[] cuts = computeShardCuts(items, shard.total(), nameFn);
        int from = cuts[shard.index() - 1];
        int to = cuts[shard.index()];
        return new ArrayList<>(items.subList(from, to));
    }

    /** Resolves the report file name for a run. */
    public static String reportFileName(String customReport, ShardSpec shard) {
        if (customReport != null && !customReport.trim().isEmpty()) {
            return customReport.trim();
        }
        if (shard != null) {
            return "editor-test-report-shard-" + shard.label() + ".txt";
        }
        return "editor-test-report.txt";
    }

    /** Resolves the screenshot file name for a run. */
    public static String screenshotFileName(ShardSpec shard) {
        if (shard != null) {
            return "editor-test-screenshot-shard-" + shard.label() + ".png";
        }
        return "editor-test-screenshot.png";
    }
}
