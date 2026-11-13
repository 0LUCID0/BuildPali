package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 히스토리 및 핫바 타임머신
 *
 * 기능 5: History & Undo
 * - 최근 사용한 블록을 최신순으로 모아 표시
 * - Ctrl+Z를 통해 핫바 상태를 이전으로 되돌림
 */
public class BlockHistoryManager {

    private static final int MAX_HISTORY = 100;
    private static final int MAX_HOTBAR_SNAPSHOTS = 20;

    // 사용 히스토리 (최근 사용한 블록)
    private final LinkedList<HistoryEntry> usageHistory = new LinkedList<>();

    // 핫바 스냅샷 히스토리
    private final LinkedList<HotbarSnapshot> hotbarHistory = new LinkedList<>();
    private int currentHotbarIndex = -1;

    public static class HistoryEntry {
        public final Block block;
        public final long timestamp;
        public final String action; // "placed", "picked", "selected"

        public HistoryEntry(Block block, String action) {
            this.block = block;
            this.timestamp = System.currentTimeMillis();
            this.action = action;
        }
    }

    public static class HotbarSnapshot {
        public final ItemStack[] items;
        public final long timestamp;
        public final String description;

        public HotbarSnapshot(ItemStack[] items, String description) {
            this.items = new ItemStack[items.length];
            for (int i = 0; i < items.length; i++) {
                this.items[i] = (items[i] != null && !items[i].isEmpty()) ? items[i].copy() : ItemStack.EMPTY;
            }
            this.timestamp = System.currentTimeMillis();
            this.description = description;
        }

        /**
         * 핫바 복원
         */
        public void restore(ItemStack[] targetHotbar) {
            if (targetHotbar == null) return;
            for (int i = 0; i < Math.min(items.length, targetHotbar.length); i++) {
                targetHotbar[i] = (items[i] != null && !items[i].isEmpty()) ? items[i].copy() : ItemStack.EMPTY;
            }
        }
    }

    /**
     * 블록 사용 기록 추가
     */
    public void recordUsage(Block block, String action) {
        if (block == null) return;

        // 중복 제거 (같은 블록이 연속으로 기록되는 것 방지)
        if (!usageHistory.isEmpty()) {
            HistoryEntry last = usageHistory.getFirst();
            if (last.block == block && last.action.equals(action)) {
                return; // 중복 무시
            }
        }

        usageHistory.addFirst(new HistoryEntry(block, action));

        // 최대 크기 유지
        while (usageHistory.size() > MAX_HISTORY) {
            usageHistory.removeLast();
        }
    }

    /**
     * 최근 사용한 블록 가져오기
     */
    public List<Block> getRecentBlocks(int limit) {
        Set<Block> uniqueBlocks = new LinkedHashSet<>();

        for (HistoryEntry entry : usageHistory) {
            uniqueBlocks.add(entry.block);
            if (uniqueBlocks.size() >= limit) break;
        }

        return new ArrayList<>(uniqueBlocks);
    }

    /**
     * 전체 히스토리 가져오기
     */
    public List<HistoryEntry> getAllHistory() {
        return new ArrayList<>(usageHistory);
    }

    /**
     * 히스토리 지우기
     */
    public void clearHistory() {
        usageHistory.clear();
    }

    /**
     * 핫바 스냅샷 저장
     */
    public void saveHotbarSnapshot(ItemStack[] hotbar, String description) {
        if (hotbar == null) return;

        // 현재 위치 이후의 히스토리 제거 (새 분기 생성)
        while (hotbarHistory.size() > currentHotbarIndex + 1) {
            hotbarHistory.removeLast();
        }

        HotbarSnapshot snapshot = new HotbarSnapshot(hotbar, description);
        hotbarHistory.addLast(snapshot);
        currentHotbarIndex = hotbarHistory.size() - 1;

        // 최대 크기 유지
        while (hotbarHistory.size() > MAX_HOTBAR_SNAPSHOTS) {
            hotbarHistory.removeFirst();
            currentHotbarIndex--;
        }
    }

    /**
     * 핫바 실행 취소 (Undo)
     */
    public HotbarSnapshot undoHotbar() {
        if (currentHotbarIndex > 0) {
            currentHotbarIndex--;
            return hotbarHistory.get(currentHotbarIndex);
        }
        return null;
    }

    /**
     * 핫바 재실행 (Redo)
     */
    public HotbarSnapshot redoHotbar() {
        if (currentHotbarIndex < hotbarHistory.size() - 1) {
            currentHotbarIndex++;
            return hotbarHistory.get(currentHotbarIndex);
        }
        return null;
    }

    /**
     * 현재 핫바 스냅샷 가져오기
     */
    public HotbarSnapshot getCurrentSnapshot() {
        if (currentHotbarIndex >= 0 && currentHotbarIndex < hotbarHistory.size()) {
            return hotbarHistory.get(currentHotbarIndex);
        }
        return null;
    }

    /**
     * 핫바 히스토리 목록 가져오기
     */
    public List<HotbarSnapshot> getHotbarHistory() {
        return new ArrayList<>(hotbarHistory);
    }

    /**
     * 핫바 스냅샷 개수 가져오기
     */
    public int getHotbarSnapshotCount() {
        return hotbarHistory.size();
    }

    /**
     * 특정 시점으로 이동
     */
    public HotbarSnapshot jumpToSnapshot(int index) {
        if (index >= 0 && index < hotbarHistory.size()) {
            currentHotbarIndex = index;
            return hotbarHistory.get(currentHotbarIndex);
        }
        return null;
    }

    /**
     * Undo 가능 여부
     */
    public boolean canUndo() {
        return currentHotbarIndex > 0;
    }

    /**
     * Redo 가능 여부
     */
    public boolean canRedo() {
        return currentHotbarIndex < hotbarHistory.size() - 1;
    }

    /**
     * 핫바 히스토리 지우기
     */
    public void clearHotbarHistory() {
        hotbarHistory.clear();
        currentHotbarIndex = -1;
    }

    /**
     * 통계: 가장 많이 사용한 블록
     */
    public List<Block> getMostUsedBlocks(int limit) {
        Map<Block, Integer> usageCount = new HashMap<>();

        for (HistoryEntry entry : usageHistory) {
            usageCount.put(entry.block, usageCount.getOrDefault(entry.block, 0) + 1);
        }

        return usageCount.entrySet().stream()
            .sorted((e1, e2) -> Integer.compare(e2.getValue(), e1.getValue()))
            .limit(limit)
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());
    }
}

