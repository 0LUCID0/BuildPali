package dev.buildpali.core.platform.fabric.v1_21_1.io;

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
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;

import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.FileEntities;
import net.minecraft.SharedConstants;
import dev.buildpali.core.platform.fabric.v1_21_1.util.LegacyNbtFixer;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtInt;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * BuildPali's own blueprint format: Minecraft's structure file ({@code .nbt}), the one structure blocks save and
 * {@code /place template} reads.
 *
 * <p>It lists each copied cell, so a sphere, cylinder or lasso copy keeps its shape: cells outside it are not in the
 * file, and a paste leaves the world there alone. Air that was copied is listed as air. Block entities (chest
 * contents, sign text) are kept with their blocks.</p>
 *
 * <p>One root tag the game ignores, {@code BuildPali{min:[x,y,z], origin:[x,y,z]}}, keeps where the copy sat relative
 * to the player who copied it; a file from another tool has none and pastes with its corner at the player.</p>
 */
public final class StructureFileIO implements ClipboardIO {

    public static final String EXTENSION = "nbt";
    private static final String AIR = "minecraft:air";
    private static final String VOID = "minecraft:structure_void";
    private static final long MAX_VOLUME = 64L * 1024 * 1024;

    @Override public String getFormatId() { return "structure"; }
    @Override public String getFileExtension() { return EXTENSION; }

    @Override
    public void write(ClipboardData data, OutputStream output) throws IOException {
        NbtIo.writeCompressed(toNbt(data.getClipboard()), output);
    }

    @Override
    public ClipboardData read(InputStream input) throws IOException {
        return read(input, NbtSizeTracker.ofUnlimitedBytes());
    }

    /** {@link #read(InputStream)} with a bound on what the file may unpack to (a share code is small; gzip could make it a bomb). */
    public static ClipboardData read(InputStream input, NbtSizeTracker tracker) throws IOException {
        Clipboard cb = fromNbt(NbtIo.readCompressed(input, tracker));
        return new StoredClipboardData(cb.getMetadata().getName(), cb);
    }

    static NbtCompound toNbt(Clipboard clipboard) throws IOException {
        if (clipboard == null || clipboard.getBlockCount() == 0) throw new IOException("Clipboard is empty");
        List<ClipboardBlockEntry> entries = new ArrayList<>(clipboard.getBlockCount());
        clipboard.streamBlocks().forEach(entries::add);
        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (ClipboardBlockEntry e : entries) {
            BlockPos3i p = e.position();
            min[0] = Math.min(min[0], p.getX()); max[0] = Math.max(max[0], p.getX());
            min[1] = Math.min(min[1], p.getY()); max[1] = Math.max(max[1], p.getY());
            min[2] = Math.min(min[2], p.getZ()); max[2] = Math.max(max[2], p.getZ());
        }
        int w = max[0] - min[0] + 1, h = max[1] - min[1] + 1, l = max[2] - min[2] + 1;
        if ((long) w * h * l > MAX_VOLUME) throw new IOException("Clipboard too large: " + w + "x" + h + "x" + l);

        Map<String, Integer> index = new LinkedHashMap<>();
        NbtList palette = new NbtList();
        Map<Block, Integer> stateOf = new HashMap<>();
        NbtList blocks = new NbtList();
        for (ClipboardBlockEntry e : entries) {
            Block block = e.block();
            Integer idx = stateOf.get(block);
            if (idx == null) {
                NbtCompound entry = paletteEntry(block);
                String key = entry.toString();
                idx = index.get(key);
                if (idx == null) {
                    idx = palette.size();
                    index.put(key, idx);
                    palette.add(entry);
                }
                stateOf.put(block, idx);
            }
            BlockPos3i p = e.position();
            NbtCompound b = new NbtCompound();
            b.put("pos", ints(p.getX() - min[0], p.getY() - min[1], p.getZ() - min[2]));
            b.putInt("state", idx);
            NbtCompound be = FabricBlockStates.blockEntityNbt(block);
            if (be != null) {
                NbtCompound nbt = be.copy();
                for (String k : new String[]{"x", "y", "z"}) nbt.remove(k);
                b.put("nbt", nbt);
            }
            blocks.add(b);
        }

        BlockPos3i origin = clipboard.getOrigin();
        NbtCompound ours = new NbtCompound();
        ours.putIntArray("min", new int[]{min[0], min[1], min[2]});
        ours.putIntArray("origin", new int[]{origin.getX(), origin.getY(), origin.getZ()});
        BlockPos3i stood = clipboard.getCopyPoint();
        if (stood != null) ours.putIntArray("copyPoint", new int[]{stood.getX(), stood.getY(), stood.getZ()});
        if (clipboard.getMetadata() != null && clipboard.getMetadata().getName() != null) {
            ours.putString("name", clipboard.getMetadata().getName());
        }

        NbtCompound root = new NbtCompound();
        root.putInt("DataVersion", SharedConstants.getGameVersion().getSaveVersion().getId());
        root.put("size", ints(w, h, l));
        root.put("palette", palette);
        root.put("blocks", blocks);
        root.put("entities", entities(clipboard, min));
        root.put("BuildPali", ours);
        return root;
    }

