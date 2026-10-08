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

    /** Cached labelling result; kept short-lived so stale structure names don't mislead the agent. */
    private record CachedLabels(long stampMs, List<String> lines) {}

    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;
    private static final Map<String, CachedLabels> CACHE = new ConcurrentHashMap<>();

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

    /** Caches the viewer-relative semantic lines for a player so the agent context can reuse them briefly. */
    public static void remember(String playerId, List<LabeledObject> labelled, BlockPos from) {
        if (playerId == null || labelled == null || labelled.isEmpty()) {
            return;
        }
        List<String> lines = new ArrayList<>(labelled.size());
        for (LabeledObject lo : labelled) {
            lines.add(lo.describe(from));
        }
        CACHE.put(playerId, new CachedLabels(System.currentTimeMillis(), List.copyOf(lines)));
    }

    /** Returns the fresh semantic object lines for a player, or an empty list if none/expired. */
    public static List<String> recent(String playerId) {
        if (playerId == null) {
            return List.of();
        }
        CachedLabels cached = CACHE.get(playerId);
        if (cached == null) {
            return List.of();
        }
        if (System.currentTimeMillis() - cached.stampMs() > CACHE_TTL_MS) {
            CACHE.remove(playerId);
            return List.of();
        }
        return cached.lines();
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
