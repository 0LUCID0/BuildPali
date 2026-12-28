package dev.buildpali.core.logic.clipboard.transform;

import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

/**
 * Rotates and flips copied clipboard blocks, adjusting directional block states so pasted copies face the right way.
 *
 * <p>Parts: quarter-turn rotation on any axis · free-angle rotation · flips · block state rewriting
 * ({@code StateTransformer}) · {@code TransformedClipboard} result
 *
 * <p>Supports:</p>
 * <ul>
 *   <li>{@code /bp rotate <angle>} - Rotate around Y-axis (90, 180, 270 degrees)</li>
 *   <li>{@code /bp flip <axis>} - Mirror along an axis (x, y, z)</li>
 * </ul>
 *
 * <h2>Block State Transformation</h2>
 * <p>When rotating or flipping, block states with directional properties
 * (facing, axis, rotation, etc.) are automatically adjusted.</p>
 *
 * @author BuildPali
 */
public final class ClipboardTransform {

    private ClipboardTransform() {}

    /**
     * Axis for flip operations.
     */
    public enum FlipAxis {
        /** Mirror across YZ plane (flip X coordinates) */
        X,
        /** Mirror across XZ plane (flip Y coordinates) */
        Y,
        /** Mirror across XY plane (flip Z coordinates) */
        Z
    }

    /**
     * The axis a rotation turns about. Y is the usual (east to south, seen from above); X turns up to south (south
     * to down...), Z turns east to up (up to west...) - each a quarter turn of its own plane, the way the Y turn is.
     */
    public enum RotationAxis {
        X, Y, Z;

        /** "x", "y" or "z" (any case); anything else is Y. */
        public static RotationAxis parse(String s) {
            if (s == null) return Y;
            String t = s.trim().toLowerCase(Locale.ROOT);
            return "x".equals(t) ? X : "z".equals(t) ? Z : Y;
        }
    }

    /**
     * Rotation angles (around Y-axis).
     */
    public enum Rotation {
        NONE(0),
        CW_90(90),      // Clockwise 90°
        CW_180(180),    // 180°
        CW_270(270);    // Clockwise 270° (= CCW 90°)

        private final int degrees;

        Rotation(int degrees) {
            this.degrees = degrees;
        }

        public int getDegrees() { return degrees; }

        /**
         * Parses rotation from degrees.
         */
        public static Rotation fromDegrees(int degrees) {
            degrees = ((degrees % 360) + 360) % 360; // Normalize to 0-359
            switch (degrees) {
                case 0: return NONE;
                case 90: return CW_90;
                case 180: return CW_180;
                case 270: return CW_270;
                default:
                    // Round to nearest 90
                    if (degrees < 45) return NONE;
                    if (degrees < 135) return CW_90;
                    if (degrees < 225) return CW_180;
                    if (degrees < 315) return CW_270;
                    return NONE;
            }
        }

        /**
         * Combines two rotations.
         */
        public Rotation add(Rotation other) {
            return fromDegrees(this.degrees + other.degrees);
        }
    }

    // ========================================================================
    // Block-state rules
    // ========================================================================

    /**
     * Turns block-state strings ("minecraft:oak_stairs[facing=east]") with the blocks.
     * {@link #DEFAULT_STATES} is the hand-written rules in this class, which know
     * facing/axis/rotation/hinge/half/shape only; a platform can supply its game's
     * per-block rules, which also cover rails, fences, walls, vines, mushroom faces...
     */
    public interface StateTransformer {
        String rotate(String blockState, Rotation rotation);
        String flip(String blockState, FlipAxis axis);

        /** A turn about {@code axis}: Y as {@link #rotate(String, Rotation)}, X and Z by {@link #rotateAboutHorizontal}. */
        default String rotate(String blockState, RotationAxis axis, Rotation rotation) {
            return axis == RotationAxis.Y ? rotate(blockState, rotation) : rotateAboutHorizontal(blockState, axis, rotation);
        }
    }

    public static final StateTransformer DEFAULT_STATES = new StateTransformer() {
        @Override public String rotate(String blockState, Rotation rotation) {
            return rotateBlockState(blockState, rotation);
        }
        @Override public String flip(String blockState, FlipAxis axis) {
            return flipBlockState(blockState, axis);
        }
    };

    // ========================================================================
    // Rotation Operations
    // ========================================================================

    /**
     * Rotates clipboard data around the Y-axis.
     *
     * @param source the source clipboard data
     * @param rotation the rotation angle
     * @return new transformed clipboard data
     */
    public static TransformedClipboard rotate(ClipboardData source, Rotation rotation) {
        return rotate(source, rotation, DEFAULT_STATES);
    }

