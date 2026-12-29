package dev.buildpali.io.platform.fabric.v1_21_1.format;

import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.ClipboardIO;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardEntity;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import dev.buildpali.core.logic.clipboard.StoredClipboardData;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.FileEntities;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Litematica's {@code .litematic}, read only. Every region of the file goes into one clipboard at its place;
 * positions start at the file's lowest corner.
 *
 * <p>A region is a box ({@code Position}, {@code Size}, where a negative size runs the other way from the position),
 * a {@code BlockStatePalette} of {Name, Properties} and {@code BlockStates}: one palette index per cell, packed at
 * max(2, bits for the palette size) bits each, low bits first, a value split over two longs where it crosses one —
 * Litematica's bit array, not the game's. Cells run x fastest, then z, then y. Air cells are a box's filler, not part
 * of the build, so they are left out. {@code TileEntities} hold block-entity data at region-local x, y, z;
 * {@code Entities} are counted from the region's position, not its lowest corner.</p>
 */
public final class LitematicIO implements ClipboardIO {

    private static final long MAX_VOLUME = 64L * 1024 * 1024;

    @Override public String getFormatId() { return "litematic"; }
    @Override public String getFileExtension() { return "litematic"; }
    @Override public boolean canWrite() { return false; }

    @Override
    public ClipboardData read(InputStream input) throws IOException {
        NbtCompound root = NbtIo.readCompressed(input, NbtSizeTracker.ofUnlimitedBytes());
        NbtCompound regions = root.getCompound("Regions");
        if (regions.isEmpty()) throw new IOException("Not a Litematica file (no regions)");

        // region boxes in file coordinates, to find the lowest corner of all
        List<int[]> boxes = new ArrayList<>();
        List<String> names = new ArrayList<>(regions.getKeys());
        int[] low = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        for (String name : names) {
            NbtCompound r = regions.getCompound(name);
            int[] box = box(r);
            boxes.add(box);
            for (int a = 0; a < 3; a++) low[a] = Math.min(low[a], box[a]);
        }

        ClipboardMetadataImpl meta = new ClipboardMetadataImpl();
        NbtCompound metadata = root.getCompound("Metadata");
        if (metadata.contains("Name", NbtElement.STRING_TYPE)) meta.setName(metadata.getString("Name"));
        ClipboardImpl clipboard = new ClipboardImpl(meta);
        List<ClipboardEntity> entities = new ArrayList<>();
        for (int ri = 0; ri < names.size(); ri++) {
            NbtCompound r = regions.getCompound(names.get(ri));
            int[] box = boxes.get(ri);
            int sx = box[3], sy = box[4], sz = box[5];
            long volume = (long) sx * sy * sz;
            if (volume > MAX_VOLUME) throw new IOException("Region too large: " + sx + "x" + sy + "x" + sz);

            NbtList held = r.getList("Entities", NbtElement.COMPOUND_TYPE);
            NbtCompound from = r.getCompound("Position");
            for (int i = 0; i < held.size(); i++) {
                NbtCompound e = held.getCompound(i);
                double[] at = FileEntities.place(e, "Pos");
                if (at.length != 3) continue;
                at[0] += from.getInt("x") - low[0];
                at[1] += from.getInt("y") - low[1];
                at[2] += from.getInt("z") - low[2];
                ClipboardEntity read = FileEntities.read(e.getString("id"), e, at, root.getInt("MinecraftDataVersion"));
                if (read != null) entities.add(read);
            }

            NbtList paletteTag = r.getList("BlockStatePalette", NbtElement.COMPOUND_TYPE);
            List<String> palette = new ArrayList<>(paletteTag.size());
            for (int i = 0; i < paletteTag.size(); i++) palette.add(state(paletteTag.getCompound(i)));
            if (palette.isEmpty()) continue;

            Map<Long, NbtCompound> blockEntities = new HashMap<>();
            NbtList tiles = r.getList("TileEntities", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < tiles.size(); i++) {
                NbtCompound t = tiles.getCompound(i).copy();
                long key = key(t.getInt("x"), t.getInt("y"), t.getInt("z"));
                for (String k : new String[]{"x", "y", "z"}) t.remove(k);
                blockEntities.put(key, NbtBlocks.stampFileVersion(t, root.getInt("MinecraftDataVersion")));
            }

            long[] packed = r.getLongArray("BlockStates");
            int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(palette.size() - 1));
            long mask = (1L << bits) - 1;
            for (int index = 0; index < volume; index++) {
                int v = (int) value(packed, index, bits, mask);
                if (v < 0 || v >= palette.size()) continue;
                String state = palette.get(v);
                if (state.equals(NbtBlocks.AIR)) continue;
                int x = index % sx;
                int z = (index / sx) % sz;
                int y = index / (sx * sz);
                BlockPos3i at = BlockPos3i.of(box[0] - low[0] + x, box[1] - low[1] + y, box[2] - low[2] + z);
                clipboard.set(at, NbtBlocks.block(state, blockEntities.get(key(x, y, z))), null);
            }
        }
        clipboard.setEntities(entities);
        return new StoredClipboardData(meta.getName(), clipboard);
    }

    /** {minX, minY, minZ, sizeX, sizeY, sizeZ}: a negative size runs from the position towards lower coordinates. */
    private static int[] box(NbtCompound r) {
        NbtCompound pos = r.getCompound("Position"), size = r.getCompound("Size");
        int[] out = new int[6];
        String[] axes = {"x", "y", "z"};
        for (int a = 0; a < 3; a++) {
            int p = pos.getInt(axes[a]), s = size.getInt(axes[a]);
            out[a] = s < 0 ? p + s + 1 : p;
            out[a + 3] = Math.abs(s);
        }
        return out;
    }

    /** Litematica's bit array: value {@code index} of {@code bits} bits, possibly split across two longs. */
    static long value(long[] packed, long index, int bits, long mask) {
        long start = index * bits;
        int first = (int) (start >> 6);
        int last = (int) ((start + bits - 1) >> 6);
        int offset = (int) (start & 63);
        if (first >= packed.length) return -1;
        if (first == last || last >= packed.length) return (packed[first] >>> offset) & mask;
        return ((packed[first] >>> offset) | (packed[last] << (64 - offset))) & mask;
    }

    private static String state(NbtCompound entry) {
        String name = entry.getString("Name");
        if (name.isEmpty()) return NbtBlocks.AIR;
        NbtCompound props = entry.getCompound("Properties");
        if (props.isEmpty()) return name;
        StringBuilder sb = new StringBuilder(name).append('[');
        boolean first = true;
        for (String k : props.getKeys()) {
            if (!first) sb.append(',');
            sb.append(k).append('=').append(props.getString(k));
            first = false;
        }
        return sb.append(']').toString();
    }

    private static long key(int x, int y, int z) {
        return ((long) x & 0x1FFFFF) | (((long) y & 0x1FFFFF) << 21) | (((long) z & 0x1FFFFF) << 42);
    }

    @Override
    public void write(ClipboardData data, OutputStream output) throws IOException {
        throw new IOException(".litematic is read only: save as .nbt, or export .schem");
    }
}
