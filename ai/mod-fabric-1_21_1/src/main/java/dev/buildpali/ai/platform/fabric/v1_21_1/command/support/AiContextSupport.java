package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;
import java.util.HashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Identifier;


import dev.buildpali.ai.logic.analysis.MaterialClassifier;
import dev.buildpali.ai.logic.pipeline.schema.BuildingGenerationRequest;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 컨텍스트/응답 처리 보조 함수.
 *
 * <p>{@link dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands}에서
 * 분리된 helper들. 이전 단계에서는 작은 함수만 옮겼으나, 본 단계에서
 * Agent/Plan 핸들러 분리에 필요한 공통 코어({@code applyOffsetCommand},
 * {@code runCommands}, {@code initialAnchorStrings})까지 일괄 이전했다.
 */
public final class AiContextSupport {
    private static final Logger LOG = LoggerFactory.getLogger(AiContextSupport.class);

    /**
     * 플레이어 별 초기 앵커 좌표 ("x,y,z" 형식).
     * <p>{@code applyOffsetCommand}가 LLM이 생성한 {@code @offset dx dy dz} 명령을
     * 실제 절대 좌표로 변환할 때 참조한다.
     */
    public static final Map<String, String> initialAnchorStrings = new ConcurrentHashMap<>();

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
            player.sendMessage(Text.translatable("ai.chat.empty"), false);
            return;
        }
        for (String line : raw.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            player.sendMessage(Text.translatable("ai.chat.line", trimmed), false);
        }
    }

    // ------------------------------------------------------------------
    // Command execution

    /**
     * AI가 생성한 명령 리스트를 순서대로 실행. 각 명령은 {@code @offset} 헤더를
     * 가져야 하며, 누락 시 건너뛴다.
     */
    public static void runCommands(ServerCommandSource source, List<String> commands, String playerId) {
        var mgr = source.getServer().getCommandManager();
        for (String cmd : commands) {
            String injected = applyOffsetCommand(cmd, playerId);
            if (injected == null || injected.isBlank()) {
                source.sendFeedback(() -> Text.translatable("ai.cmd.skip_no_offset", cmd), false);
                continue;
            }
            String withSlash = injected.startsWith("/") ? injected : "/" + injected;
            try {
                mgr.executeWithPrefix(source, withSlash);
            } catch (Exception e) {
                source.sendError(Text.translatable("ai.cmd.run_failed", injected, e.getMessage()));
            }
        }
    }

    /**
     * {@code @offset dx dy dz /bp ...} 헤더가 붙은 LLM 명령을 실제 절대 좌표
     * BuildPali 명령으로 변환한다.
     *
     * @return 변환된 명령 문자열, 또는 헤더가 없으면 {@code null}.
     */
    public static String applyOffsetCommand(String cmd, String playerId) {
        if (cmd == null) return null;
        String trimmed = cmd.trim();
        if (trimmed.isEmpty()) return cmd;

        String lower = trimmed.toLowerCase();
        if (!lower.startsWith("@offset ")) {
            LOG.warn("Missing @offset, skipping command: {}", cmd);
            return null;
        }

        String[] tokens = trimmed.split("\\s+");
        if (tokens.length < 5) {
            LOG.warn("Invalid @offset format (less than 5 tokens): {}", cmd);
            return cmd;
        }

        int dx;
        int dy;
        int dz;
        try {
            dx = Integer.parseInt(tokens[1]);
            dy = Integer.parseInt(tokens[2]);
            dz = Integer.parseInt(tokens[3]);
        } catch (NumberFormatException e) {
            LOG.warn("Invalid @offset numbers: {}", cmd);
            return cmd;
        }

        String anchorString = initialAnchorStrings.get(playerId);
        if (anchorString == null) {
            LOG.warn("No initial anchor for player {}, skipping @offset injection", playerId);
            return cmd;
        }

        String[] parts = anchorString.split(",");
        if (parts.length != 3) {
            LOG.warn("Invalid anchor format: {}", anchorString);
            return cmd;
        }

        int baseX;
        int baseY;
        int baseZ;
        try {
            baseX = Integer.parseInt(parts[0]);
            baseY = Integer.parseInt(parts[1]);
            baseZ = Integer.parseInt(parts[2]);
        } catch (NumberFormatException e) {
            LOG.warn("Failed to parse anchor coordinates: {}", anchorString);
            return cmd;
        }

        int x = baseX + dx;
        int y = baseY + dy;
        int z = baseZ + dz;

        // tokens: [0]=@offset, [1..3]=dx,dy,dz, [4]=/bp, [5..]=실제 명령 인자
        StringBuilder out = new StringBuilder();
        for (int i = 5; i < tokens.length; i++) {
            if (i > 5) out.append(' ');
            out.append(tokens[i]);
        }

        return "bp " + out + " " + x + " " + y + " " + z;
    }

    // ------------------------------------------------------------------
    // Ground / anchor / structure-type helpers
    // (이전 위치: AiCommands.detectGroundLevel / resolveAnchor / getSelectionBounds /
    //  isAerialStructure / adjustAnchorForStructureType)

    /** 위에서부터 아래로 스캔하여 최상단 고체 블록의 Y+1 좌표 반환. 없으면 0. */
    public static int detectGroundLevel(ServerWorld world, int x, int z) {
        int topY = world.getTopY();
        int bottomY = world.getBottomY();
        for (int y = topY - 1; y >= bottomY; y--) {
            BlockPos blockPos = new BlockPos(x, y, z);
            BlockState blockState = world.getBlockState(blockPos);
            if (!blockState.isAir()) {
                return y + 1;
            }
        }
        return 0;
    }

    /**
     * 앵커(기준 좌표) 결정 우선순위:
     * 1) 선택영역(Selection) 중심
     * 2) 플레이어 시선 raycast 충돌점
     * 3) 플레이어 X/Z 위 지면 좌표
     */
    public static int[] resolveAnchor(ServerCommandSource source) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            ServerWorld world = source.getWorld();
            if (player == null || world == null) return null;

            int[] selectionBounds = getSelectionBounds(player);
            if (selectionBounds != null) {
                int minX = selectionBounds[0];
                int minY = selectionBounds[1];
                int maxX = selectionBounds[3];
                int maxZ = selectionBounds[5];

                int centerX = (minX + maxX) / 2;
                int centerZ = (selectionBounds[2] + maxZ) / 2;
                int groundY = detectGroundLevel(world, centerX, centerZ);
                int baseY = Math.max(minY, groundY);
                return new int[] {centerX, baseY, centerZ};
            }

            HitResult hit = player.raycast(128.0, 0.0f, false);
            if (hit instanceof BlockHitResult blockHit) {
                BlockPos hitPos = blockHit.getBlockPos();
                int groundY = detectGroundLevel(world, hitPos.getX(), hitPos.getZ());
                return new int[] {hitPos.getX(), groundY, hitPos.getZ()};
            }

            BlockPos pos = player.getBlockPos();
            int groundY = detectGroundLevel(world, pos.getX(), pos.getZ());
            return new int[] {pos.getX(), groundY, pos.getZ()};
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Core 모듈의 PlayerSelection 서비스에서 선택영역 경계 반환. Core가 없으면 null.
     * 반환: [minX, minY, minZ, maxX, maxY, maxZ]
     */
    public static int[] getSelectionBounds(ServerPlayerEntity player) {
        try {
            Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object selService = coreModClass.getMethod("getPlayerSelection", String.class)
                    .invoke(null, player.getUuidAsString());

            if (selService != null) {
                boolean isComplete = (boolean) selService.getClass().getMethod("isComplete").invoke(selService);
                if (isComplete) {
                    Object min = selService.getClass().getMethod("getMin").invoke(selService);
                    Object max = selService.getClass().getMethod("getMax").invoke(selService);
                    if (min != null && max != null) {
                        int minX = (int) min.getClass().getMethod("getX").invoke(min);
                        int minY = (int) min.getClass().getMethod("getY").invoke(min);
                        int minZ = (int) min.getClass().getMethod("getZ").invoke(min);
                        int maxX = (int) max.getClass().getMethod("getX").invoke(max);
                        int maxY = (int) max.getClass().getMethod("getY").invoke(max);
                        int maxZ = (int) max.getClass().getMethod("getZ").invoke(max);
                        return new int[] {minX, minY, minZ, maxX, maxY, maxZ};
                    }
                }
            }
        } catch (Exception ignored) {
            // Core 모듈 접근 불가 무시
        }
        return null;
    }

    /**
     * 프롬프트의 키워드를 분석하여 공중 구조물인지 판단.
     * 명시적 공중 키워드 → true, 명시적 지상 키워드 또는 일반 건물 키워드 → false, 기본값 false.
     */
    public static boolean isAerialStructure(String prompt) {
        if (prompt == null) return false;
        String lower = prompt.toLowerCase();

        String[] aerialKeywords = {
            "공중", "하늘", "떠있는", "떠 있는", "floating", "aerial", "sky", "flying",
            "구름", "cloud", "부유", "levitat", "airborne",
            "공중 도시", "하늘 섬", "sky island", "floating island",
            "비행", "flight", "hover"
        };
        for (String keyword : aerialKeywords) {
            if (lower.contains(keyword)) return true;
        }

        String[] groundKeywords = {
            "지상", "땅", "바닥", "ground", "floor", "base",
            "기초", "foundation", "underground", "지하"
        };
        for (String keyword : groundKeywords) {
            if (lower.contains(keyword)) return false;
        }

        String[] groundStructures = {
            "집", "house", "home", "건물", "building",
            "성", "castle", "fort", "fortress", "요새",
            "탑", "tower", "타워",
            "궁전", "palace", "저택", "mansion",
            "신전", "temple", "shrine", "사원",
            "피라미드", "pyramid",
            "다리", "bridge", "교량",
            "벽", "wall", "담",
            "문", "gate", "door",
            "마을", "village", "town", "도시", "city"
        };
        for (String s : groundStructures) {
            if (lower.contains(s)) return false;
        }

        String[] possibleAerialStructures = {
            "플랫폼", "platform",
            "전망대", "observatory", "lookout",
            "등대", "lighthouse", "beacon"
        };
        for (String s : possibleAerialStructures) {
            if (lower.contains(s)) return false;
        }
        return false;
    }

    /**
     * 구조물 유형(공중/지상)에 따라 앵커 Y 좌표를 자동 보정.
     */
    public static int[] adjustAnchorForStructureType(ServerCommandSource source,
                                                     int[] anchor,
                                                     boolean shouldBeAerial,
                                                     String prompt) {
        if (anchor == null || anchor.length != 3) return anchor;
        try {
            ServerPlayerEntity player = source.getPlayer();
            ServerWorld world = source.getWorld();
            if (player == null || world == null) return anchor;

            int x = anchor[0];
            int y = anchor[1];
            int z = anchor[2];

            int groundY = detectGroundLevel(world, x, z);
            int heightAboveGround = y - groundY;

            if (shouldBeAerial) {
                if (heightAboveGround >= 5) {
                    LOG.info("[AI ANCHOR] 공중 구조물 감지 - 공중 좌표 유지: Y={} (지면+{})", y, heightAboveGround);
                    source.sendFeedback(() -> Text.translatable("ai.anchor.aerial_keep"), false);
                    return anchor;
                } else {
                    int aerialY = groundY + 20;
                    LOG.info("[AI ANCHOR] 공중 구조물이지만 지상에 있음 - 높이 조정: Y={} -> Y={}", y, aerialY);
                    source.sendFeedback(() -> Text.translatable("ai.anchor.aerial_lift"), false);
                    return new int[] {x, aerialY, z};
                }
            } else {
                if (heightAboveGround < 10) {
                    if (y != groundY) {
                        LOG.info("[AI ANCHOR] 지상 구조물 - 지면으로 조정: Y={} -> Y={}", y, groundY);
                        source.sendFeedback(() -> Text.translatable("ai.anchor.ground_adjust"), false);
                    }
                    return new int[] {x, groundY, z};
                } else {
                    final int delta = heightAboveGround;
                    LOG.info("[AI ANCHOR] 지상 구조물이지만 공중에 있음 - 지면으로 조정: Y={} -> Y={} (-{}블록)",
                            y, groundY, heightAboveGround);
                    source.sendFeedback(() -> Text.translatable("ai.anchor.ground_lower", delta), false);
                    return new int[] {x, groundY, z};
                }
            }
        } catch (Exception e) {
            LOG.warn("[AI ANCHOR] 좌표 조정 실패: {}", e.getMessage());
            return anchor;
        }
    }

    // ------------------------------------------------------------------
    // buildContext — AI에게 전달할 월드 상태 요약 텍스트 생성

    /**
     * 플레이어 주변 컨텍스트 (위치/지형/주변 블록/엔티티/구조물 등)를 LLM 프롬프트용
     * 멀티라인 문자열로 반환.
     *
     * <p>의존: {@link #detectGroundLevel} / {@link AiTextSupport#getTimeOfDayDescription} /
     * {@link AiTextSupport#findGroundLevel} / {@link AiStructureSupport#analyzeStructure} /
     * {@link AiStructureSupport#getSelectionInfo} + {@link #getPlayerSelection} (Core stub)
     */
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

            var biome = world.getBiome(pos);
            ctx.append("\nBiome: ").append(biome.getKey().map(k -> k.getValue().toString()).orElse("unknown")).append("\n");
            ctx.append("Time: ").append(world.getTimeOfDay() % 24000).append(" ticks (")
                    .append(AiTextSupport.getTimeOfDayDescription(world.getTimeOfDay() % 24000)).append(")\n");
            ctx.append("Weather: ").append(world.isRaining() ? (world.isThundering() ? "thunderstorm" : "rain") : "clear").append("\n");
            ctx.append("Light Level: ").append(world.getLightLevel(pos)).append("/15\n");

            BlockRegistrySnapshot registrySnapshot = discoverBlockRegistry(world);
            ctx.append("\nBlock Registry Analysis:\n");
            ctx.append("  - Allowed blocks: ").append(registrySnapshot.allowedBlocks().size()).append("\n");
            ctx.append("  - Forbidden blocks: ").append(registrySnapshot.forbiddenBlocks().size()).append("\n");
            ctx.append("  - Modded blocks: ").append(registrySnapshot.moddedBlockCount()).append("\n");
            ctx.append("  - Mod namespaces: ").append(formatTopCounts(registrySnapshot.modNamespaceCounts(), 8)).append("\n");

            Map<String, Map<String, Integer>> layerSummary = registrySnapshot.layerSummary();
            ctx.append("  - Layer role: ").append(formatTopCounts(layerSummary.get("role"), 6)).append("\n");
            ctx.append("  - Layer family: ").append(formatTopCounts(layerSummary.get("family"), 8)).append("\n");
            ctx.append("  - Layer subtype: ").append(formatTopCounts(layerSummary.get("subtype"), 8)).append("\n");

            // Check for missing optional sub-mods to append constraints
            boolean hasTerrain = FabricLoader.getInstance().isModLoaded("buildpali-terrain");
            boolean has3dio = FabricLoader.getInstance().isModLoaded("buildpali-3dio");
            if (!hasTerrain) {
                ctx.append("\n[CRITICAL CONSTRAINT] buildpali-terrain mod is MISSING. Do NOT output '/bp terrain' commands. Fallback: use '/bp shape' or '/bp edit' to modify terrain blocks.\n");
            }
            if (!has3dio) {
                ctx.append("\n[CRITICAL CONSTRAINT] buildpali-3dio mod is MISSING. Do NOT output '/bp schem' or '/bp gen' commands.\n");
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

            // Nearby blocks analysis (8 block radius for efficiency)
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

            // Nearby entities (within 32 blocks)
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

            // Nearby structures (overworld only)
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
            } catch (Exception ignored) {
                // Silently skip structure analysis if it fails
            }

            // Selection info (if available from core)
            try {
                String playerId = player.getUuidAsString();
                String selection = getPlayerSelection(playerId);
                if (selection != null && !selection.contains("not")) {
                    ctx.append("\nSelection: ").append(selection).append("\n");
                }
            } catch (Exception ignored) {
                // Selection not available
            }

            return ctx.toString();
        } catch (Exception e) {
            return "Context unavailable: " + e.getMessage();
        }
    }

    /**
     * Core 모듈에서 플레이어 selection 문자열을 가져오는 stub.
     * (현재는 항상 "unknown (core not loaded)" 반환 — 향후 실제 reflection 호출로 교체 예정)
     */
    public static String getPlayerSelection(String playerId) {
        try {
            return "unknown (core not loaded)";
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 현재 런타임 레지스트리에서 사용 가능한 블록(모드 포함)을 탐색하고 레이어 분류를 집계한다.
     */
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

    /**
     * 현재 모드 블록 탐색 결과를 포함한 건축 생성 요청 스키마를 만든다.
     */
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
                .terrainValue("surfaceHeight", detectGroundLevel(world, anchorX, anchorZ))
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

    /**
     * BuildContext artifact에 넣기 위한 요청 축약 데이터.
     */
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

        // 프롬프트 폭주를 막기 위해 샘플만 넘긴다.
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


    private static String formatTopCounts(Map<String, Integer> counts, int limit) {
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

    private static List<String> sample(List<String> values, int limit) {
        if (values == null || values.isEmpty() || limit <= 0) {
            return Collections.emptyList();
        }
        int n = Math.min(limit, values.size());
        return new ArrayList<>(values.subList(0, n));
    }

    private static String inferStyle(String goal) {
        String lower = goal == null ? "" : goal.toLowerCase();
        if (containsAny(lower, "중세", "medieval", "castle", "요새")) return "medieval";
        if (containsAny(lower, "현대", "modern", "minimal")) return "modern";
        if (containsAny(lower, "일본", "japanese", "와풍")) return "japanese";
        if (containsAny(lower, "판타지", "fantasy", "마법")) return "fantasy";
        if (containsAny(lower, "industrial", "산업")) return "industrial";
        return "mixed";
    }

    private static String inferStructureType(String goal) {
        String lower = goal == null ? "" : goal.toLowerCase();
        if (containsAny(lower, "castle", "성", "fortress", "요새")) return "castle";
        if (containsAny(lower, "tower", "탑", "타워")) return "tower";
        if (containsAny(lower, "bridge", "다리", "교량")) return "bridge";
        if (containsAny(lower, "village", "마을", "city", "도시")) return "settlement";
        if (containsAny(lower, "house", "집", "home")) return "house";
        return "building";
    }

    private static String inferScale(String goal) {
        String lower = goal == null ? "" : goal.toLowerCase();
        if (containsAny(lower, "거대", "초대형", "huge", "massive", "giant")) return "xl";
        if (containsAny(lower, "대형", "large", "big")) return "large";
        if (containsAny(lower, "중형", "medium")) return "medium";
        if (containsAny(lower, "소형", "small", "tiny")) return "small";
        return "large";
    }

    private static int defaultSizeX(String scale) {
        if ("small".equals(scale)) return 24;
        if ("medium".equals(scale)) return 48;
        if ("xl".equals(scale)) return 128;
        return 64;
    }

    private static int defaultSizeY(String scale) {
        if ("small".equals(scale)) return 24;
        if ("medium".equals(scale)) return 32;
        if ("xl".equals(scale)) return 96;
        return 48;
    }

    private static int defaultSizeZ(String scale) {
        return defaultSizeX(scale);
    }

    private static boolean containsAny(String text, String... keywords) {
        if (text == null || text.isEmpty() || keywords == null) {
            return false;
        }
        for (String k : keywords) {
            if (k != null && !k.isEmpty() && text.contains(k.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    private static String getMinecraftVersion(ServerCommandSource source) {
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

        private BlockRegistrySnapshot(List<String> allowedBlocks,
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

