package dev.buildpali.core.platform.fabric.v1_21_1.edit;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.util.BlockUpdateSuppressor;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.light.LightingProvider;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Fabric-specific block placer that handles tick-based block placement.
 * Uses time budget per tick instead of fixed blocks per tick for adaptive performance.
 */
@SuppressWarnings({"unused"})
public class FabricBlockPlacer {

    private static final Logger LOGGER = Logger.getLogger(FabricBlockPlacer.class.getName());

     private final ServerWorld world;
     private int tickBudgetMs = 25; // 시간 예산 (밀리초, 기본 25ms)
     private volatile boolean cancelled = false;
     private volatile boolean paused = false;
     private final Set<ChunkPos> affectedChunks = new HashSet<>();

     // Block update suppression flag
     private boolean isPlacementActive = false;

     public FabricBlockPlacer(ServerWorld world) {
         this.world = world;
     }

     /**
      * Sets the time budget per tick in milliseconds.
      * @param ms time budget (5-45ms recommended)
      */
     public void setTickBudgetMs(int ms) {
         this.tickBudgetMs = Math.clamp(ms, 5, 45);
     }

     /**
      * Gets the time budget per tick in milliseconds.
      */
     public int getTickBudgetMs() {
         return tickBudgetMs;
     }

     public void cancel() {
         this.cancelled = true;
     }

     public void pause() {
         this.paused = true;
     }

     public void resume() {
         this.paused = false;
     }

     public boolean isPaused() {
         return paused;
     }

     public boolean isCancelled() {
         return cancelled;
     }

     /**
      * Places blocks from the change list with tick-based throttling.
      * Blocks are sorted to prevent physics issues:
      * 1. Air blocks first (removal)
      * 2. Solid blocks from bottom to top
      * 3. Dependent blocks (torches, etc.) last
      *
      * @param changes list of block changes to apply
      * @param onProgress callback for progress updates (completed count)
      * @return future that completes when all blocks are placed
      */
     public CompletableFuture<PlacementResult> placeBlocks(
             List<AsyncEditSession.BlockChange> changes,
             Consumer<Integer> onProgress) {

         CompletableFuture<PlacementResult> future = new CompletableFuture<>();

         if (changes.isEmpty()) {
             future.complete(new PlacementResult(0, 0, 0));
             return future;
         }

         LOGGER.info(() -> "placeBlocks called: changes=" + changes.size());
         // Suppress block updates during placement
         suppressBlockUpdates();

         // Sort blocks to prevent physics issues during multi-tick placement
         List<AsyncEditSession.BlockChange> sortedChanges = sortBlocksForPlacement(changes);

         LOGGER.fine(() -> "sortedChanges size=" + (sortedChanges == null ? 0 : sortedChanges.size()));
         int totalBlocks = sortedChanges.size();
         AtomicInteger completedCount = new AtomicInteger(0);
         AtomicInteger failureCount = new AtomicInteger(0);
         long startTime = System.currentTimeMillis();

         // Start processing on server thread
         processChunk(sortedChanges, 0, completedCount, failureCount, startTime, onProgress, future, totalBlocks);

         return future;
     }

