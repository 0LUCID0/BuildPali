package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.command.syntax.BlockBoxArgument;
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
        return parse(raw, null);
    }

    public static BlockPos3i[] parse(String raw, String playerId) throws OptionException {
        try {
            return BlockBoxArgument.parse(raw, endpoint -> {
                try {
                    return PosOption.parsePos(endpoint, playerId);
                } catch (OptionException e) {
                    if ("missing_point".equals(e.key())) throw e;
                    throw new OptionException("bad_box", raw);
                }
            });
        } catch (IllegalArgumentException invalid) {
            throw new OptionException("bad_box", raw == null ? "" : raw);
        }
    }
}
