package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class ChangeSetImpl implements ChangeSet {

    private final String description;
    private final String sourceId;
    private final long timestampMillis;
    private final Map<BlockPos3i, BlockChange> blockChanges;
    private final List<EntityChange> entityChanges;

    public ChangeSetImpl(String description, String sourceId) {
        this(description, sourceId, System.currentTimeMillis(), new ConcurrentHashMap<>(), new CopyOnWriteArrayList<>());
    }

    private ChangeSetImpl(String description,
                          String sourceId,
                          long timestampMillis,
                          Map<BlockPos3i, BlockChange> blockChanges,
                          List<EntityChange> entityChanges) {
        this.description = Objects.requireNonNull(description);
        this.sourceId = sourceId != null ? sourceId : "unknown";
        this.timestampMillis = timestampMillis;
        this.blockChanges = blockChanges;
        this.entityChanges = entityChanges;
    }

    public static ChangeSetImpl fromSerialized(String description,
                                               String sourceId,
                                               long timestampMillis,
                                               Map<BlockPos3i, BlockChange> blocks,
                                               List<EntityChange> entities) {
        return new ChangeSetImpl(description, sourceId, timestampMillis,
                new ConcurrentHashMap<>(blocks), new CopyOnWriteArrayList<>(entities));
    }

    public boolean isEmpty() {
        return blockChanges.isEmpty() && entityChanges.isEmpty();
    }

    public void recordBlockChange(BlockPos3i pos, Block before, Block after) {
        // 빠른 경로: 새로운 위치면 putIfAbsent 사용 (락 경합 감소)
        BlockChange newChange = new BlockChange(before, after);
        BlockChange existing = blockChanges.putIfAbsent(pos, newChange);

        if (existing != null) {
            // 이미 변경이 기록됨 - 원래 before 유지, after만 업데이트
            // 같은 위치에 대한 갱신은 드물기 때문에 이 경우만 compute 사용
            blockChanges.compute(pos, (key, oldChange) -> {
                if (oldChange == null) {
                    return newChange;
                }
                return new BlockChange(oldChange.before, after);
            });
        }
    }

    public void recordEntityChange(EntityChange change) {
        entityChanges.add(change);
    }

    public Map<BlockPos3i, BlockChange> getBlockChangesInternal() {
        return blockChanges;
    }

    public List<EntityChange> getEntityChangesInternal() {
        return entityChanges;
    }

    @Override
    public int size() {
        return blockChanges.size();
    }

    @Override
    public void apply(WorldAccess world) {
        blockChanges.forEach((pos, change) -> world.setBlock(pos, change.after));
        entityChanges.forEach(change -> change.apply(world));
    }

    @Override
    public void revert(WorldAccess world) {
        blockChanges.forEach((pos, change) -> world.setBlock(pos, change.before));
        for (int i = entityChanges.size() - 1; i >= 0; i--) {
            entityChanges.get(i).revert(world);
        }
    }

    @Override
    public long getTimestampMillis() {
        return timestampMillis;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public String getSourceId() {
        return sourceId;
    }

    public Region getAffectedRegion() {
        if (blockChanges.isEmpty()) {
            return new SimpleRegion(BlockPos3i.ZERO, BlockPos3i.ZERO);
        }
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos3i pos : blockChanges.keySet()) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        BlockPos3i min = new BlockPos3i(minX, minY, minZ);
        BlockPos3i max = new BlockPos3i(maxX, maxY, maxZ);
        return new SimpleRegion(min, max);
    }

    public static final class BlockChange {
        private final Block before;
        private final Block after;

        BlockChange(Block before, Block after) {
            this.before = before;
            this.after = after;
        }

        public Block getBefore() {
            return before;
        }

        public Block getAfter() {
            return after;
        }
    }

    public static final class EntityChange {
        public enum Type { SPAWN, REMOVE, MODIFY }
        final Type type;
        final EntityData before;
        final EntityData after;

        public EntityChange(Type type, EntityData before, EntityData after) {
            this.type = type;
            this.before = before;
            this.after = after;
        }

        void apply(WorldAccess world) {
            switch (type) {
                case SPAWN:
                    world.spawnEntity(after);
                    break;
                case REMOVE:
                    world.removeEntity(before);
                    break;
                case MODIFY:
                    world.removeEntity(before);
                    world.spawnEntity(after);
                    break;
            }
        }

        void revert(WorldAccess world) {
            switch (type) {
                case SPAWN:
                    world.removeEntity(after);
                    break;
                case REMOVE:
                    world.spawnEntity(before);
                    break;
                case MODIFY:
                    world.removeEntity(after);
                    world.spawnEntity(before);
                    break;
            }
        }
    }

    private static final class SimpleRegion implements Region {
        private final BlockPos3i min;
        private final BlockPos3i max;

        SimpleRegion(BlockPos3i min, BlockPos3i max) {
            this.min = min;
            this.max = max;
        }

        @Override
        public BlockPos3i getMinimumPoint() {
            return min;
        }

        @Override
        public BlockPos3i getMaximumPoint() {
            return max;
        }

        @Override
        public boolean contains(BlockPos3i pos) {
            return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                    && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                    && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
        }

        @Override
        public Iterable<BlockPos3i> positions() {
            List<BlockPos3i> positions = new ArrayList<>();
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        positions.add(new BlockPos3i(x, y, z));
                    }
                }
            }
            return positions;
        }
    }
}
