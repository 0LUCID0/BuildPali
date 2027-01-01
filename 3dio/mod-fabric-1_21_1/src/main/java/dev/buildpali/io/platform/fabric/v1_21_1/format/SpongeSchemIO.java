package dev.buildpali.io.platform.fabric.v1_21_1.format;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.ClipboardIO;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardEntity;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import dev.buildpali.core.logic.clipboard.StoredClipboardData;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.FileEntities;
import net.minecraft.SharedConstants;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * WorldEdit's Sponge Schematic {@code .schem} (spec v1 to v3 read, v3 written), the format WorldEdit, FAWE and Axiom
 * exchange, through Minecraft's own {@link NbtIo}.
 *
 * <p>Reading follows the clipboard's convention: positions from the schematic's corner, air included (a WorldEdit
 * paste without {@code -a} carves air too). The format is a full box: cells a copy left out are written as air.</p>
 *
 * <p>Written as WorldEdit 7.3 writes it: an unnamed root holding {@code Schematic} with Version 3, the game's
 * DataVersion, Width/Height/Length, {@code Offset} = the minimum position (positions are relative to the paste point), and {@code Blocks{Palette, Data, BlockEntities}},
 * one unsigned varint per cell in YZX order; palette keys are full block states, block entities {Pos, Id, Data}, and
 * {@code Entities} the same three with Pos in decimals.</p>
 */
public final class SpongeSchemIO implements ClipboardIO {

    private static final long MAX_VOLUME = 64L * 1024 * 1024;

    @Override public String getFormatId() { return "sponge"; }
    @Override public String getFileExtension() { return "schem"; }

    @Override
    public ClipboardData read(InputStream input) throws IOException {
        Clipboard cb = read(NbtIo.readCompressed(input, NbtSizeTracker.ofUnlimitedBytes()));
        return new StoredClipboardData(cb.getMetadata().getName(), cb);
    }

    static Clipboard read(NbtCompound root) throws IOException {
        // v3 wraps everything in a "Schematic" compound under an unnamed root; v1/v2 use the named root itself
        NbtCompound schem = root.contains("Schematic", NbtElement.COMPOUND_TYPE) ? root.getCompound("Schematic") : root;
        int version = schem.getInt("Version");
        int width = Short.toUnsignedInt(schem.getShort("Width"));
        int height = Short.toUnsignedInt(schem.getShort("Height"));
        int length = Short.toUnsignedInt(schem.getShort("Length"));
        if (width == 0 || height == 0 || length == 0) throw new IOException("Not a Sponge schematic (missing dimensions)");
        long volume = (long) width * height * length;
        if (volume > MAX_VOLUME) throw new IOException("Schematic too large: " + width + "x" + height + "x" + length);

        NbtCompound paletteTag;
        byte[] data;
        NbtList blockEntities;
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
        if (paletteTag.isEmpty() || data.length == 0) {
            // legacy MCEdit .schematic (numeric ids) has neither
            throw new IOException("Unsupported schematic (no Sponge palette; legacy MCEdit format?)");
        }
        Map<BlockPos3i, NbtCompound> blockEntityAt = blockEntitiesByPos(blockEntities, schem.getInt("DataVersion"));
        Map<Integer, String> palette = new HashMap<>();
        for (String state : paletteTag.getKeys()) palette.put(paletteTag.getInt(state), state);

        ClipboardImpl clipboard = new ClipboardImpl(new ClipboardMetadataImpl());
        Map<String, Block> parsed = new HashMap<>();
        int i = 0, index = 0, total = (int) volume;
        while (i < data.length && index < total) {
            // palette indices are unsigned LEB128 varints, in YZX order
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
            BlockPos3i pos = BlockPos3i.of(rem % width, y, rem / width);
            String state = palette.getOrDefault(value, NbtBlocks.AIR);
            NbtCompound be = blockEntityAt.get(pos);
            clipboard.set(pos, be != null ? NbtBlocks.block(state, be)
                : parsed.computeIfAbsent(state, st -> NbtBlocks.block(st, null)), null);
            index++;
        }
        if (index < total) throw new IOException("Truncated block data: " + index + " of " + total + " cells");
        clipboard.setEntities(entities(schem, new int[]{width, height, length}));
        clipboard.setCopyPoint(copyPoint(schem, version));
        return clipboard;
    }

