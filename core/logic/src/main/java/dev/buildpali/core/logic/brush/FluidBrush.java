package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.util.Map;
import java.util.Locale;

/**
 * Fluid ball (Axiom's): a sphere of fluid. {@code water} fills the air in the sphere with
 * water sources and waterlogs the blocks that can hold water (stairs, slabs, fences...);
 * {@code lava} fills air with lava; {@code drain} empties the sphere of water and lava and
 * dries waterlogged blocks. With placement physics off (BP's default) the fluid stays as put.
 */
public class FluidBrush extends AbstractBrush implements BrushTool {

    public enum Kind { WATER, LAVA, DRAIN }

    private static final Block WATER = new SimpleBlock("minecraft:water");
    private static final Block LAVA = new SimpleBlock("minecraft:lava");

    private final Kind kind;

    public FluidBrush(int radius, Kind kind) {
        this.size = Math.max(1, radius);
        this.kind = kind == null ? Kind.WATER : kind;
    }

    /** "water", "lava" or "drain" (anything else: water). */
    public static FluidBrush fromSpec(int radius, String spec) {
        String s = spec == null ? "" : spec.trim().toLowerCase(Locale.ROOT);
        Kind k = "lava".equals(s) ? Kind.LAVA : "drain".equals(s) ? Kind.DRAIN : Kind.WATER;
        return new FluidBrush(radius, k);
    }

    @Override
    public String getBrushId() {
        return "fluid";
    }

    @Override
    public String getDisplayName() {
        return "Fluid Ball";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i c = context.getTargetPos();
        int r = size;
        double r2 = BlockSampling.reachSquared(r);
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if ((double) x * x + (double) y * y + (double) z * z > r2) continue;
                    BlockPos3i p = BlockPos3i.of(c.getX() + x, c.getY() + y, c.getZ() + z);
                    if (!context.isWithinBounds(p)) continue;
                    Block cur = context.getBlock(p);
                    Block next = change(cur);
                    if (next != cur) context.setBlock(p, next);
                }
            }
        }
    }

    /** What {@code cur} becomes; {@code cur} itself when nothing changes, null for air. */
    private Block change(Block cur) {
        boolean air = SculptSnapshot.isAir(cur);
        String id = cur == null ? "minecraft:air" : cur.getId();
        Map<String, String> props = cur == null ? null : cur.getProperties();
        String logged = props == null ? null : props.get("waterlogged");
        switch (kind) {
            case WATER:
                if (air) return WATER;
                if ("false".equals(logged)) return cur.withProperty("waterlogged", "true");
                return cur;
            case LAVA:
                return air ? LAVA : cur;
            default: // DRAIN
                if (id.endsWith(":water") || id.endsWith(":lava")) return null;
                if ("true".equals(logged)) return cur.withProperty("waterlogged", "false");
                return cur;
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) ((4.0 / 3.0) * Math.PI * size * size * size);
    }

    @Override
    public Block getMaterial() {
        return kind == Kind.LAVA ? LAVA : kind == Kind.WATER ? WATER : null;
    }

    @Override
    public void setMaterial(Block block) {
        // the fluid comes from the kind
    }

    @Override
    public BrushTool copy() {
        return new FluidBrush(size, kind);
    }
}
