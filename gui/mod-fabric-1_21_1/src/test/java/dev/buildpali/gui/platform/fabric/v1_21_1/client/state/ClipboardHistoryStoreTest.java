package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import net.minecraft.SharedConstants;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ClipboardHistoryStore Dimensions & Retention Tests")
class ClipboardHistoryStoreTest {

    @BeforeAll
    static void setUpAll() {
        SharedConstants.createGameVersion();
    }

    @BeforeEach
    void setUp() {
        ClipboardHistoryStore.clear();
    }

    @Test
    @DisplayName("음수 좌표계 블록들의 AABB 치수(w, h, d)가 정확히 산출되어야 한다")
    void testNegativeCoordinatesDimensionCalculation() {
        Map<BlockPos, Integer> blocks = new HashMap<>();
        // -10 ~ -5 (width = 6), 60 ~ 62 (height = 3), -20 ~ -17 (depth = 4)
        blocks.put(new BlockPos(-10, 60, -20), 1);
        blocks.put(new BlockPos(-5, 62, -17), 1);

        ClipboardHistoryStore.push(blocks);

        var entries = ClipboardHistoryStore.getEntries();
        assertEquals(1, entries.size());

        var entry = entries.get(0);
        assertEquals(6, entry.width());
        assertEquals(3, entry.height());
        assertEquals(4, entry.depth());
        assertEquals(2, entry.blockCount());
        assertNotNull(entry.formattedTime());
        assertTrue(entry.formattedTime().matches("\\d{2}:\\d{2}:\\d{2}"));
    }

    @Test
    @DisplayName("최대 보관 개수(12개) 초과 시 오래된 스냅샷부터 FIFO 축출되어야 한다")
    void testMaxEntriesRetention() {
        for (int i = 0; i < 15; i++) {
            Map<BlockPos, Integer> blocks = new HashMap<>();
            blocks.put(new BlockPos(i, 0, 0), i);
            ClipboardHistoryStore.push(blocks);
        }

        var entries = ClipboardHistoryStore.getEntries();
        assertEquals(12, entries.size());
        // 최신 항목이 0번 인덱스에 있어야 함 (i=14)
        assertEquals(1, entries.get(0).blockCount());
    }
}