    static Clipboard fromNbt(NbtCompound root) throws IOException {
        NbtList palette;
        if (root.contains("palette", NbtElement.LIST_TYPE)) {
            palette = root.getList("palette", NbtElement.COMPOUND_TYPE);
        } else if (root.contains("palettes", NbtElement.LIST_TYPE)) {
            // a structure with variants (shipwrecks): the first one
            NbtList all = root.getList("palettes", NbtElement.LIST_TYPE);
            palette = all.isEmpty() ? new NbtList() : all.getList(0);
        } else {
            throw new IOException("Not a structure file (no palette)");
        }
        NbtList blocks = root.getList("blocks", NbtElement.COMPOUND_TYPE);
        int fileVersion = root.getInt(SharedConstants.DATA_VERSION_KEY);
        List<FabricBlockImpl> states = new ArrayList<>(palette.size());
        for (int i = 0; i < palette.size(); i++) {
            NbtCompound e = palette.getCompound(i);
            Map<String, String> props = new HashMap<>();
            NbtCompound p = e.getCompound("Properties");
            for (String k : p.getKeys()) props.put(k, p.getString(k));
            String name = e.getString("Name");
            states.add(new FabricBlockImpl(name.isEmpty() ? AIR : name, props));
        }

        int[] min = {0, 0, 0};
        BlockPos3i origin = BlockPos3i.ORIGIN, copyPoint = null;
        ClipboardMetadataImpl meta = new ClipboardMetadataImpl();
        if (root.contains("BuildPali", NbtElement.COMPOUND_TYPE)) {
            NbtCompound ours = root.getCompound("BuildPali");
            int[] m = ours.getIntArray("min");
            if (m.length == 3) min = m;
            int[] o = ours.getIntArray("origin");
            if (o.length == 3) origin = BlockPos3i.of(o[0], o[1], o[2]);
            int[] stood = ours.getIntArray("copyPoint");
            if (stood.length == 3) copyPoint = BlockPos3i.of(stood[0], stood[1], stood[2]);
            if (ours.contains("name", NbtElement.STRING_TYPE)) meta.setName(ours.getString("name"));
        }

        ClipboardImpl clipboard = new ClipboardImpl(meta);
        clipboard.setCopyPoint(copyPoint);
        for (int i = 0; i < blocks.size(); i++) {
            NbtCompound b = blocks.getCompound(i);
            int s = b.getInt("state");
            if (s < 0 || s >= states.size()) continue;
            FabricBlockImpl state = states.get(s);
            if (VOID.equals(state.getId())) continue;          // "not part of the structure"
            int[] pos = pos(b);
            if (pos == null) continue;
            BlockPos3i at = BlockPos3i.of(pos[0] + min[0], pos[1] + min[1], pos[2] + min[2]);
            Block block = b.contains("nbt", NbtElement.COMPOUND_TYPE)
                ? new PlatformBlock(state.getId(), state.getProperties(),
                    LegacyNbtFixer.stampFileVersion(b.getCompound("nbt").copy(), fileVersion))
                : state;
            clipboard.set(at, block, null);
        }
        List<ClipboardEntity> entities = new ArrayList<>();
        NbtList list = root.getList("entities", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound e = list.getCompound(i), nbt = e.getCompound("nbt");
            double[] at = FileEntities.place(e, "pos");
            for (int a = 0; a < at.length; a++) at[a] += min[a];
            ClipboardEntity read = FileEntities.read(nbt.getString("id"), nbt, at, fileVersion);
            if (read != null) entities.add(read);
        }
        clipboard.setEntities(entities);
        return origin.equals(BlockPos3i.ORIGIN) ? clipboard : clipboard.withOrigin(origin);
    }

    /** As a structure block saves them: {pos, blockPos, nbt}, counted from the file's corner. */
    private static NbtList entities(Clipboard clipboard, int[] min) {
        NbtList out = new NbtList();
        for (ClipboardEntity e : FileEntities.of(clipboard)) {
            double x = e.x - min[0], y = e.y - min[1], z = e.z - min[2];
            NbtCompound entry = new NbtCompound(), nbt = FileEntities.data(e);
            entry.put("pos", FileEntities.place(x, y, z));
            entry.put("blockPos", ints((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)));
            nbt.put("Pos", FileEntities.place(x, y, z));
            if (nbt.contains("TileX")) {
                nbt.putInt("TileX", (int) Math.floor(x));
                nbt.putInt("TileY", (int) Math.floor(y));
                nbt.putInt("TileZ", (int) Math.floor(z));
            }
            entry.put("nbt", nbt);
            out.add(entry);
        }
        return out;
    }

    /** The palette entry as the game writes it: {Name, Properties} with every property of the state. */
    private static NbtCompound paletteEntry(Block block) {
        Identifier ident = Identifier.tryParse(block.getId());
        if (ident != null && Registries.BLOCK.containsId(ident)) {
            return NbtHelper.fromBlockState(FabricBlockStates.withProperties(
                Registries.BLOCK.get(ident).getDefaultState(), block.getProperties()));
        }
        // a block this game doesn't know (a missing mod): keep what we were given
        NbtCompound e = new NbtCompound();
        e.putString("Name", block.getId());
        Map<String, String> props = block.getProperties();
        if (props != null && !props.isEmpty()) {
            NbtCompound p = new NbtCompound();
            new TreeMap<>(props).forEach(p::putString);
            e.put("Properties", p);
        }
        return e;
    }

    private static NbtList ints(int a, int b, int c) {
        NbtList l = new NbtList();
        l.add(NbtInt.of(a));
        l.add(NbtInt.of(b));
        l.add(NbtInt.of(c));
        return l;
    }

    /** "pos" as the game writes it (a list of three ints), or an int array from other tools. */
    private static int[] pos(NbtCompound b) {
        NbtList l = b.getList("pos", NbtElement.INT_TYPE);
        if (l.size() == 3) return new int[]{l.getInt(0), l.getInt(1), l.getInt(2)};
        int[] a = b.getIntArray("pos");
        return a.length == 3 ? a : null;
    }
}
