package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.edit.operation.SectionHaloReader;
import dev.buildpali.core.logic.edit.pattern.RandomPattern;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import dev.buildpali.core.logic.edit.pattern.SingleBlockPattern;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Predicate;

/**
 * Streams bounded neighbour-reading selection edits column by column using {@link SectionHaloReader} and whole-section boxes.
 */
final class SectionHaloExecutor {

    private SectionHaloExecutor() {}

    static boolean canStream(SelectionCommandContext context, Mask fromMask, Pattern pattern) {
        if (context == null || !context.hasSelection()) {
            return false;
        }
        AsyncEditSession session = context.getSession();
        WorldAccess world = context.getWorldAccess();
        if (session == null || world == null || session.hasWriteTransform() || !session.isChunkBatching()
                || pattern.needsAllCells()) {
            return false;
        }
        int totalRadius = maxReadDistance(context.getActiveMask(), context.getGlobalMask(), fromMask, pattern);
        return totalRadius >= 0 && totalRadius <= SectionHaloReader.MAX_HALO_RADIUS;
    }

    static int execute(SelectionCommandContext context, Mask fromMask, Pattern pattern) {
        AsyncEditSession session = context.getSession();
        WorldAccess world = context.getWorldAccess();
        Mask activeMask = context.getActiveMask();
        Mask globalMask = context.getGlobalMask();
        SelectionBounds bounds = context.getBounds();

        int minX = bounds.minX();
        int maxX = bounds.maxX();
        int minY = bounds.minY();
        int maxY = bounds.maxY();
        int minZ = bounds.minZ();
        int maxZ = bounds.maxZ();

        int totalRadius = maxReadDistance(activeMask, globalMask, fromMask, pattern);
        int hRadius = Math.min(totalRadius, maxHorizontalReadDistance(activeMask, globalMask, fromMask, pattern));
        int vRadius = totalRadius;

        boolean needCurrent = pattern.readsCurrentBlock()
            || (fromMask != null && fromMask.readsCurrentBlock())
            || (activeMask != null && activeMask.readsCurrentBlock())
            || (globalMask != null && globalMask.readsCurrentBlock());
        boolean passCurrentToPattern = pattern.readsCurrentBlock() || fromMask != null;

        boolean needBe = pattern.readsCurrentBlock()
            || !isPosIndependent(fromMask)
            || !isPosIndependent(activeMask)
            || !isPosIndependent(globalMask);
        world.flush();
        world.prefetch(minX - hRadius, minY - vRadius, minZ - hRadius,
            maxX + hRadius, maxY + vRadius, maxZ + hRadius, needBe);

        SectionHaloReader haloReader = new SectionHaloReader(world, hRadius, minY - vRadius, maxY + vRadius);
        BlockPos3i pos1 = context.getSelectionPos1();
        BlockPos3i pos2 = context.getSelectionPos2();
        BlockPos3i maskOrigin = pos1 != null ? pos1 : context.getPlacement();
        String sourceId = session.getSourceId();
        java.util.function.LongSupplier seed = session::seed;

        MaskBinding.bind(activeMask, haloReader, pos1, pos2, maskOrigin, sourceId, seed);
        MaskBinding.bind(globalMask, haloReader, pos1, pos2, maskOrigin, sourceId, seed);
        MaskBinding.bind(fromMask, haloReader, pos1, pos2, maskOrigin, sourceId, seed);

        PatternContext patternCtx = SessionPatternContext.of(haloReader, sourceId, seed);
        Predicate<BlockPos3i> region = context.getRegion();

        if (region == null && fromMask == null && activeMask == null && globalMask == null && !needCurrent
                && RandomFillStreamer.handles(pattern)) {
            haloReader.clear();
            return RandomFillStreamer.execute(session, (RandomPattern) pattern, seed.getAsLong(), minX, minY, minZ, maxX, maxY, maxZ);
        }

        Block[] secBuf = (needCurrent && totalRadius == 0 && region == null) ? new Block[4096] : null;
        BlockPos3i.Mutable mpos = new BlockPos3i.Mutable();
        long[] colPos = new long[4096];
        int[] colIds = new int[4096];
        List<BatchOperation> colBatches = new ArrayList<>();

        // Two-state patterns stay on the register path. Bound retention for patterns producing fresh blocks.
        IdentityHashMap<Block, Integer> states = new IdentityHashMap<>();
        Block previousBlock = null;
        int previousId = 0;
        Block lastBlock = null;
        int lastPaletteId = 0;
        int totalMatched = 0;
        boolean maskIsPosInd = isPosIndependent(fromMask)
            && isPosIndependent(activeMask)
            && isPosIndependent(globalMask);
        boolean posIndependentMasks = totalRadius == 0 && maskIsPosInd;
        boolean canUniformShortCircuit = region == null
            && pattern instanceof SingleBlockPattern
            && maskIsPosInd;
        // Cache position-independent mask results by Block identity to skip getId()/HashSet lookups on repeated blocks.
        IdentityHashMap<Block, Boolean> maskCache = posIndependentMasks ? new IdentityHashMap<>() : null;
        Block maskBlock1 = null, maskBlock2 = null;
        boolean maskOk1 = false, maskOk2 = false;
        Block singleOut = (pattern instanceof SingleBlockPattern && !pattern.readsCurrentBlock())
            ? ((SingleBlockPattern) pattern).getBlock() : null;

        try {
            int minCx = minX >> 4;
            int maxCx = maxX >> 4;
            int minCz = minZ >> 4;
            int maxCz = maxZ >> 4;
            int minSy = minY >> 4;
            int maxSy = maxY >> 4;

            for (int cx = minCx; cx <= maxCx; cx++) {
                haloReader.evictBeforeChunkX(cx - 1);
                int sx0 = Math.max(minX, cx << 4);
                int sx1 = Math.min(maxX, (cx << 4) + 15);
                for (int cz = minCz; cz <= maxCz; cz++) {
                    int sz0 = Math.max(minZ, cz << 4);
                    int sz1 = Math.min(maxZ, (cz << 4) + 15);
                    colBatches.clear();
                    int colCount = 0;
                    boolean hasPendingBox = false;
                    int boxMinY = 0;
                    int boxMaxY = 0;
                    Block boxBlock = null;

                    for (int sy = minSy; sy <= maxSy; sy++) {
                        int sy0 = Math.max(minY, sy << 4);
                        int sy1 = Math.min(maxY, (sy << 4) + 15);
                        int sectionVolume = (sx1 - sx0 + 1) * (sy1 - sy0 + 1) * (sz1 - sz0 + 1);
                        if (canUniformShortCircuit) {
                            int minTsx = (sx0 - hRadius) >> 4, maxTsx = (sx1 + hRadius) >> 4;
                            int minTsy = (sy0 - vRadius) >> 4, maxTsy = (sy1 + vRadius) >> 4;
                            int minTsz = (sz0 - hRadius) >> 4, maxTsz = (sz1 + hRadius) >> 4;
                            Block worldBlock = uniformTouchedBlock(
                                haloReader, minTsx, maxTsx, minTsy, maxTsy, minTsz, maxTsz);
                            if (worldBlock != null) {
                                mpos.set(sx0, sy0, sz0);
                                String id = worldBlock.getId();
                                boolean matched = (fromMask == null || fromMask.test(mpos, id))
                                    && (activeMask == null || activeMask.test(mpos, id))
                                    && (globalMask == null || globalMask.test(mpos, id));
                                if (!matched) {
                                    continue;
                                }
                                Block out = ((SingleBlockPattern) pattern).getBlock();
                                // the same block is sent on too: the writer knows whether those cells have to be remembered
                                if (out == null || (passCurrentToPattern && out == worldBlock)) {
                                    continue;
                                }
                                totalMatched += sectionVolume;
                                boolean sameBoxBlock = hasPendingBox
                                    && BulkBlockWriter.sameBlock(boxBlock, out);
                                if (sameBoxBlock && boxMaxY + 1 == sy0 && (sy1 - boxMinY + 1) <= 256) {
                                    boxMaxY = sy1;
                                } else {
                                    if (hasPendingBox) {
                                        colBatches.add(session.createBoxBatch(
                                            sx0, boxMinY, sz0, sx1, boxMaxY, sz1, boxBlock));
                                    }
                                    hasPendingBox = true;
                                    boxMinY = sy0;
                                    boxMaxY = sy1;
                                    boxBlock = out;
                                }
                                continue;
                            }
                        }
                        int needed = colCount + 4096;
                        if (needed > colPos.length) {
                            int grown = Math.max(colPos.length * 2, needed);
                            colPos = Arrays.copyOf(colPos, grown);
                            colIds = Arrays.copyOf(colIds, grown);
                        }
                        int secCount = 0;
                        Block uniformBlock = null;
                        boolean allUniform = true;
                        int secNx = sx1 - sx0 + 1;
                        int secNy = sy1 - sy0 + 1;
                        int secNz = sz1 - sz0 + 1;
                        if (secBuf != null) {
                            haloReader.readBox(sx0, sy0, sz0, secNx, secNy, secNz, secBuf);
                        }

                        for (int y = sy0; y <= sy1; y++) {
                            int ry = y - sy0;
                            for (int z = sz0; z <= sz1; z++) {
                                int rz = z - sz0;
                                for (int x = sx0; x <= sx1; x++) {
                                    if (region != null) {
                                        mpos.set(x, y, z);
                                        if (!region.test(mpos)) {
                                            continue;
                                        }
                                    }
                                    Block current = null;
                                    if (needCurrent) {
                                        current = secBuf != null
                                            ? secBuf[((x - sx0) * secNy + ry) * secNz + rz]
                                            : haloReader.getBlockSnapshot(x, y, z);
                                    }
                                    if (posIndependentMasks && current != null) {
                                        boolean ok;
                                        if (current == maskBlock1) {
                                            ok = maskOk1;
                                        } else if (current == maskBlock2) {
                                            ok = maskOk2;
                                            maskBlock2 = maskBlock1; maskOk2 = maskOk1;
                                            maskBlock1 = current; maskOk1 = ok;
                                        } else {
                                            Boolean cached = maskCache.get(current);
                                            if (cached != null) {
                                                ok = cached;
                                            } else {
                                                mpos.set(x, y, z);   // a state mask reads the block at the position
                                                String currentId = current.getId();
                                                ok = (fromMask == null || fromMask.test(mpos, currentId))
                                                    && (activeMask == null || activeMask.test(mpos, currentId))
                                                    && (globalMask == null || globalMask.test(mpos, currentId));
                                                if (maskCache.size() < 1024) {
                                                    maskCache.put(current, ok);
                                                }
                                            }
                                            maskBlock2 = maskBlock1; maskOk2 = maskOk1;
                                            maskBlock1 = current; maskOk1 = ok;
                                        }
                                        if (!ok) {
                                            continue;
                                        }
                                    } else {
                                        if (region == null) {
                                            mpos.set(x, y, z);
                                        }
                                        String currentId = current == null ? "minecraft:air" : current.getId();
                                        if (fromMask != null && !fromMask.test(mpos, currentId)) {
                                            continue;
                                        }
                                        if (activeMask != null && !activeMask.test(mpos, currentId)) {
                                            continue;
                                        }
                                        if (globalMask != null && !globalMask.test(mpos, currentId)) {
                                            continue;
                                        }
                                    }
                                    Block patCurrent = passCurrentToPattern ? current : null;
                                    Block out;
                                    if (singleOut != null) {
                                        out = singleOut;
                                    } else {
                                        if (posIndependentMasks && region == null) {
                                            mpos.set(x, y, z);
                                        }
                                        out = pattern.apply(patternCtx, mpos, patCurrent);
                                    }
                                    if (out == null || out == patCurrent) {
                                        continue;
                                    }
                                    if (secCount == 0) {
                                        uniformBlock = out;
                                    }
                                    if (out != lastBlock) {
                                        int id;
                                        if (out == previousBlock) {
                                            id = previousId;
                                        } else if (previousBlock == null) {
                                            id = GlobalBlockPalette.getOrCreateId(out);
                                        } else {
                                            Integer known = states.get(out);
                                            id = known != null ? known : GlobalBlockPalette.getOrCreateId(out);
                                            if (known == null && states.size() < 256) states.put(out, id);
                                        }
                                        previousBlock = lastBlock;
                                        previousId = lastPaletteId;
                                        lastBlock = out;
                                        lastPaletteId = id;
                                    }
                                    // Block.equals may compare only material names. Palette IDs include properties and data.
                                    if (allUniform && secCount != 0 && lastPaletteId != colIds[colCount]) allUniform = false;
                                    colPos[colCount + secCount] = PackedPos.pack(x, y, z);
                                    colIds[colCount + secCount] = lastPaletteId;
                                    secCount++;
                                }
                            }
                        }

                        totalMatched += secCount;
                        if (secCount == 0) {
                            continue;
                        }
                        if (allUniform && secCount == sectionVolume) {
                            boolean sameBoxBlock = hasPendingBox
                                && BulkBlockWriter.sameBlock(boxBlock, uniformBlock);
                            if (sameBoxBlock && boxMaxY + 1 == sy0 && (sy1 - boxMinY + 1) <= 32) {
                                boxMaxY = sy1;
                            } else {
                                if (hasPendingBox) {
                                    colBatches.add(session.createBoxBatch(
                                        sx0, boxMinY, sz0, sx1, boxMaxY, sz1, boxBlock));
                                }
                                hasPendingBox = true;
                                boxMinY = sy0;
                                boxMaxY = sy1;
                                boxBlock = uniformBlock;
                            }
                        } else {
                            colCount += secCount;
                        }
                    }

                    if (hasPendingBox) {
                        colBatches.add(session.createBoxBatch(sx0, boxMinY, sz0, sx1, boxMaxY, sz1, boxBlock));
                    }
                    if (colCount > 0) {
                        colBatches.add(session.createPackedBatch(
                            cx, cz, Arrays.copyOf(colPos, colCount), Arrays.copyOf(colIds, colCount)));
                    }
                    // Save east/south pre-edit halo strips before flushing column batches so later columns never read writes.
                    haloReader.captureColumnBorder(cx, cz);
                    session.submitPreDecidedBatches(colBatches);
                }
            }
        } finally {
            haloReader.clear();
            MaskBinding.bind(activeMask, world, pos1, pos2, maskOrigin, sourceId, seed);
            MaskBinding.bind(globalMask, world, pos1, pos2, maskOrigin, sourceId, seed);
        }

        return totalMatched;
    }

