package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import net.minecraft.util.math.BlockPos;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 클립보드 스냅샷 히스토리 저장소 (ClipboardHistoryStore)
 *
 * <p>사용자가 복사(Copy), 잘라내기(Cut), 블루프린트 로드 등을 수행할 때 생성되는
 * 클립보드 블록 맵 스냅샷을 최대 12개까지 보관하여 언제든 이전 클립을 복원하거나
 * 조준점 위치에 바로 붙여넣을 수 있도록 관리합니다.</p>
 */
public final class ClipboardHistoryStore {

    public record ClipboardEntry(
            long timestamp,
            String formattedTime,
            int width,
            int height,
            int depth,
            int blockCount,
            Map<BlockPos, Integer> blocks
    ) {}

    private static final int MAX_ENTRIES = 12;
    private static final List<ClipboardEntry> ENTRIES = new CopyOnWriteArrayList<>();

    private ClipboardHistoryStore() {}

    public static void push(Map<BlockPos, Integer> blocks) {
        if (blocks == null || blocks.isEmpty()) return;

        int w = 0, h = 0, d = 0;
        for (BlockPos p : blocks.keySet()) {
            w = Math.max(w, p.getX() + 1);
            h = Math.max(h, p.getY() + 1);
            d = Math.max(d, p.getZ() + 1);
        }

        long now = System.currentTimeMillis();
        String timeStr = new SimpleDateFormat("HH:mm:ss").format(new Date(now));

        // 복제하여 저장
        Map<BlockPos, Integer> copy = Collections.unmodifiableMap(new HashMap<>(blocks));
        ClipboardEntry entry = new ClipboardEntry(now, timeStr, w, h, d, blocks.size(), copy);

        ENTRIES.add(0, entry);
        while (ENTRIES.size() > MAX_ENTRIES) {
            ENTRIES.remove(ENTRIES.size() - 1);
        }
    }

    public static List<ClipboardEntry> getEntries() {
        return Collections.unmodifiableList(ENTRIES);
    }

    public static void clear() {
        ENTRIES.clear();
    }
}