     /**
      * Sorts blocks to ensure proper placement order:
      * 1. Air blocks first (to clear space)
      * 2. Solid/full blocks from bottom (low Y) to top (high Y)
      * 3. Gravity blocks (sand, gravel) from bottom to top
      * 4. Dependent blocks (torches, signs, buttons, etc.) last
      */
     private List<AsyncEditSession.BlockChange> sortBlocksForPlacement(List<AsyncEditSession.BlockChange> changes) {
         List<AsyncEditSession.BlockChange> airBlocks = new ArrayList<>();
         List<AsyncEditSession.BlockChange> solidBlocks = new ArrayList<>();
         List<AsyncEditSession.BlockChange> gravityBlocks = new ArrayList<>();
         List<AsyncEditSession.BlockChange> dependentBlocks = new ArrayList<>();

         for (AsyncEditSession.BlockChange change : changes) {
             String blockId = "";
             try {
                 Block b = change.getBlock();
                 if (b != null && b.getId() != null) blockId = b.getId().toLowerCase(Locale.ROOT);
             } catch (Throwable t) {
                 // Defensive: avoid crashing placement for malformed Block objects
                 LOGGER.log(Level.FINE, "Failed reading block id from change", t);
             }

             if (blockId.contains("air")) {
                 airBlocks.add(change);
             } else if (isGravityBlock(blockId)) {
                 gravityBlocks.add(change);
             } else if (isDependentBlock(blockId)) {
                 dependentBlocks.add(change);
             } else {
                 solidBlocks.add(change);
             }
         }

         // Sort solid/gravity/dependent blocks by Y coordinate (bottom to top) using comparingInt
         Comparator<AsyncEditSession.BlockChange> byY = Comparator.comparingInt(c -> c.getPosition().getY());
         solidBlocks.sort(byY);
         gravityBlocks.sort(byY);
         dependentBlocks.sort(byY);

         // Combine: air first, then solid, then gravity (bottom-up), then dependent
         List<AsyncEditSession.BlockChange> result = new ArrayList<>(changes.size());
         result.addAll(airBlocks);
         result.addAll(solidBlocks);
         result.addAll(gravityBlocks);
         result.addAll(dependentBlocks);

         LOGGER.fine(() -> String.format("sortBlocks: air=%d solid=%d gravity=%d dependent=%d total=%d",
             airBlocks.size(), solidBlocks.size(), gravityBlocks.size(), dependentBlocks.size(), result.size()));
         return result;
     }

     /**
      * Checks if a block is affected by gravity (will fall if unsupported).
      */
     private boolean isGravityBlock(String blockId) {
         return blockId.contains("sand") ||
                blockId.contains("gravel") ||
                blockId.contains("anvil") ||
                blockId.contains("concrete_powder") ||
                blockId.contains("dragon_egg") ||
                blockId.contains("scaffolding") ||
                blockId.contains("suspicious");
     }

     /**
      * Checks if a block is dependent on adjacent blocks (needs support).
      */
     private boolean isDependentBlock(String blockId) {
         return blockId.contains("torch") ||
                blockId.contains("button") ||
                blockId.contains("lever") ||
                blockId.contains("sign") ||
                blockId.contains("banner") ||
                blockId.contains("lantern") ||
                blockId.contains("bell") ||
                blockId.contains("flower") ||
                blockId.contains("sapling") ||
                blockId.contains("mushroom") ||
                blockId.contains("sugar_cane") ||
                blockId.contains("cactus") ||
                blockId.contains("bamboo") ||
                blockId.contains("vine") ||
                blockId.contains("ladder") ||
                blockId.contains("rail") ||
                blockId.contains("pressure_plate") ||
                blockId.contains("tripwire") ||
                blockId.contains("redstone") ||
                blockId.contains("repeater") ||
                blockId.contains("comparator") ||
                blockId.contains("carpet") ||
                blockId.contains("snow") ||
                blockId.contains("candle") ||
                blockId.contains("amethyst") ||
                blockId.contains("coral") ||
                blockId.contains("kelp") ||
                blockId.contains("seagrass") ||
                blockId.contains("grass") && !blockId.contains("block") ||
                blockId.contains("fern") ||
                blockId.contains("dead_bush") ||
                blockId.contains("hanging") ||
                blockId.contains("glow_lichen") ||
                blockId.contains("sculk_vein") ||
                blockId.contains("pointed_dripstone");
     }

