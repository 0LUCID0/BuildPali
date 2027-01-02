package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.edit.operation.BatchQueue;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A cancel typed right after an edit, whose worker has not said yet what it writes through: "no active jobs", and the edit ran to its end. */
class CancelBeforeItBeganTest {

    private final List<String> asked = new ArrayList<>();
    private final PlayerWorkQueue jobs = new PlayerWorkQueue(UUID.randomUUID().toString());
    private final AtomicBoolean ended = new AtomicBoolean();
    private PlayerWorkQueue.Slot slot;

    private void begin(String label) {
        jobs.startJob(JobFootprint.UNKNOWN, label, -1, s -> slot = s);
    }

    private void register() {
        BatchQueue queue = (BatchQueue) Proxy.newProxyInstance(BatchQueue.class.getClassLoader(), new Class<?>[]{BatchQueue.class}, (p, m, a) -> {
            asked.add(m.getName());
            return m.getName().equals("cancel") ? (Object) true : m.getName().equals("stop") ? (Object) 0 : null;
        });
        jobs.register("job", slot, ended, null, queue);
    }

    @Test
    void theEditIsCancelledAsItRegisters() {
        begin("set");
        assertEquals(new PlayerWorkQueue.Ended(1, 0, 0, 0), jobs.endCurrent(false));
        assertTrue(asked.isEmpty());
        register();
        assertEquals("cancel", asked.get(0));
        assertTrue(ended.get());
        slot.release();
    }

    @Test
    void aStopToo() {
        begin("set");
        assertEquals(new PlayerWorkQueue.Ended(1, 0, 0, 0), jobs.endAll(true));
        register();
        assertEquals("stop", asked.get(0));
        slot.release();
    }

    @Test
    void endingAllDropsUnstartedCommandsButNeverTheTakeBack() {
        for (boolean keep : new boolean[]{false, true}) {
            List<String> ran = new ArrayList<>();
            begin("undo"); // holds admission while the other jobs wait
            try {
                for (String label : List.of("cancel", "undo", "redo", "set")) {
                    jobs.startJob(JobFootprint.UNKNOWN, label, -1, next -> {
                        ran.add(label);
                        next.release();
                    });
                }
                assertEquals(new PlayerWorkQueue.Ended(0, 3, 2, 0), jobs.endAll(keep));
                assertEquals(0, jobs.endAll(!keep).waiting());
            } finally {
                slot.release();
            }
            assertEquals(List.of("cancel"), ran);
        }
    }

    @Test
    void anUndoRunsToItsEnd() {
        begin("undo");
        assertEquals(new PlayerWorkQueue.Ended(0, 0, 1, 0), jobs.endCurrent(false));
        register();
        assertEquals(new PlayerWorkQueue.Ended(0, 0, 1, 0), jobs.endCurrent(false));
        assertTrue(asked.isEmpty());
        assertFalse(ended.get());
        slot.release();
    }

    @Test
    void oneThatRegisteredIsCancelledAtOnceAndOneThatEndedIsNone() {
        begin("set");
        register();
        assertEquals(new PlayerWorkQueue.Ended(1, 0, 0, 0), jobs.endCurrent(false));
        assertEquals("cancel", asked.get(0));
        jobs.unregister("job");
        slot.release();
        assertEquals(new PlayerWorkQueue.Ended(0, 0, 0, 0), jobs.endCurrent(false));
    }
}