    /** {@link #rotate(ClipboardData, Rotation)} with the given block-state rules. */
    public static TransformedClipboard rotate(ClipboardData source, Rotation rotation, final StateTransformer states) {
        if (rotation == Rotation.NONE) {
            return new TransformedClipboard(source);
        }

        int srcWidth = source.getWidth();
        int srcHeight = source.getHeight();
        int srcLength = source.getLength();

        // Calculate new dimensions after rotation
        int newWidth, newLength;
        if (rotation == Rotation.CW_90 || rotation == Rotation.CW_270) {
            newWidth = srcLength;
            newLength = srcWidth;
        } else {
            newWidth = srcWidth;
            newLength = srcLength;
        }

        TransformedClipboard result = new TransformedClipboard(newWidth, srcHeight, newLength);
        Map<String, String> stateCache = new HashMap<>();

        // Transform each block with inlined coordinate calculation and state caching
        for (int y = 0; y < srcHeight; y++) {
            for (int z = 0; z < srcLength; z++) {
                for (int x = 0; x < srcWidth; x++) {
                    String blockState = source.getBlock(x, y, z);
                    if (blockState == null || isAir(blockState)) continue;

                    // Calculate rotated position without allocating int[]
                    int newX, newZ;
                    switch (rotation) {
                        case CW_90:
                            newX = srcLength - 1 - z;
                            newZ = x;
                            break;
                        case CW_180:
                            newX = srcWidth - 1 - x;
                            newZ = srcLength - 1 - z;
                            break;
                        case CW_270:
                            newX = z;
                            newZ = srcWidth - 1 - x;
                            break;
                        default:
                            newX = x;
                            newZ = z;
                            break;
                    }

                    // Rotate block state properties (cached)
                    String rotatedState = stateCache.computeIfAbsent(blockState, bs -> states.rotate(bs, rotation));
                    result.setBlock(newX, y, newZ, rotatedState);
                }
            }
        }

        // Transform offset (player position relative to clipboard min)
        int[] srcOffset = source.getOffset();
        int[] newOffset = rotatePosition(srcOffset[0], srcOffset[2], srcWidth, srcLength, rotation);
        result.setOffset(newOffset[0], srcOffset[1], newOffset[1]);

        // Preserve origin and selectionMin from source if available
        if (source instanceof TransformedClipboard) {
            TransformedClipboard tc = (TransformedClipboard) source;
            result.setOrigin(tc.getOrigin()[0], tc.getOrigin()[1], tc.getOrigin()[2]);
            result.setSelectionMin(tc.getSelectionMin()[0], tc.getSelectionMin()[1], tc.getSelectionMin()[2]);
        }

        return result;
    }

    /**
     * Where cell (x, y, z) of a width x length clipboard lands after {@code rotation} —
     * the same mapping {@link #rotate} applies, for data that travels beside the block
     * states (block-entity contents).
     */
    public static int[] rotatedPosition(int x, int y, int z, int width, int length, Rotation rotation) {
        int[] xz = rotatePosition(x, z, width, length, rotation);
        return new int[] { xz[0], y, xz[1] };
    }

    /** Where cell (x, y, z) lands after {@link #flip} across {@code axis}. */
    public static int[] flippedPosition(int x, int y, int z, int width, int height, int length, FlipAxis axis) {
        switch (axis) {
            case X: return new int[] { width - 1 - x, y, z };
            case Y: return new int[] { x, height - 1 - y, z };
            case Z: return new int[] { x, y, length - 1 - z };
            default: return new int[] { x, y, z };
        }
    }

    /**
     * Rotates a position around the Y-axis.
     */
    private static int[] rotatePosition(int x, int z, int width, int length, Rotation rotation) {
        switch (rotation) {
            case CW_90:
                return new int[] { length - 1 - z, x };
            case CW_180:
                return new int[] { width - 1 - x, length - 1 - z };
            case CW_270:
                return new int[] { z, width - 1 - x };
            default:
                return new int[] { x, z };
        }
    }

    // ========================================================================
    // Rotation about any axis
    // ========================================================================

    /** The clipboard's size {width, height, length} after {@code rotation} about {@code axis}. */
    public static int[] rotatedSize(int width, int height, int length, RotationAxis axis, Rotation rotation) {
        int[] d = {width, height, length};
        for (int q = 0; q < quarters(rotation); q++) d = quarterSize(d, axis);
        return d;
    }

