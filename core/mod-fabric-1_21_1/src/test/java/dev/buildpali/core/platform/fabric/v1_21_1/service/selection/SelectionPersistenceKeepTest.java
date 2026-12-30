package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;

/** Which saved selections are kept: players' only, saved within the keep time, the newest up to the cap. */
class SelectionPersistenceKeepTest {

    static final long NOW = 1_800_000_000_000L;
    static final long DAY = 24L * 60 * 60 * 1000;

    static SelectionStorage.PersistedSelection at(long ts) {
        return new SelectionStorage.PersistedSelection(BlockPos3i.of(1, 2, 3), BlockPos3i.of(4, 5, 6), null, null, null, ts);
    }

    @Test
    void dropsTheStorageEntryAndOldOnes() {
        Map<String, SelectionStorage.PersistedSelection> all = new HashMap<>();
        String fresh = UUID.randomUUID().toString(), edge = UUID.randomUUID().toString(), old = UUID.randomUUID().toString();
        all.put(fresh, at(NOW - DAY));
        all.put(edge, at(NOW - 30 * DAY));          // exactly the keep time: kept
        all.put(old, at(NOW - 30 * DAY - 1));       // a millisecond past: dropped
        all.put("__storage__", at(NOW));            // not a player
        var kept = SelectionPersistenceService.kept(all, NOW);
        assertEquals(Set.of(fresh, edge), kept.keySet());
        assertSame(all.get(fresh), kept.get(fresh));
    }

    @Test
    void keepsTheNewestUpToTheCap() {
        Map<String, SelectionStorage.PersistedSelection> all = new HashMap<>();
        int n = SelectionPersistenceService.KEEP_MAX + 50;
        String newest = null, oldest = null;
        for (int i = 0; i < n; i++) {
            String id = UUID.randomUUID().toString();
            all.put(id, at(NOW - i * 1000L));
            if (i == 0) newest = id;
            if (i == n - 1) oldest = id;
        }
        var kept = SelectionPersistenceService.kept(all, NOW);
        assertEquals(SelectionPersistenceService.KEEP_MAX, kept.size());
        assertTrue(kept.containsKey(newest));
        assertFalse(kept.containsKey(oldest));
        long cut = NOW - (SelectionPersistenceService.KEEP_MAX - 1) * 1000L;   // the oldest kept
        for (var e : kept.values()) assertTrue(e.getTimestampMs() >= cut);
    }
}