     private void processChunk(
             List<AsyncEditSession.BlockChange> changes,
             int startIndex,
             AtomicInteger completedCount,
             AtomicInteger failureCount,
             long startTime,
             Consumer<Integer> onProgress,
             CompletableFuture<PlacementResult> future,
             int totalBlocks) {

         // Check cancellation
         if (cancelled) {
             long elapsed = System.currentTimeMillis() - startTime;
             future.complete(new PlacementResult(completedCount.get(), failureCount.get(), elapsed));
             return;
         }

         // Check pause
         if (paused) {
             // Re-schedule check after 1 tick using explicit task to avoid lambda warnings
             world.getServer().execute(new ProcessChunkTask(this, changes, startIndex, completedCount, failureCount, startTime, onProgress, future, totalBlocks));
             return;
         }

         // 시간 예산 기반 처리
         long tickStart = System.currentTimeMillis();
         int i = startIndex;
         BlockPos.Mutable mutPos = new BlockPos.Mutable();

         // Process blocks within time budget
         while (i < changes.size() && !cancelled && (System.currentTimeMillis() - tickStart) < tickBudgetMs) {
             AsyncEditSession.BlockChange change = changes.get(i);
             try {
                 BlockPos3i pos = change.getPosition();
                 Block block = change.getBlock();

                 // Convert and place block
                 mutPos.set(pos.getX(), pos.getY(), pos.getZ());
                 BlockState mcState = resolveBlockState(block);

                 if (mcState != null) {
                     // Flags: 2 = NOTIFY_LISTENERS, 16 = UPDATE_NEIGHBORS skip, 64 = MOVED, 128 = SKIP_LIGHTING
                     // Combined: prevents physics, neighbor updates, and defers lighting
                     world.setBlockState(mutPos, mcState, 2 | 16 | 64 | 128);
                     // Track affected chunks for lighting update
                     affectedChunks.add(new ChunkPos(mutPos.getX() >> 4, mutPos.getZ() >> 4));
                     completedCount.incrementAndGet();
                 } else {
                     failureCount.incrementAndGet();
                     LOGGER.fine("resolveBlockState returned null for change idx=" + i + " pos=" + pos + " block=" + (block == null ? "<null>" : block.getId()));
                 }
             } catch (Exception e) {
                // Count a failure for this change
                failureCount.incrementAndGet();
                try {
                    if (change != null) {
                        BlockPos3i p = change.getPosition();
                        Block b = change.getBlock();
                        LOGGER.log(Level.WARNING, "Exception placing block at index " + i + " pos=" + (p == null ? "<null>" : p) + " block=" + (b == null ? "<null>" : b.getId()), e);
                    } else {
                        LOGGER.log(Level.WARNING, "Exception placing block at index " + i, e);
                    }
                } catch (Throwable t) {
                    LOGGER.log(Level.WARNING, "Exception while logging placement failure", t);
                }
             }
             i++;
         }

         int endIndex = i;

         // Report progress
         if (onProgress != null) {
             onProgress.accept(completedCount.get());
         }

         // Check if done
         if (endIndex >= changes.size() || cancelled) {
             // Restore block updates
             restoreBlockUpdates();

             // Update lighting for all affected chunks
             updateLightingForAffectedChunks();

             long elapsed = System.currentTimeMillis() - startTime;
             LOGGER.info(() -> "placement complete: success=" + completedCount.get() + " failure=" + failureCount.get() + " elapsedMs=" + elapsed);
             future.complete(new PlacementResult(completedCount.get(), failureCount.get(), elapsed));
             return;
         }

         // Schedule next chunk for next tick
         world.getServer().execute(new ProcessChunkTask(this, changes, endIndex, completedCount, failureCount, startTime, onProgress, future, totalBlocks));
     }

     private BlockState resolveBlockState(Block block) {
         if (block == null) return null;

         String blockId = block.getId();
         if (blockId == null || blockId.isEmpty()) return null;

         // Ensure minecraft: prefix
         if (!blockId.contains(":")) {
             blockId = "minecraft:" + blockId;
         }

         try {
             Identifier id = Identifier.tryParse(blockId);
             if (id == null) return null;

             net.minecraft.block.Block mcBlock = Registries.BLOCK.get(id);
             // If the registry returns the AIR sentinel, treat it as unresolved
             if (mcBlock == Blocks.AIR) return null;
             return dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates
                     .withProperties(mcBlock.getDefaultState(), block.getProperties());
         } catch (Exception e) {
            return null;
         }
     }

