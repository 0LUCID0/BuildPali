package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.selection.LoadedCells;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.block.BlockState;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.core.logic.clipboard.transform.PasteStamp;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BiomeEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditorCameraChunks;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import java.util.function.Consumer;

/**
 * Handles Minecraft-specific biome generation operations and clipboard ghost-block network syncing.
 */
public final class ShapeBiomeGhostHelper {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");
    /** Maximum explicit preview cells. A dense copy needs no entries for air. */
    public static final int MAX_GHOST_BLOCKS = 5000;

    private ShapeBiomeGhostHelper() {}

    /**
     * Reads the selection's block states and sends them to the client as a ghost-block map
     * for client-side live paste preview.
     */
    public static void sendClipboardGhostMap(
            ServerPlayerEntity player,
            ServerWorld world,
            SelectionService sel) {
        var held = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        if (held != null) sendClipboardGhostMapFromClipboard(player, held);
        else sendSelectionGhostMap(player, world, sel, true);
    }

    /**
     * The selection's blocks as a ghost map. {@code clipboard=false} marks a move/clone
     * drag snapshot, which the client keeps apart from the paste preview.
     */
    public static void sendSelectionGhostMap(
            ServerPlayerEntity player,
            ServerWorld world,
            SelectionService sel,
            boolean clipboard) {
        try {
            BlockPos3i min = sel.getMin();
            BlockPos3i max = sel.getMax();
            if (min == null || max == null) return;

            Map<BlockPos, Integer> ghostMap = new LinkedHashMap<>();
            ChunkPos near = EditorCameraChunks.cameraChunk(player);
            if (near == null) near = player.getChunkPos();
            boolean whole = LoadedCells.each(new int[]{min.getX(), Math.max(min.getY(), world.getBottomY()), min.getZ()},   // heights come from a client
                new int[]{max.getX(), Math.min(max.getY(), world.getTopY() - 1), max.getZ()}, near.x, near.z, LoadedCells.MAX_READ, loadedChunks(world),
                (x, y, z, state) -> {
                    if (state.isAir()) return true;
                    if (ghostMap.size() >= MAX_GHOST_BLOCKS) return false;
                    ghostMap.put(new BlockPos(x - min.getX(), y - min.getY(), z - min.getZ()), Block.STATE_IDS.getRawId(state));
                    return true;
                });
            if (clipboard) {
                var box = new PasteStamp.Box(BlockPos3i.ORIGIN, BlockPos3i.of(max.getX() - min.getX(),
                    max.getY() - min.getY(), max.getZ() - min.getZ()));
                VisualizerNetworkHandler.sendGhost(player, new SelectionCustomPayloads.GhostPacketPayload(
                    ghostMap, true, whole, box, null, true));
            } else VisualizerNetworkHandler.sendGhostBlockMap(player, ghostMap, false, whole);
        } catch (Exception e) {
            LOGGER.warn("sendClipboardGhostMap failed", e);
        }
    }

    /** The chunks of {@code world} that are loaded now; asking for another neither loads nor makes it. */
    private static LoadedCells.Chunks<BlockState> loadedChunks(ServerWorld world) {
        return (cx, cz) -> {
            WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
            if (chunk == null) return null;
            return new LoadedCells.Chunk<>() {
                @Override
                public boolean isEmpty(int sectionY) {
                    int index = chunk.sectionCoordToIndex(sectionY);
                    return index < 0 || index >= chunk.countVerticalSections() || chunk.getSection(index).isEmpty();
                }

                @Override
                public BlockState at(int x, int y, int z) {
                    return chunk.getSection(chunk.getSectionIndex(y)).getBlockState(x & 15, y & 15, z & 15);
                }
            };
        };
    }

