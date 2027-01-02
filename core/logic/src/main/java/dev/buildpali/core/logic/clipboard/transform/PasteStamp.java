package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PositionRandom;
import dev.buildpali.core.logic.edit.terrain.GroundColumn;

import java.util.HashMap;
import java.util.Map;

/** Chooses one stamp's orientation and finds first contact under its occupied columns for preview and paste. */
public final class PasteStamp {
    private final boolean ground;
    private final boolean fillGap;
    private final boolean randomRotate;
    private final boolean randomFlip;
    private final long seed;

    public PasteStamp(boolean ground, boolean fillGap, boolean randomRotate, boolean randomFlip, long seed) {
        this.ground = ground;
        this.fillGap = fillGap;
        this.randomRotate = randomRotate;
        this.randomFlip = randomFlip;
        this.seed = seed;
    }

    public boolean ground() { return ground; }
    public boolean fillGap() { return fillGap; }
    public boolean randomRotate() { return randomRotate; }
    public boolean randomFlip() { return randomFlip; }
    public long seed() { return seed; }

    @Override public boolean equals(Object obj) {
        if (!(obj instanceof PasteStamp)) return false;
        PasteStamp other = (PasteStamp) obj;
        return ground == other.ground && fillGap == other.fillGap && randomRotate == other.randomRotate
            && randomFlip == other.randomFlip && seed == other.seed;
    }

    @Override public int hashCode() {
        return java.util.Objects.hash(ground, fillGap, randomRotate, randomFlip, seed);
    }

    public static final PasteStamp NONE = new PasteStamp(false, false, false, false, 0);
    private static final long SALT = PositionRandom.salt("clipboard", "stamp");

    public ClipboardTransform.Rotation rotation() {
        return ClipboardTransform.Rotation.fromDegrees(randomRotate
            ? 90 * PositionRandom.nextInt(PositionRandom.hash(seed, SALT, 0, 0, 0), 4) : 0);
    }

    public ClipboardTransform.FlipAxis flip() {
        if (!randomFlip) return null;
        switch (PositionRandom.nextInt(PositionRandom.hash(seed, SALT, 1, 0, 0), 4)) {
            case 0: return ClipboardTransform.FlipAxis.X;
            case 1: return ClipboardTransform.FlipAxis.Z;
            default: return null;
        }
    }

    /** A reproducible sequence for a bound brush. The first dab matches a paste with the same seed. */
    public PasteStamp dab(int index) {
        return index == 0 ? this : new PasteStamp(ground, fillGap, randomRotate, randomFlip,
            PositionRandom.hash(seed, SALT, 2, index, 0));
    }

    public String options() {
        return (ground ? " ground=true" : "") + (ground && fillGap ? " fillgap=true" : "")
            + (randomRotate ? " randomrotate=true" : "") + (randomFlip ? " randomflip=true" : "")
            + (randomRotate || randomFlip ? " seed=" + seed : "");
    }

    /** The original copy's bounds, independent of the subset sent for drawing. */
    public static final class Box {
        public static final int MAX_COLUMNS = 65536;
        public final BlockPos3i min, max;
        public final int width, height, depth;

        public Box(BlockPos3i min, BlockPos3i max) {
            this.min = min;
            this.max = max;
            width = Math.addExact(Math.subtractExact(max.getX(), min.getX()), 1);
            height = Math.addExact(Math.subtractExact(max.getY(), min.getY()), 1);
            depth = Math.addExact(Math.subtractExact(max.getZ(), min.getZ()), 1);
            if (width <= 0 || height <= 0 || depth <= 0) throw new IllegalArgumentException("Empty clipboard bounds");
        }

        public long columns() { return (long) width * depth; }

        /** One absolute clipboard y per column, x varying fastest. Empty columns have no support. */
        public int[] newHeights() {
            if (columns() > MAX_COLUMNS) return null;
            int[] heights = new int[(int) columns()];
            java.util.Arrays.fill(heights, GroundColumn.NONE);
            return heights;
        }

        public void include(int[] heights, int x, int y, int z) {
            int i = (z - min.getZ()) * width + x - min.getX();
            if (heights[i] == GroundColumn.NONE || y < heights[i]) heights[i] = y;
        }
    }

    /** Transforms samples and column bottoms in the exact same coordinate system as a full stamp. */
    public static final class Layout {
        private final Box box;
        private final ClipboardTransform.Rotation turn;
        private final ClipboardTransform.FlipAxis mirror;
        private final int[] size;

