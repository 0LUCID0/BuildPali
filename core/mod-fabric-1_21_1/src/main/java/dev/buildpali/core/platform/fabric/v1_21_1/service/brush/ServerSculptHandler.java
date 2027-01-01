package dev.buildpali.core.platform.fabric.v1_21_1.service.brush;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import dev.buildpali.core.logic.protection.LandProtectionGuard;
import dev.buildpali.core.logic.shape.MeshDeformEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.UtilCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PatternBindings;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.buildpali.api.history.HistoryService;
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
import net.minecraft.block.BlockState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

/**
 * 서버 사이드 조각/지형 변형 액션 처리기.
 * 클라이언트로부터 전달된 SculptActionPayload를 권한 및 레이트 리밋 검사 후 메시 엔진을 통해 적용합니다.
 * 스트로크 단위로 변경 사항을 묶어 HistoryService(/bp undo)와 완전 연동됩니다.
 */
public final class ServerSculptHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-sculpt");

    /** Single-stroke undo session per player. */
    private static class StrokeSession {
        final String playerId;
        final String opName;
        final ChangeSetImpl changeSet;
        final MinecraftServer server;
        final ServerWorld world;
        ScheduledFuture<?> commitFuture;
        /** Server thread only. */
        boolean committed;

        StrokeSession(String playerId, String opName, ServerWorld world) {
            this.playerId = playerId;
            this.opName = opName;
            this.changeSet = new ChangeSetImpl("Sculpt: " + opName, playerId).madeIn(world.getRegistryKey().getValue().toString());
            this.server = world.getServer();
            this.world = world;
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
            // (ClientPackets has checked the permission and the rate)
            // ── 3. Parse & validate params ────────────────────────────────────
            // only where the land is there: a packet naming far-off coordinates made the server load or generate it at once
            if (!Float.isFinite(payload.strength()) || !player.getServerWorld().isChunkLoaded(payload.center())) return;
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
                return worldSurfaceY >= world.getBottomY() ? worldSurfaceY : null;
            };

            // an unknown block stops here and says so, not cell by cell
            try {
                PatternParser.parse(material, ShapeBlockResolver::resolveBlock);
            } catch (IllegalArgumentException e) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.bad_pattern", "pattern", material), true);
                return;
            }

            // ── 5. World accessor (Zero-Allocation via MutableBlockPos) ──────
            BlockPos.Mutable mutablePos = new BlockPos.Mutable();
            MeshDeformEngine.BlockAccessor3i accessor = (x, y, z) -> world.isChunkLoaded(mutablePos.set(x, y, z))
                ? Registries.BLOCK.getId(world.getBlockState(mutablePos).getBlock()).toString() : "minecraft:air";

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
            StrokeSession before = ACTIVE_SESSIONS.get(playerUuid);
            StrokeSession session = ACTIVE_SESSIONS.compute(playerUuid, (uid, existing) -> {
                // another world is another edit too: one undo cannot put back both
                if (existing != null && existing.opName.equalsIgnoreCase(finalOp.name()) && existing.world == world) return existing;
                return new StrokeSession(playerId, finalOp.name(), world);
            });
            if (before != null && before != session) commitStroke(playerUuid, before);

            // ── 8. Apply changes (fast mode aware with state caching & batch flags) ──
            boolean fastMode = UtilCommands.isFastMode(playerId);
            // Flags: 2 = NOTIFY_LISTENERS, 16 = SKIP_NEIGHBOR_REACTIONS, 64 = MOVED, 128 = SKIP_LIGHTING
            int flags = fastMode
                ? (2 | 16 | 64 | 128)
                : (2 | 16);

            // the engine names what each cell becomes: the material, or a block of its own (slope painting)
            Map<String, Pattern> patterns = new HashMap<>(4);
            FabricWorldAccess access = FabricWorldAccess.forPlayer(world, playerId);
            PatternContext patternContext = SessionPatternContext.of(access, playerId);
            PatternBindings.bindFor(player);
            Set<ChunkPos> affectedChunks = new HashSet<>();
            BlockPos.Mutable mcPos = new BlockPos.Mutable();
            LandProtectionGuard guard = new LandProtectionGuard(FabricLandProtectionService.checkerFor(world, player));

            // Schedule debounce commit (800ms after last packet of this stroke); first, so a failure below still leaves an undo
            synchronized (session) {
                if (session.commitFuture != null && !session.commitFuture.isDone()) {
                    session.commitFuture.cancel(false);
                }
                session.commitFuture = STROKE_SCHEDULER.schedule(
                    () -> session.server.execute(() -> commitStroke(playerUuid, session)),
                    800L,
                    TimeUnit.MILLISECONDS
                );
            }

            for (MeshDeformEngine.BlockChange c : changes) {
                BlockPos3i p = c.pos();
                mcPos.set(p.getX(), p.getY(), p.getZ());
                if (!world.isInBuildLimit(mcPos) || !world.isChunkLoaded(mcPos)) continue;
                if (guard.isActive() && !guard.canModifyAndCount(p.getX(), p.getY(), p.getZ())) continue;
                dev.buildpali.api.world.Block stood = access.getBlock(p);
                dev.buildpali.api.world.Block wanted = patterns
                    .computeIfAbsent(c.blockId(), spec -> PatternParser.parse(spec, ShapeBlockResolver::resolveBlock))
                    .apply(patternContext, p, stood);
                if (wanted == null) continue;
                BlockState state = FabricWorldAccess.stateOf(wanted, p);
                if (world.getBlockState(mcPos).equals(state)) continue;
                // with its state and data: undo puts back what stood there, not the block's default
                session.changeSet.recordBlockChange(p, stood, FabricWorldAccess.blockOf(state, null));
                PlacementPhysics.clearBlockEntityForReplace(world, mcPos, state);
                world.setBlockState(mcPos, state, flags);
                affectedChunks.add(new ChunkPos(mcPos));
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
                    BuildPaliCoreFabricMod.msg(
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
        if (session.committed) return;   // flushed as its player left, with this already on its way
        session.committed = true;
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
                            LocalizationService.translated("gui.sculpt.stroke_committed", session.changeSet.size()),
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
