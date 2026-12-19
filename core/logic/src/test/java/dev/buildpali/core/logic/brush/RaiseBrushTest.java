package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins what the raise and lower brushes do to uneven ground, so moving them onto the shared terrain operation
 * (COMMAND_STRUCTURE_DESIGN 2.9) cannot change a brush stroke.
 */
class RaiseBrushTest {

    private final Map<BlockPos3i, Block> world = new java.util.HashMap<>();

    private BrushTool.BrushContext at(final BlockPos3i target) {
        return new BrushTool.BrushContext() {
            @Override public String getPlayerId() { return "test"; }
            @Override public BlockPos3i getTargetPos() { return target; }
            @Override public RayTraceResult.Direction getHitFace() { return RayTraceResult.Direction.UP; }
            @Override public boolean isPrimaryAction() { return true; }
            @Override public void setBlock(BlockPos3i pos, Block block) { if (block == null) world.remove(pos); else world.put(pos, block); }
            @Override public void setBlock(BlockPos3i pos) { }
            @Override public Block getBlock(BlockPos3i pos) { Block b = world.get(pos); return b != null ? b : new SimpleBlock("minecraft:air"); }
            @Override public boolean isWithinBounds(BlockPos3i pos) { return pos.getY() >= 0 && pos.getY() < 80; }
            @Override public void sendMessage(String message) { }
        };
    }

    /** Ground 58..64 high in a rough pattern, a grass top, a hole column and one column too high for the window. */
    private void ground() {
        world.clear();
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                if (x == 2 && z == -1) continue;                       // a column with nothing in it
                int h = 58 + Math.floorMod(x * 7 + z * 3, 7);
                if (x == -3 && z == 2) h = 70;                         // above the brush's search window
                for (int y = 50; y <= h; y++) world.put(BlockPos3i.of(x, y, z), new SimpleBlock(y == h ? "minecraft:grass_block" : "minecraft:dirt"));
            }
        }
    }

    private String print() {
        StringBuilder b = new StringBuilder();
        TreeMap<String, String> sorted = new TreeMap<>();
        for (Map.Entry<BlockPos3i, Block> e : world.entrySet())
            sorted.put(String.format("%03d,%03d,%03d", e.getKey().getX() + 100, e.getKey().getY(), e.getKey().getZ() + 100), e.getValue().getId());
        for (Map.Entry<String, String> e : sorted.entrySet()) b.append(e.getKey()).append('=').append(e.getValue()).append(';');
        return b.toString();
    }

    private static String digest(String s) throws Exception {
        byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder h = new StringBuilder();
        for (int i = 0; i < 8; i++) h.append(String.format("%02x", d[i]));
        return h.toString();
    }

    @Test
    void raiseAndLowerStrokesStayTheSame() throws Exception {
        ground();
        String untouched = digest(print());
        new RaiseBrush(4, 3).apply(at(BlockPos3i.of(0, 61, 0)));
        String raised = digest(print());
        ground();
        new RaiseBrush(5, -2).apply(at(BlockPos3i.of(1, 60, -1)));
        String lowered = digest(print());
        assertNotEquals(untouched, raised);
        assertNotEquals(untouched, lowered);
        // taken after brush footprints moved onto the shared block rule, radius + 0.5 (2026-12-20)
        assertEquals("deb2f39fa677f91d c32c02048c082368", raised + " " + lowered);
    }

    @Test
    void raiseCopiesTheTopBlockUpward() {
        ground();
        new RaiseBrush(1, 2).apply(at(BlockPos3i.of(0, 61, 0)));
        int h = 58 + Math.floorMod(0, 7);
        assertEquals("minecraft:grass_block", world.get(BlockPos3i.of(0, h + 2, 0)).getId());
        assertNull(world.get(BlockPos3i.of(0, h + 3, 0)));
    }
}
