package dev.buildpali.core.platform.fabric.v1_21_1.service.brush;

import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.protection.LandProtectionGuard;
import dev.buildpali.core.logic.shape.MeshDeformEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.UtilCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.history.ChangeSetImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 서버 사이드 조각/지형 변형 액션 처리기.
 * 클라이언트로부터 전달된 SculptActionPayload를 권한 및 레이트 리밋 검사 후 메시 엔진을 통해 적용합니다.
 * 스트로크 단위로 변경 사항을 묶어 HistoryService(/bp undo)와 완전 연동됩니다.
 */
public final class ServerSculptHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-sculpt");
    private static final Pattern COMMA_PATTERN = Pattern.compile(",");

    /** Per-player sculpt rate limiter (ms timestamp of last handled packet). */
    private static final Map<UUID, Long> SCULPT_LAST_MS = new ConcurrentHashMap<>();
    /** Minimum ms between sculpt packets per player (server-side rate limiting: 100ms = 2 ticks). */
    private static final long SCULPT_MIN_INTERVAL_MS = 100L;

    /** Single-stroke undo session per player. */
    private static class StrokeSession {
        final String playerId;
        final String opName;
        final ChangeSetImpl changeSet;
        final MinecraftServer server;
        ScheduledFuture<?> commitFuture;

        StrokeSession(String playerId, String opName, MinecraftServer server) {
            this.playerId = playerId;
            this.opName = opName;
            this.changeSet = new ChangeSetImpl("Sculpt: " + opName, playerId);
            this.server = server;
        }
    }

    /**
     * Fast zero-alloc / weighted random pattern sampler for sculpt brushes.
     * Supports single block ("stone"), random comma list ("stone,andesite"),
     * and weighted percentage tokens ("70%stone,20%andesite,10%gravel").
     */
    private static class PatternSampler {
        private final boolean isSingle;
        private final String singleBlock;
        private final List<String> blocks;
        private final double[] cumulativeWeights;
        private final double totalWeight;
        private final Random random = new Random();

        PatternSampler(String patternExpr) {
            if (patternExpr == null || patternExpr.isBlank()) {
                isSingle = true;
                singleBlock = "minecraft:grass_block";
                blocks = null;
                cumulativeWeights = null;
                totalWeight = 0;
                return;
            }
            String trimmed = patternExpr.trim();
            if (!trimmed.contains(",") && !trimmed.contains("%") && !trimmed.contains("(")) {
                isSingle = true;
                singleBlock = trimmed.contains(":") ? trimmed : "minecraft:" + trimmed;
                blocks = null;
                cumulativeWeights = null;
                totalWeight = 0;
                return;
            }
            List<String> tokens = MaskParser.splitTop(trimmed, ',', false);
            List<String> bList = new ArrayList<>(tokens.size());
            List<Double> wList = new ArrayList<>(tokens.size());
            double sum = 0;
            for (String t : tokens) {
                String token = t.trim();
                if (token.isEmpty()) continue;
                double weight = 1.0;
                String blockName = token;
                String lower = token.toLowerCase(Locale.ROOT);
                if (lower.startsWith("weight(") && token.endsWith(")")) {
                    List<String> wArgs = MaskParser.splitTop(token.substring("weight(".length(), token.length() - 1), ',', false);
                    if (wArgs.size() == 2) {
                        try {
                            weight = Double.parseDouble(wArgs.get(0).trim());
                            blockName = wArgs.get(1).trim();
                        } catch (Exception ignored) {}
                    }
                } else {
                    int percentIdx = token.indexOf('%');
                    if (percentIdx > 0) {
                        try {
                            weight = Double.parseDouble(token.substring(0, percentIdx).trim());
                            blockName = token.substring(percentIdx + 1).trim();
                        } catch (Exception ignored) {}
                    }
                }
                if (!blockName.isEmpty()) {
                    String fullId = blockName.contains(":") ? blockName : "minecraft:" + blockName;
                    bList.add(fullId);
                    sum += Math.max(0.01, weight);
                    wList.add(sum);
                }
            }
            if (bList.isEmpty()) {
                isSingle = true;
                singleBlock = "minecraft:grass_block";
                blocks = null;
                cumulativeWeights = null;
                totalWeight = 0;
            } else if (bList.size() == 1) {
                isSingle = true;
                singleBlock = bList.get(0);
                blocks = null;
                cumulativeWeights = null;
                totalWeight = 0;
            } else {
                isSingle = false;
                singleBlock = null;
                blocks = bList;
                cumulativeWeights = new double[wList.size()];
                for (int i = 0; i < wList.size(); i++) cumulativeWeights[i] = wList.get(i);
                totalWeight = sum;
            }
        }

        String sample() {
            if (isSingle) return singleBlock;
            double r = random.nextDouble() * totalWeight;
            for (int i = 0; i < cumulativeWeights.length; i++) {
                if (r <= cumulativeWeights[i]) return blocks.get(i);
            }
            return blocks.get(blocks.size() - 1);
        }
    }

    private static final Map<UUID, StrokeSession> ACTIVE_SESSIONS = new ConcurrentHashMap<>();
    private static final ScheduledExecutorService STROKE_SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "buildpali-sculpt-stroke-committer");
        t.setDaemon(true);
        return t;
    });

    private ServerSculptHandler() {}

    /**
     * 클라이언트가 전송한 조각 액션을 처리합니다.
     */
    public static void handleSculptAction(ServerPlayerEntity player, SculptActionPayload payload) {
        if (player == null || payload == null) return;
        try {
            // ── 1. Server-side rate limit ─────────────────────────────────────
            long now = System.currentTimeMillis();
            Long last = SCULPT_LAST_MS.put(player.getUuid(), now);
            if (last != null && (now - last) < SCULPT_MIN_INTERVAL_MS) return;

            // ── 2. Permission check ───────────────────────────────────────────
            if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.sculpt", 2)) return;

            // ── 3. Parse & validate params ────────────────────────────────────
            int radius = Math.clamp(payload.radius(), 1, 64);
            double strength = Math.clamp(payload.strength(), 0.1, 50.0);

            MeshDeformEngine.Op op;
            try {
                op = MeshDeformEngine.Op.valueOf(payload.op().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                op = MeshDeformEngine.Op.RAISE;
            }

            MeshDeformEngine.Falloff falloff;
            try {
                falloff = MeshDeformEngine.Falloff.valueOf(payload.falloff().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                falloff = MeshDeformEngine.Falloff.COSINE;
            }

            String material = (payload.material() == null || payload.material().isBlank())
                ? "minecraft:grass_block" : payload.material();

            ServerWorld world = player.getServerWorld();
            BlockPos centre = payload.center();
            BlockPos3i centerBp = new BlockPos3i(centre.getX(), centre.getY(), centre.getZ());

            // ── 4. High-performance Surface Finder (O(1) Heightmap + Local Bounded Fallback)
            int cy = centre.getY();
            int searchTop = Math.min(world.getTopY() - 1, cy + radius + 4);
            int searchBottom = Math.max(world.getBottomY(), cy - radius - 4);
            BlockPos.Mutable surfPos = new BlockPos.Mutable();

            BiFunction<Integer, Integer, Integer> surfaceFinder = (bx, bz) -> {
                int worldSurfaceY = world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1;
                // If the sculpt center is near or above the surface, heightmap gives exact O(1) top block
                if (cy >= worldSurfaceY - 4) {
                    return worldSurfaceY;
                }
                // Otherwise (cave / overhang / cliff underside), search only within brush local Y window
                for (int y = searchTop; y >= searchBottom; y--) {
                    if (!world.getBlockState(surfPos.set(bx, y, bz)).isAir()) {
                        return y;
                    }
                }
                return worldSurfaceY >= 0 ? worldSurfaceY : -1;
            };

            // ── 5. World accessor (Zero-Allocation via MutableBlockPos) ──────
            BlockPos.Mutable mutablePos = new BlockPos.Mutable();
            MeshDeformEngine.BlockAccessor3i accessor = (x, y, z) -> Registries.BLOCK
                .getId(world.getBlockState(mutablePos.set(x, y, z)).getBlock()).toString();

            MeshDeformEngine.BrushShape shape;
            try {
                shape = MeshDeformEngine.BrushShape.valueOf(
                    payload.shape() != null ? payload.shape().toUpperCase(Locale.ROOT) : "SPHERE");
            } catch (IllegalArgumentException e) {
                shape = MeshDeformEngine.BrushShape.SPHERE;
            }

            String mask = payload.mask() != null ? payload.mask() : "";

            // ── 6. Compute deformation ────────────────────────────────────────
            List<MeshDeformEngine.BlockChange> changes =
                MeshDeformEngine.compute(
                    surfaceFinder, accessor, centerBp,
                    radius, strength, op, falloff, material, centre.getY(),
                    shape, mask);

            // ── 7. Stroke session retrieval (grouping rapid packets into 1 undo entry)
            UUID playerUuid = player.getUuid();
            String playerId = player.getUuidAsString();
            MeshDeformEngine.Op finalOp = op;
            StrokeSession session = ACTIVE_SESSIONS.compute(playerUuid, (uid, existing) -> {
                if (existing != null && !existing.opName.equalsIgnoreCase(finalOp.name())) {
                    commitStroke(uid, existing);
                    return new StrokeSession(playerId, finalOp.name(), player.getServer());
                }
                return existing != null ? existing : new StrokeSession(playerId, finalOp.name(), player.getServer());
            });

            // ── 8. Apply changes (fast mode aware with state caching & batch flags) ──
            boolean fastMode = UtilCommands.isFastMode(playerId);
            // Flags: 2 = NOTIFY_LISTENERS, 16 = SKIP_NEIGHBOR_REACTIONS, 64 = MOVED, 128 = SKIP_LIGHTING
            int flags = fastMode
                ? (2 | 16 | 64 | 128)
                : (2 | 16);

            Map<String, BlockState> stateCache = new HashMap<>(8);
            Map<Block, String> oldIdCache = new HashMap<>(8);
            Set<ChunkPos> affectedChunks = new HashSet<>();
            PatternSampler sampler = new PatternSampler(material);
            BlockPos.Mutable mcPos = new BlockPos.Mutable();
            LandProtectionGuard guard = new LandProtectionGuard(FabricLandProtectionService.checkerFor(world, player));

            for (MeshDeformEngine.BlockChange c : changes) {
                BlockPos3i p = c.pos();
                mcPos.set(p.getX(), p.getY(), p.getZ());
                if (!world.isInBuildLimit(mcPos)) continue;
                if (guard.isActive() && !guard.canModifyAndCount(p.getX(), p.getY(), p.getZ())) continue;
                try {
                    String id = c.isRemoval() ? "minecraft:air" : sampler.sample();
                    BlockState state = stateCache.computeIfAbsent(id, k -> {
                        Block block = Registries.BLOCK
                            .getOrEmpty(Identifier.of(k)).orElse(null);
                        return block != null ? block.getDefaultState() : null;
                    });
                    if (state != null) {
                        BlockState oldState = world.getBlockState(mcPos);
                        if (!oldState.equals(state)) {
                            // Record to undo stroke session before modifying
                            String oldId = oldIdCache.computeIfAbsent(oldState.getBlock(), b -> Registries.BLOCK.getId(b).toString());
                            session.changeSet.recordBlockChange(
                                p,
                                SimpleBlock.of(oldId),
                                SimpleBlock.of(id)
                            );
                            PlacementPhysics.clearBlockEntityForReplace(world, mcPos, state);
                            world.setBlockState(mcPos, state, flags);
                            affectedChunks.add(new ChunkPos(mcPos));
                        }
                    }
                } catch (Exception ignored) {}
            }

            // Schedule debounce commit (800ms after last packet of this stroke)
            synchronized (session) {
                if (session.commitFuture != null && !session.commitFuture.isDone()) {
                    session.commitFuture.cancel(false);
                }
                session.commitFuture = STROKE_SCHEDULER.schedule(
                    () -> commitStroke(playerUuid, session),
                    800L,
                    TimeUnit.MILLISECONDS
                );
            }

            // Batch mark chunks for saving & client lighting update if lighting was deferred
            if (fastMode && !affectedChunks.isEmpty()) {
                for (ChunkPos cp : affectedChunks) {
                    WorldChunk wc = world.getWorldChunk(cp.getStartPos());
                    if (wc != null) {
                        wc.setNeedsSaving(true);
                    }
                }
            }
            if (guard.skippedCount() > 0) {
                player.sendMessage(
                    dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(
                        "msg.protection.skipped_blocks", "count", String.valueOf(guard.skippedCount())),
                    false);
            }

        } catch (Exception e) {
            LOGGER.warn("handleSculptAction error for {}", player.getName().getString(), e);
        }
    }

    /**
     * Commits a stroke session to the player's HistoryService stack.
     */
    private static void commitStroke(UUID uuid, StrokeSession session) {
        ACTIVE_SESSIONS.remove(uuid, session);
        if (!session.changeSet.isEmpty()) {
            HistoryService historyService = CommandServices.getHistoryService();
            if (historyService != null) {
                historyService.record(session.playerId, session.changeSet);
                UnifiedHistoryService.recordBlockEdit(session.playerId);
                LOGGER.debug("Committed sculpt stroke for player {} ({} blocks)", session.playerId, session.changeSet.size());

                if (session.server != null) {
                    ServerPlayerEntity sp = session.server.getPlayerManager().getPlayer(uuid);
                    if (sp != null) {
                        sp.sendMessage(
                            Text.translatable("gui.sculpt.stroke_committed", session.changeSet.size()),
                            true
                        );
                    }
                }
            }
        }
    }

    /**
     * Flushes any pending stroke session for a player immediately (e.g. on disconnect or mode exit).
     */
    public static void flushPlayerStroke(UUID uuid) {
        StrokeSession s = ACTIVE_SESSIONS.remove(uuid);
        if (s != null) {
            synchronized (s) {
                if (s.commitFuture != null) {
                    s.commitFuture.cancel(false);
                }
            }
            commitStroke(uuid, s);
        }
    }
}
