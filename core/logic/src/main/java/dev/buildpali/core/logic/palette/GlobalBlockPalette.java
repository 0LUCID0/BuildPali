package dev.buildpali.core.logic.palette;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * GlobalBlockPalette: Block <-> int id mapping.
 * 블록 ID뿐만 아니라 속성(properties)까지 포함하여 저장한다.
 * 이를 통해 히스토리 undo/redo 시 정확한 블록 상태를 복원할 수 있다.
 */
public final class GlobalBlockPalette {
    private static final AtomicInteger nextId = new AtomicInteger(1); // 0 reserved
    // 키: 블록 ID + 속성을 포함한 전체 상태 문자열
    private static final ConcurrentHashMap<String, Integer> toId = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Integer, Block> toBlock = new ConcurrentHashMap<>();

    private GlobalBlockPalette() {}

    /**
     * Block 객체로부터 팔레트 ID를 얻거나 새로 생성한다.
     * 속성을 포함한 전체 블록 상태가 저장된다.
     */
    public static int getOrCreateId(Block block) {
        if (block == null) {
            return 0;
        }
        String stateKey = createStateKey(block);
        Integer existing = toId.get(stateKey);
        if (existing != null) return existing;

        int id = nextId.getAndIncrement();
        Integer prev = toId.putIfAbsent(stateKey, id);
        if (prev != null) {
            id = prev;
        } else {
            // 전체 Block 객체 저장 (속성 포함)
            toBlock.putIfAbsent(id, block);
        }
        return id;
    }

    /**
     * 블록 ID 문자열만으로 팔레트 ID를 얻거나 생성한다.
     * (하위 호환성을 위해 유지 - 속성 없는 기본 블록)
     */
    public static int getOrCreateId(String canonical) {
        if (canonical == null) {
            return 0;
        }
        Integer existing = toId.get(canonical);
        if (existing != null) return existing;

        int id = nextId.getAndIncrement();
        Integer prev = toId.putIfAbsent(canonical, id);
        if (prev != null) {
            id = prev;
        } else {
            toBlock.putIfAbsent(id, SimpleBlock.of(canonical));
        }
        return id;
    }

    /**
     * 블록 상태를 고유하게 식별하는 키를 생성한다.
     * 예: "minecraft:oak_stairs[facing=north,half=bottom]"
     */
    private static String createStateKey(Block block) {
        // The first Block registered for a key is the one every later placement gets, so
        // blocks carrying data (chest contents, sign text) must not share a key with a
        // plain state, or with each other unless the data is identical.
        String data = block.getDataKey();
        return data == null ? stateKey(block) : stateKey(block) + "|data:" + data;
    }

    private static String stateKey(Block block) {
        Map<String, String> props = block.getProperties();
        if (props == null || props.isEmpty()) {
            return block.getId();
        }

        // 속성을 정렬하여 일관된 키 생성
        List<Map.Entry<String, String>> sortedEntries = new ArrayList<>(props.entrySet());
        sortedEntries.sort(Comparator.comparing(Map.Entry::getKey));

        StringBuilder sb = new StringBuilder(block.getId());
        sb.append('[');
        boolean first = true;
        for (Map.Entry<String, String> entry : sortedEntries) {
            if (!first) sb.append(',');
            sb.append(entry.getKey()).append('=').append(entry.getValue());
            first = false;
        }
        sb.append(']');
        return sb.toString();
    }

    public static int getId(String canonical) {
        Integer v = toId.get(canonical);
        return v == null ? -1 : v;
    }

    public static Block getBlock(int id) {
        return toBlock.get(id);
    }

    private static volatile Block[] snapshot = new Block[0];
    private static volatile int snapshotBlocks = 0;

    /**
     * Every block by id, as an array ({@code blocks()[id]}): what a bulk write indexes, instead of a map lookup (and an
     * Integer) per block. Made again when blocks were added since (an id is taken a moment before its block is stored,
     * so a slot can still be empty: read it with {@link #getBlock} then).
     */
    public static Block[] blocks() {
        Block[] s = snapshot;
        int stored = toBlock.size();
        if (stored == snapshotBlocks && s.length >= nextId.get()) return s;
        int n = nextId.get();
        Block[] fresh = new Block[n];
        for (Map.Entry<Integer, Block> e : toBlock.entrySet()) {
            if (e.getKey() < n) fresh[e.getKey()] = e.getValue();
        }
        snapshot = fresh;
        snapshotBlocks = stored;
        return fresh;
    }

    public static String getCanonical(int id) {
        Block b = toBlock.get(id);
        return b == null ? null : b.getId();
    }

    public static void clear() {
        toId.clear();
        toBlock.clear();
        nextId.set(1);
        snapshot = new Block[0];
        snapshotBlocks = 0;
    }
}