    /** Where cell (x, y, z) of a width x height x length clipboard lands after {@code rotation} about {@code axis}. */
    public static int[] rotatedPosition(int x, int y, int z, int width, int height, int length, RotationAxis axis, Rotation rotation) {
        int[] p = {x, y, z};
        int[] d = {width, height, length};
        for (int q = 0; q < quarters(rotation); q++) {
            p = quarterPosition(p, d, axis);
            d = quarterSize(d, axis);
        }
        return p;
    }

    private static int quarters(Rotation rotation) {
        return rotation.getDegrees() / 90;
    }

    private static int[] quarterSize(int[] d, RotationAxis axis) {
        switch (axis) {
            case X: return new int[] {d[0], d[2], d[1]};
            case Z: return new int[] {d[1], d[0], d[2]};
            default: return new int[] {d[2], d[1], d[0]};
        }
    }

    /** One quarter turn: Y (x, z) -> (L-1-z, x); X (y, z) -> (L-1-z, y); Z (x, y) -> (H-1-y, x). */
    private static int[] quarterPosition(int[] p, int[] d, RotationAxis axis) {
        switch (axis) {
            case X: return new int[] {p[0], d[2] - 1 - p[2], p[1]};
            case Z: return new int[] {d[1] - 1 - p[1], p[0], p[2]};
            default: return new int[] {d[2] - 1 - p[2], p[1], p[0]};
        }
    }

    /** Rotates clipboard data about {@code axis} (Y: {@link #rotate(ClipboardData, Rotation, StateTransformer)}). */
    public static TransformedClipboard rotate(ClipboardData source, RotationAxis axis, Rotation rotation, final StateTransformer states) {
        if (axis == RotationAxis.Y || axis == null) return rotate(source, rotation, states);
        if (rotation == Rotation.NONE) return new TransformedClipboard(source);
        int w = source.getWidth(), h = source.getHeight(), l = source.getLength();
        int[] size = rotatedSize(w, h, l, axis, rotation);
        TransformedClipboard result = new TransformedClipboard(size[0], size[1], size[2]);
        Map<String, String> stateCache = new HashMap<>();
        for (int y = 0; y < h; y++) {
            for (int z = 0; z < l; z++) {
                for (int x = 0; x < w; x++) {
                    String blockState = source.getBlock(x, y, z);
                    if (blockState == null || isAir(blockState)) continue;
                    int[] at = rotatedPosition(x, y, z, w, h, l, axis, rotation);
                    String turned = stateCache.get(blockState);
                    if (turned == null) {
                        turned = states.rotate(blockState, axis, rotation);
                        stateCache.put(blockState, turned);
                    }
                    result.setBlock(at[0], at[1], at[2], turned);
                }
            }
        }
        int[] o = source.getOffset();
        int[] no = rotatedPosition(o[0], o[1], o[2], w, h, l, axis, rotation);
        result.setOffset(no[0], no[1], no[2]);
        if (source instanceof TransformedClipboard) {
            TransformedClipboard tc = (TransformedClipboard) source;
            result.setOrigin(tc.getOrigin()[0], tc.getOrigin()[1], tc.getOrigin()[2]);
            result.setSelectionMin(tc.getSelectionMin()[0], tc.getSelectionMin()[1], tc.getSelectionMin()[2]);
        }
        return result;
    }

    // ========================================================================
    // Rotation by any angle (resampled)
    // ========================================================================

    /** Whether {@code degrees} is a whole number of quarter turns (those go through the exact rotation). */
    public static boolean isQuarterTurn(double degrees) {
        double q = degrees / 90.0;
        return Math.abs(q - Math.rint(q)) < 1e-9;
    }

    /**
     * The nearest quarter turn to {@code degrees} (exactly 45 rounds away from zero): the turn block states take when
     * the cells turn by any angle, the same quarter turns the cells take before their shears.
     */
    public static Rotation nearestQuarter(double degrees) {
        return Rotation.fromDegrees(ShearTurn.quarters(degrees) * 90);
    }

