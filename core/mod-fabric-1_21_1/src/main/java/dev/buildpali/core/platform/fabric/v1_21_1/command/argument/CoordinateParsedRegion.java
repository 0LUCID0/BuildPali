package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import dev.buildpali.api.region.CuboidRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Region parsed from explicit 6-coordinate values (x1, y1, z1, x2, y2, z2).
 */
public class CoordinateParsedRegion implements RegionArgumentType.ParsedRegion {
    private final int x1, y1, z1, x2, y2, z2;

    public CoordinateParsedRegion(int x1, int y1, int z1, int x2, int y2, int z2) {
        this.x1 = x1; this.y1 = y1; this.z1 = z1;
        this.x2 = x2; this.y2 = y2; this.z2 = z2;
    }

    @Override
    public Region resolve(ServerCommandSource source) {
        return new CuboidRegion(
            new BlockPos3i(x1, y1, z1),
            new BlockPos3i(x2, y2, z2)
        );
    }
}
