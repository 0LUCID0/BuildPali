package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the clipboard ghost preview store: defensive copies, clipboard kept apart from drag previews, null input and
 * clearing.
 */
@DisplayName("ClipboardGhostStore Unit Tests")
class ClipboardGhostStoreTest {

    @BeforeEach
    @AfterEach
    void cleanStore() {
        ClipboardGhostStore.clear();
    }

    @Test
    @DisplayName("setBlocks: 방어적 복사(Immutability) 및 원본 수정 격리 검증")
    void testDefensiveCopy() {
        Map<BlockPos, Integer> input = new HashMap<>();
        BlockPos pos1 = new BlockPos(0, 0, 0);
        input.put(pos1, 10);

        ClipboardGhostStore.setBlocks(input, true);
        assertTrue(ClipboardGhostStore.hasBlocks());
        assertEquals(1, ClipboardGhostStore.getBlocks().size());

        // 원본 맵을 변경해도 스토어 맵에 영향이 없어야 함
        input.put(new BlockPos(1, 1, 1), 20);
        assertEquals(1, ClipboardGhostStore.getBlocks().size(), "외부 맵 수정이 스토어에 전파되지 않아야 함");

        // getBlocks() 반환 맵은 불변이어야 함
        assertThrows(UnsupportedOperationException.class, () -> {
            ClipboardGhostStore.getBlocks().put(new BlockPos(2, 2, 2), 30);
        });
    }

    @Test
    @DisplayName("setBlocks: 드래그 스냅샷과 클립보드 맵의 독립성 검증")
    void testClipboardVsDragSeparation() {
        Map<BlockPos, Integer> clipMap = Map.of(new BlockPos(0, 0, 0), 1);
        Map<BlockPos, Integer> dragMap = Map.of(new BlockPos(5, 5, 5), 2);

        ClipboardGhostStore.setBlocks(clipMap, true);
        ClipboardGhostStore.setBlocks(dragMap, false);

        assertEquals(1, ClipboardGhostStore.getBlocks().size());
        assertEquals(1, ClipboardGhostStore.getDragBlocks().size());
        assertTrue(ClipboardGhostStore.getBlocks().containsKey(new BlockPos(0, 0, 0)));
        assertTrue(ClipboardGhostStore.getDragBlocks().containsKey(new BlockPos(5, 5, 5)));
    }

    @Test
    @DisplayName("null 및 빈 맵 입력 시 NPE 없이 안전하게 초기화")
    void testNullAndEmptyInput() {
        ClipboardGhostStore.setBlocks(null, true);
        assertNotNull(ClipboardGhostStore.getBlocks());
        assertFalse(ClipboardGhostStore.hasBlocks());

        ClipboardGhostStore.setBlocks(Map.of(), false);
        assertNotNull(ClipboardGhostStore.getDragBlocks());
        assertTrue(ClipboardGhostStore.getDragBlocks().isEmpty());
    }

    @Test
    @DisplayName("clear: 클립보드 및 드래그 스토어 일괄 초기화 검증")
    void testClear() {
        ClipboardGhostStore.setBlocks(Map.of(new BlockPos(1, 2, 3), 4), true);
        ClipboardGhostStore.setBlocks(Map.of(new BlockPos(4, 5, 6), 7), false);

        assertTrue(ClipboardGhostStore.hasBlocks());
        assertFalse(ClipboardGhostStore.getDragBlocks().isEmpty());

        ClipboardGhostStore.clear();

        assertFalse(ClipboardGhostStore.hasBlocks());
        assertTrue(ClipboardGhostStore.getBlocks().isEmpty());
        assertTrue(ClipboardGhostStore.getDragBlocks().isEmpty());
    }
}
