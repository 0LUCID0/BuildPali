package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import dev.buildpali.core.logic.analysis.MaterialClassifier;
import dev.buildpali.ai.logic.pipeline.schema.BuildingGenerationRequest;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.*;

/**
 * Builds structured generation requests and catalogs block registry snapshots for AI building pipelines.
 */
public final class AiBuildingRequestFactory {

    private AiBuildingRequestFactory() {}

    public static BlockRegistrySnapshot discoverBlockRegistry(ServerWorld world) {
        List<String> allowedBlocks = new ArrayList<>();
        List<String> forbiddenBlocks = new ArrayList<>();
        Map<String, Integer> modNamespaceCounts = new LinkedHashMap<>();

        for (Identifier id : Registries.BLOCK.getIds()) {
            String blockId = id.toString();
            allowedBlocks.add(blockId);
            if (!"minecraft".equals(id.getNamespace())) {
                modNamespaceCounts.put(id.getNamespace(), modNamespaceCounts.getOrDefault(id.getNamespace(), 0) + 1);
            }
        }

        Collections.sort(allowedBlocks);
        Collections.sort(forbiddenBlocks);

        Map<String, Map<String, Integer>> layerSummary = MaterialClassifier.summarizeLayers(allowedBlocks);
        return new BlockRegistrySnapshot(allowedBlocks, forbiddenBlocks, modNamespaceCounts, layerSummary);
    }

