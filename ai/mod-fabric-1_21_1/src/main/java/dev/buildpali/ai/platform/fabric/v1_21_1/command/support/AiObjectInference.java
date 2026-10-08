package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiResponse;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiService;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Model-based (LLM) reasoning layer on top of the geometric {@link WorldObjectScanner}. The scanner gives connected
 * block clusters (bounds, material mix, coarse shape); this class asks the configured model to <em>reason</em> about
 * each cluster and assign a human, semantic label (e.g. "two-story brick house", "watchtower") so the agent can talk
 * and act in terms of recognised objects rather than raw geometry.
 *
 * <p>The latest labelling per player is cached briefly so {@link AiContextSupport#buildContext} can inject semantic
 * object names into the agent prompt without paying for another model round-trip on every request.</p>
 */
public final class AiObjectInference {

    /** A detected cluster paired with the model-inferred semantic label. */
    public record LabeledObject(WorldObjectScanner.DetectedObject object, String label) {
        /** Viewer-relative, semantic one-liner: "watchtower — cobblestone pillar 4x15x4 ... N at (..)". */
        public String describe(BlockPos from) {
            return label + " — " + object.describe(from);
        }
    }

    /** Cached labelling for a player: the world it was taken in, the viewer origin and the labelled objects.
     *  Persistent (no time expiry) — entries live until an edit near an object invalidates them. */
    private record Cached(String worldKey, BlockPos from, List<LabeledObject> objects) {}

    /** How far from an object's bounds an edit still counts as "touching" it (blocks). */
    private static final int INVALIDATE_MARGIN = 2;
    private static final Map<String, Cached> CACHE = new ConcurrentHashMap<>();

    private static final Pattern LABEL_LINE = Pattern.compile("^\\s*(\\d+)\\s*[:.)\\-]\\s*(.+?)\\s*$");

    private static final String SYSTEM_PROMPT = """
            You classify detected structures in a Minecraft world.
            Each input line describes one structure: its dimensions, dominant block composition, a coarse shape
            and its position relative to the viewer.
            For every structure, reason about what it most likely is and give a concise human type plus a short phrase.
            Respond with EXACTLY one line per structure, in the same order and numbering as the input, formatted:
            <index>: <type> — <one short phrase>
            Prefer concrete lowercase types (house, tower, wall, bridge, gate, statue, farm, ruins, monument, road).
            Output nothing else: no preamble, no commentary, no blank lines, no markdown.
            """;

    private AiObjectInference() {}

    /**
     * Runs a single model round-trip to label the given clusters. Returns labelled objects in input order; if the
     * model call fails or a line is missing, the cluster's coarse geometric kind is used as a safe fallback label.
     */
    public static List<LabeledObject> label(AiService service, AiConfig config,
                                            List<WorldObjectScanner.DetectedObject> objects,
                                            BlockPos from, String localeCode) {
        List<LabeledObject> result = new ArrayList<>();
        if (service == null || config == null || objects == null || objects.isEmpty()) {
            return result;
        }

        StringBuilder prompt = new StringBuilder();
        if (localeCode != null && !localeCode.isBlank()) {
            prompt.append("Write the <type> and phrase in the language with locale code ")
                    .append(localeCode).append(".\n");
        }
        for (int i = 0; i < objects.size(); i++) {
            prompt.append(objects.get(i).promptLine(i + 1, from)).append('\n');
        }

        Map<Integer, String> labels;
        try {
            AiResponse res = service.chatWithSystemPrompt(config, null, SYSTEM_PROMPT, prompt.toString());
            labels = parseLabels(res == null ? null : res.rawMessage());
        } catch (Exception e) {
            labels = Map.of();
        }

        for (int i = 0; i < objects.size(); i++) {
            WorldObjectScanner.DetectedObject obj = objects.get(i);
            String label = labels.getOrDefault(i + 1, obj.kind());
            result.add(new LabeledObject(obj, label));
        }
        return result;
    }

    /**
     * Caches the labelled objects for a player so the agent context can reuse them. The entry persists until an edit
     * near one of the objects invalidates it (see {@link #invalidateAround}) or the player re-objectifies.
     */
    public static void remember(String playerId, String worldKey,
                                List<LabeledObject> labelled, BlockPos from) {
        if (playerId == null || labelled == null || labelled.isEmpty()) {
            return;
        }
        CACHE.put(playerId, new Cached(worldKey, from, List.copyOf(labelled)));
    }

    /** Returns the semantic object lines for a player, or an empty list if none remembered. */
    public static List<String> recent(String playerId) {
        if (playerId == null) {
            return List.of();
        }
        Cached cached = CACHE.get(playerId);
        if (cached == null) {
            return List.of();
        }
        List<String> lines = new ArrayList<>(cached.objects().size());
        for (LabeledObject lo : cached.objects()) {
            lines.add(lo.describe(cached.from()));
        }
        return lines;
    }

    /**
     * Drops any remembered object whose region (bounds + {@value #INVALIDATE_MARGIN} margin) contains the edited
     * position in the given world, across all players. The vicinity of an edited object is no longer trustworthy, so
     * it is deleted; the agent context then falls back to a fresh geometric scan until the player re-objectifies.
     */
    public static void invalidateAround(String worldKey, int x, int y, int z) {
        if (worldKey == null || CACHE.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Cached> e : CACHE.entrySet()) {
            Cached cached = e.getValue();
            if (!worldKey.equals(cached.worldKey())) {
                continue;
            }
            List<LabeledObject> kept = new ArrayList<>(cached.objects().size());
            boolean removed = false;
            for (LabeledObject lo : cached.objects()) {
                if (lo.object().touches(x, y, z, INVALIDATE_MARGIN)) {
                    removed = true;
                } else {
                    kept.add(lo);
                }
            }
            if (!removed) {
                continue;
            }
            if (kept.isEmpty()) {
                CACHE.remove(e.getKey(), cached);
            } else {
                CACHE.put(e.getKey(), new Cached(cached.worldKey(), cached.from(), List.copyOf(kept)));
            }
        }
    }

    /** Forgets a player's remembered objects entirely (e.g. when the player disconnects or re-scans). */
    public static void invalidatePlayer(String playerId) {
        if (playerId != null) {
            CACHE.remove(playerId);
        }
    }

    /**
     * Manually adds one labelled object to a player's memory, merging with any existing objects in the same world.
     * Lets a player register a hand-picked region (e.g. their selection) as a named object the agent can reason about
     * and that participates in edit-invalidation like inferred ones.
     */
    public static void add(String playerId, String worldKey, LabeledObject object, BlockPos from) {
        if (playerId == null || worldKey == null || object == null) {
            return;
        }
        CACHE.compute(playerId, (k, existing) -> {
            List<LabeledObject> list = new ArrayList<>();
            BlockPos origin = from;
            if (existing != null && worldKey.equals(existing.worldKey())) {
                list.addAll(existing.objects());
                origin = existing.from();
            }
            list.add(object);
            return new Cached(worldKey, origin, List.copyOf(list));
        });
    }

    /** Removes remembered objects whose label matches {@code label} (case-insensitive); returns how many were removed. */
    public static int remove(String playerId, String label) {
        if (playerId == null || label == null) {
            return 0;
        }
        int[] removed = {0};
        CACHE.compute(playerId, (k, existing) -> {
            if (existing == null) {
                return null;
            }
            List<LabeledObject> kept = new ArrayList<>(existing.objects().size());
            for (LabeledObject lo : existing.objects()) {
                if (lo.label().equalsIgnoreCase(label)) {
                    removed[0]++;
                } else {
                    kept.add(lo);
                }
            }
            if (kept.isEmpty()) {
                return null;
            }
            return new Cached(existing.worldKey(), existing.from(), List.copyOf(kept));
        });
        return removed[0];
    }

    private static Map<Integer, String> parseLabels(String content) {
        Map<Integer, String> out = new HashMap<>();
        if (content == null || content.isBlank()) {
            return out;
        }
        for (String line : content.split("\\r?\\n")) {
            Matcher m = LABEL_LINE.matcher(line);
            if (!m.matches()) {
                continue;
            }
            try {
                int idx = Integer.parseInt(m.group(1));
                String label = m.group(2).trim();
                if (!label.isEmpty()) {
                    out.put(idx, label);
                }
            } catch (NumberFormatException ignored) {
                // skip malformed index
            }
        }
        return out;
    }
}
