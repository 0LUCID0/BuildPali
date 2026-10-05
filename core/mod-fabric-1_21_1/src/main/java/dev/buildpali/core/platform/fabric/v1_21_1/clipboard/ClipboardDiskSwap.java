package dev.buildpali.core.platform.fabric.v1_21_1.clipboard;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Handles saving and loading clipboard records to and from compressed disk files.
 */
public class ClipboardDiskSwap {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-clipboard");

    private final Path swapDirectory;

    public ClipboardDiskSwap(Path swapDirectory) {
        this.swapDirectory = swapDirectory;
        try {
            Files.createDirectories(swapDirectory);
        } catch (IOException e) {
            LOG.error("Could not create the clipboard swap folder {}", swapDirectory, e);
        }
    }

    public Path getSwapFile(String playerId) {
        return swapDirectory.resolve(playerId + ".clip.gz");
    }

    public void swapToDisk(String playerId, PlayerClipboardRecord data) {
        try (DataOutputStream dos = new DataOutputStream(
                new GZIPOutputStream(Files.newOutputStream(getSwapFile(playerId))))) {

            // Write palette
            dos.writeInt(data.palette.length);
            for (String s : data.palette) {
                dos.writeUTF(s);
            }

            // Write positions and indices
            dos.writeInt(data.positions.length);
            for (int i = 0; i < data.positions.length; i++) {
                dos.writeLong(data.positions[i]);
                dos.writeInt(data.paletteIndices[i]);
            }

            data.blockCount = data.positions.length;

        } catch (IOException e) {
            LOG.error("Could not write the clipboard of {} to disk", playerId, e);
        }
    }

    public void loadFromDisk(String playerId, PlayerClipboardRecord data) {
        Path file = getSwapFile(playerId);
        if (!Files.exists(file)) return;

        try (DataInputStream dis = new DataInputStream(
                new GZIPInputStream(Files.newInputStream(file)))) {

            // Read palette
            int paletteSize = dis.readInt();
            data.palette = new String[paletteSize];
            for (int i = 0; i < paletteSize; i++) {
                data.palette[i] = dis.readUTF();
            }

            // Read positions and indices
            int count = dis.readInt();
            data.positions = new long[count];
            data.paletteIndices = new int[count];
            for (int i = 0; i < count; i++) {
                data.positions[i] = dis.readLong();
                data.paletteIndices[i] = dis.readInt();
            }

        } catch (IOException e) {
            LOG.error("Could not read the clipboard of {} from disk", playerId, e);
        }
    }

    public void deleteSwapFile(String playerId) {
        try {
            Files.deleteIfExists(getSwapFile(playerId));
        } catch (IOException failure) {
            LOG.debug("Could not delete the clipboard swap file of {}", playerId, failure);
        }
    }
}
