package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransformAdapters;

import java.util.*;

/**
 * Object edits: placement edits only change the total transform (the source stays as scanned), source edits change blocks.
 *
 * <p>Move, turn, mirror, scale and reset are lossless because the world is always re-baked from the source by
 * {@link VoxelObjectBaker}; only {@link #bake} writes the current placement into the source, on purpose.
 * Material swaps and grammar repeats edit the source itself.
 */
public final class VoxelObjectModifier {

    private VoxelObjectModifier() {}

    /** Moved by whole blocks. */
    public static VoxelObject translate(VoxelObject obj, int dx, int dy, int dz) {
        if (dx == 0 && dy == 0 && dz == 0) return obj;
        return obj.withTransform(obj.transform().translated(dx, dy, dz));
    }

    /** Turned a further {@code degrees} (any angle) about {@code axis} through the pivot. */
    public static VoxelObject rotate(VoxelObject obj, double degrees, Transform3d.Axis axis) {
        if (degrees == 0) return obj;
        return obj.withTransform(obj.transform().rotated(axis != null ? axis : Transform3d.Axis.Y, degrees));
    }

    /** Mirrored across the plane through the pivot normal to {@code axis}. */
    public static VoxelObject flip(VoxelObject obj, Transform3d.Axis axis) {
        return obj.withTransform(obj.transform().mirrored(axis));
    }

    /** Scaled by {@code sx, sy, sz} relative to the source. */
    public static VoxelObject scale(VoxelObject obj, double sx, double sy, double sz) {
        return obj.withTransform(obj.transform().withScale(sx, sy, sz));
    }

    /** Back to the source as scanned. */
    public static VoxelObject reset(VoxelObject obj) {
        return obj.withTransform(Transform3d.identity());
    }

