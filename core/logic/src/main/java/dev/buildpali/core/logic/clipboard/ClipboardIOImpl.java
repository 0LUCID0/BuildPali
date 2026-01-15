package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.clipboard.ClipboardIO;
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.Objects;
import java.util.HashMap;

/**
 * Simple in-memory clipboard I/O implementation.
 * This is a placeholder; actual file format support (Schematic, NBT, etc.)
 * would be implemented as separate subclasses.
 */
@SPI
public class ClipboardIOImpl implements ClipboardIO {

    private final String formatId;
    public ClipboardIOImpl(String formatId, String formatName) {
        this.formatId = Objects.requireNonNull(formatId, "formatId cannot be null");
        Objects.requireNonNull(formatName, "formatName cannot be null");
    }

    @Override
    public String getFormatId() {
        return formatId;
    }

    @Override
    public String getFileExtension() {
        return "clipboard";
    }

    @Override
    public void write(ClipboardData data, OutputStream output) throws IOException {
        Objects.requireNonNull(data, "data cannot be null");
        Objects.requireNonNull(output, "output cannot be null");

        output.write((formatId + ":" + data.getMetadata().getName()).getBytes());
    }

    @Override
    public ClipboardData read(InputStream input) throws IOException {
        Objects.requireNonNull(input, "input cannot be null");

        return new SimpleClipboardData("placeholder", new ClipboardImpl(new ClipboardMetadataImpl()));
    }

    /**
     * Simple metadata implementation.
     */
    public static class ClipboardMetadataImpl implements ClipboardMetadata {
        private String name = "Unnamed";
        private String creator = "Unknown";
        private java.time.Instant createdAt = java.time.Instant.now();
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
        public java.time.Instant getCreatedAt() {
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

    private static class SimpleClipboardData implements ClipboardData {
        private final String id;
        private final Clipboard clipboard;

        SimpleClipboardData(String id, Clipboard clipboard) {
            this.id = id;
            this.clipboard = clipboard;
        }

        @Override
        public Clipboard getClipboard() {
            return clipboard;
        }

        @Override
        public ClipboardMetadata getMetadata() {
            return clipboard.getMetadata();
        }

        @Override
        public String getId() {
            return id;
        }
    }
}
