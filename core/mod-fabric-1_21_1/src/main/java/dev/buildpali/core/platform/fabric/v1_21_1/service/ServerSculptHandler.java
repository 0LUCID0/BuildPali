package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.MeshDeformEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.UtilCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload;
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

/**
 * 서버 사이드 조각/지형 변형 액션 처리기.
 * 클라이언트로부터 전달된 SculptActionPayload를 권한 및 레이트 리밋 검사 후 메시 엔진을 통해 적용합니다.
 * 스트로크 단위로 변경 사항을 묶어 HistoryService(/bp undo)와 완전 연동됩니다.
 */
public final class ServerSculptHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-sculpt");

    /** Per-player sculpt rate limiter (ms timestamp of last handled packet). */
    private static final Map<UUID, Long> SCULPT_LAST_MS = new ConcurrentHashMap<>();
    /** Minimum ms between sculpt packets per player (server-side rate limiting: 100ms = 2 ticks). */
    private static final long SCULPT_MIN_INTERVAL_MS = 100L;

    /** Single-stroke undo session per player. */
    private static class StrokeSession {
        final String playerId;
        final String opName;
        final ChangeSetImpl changeSet;
        ScheduledFuture<?> commitFuture;

        StrokeSession(String playerId, String opName) {
            this.playerId = playerId;
            this.opName = opName;
            this.changeSet = new ChangeSetImpl("Sculpt: " + opName, playerId);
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
            net.minecraft.util.math.BlockPos.Mutable surfPos = new net.minecraft.util.math.BlockPos.Mutable();

            BiFunction<Integer, Integer, Integer> surfaceFinder = (bx, bz) -> {
                int worldSurfaceY = world.getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, bx, bz) - 1;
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
            net.minecraft.util.math.BlockPos.Mutable mutablePos = new net.minecraft.util.math.BlockPos.Mutable();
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
                    return new StrokeSession(playerId, finalOp.name());
                }
                return existing != null ? existing : new StrokeSession(playerId, finalOp.name());
            });

            // ── 8. Apply changes (fast mode aware with state caching & batch flags) ──
            boolean fastMode = UtilCommands.isFastMode(playerId);
            // Flags: 2 = NOTIFY_LISTENERS, 16 = SKIP_NEIGHBOR_REACTIONS, 64 = MOVED, 128 = SKIP_LIGHTING
            int flags = fastMode
                ? (2 | 16 | 64 | 128)
                : (2 | 16);

            java.util.Map<String, net.minecraft.block.BlockState> stateCache = new java.util.HashMap<>(8);
            java.util.Set<net.minecraft.util.math.ChunkPos> affectedChunks = new java.util.HashSet<>();

            for (MeshDeformEngine.BlockChange c : changes) {
                BlockPos3i p = c.pos();
                BlockPos mcPos = new BlockPos(p.getX(), p.getY(), p.getZ());
                if (!world.isInBuildLimit(mcPos)) continue;
                try {
                    String id = c.blockId().contains(":") ? c.blockId() : "minecraft:" + c.blockId();
                    net.minecraft.block.BlockState state = stateCache.computeIfAbsent(id, k -> {
                        net.minecraft.block.Block block = Registries.BLOCK
                            .getOrEmpty(Identifier.of(k)).orElse(null);
                        return block != null ? block.getDefaultState() : null;
                    });
                    if (state != null) {
                        net.minecraft.block.BlockState oldState = world.getBlockState(mcPos);
                        if (!oldState.equals(state)) {
                            // Record to undo stroke session before modifying
                            String oldId = Registries.BLOCK.getId(oldState.getBlock()).toString();
                            session.changeSet.recordBlockChange(
                                p,
                                SimpleBlock.of(oldId),
                                SimpleBlock.of(id)
                            );
                            world.setBlockState(mcPos, state, flags);
                            affectedChunks.add(new net.minecraft.util.math.ChunkPos(mcPos));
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
                for (net.minecraft.util.math.ChunkPos cp : affectedChunks) {
                    net.minecraft.world.chunk.WorldChunk wc = world.getWorldChunk(cp.getStartPos());
                    if (wc != null) {
                        wc.setNeedsSaving(true);
                    }
                }
            }

        } catch (Exception e) {
            LOGGER.warn("handleSculptAction error for {}: {}", player.getName().getString(), e.getMessage());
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
