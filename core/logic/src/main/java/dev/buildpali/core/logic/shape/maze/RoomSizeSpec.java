package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.msg.InputException;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses and holds room size specifications for maze generation.
 *
 * Supports four input patterns:
 * - Pattern A (Fixed Square): "5" -> Room(5x5)
 * - Pattern B (Fixed Rect): "5x3" or "5:3" -> Room(5x3)
 * - Pattern C (Random Square): "3-7" -> Room(Random 3~7)
 * - Pattern D (Random Rect): "5-8x3-6" or "5-8:3-6" -> Room(Random W:5~8, D:3~6)
 *
 * Note: Uses 'x' or ':' as separator instead of ',' to avoid command parsing issues
 */
public class RoomSizeSpec {

    // Patterns for parsing (supports x, :, or , as separator)
    private static final Pattern FIXED_SQUARE = Pattern.compile("^(\\d+)$");
    private static final Pattern FIXED_RECT = Pattern.compile("^(\\d+)[x:,](\\d+)$");
    private static final Pattern RANDOM_SQUARE = Pattern.compile("^(\\d+)-(\\d+)$");
    private static final Pattern RANDOM_RECT = Pattern.compile("^(\\d+)-(\\d+)[x:,](\\d+)-(\\d+)$");

    private final int minWidth;
    private final int maxWidth;
    private final int minDepth;
    private final int maxDepth;
    private final boolean randomMode;
    private final SpecType type;
    private int corridorWidth = 0; // 0 = auto, 1+ = manual width
    private boolean forceParityMismatch = false; // true = 홀짝 불일치 허용

    public enum SpecType {
        FIXED_SQUARE,   // "5"
        FIXED_RECT,     // "5x3" or "5:3" or "5,3"
        RANDOM_SQUARE,  // "3-7"
        RANDOM_RECT     // "5-8x3-6" or "5-8:3-6" or "5-8,3-6"
    }

    public enum ParityMode {
        ODD,   // 홀수
        EVEN,  // 짝수
        AUTO   // 자동 (selection 기반)
    }

    private RoomSizeSpec(int minWidth, int maxWidth, int minDepth, int maxDepth, boolean randomMode, SpecType type) {
        this.minWidth = minWidth;
        this.maxWidth = maxWidth;
        this.minDepth = minDepth;
        this.maxDepth = maxDepth;
        this.randomMode = randomMode;
        this.type = type;
    }

    /**
     * Sets the corridor width hint.
     * @param width 0 for auto, 1+ for manual width
     * @return this for chaining
     */
    public RoomSizeSpec withCorridorWidth(int width) {
        this.corridorWidth = Math.max(0, width);
        return this;
    }

    /**
     * Gets the corridor width hint.
     * @return 0 for auto, 1+ for manual width
     */
    public int getCorridorWidth() {
        return corridorWidth;
    }

    /**
     * Sets whether to force parity mismatch (allow odd-even combinations).
     * @param force true to allow mismatched parities
     * @return this for chaining
     */
    public RoomSizeSpec withForceParityMismatch(boolean force) {
        this.forceParityMismatch = force;
        return this;
    }

    /**
     * Whether parity mismatch is forced (allowed).
     */
    public boolean isForceParityMismatch() {
        return forceParityMismatch;
    }

    /**
     * Adjusts corridor width to match room size parity.
     * Returns adjusted corridor width that matches the room's parity.
     *
     * @param roomSize the room size (width or depth)
     * @param corridorWidth the requested corridor width
     * @param selectionSize the selection size for auto-detection
     * @return adjusted corridor width with matching parity
     */
    public static int adjustCorridorParity(int roomSize, int corridorWidth, int selectionSize) {
        if (corridorWidth <= 0) {
            // Auto mode: determine based on selection size
            boolean selectionOdd = (selectionSize % 2) == 1;
            return selectionOdd ? 1 : 2; // 홀수 selection -> 홀수 복도
        }

        boolean roomOdd = (roomSize % 2) == 1;
        boolean corridorOdd = (corridorWidth % 2) == 1;

        // 홀짝 일치하면 그대로
        if (roomOdd == corridorOdd) {
            return corridorWidth;
        }

        // 불일치시 조정: 가까운 값으로 맞춤
        if (corridorOdd && !roomOdd) {
            // 복도 홀수, 방 짝수 -> 복도를 짝수로
            return Math.max(2, corridorWidth + 1);
        } else {
            // 복도 짝수, 방 홀수 -> 복도를 홀수로
            return Math.max(1, corridorWidth - 1);
        }
    }

    /**
     * Gets the recommended parity mode based on average room size.
     */
    public ParityMode getRecommendedParity() {
        int avgWidth = (minWidth + maxWidth) / 2;
        int avgDepth = (minDepth + maxDepth) / 2;
        int avg = (avgWidth + avgDepth) / 2;
        return (avg % 2 == 1) ? ParityMode.ODD : ParityMode.EVEN;
    }

