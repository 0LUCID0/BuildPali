package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;

import java.util.*;

/**
 * Mathematical transformation and manipulation engine for VoxelObjects.
 * Supports translation, Y-axis rotation (with block state adjustment),
 * axis flipping, material swapping, and procedural shape grammar expansion.
 */
public final class VoxelObjectModifier {

    private VoxelObjectModifier() {}

    /**
     * Translates a VoxelObject by (dx, dy, dz) by offsetting its world pivot.
     * Relative block coordinates remain perfectly intact.
     */
    public static VoxelObject translate(VoxelObject obj, int dx, int dy, int dz) {
        if (dx == 0 && dy == 0 && dz == 0) {
            return obj;
        }
        BlockPos3i oldPivot = obj.pivot();
        BlockPos3i newPivot = new BlockPos3i(oldPivot.getX() + dx, oldPivot.getY() + dy, oldPivot.getZ() + dz);
        return obj.withPivot(newPivot);
    }

    /**
     * Rotates a VoxelObject around the Y-axis (centered at its pivot).
     * Directional block properties (facing, axis, stairs, etc.) are transformed automatically.
     */
    public static VoxelObject rotate(VoxelObject obj, ClipboardTransform.Rotation rotation) {
        return rotate(obj, rotation, ClipboardTransform.RotationAxis.Y);
    }

    /**
     * Rotates a VoxelObject around {@code axis} (centered at its pivot).
     * Directional block properties (facing, axis, stairs, etc.) are transformed automatically.
     */
    public static VoxelObject rotate(VoxelObject obj, ClipboardTransform.Rotation rotation,
                                     ClipboardTransform.RotationAxis axis) {
        ClipboardTransform.RotationAxis rotAxis = axis != null ? axis : ClipboardTransform.RotationAxis.Y;
        if (rotation == ClipboardTransform.Rotation.NONE || obj.blocks().isEmpty()) {
            return obj;
        }

        int quarters = rotation.getDegrees() / 90;
        Map<BlockPos3i, ClipboardBlockEntry> oldBlocks = obj.blocks();
        Map<BlockPos3i, ClipboardBlockEntry> newBlocks = new HashMap<>(oldBlocks.size());
        Map<String, Block> blockCache = new HashMap<>();

        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : oldBlocks.entrySet()) {
            BlockPos3i rel = entry.getKey();
            int rx = rel.getX();
            int ry = rel.getY();
            int rz = rel.getZ();

            for (int q = 0; q < quarters; q++) {
                int nx = rx, ny = ry, nz = rz;
                switch (rotAxis) {
                    case X:
                        ny = -rz;
                        nz = ry;
                        break;
                    case Z:
                        nx = -ry;
                        ny = rx;
                        break;
                    case Y:
                    default:
                        nx = -rz;
                        nz = rx;
                        break;
                }
                rx = nx;
                ry = ny;
                rz = nz;
            }

            BlockPos3i newRel = new BlockPos3i(rx, ry, rz);
            ClipboardBlockEntry oldEntry = entry.getValue();
            Block oldBlock = oldEntry.block();
            String fullState = blockToStateString(oldBlock);

            Block newBlock = blockCache.get(fullState);
            if (newBlock == null) {
                String rotatedState = ClipboardTransform.DEFAULT_STATES.rotate(fullState, rotAxis, rotation);
                newBlock = stateStringToBlock(rotatedState);
                blockCache.put(fullState, newBlock);
            }

            newBlocks.put(newRel, new ClipboardBlockEntry(newRel, newBlock, oldEntry.entityData()));
        }

        return new VoxelObject(
                obj.id(),
                obj.name(),
                obj.pivot(),
                newBlocks,
                obj.transform(),
                obj.metadata(),
                obj.objectType(),
                obj.recipe()
        );
    }

    /**
     * Flips a VoxelObject along the given axis (X, Y, or Z).
     */
    public static VoxelObject flip(VoxelObject obj, ClipboardTransform.FlipAxis axis) {
        if (obj.blocks().isEmpty()) {
            return obj;
        }

        Map<BlockPos3i, ClipboardBlockEntry> oldBlocks = obj.blocks();
        Map<BlockPos3i, ClipboardBlockEntry> newBlocks = new HashMap<>(oldBlocks.size());
        Map<String, Block> blockCache = new HashMap<>();

        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : oldBlocks.entrySet()) {
            BlockPos3i rel = entry.getKey();
            int rx = rel.getX();
            int ry = rel.getY();
            int rz = rel.getZ();

            switch (axis) {
                case X: rx = -rx; break;
                case Y: ry = -ry; break;
                case Z: rz = -rz; break;
            }

            BlockPos3i newRel = new BlockPos3i(rx, ry, rz);
            ClipboardBlockEntry oldEntry = entry.getValue();
            Block oldBlock = oldEntry.block();
            String fullState = blockToStateString(oldBlock);

            Block newBlock = blockCache.get(fullState);
            if (newBlock == null) {
                String flippedState = ClipboardTransform.flipBlockState(fullState, axis);
                newBlock = stateStringToBlock(flippedState);
                blockCache.put(fullState, newBlock);
            }

            newBlocks.put(newRel, new ClipboardBlockEntry(newRel, newBlock, oldEntry.entityData()));
        }

        return new VoxelObject(
                obj.id(),
                obj.name(),
                obj.pivot(),
                newBlocks,
                obj.transform(),
                obj.metadata(),
                obj.objectType(),
                obj.recipe()
        );
    }

    /**
     * Replaces materials within this VoxelObject.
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

        return new VoxelObject(
                obj.id(),
                obj.name(),
                obj.pivot(),
                newBlocks,
                obj.transform(),
                obj.metadata(),
                obj.objectType(),
                obj.recipe()
        );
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

        return new VoxelObject(
                obj.id(),
                obj.name(),
                obj.pivot(),
                newBlocks,
                obj.transform(),
                obj.metadata(),
                obj.objectType(),
                newRecipe
        );
    }

    private static String blockToStateString(Block block) {
        String id = block.getId();
        Map<String, String> props = block.getProperties();
        if (props == null || props.isEmpty()) {
            return id;
        }
        StringBuilder sb = new StringBuilder(id).append('[');
        boolean first = true;
        for (Map.Entry<String, String> p : props.entrySet()) {
            if (!first) sb.append(',');
            sb.append(p.getKey()).append('=').append(p.getValue());
            first = false;
        }
        return sb.append(']').toString();
    }

    private static Block stateStringToBlock(String state) {
        int bracketIdx = state.indexOf('[');
        if (bracketIdx < 0) {
            return SimpleBlock.of(state);
        }
        String id = state.substring(0, bracketIdx);
        String propsStr = state.substring(bracketIdx + 1, state.length() - 1);
        Map<String, String> props = new HashMap<>();
        int start = 0;
        int len = propsStr.length();
        while (start < len) {
            int eq = propsStr.indexOf('=', start);
            if (eq < 0) break;
            int comma = propsStr.indexOf(',', eq);
            if (comma < 0) comma = len;
            String key = propsStr.substring(start, eq).trim();
            String val = propsStr.substring(eq + 1, comma).trim();
            props.put(key, val);
            start = comma + 1;
        }
        return SimpleBlock.of(id, props);
    }
}
