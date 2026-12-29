package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A step made of something only the platform knows (entities, biomes, light levels), with how to write it to a history
 * file, so that it is kept over a restart like a step of blocks.
 */
public interface PlatformChangeSet extends ChangeSet {

    /** The name its reader is registered under. */
    String kind();

    /** Writes what the common part of the file does not: everything but ID, description, source and time. */
    void write(DataOutputStream out) throws IOException;

    /** Reads what {@link PlatformChangeSet#write} wrote. */
    interface Reader {
        PlatformChangeSet read(String id, String description, String sourceId, long time, DataInputStream in) throws IOException;
    }

    /** The readers by kind. */
    final class Kinds {
        private static final Map<String, Reader> READERS = new ConcurrentHashMap<>();

        private Kinds() {}

        public static void register(String kind, Reader reader) {
            READERS.put(kind, reader);
        }

        static Reader of(String kind) {
            return READERS.get(kind);
        }
    }
}
