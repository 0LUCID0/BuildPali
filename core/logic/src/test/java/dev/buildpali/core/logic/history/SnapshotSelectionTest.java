package dev.buildpali.core.logic.history;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** WorldEdit's /snap use, sel, before, after and /tz over BuildPali's named snapshots. */
class SnapshotSelectionTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private static String newPlayer() {
        return UUID.randomUUID().toString();
    }

    private static void save(String player, String name) throws InterruptedException {
        SnapshotManager.save(player, name, "minecraft:overworld", Collections.singletonMap(BlockPos3i.of(0, 0, 0), "minecraft:stone"));
        Thread.sleep(5);   // distinct timestamps
    }

    @Test
    void listedNewestFirstAndRestoreUsesTheChosenOne() throws InterruptedException {
        String p = newPlayer();
        save(p, "a");
        save(p, "b");
        save(p, "c");
        List<SnapshotManager.SnapshotData> byTime = SnapshotManager.byTime(p);
        assertEquals("c", byTime.get(0).name);
        assertEquals("a", byTime.get(2).name);
        assertEquals("c", SnapshotManager.restoreName(p), "nothing chosen: the newest");
        assertTrue(SnapshotManager.select(p, "A"), "names are case-insensitive");
        assertEquals("a", SnapshotManager.restoreName(p));
        assertFalse(SnapshotManager.select(p, "zzz"));
        assertEquals("a", SnapshotManager.restoreName(p), "a failed choice keeps the old one");
        SnapshotManager.delete(p, "a");
        assertEquals("c", SnapshotManager.restoreName(p), "the chosen one deleted: back to the newest");
    }

    @Test
    void beforeAndAfterPickTheNearestOnTheirSide() throws InterruptedException {
        String p = newPlayer();
        save(p, "old");
        long middle = System.currentTimeMillis();
        Thread.sleep(5);
        save(p, "mid");
        save(p, "new");
        assertEquals("old", SnapshotManager.newestBefore(p, middle).name);
        assertEquals("mid", SnapshotManager.oldestAfter(p, middle).name);
        assertNull(SnapshotManager.newestBefore(p, 0));
        assertNull(SnapshotManager.oldestAfter(p, System.currentTimeMillis() + 60_000));
    }

    @Test
    void timesAreReadInThePlayersZone() {
        long now = LocalDateTime.of(2026, 9, 12, 21, 0).atZone(SEOUL).toInstant().toEpochMilli();
        assertEquals(now - 5 * 60_000, SnapshotManager.parseTime("5m", SEOUL, now));
        assertEquals(now - 2 * 3_600_000, SnapshotManager.parseTime("2h ago", SEOUL, now));
        assertEquals(now - 86_400_000L, SnapshotManager.parseTime("1d", SEOUL, now));
        assertEquals(LocalDateTime.of(2026, 9, 12, 14, 30).atZone(SEOUL).toInstant().toEpochMilli(),
            SnapshotManager.parseTime("14:30", SEOUL, now));
        assertEquals(LocalDateTime.of(2026, 9, 12, 9, 5).atZone(SEOUL).toInstant().toEpochMilli(),
            SnapshotManager.parseTime("9:05", SEOUL, now));
        assertEquals(LocalDateTime.of(2026, 9, 1, 0, 0).atZone(SEOUL).toInstant().toEpochMilli(),
            SnapshotManager.parseTime("2026-09-01", SEOUL, now));
        assertEquals(LocalDateTime.of(2026, 9, 1, 8, 15).atOffset(ZoneOffset.UTC).toInstant().toEpochMilli(),
            SnapshotManager.parseTime("2026-09-01 8:15", ZoneOffset.UTC, now));
        assertEquals(-1, SnapshotManager.parseTime("yesterday-ish", SEOUL, now));
        assertEquals(-1, SnapshotManager.parseTime("25:99", SEOUL, now));
    }

    @Test
    void timesAreShownInThePlayersZone() {
        SnapshotManager.SnapshotData d = new SnapshotManager.SnapshotData("x", "minecraft:overworld", Collections.emptyMap(),
            LocalDateTime.of(2026, 9, 12, 12, 0).atOffset(ZoneOffset.UTC).toInstant().toEpochMilli());
        assertEquals("2026-09-12 21:00:00", d.formattedTime(SEOUL));
        assertEquals("2026-09-12 12:00:00", d.formattedTime(ZoneOffset.UTC));
    }
}