    private static boolean isPosIndependent(Mask mask) {
        return mask == null || mask.isPositionIndependent();
    }

    private static Block uniformTouchedBlock(SectionHaloReader haloReader,
                                             int minTsx, int maxTsx, int minTsy, int maxTsy, int minTsz, int maxTsz) {
        Block uniform = null;
        for (int tsx = minTsx; tsx <= maxTsx; tsx++) {
            for (int tsy = minTsy; tsy <= maxTsy; tsy++) {
                for (int tsz = minTsz; tsz <= maxTsz; tsz++) {
                    Block b = haloReader.uniformSectionSnapshot(tsx, tsy, tsz);
                    if (b == null) {
                        return null;
                    }
                    if (uniform == null) {
                        uniform = b;
                    } else if (!BulkBlockWriter.sameBlock(uniform, b)) {
                        return null;
                    }
                }
            }
        }
        return uniform;
    }

    private static int maxReadDistance(Mask activeMask, Mask globalMask, Mask fromMask, Pattern pattern) {
        int d = ReadDistance.of(pattern);
        d = ReadDistance.max(d, ReadDistance.of(fromMask));
        d = ReadDistance.max(d, ReadDistance.of(activeMask));
        return ReadDistance.max(d, ReadDistance.of(globalMask));
    }

    private static int maxHorizontalReadDistance(Mask activeMask, Mask globalMask, Mask fromMask, Pattern pattern) {
        int d = ReadDistance.horizontalOf(pattern);
        d = ReadDistance.max(d, ReadDistance.horizontalOf(fromMask));
        d = ReadDistance.max(d, ReadDistance.horizontalOf(activeMask));
        return ReadDistance.max(d, ReadDistance.horizontalOf(globalMask));
    }
}
