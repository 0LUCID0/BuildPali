package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks one click of the smooth brush on a hill: a lone bump goes, the hill keeps its volume and height (the old brush
 * rounded every average down and lowered the ground on each click), and grass stays a single layer on top.
 */
class SmoothBrushTest {

    private final Map<BlockPos3i, Block> world = new HashMap<>();

    private BrushTool.BrushContext at(final BlockPos3i target) {
        return new BrushTool.BrushContext() {
            @Override public String getPlayerId() { return "test"; }
            @Override public BlockPos3i getTargetPos() { return target; }
            @Override public RayTraceResult.Direction getHitFace() { return RayTraceResult.Direction.UP; }
            @Override public boolean isPrimaryAction() { return true; }
            @Override public void setBlock(BlockPos3i pos, Block block) {
                if (block == null || Block.isAirId(block.getId())) world.remove(pos); else world.put(pos, block);
            }
            @Override public void setBlock(BlockPos3i pos) { }
            @Override public Block getBlock(BlockPos3i pos) { Block b = world.get(pos); return b != null ? b : new SimpleBlock("minecraft:air"); }
            @Override public boolean isWithinBounds(BlockPos3i pos) { return pos.getY() >= 0 && pos.getY() < 120; }
            @Override public void sendMessage(String message) { }
        };
    }

    /** A cone-shaped hill (peak 70 at the origin, 60 at its foot) of dirt with grass on top, plus one lone bump. */
    private void hill() {
        world.clear();
        for (int x = -12; x <= 12; x++) {
            for (int z = -12; z <= 12; z++) {
                int h = 60 + (int) Math.round(Math.max(0, 10 - Math.hypot(x, z)));
                for (int y = 50; y <= h; y++) put(x, y, z, y == h ? "grass_block" : "dirt");
            }
        }
        put(3, height(3, 0) + 1, 0, "grass_block");
    }

    private void put(int x, int y, int z, String id) { world.put(BlockPos3i.of(x, y, z), new SimpleBlock("minecraft:" + id)); }

    private int height(int x, int z) {
        for (int y = 119; y >= 0; y--) if (world.containsKey(BlockPos3i.of(x, y, z))) return y;
        return -1;
    }

    @Test
    void oneClickRemovesTheBumpAndKeepsTheHill() {
        hill();
        int bumpTop = height(3, 0);
        int before = world.size();
        int peak = height(0, 0);
        new SmoothBrush(8).apply(at(BlockPos3i.of(0, peak, 0)));
        assertEquals(bumpTop - 1, height(3, 0), "the lone bump is gone");
        assertTrue(height(0, 0) >= peak - 1, "the peak stays: " + peak + " -> " + height(0, 0));
        assertTrue(Math.abs(world.size() - before) <= Math.max(2, before / 100), "volume " + before + " -> " + world.size());
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                int h = height(x, z);
                assertEquals("minecraft:grass_block", world.get(BlockPos3i.of(x, h, z)).getId(), "grass on top at " + x + "," + z);
                assertEquals("minecraft:dirt", world.get(BlockPos3i.of(x, h - 1, z)).getId(), "one grass layer at " + x + "," + z);
            }
        }
    }

    @Test
    void theRadiusIsClampedSoTheSmoothingNeverRefuses() {
        hill();
        new SmoothBrush(500).apply(at(BlockPos3i.of(0, 70, 0)));
        assertEquals(SmoothBrush.MAX_RADIUS, new SmoothBrush(500).getSize());
    }
}
