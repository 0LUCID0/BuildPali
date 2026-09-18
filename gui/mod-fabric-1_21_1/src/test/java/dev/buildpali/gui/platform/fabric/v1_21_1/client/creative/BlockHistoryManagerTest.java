package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BlockHistoryManager Unit Tests")
class BlockHistoryManagerTest {

    private BlockHistoryManager manager;
    private static Block dummyBlock1;
    private static Block dummyBlock2;
    private static Block dummyBlock3;

    @BeforeAll
    static void setUpAll() {
        try {
            SharedConstants.createGameVersion();
        } catch (Throwable ignored) {}
        try {
            for (java.lang.reflect.Field field : net.minecraft.Bootstrap.class.getDeclaredFields()) {
                if (field.getType() == boolean.class && java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    field.setBoolean(null, true);
                }
            }
        } catch (Throwable ignored) {}
        try {
            java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            sun.misc.Unsafe unsafe = (sun.misc.Unsafe) f.get(null);
            dummyBlock1 = (Block) unsafe.allocateInstance(Block.class);
            dummyBlock2 = (Block) unsafe.allocateInstance(Block.class);
            dummyBlock3 = (Block) unsafe.allocateInstance(Block.class);
        } catch (Throwable t) {
            throw new RuntimeException("Failed to allocate test blocks", t);
        }
    }

    @BeforeEach
    void setUp() {
        manager = new BlockHistoryManager();
    }

    @Test
    @DisplayName("recordUsage: LIFO 순서 보장 및 연속 중복 제거 검증")
    void testRecordUsage() {
        manager.recordUsage(dummyBlock1, "placed");
        manager.recordUsage(dummyBlock1, "placed"); // 연속 동일 블록+액션 중복 무시
        assertEquals(1, manager.getAllHistory().size());

        manager.recordUsage(dummyBlock2, "picked");
        assertEquals(2, manager.getAllHistory().size());
        assertEquals(dummyBlock2, manager.getAllHistory().get(0).block);
        assertEquals("picked", manager.getAllHistory().get(0).action);

        manager.recordUsage(null, "placed"); // null 안전성
        assertEquals(2, manager.getAllHistory().size());
    }

    @Test
    @DisplayName("getRecentBlocks: 중복 없는 고유 블록 목록 및 limit 검증")
    void testGetRecentBlocks() {
        manager.recordUsage(dummyBlock1, "placed");
        manager.recordUsage(dummyBlock2, "placed");
        manager.recordUsage(dummyBlock1, "placed");
        manager.recordUsage(dummyBlock3, "placed");

        List<Block> recent = manager.getRecentBlocks(2);
        assertEquals(2, recent.size());
        assertEquals(dummyBlock3, recent.get(0));
        assertEquals(dummyBlock1, recent.get(1));
    }

    @Test
    @DisplayName("getMostUsedBlocks: 사용 빈도순 정렬 검증")
    void testGetMostUsedBlocks() {
        manager.recordUsage(dummyBlock1, "placed");
        manager.recordUsage(dummyBlock2, "placed");
        manager.recordUsage(dummyBlock1, "picked");
        manager.recordUsage(dummyBlock1, "selected");
        manager.recordUsage(dummyBlock2, "picked");

        List<Block> mostUsed = manager.getMostUsedBlocks(2);
        assertEquals(2, mostUsed.size());
        assertEquals(dummyBlock1, mostUsed.get(0), "가장 많이 사용된 dummyBlock1이 1위여야 함");
        assertEquals(dummyBlock2, mostUsed.get(1));
    }

    @Test
    @DisplayName("핫바 스냅샷: 저장, Undo, Redo, 분기 절단 검증")
    void testHotbarSnapshots() {
        ItemStack[] bar1 = new ItemStack[] { ItemStack.EMPTY, null };
        ItemStack[] bar2 = new ItemStack[] { null, ItemStack.EMPTY };
        ItemStack[] bar3 = new ItemStack[] { ItemStack.EMPTY, ItemStack.EMPTY };

        assertFalse(manager.canUndo());
        assertFalse(manager.canRedo());

        manager.saveHotbarSnapshot(bar1, "Initial");
        assertEquals(1, manager.getHotbarSnapshotCount());
        assertFalse(manager.canUndo());

        manager.saveHotbarSnapshot(bar2, "Modified 1");
        assertTrue(manager.canUndo());
        assertFalse(manager.canRedo());

        // Undo
        BlockHistoryManager.HotbarSnapshot restored1 = manager.undoHotbar();
        assertNotNull(restored1);
        assertEquals("Initial", restored1.description);
        assertTrue(manager.canRedo());

        // Redo
        BlockHistoryManager.HotbarSnapshot restored2 = manager.redoHotbar();
        assertNotNull(restored2);
        assertEquals("Modified 1", restored2.description);

        // Undo 후 새 스냅샷 추가 시 Redo 분기 절단
        manager.undoHotbar();
        manager.saveHotbarSnapshot(bar3, "Branch 2");
        assertEquals(2, manager.getHotbarSnapshotCount());
        assertFalse(manager.canRedo());
        assertEquals("Branch 2", manager.getCurrentSnapshot().description);
    }

    @Test
    @DisplayName("HotbarSnapshot restore: null 및 크기 불일치 안전성 검증")
    void testHotbarSnapshotRestoreSafety() {
        ItemStack[] bar = new ItemStack[] { ItemStack.EMPTY, null };
        BlockHistoryManager.HotbarSnapshot snapshot = new BlockHistoryManager.HotbarSnapshot(bar, "Test");

        ItemStack[] target = new ItemStack[2];
        snapshot.restore(target);
        assertNotNull(target[0]);
        assertEquals(ItemStack.EMPTY, target[0]);
        assertEquals(ItemStack.EMPTY, target[1]);

        // target이 null일 때도 예외 없이 안전
        assertDoesNotThrow(() -> snapshot.restore(null));
    }

    @Test
    @DisplayName("clear: 히스토리 일괄 초기화 검증")
    void testClear() {
        manager.recordUsage(dummyBlock1, "placed");
        manager.saveHotbarSnapshot(new ItemStack[] { ItemStack.EMPTY }, "desc");

        manager.clearHistory();
        manager.clearHotbarHistory();

        assertTrue(manager.getAllHistory().isEmpty());
        assertEquals(0, manager.getHotbarSnapshotCount());
        assertNull(manager.getCurrentSnapshot());
    }
}
