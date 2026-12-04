package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Checks the recently and most used block lists that the block picker builds from recorded block use.
 */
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
            for (Field field : net.minecraft.Bootstrap.class.getDeclaredFields()) {
                if (field.getType() == boolean.class && Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    field.setBoolean(null, true);
                }
            }
        } catch (Throwable ignored) {}
        try {
            Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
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

    // The hotbar snapshot tests use ItemStack, which needs the game bootstrapped: they run in the
    // editor test harness (creative.hotbar_history) instead of here, where they could never pass.
}