     /**
      * Updates lighting for all chunks that were affected by block placement.
      * This is called after all blocks are placed to ensure proper lighting.
      */
     private void updateLightingForAffectedChunks() {
         if (affectedChunks.isEmpty()) {
             return;
         }

         LightingProvider lightingProvider = world.getLightingProvider();

                  BlockPos.Mutable lightPos = new BlockPos.Mutable();

         for (ChunkPos chunkPos : affectedChunks) {
             try {
                 // Request light update for the chunk
                 lightingProvider.checkBlock(lightPos.set(
                     chunkPos.getStartX() + 8,
                     world.getSeaLevel(),
                     chunkPos.getStartZ() + 8
                 ));
             } catch (Exception e) {
                 // Ignore lighting errors
             }
         }

         // Clear tracked chunks after updating
         affectedChunks.clear();
     }

     /**
      * Suppresses block updates during placement.
      * This prevents physics updates (sand falling, torches breaking, etc.)
      * across tick boundaries during multi-tick placements.
      * Uses Mixin-based suppression to intercept neighbor updates at engine level.
      */
     private void suppressBlockUpdates() {
         if (isPlacementActive) {
             return; // Already suppressed
         }

         isPlacementActive = true;
         LOGGER.fine("suppressBlockUpdates: starting suppression");
         BlockUpdateSuppressor.startSuppression();
     }

     /**
      * Restores block updates after placement is complete.
      */
     private void restoreBlockUpdates() {
         if (!isPlacementActive) {
             return; // Not suppressed
         }

         isPlacementActive = false;
         LOGGER.fine("restoreBlockUpdates: ending suppression");
         BlockUpdateSuppressor.endSuppression();
     }


     /**
      * Result of block placement operation.
      */
     public static class PlacementResult {
         private final int successCount;
         private final int failureCount;
         private final long elapsedMs;

         public PlacementResult(int successCount, int failureCount, long elapsedMs) {
             this.successCount = successCount;
             this.failureCount = failureCount;
             this.elapsedMs = elapsedMs;
         }

         public int getSuccessCount() { return successCount; }
         public int getFailureCount() { return failureCount; }
         public long getElapsedMs() { return elapsedMs; }
         public int getTotalCount() { return successCount + failureCount; }
     }

     // Runnable task used to schedule processChunk without lambdas (avoids lambda-style warnings)
     private static final class ProcessChunkTask implements Runnable {
         private final FabricBlockPlacer owner;
         private final List<AsyncEditSession.BlockChange> changes;
         private final int startIndex;
         private final AtomicInteger completedCount;
         private final AtomicInteger failureCount;
         private final long startTime;
         private final Consumer<Integer> onProgress;
         private final CompletableFuture<PlacementResult> future;
         private final int totalBlocks;

         ProcessChunkTask(FabricBlockPlacer owner,
                          List<AsyncEditSession.BlockChange> changes,
                          int startIndex,
                          AtomicInteger completedCount,
                          AtomicInteger failureCount,
                          long startTime,
                          Consumer<Integer> onProgress,
                          CompletableFuture<PlacementResult> future,
                          int totalBlocks) {
             this.owner = owner;
             this.changes = changes;
             this.startIndex = startIndex;
             this.completedCount = completedCount;
             this.failureCount = failureCount;
             this.startTime = startTime;
             this.onProgress = onProgress;
             this.future = future;
             this.totalBlocks = totalBlocks;
         }

         @Override
         public void run() {
             owner.processChunk(changes, startIndex, completedCount, failureCount, startTime, onProgress, future, totalBlocks);
         }
     }
 }


