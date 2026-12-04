package dev.buildpali.core.logic.history;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.Vector3f;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that a change set grows its affected region to every recorded block and keeps entity changes beside block changes.
 */
class ChangeSetImplTest {

    private ChangeSetImpl changeSet;
    private Block blockBefore;
    private Block blockAfter;
    private BlockPos3i testPos;

    @BeforeEach
    void setUp() {
        // ChangeSetImpl now requires description and sourceId
        changeSet = new ChangeSetImpl("Test change", "test-source");
        blockBefore = block("before");
        blockAfter = block("after");
        testPos = new BlockPos3i(0, 0, 0);
    }

    @Test
    void testChangeSetDescription() {
        assertEquals("Test change", changeSet.getDescription());
    }

    @Test
    void testRecordChangeUpdatesRegion() {
        changeSet.recordBlockChange(testPos, blockBefore, blockAfter);
        assertTrue(changeSet.getAffectedRegion().contains(testPos));
    }

    @Test
    void testGetAffectedRegionBounds() {
        BlockPos3i pos1 = new BlockPos3i(-1, 5, 3);
        BlockPos3i pos2 = new BlockPos3i(4, 10, 8);
        changeSet.recordBlockChange(pos1, blockBefore, blockAfter);
        changeSet.recordBlockChange(pos2, blockBefore, blockAfter);
        final Region region = changeSet.getAffectedRegion();
        assertEquals(pos1, region.getMinimumPoint());
        assertEquals(pos2, region.getMaximumPoint());
    }

    @Test
    void testTimestampMillisWithinRange() {
        long beforeTime = System.currentTimeMillis();
        ChangeSetImpl newChangeSet = new ChangeSetImpl("Timed change", "src");
        long afterTime = System.currentTimeMillis();
        long timestamp = newChangeSet.getTimestampMillis();
        assertTrue(timestamp >= beforeTime && timestamp <= afterTime);
    }

    @Test
    void testEntityRecordingAffectsApplyUndo() {
        changeSet.recordEntityChange(new ChangeSetImpl.EntityChange(ChangeSetImpl.EntityChange.Type.SPAWN, null, entity("spawn")));
        changeSet.recordEntityChange(new ChangeSetImpl.EntityChange(ChangeSetImpl.EntityChange.Type.REMOVE, entity("remove"), null));
        changeSet.recordEntityChange(new ChangeSetImpl.EntityChange(ChangeSetImpl.EntityChange.Type.MODIFY, entity("before"), entity("after")));
        assertFalse(changeSet.isEmpty());
    }

    @Test
    void getBlockChangesExposesEntries() {
        changeSet.recordBlockChange(testPos, blockBefore, blockAfter);
        assertEquals(1, changeSet.getBlockChangesInternal().size());
    }

    @Test
    void getEntityChangesExposesEntries() {
        changeSet.recordEntityChange(new ChangeSetImpl.EntityChange(ChangeSetImpl.EntityChange.Type.SPAWN, null, entity("spawn")));
        assertEquals(1, changeSet.getEntityChangesInternal().size());
    }

    private static Block block(String id) {
        return new Block() {
            @Override public String getId() { return id; }
            @Override public Map<String, String> getProperties() { return Collections.<String, String>emptyMap(); }
            @Override public Block withProperty(String name, String value) { return this; }
        };
    }

    private static EntityData entity(String id) {
        return new EntityData() {
            @Override public String getEntityType() { return id; }
            @Override public Vector3f getPosition() { return new Vector3f(0,0,0); }
            @Override public Vector3f getVelocity() { return new Vector3f(0,0,0); }
            @Override public Map<String, Object> getNbtData() { return Collections.<String, Object>emptyMap(); }
            @Override public EntityData withNbt(Object nbtData) { return this; }
        };
    }
}
