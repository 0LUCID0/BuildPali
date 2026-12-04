package dev.buildpali.core.logic.history;
import java.util.Map;


import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that an edit session refuses changes before begin() and hands committed changes on to its change set.
 */
class EditSessionImplTest {

    private EditSessionImpl session;
    private TestWorld world;

    @BeforeEach
    void setUp() {
        world = new TestWorld();
        // EditSessionImpl now expects (id, world, sourceId)
        session = new EditSessionImpl("test", world, "test-source");
    }

    @Test
    void recordChange_requiresBegin() {
        assertThrows(IllegalStateException.class, () ->
                session.recordChange(new BlockPos3i(0, 0, 0), block("before"), block("after")));
    }

    @Test
    void toChangeSet_returnsRecordedChanges() {
        session.begin();
        session.recordChange(new BlockPos3i(0, 0, 0), block("before"), block("after"));
        session.commit();
        ChangeSet cs = session.toChangeSet("desc");
        assertEquals("desc", cs.getDescription());
        // ChangeSet interface doesn't expose getAffectedRegion(); cast to implementation for test
        if (cs instanceof ChangeSetImpl) {
            ChangeSetImpl impl = (ChangeSetImpl) cs;
            assertTrue(impl.getAffectedRegion().contains(new BlockPos3i(0, 0, 0)));
        } else {
            fail("ChangeSet is not of expected implementation type");
        }
    }

    private static Block block(String id) {
        return new Block() {
            @Override
            public String getId() { return id; }
            @Override
            public Map<String, String> getProperties() { return Collections.<String, String>emptyMap(); }
            @Override
            public Block withProperty(String name, String value) { return this; }
        };
    }

    private static final class TestWorld implements WorldAccess {
        @Override public String getWorldName() { return "test"; }
        @Override public Block getBlock(BlockPos3i pos) { return block("air"); }
        @Override public void setBlock(BlockPos3i pos, Block block) { }
        @Override public void flush() { }
        @Override public void spawnEntity(EntityData data) { }
        @Override public void removeEntity(EntityData data) { }
        // keep implementations minimal for tests
    }
}