    /**
     * The clipboard's size after turning {@code degrees} about {@code axis} ({@link ShearTurn}, about the box's
     * centre): the smallest box, centred the same way, that holds every turned cell. A quarter turn is
     * {@link #rotatedSize}.
     */
    public static int[] freeRotatedSize(int width, int height, int length, RotationAxis axis, double degrees) {
        if (isQuarterTurn(degrees)) return rotatedSize(width, height, length, axis, Rotation.fromDegrees((int) Math.rint(degrees)));
        int[] d = {width, height, length};
        int a = planeA(axis), b = planeB(axis);
        int maxA = 0, maxB = 0;
        // the turn is odd, so the turned cells lie symmetric about the centre: their largest coordinates set the box
        for (int i = 0; i < d[a]; i++) {
            for (int j = 0; j < d[b]; j++) {
                int[] p = ShearTurn.turn(2 * i - (d[a] - 1), 2 * j - (d[b] - 1), degrees);
                maxA = Math.max(maxA, Math.abs(p[0]));
                maxB = Math.max(maxB, Math.abs(p[1]));
            }
        }
        int[] out = d.clone();
        out[a] = maxA + 1;
        out[b] = maxB + 1;
        return out;
    }

    /**
     * Which cell of the source a cell of the turned clipboard takes, or null if none does: the exact inverse of the
     * turn ({@link ShearTurn#inverse}), so every source cell lands in exactly one turned cell - no block is doubled or
     * lost and turning back restores the source. A turn is the quarter turns' sense continued: about Y east towards
     * south, about X up towards south, about Z east towards up.
     */
    public static int[] freeSource(int x, int y, int z, int[] sourceSize, int[] turnedSize, RotationAxis axis, double degrees) {
        int a = planeA(axis), b = planeB(axis);
        int[] p = {x, y, z};
        int[] u = ShearTurn.inverse(2 * p[a] - (turnedSize[a] - 1), 2 * p[b] - (turnedSize[b] - 1), degrees);
        int[] src = p.clone();
        int ia = u[0] + (sourceSize[a] - 1), ib = u[1] + (sourceSize[b] - 1);
        if ((ia & 1) != 0 || (ib & 1) != 0) return null;   // between the turned cells' grid
        src[a] = ia / 2;
        src[b] = ib / 2;
        for (int i = 0; i < 3; i++) {
            if (src[i] < 0 || src[i] >= sourceSize[i]) return null;
        }
        return src;
    }

    /**
     * Where a point of the clipboard goes (an entity's place; a cell goes by {@link #rotatedPosition} or
     * {@link #freeSource}): turned about the middle of the old box, which becomes the middle of the new one.
     */
    public static double[] turnedPoint(double[] point, int[] size, int[] turnedSize, RotationAxis axis, double degrees) {
        int a = planeA(axis), b = planeB(axis);
        double r = Math.toRadians(degrees), cos = Math.cos(r), sin = Math.sin(r);
        if (isQuarterTurn(degrees)) {
            cos = Math.rint(cos);
            sin = Math.rint(sin);
        }
        double u = point[a] - size[a] / 2.0, v = point[b] - size[b] / 2.0;
        double[] out = point.clone();
        out[a] = turnedSize[a] / 2.0 + u * cos - v * sin;
        out[b] = turnedSize[b] / 2.0 + u * sin + v * cos;
        return out;
    }

    /** The plane a turn about {@code axis} happens in: its first coordinate (x for Y and Z, y for X)... */
    private static int planeA(RotationAxis axis) {
        return axis == RotationAxis.X ? 1 : 0;
    }

    /** ...and its second (z for Y and X, y for Z). */
    private static int planeB(RotationAxis axis) {
        return axis == RotationAxis.Z ? 1 : 2;
    }

    /**
     * Rotates clipboard data by any angle about {@code axis} without losing or doubling a block: each source cell moves
     * to exactly one cell ({@link #freeSource}, three shears); block states take the nearest quarter turn. A quarter turn is the exact
     * {@link #rotate(ClipboardData, RotationAxis, Rotation, StateTransformer)}.
     */
    public static TransformedClipboard rotateFree(ClipboardData source, RotationAxis axis, double degrees, final StateTransformer states) {
        if (isQuarterTurn(degrees)) return rotate(source, axis, Rotation.fromDegrees((int) Math.rint(degrees)), states);
        int[] size = {source.getWidth(), source.getHeight(), source.getLength()};
        int[] turned = freeRotatedSize(size[0], size[1], size[2], axis, degrees);
        TransformedClipboard result = new TransformedClipboard(turned[0], turned[1], turned[2]);
        Rotation stateTurn = nearestQuarter(degrees);
        Map<String, String> stateCache = new HashMap<>();
        for (int y = 0; y < turned[1]; y++) {
            for (int z = 0; z < turned[2]; z++) {
                for (int x = 0; x < turned[0]; x++) {
                    int[] src = freeSource(x, y, z, size, turned, axis, degrees);
                    if (src == null) continue;
                    String blockState = source.getBlock(src[0], src[1], src[2]);
                    if (blockState == null || isAir(blockState)) continue;
                    String t = stateCache.get(blockState);
                    if (t == null) {
                        t = stateTurn == Rotation.NONE ? blockState : states.rotate(blockState, axis, stateTurn);
                        stateCache.put(blockState, t);
                    }
                    result.setBlock(x, y, z, t);
                }
            }
        }
        if (source instanceof TransformedClipboard) {
            TransformedClipboard tc = (TransformedClipboard) source;
            result.setOrigin(tc.getOrigin()[0], tc.getOrigin()[1], tc.getOrigin()[2]);
            result.setSelectionMin(tc.getSelectionMin()[0], tc.getSelectionMin()[1], tc.getSelectionMin()[2]);
        }
        return result;
    }

