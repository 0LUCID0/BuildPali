package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.api.world.Vector3f;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies lossless binary round-trip of compressed sections, sparse cells, properties, dataKey SNBT, and entities.
 */
class BinaryChangeSetCodecTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private static final Block STONE = SimpleBlock.of("minecraft:stone");

    /** A compound with a change of another kind inside is kept in memory; it used to be tried on disk and logged as an error. */
    @Test
    void aCompoundIsWrittenOnlyWhenEveryPartCanBe() {
        ChangeSet blocks = new ChangeSetImpl("blocks", "p1");
        ChangeSet other = new ChangeSet() {
            @Override public int size() { return 1; }
            @Override public void apply(dev.buildpali.api.io.WorldAccess world) { }
            @Override public void revert(dev.buildpali.api.io.WorldAccess world) { }
            @Override public long getTimestampMillis() { return 0; }
            @Override public String getDescription() { return "entity"; }
            @Override public String getSourceId() { return "p1"; }
            @Override public String getId() { return "other"; }
        };
        assertTrue(BinaryChangeSetCodec.supports(new CompoundChangeSet("both", "p1", Collections.singletonList(blocks))));
        assertFalse(BinaryChangeSetCodec.supports(new CompoundChangeSet("both", "p1", Arrays.asList(blocks, other))));
        assertFalse(BinaryChangeSetCodec.supports(new CompoundChangeSet("nested", "p1",
                Collections.singletonList(new CompoundChangeSet("both", "p1", Arrays.asList(blocks, other))))));
    }

    @Test
    void roundTripsAllCompressedSectionEncodingsSparseCellsAndDataKey(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("all-kinds.bph");
        ChangeSetImpl cs = new ChangeSetImpl("multi-encoding", "player-a");

        // Uniform-to-uniform section (sx=0, sy=0, sz=0)
        cs.recordSectionUniform(0, 0, 0, new Block[]{ AIR }, null, STONE);

        // RLE-to-uniform section (sx=1, sy=0, sz=0)
        Block oakStairs = SimpleBlock.of("minecraft:oak_stairs", Collections.singletonMap("facing", "east"));
        short[] rleIdx = new short[4096];
        Arrays.fill(rleIdx, 0, 2048, (short) 1);
        cs.recordSectionUniform(1, 0, 0, new Block[]{ AIR, oakStairs }, rleIdx, STONE);

        // Byte-indexed high-frequency pattern (sx=2, sy=0, sz=0): alternating indices so RLE is rejected -> rawBytes
        Block granite = SimpleBlock.of("minecraft:granite");
        Block andesite = SimpleBlock.of("minecraft:andesite");
        short[] byteIdx = new short[4096];
        for (int i = 0; i < 4096; i++) {
            byteIdx[i] = (short) (i % 3);
        }
        cs.recordSection(2, 0, 0, new Block[]{ AIR }, null, new Block[]{ AIR, granite, andesite }, byteIdx);

        // Short-indexed (> 256 palette entries) (sx=3, sy=0, sz=0) -> rawShorts
        Block[] bigPal = new Block[300];
        for (int i = 0; i < bigPal.length; i++) {
            bigPal[i] = SimpleBlock.of("minecraft:wool_" + i);
        }
        short[] shortIdx = new short[4096];
        for (int i = 0; i < 4096; i++) {
            shortIdx[i] = (short) (i % bigPal.length);
        }
        cs.recordSection(3, 0, 0, bigPal, shortIdx, new Block[]{ STONE }, null);

        // Sparse cells including block-entity SNBT dataKey and properties
        Map<String, String> chestProps = new HashMap<String, String>();
        chestProps.put("facing", "north");
        chestProps.put("type", "single");
        Block chestBefore = SimpleBlock.of("minecraft:chest", chestProps, "{id:\"minecraft:chest\",Items:[{Slot:0b}]}");
        cs.recordBlockChange(new BlockPos3i(200, 70, -15), chestBefore, oakStairs);

        // Entity change with nested NBT map/list/arrays
        Map<String, Object> nbt = new HashMap<String, Object>();
        nbt.put("Health", Float.valueOf(20.0f));
        nbt.put("Tags", Arrays.asList("bench", "test"));
        nbt.put("Weights", new int[]{ 1, 2, 3 });
        EntityData entity = new TestEntityData("minecraft:armor_stand",
                new Vector3f(10.5f, 64.0f, -2.25f), new Vector3f(0f, 0.1f, 0f), nbt);
        cs.recordEntityChange(new ChangeSetImpl.EntityChange(ChangeSetImpl.EntityChange.Type.SPAWN, null, entity));

        BinaryChangeSetCodec.write(file, cs);
        ChangeSet loadedRaw = BinaryChangeSetCodec.read(file);
        assertTrue(loadedRaw instanceof ChangeSetImpl);
        ChangeSetImpl loaded = (ChangeSetImpl) loadedRaw;

        assertEquals(cs.getId(), loaded.getId());
        assertEquals(cs.getDescription(), loaded.getDescription());
        assertEquals(cs.getSourceId(), loaded.getSourceId());
        assertEquals(4, loaded.recordedSectionCount());
        assertEquals(cs.size(), loaded.size());

        ChangeSetImpl.BlockChange chestLoaded = loaded.getBlockChangesInternal().get(new BlockPos3i(200, 70, -15));
        assertNotNull(chestLoaded);
        assertEquals("minecraft:chest", chestLoaded.getBefore().getId());
        assertEquals("north", chestLoaded.getBefore().getProperties().get("facing"));
        assertEquals("{id:\"minecraft:chest\",Items:[{Slot:0b}]}", chestLoaded.getBefore().getDataKey());
        assertEquals("east", chestLoaded.getAfter().getProperties().get("facing"));

        assertEquals(1, loaded.getEntityChangesInternal().size());
        ChangeSetImpl.EntityChange ec = loaded.getEntityChangesInternal().get(0);
        assertEquals(ChangeSetImpl.EntityChange.Type.SPAWN, ec.type);
        assertEquals("minecraft:armor_stand", ec.after.getEntityType());
        assertEquals(Float.valueOf(20.0f), ec.after.getNbtData().get("Health"));
        assertArrayEquals(new int[]{ 1, 2, 3 }, (int[]) ec.after.getNbtData().get("Weights"));
    }

    @Test
    void roundTripsManySparseCellsInRecordOrderAcrossFarAndNegativeCoordinates(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("sparse.bph");
        ChangeSetImpl cs = new ChangeSetImpl("sparse", "player-a");
        Block dirt = SimpleBlock.of("minecraft:dirt");
        java.util.Random rnd = new java.util.Random(7);
        int n = 20_000;
        BlockPos3i[] at = new BlockPos3i[n];
        for (int i = 0; i < n; i++) {
            // runs of neighbours, then jumps far away and below zero, so key deltas go both ways
            at[i] = i % 50 == 0
                ? new BlockPos3i(rnd.nextInt(60_000_000) - 30_000_000, rnd.nextInt(384) - 64, rnd.nextInt(60_000_000) - 30_000_000)
                : new BlockPos3i(at[i - 1].getX(), at[i - 1].getY() + 1, at[i - 1].getZ());
            if (cs.getBlockChangesInternal().containsKey(at[i])) continue;
            cs.recordBlockChange(at[i], i % 3 == 0 ? STONE : AIR, i % 2 == 0 ? dirt : STONE);
        }
        BlockChangeTable.Snapshot before = cs.tableInternal().snapshot();

        BinaryChangeSetCodec.write(file, cs);
        ChangeSetImpl loaded = (ChangeSetImpl) BinaryChangeSetCodec.read(file);

        BlockChangeTable.Snapshot after = loaded.tableInternal().snapshot();
        assertEquals(before.size, after.size);
        for (int i = 0; i < before.size; i++) {
            assertEquals(before.keyAt(i), after.keyAt(i), "key order at " + i);
            assertEquals(before.palette[before.beforeAt(i)].getId(), after.palette[after.beforeAt(i)].getId());
            assertEquals(before.palette[before.afterAt(i)].getId(), after.palette[after.afterAt(i)].getId());
        }
    }

    @Test
    void roundTripsCompoundChangeSet(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("compound.bph");
        ChangeSetImpl c1 = new ChangeSetImpl("step-1", "src");
        c1.recordBlockChange(new BlockPos3i(1, 2, 3), AIR, STONE);
        ChangeSetImpl c2 = new ChangeSetImpl("step-2", "src");
        c2.recordSectionUniform(0, 1, 0, new Block[]{ AIR }, null, STONE);
        CompoundChangeSet compound = new CompoundChangeSet("AI Build", "src", Arrays.<ChangeSet>asList(c1, c2));

        BinaryChangeSetCodec.write(file, compound);
        ChangeSet loaded = BinaryChangeSetCodec.read(file);
        assertTrue(loaded instanceof CompoundChangeSet);
        CompoundChangeSet loadedCompound = (CompoundChangeSet) loaded;
        assertEquals(compound.getId(), loadedCompound.getId());
        assertEquals("AI Build", loadedCompound.getDescription());
        assertEquals(4097, loadedCompound.size());
        assertEquals(2, loadedCompound.getChildren().size());
    }

    private static final class TestEntityData implements EntityData {
        private final String entityType;
        private final Vector3f pos;
        private final Vector3f vel;
        private final Map<String, Object> nbt;

        TestEntityData(String entityType, Vector3f pos, Vector3f vel, Map<String, Object> nbt) {
            this.entityType = entityType;
            this.pos = pos;
            this.vel = vel;
            this.nbt = nbt;
        }

        @Override public String getEntityType() { return entityType; }
        @Override public Vector3f getPosition() { return pos; }
        @Override public Vector3f getVelocity() { return vel; }
        @Override public Map<String, Object> getNbtData() { return nbt; }
        @Override public EntityData withNbt(Object nbtData) { return this; }
    }
}
