package dev.buildpali.core.logic.analysis.redstone;

import dev.buildpali.core.logic.analysis.redstone.RedstoneCircuitProfile.ComponentType;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Counts redstone parts in a clipboard or block list and scores how compact the circuit is, with hints to shrink it.
 *
 * <p>Text-only heuristic over block ids (power, signal, control, actuator, support); it does not simulate signals.
 */
public final class RedstoneCircuitAnalyzer {

    private static final Set<String> POWER_TOKENS = new LinkedHashSet<>(Arrays.asList(
            "lever", "button", "pressure_plate", "tripwire_hook", "redstone_torch", "daylight_detector"
    ));
    private static final Set<String> SIGNAL_TOKENS = new LinkedHashSet<>(Arrays.asList(
            "redstone_wire", "repeater", "comparator", "observer", "target"
    ));
    private static final Set<String> CONTROL_TOKENS = new LinkedHashSet<>(Arrays.asList(
            "piston", "sticky_piston", "dispenser", "dropper", "hopper", "crafter"
    ));
    private static final Set<String> ACTUATOR_TOKENS = new LinkedHashSet<>(Arrays.asList(
            "lamp", "door", "trapdoor", "rail", "activator_rail", "tnt", "bell"
    ));
    private static final Set<String> STORAGE_TOKENS = new LinkedHashSet<>(Arrays.asList(
            "hopper", "chest", "barrel", "dropper", "dispenser", "shulker_box"
    ));
    private static final Set<String> SUPPORT_TOKENS = new LinkedHashSet<>(Arrays.asList(
            "stone", "cobblestone", "brick", "planks", "slab", "stairs", "glass", "quartz", "obsidian", "concrete"
    ));

    private RedstoneCircuitAnalyzer() {
    }

    public static RedstoneCircuitProfile analyze(Clipboard clipboard) {
        if (clipboard == null) {
            return emptyProfile();
        }

        ClipboardBounds bounds = clipboard.getBounds();
        BlockPos3i min = bounds == null ? BlockPos3i.ZERO : bounds.getMin();
        BlockPos3i max = bounds == null ? BlockPos3i.ZERO : bounds.getMax();
        int width = max.getX() - min.getX() + 1;
        int height = max.getY() - min.getY() + 1;
        int length = max.getZ() - min.getZ() + 1;

        List<String> blockIds = new ArrayList<>();
        clipboard.streamBlocks().forEach(entry -> {
            Block block = entry.block();
            if (block != null && block.getId() != null) {
                blockIds.add(block.getId());
            }
        });
        return analyze(blockIds, width, height, length);
    }

    public static RedstoneCircuitProfile analyze(Collection<String> blockIds, int width, int height, int length) {
        List<String> safeBlocks = new ArrayList<>();
        if (blockIds != null) {
            for (String id : blockIds) {
                if (id != null && !id.trim().isEmpty()) {
                    safeBlocks.add(id.trim());
                }
            }
        }

        Map<ComponentType, Integer> componentCounts = new EnumMap<>(ComponentType.class);
        Map<String, Integer> blockCounts = new LinkedHashMap<>();
        int redstoneRelatedBlocks = 0;
        for (String blockId : safeBlocks) {
            String lower = blockId.toLowerCase(Locale.ROOT);
            ComponentType componentType = classifyComponent(lower);
            increment(componentCounts, componentType);
            increment(blockCounts, blockId);
            if (componentType != ComponentType.UNKNOWN) {
                redstoneRelatedBlocks++;
            }
        }

        int totalBlocks = safeBlocks.size();
        int safeWidth = Math.max(0, width);
        int safeHeight = Math.max(0, height);
        int safeLength = Math.max(0, length);
        int volume = Math.max(0, safeWidth * safeHeight * safeLength);
        double density = volume <= 0 ? 0.0 : (double) totalBlocks / (double) volume;
        List<String> hints = buildHints(componentCounts, totalBlocks, volume, density, safeWidth, safeHeight, safeLength);
        int compactnessScore = scoreDensity(componentCounts, totalBlocks, volume, density);

        String summary = buildSummary(totalBlocks, redstoneRelatedBlocks, safeWidth, safeHeight, safeLength, density,
                compactnessScore, componentCounts, hints);
        return new RedstoneCircuitProfile(
                totalBlocks,
                redstoneRelatedBlocks,
                safeWidth,
                safeHeight,
                safeLength,
                volume,
                density,
                compactnessScore,
                componentCounts,
                blockCounts,
                hints,
                summary);
    }

    public static String summarize(RedstoneCircuitProfile profile) {
        return profile == null ? "redstone circuit profile unavailable" : profile.summary();
    }

    private static RedstoneCircuitProfile emptyProfile() {
        return new RedstoneCircuitProfile(
                0,
                0,
                0,
                0,
                0,
                0,
                0.0,
                0,
                new EnumMap<>(ComponentType.class),
                new LinkedHashMap<String, Integer>(),
                new ArrayList<String>(),
                "redstone circuit: empty");
    }

    private static void increment(Map<ComponentType, Integer> counts, ComponentType type) {
        ComponentType safeType = type == null ? ComponentType.UNKNOWN : type;
        Integer current = counts.get(safeType);
        counts.put(safeType, current == null ? 1 : current + 1);
    }

    private static void increment(Map<String, Integer> counts, String key) {
        Integer current = counts.get(key);
        counts.put(key, current == null ? 1 : current + 1);
    }

