package dev.buildpali.core.logic.clipboard.transform;

import java.util.HashMap;
import java.util.Map;

/**
 * Transforms clipboard data through rotation and flipping operations.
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

