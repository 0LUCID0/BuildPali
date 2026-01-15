package dev.buildpali.api.clipboard.impl;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Clipboard 인터페이스의 표준 불변 구현체.
 *
 * <p>모든 모듈에서 Clipboard가 필요할 때 이 클래스를 사용한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public final class SimpleClipboard implements Clipboard {

    private final Map<BlockPos3i, Block> blocks;
    private final BlockPos3i origin;
    private final ClipboardBounds bounds;
    private final ClipboardMetadata metadata;

    /**
     * 블록 맵과 원점으로 생성한다.
     *
     * @param blocks 블록 맵 (position -> block)
     * @param origin 원점
     */
    public SimpleClipboard(Map<BlockPos3i, Block> blocks, BlockPos3i origin) {
        this(blocks, origin, null, null);
    }

    /**
     * 전체 정보로 생성한다.
     *
     * @param blocks 블록 맵
     * @param origin 원점
     * @param name 클립보드 이름
     * @param creator 생성자
     */
    public SimpleClipboard(Map<BlockPos3i, Block> blocks, BlockPos3i origin,
                           String name, String creator) {
        this.blocks = Collections.unmodifiableMap(new LinkedHashMap<>(blocks));
        this.origin = origin != null ? origin : BlockPos3i.ZERO;
        this.bounds = SimpleClipboardBounds.fromPositions(blocks.keySet());
        this.metadata = new SimpleMetadata(
            name != null ? name : "Clipboard",
            creator != null ? creator : "BuildPali",
            Instant.now(),
            blocks.size()
        );
    }

    /**
     * 블록 ID 맵에서 생성한다 (편의 메서드).
     *
     * @param blockIds 블록 ID 맵 (position -> blockId)
     * @param origin 원점
     * @return SimpleClipboard 인스턴스
     */
    public static SimpleClipboard fromBlockIds(Map<BlockPos3i, String> blockIds, BlockPos3i origin) {
        Map<BlockPos3i, Block> blocks = new LinkedHashMap<>();
        for (Map.Entry<BlockPos3i, String> entry : blockIds.entrySet()) {
            blocks.put(entry.getKey(), SimpleBlock.of(entry.getValue()));
        }
        return new SimpleClipboard(blocks, origin);
    }

    @Override
    public ClipboardBounds getBounds() {
        return bounds;
    }

    @Override
    public BlockPos3i getOrigin() {
        return origin;
    }

    @Override
    public Clipboard withOrigin(BlockPos3i newOrigin) {
        return new SimpleClipboard(blocks, newOrigin, metadata.getName(), metadata.getCreator());
    }

    @Override
    public ClipboardMetadata getMetadata() {
        return metadata;
    }

    @Override
    public Stream<ClipboardBlockEntry> streamBlocks() {
        return blocks.entrySet().stream()
            .map(e -> new ClipboardBlockEntry(e.getKey(), e.getValue()));
    }

    @Override
    public int getBlockCount() {
        return blocks.size();
    }

    /**
     * 특정 위치의 블록을 가져온다.
     *
     * @param pos 위치
     * @return Block 또는 null
     */
    public Block getBlock(BlockPos3i pos) {
        return blocks.get(pos);
    }

    /**
     * 블록 맵을 반환한다.
     *
     * @return 불변 블록 맵
     */
    public Map<BlockPos3i, Block> getBlocks() {
        return blocks;
    }

    // ===== Inner Classes =====

    private static final class SimpleMetadata implements ClipboardMetadata {
        private final String name;
        private final String creator;
        private final Instant createdAt;
        private final int blockCount;

        SimpleMetadata(String name, String creator, Instant createdAt, int blockCount) {
            this.name = name;
            this.creator = creator;
            this.createdAt = createdAt;
            this.blockCount = blockCount;
        }

        @Override
        public String getName() { return name; }

        @Override
        public String getCreator() { return creator; }

        @Override
        public Instant getCreatedAt() { return createdAt; }

        @Override
        public int getBlockCount() { return blockCount; }

        @Override
        public Map<String, String> getProperties() { return Collections.emptyMap(); }
    }
}