    private static ComponentType classifyComponent(String lowerBlockId) {
        if (containsAny(lowerBlockId, POWER_TOKENS)) {
            return ComponentType.POWER;
        }
        if (containsAny(lowerBlockId, SIGNAL_TOKENS)) {
            return ComponentType.SIGNAL;
        }
        if (containsAny(lowerBlockId, CONTROL_TOKENS)) {
            return ComponentType.CONTROL;
        }
        if (containsAny(lowerBlockId, ACTUATOR_TOKENS)) {
            return ComponentType.ACTUATOR;
        }
        if (containsAny(lowerBlockId, STORAGE_TOKENS)) {
            return ComponentType.STORAGE;
        }
        if (containsAny(lowerBlockId, SUPPORT_TOKENS)) {
            return ComponentType.SUPPORT;
        }
        if (lowerBlockId.contains("redstone")) {
            return ComponentType.SIGNAL;
        }
        return ComponentType.UNKNOWN;
    }

    private static boolean containsAny(String text, Set<String> tokens) {
        if (text == null || tokens == null) {
            return false;
        }
        for (String token : tokens) {
            if (text.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> buildHints(Map<ComponentType, Integer> componentCounts, int totalBlocks, int volume,
            double density, int width, int height, int length) {
        List<String> hints = new ArrayList<>();
        int signal = getCount(componentCounts, ComponentType.SIGNAL);
        int power = getCount(componentCounts, ComponentType.POWER);
        int control = getCount(componentCounts, ComponentType.CONTROL);
        int actuator = getCount(componentCounts, ComponentType.ACTUATOR);
        int support = getCount(componentCounts, ComponentType.SUPPORT);

        if (signal >= 16 && control <= 2) {
            hints.add("Break long redstone dust segments into repeater/observer sections to reduce signal delay and width.");
        }
        if (power >= 4) {
            hints.add("Compress torch/lever power sources into thinner edge-trigger or observer segments.");
        }
        if (control >= 4 && actuator <= 2) {
            hints.add("Control section dominates actuator. Stack control blocks vertically to reduce footprint.");
        }
        if (support > totalBlocks / 2 && totalBlocks > 0) {
            hints.add("High support block ratio. Separate circuit and structure layers to reduce core footprint.");
        }
        if (volume > 0 && density < 0.25) {
            hints.add("Circuit is spread out. Prefer direct connections over wiring detours to achieve a compact layout.");
        }
        if (width * length > 0 && width * length >= 256 && totalBlocks < 128) {
            hints.add("Large planar area. Compress vertically between layers to fit the same function in a smaller footprint.");
        }
        if (hints.isEmpty()) {
            hints.add("Circuit is relatively compact. Focus on fine-tuning for function and maintainability.");
        }
        return hints;
    }

    private static int getCount(Map<ComponentType, Integer> componentCounts, ComponentType type) {
        Integer count = componentCounts.get(type);
        return count == null ? 0 : count.intValue();
    }

    private static int scoreDensity(Map<ComponentType, Integer> componentCounts, int totalBlocks, int volume,
            double density) {
        if (totalBlocks <= 0 || volume <= 0) {
            return 0;
        }

        int signal = getCount(componentCounts, ComponentType.SIGNAL);
        int control = getCount(componentCounts, ComponentType.CONTROL);
        int power = getCount(componentCounts, ComponentType.POWER);
        int actuator = getCount(componentCounts, ComponentType.ACTUATOR);
        int support = getCount(componentCounts, ComponentType.SUPPORT);

        double compactRatio = density * 100.0;
        double balance = 100.0 - Math.min(100.0, Math.abs(signal - control) * 2.0 + Math.abs(power - actuator) * 1.5);
        double penalty = support > totalBlocks / 2 ? 10.0 : 0.0;
        int score = (int) Math.round((compactRatio * 0.55) + (balance * 0.45) - penalty);
        if (score < 0) {
            return 0;
        }
        if (score > 100) {
            return 100;
        }
        return score;
    }

    private static String buildSummary(int totalBlocks, int redstoneRelatedBlocks, int width, int height, int length,
            double density, int compactnessScore, Map<ComponentType, Integer> componentCounts, List<String> hints) {
        StringBuilder sb = new StringBuilder();
        sb.append("redstone circuit: ");
        sb.append(totalBlocks).append(" blocks, ");
        sb.append(width).append("x").append(height).append("x").append(length);
        sb.append(" bounds, density=");
        sb.append(String.format(Locale.ROOT, "%.2f", density));
        sb.append(", compactness=").append(compactnessScore).append("/100");
        sb.append(", redstone-related=").append(redstoneRelatedBlocks);
        sb.append(", components=");

        boolean first = true;
        for (ComponentType type : ComponentType.values()) {
            if (type == ComponentType.UNKNOWN) {
                continue;
            }
            Integer count = componentCounts.get(type);
            if (count == null || count.intValue() <= 0) {
                continue;
            }
            if (!first) {
                sb.append(" | ");
            }
            sb.append(type.getId()).append('=').append(count.intValue());
            first = false;
        }
        if (first) {
            sb.append("none");
        }

        if (hints != null && !hints.isEmpty()) {
            sb.append(", hints=");
            for (int i = 0; i < hints.size(); i++) {
                if (i > 0) {
                    sb.append(" || ");
                }
                sb.append(hints.get(i));
            }
        }
        return sb.toString();
    }
}