    /**
     * Parses a size specification string.
     *
     * @param spec the size spec string (e.g., "5", "5,3", "3-7", "5-8,3-6")
     * @return parsed RoomSizeSpec
     * @throws IllegalArgumentException if the format is invalid
     */
    public static RoomSizeSpec parse(String spec) {
        if (spec == null || spec.trim().isEmpty()) {
            throw new InputException("msg.parse.room.size_spec_cannot_be_empty", "Size spec cannot be empty");
        }

        spec = spec.trim().replace(" ", "");

        Matcher m;

        // Pattern A: Fixed Square (e.g., "5")
        m = FIXED_SQUARE.matcher(spec);
        if (m.matches()) {
            int size = Integer.parseInt(m.group(1));
            validatePositive(size, "size");
            return new RoomSizeSpec(size, size, size, size, false, SpecType.FIXED_SQUARE);
        }

        // Pattern B: Fixed Rect (e.g., "5,3")
        m = FIXED_RECT.matcher(spec);
        if (m.matches()) {
            int width = Integer.parseInt(m.group(1));
            int depth = Integer.parseInt(m.group(2));
            validatePositive(width, "width");
            validatePositive(depth, "depth");
            return new RoomSizeSpec(width, width, depth, depth, false, SpecType.FIXED_RECT);
        }

        // Pattern C: Random Square (e.g., "3-7")
        m = RANDOM_SQUARE.matcher(spec);
        if (m.matches()) {
            int min = Integer.parseInt(m.group(1));
            int max = Integer.parseInt(m.group(2));
            validateRange(min, max, "size");
            return new RoomSizeSpec(min, max, min, max, true, SpecType.RANDOM_SQUARE);
        }

        // Pattern D: Random Rect (e.g., "5-8,3-6")
        m = RANDOM_RECT.matcher(spec);
        if (m.matches()) {
            int minW = Integer.parseInt(m.group(1));
            int maxW = Integer.parseInt(m.group(2));
            int minD = Integer.parseInt(m.group(3));
            int maxD = Integer.parseInt(m.group(4));
            validateRange(minW, maxW, "width");
            validateRange(minD, maxD, "depth");
            return new RoomSizeSpec(minW, maxW, minD, maxD, true, SpecType.RANDOM_RECT);
        }

        throw new InputException("msg.parse.room.invalid_size_spec_format_expected_n_w_d", "Invalid size spec format: '" + spec + "'. " +
            "Expected: N | W,D | min-max | minW-maxW,minD-maxD", "spec", spec);
    }

    private static void validatePositive(int value, String name) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, got: " + value);
        }
    }

    private static void validateRange(int min, int max, String name) {
        validatePositive(min, "min " + name);
        validatePositive(max, "max " + name);
        if (min > max) {
            throw new IllegalArgumentException(
                name + " range invalid: min(" + min + ") > max(" + max + ")"
            );
        }
    }

    // ========== Getters ==========

    public int getMinWidth() { return minWidth; }
    public int getMaxWidth() { return maxWidth; }
    public int getMinDepth() { return minDepth; }
    public int getMaxDepth() { return maxDepth; }
    public SpecType getType() { return type; }

    /**
     * @return true if room sizes should be randomized (Pattern C, D)
     */
    public boolean isRandom() { return randomMode; }

    /**
     * @return true if room sizes are fixed (Pattern A, B)
     */
    public boolean isFixed() { return !randomMode; }

    /**
     * Gets the fixed width (only valid for fixed modes).
     */
    public int getFixedWidth() {
        if (randomMode) throw new IllegalStateException("Cannot get fixed width in random mode");
        return minWidth;
    }

    /**
     * Gets the fixed depth (only valid for fixed modes).
     */
    public int getFixedDepth() {
        if (randomMode) throw new IllegalStateException("Cannot get fixed depth in random mode");
        return minDepth;
    }

    /**
     * Generates a random width within the specified range.
     */
    public int randomWidth(Random random) {
        if (minWidth == maxWidth) return minWidth;
        return minWidth + random.nextInt(maxWidth - minWidth + 1);
    }

    /**
     * Generates a random depth within the specified range.
     */
    public int randomDepth(Random random) {
        if (minDepth == maxDepth) return minDepth;
        return minDepth + random.nextInt(maxDepth - minDepth + 1);
    }

    @Override
    public String toString() {
        if (type == SpecType.FIXED_SQUARE) {
            return String.valueOf(minWidth);
        } else if (type == SpecType.FIXED_RECT) {
            return minWidth + "," + minDepth;
        } else if (type == SpecType.RANDOM_SQUARE) {
            return minWidth + "-" + maxWidth;
        } else {
            return minWidth + "-" + maxWidth + "," + minDepth + "-" + maxDepth;
        }
    }
}

