package dev.buildpali.core.logic.history;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.api.world.Vector3f;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON-based ChangeSet serializer for history persistence.
 * Java 8 compatible implementation.
 */
class JsonChangeSetSerializer implements ChangeSetSerializer {

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    @Override
    public void append(Path file, ChangeSet changeSet, boolean undo) throws IOException {
        HistoryFile history = readFile(file);
        if (history == null) {
            history = new HistoryFile();
        }

        SerializedChange serialized = SerializedChange.from(changeSet);
        if (undo) {
            history.undoStack.add(serialized);
        } else {
            history.redoStack.add(serialized);
        }

        writeFile(file, history);
    }

    @Override
    public ChangeSet poll(Path file, boolean undo) throws IOException {
        HistoryFile history = readFile(file);
        if (history == null) {
            return null;
        }

        List<SerializedChange> stack = undo ? history.undoStack : history.redoStack;
        if (stack.isEmpty()) {
            return null;
        }

        SerializedChange change = stack.remove(stack.size() - 1);
        writeFile(file, history);

        return change.toChangeSet();
    }

    private HistoryFile readFile(Path file) throws IOException {
        if (!Files.exists(file)) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return gson.fromJson(reader, HistoryFile.class);
        }
    }

    private void writeFile(Path file, HistoryFile history) throws IOException {
        Files.createDirectories(file.getParent());
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            gson.toJson(history, writer);
        }
    }

    // ========== Data classes (Java 8 compatible) ==========

    private static class HistoryFile {
        List<SerializedChange> undoStack = new ArrayList<>();
        List<SerializedChange> redoStack = new ArrayList<>();
    }

    private static class SerializedChange {
        String id;
        String description;
        String sourceId;
        long timestamp;
        List<BlockEntry> blocks;
        List<EntityEntry> entities;

        SerializedChange(String id, String description, String sourceId, long timestamp,
                         List<BlockEntry> blocks, List<EntityEntry> entities) {
            this.id = id;
            this.description = description;
            this.sourceId = sourceId;
            this.timestamp = timestamp;
            this.blocks = blocks;
            this.entities = entities;
        }

        static SerializedChange from(ChangeSet changeSet) {
            ChangeSetImpl impl = (ChangeSetImpl) changeSet;

            List<BlockEntry> blockEntries = new ArrayList<>();
            for (Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange> entry : impl.getBlockChangesInternal().entrySet()) {
                blockEntries.add(BlockEntry.from(entry.getKey(), entry.getValue().getBefore(), entry.getValue().getAfter()));
            }

            List<EntityEntry> entityEntries = new ArrayList<>();
            for (ChangeSetImpl.EntityChange ec : impl.getEntityChangesInternal()) {
                entityEntries.add(EntityEntry.from(ec));
            }

            return new SerializedChange(
                    impl.getId(),
                    impl.getDescription(),
                    impl.getSourceId(),
                    impl.getTimestampMillis(),
                    blockEntries,
                    entityEntries
            );
        }

        ChangeSet toChangeSet() {
            Map<BlockPos3i, ChangeSetImpl.BlockChange> blockMap = new HashMap<>();
            for (BlockEntry entry : blocks) {
                blockMap.put(entry.pos, new ChangeSetImpl.BlockChange(
                        entry.before.toBlock(),
                        entry.after.toBlock()
                ));
            }

            List<ChangeSetImpl.EntityChange> entityList = new ArrayList<>();
            for (EntityEntry entry : entities) {
                entityList.add(entry.toEntityChange());
            }

            return ChangeSetImpl.fromSerialized(id, description, sourceId, timestamp, blockMap, entityList);
        }
    }

    private static class BlockEntry {
        BlockPos3i pos;
        BlockSnapshot before;
        BlockSnapshot after;

        BlockEntry(BlockPos3i pos, BlockSnapshot before, BlockSnapshot after) {
            this.pos = pos;
            this.before = before;
            this.after = after;
        }

        static BlockEntry from(BlockPos3i pos, Block before, Block after) {
            return new BlockEntry(pos, BlockSnapshot.from(before), BlockSnapshot.from(after));
        }
    }

    private static class BlockSnapshot {
        String id;
        Map<String, String> properties;

        BlockSnapshot(String id, Map<String, String> properties) {
            this.id = id;
            this.properties = properties;
        }

        static BlockSnapshot from(Block block) {
            if (block == null) {
                return null;
            }
            return new BlockSnapshot(block.getId(), block.getProperties());
        }

        Block toBlock() {
            if (id == null) {
                return null;
            }
            return SimpleBlock.of(id, properties != null ? properties : new HashMap<>());
        }
    }

    private static class EntityEntry {
        String type; // ADD, REMOVE, MODIFY
        EntitySnapshot before;
        EntitySnapshot after;

        EntityEntry(String type, EntitySnapshot before, EntitySnapshot after) {
            this.type = type;
            this.before = before;
            this.after = after;
        }

        static EntityEntry from(ChangeSetImpl.EntityChange change) {
            return new EntityEntry(
                    change.type.name(),
                    EntitySnapshot.from(change.before),
                    EntitySnapshot.from(change.after)
            );
        }

        ChangeSetImpl.EntityChange toEntityChange() {
            return new ChangeSetImpl.EntityChange(
                    ChangeSetImpl.EntityChange.Type.valueOf(type),
                    before != null ? before.toEntity() : null,
                    after != null ? after.toEntity() : null
            );
        }
    }

    private static class EntitySnapshot {
        String entityType;
        double[] position;
        double[] velocity;
        Map<String, Object> nbt;

        EntitySnapshot(String entityType, double[] position, double[] velocity, Map<String, Object> nbt) {
            this.entityType = entityType;
            this.position = position;
            this.velocity = velocity;
            this.nbt = nbt;
        }

        static EntitySnapshot from(EntityData data) {
            if (data == null) {
                return null;
            }
            double[] pos = {data.getPosition().getX(), data.getPosition().getY(), data.getPosition().getZ()};
            double[] vel = {data.getVelocity().getX(), data.getVelocity().getY(), data.getVelocity().getZ()};
            return new EntitySnapshot(data.getEntityType(), pos, vel, data.getNbtData());
        }

        EntityData toEntity() {
            return new SimpleEntity(entityType, position, velocity, nbt);
        }
    }

    // ========== Simple implementations ==========


    private static final class SimpleEntity implements EntityData {
        private final String type;
        private final double[] pos;
        private final double[] vel;
        private final Map<String, Object> nbt;

        SimpleEntity(String type, double[] pos, double[] vel, Map<String, Object> nbt) {
            this.type = type;
            this.pos = pos;
            this.vel = vel;
            this.nbt = nbt;
        }

        @Override
        public String getEntityType() {
            return type;
        }

        @Override
        public Vector3f getPosition() {
            return new Vector3f((float) pos[0], (float) pos[1], (float) pos[2]);
        }

        @Override
        public Vector3f getVelocity() {
            return new Vector3f((float) vel[0], (float) vel[1], (float) vel[2]);
        }

        @Override
        public Map<String, Object> getNbtData() {
            return nbt;
        }

        @Override
        @SuppressWarnings("unchecked")
        public EntityData withNbt(Object nbtData) {
            Map<String, Object> newNbt = nbtData instanceof Map ? (Map<String, Object>) nbtData : nbt;
            return new SimpleEntity(type, pos, vel, newNbt);
        }
    }
}

