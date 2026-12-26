package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.world.Block;
import net.minecraft.nbt.NbtCompound;

import java.util.Collections;
import java.util.Map;
import java.util.HashMap;

/**
 * Simple platform Block wrapper that carries a block id string and properties map into core logic,
 * plus the block entity's data (chest contents, sign text, ...) exactly as Minecraft wrote it.
 * It used to hold that data as a Map, which lost NBT types on the way back.
 */
public final class PlatformBlock implements Block {
    private final String id;
    private final Map<String, String> properties;
    private final NbtCompound blockEntity;
    private String cachedDataKey;

    public PlatformBlock(String id) { this(id, Collections.emptyMap(), null); }
    public PlatformBlock(String id, Map<String, String> properties) { this(id, properties, null); }
    public PlatformBlock(String id, Map<String, String> properties, NbtCompound blockEntity) {
        this.id = id == null ? "minecraft:air" : id;
        this.properties = properties == null ? Collections.emptyMap() : Collections.unmodifiableMap(new HashMap<>(properties));
        this.blockEntity = blockEntity == null ? null : blockEntity.copy();
    }

    @Override public String getId() { return id; }
    @Override public Map<String, String> getProperties() { return properties; }

    @Override
    public Block withProperty(String name, String value) {
        if (name == null) return this;
        Map<String, String> copy = new HashMap<>(properties);
        if (value == null) copy.remove(name); else copy.put(name, value);
        return new PlatformBlock(this.id, copy, this.blockEntity);
    }

    @Override
    public String getDataKey() {
        if (blockEntity == null || blockEntity.isEmpty()) return null;
        String cached = cachedDataKey;
        if (cached == null) {
            cached = blockEntity.toString();
            cachedDataKey = cached;
        }
        return cached;
    }

    /** Zero-copy presence check for block-entity data. */
    public boolean hasBlockEntityNbt() {
        return blockEntity != null && !blockEntity.isEmpty();
    }

    /** Package-private read-only reference for streaming binary NBT serialization without copying. */
    NbtCompound rawBlockEntityNbt() {
        return blockEntity;
    }

    /** A copy of the block-entity data, or null for blocks without one. */
    public NbtCompound getBlockEntityNbt() {
        return blockEntity == null ? null : blockEntity.copy();
    }
}