    /**
     * A block state turned about X or Z (Minecraft has rules for turns about Y only): the six-way {@code facing} and
     * {@code axis} turn with the blocks; a half turn also turns top and bottom over ({@code half}, a slab's
     * {@code type}, {@code vertical_direction}). A value the block may not take (stairs facing up) is the platform's
     * to refuse.
     */
    public static String rotateAboutHorizontal(String blockState, RotationAxis axis, Rotation rotation) {
        int q = quarters(rotation);
        int open = blockState.indexOf('[');
        if (q == 0 || open < 0 || !blockState.endsWith("]")) return blockState;
        String id = blockState.substring(0, open);
        Map<String, String> props = ClipboardBlockStateHelper.parseProperties(blockState.substring(open + 1, blockState.length() - 1));
        for (int i = 0; i < q; i++) {
            String facing = props.get("facing");
            if (facing != null) props.put("facing", quarterFacing(facing, axis));
            String ax = props.get("axis");
            if (ax != null) props.put("axis", quarterAxis(ax, axis));
        }
        if (q == 2) {
            swap(props, "half", "top", "bottom");
            swap(props, "type", "top", "bottom");
            swap(props, "vertical_direction", "up", "down");
        }
        return id + "[" + ClipboardBlockStateHelper.serializeProperties(props) + "]";
    }

    private static void swap(Map<String, String> props, String key, String a, String b) {
        String v = props.get(key);
        if (a.equals(v)) props.put(key, b);
        else if (b.equals(v)) props.put(key, a);
    }

    /** A direction a quarter turn about X (up -> south -> down -> north) or Z (east -> up -> west -> down). */
    private static String quarterFacing(String facing, RotationAxis axis) {
        String[] ring = axis == RotationAxis.X
            ? new String[] {"up", "south", "down", "north"}
            : new String[] {"east", "up", "west", "down"};
        for (int i = 0; i < 4; i++) {
            if (ring[i].equals(facing)) return ring[(i + 1) % 4];
        }
        return facing;
    }

    private static String quarterAxis(String ax, RotationAxis axis) {
        if (axis == RotationAxis.X) return "y".equals(ax) ? "z" : "z".equals(ax) ? "y" : ax;
        return "x".equals(ax) ? "y" : "y".equals(ax) ? "x" : ax;
    }

    /**
     * Rotates directional block state properties.
     */
    public static String rotateBlockState(String blockState, Rotation rotation) {
        return ClipboardBlockStateHelper.rotateBlockState(blockState, rotation);
    }

    // ========================================================================
    // Flip Operations
    // ========================================================================

    /**
     * Flips (mirrors) clipboard data along an axis.
     *
     * @param source the source clipboard data
     * @param axis the axis to flip along
     * @return new transformed clipboard data
     */
    public static TransformedClipboard flip(ClipboardData source, FlipAxis axis) {
        return flip(source, axis, DEFAULT_STATES);
    }

