package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.clipboard.ClipboardMetadata;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Simple metadata implementation.
 */
public class ClipboardMetadataImpl implements ClipboardMetadata {
    private String name = "Unnamed";
    private String creator = "Unknown";
    private Instant createdAt = Instant.now();
    private int blockCount = 0;
    private Map<String, String> properties = new HashMap<>();

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getCreator() {
        return creator;
    }

    @Override
    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public int getBlockCount() {
        return blockCount;
    }

    @Override
    public Map<String, String> getProperties() {
        return properties;
    }

    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public void setCreator(String creator) {
        this.creator = Objects.requireNonNull(creator, "creator");
    }

    public void setBlockCount(int blockCount) {
        this.blockCount = blockCount;
    }
}