        public Layout(Box box, PasteStamp stamp) {
            this.box = box;
            turn = stamp.rotation();
            mirror = stamp.flip();
            size = ClipboardTransform.rotatedSize(box.width, box.height, box.depth, ClipboardTransform.RotationAxis.Y, turn);
        }

        public BlockPos3i position(int x, int y, int z) {
            if (turn == ClipboardTransform.Rotation.NONE && mirror == null) return BlockPos3i.of(x, y, z);
            int[] p = ClipboardTransform.rotatedPosition(x - box.min.getX(), y - box.min.getY(), z - box.min.getZ(),
                box.width, box.height, box.depth, ClipboardTransform.RotationAxis.Y, turn);
            if (mirror != null) p = ClipboardTransform.flippedPosition(p[0], p[1], p[2], size[0], size[1], size[2], mirror);
            return BlockPos3i.of(p[0], p[1], p[2]);
        }

        public Floor floor(int[] heights) {
            if (heights.length != box.columns()) throw new IllegalArgumentException("Wrong column count");
            Floor floor = new Floor();
            for (int i = 0; i < heights.length; i++) {
                if (heights[i] == GroundColumn.NONE) continue;
                BlockPos3i p = position(box.min.getX() + i % box.width, heights[i], box.min.getZ() + i / box.width);
                floor.include(p.getX(), p.getY(), p.getZ());
            }
            return floor;
        }
    }

    /** Heights in the world, with x and z relative to the corner. */
    public static final class Support {
        private final int x;
        private final int z;
        private final int from;
        private final int until;
        private final Block material;

        public Support(int x, int z, int from, int until, Block material) {
            this.x = x;
            this.z = z;
            this.from = from;
            this.until = until;
            this.material = material;
        }

        public int x() { return x; }
        public int z() { return z; }
        public int from() { return from; }
        public int until() { return until; }
        public Block material() { return material; }
    }
    public static final class Landing {
        private final BlockPos3i corner;
        private final java.util.List<Support> supports;

        private final Floor floor;

        public Landing(BlockPos3i corner, java.util.List<Support> supports, Floor floor) {
            this.floor = floor;
            this.corner = corner;
            this.supports = supports;
        }

        /** {@link Floor#clears}, and true for a paste that does not look for the ground. */
        public boolean clears(int x, int y, int z) {
            return floor == null || floor.clears(x, y, z);
        }

        public BlockPos3i corner() { return corner; }
        public java.util.List<Support> supports() { return supports; }
    }

    public static final class Floor {
        private final Map<BlockPos3i, Integer> bottom = new HashMap<>();

        public void include(int x, int y, int z) {
            bottom.merge(BlockPos3i.of(x, 0, z), y, Math::min);
        }

        /** Copied air below a floor must not dig away the ground it just landed on. */
        public boolean clears(int x, int y, int z) {
            return y >= bottom.getOrDefault(BlockPos3i.of(x, 0, z), Integer.MAX_VALUE);
        }

        /** Follow the surface down from air or up through solid terrain. A void column provides no support. */
        public Landing land(BlockPos3i at, GroundColumn.Blocks world, int low, int high, boolean fill) {
            int height = GroundColumn.NONE;
            Map<BlockPos3i, Integer> surfaces = new HashMap<>();
            for (Map.Entry<BlockPos3i, Integer> entry : bottom.entrySet()) {
                BlockPos3i p = entry.getKey();
                int x = at.getX() + p.getX(), z = at.getZ() + p.getZ();
                int y = (int) Math.max(low, Math.min(high, (long) at.getY() + entry.getValue()));
                if (GroundColumn.isGround(world.at(x, y, z))) {
                    while (y < high && GroundColumn.isGround(world.at(x, y + 1, z))) y++;
                } else y = GroundColumn.below(world, x, y - 1, z, low);
                if (y == GroundColumn.NONE) continue;
                height = Math.max(height, y + 1 - entry.getValue());
                if (fill) surfaces.put(p, y);
            }
            if (height == GroundColumn.NONE) return null;
            java.util.List<Support> supports = new java.util.ArrayList<>();
            for (Map.Entry<BlockPos3i, Integer> entry : surfaces.entrySet()) {
                BlockPos3i p = entry.getKey();
                int y = entry.getValue(), top = height + bottom.get(p);
                if (y + 1 < top) supports.add(new Support(p.getX(), p.getZ(), y + 1, top,
                    world.at(at.getX() + p.getX(), y, at.getZ() + p.getZ())));
            }
            return new Landing(BlockPos3i.of(at.getX(), height, at.getZ()), supports, this);
        }
    }
}