    /**
     * Where the copying player stood. Offset runs from there to the corner since v3; before, writers put the corner's
     * world place in it, and WorldEdit's own WEOffset keys say what Offset does now. Null when the file doesn't say.
     */
    private static BlockPos3i copyPoint(NbtCompound schem, int version) {
        int[] offset = schem.getIntArray("Offset");
        if (version < 3) {
            NbtCompound meta = schem.getCompound("Metadata");
            if (!meta.contains("WEOffsetX")) return null;
            offset = new int[]{meta.getInt("WEOffsetX"), meta.getInt("WEOffsetY"), meta.getInt("WEOffsetZ")};
        }
        return offset.length == 3 ? BlockPos3i.of(-offset[0], -offset[1], -offset[2]) : null;
    }

    /**
     * Entities {Id, Pos, Data}, Pos counted from the schematic's corner; before v3 the data is in Extra or beside Pos. A
     * writer that kept world positions is known by one outside the box, which the file's offset brings back into it.
     */
    private static List<ClipboardEntity> entities(NbtCompound schem, int[] size) {
        List<ClipboardEntity> out = new ArrayList<>();
        NbtList list = schem.getList("Entities", NbtElement.COMPOUND_TYPE);
        int[] offset = schem.getIntArray("Offset");
        for (int i = 0; i < list.size(); i++) {
            NbtCompound e = list.getCompound(i);
            double[] at = FileEntities.place(e, "Pos");
            if (at.length != 3) continue;
            if (!inside(at, size) && offset.length == 3) {
                for (int a = 0; a < 3; a++) at[a] -= offset[a];
            }
            if (!inside(at, size)) continue;
            NbtCompound data = e.contains("Data", NbtElement.COMPOUND_TYPE) ? e.getCompound("Data")
                : e.contains("Extra", NbtElement.COMPOUND_TYPE) ? e.getCompound("Extra") : e;
            ClipboardEntity read = FileEntities.read(e.getString("Id"), data, at, schem.getInt("DataVersion"));
            if (read != null) out.add(read);
        }
        return out;
    }

    /** In the box or on its faces, a block of leeway for what hangs outside. */
    private static boolean inside(double[] at, int[] size) {
        for (int a = 0; a < 3; a++) {
            if (at[a] < -1 || at[a] > size[a] + 1) return false;
        }
        return true;
    }

