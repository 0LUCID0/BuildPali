package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import net.minecraft.block.BlockState;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Handles Minecraft-specific biome generation operations and clipboard ghost-block network syncing.
 */
public final class ShapeBiomeGhostHelper {
    private static final Logger LOGGER = Logger.getLogger(ShapeBiomeGhostHelper.class.getName());
    private static final int MAX_GHOST_BLOCKS = 5000;

    private ShapeBiomeGhostHelper() {}

    /**
     * Reads the selection's block states and sends them to the client as a ghost-block map
     * for client-side live paste preview.
     */
    public static void sendClipboardGhostMap(
            ServerPlayerEntity player,
            ServerWorld world,
            SelectionService sel) {
        try {
            BlockPos3i min = sel.getMin();
            BlockPos3i max = sel.getMax();
            if (min == null || max == null) return;

            Map<BlockPos, Integer> ghostMap = new LinkedHashMap<>();
            int originX = min.getX(), originY = min.getY(), originZ = min.getZ();
            BlockPos.Mutable wp = new BlockPos.Mutable();
            outer:
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        wp.set(x, y, z);
                        BlockState state = world.getBlockState(wp);
                        if (state.isAir()) continue;
                        BlockPos rel = new BlockPos(
                            x - originX, y - originY, z - originZ);
                        int rawId = net.minecraft.block.Block.STATE_IDS.getRawId(state);
                        ghostMap.put(rel, rawId);
                        if (ghostMap.size() >= MAX_GHOST_BLOCKS) break outer;
                    }
                }
            }
            VisualizerNetworkHandler.sendGhostBlockMap(player, ghostMap);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "sendClipboardGhostMap failed: " + e.getMessage());
        }
    }

    /** Find a 4-arg set(int,int,int,T) method on a class or its supertypes. */
    public static Method findSetMethod(Class<?> cls) {
        for (Method m : cls.getMethods()) {
            if ("set".equals(m.getName()) && m.getParameterCount() == 4) {
                m.setAccessible(true);
                return m;
            }
        }
        return null;
    }

    /**
     * generatebiome &lt;biome&gt; — sets biome for every column in the player's selection,
     * or, when {@code explicitMin}/{@code explicitMax} are supplied (GUI biome tool: a
     * clicked point ± radius), for that cuboid instead of the selection.
     */
    public static void handleGenerateBiome(
            ServerCommandSource source,
            ServerPlayerEntity player,
            ServerWorld world,
            String biomeName,
            SelectionService sel,
            BlockPos3i explicitMin,
            BlockPos3i explicitMax,
            Scheduler scheduler,
            PlayerWorkQueue workQueue,
            String sessionId,
            AtomicBoolean isRunning,
            AtomicBoolean isCancelled,
            AtomicReference<ScheduledFuture<?>> speedFutureRef,
            AtomicInteger totalBlocksRef,
            long startTime,
            Runnable onComplete) {

        final boolean useExplicit = explicitMin != null && explicitMax != null;
        CompletableFuture.runAsync(() -> {
            try {
                if (!useExplicit && (sel == null || !sel.isComplete())) {
                    scheduler.runSync(() -> source.sendError(
                            BuildPaliCoreFabricMod.msg("msg.error", "message", "No selection! Set pos1/pos2 first.")));
                    return;
                }

                var biomeReg = world.getRegistryManager().get(RegistryKeys.BIOME);
                Identifier biomeId;
                try {
                    biomeId = Identifier.of(biomeName.contains(":") ? biomeName : "minecraft:" + biomeName);
                } catch (Exception e) {
                    scheduler.runSync(() -> source.sendError(
                            BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid biome: " + biomeName)));
                    return;
                }
                var biomeEntry = biomeReg.getEntry(biomeId);
                if (biomeEntry.isEmpty()) {
                    scheduler.runSync(() -> source.sendError(
                            BuildPaliCoreFabricMod.msg("msg.error", "message", "Unknown biome: " + biomeName)));
                    return;
                }
                var biome = biomeEntry.get();

                BlockPos3i rawMin = useExplicit ? explicitMin : sel.getMin();
                BlockPos3i rawMax = useExplicit ? explicitMax : sel.getMax();
                BlockPos3i min = BlockPos3i.of(
                        Math.min(rawMin.getX(), rawMax.getX()),
                        Math.max(world.getBottomY(), Math.min(rawMin.getY(), rawMax.getY())),
                        Math.min(rawMin.getZ(), rawMax.getZ()));
                BlockPos3i max = BlockPos3i.of(
                        Math.max(rawMin.getX(), rawMax.getX()),
                        Math.min(world.getTopY() - 1, Math.max(rawMin.getY(), rawMax.getY())),
                        Math.max(rawMin.getZ(), rawMax.getZ()));
                int modified = 0;

                BlockPos.Mutable columnPos = new BlockPos.Mutable();
                Method cachedSetMethod = null;
                Class<?> cachedContainerClass = null;

                for (int x = min.getX(); x <= max.getX(); x++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        columnPos.set(x, min.getY(), z);
                        WorldChunk chunk = world.getWorldChunk(columnPos);
                        int bx = (x & 3), bz = (z & 3);

                        for (int y = min.getY(); y <= max.getY(); y++) {
                            int sectionIdx = chunk.getSectionIndex(y);
                            if (sectionIdx < 0 || sectionIdx >= chunk.countVerticalSections()) continue;
                            var section = chunk.getSection(sectionIdx);
                            int by2 = (y & 3);
                            try {
                                var container = section.getBiomeContainer();
                                if (container.getClass() != cachedContainerClass) {
                                    cachedContainerClass = container.getClass();
                                    cachedSetMethod = findSetMethod(cachedContainerClass);
                                }
                                if (cachedSetMethod != null) {
                                    cachedSetMethod.invoke(container, bx, by2, bz, biome);
                                    modified++;
                                }
                            } catch (Exception ignored) {}
                        }
                        world.getChunk(x >> 4, z >> 4).setNeedsSaving(true);
                    }
                }

                final int total = modified;
                final String bName = biomeName;
                scheduler.runSync(() -> {
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.success",
                            "message", "Biome set to '" + bName + "' (" + total + " cells)"), false);
                    workQueue.removeJob(sessionId);
                    workQueue.finishJob();
                    if (onComplete != null) onComplete.run();
                });

            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "handleGenerateBiome error: " + e.getMessage(), e);
                scheduler.runSync(() -> {
                    source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
                    workQueue.removeJob(sessionId);
                    workQueue.finishJob();
                    if (onComplete != null) onComplete.run();
                });
            }
        });
    }
}