    /** {@link #flip(ClipboardData, FlipAxis)} with the given block-state rules. */
    public static TransformedClipboard flip(ClipboardData source, final FlipAxis axis, final StateTransformer states) {
        int width = source.getWidth();
        int height = source.getHeight();
        int length = source.getLength();

        TransformedClipboard result = new TransformedClipboard(width, height, length);
        Map<String, String> stateCache = new HashMap<>();

        // Transform each block
        for (int y = 0; y < height; y++) {
            for (int z = 0; z < length; z++) {
                for (int x = 0; x < width; x++) {
                    String blockState = source.getBlock(x, y, z);
                    if (blockState == null || isAir(blockState)) continue;

                    // Calculate flipped position
                    int newX = x, newY = y, newZ = z;
                    switch (axis) {
                        case X: newX = width - 1 - x; break;
                        case Y: newY = height - 1 - y; break;
                        case Z: newZ = length - 1 - z; break;
                    }

                    // Flip block state properties (cached)
                    String flippedState = stateCache.computeIfAbsent(blockState, bs -> states.flip(bs, axis));
                    result.setBlock(newX, newY, newZ, flippedState);
                }
            }
        }

        // Transform offset - flip the offset relative to the center
        int[] srcOffset = source.getOffset();
        int[] newOffset = srcOffset.clone();
        switch (axis) {
            case X: newOffset[0] = width - 1 - srcOffset[0]; break;
            case Y: newOffset[1] = height - 1 - srcOffset[1]; break;
            case Z: newOffset[2] = length - 1 - srcOffset[2]; break;
        }
        result.setOffset(newOffset[0], newOffset[1], newOffset[2]);

        // Preserve origin and selectionMin from source if available
        if (source instanceof TransformedClipboard) {
            TransformedClipboard tc = (TransformedClipboard) source;
            result.setOrigin(tc.getOrigin()[0], tc.getOrigin()[1], tc.getOrigin()[2]);
            result.setSelectionMin(tc.getSelectionMin()[0], tc.getSelectionMin()[1], tc.getSelectionMin()[2]);
        }

        return result;
    }

    /**
     * Flips directional block state properties.
     */
    public static String flipBlockState(String blockState, FlipAxis axis) {
        return ClipboardBlockStateHelper.flipBlockState(blockState, axis);
    }

    private static boolean isAir(String blockId) {
        return ClipboardBlockStateHelper.isAir(blockId);
    }

    // ========================================================================
    // Clipboard Data Interface
    // ========================================================================

    /**
     * Interface for clipboard data that can be transformed.
     */
    public interface ClipboardData {
        int getWidth();
        int getHeight();
        int getLength();
        int[] getOffset();
        String getBlock(int x, int y, int z);
    }

    /**
     * Mutable clipboard data for transformation results.
     */
    public static class TransformedClipboard implements ClipboardData {
        private final int width, height, length;
        private final Map<String, String> blocks;
        private int[] offset;
        private int[] origin;       // Player position during copy (world coords)
        private int[] selectionMin; // Selection min corner (world coords)

        public TransformedClipboard(int width, int height, int length) {
            this.width = width;
            this.height = height;
            this.length = length;
            this.blocks = new HashMap<>();
            this.offset = new int[3];
            this.origin = new int[3];
            this.selectionMin = new int[3];
        }

        public TransformedClipboard(ClipboardData source) {
            this(source.getWidth(), source.getHeight(), source.getLength());
            this.offset = source.getOffset().clone();

            // Copy origin and selectionMin if source is TransformedClipboard
            if (source instanceof TransformedClipboard) {
                TransformedClipboard tc = (TransformedClipboard) source;
                this.origin = tc.origin.clone();
                this.selectionMin = tc.selectionMin.clone();
            }

            for (int y = 0; y < height; y++) {
                for (int z = 0; z < length; z++) {
                    for (int x = 0; x < width; x++) {
                        String block = source.getBlock(x, y, z);
                        if (block != null && !isAir(block)) {
                            setBlock(x, y, z, block);
                        }
                    }
                }
            }
        }

        @Override
        public int getWidth() { return width; }

        @Override
        public int getHeight() { return height; }

        @Override
        public int getLength() { return length; }

        @Override
        public int[] getOffset() { return offset.clone(); }

        public void setOffset(int x, int y, int z) {
            this.offset = new int[] { x, y, z };
        }

        public int[] getOrigin() { return origin.clone(); }

        public void setOrigin(int x, int y, int z) {
            this.origin = new int[] { x, y, z };
        }

        public int[] getSelectionMin() { return selectionMin.clone(); }

        public void setSelectionMin(int x, int y, int z) {
            this.selectionMin = new int[] { x, y, z };
        }

        @Override
        public String getBlock(int x, int y, int z) {
            return blocks.getOrDefault(key(x, y, z), "minecraft:air");
        }

        public void setBlock(int x, int y, int z, String blockState) {
            if (blockState == null || isAir(blockState)) {
                blocks.remove(key(x, y, z));
            } else {
                blocks.put(key(x, y, z), blockState);
            }
        }

        private String key(int x, int y, int z) {
            return x + "," + y + "," + z;
        }

        public int getBlockCount() {
            return blocks.size();
        }
    }
}

