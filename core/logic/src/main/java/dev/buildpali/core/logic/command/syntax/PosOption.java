package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.world.BlockPos3i;

/**
 * Parses a single coordinate option {@code at=x,y,z} so inline position overrides
 * share one format across {@code shape}, {@code near}, and {@code gen}.
 */
public final class PosOption {

    private static volatile java.util.function.BiFunction<String, Integer, BlockPos3i> selectionPoint = (player, point) -> null;

    /** Installs the platform reader shared by core and extension commands. */
    public static void setSelectionReader(java.util.function.BiFunction<String, Integer, BlockPos3i> reader) {
        selectionPoint = java.util.Objects.requireNonNull(reader);
    }

    public static int[] parse(String raw, String playerId) throws OptionException {
        BlockPos3i point = parsePos(raw, playerId);
        return new int[]{point.getX(), point.getY(), point.getZ()};
    }

    public static BlockPos3i parsePos(String raw, String playerId) throws OptionException {
        String name = raw == null ? "" : raw.trim();
        if (!"pos1".equals(name) && !"pos2".equals(name)) return parsePos(raw);
        BlockPos3i point = playerId == null ? null : selectionPoint.apply(playerId, "pos1".equals(name) ? 1 : 2);
        if (point == null) throw new OptionException("missing_point", name);
        return point;
    }

    private PosOption() {}

    /**
     * Parses {@code x,y,z} into a 3-element {@code int[]} array.
     *
     * @throws OptionException when {@code raw} is not three comma-separated integers
     */
    public static int[] parse(String raw) throws OptionException {
        if (raw == null) throw new OptionException("bad_pos", "");
        String[] parts = raw.trim().split(",", -1);
        if (parts.length != 3) throw new OptionException("bad_pos", raw);
        try {
            int x = Integer.parseInt(parts[0].trim());
            int y = Integer.parseInt(parts[1].trim());
            int z = Integer.parseInt(parts[2].trim());
            return new int[]{x, y, z};
        } catch (NumberFormatException e) {
            throw new OptionException("bad_pos", raw);
        }
    }

    /**
     * Parses {@code x,y,z} into a {@link BlockPos3i}.
     *
     * @throws OptionException when {@code raw} is not three comma-separated integers
     */
    public static BlockPos3i parsePos(String raw) throws OptionException {
        int[] coords = parse(raw);
        return BlockPos3i.of(coords[0], coords[1], coords[2]);
    }
}
