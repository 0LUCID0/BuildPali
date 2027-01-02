package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.ai.logic.pipeline.schema.BuildingGenerationRequest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.*;
import java.util.Locale;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;

/**
 * Context gathering, localization, and response execution support for AI commands.
 * Delegates spatial operations to AiSpatialAnchorHelper and schema operations to AiBuildingRequestFactory.
 */
public final class AiContextSupport {

    public static final Map<String, String> initialAnchorStrings = AiSpatialAnchorHelper.initialAnchorStrings;
    private static final java.util.regex.Pattern NEWLINE_PATTERN = java.util.regex.Pattern.compile("\\r?\\n");

    private AiContextSupport() {}

    // ------------------------------------------------------------------
    // Locale / chat helpers

    public static String getPlayerLocaleCode(ServerPlayerEntity player) {
        try {
            var options = player.getClientOptions();
            if (options != null) {
                return AiLocaleSupport.normalizeLocaleOrDefault(options.language());
            }
        } catch (Exception e) {
            return AiLocaleSupport.DEFAULT_LOCALE_CODE;
        }
        return AiLocaleSupport.DEFAULT_LOCALE_CODE;
    }

    public static void handleChatResponse(ServerCommandSource source, String raw) {
        sendAiChatMessage(source, raw);
    }

