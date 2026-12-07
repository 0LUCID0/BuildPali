package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.world.BlockPos3i;

/**
 * Parses a bounding box option {@code box=x1,y1,z1..x2,y2,z2} for selection commands so inline box overrides
 * share one format everywhere.
 */
public final class BoxOption {

    private BoxOption() {}

    /**
     * Parses {@code x1,y1,z1..x2,y2,z2} into two block corners.
     *
     * @throws OptionException when {@code raw} is not two integer triples separated by {@code ..}
     */
    public static BlockPos3i[] parse(String raw) throws OptionException {
        if (raw == null) throw new OptionException("bad_box", "");
        String s = raw.trim();
        int dots = s.indexOf("..");
        if (dots < 0 || s.indexOf("..", dots + 2) >= 0) {
            throw new OptionException("bad_box", raw);
        }
        String left = s.substring(0, dots).trim();
        String right = s.substring(dots + 2).trim();
        return new BlockPos3i[]{parsePos(left, raw), parsePos(right, raw)};
    }

    private static BlockPos3i parsePos(String triple, String raw) throws OptionException {
        String[] parts = triple.split(",", -1);
        if (parts.length != 3) throw new OptionException("bad_box", raw);
        try {
            int x = Integer.parseInt(parts[0].trim());
            int y = Integer.parseInt(parts[1].trim());
            int z = Integer.parseInt(parts[2].trim());
            return BlockPos3i.of(x, y, z);
        } catch (NumberFormatException e) {
            throw new OptionException("bad_box", raw);
        }
    }
}
