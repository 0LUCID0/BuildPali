package dev.buildpali.api.command.syntax;

import dev.buildpali.api.world.BlockPos3i;

/** Encodes and reads inclusive block coordinates used by editor commands and offline previews. */
public final class BlockBoxArgument {
    private BlockBoxArgument() {}

    public static String singleBlockSet(String material, int x, int y, int z) {
        String pos = x + "," + y + "," + z;
        return "/bp edit set " + material + " box=" + pos + ".." + pos;
    }

    public static BlockPos3i[] parse(String raw) {
        return parse(raw, endpoint -> parsePos(endpoint, raw));
    }

    @FunctionalInterface
    public interface Endpoint<E extends Exception> {
        BlockPos3i resolve(String endpoint) throws E;
    }

    public static <E extends Exception> BlockPos3i[] parse(String raw, Endpoint<E> endpoint) throws E {
        if (raw == null) throw new IllegalArgumentException("Missing box");
        String s = raw.trim();
        int dots = s.indexOf("..");
        if (dots < 0 || s.indexOf("..", dots + 2) >= 0) {
            throw new IllegalArgumentException("Invalid box: " + raw);
        }
        String left = s.substring(0, dots).trim();
        String right = s.substring(dots + 2).trim();
        return new BlockPos3i[]{endpoint.resolve(left), endpoint.resolve(right)};
    }

    private static BlockPos3i parsePos(String triple, String raw) {
        String[] parts = triple.split(",", -1);
        if (parts.length != 3) throw new IllegalArgumentException("Invalid box: " + raw);
        try {
            int x = Integer.parseInt(parts[0].trim());
            int y = Integer.parseInt(parts[1].trim());
            int z = Integer.parseInt(parts[2].trim());
            return BlockPos3i.of(x, y, z);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid box: " + raw);
        }
    }
}
