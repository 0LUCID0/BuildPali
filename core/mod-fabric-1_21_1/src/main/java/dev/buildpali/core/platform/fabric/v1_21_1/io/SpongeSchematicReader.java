package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardIOImpl;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads Sponge Schematic files ({@code .schem}, spec v1–v3) — the format WorldEdit,
 * FAWE and Axiom exchange.
 *
 * <p>Uses Minecraft's own {@link NbtIo} rather than a hand-rolled NBT parser. The
 * existing 3dio {@code SchematicFormat} reader never consumed the root tag's name,
 * so its tag loop read the name length's high byte as {@code TAG_End} and gave up
 * on every real file; it also lacked v3, which is what current WorldEdit writes.</p>
 *
 * <p>The result follows {@code ClipboardEngine}'s convention: positions relative to
 * the schematic's minimum corner, air included (a WorldEdit paste without
 * {@code -a} carves air too).</p>
 */
public final class SpongeSchematicReader {

    /** Refuse obviously hostile headers before allocating for them. */
    private static final long MAX_VOLUME = 64L * 1024 * 1024;

    private SpongeSchematicReader() {}

    public static Clipboard read(Path file) throws IOException {
        NbtCompound root;
        try (InputStream in = Files.newInputStream(file)) {
            root = NbtIo.readCompressed(in, NbtSizeTracker.ofUnlimitedBytes());
        }
        // v3 wraps everything in a "Schematic" compound under an unnamed root;
        // v1/v2 use the named root itself.
        NbtCompound schem = root.contains("Schematic", NbtElement.COMPOUND_TYPE)
                ? root.getCompound("Schematic") : root;

        int version = schem.getInt("Version");
        int width  = Short.toUnsignedInt(schem.getShort("Width"));
        int height = Short.toUnsignedInt(schem.getShort("Height"));
        int length = Short.toUnsignedInt(schem.getShort("Length"));
        if (width == 0 || height == 0 || length == 0) {
            throw new IOException("Not a Sponge schematic (missing dimensions): " + file.getFileName());
        }
        long volume = (long) width * height * length;
        if (volume > MAX_VOLUME) {
            throw new IOException("Schematic too large: " + width + "x" + height + "x" + length);
        }

        NbtCompound paletteTag;
        byte[] data;
        net.minecraft.nbt.NbtList blockEntities;
        if (version >= 3) {
            NbtCompound blocks = schem.getCompound("Blocks");
            paletteTag = blocks.getCompound("Palette");
            data = blocks.getByteArray("Data");
            blockEntities = blocks.getList("BlockEntities", NbtElement.COMPOUND_TYPE);
        } else {
            paletteTag = schem.getCompound("Palette");
            data = schem.getByteArray("BlockData");
            blockEntities = schem.contains("BlockEntities")
                    ? schem.getList("BlockEntities", NbtElement.COMPOUND_TYPE)
                    : schem.getList("TileEntities", NbtElement.COMPOUND_TYPE);
        }
        Map<BlockPos3i, NbtCompound> blockEntityAt = blockEntitiesByPos(blockEntities);
        if (paletteTag.isEmpty() || data.length == 0) {
            // Legacy MCEdit .schematic (numeric ids) has neither; say so rather than
            // returning an empty clipboard that pastes nothing.
            throw new IOException("Unsupported schematic (no Sponge palette; legacy MCEdit format?): "
                    + file.getFileName());
        }

        // palette: block-state string -> index. Invert it, parsing each state once.
        Map<Integer, FabricBlockImpl> palette = new HashMap<>();
        for (String state : paletteTag.getKeys()) {
            palette.put(paletteTag.getInt(state), parseState(state));
        }

        ClipboardImpl clipboard = new ClipboardImpl(new ClipboardIOImpl.ClipboardMetadataImpl());
        FabricBlockImpl air = new FabricBlockImpl("minecraft:air");
        int i = 0, index = 0;
        int total = (int) volume;
        while (i < data.length && index < total) {
            // Palette indices are unsigned LEB128 varints, stored in YZX order.
            int value = 0, shift = 0;
            byte b;
            do {
                b = data[i++];
                value |= (b & 0x7F) << shift;
                shift += 7;
                if (shift > 35) throw new IOException("Corrupt varint in block data");
            } while ((b & 0x80) != 0 && i < data.length);

            int y = index / (width * length);
            int rem = index % (width * length);
            int z = rem / width;
            int x = rem % width;
            FabricBlockImpl block = palette.getOrDefault(value, air);
            BlockPos3i pos = BlockPos3i.of(x, y, z);
            NbtCompound be = blockEntityAt.get(pos);
            clipboard.set(pos, be == null ? block : new PlatformBlock(block.getId(), block.getProperties(), be), null);
            index++;
        }
        if (index < total) {
            throw new IOException("Truncated block data: " + index + " of " + total + " cells");
        }
        return clipboard;
    }

    /**
     * Block-entity data by position. v3 nests it as {Pos, Id, Data}; v1/v2 put the
     * fields inline beside Pos and Id. Either way the result carries its "id".
     */
    private static Map<BlockPos3i, NbtCompound> blockEntitiesByPos(net.minecraft.nbt.NbtList list) {
        Map<BlockPos3i, NbtCompound> out = new HashMap<>();
        for (int i = 0; i < list.size(); i++) {
            NbtCompound entry = list.getCompound(i);
            int[] pos = entry.getIntArray("Pos");
            if (pos.length < 3) continue;
            NbtCompound nbt;
            if (entry.contains("Data", NbtElement.COMPOUND_TYPE)) {
                nbt = entry.getCompound("Data").copy();
            } else {
                nbt = entry.copy();
                nbt.remove("Pos");
                nbt.remove("Id");
            }
            String id = entry.getString("Id");
            if (!id.isEmpty()) nbt.putString("id", id);
            out.put(BlockPos3i.of(pos[0], pos[1], pos[2]), nbt);
        }
        return out;
    }

    /**
     * "minecraft:oak_stairs[facing=east,half=bottom]" -> id + properties. Without
     * the properties, stairs, doors and logs would paste in default orientation.
     */
    static FabricBlockImpl parseState(String state) {
        int open = state.indexOf('[');
        if (open < 0 || !state.endsWith("]")) return new FabricBlockImpl(state);
        String id = state.substring(0, open);
        Map<String, String> props = new HashMap<>();
        String body = state.substring(open + 1, state.length() - 1);
        if (!body.isEmpty()) {
            for (String kv : body.split(",")) {
                int eq = kv.indexOf('=');
                if (eq > 0) props.put(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
            }
        }
        return new FabricBlockImpl(id, props);
    }
}