    public static BuildingGenerationRequest buildGenerationRequest(ServerCommandSource source,
                                                                   String goal,
                                                                   int anchorX,
                                                                   int anchorY,
                                                                   int anchorZ) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            return BuildingGenerationRequest.builder()
                    .requestId("request-no-player")
                    .modelId("building-generation")
                    .build();
        }

        ServerWorld world = player.getServerWorld();
        BlockRegistrySnapshot snapshot = discoverBlockRegistry(world);
        String structureType = inferStructureType(goal);
        String style = inferStyle(goal);
        String scale = inferScale(goal);

        BuildingGenerationRequest.Builder builder = BuildingGenerationRequest.builder()
                .requestId("req-" + player.getUuidAsString())
                .modelId("building-generation")
                .modLoader("fabric")
                .minecraftVersion(getMinecraftVersion(source))
                .activeMods(new ArrayList<>(snapshot.modNamespaceCounts().keySet()))
                .biome(world.getBiome(player.getBlockPos()).getKey().map(k -> k.getValue().toString()).orElse("unknown"))
                .style(style)
                .structureType(structureType)
                .scale(scale)
                .theme(style + "_" + structureType)
                .origin(anchorX, anchorY, anchorZ)
                .size(defaultSizeX(scale), defaultSizeY(scale), defaultSizeZ(scale))
                .rotation(player.getHorizontalFacing().getName())
                .mirror(false)
                .grounded(true)
                .hierarchyDepth(5)
                .terrainValue("surfaceHeight", AiSpatialAnchorHelper.detectGroundLevel(world, anchorX, anchorZ))
                .terrainValue("dimension", world.getRegistryKey().getValue().toString())
                .contextNote("goal", goal == null ? "" : goal)
                .contextNote("allowedBlockCount", snapshot.allowedBlocks().size())
                .contextNote("moddedBlockCount", snapshot.moddedBlockCount());

        for (String blockId : snapshot.allowedBlocks()) {
            builder.addAllowedBlock(blockId);
        }
        for (String blockId : snapshot.forbiddenBlocks()) {
            builder.addForbiddenBlock(blockId);
        }
        return builder.build();
    }

    public static Map<String, Object> toRequestArtifact(BuildingGenerationRequest request) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (request == null) {
            return map;
        }
        map.put("requestId", request.requestId());
        map.put("modelId", request.modelId());
        map.put("modLoader", request.modLoader());
        map.put("minecraftVersion", request.minecraftVersion());
        map.put("style", request.style());
        map.put("structureType", request.structureType());
        map.put("scale", request.scale());
        map.put("origin", request.originX() + "," + request.originY() + "," + request.originZ());
        map.put("size", request.sizeX() + "x" + request.sizeY() + "x" + request.sizeZ());
        map.put("allowedBlockCount", request.allowedBlocks().size());
        map.put("forbiddenBlockCount", request.forbiddenBlocks().size());
        map.put("modNamespaceCount", request.activeMods().size());

        map.put("allowedBlockSample", sample(request.allowedBlocks(), 64));
        map.put("forbiddenBlockSample", sample(request.forbiddenBlocks(), 16));
        map.put("layers", MaterialClassifier.summarizeLayers(request.allowedBlocks()));
        return map;
    }

    public static String appendRequestSummary(String baseContext, BuildingGenerationRequest request) {
        StringBuilder sb = new StringBuilder(baseContext == null ? "" : baseContext);
        if (request == null) {
            return sb.toString();
        }
        sb.append("\n\nBuilding Generation Request:\n");
        sb.append("  - modelId: ").append(request.modelId()).append("\n");
        sb.append("  - style/structure/scale: ")
                .append(request.style()).append("/")
                .append(request.structureType()).append("/")
                .append(request.scale()).append("\n");
        sb.append("  - allowed blocks: ").append(request.allowedBlocks().size()).append("\n");
        sb.append("  - mod namespaces: ").append(String.join(", ", sample(request.activeMods(), 12))).append("\n");
        return sb.toString();
    }

    public static String formatTopCounts(Map<String, Integer> counts, int limit) {
        if (counts == null || counts.isEmpty()) {
            return "none";
        }
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(counts.entrySet());
        entries.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        List<String> out = new ArrayList<>();
        int n = Math.min(limit, entries.size());
        for (int i = 0; i < n; i++) {
            Map.Entry<String, Integer> e = entries.get(i);
            out.add(e.getKey() + "(" + e.getValue() + ")");
        }
        return String.join(", ", out);
    }

    public static List<String> sample(List<String> values, int limit) {
        if (values == null || values.isEmpty() || limit <= 0) {
            return Collections.emptyList();
        }
        int n = Math.min(limit, values.size());
        return new ArrayList<>(values.subList(0, n));
    }

    public static String inferStyle(String goal) {
        String lower = goal == null ? "" : goal.toLowerCase(Locale.ROOT);
        if (containsAny(lower, "중세", "medieval", "castle", "요새")) return "medieval";
        if (containsAny(lower, "현대", "modern", "minimal")) return "modern";
        if (containsAny(lower, "일본", "japanese", "와풍")) return "japanese";
        if (containsAny(lower, "판타지", "fantasy", "마법")) return "fantasy";
        if (containsAny(lower, "industrial", "산업")) return "industrial";
        return "mixed";
    }

    public static String inferStructureType(String goal) {
        String lower = goal == null ? "" : goal.toLowerCase(Locale.ROOT);
        if (containsAny(lower, "castle", "성", "fortress", "요새")) return "castle";
        if (containsAny(lower, "tower", "탑", "타워")) return "tower";
        if (containsAny(lower, "bridge", "다리", "교량")) return "bridge";
        if (containsAny(lower, "village", "마을", "city", "도시")) return "settlement";
        if (containsAny(lower, "house", "집", "home")) return "house";
        return "building";
    }

    public static String inferScale(String goal) {
        String lower = goal == null ? "" : goal.toLowerCase(Locale.ROOT);
        if (containsAny(lower, "거대", "초대형", "huge", "massive", "giant")) return "xl";
        if (containsAny(lower, "대형", "large", "big")) return "large";
        if (containsAny(lower, "중형", "medium")) return "medium";
        if (containsAny(lower, "소형", "small", "tiny")) return "small";
        return "large";
    }

    public static int defaultSizeX(String scale) {
        if ("small".equals(scale)) return 24;
        if ("medium".equals(scale)) return 48;
        if ("xl".equals(scale)) return 128;
        return 64;
    }

    public static int defaultSizeY(String scale) {
        if ("small".equals(scale)) return 24;
        if ("medium".equals(scale)) return 32;
        if ("xl".equals(scale)) return 96;
        return 48;
    }

    public static int defaultSizeZ(String scale) {
        return defaultSizeX(scale);
    }

    public static boolean containsAny(String text, String... keywords) {
        if (text == null || text.isEmpty() || keywords == null) {
            return false;
        }
        for (String k : keywords) {
            if (k != null && !k.isEmpty() && text.contains(k.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public static String getMinecraftVersion(ServerCommandSource source) {
        try {
            return source.getServer().getVersion();
        } catch (Exception e) {
            return "unknown";
        }
    }

    public static final class BlockRegistrySnapshot {
        private final List<String> allowedBlocks;
        private final List<String> forbiddenBlocks;
        private final Map<String, Integer> modNamespaceCounts;
        private final Map<String, Map<String, Integer>> layerSummary;

        public BlockRegistrySnapshot(List<String> allowedBlocks,
                                     List<String> forbiddenBlocks,
                                     Map<String, Integer> modNamespaceCounts,
                                     Map<String, Map<String, Integer>> layerSummary) {
            this.allowedBlocks = allowedBlocks == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(allowedBlocks));
            this.forbiddenBlocks = forbiddenBlocks == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(forbiddenBlocks));
            this.modNamespaceCounts = modNamespaceCounts == null ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(modNamespaceCounts));
            this.layerSummary = layerSummary == null ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(layerSummary));
        }

        public List<String> allowedBlocks() {
            return allowedBlocks;
        }

        public List<String> forbiddenBlocks() {
            return forbiddenBlocks;
        }

        public Map<String, Integer> modNamespaceCounts() {
            return modNamespaceCounts;
        }

        public Map<String, Map<String, Integer>> layerSummary() {
            return layerSummary;
        }

        public int moddedBlockCount() {
            int sum = 0;
            for (Integer v : modNamespaceCounts.values()) {
                if (v != null) sum += v;
            }
            return sum;
        }
    }
}