    public static void sendAiChatMessage(ServerCommandSource source, String raw) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) return;
        if (raw == null || raw.isBlank()) {
            player.sendMessage(LocalizationService.translated("ai.chat.empty"), false);
            return;
        }
        for (String line : NEWLINE_PATTERN.split(raw)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            player.sendMessage(LocalizationService.translated("ai.chat.line", trimmed), false);
        }
    }

    // ------------------------------------------------------------------
    // Command execution

    public static void runCommands(ServerCommandSource source, List<String> commands, String playerId) {
        var mgr = source.getServer().getCommandManager();
        var declaresAt = AiSpatialAnchorHelper.declaresAt(source);
        for (String cmd : commands) {
            String injected = AiSpatialAnchorHelper.applyOffsetCommand(cmd, playerId, declaresAt);
            if (injected == null || injected.isBlank()) {
                source.sendFeedback(() -> LocalizationService.translated("ai.cmd.skip_no_offset", cmd), false);
                continue;
            }
            String withSlash = injected.startsWith("/") ? injected : "/" + injected;
            try {
                String refused = AiCommandPolicy.refused(mgr.getDispatcher(), source, withSlash);
                if (refused != null) {
                    source.sendError(LocalizationService.translated("ai.cmd.not_allowed", refused));
                    continue;
                }
                mgr.executeWithPrefix(source, withSlash);
            } catch (Exception e) {
                source.sendError(LocalizationService.translated("ai.cmd.run_failed", injected, AiErrorText.of(e)));
            }
        }
    }


    public static int detectGroundLevel(ServerWorld world, int x, int z) {
        return AiSpatialAnchorHelper.detectGroundLevel(world, x, z);
    }

    public static int[] resolveAnchor(ServerCommandSource source) {
        return AiSpatialAnchorHelper.resolveAnchor(source);
    }

    public static int[] getSelectionBounds(ServerPlayerEntity player) {
        return AiSpatialAnchorHelper.getSelectionBounds(player);
    }

    public static boolean isAerialStructure(String prompt) {
        return AiSpatialAnchorHelper.isAerialStructure(prompt);
    }

    public static int[] adjustAnchorForStructureType(ServerCommandSource source,
                                                     int[] anchor,
                                                     boolean shouldBeAerial,
                                                     String prompt) {
        return AiSpatialAnchorHelper.adjustAnchorForStructureType(source, anchor, shouldBeAerial, prompt);
    }

    // ------------------------------------------------------------------
    // Context Gathering

    public static String buildContext(ServerCommandSource source) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            if (player == null) {
                return "selection: unknown";
            }

            StringBuilder ctx = new StringBuilder();
            ServerWorld world = player.getServerWorld();
            BlockPos pos = player.getBlockPos();

            ctx.append("Player: ").append(player.getName().getString()).append("\n");

            int groundLevel = detectGroundLevel(world, pos.getX(), pos.getZ());
            ctx.append("Ground Level: Y=").append(groundLevel).append("\n");
            ctx.append("Player Height Above Ground: ").append(pos.getY() - groundLevel).append(" blocks\n");

            ctx.append("Selection: ").append(AiStructureSupport.getSelectionInfo(player)).append("\n");
            String redstoneSummary = AiStructureSupport.getRedstoneAnalysis(player);
            if (redstoneSummary != null) {
                ctx.append("Redstone Analysis: ").append(redstoneSummary).append("\n");
            }

            ctx.append("Position: ").append(pos.toShortString())
                    .append(" (").append(world.getRegistryKey().getValue()).append(")\n");
            ctx.append("Direction: ").append(player.getHorizontalFacing().getName()).append("\n");
            ctx.append("Eye Height: Y=").append((int) player.getEyeY()).append("\n");

            // Crosshair Raycast Context for deictic references ("here", "there", "this wall", etc.)
            try {
                HitResult hit = player.raycast(64.0, 1.0f, false);
                if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                    BlockHitResult blockHit = (BlockHitResult) hit;
                    BlockPos hitPos = blockHit.getBlockPos();
                    Direction hitSide = blockHit.getSide();
                    BlockState state = world.getBlockState(hitPos);
                    String blockId = Registries.BLOCK.getId(state.getBlock()).toString();
                    BlockPos adjacentAir = hitPos.offset(hitSide);

                    ctx.append("\nTargeted Block by Player Crosshair (시선 조준 블록 - '여기'/'저기' 참조 좌표):\n");
                    ctx.append("  - Target Position: ").append(hitPos.getX()).append(", ").append(hitPos.getY()).append(", ").append(hitPos.getZ()).append("\n");
                    ctx.append("  - Target Block ID: ").append(blockId).append("\n");
                    ctx.append("  - Targeted Face: ").append(hitSide.getName().toUpperCase(Locale.ROOT)).append("\n");
                    ctx.append("  - Adjacent Air Position (앞 공간): ").append(adjacentAir.getX()).append(", ").append(adjacentAir.getY()).append(", ").append(adjacentAir.getZ()).append("\n");
                }
            } catch (Throwable ignored) {}

            var biome = world.getBiome(pos);
            ctx.append("\nBiome: ").append(biome.getKey().map(k -> k.getValue().toString()).orElse("unknown")).append("\n");
            ctx.append("Time: ").append(world.getTimeOfDay() % 24000).append(" ticks (")
                    .append(AiTextSupport.getTimeOfDayDescription(world.getTimeOfDay() % 24000)).append(")\n");
            ctx.append("Weather: ").append(world.isRaining() ? (world.isThundering() ? "thunderstorm" : "rain") : "clear").append("\n");
            ctx.append("Light Level: ").append(world.getLightLevel(pos)).append("/15\n");

            // object-level view: prefer model-inferred semantic labels (/bp ai objectify) when fresh, else the
            // raw geometric clusters, so the agent can reason about "the watchtower to the north" by name.
            try {
                List<String> semantic = AiObjectInference.recent(player.getUuidAsString());
                if (!semantic.isEmpty()) {
                    ctx.append("\nNearby structures (model-recognised objects):\n");
                    int shown = 0;
                    for (String line : semantic) {
                        if (shown++ >= 6) break;
                        ctx.append("  - ").append(line).append("\n");
                    }
                } else {
                    List<WorldObjectScanner.DetectedObject> objects = WorldObjectScanner.scan(world, pos);
                    if (!objects.isEmpty()) {
                        ctx.append("\nNearby structures (recognised objects, largest first):\n");
                        int shown = 0;
                        for (WorldObjectScanner.DetectedObject o : objects) {
                            if (shown++ >= 6) break;
                            ctx.append("  - ").append(o.describe(pos)).append("\n");
                        }
                    }
                }
            } catch (Exception ignored) {}

            BlockRegistrySnapshot registrySnapshot = discoverBlockRegistry(world);
            ctx.append("\nBlock Registry Analysis:\n");
            ctx.append("  - Allowed blocks: ").append(registrySnapshot.allowedBlocks().size()).append("\n");
            ctx.append("  - Forbidden blocks: ").append(registrySnapshot.forbiddenBlocks().size()).append("\n");
            ctx.append("  - Modded blocks: ").append(registrySnapshot.moddedBlockCount()).append("\n");
            ctx.append("  - Mod namespaces: ").append(AiBuildingRequestFactory.formatTopCounts(registrySnapshot.modNamespaceCounts(), 8)).append("\n");

            Map<String, Map<String, Integer>> layerSummary = registrySnapshot.layerSummary();
            ctx.append("  - Layer role: ").append(AiBuildingRequestFactory.formatTopCounts(layerSummary.get("role"), 6)).append("\n");
            ctx.append("  - Layer family: ").append(AiBuildingRequestFactory.formatTopCounts(layerSummary.get("family"), 8)).append("\n");
            ctx.append("  - Layer subtype: ").append(AiBuildingRequestFactory.formatTopCounts(layerSummary.get("subtype"), 8)).append("\n");

            boolean hasTerrain = FabricLoader.getInstance().isModLoaded("buildpali-terrain");
            boolean has3dio = FabricLoader.getInstance().isModLoaded("buildpali-3dio");
            if (!hasTerrain) {
                ctx.append("\n[CRITICAL CONSTRAINT] buildpali-terrain mod is MISSING. Do NOT output '/bp generate terrain' commands. Fallback: use '/bp generate' or '/bp edit' to modify terrain blocks.\n");
            }
            if (!has3dio) {
                ctx.append("\n[CRITICAL CONSTRAINT] buildpali-3dio mod is MISSING. Do NOT output '/bp schematic' or '/bp generate' commands.\n");
            }

            AiStructureSupport.StructureInfo structureInfo = AiStructureSupport.analyzeStructure(world, pos);
            if (structureInfo.hasStructure) {
                ctx.append("\nStructure Analysis:\n");
                ctx.append("  - Building detected: ").append(structureInfo.buildingType).append("\n");
                ctx.append("  - Size: ").append(structureInfo.width).append("x").append(structureInfo.height)
                        .append("x").append(structureInfo.depth).append(" blocks\n");
                ctx.append("  - Primary materials:\n");
                structureInfo.materials.forEach((mat, count) ->
                        ctx.append("    * ").append(mat).append(": ").append(count).append(" blocks\n"));
                if (structureInfo.hasRoof) {
                    ctx.append("  - Roof: ").append(structureInfo.roofMaterial).append("\n");
                }
                if (structureInfo.hasFloor) {
                    ctx.append("  - Floor: ").append(structureInfo.floorMaterial).append("\n");
                }
                if (structureInfo.wallThickness > 0) {
                    ctx.append("  - Wall thickness: ").append(structureInfo.wallThickness).append(" blocks\n");
                }
                if (structureInfo.stories > 1) {
                    ctx.append("  - Stories: ").append(structureInfo.stories).append("\n");
                }
            }

            ctx.append("\nnearby_blocks: ");
            HashMap<String, Integer> blockCounts = new HashMap<>();
            int totalBlocks = 0;

            for (int x = -8; x <= 8; x++) {
                for (int y = -4; y <= 4; y++) {
                    for (int z = -8; z <= 8; z++) {
                        BlockPos blockPos = pos.add(x, y, z);
                        if (blockPos.getY() < world.getBottomY() || blockPos.getY() >= world.getTopY()) {
                            continue;
                        }
                        var blockState = world.getBlockState(blockPos);
                        if (!blockState.isAir()) {
                            String blockName = blockState.getBlock().getName().getString();
                            blockCounts.put(blockName, blockCounts.getOrDefault(blockName, 0) + 1);
                            totalBlocks++;
                        }
                    }
                }
            }

            var sortedBlocks = blockCounts.entrySet().stream()
                    .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                    .limit(5)
                    .toList();

            if (sortedBlocks.isEmpty()) {
                ctx.append("air(100%)");
            } else {
                List<String> blockStrs = new ArrayList<>();
                for (var entry : sortedBlocks) {
                    int percentage = totalBlocks > 0 ? (entry.getValue() * 100) / totalBlocks : 0;
                    String blockName = entry.getKey().replace("block.minecraft.", "");
                    blockStrs.add(blockName + "(" + percentage + "%)");
                }
                ctx.append(String.join(", ", blockStrs));
            }

            var entities = world.getOtherEntities(player, player.getBoundingBox().expand(32.0), e -> true);
            if (!entities.isEmpty()) {
                ctx.append("\nNearby entities (").append(entities.size()).append(" total):\n");
                HashMap<String, Integer> entityCounts = new HashMap<>();
                for (var entity : entities) {
                    String name = entity.getType().getName().getString();
                    entityCounts.put(name, entityCounts.getOrDefault(name, 0) + 1);
                }
                entityCounts.entrySet().stream()
                        .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                        .limit(10)
                        .forEach(entry -> ctx.append("  - ").append(entry.getKey())
                                .append(": ").append(entry.getValue()).append("\n"));
            }

            try {
                String dimension = world.getRegistryKey().getValue().toString();
                if (dimension.contains("overworld")) {
                    ctx.append("\nEnvironment analysis:\n");

                    boolean nearWater = false;
                    boolean nearLava = false;
                    for (int x = -10; x <= 10; x += 3) {
                        for (int y = -3; y <= 3; y++) {
                            for (int z = -10; z <= 10; z += 3) {
                                BlockPos checkPos = pos.add(x, y, z);
                                if (checkPos.getY() >= world.getBottomY() && checkPos.getY() < world.getTopY()) {
                                    var state = world.getBlockState(checkPos);
                                    if (state.getFluidState().isStill() || !state.getFluidState().isEmpty()) {
                                        var fluid = state.getFluidState().getFluid();
                                        if (fluid.toString().contains("water")) nearWater = true;
                                        if (fluid.toString().contains("lava")) nearLava = true;
                                    }
                                }
                            }
                        }
                    }
                    if (nearWater) ctx.append("  - Near water source\n");
                    if (nearLava) ctx.append("  - Near lava source\n");

                    groundLevel = AiTextSupport.findGroundLevel(world, pos);
                    int heightDiff = pos.getY() - groundLevel;
                    if (heightDiff > 10) {
                        ctx.append("  - Elevated position (+").append(heightDiff).append(" from ground)\n");
                    } else if (heightDiff < -5) {
                        ctx.append("  - Underground (").append(-heightDiff).append(" below ground)\n");
                    }
                }
            } catch (Exception ignored) {}

            try {
                String playerId = player.getUuidAsString();
                String selection = getPlayerSelection(playerId);
                if (selection != null && !selection.contains("not")) {
                    ctx.append("\nSelection: ").append(selection).append("\n");
                }
            } catch (Exception ignored) {}

            return ctx.toString();
        } catch (Exception e) {
            return "Context unavailable: " + e.getMessage();
        }
    }

    public static String getPlayerSelection(String playerId) {
        try {
            return "unknown (core not loaded)";
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Schema & Snapshot delegation

    public static BlockRegistrySnapshot discoverBlockRegistry(ServerWorld world) {
        return new BlockRegistrySnapshot(AiBuildingRequestFactory.discoverBlockRegistry(world));
    }

    public static BuildingGenerationRequest buildGenerationRequest(ServerCommandSource source,
                                                                   String goal,
                                                                   int anchorX,
                                                                   int anchorY,
                                                                   int anchorZ) {
        return AiBuildingRequestFactory.buildGenerationRequest(source, goal, anchorX, anchorY, anchorZ);
    }

    public static Map<String, Object> toRequestArtifact(BuildingGenerationRequest request) {
        return AiBuildingRequestFactory.toRequestArtifact(request);
    }

    public static String appendRequestSummary(String baseContext, BuildingGenerationRequest request) {
        return AiBuildingRequestFactory.appendRequestSummary(baseContext, request);
    }

    public static class BlockRegistrySnapshot {
        private final AiBuildingRequestFactory.BlockRegistrySnapshot delegate;

        public BlockRegistrySnapshot(List<String> allowedBlocks,
                                     List<String> forbiddenBlocks,
                                     Map<String, Integer> modNamespaceCounts,
                                     Map<String, Map<String, Integer>> layerSummary) {
            this.delegate = new AiBuildingRequestFactory.BlockRegistrySnapshot(allowedBlocks, forbiddenBlocks, modNamespaceCounts, layerSummary);
        }

        public BlockRegistrySnapshot(AiBuildingRequestFactory.BlockRegistrySnapshot delegate) {
            this.delegate = delegate;
        }

        public List<String> allowedBlocks() { return delegate.allowedBlocks(); }
        public List<String> forbiddenBlocks() { return delegate.forbiddenBlocks(); }
        public Map<String, Integer> modNamespaceCounts() { return delegate.modNamespaceCounts(); }
        public Map<String, Map<String, Integer>> layerSummary() { return delegate.layerSummary(); }
        public int moddedBlockCount() { return delegate.moddedBlockCount(); }
    }
}