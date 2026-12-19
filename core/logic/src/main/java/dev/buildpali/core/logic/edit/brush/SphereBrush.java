package dev.buildpali.core.logic.edit.brush;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.identity.Player;


import dev.buildpali.api.edit.brush.Brush;
import dev.buildpali.api.edit.brush.BrushContext;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.Objects;
import java.util.Map;
import java.util.Collections;

/**
 * Simple sphere brush implementation.
 * Modifies all blocks within a sphere radius.
 */
public class SphereBrush implements Brush {

    private final String id;
    private final int radius;

    public SphereBrush(String id, int radius) {
        this.id = Objects.requireNonNull(id, "id");
        if (radius < 1) {
            throw new IllegalArgumentException("radius must be >= 1");
        }
        this.radius = radius;
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public void apply(BrushContext context) {
        Objects.requireNonNull(context, "context");
        BlockPos3i center = context.getTargetBlock();
        WorldAccess world = context.getWorld();
        Pattern pattern = context.getPattern();
        Region region = context.getRegion();

        // Create PatternContext from BrushContext
        long seed = dev.buildpali.core.logic.edit.pattern.PositionRandom.freshSeed();
        PatternContext patternCtx = new PatternContext() {
            @Override
            public WorldAccess getWorld() {
                return context.getWorld();
            }

            @Override
            public Region getRegion() {
                return context.getRegion();
            }

            @Override
            public Player getPlayer() {
                return context.getPlayer();
            }

            @Override
            public long getSeed() {
                return seed;
            }

            @Override
            public Map<String, Object> getParameters() {
                return Collections.emptyMap();
            }
        };

        long radiusSq = BlockSampling.reachSquared(radius);
        for (int x = center.getX() - radius; x <= center.getX() + radius; x++) {
            for (int y = center.getY() - radius; y <= center.getY() + radius; y++) {
                for (int z = center.getZ() - radius; z <= center.getZ() + radius; z++) {
                    BlockPos3i pos = new BlockPos3i(x, y, z);
                    int dx = x - center.getX();
                    int dy = y - center.getY();
                    int dz = z - center.getZ();
                    if (dx * dx + dy * dy + dz * dz > radiusSq) {
                        continue;
                    }
                    if (!region.contains(pos)) {
                        continue;
                    }
                    Block current = world.getBlock(pos);
                    Block replacement = pattern.apply(patternCtx, pos, current);
                    if (replacement != null && !replacement.equals(current)) {
                        world.setBlock(pos, replacement);
                    }
                }
            }
        }
    }

    public int getRadius() {
        return radius;
    }
}