    /** Block-entity data by position. v3 nests it as {Pos, Id, Data}; v1/v2 put the fields beside Pos and Id. */
    private static Map<BlockPos3i, NbtCompound> blockEntitiesByPos(NbtList list, int fileVersion) {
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
            out.put(BlockPos3i.of(pos[0], pos[1], pos[2]), NbtBlocks.stampFileVersion(nbt, fileVersion));
        }
        return out;
    }

    @Override
    public void write(ClipboardData data, OutputStream output) throws IOException {
        Clipboard clipboard = data.getClipboard();
        if (clipboard == null || clipboard.getBlockCount() == 0) throw new IOException("Clipboard is empty");
        List<ClipboardBlockEntry> entries = clipboard.streamBlocks().collect(Collectors.toList());
        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (ClipboardBlockEntry e : entries) {
            BlockPos3i p = e.position();
            min[0] = Math.min(min[0], p.getX()); max[0] = Math.max(max[0], p.getX());
            min[1] = Math.min(min[1], p.getY()); max[1] = Math.max(max[1], p.getY());
            min[2] = Math.min(min[2], p.getZ()); max[2] = Math.max(max[2], p.getZ());
        }
        int w = max[0] - min[0] + 1, h = max[1] - min[1] + 1, l = max[2] - min[2] + 1;
        if (w > 0xFFFF || h > 0xFFFF || l > 0xFFFF || (long) w * h * l > MAX_VOLUME) {
            throw new IOException("Clipboard too large for .schem: " + w + "x" + h + "x" + l);
        }

        Map<String, Integer> palette = new LinkedHashMap<>();
        palette.put(NbtBlocks.AIR, 0);                       // cells the copy left out stay air
        int[] cells = new int[w * h * l];
        Map<Block, String> states = new HashMap<>();
        NbtList blockEntities = new NbtList();
        for (ClipboardBlockEntry e : entries) {
            String state = states.computeIfAbsent(e.block(), NbtBlocks::stateString);
            Integer idx = palette.get(state);
            if (idx == null) {
                idx = palette.size();
                palette.put(state, idx);
            }
            BlockPos3i p = e.position();
            cells[((p.getY() - min[1]) * l + (p.getZ() - min[2])) * w + (p.getX() - min[0])] = idx;
            NbtCompound be = blockEntityEntry(e.block(), p.getX() - min[0], p.getY() - min[1], p.getZ() - min[2]);
            if (be != null) blockEntities.add(be);
        }
        ByteArrayOutputStream varints = new ByteArrayOutputStream(cells.length);
        for (int v : cells) {
            while ((v & ~0x7F) != 0) {
                varints.write((v & 0x7F) | 0x80);
                v >>>= 7;
            }
            varints.write(v);
        }

        NbtCompound paletteTag = new NbtCompound();
        palette.forEach(paletteTag::putInt);
        NbtCompound blocks = new NbtCompound();
        blocks.put("Palette", paletteTag);
        blocks.putByteArray("Data", varints.toByteArray());
        blocks.put("BlockEntities", blockEntities);
        NbtCompound schem = new NbtCompound();
        schem.putInt("Version", 3);
        schem.putInt("DataVersion", SharedConstants.getGameVersion().getSaveVersion().getId());
        schem.putShort("Width", (short) w);
        schem.putShort("Height", (short) h);
        schem.putShort("Length", (short) l);
        // from where the player stood (a paste puts that where the player stands) to the minimum corner
        BlockPos3i stood = clipboard.getCopyPoint() != null ? clipboard.getCopyPoint() : BlockPos3i.ORIGIN;
        schem.putIntArray("Offset", new int[]{min[0] - stood.getX(), min[1] - stood.getY(), min[2] - stood.getZ()});
        schem.put("Blocks", blocks);
        NbtList entities = new NbtList();
        for (ClipboardEntity e : FileEntities.of(clipboard)) {
            NbtCompound entry = new NbtCompound(), entityData = FileEntities.data(e);
            entry.putString("Id", entityData.getString("id"));
            entry.put("Pos", FileEntities.place(e.x - min[0], e.y - min[1], e.z - min[2]));
            entityData.remove("id");
            entityData.remove("Pos");
            entry.put("Data", entityData);
            entities.add(entry);
        }
        if (!entities.isEmpty()) schem.put("Entities", entities);
        NbtCompound meta = new NbtCompound();
        meta.putLong("Date", System.currentTimeMillis());
        schem.put("Metadata", meta);
        NbtCompound root = new NbtCompound();
        root.put("Schematic", schem);
        NbtIo.writeCompressed(root, output);                 // named root "": the v3 file layout
    }

    /** v3 block-entity entry {Pos, Id, Data} for a block carrying data, or null. */
    private static NbtCompound blockEntityEntry(Block block, int x, int y, int z) {
        NbtCompound nbt = NbtBlocks.blockEntityNbt(block);
        if (nbt == null) return null;
        String typeId = nbt.getString("id");
        if (typeId.isEmpty()) typeId = blockEntityTypeId(block);
        if (typeId == null || typeId.isEmpty()) return null;
        NbtCompound dataTag = nbt.copy();
        for (String k : new String[]{"id", "x", "y", "z"}) dataTag.remove(k);
        NbtCompound entry = new NbtCompound();
        entry.putIntArray("Pos", new int[]{x, y, z});
        entry.putString("Id", typeId);
        entry.put("Data", dataTag);
        return entry;
    }

    private static String blockEntityTypeId(Block block) {
        Identifier ident = Identifier.tryParse(block.getId());
        if (ident == null || !Registries.BLOCK.containsId(ident)) return null;
        BlockState st = Registries.BLOCK.get(ident).getDefaultState();
        if (!(st.getBlock() instanceof BlockEntityProvider provider)) return null;
        BlockEntity probe = provider.createBlockEntity(BlockPos.ORIGIN, st);
        return probe == null ? null : Registries.BLOCK_ENTITY_TYPE.getId(probe.getType()).toString();
    }
}