    /**
     * Sends a clipboard's own contents to the client as a ghost-block map, for
     * the blueprint browser: a schematic that has been loaded but not placed
     * yet has no world position to read from, so the blocks come from the
     * {@link dev.buildpali.api.clipboard.Clipboard} instead.
     *
     * <p>Positions are the clipboard's own, as the paste counts them from its target: a copy with a
     * mask may have nothing in its first cells, and the preview still lies where the blocks go.</p>
     */
    public static void sendClipboardGhostMapFromClipboard(
            ServerPlayerEntity player,
            Clipboard clipboard) {
        try {
            if (player == null || clipboard == null) return;

            Map<BlockPos, Integer> ghostMap = new LinkedHashMap<>();
            var bounds = clipboard.getBounds();
            var box = new PasteStamp.Box(bounds.getMin(), bounds.getMax());
            // Only a full cuboid can infer air from absence. A masked-out cell must stay absent.
            boolean dense = box.columns() <= Integer.MAX_VALUE && box.columns() * box.height == clipboard.getBlockCount();
            var entries = clipboard.streamBlocks()
                .filter(e -> !dense || !dev.buildpali.api.world.Block.isAirId(e.block().getId()))
                .limit(MAX_GHOST_BLOCKS + 1L).toList();
            boolean whole = entries.size() <= MAX_GHOST_BLOCKS;
            for (var e : entries) {
                if (ghostMap.size() == MAX_GHOST_BLOCKS) break;
                BlockPos3i pos = e.position();
                dev.buildpali.api.world.Block block = e.block();
                if (pos == null || block == null) continue;
                String id = block.getId();
                if (id == null) continue;
                BlockState state = resolveState(id);
                if (state == null) continue;
                // the preview must show what the paste places: orientation included
                state = FabricBlockStates
                    .withProperties(state, block.getProperties());
                ghostMap.put(
                    new BlockPos(pos.getX(), pos.getY(), pos.getZ()),
                    Block.STATE_IDS.getRawId(state));
            }
            // At most 60,000 bytes of samples and 327,680 bytes of varints, including empty columns.
            int[] heights = whole ? null : box.newHeights();
            if (heights != null) {
                clipboard.streamBlocks().forEach(e -> {
                    if (dev.buildpali.api.world.Block.isAirId(e.block().getId())) return;
                    var p = e.position();
                    box.include(heights, p.getX(), p.getY(), p.getZ());
                });
            }
            VisualizerNetworkHandler.sendGhost(player, new SelectionCustomPayloads.GhostPacketPayload(
                ghostMap, true, whole, box, heights, dense));
        } catch (Exception e) {
            LOGGER.warn("sendClipboardGhostMapFromClipboard failed", e);
        }
    }

    /** Resolves a block id string to its default state, or null if unknown. */
    private static BlockState resolveState(String id) {
        try {
            Identifier ident = Identifier.of(id.contains(":") ? id : "minecraft:" + id);
            var block = Registries.BLOCK.get(ident);
            return block != null ? block.getDefaultState() : null;
        } catch (Exception e) {
            return null;
        }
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
            Runnable releaseSlot,
            String sessionId,
            AtomicBoolean isRunning,
            AtomicBoolean isCancelled,
            AtomicReference<ScheduledFuture<?>> speedFutureRef,
            AtomicInteger totalBlocksRef,
            long startTime,
            Runnable onComplete) {

        final boolean useExplicit = explicitMin != null && explicitMax != null;
        // Every way out ends the job: the early returns used to skip it, so each bad biome
        // name held one of the player's job slots (and the progress ticker) for good.
        Consumer<Text> end = message -> {
            isRunning.set(false);
            ShapeProgressCoordinator.cancelSpeedFuture(speedFutureRef);
            workQueue.unregister(sessionId);
            scheduler.runSync(() -> {
                try {
                    if (message != null) source.sendError(message);
                    workQueue.removeJob(sessionId);
                } finally {
                    releaseSlot.run();
                    if (onComplete != null) onComplete.run();
                }
            });
        };
        // on the server thread: chunk biome containers aren't safe to write from a pool thread
        scheduler.runSync(() -> {
            try {
                if (isCancelled.get()) {
                    end.accept(null);
                    return;
                }
                if (!useExplicit && (sel == null || !sel.isComplete())) {
                    end.accept(BuildPaliCoreFabricMod.msg("msg.error", "message", "No selection! Set pos1/pos2 first."));
                    return;
                }

                var biomeReg = world.getRegistryManager().get(RegistryKeys.BIOME);
                Identifier biomeId;
                try {
                    biomeId = Identifier.of(biomeName.contains(":") ? biomeName : "minecraft:" + biomeName);
                } catch (Exception e) {
                    end.accept(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid biome: " + biomeName));
                    return;
                }
                var biomeEntry = biomeReg.getEntry(biomeId);
                if (biomeEntry.isEmpty()) {
                    end.accept(BuildPaliCoreFabricMod.msg("msg.error", "message", "Unknown biome: " + biomeName));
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
                // near biome and the editor's brush give a place and a radius; edit biome set was held to this already
                long blocks = (max.getX() - min.getX() + 1L) * (max.getZ() - min.getZ() + 1L) * Math.max(0, max.getY() - min.getY() + 1L);
                if (EditLimits.refuses(source, blocks, 0)) {
                    end.accept(null);
                    return;
                }
                // each cell's old biome goes to the player's history: undo puts it back
                String sourceId = player != null ? player.getUuidAsString() : "server";
                var change = BiomeEdits.paint(world, player, sourceId, min, max, biome);
                int modified = change == null ? 0 : change.size();
                if (change != null) {
                    var history = CommandServices.getHistoryService();
                    if (history != null) history.record(sourceId, change);
                }

                final int total = modified;
                final String bName = biomeName;
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.success", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.biome.set_cells", "biome", bName, "count", total)), false);
                end.accept(null);

            } catch (Throwable e) {
                LOGGER.error("handleGenerateBiome error", e);
                end.accept(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            }
        });
    }
}