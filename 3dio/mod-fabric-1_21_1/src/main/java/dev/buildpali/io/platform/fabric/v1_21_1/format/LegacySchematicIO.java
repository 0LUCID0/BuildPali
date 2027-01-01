package dev.buildpali.io.platform.fabric.v1_21_1.format;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.ClipboardIO;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardEntity;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import dev.buildpali.core.logic.clipboard.StoredClipboardData;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.FileEntities;
import dev.buildpali.io.logic.schematic.LegacySchematicFormat;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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
                clipboard.setEntities(readLegacyEntities(bytes));
                clipboard.setCopyPoint(readCopyPoint(bytes));
                cb = clipboard;
            } finally {
                Files.deleteIfExists(tmp);
            }
        }
        return new StoredClipboardData(cb.getMetadata().getName(), cb);
    }

    /** Where the copying player stood, from WorldEdit's {@code WEOffset} (from there to the corner); null when absent. */
    private static BlockPos3i readCopyPoint(byte[] bytes) throws IOException {
        NbtCompound root = NbtIo.readCompressed(new ByteArrayInputStream(bytes), NbtSizeTracker.ofUnlimitedBytes());
        return root.contains("WEOffsetX")
            ? BlockPos3i.of(-root.getInt("WEOffsetX"), -root.getInt("WEOffsetY"), -root.getInt("WEOffsetZ")) : null;
    }

    /** Reads MCEdit {@code Entities} list relative to {@code WEOriginX/Y/Z} (or 0,0,0 when absent). */
    private static List<ClipboardEntity> readLegacyEntities(byte[] bytes) {
        List<ClipboardEntity> out = new ArrayList<>();
        try {
            NbtCompound root = NbtIo.readCompressed(new ByteArrayInputStream(bytes), NbtSizeTracker.ofUnlimitedBytes());
            NbtList list = root.getList("Entities", NbtElement.COMPOUND_TYPE);
            if (list.isEmpty()) return out;
            double ox = root.getInt("WEOriginX");
            double oy = root.getInt("WEOriginY");
            double oz = root.getInt("WEOriginZ");
            for (int i = 0; i < list.size(); i++) {
                NbtCompound e = list.getCompound(i);
                double[] at = FileEntities.place(e, "Pos");
                if (at.length != 3) continue;
                at[0] -= ox;
                at[1] -= oy;
                at[2] -= oz;
                ClipboardEntity read = FileEntities.read(e.getString("id"), e, at, 0);
                if (read != null) out.add(read);
            }
        } catch (IOException | RuntimeException ignored) {
            // Keep loaded blocks even if entity NBT is malformed in a legacy file.
        }
        return out;
    }

    @Override
    public void write(ClipboardData data, OutputStream output) throws IOException {
        throw new IOException(".schematic is read only: save as .nbt, or export .schem");
    }
}
