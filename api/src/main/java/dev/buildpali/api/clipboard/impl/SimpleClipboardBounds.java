package dev.buildpali.api.clipboard.impl;

import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Objects;

/**
 * ClipboardBounds 인터페이스의 표준 불변 구현체.
 *
 * <p>모든 모듈에서 ClipboardBounds가 필요할 때 이 클래스를 사용한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public final class SimpleClipboardBounds implements ClipboardBounds {

    /** 빈 영역 (0, 0, 0) */
    public static final SimpleClipboardBounds EMPTY = new SimpleClipboardBounds(
        BlockPos3i.ZERO, BlockPos3i.ZERO
    );

    private final BlockPos3i min;
    private final BlockPos3i max;

    /**
     * 최소/최대 좌표로 생성한다.
     *
     * @param min 최소 좌표
     * @param max 최대 좌표
     */
    public SimpleClipboardBounds(BlockPos3i min, BlockPos3i max) {
        this.min = Objects.requireNonNull(min, "min cannot be null");
        this.max = Objects.requireNonNull(max, "max cannot be null");
    }

    /**
     * 두 좌표에서 자동으로 min/max를 계산하여 생성한다.
     *
     * @param pos1 첫 번째 좌표
     * @param pos2 두 번째 좌표
     * @return SimpleClipboardBounds 인스턴스
     */
    public static SimpleClipboardBounds of(BlockPos3i pos1, BlockPos3i pos2) {
        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());
        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());

        return new SimpleClipboardBounds(
            BlockPos3i.of(minX, minY, minZ),
            BlockPos3i.of(maxX, maxY, maxZ)
        );
    }

    /**
     * 좌표 목록에서 경계를 계산한다.
     *
     * @param positions 좌표 목록
     * @return SimpleClipboardBounds 인스턴스
     */
    public static SimpleClipboardBounds fromPositions(Iterable<BlockPos3i> positions) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        boolean hasAny = false;

        for (BlockPos3i pos : positions) {
            hasAny = true;
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }

        if (!hasAny) {
            return EMPTY;
        }

        return new SimpleClipboardBounds(
            BlockPos3i.of(minX, minY, minZ),
            BlockPos3i.of(maxX, maxY, maxZ)
        );
    }

    @Override
    public BlockPos3i getMin() {
        return min;
    }

    @Override
    public BlockPos3i getMax() {
        return max;
    }

    /**
     * 영역의 너비 (X축)를 반환한다.
     */
    public int getWidth() {
        return max.getX() - min.getX() + 1;
    }

    /**
     * 영역의 높이 (Y축)를 반환한다.
     */
    public int getHeight() {
        return max.getY() - min.getY() + 1;
    }

    /**
     * 영역의 깊이 (Z축)를 반환한다.
     */
    public int getDepth() {
        return max.getZ() - min.getZ() + 1;
    }

    /**
     * 영역의 총 블록 수를 반환한다.
     */
    public long getVolume() {
        return (long) getWidth() * getHeight() * getDepth();
    }

    /**
     * 좌표가 영역 내에 있는지 확인한다.
     */
    public boolean contains(BlockPos3i pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
            && pos.getY() >= min.getY() && pos.getY() <= max.getY()
            && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    /**
     * 빈 영역인지 확인한다.
     */
    public boolean isEmpty() {
        return this == EMPTY || (min.equals(BlockPos3i.ZERO) && max.equals(BlockPos3i.ZERO));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof SimpleClipboardBounds)) return false;
        SimpleClipboardBounds other = (SimpleClipboardBounds) obj;
        return min.equals(other.min) && max.equals(other.max);
    }

    @Override
    public int hashCode() {
        return 31 * min.hashCode() + max.hashCode();
    }

    @Override
    public String toString() {
        return "ClipboardBounds[" + min + " -> " + max + "]";
    }
}

