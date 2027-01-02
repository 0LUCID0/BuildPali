package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins what the terrain brushes do to rough ground (random ones with a fixed seed), so moving them onto the shared
 * terrain operations (COMMAND_STRUCTURE_DESIGN 2.9) cannot change a brush stroke.
 */
class TerrainBrushPinTest {

    private final Map<BlockPos3i, Block> world = new HashMap<>();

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

    /** Rough ground 56..64 with stone under dirt under grass, a hole column, a tall pillar and floating blocks. */
    private void ground() {
        world.clear();
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                if (x == 2 && z == -1) continue;
                int h = 56 + Math.floorMod(x * 7 + z * 3, 9);
                if (x == -3 && z == 2) h = 70;
                for (int y = 48; y <= h; y++) {
                    String id = y == h ? "minecraft:grass_block" : y > h - 3 ? "minecraft:dirt" : "minecraft:stone";
                    world.put(BlockPos3i.of(x, y, z), new SimpleBlock(id));
                }
            }
        }
        world.put(BlockPos3i.of(1, 66, 1), new SimpleBlock("minecraft:sand"));
        world.put(BlockPos3i.of(-1, 67, 0), new SimpleBlock("minecraft:gravel"));
        world.put(BlockPos3i.of(0, 68, -2), new SimpleBlock("minecraft:sand"));
    }

    private String digest() throws Exception {
        TreeMap<String, String> sorted = new TreeMap<>();
        for (Map.Entry<BlockPos3i, Block> e : world.entrySet())
            sorted.put(String.format("%03d,%03d,%03d", e.getKey().getX() + 100, e.getKey().getY(), e.getKey().getZ() + 100), e.getValue().getId());
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : sorted.entrySet()) b.append(e.getKey()).append('=').append(e.getValue()).append(';');
        byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(b.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder h = new StringBuilder();
        for (int i = 0; i < 8; i++) h.append(String.format("%02x", d[i]));
        return h.toString();
    }

    private String stroke(Supplier<BrushTool> brush, int x, int y, int z) throws Exception {
        ground();
        String before = digest();
        brush.get().apply(at(BlockPos3i.of(x, y, z)));
        String after = digest();
        assertNotEquals(before, after, "the stroke changed nothing");
        return after;
    }

    private static Block b(String id) { return new SimpleBlock("minecraft:" + id); }

    @Test
    void terrainBrushStrokesStayTheSame() throws Exception {
        String[] got = {
            stroke(() -> new ErosionBrush(5, 3).withRandom(new Random(11)), 0, 60, 0),
            stroke(() -> new FlattenBrush(5, 8), 1, 60, 0),
            stroke(() -> new GravityBrush(4), 0, 64, 0),
            stroke(() -> new MorphBrush(4, 3, 2, 3, 1), 0, 60, 1),
            stroke(() -> MorphBrush.fillGaps(4), -1, 61, 0),
            stroke(() -> new ScatterBrush(5, b("poppy"), 0.4).withRandom(new Random(12)), 0, 60, 0),
            stroke(() -> new ScatterBrush(4, b("moss_block"), 0.8, dev.buildpali.core.logic.edit.terrain.TerrainScatter.Cells.ALL, 4).withRandom(new Random(13)), 0, 60, 0),
            stroke(() -> new LayerBrush(4, b("sand")), 0, 60, 0),
            stroke(() -> new LayerBrush(4, b("grass_block"), b("dirt"), b("stone")), 1, 61, 1),
        };
        // taken after brush footprints moved onto the shared block rule, radius + 0.5 (2026-12-20); the scatter over every cell 2027-01-02, without the old per-cell jitter
        assertEquals("9ce3cdb08efd6657 aa882cc44fa1cc50 22fc7fa600eafcd1 8252bf9246a78a10 698fc2350124a520 "
            + "95c0e09cfd8fbbe4 f1d45082dfbe57d8 2716ca35fed03de9 40aa812949a49a89", String.join(" ", got));
    }
}
