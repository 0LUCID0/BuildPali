package dev.buildpali.io.platform.fabric.v1_21_1.format;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.ClipboardIO;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import dev.buildpali.core.logic.clipboard.StoredClipboardData;
import dev.buildpali.io.logic.schematic.LegacySchematicFormat;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * {@code .schematic}, read only: newer files under that name are Sponge schematics, older ones MCEdit's numeric-id
 * format, mapped to today's blocks by {@link LegacySchematicFormat}.
 */
public final class LegacySchematicIO implements ClipboardIO {

    @Override public String getFormatId() { return "schematic"; }
    @Override public String getFileExtension() { return "schematic"; }
    @Override public boolean canWrite() { return false; }

    @Override
    public ClipboardData read(InputStream input) throws IOException {
        byte[] bytes = input.readAllBytes();
        Clipboard cb;
        try {
            cb = SpongeSchemIO.read(NbtIo.readCompressed(new ByteArrayInputStream(bytes), NbtSizeTracker.ofUnlimitedBytes()));
        } catch (IOException | RuntimeException notSponge) {
            Path tmp = Files.createTempFile("buildpali-legacy", ".schematic");
            try {
                Files.write(tmp, bytes);
                LegacySchematicFormat.LoadResult r = LegacySchematicFormat.load(tmp);
                ClipboardImpl clipboard = new ClipboardImpl(new ClipboardMetadataImpl());
                for (Map.Entry<BlockPos3i, String> e : r.blocks.entrySet()) {
                    clipboard.set(e.getKey(), NbtBlocks.block(e.getValue(), null), null);
                }
                cb = clipboard;
            } finally {
                Files.deleteIfExists(tmp);
            }
        }
        return new StoredClipboardData(cb.getMetadata().getName(), cb);
    }

    @Override
    public void write(ClipboardData data, OutputStream output) throws IOException {
        throw new IOException(".schematic is read only: save as .nbt, or export .schem");
    }
}