    /**
     * Writes the current placement into the source and clears the transform: the only lossy object edit, used only
     * when asked. The pivot follows the offset (rounded to whole blocks, as the bake does). A shape object becomes a
     * block object (its shape recipe is dropped). Returns null when the bake would double or lose data.
     */
    public static VoxelObject bake(VoxelObject obj, VoxelObjectBaker.Options options) {
        VoxelObjectBaker.Bake bake = VoxelObjectBaker.bake(obj, options);
        if (!bake.ok()) return null;
        Transform3d t = obj.transform();
        HalfBlockPos pivot = obj.pivot().plus(VoxelObjectBaker.roundSym(t.offsetX()),
            VoxelObjectBaker.roundSym(t.offsetY()), VoxelObjectBaker.roundSym(t.offsetZ()));
        BlockPos3i a = pivot.floorBlock();
        Map<BlockPos3i, ClipboardBlockEntry> source = new HashMap<>(bake.blocks().size() * 2);
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> e : bake.blocks().entrySet()) {
            BlockPos3i w = e.getKey();
            BlockPos3i k = new BlockPos3i(w.getX() - a.getX(), w.getY() - a.getY(), w.getZ() - a.getZ());
            source.put(k, new ClipboardBlockEntry(k, e.getValue().block(), e.getValue().entityData()));
        }
        return new VoxelObject(obj.id(), obj.name(), pivot, source, Transform3d.identity(), obj.metadata(),
            obj.objectType(), obj.recipe() instanceof ProceduralRecipe.ShapeFieldRecipe ? null : obj.recipe(),
            obj.rotationMode(), VoxelObject.CURRENT_BAKE_RULE);
    }

    /**
     * Replaces materials within this VoxelObject; a shape object whose block is {@code fromMat} keeps its shape with
     * the new block.
     */
    public static VoxelObject replaceMaterial(VoxelObject obj, String fromMat, String toMat) {
        Map<BlockPos3i, ClipboardBlockEntry> oldBlocks = obj.blocks();
        Map<BlockPos3i, ClipboardBlockEntry> newBlocks = new HashMap<>(oldBlocks.size());

        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : oldBlocks.entrySet()) {
            ClipboardBlockEntry oldEntry = entry.getValue();
            Block oldBlock = oldEntry.block();
            if (oldBlock.getId().equalsIgnoreCase(fromMat)) {
                Block newBlock = SimpleBlock.of(toMat, oldBlock.getProperties());
                newBlocks.put(entry.getKey(), new ClipboardBlockEntry(entry.getKey(), newBlock, oldEntry.entityData()));
            } else {
                newBlocks.put(entry.getKey(), oldEntry);
            }
        }

        VoxelObject next = obj.withBlocks(newBlocks);
        if (obj.recipe() instanceof ProceduralRecipe.ShapeFieldRecipe) {
            ShapeObjectRecipe r = ShapeObjectRecipe.of((ProceduralRecipe.ShapeFieldRecipe) obj.recipe());
            Block b = SimpleBlock.parse(r.getBlockState());
            if (b.getId().equalsIgnoreCase(fromMat)) {
                String state = ClipboardTransformAdapters.toBlockState(SimpleBlock.of(toMat, b.getProperties()));
                next = next.withRecipe(new ShapeObjectRecipe(r.getShapeType(), r.getShapeParameters(), r.isHollow(),
                    r.getAxis(), state));
            }
        }
        return next;
    }

    /**
     * Dynamically extends or shrinks a VoxelObject whose recipe is a ShapeGrammarRecipe.
     */
    public static VoxelObject extendShapeGrammar(VoxelObject obj, int targetRepeatCount) {
        if (targetRepeatCount <= 0) targetRepeatCount = 1;

        ProceduralRecipe recipe = obj.recipe();
        if (!(recipe instanceof ProceduralRecipe.ShapeGrammarRecipe)) {
            return obj;
        }

        ProceduralRecipe.ShapeGrammarRecipe sg = (ProceduralRecipe.ShapeGrammarRecipe) recipe;
        int periodX = sg.getPeriodX();
        int periodZ = sg.getPeriodZ();

        if (periodX <= 0 && periodZ <= 0) {
            return obj;
        }

        boolean alongX = periodX > 0;
        int period = alongX ? periodX : periodZ;

        // Find min relative coordinate along periodic axis
        int minRel = Integer.MAX_VALUE;
        for (BlockPos3i p : obj.blocks().keySet()) {
            int coord = alongX ? p.getX() : p.getZ();
            if (coord < minRel) minRel = coord;
        }

        // Separate blocks into the base unit slice [minRel, minRel + period)
        Map<BlockPos3i, ClipboardBlockEntry> baseModule = new HashMap<>();
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : obj.blocks().entrySet()) {
            BlockPos3i p = entry.getKey();
            int relCoord = (alongX ? p.getX() : p.getZ()) - minRel;
            if (relCoord >= 0 && relCoord < period) {
                baseModule.put(p, entry.getValue());
            }
        }

        if (baseModule.isEmpty()) {
            return obj;
        }

        // Generate repeated modules
        Map<BlockPos3i, ClipboardBlockEntry> newBlocks = new HashMap<>();
        for (int rep = 0; rep < targetRepeatCount; rep++) {
            int offset = rep * period;
            for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : baseModule.entrySet()) {
                BlockPos3i p = entry.getKey();
                int nx = alongX ? (p.getX() + offset) : p.getX();
                int ny = p.getY();
                int nz = alongX ? p.getZ() : (p.getZ() + offset);

                BlockPos3i newP = new BlockPos3i(nx, ny, nz);
                ClipboardBlockEntry oldE = entry.getValue();
                newBlocks.put(newP, new ClipboardBlockEntry(newP, oldE.block(), oldE.entityData()));
            }
        }

        ProceduralRecipe.ShapeGrammarRecipe newRecipe = sg.withRepeatCount(
                alongX ? targetRepeatCount : sg.getRepeatCountX(),
                alongX ? sg.getRepeatCountZ() : targetRepeatCount
        );

        return obj.withBlocks(newBlocks).withRecipe(newRecipe);
    }
}
