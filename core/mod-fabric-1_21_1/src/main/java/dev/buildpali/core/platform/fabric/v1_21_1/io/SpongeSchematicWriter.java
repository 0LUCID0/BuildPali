package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

/**
 * Writes a clipboard as a Sponge Schematic v3 {@code .schem} — the format current
 * WorldEdit writes and reads — via Minecraft's own {@link NbtIo}.
 *
 * <p>Layout (as WorldEdit 7.3 writes it): an unnamed root holding {@code Schematic}
 * with Version 3, the game's DataVersion, Width/Height/Length, {@code Offset} = the
 * paste offset (min − origin; WorldEdit's v3 reader takes origin 0 when there is no
 * WorldEdit metadata, so it pastes at the same spot relative to the player), and
 * {@code Blocks{Palette, Data}} with one unsigned varint per cell in YZX order.
 * Palette keys are full, canonical block states so orientation survives.</p>
 *
 * <p>Block entities (chest contents, sign text) go in {@code Blocks.BlockEntities} as
 * {@code {Pos, Id, Data}}, the v3 layout WorldEdit reads.</p>
 */
public final class SpongeSchematicWriter {

    private static final long MAX_VOLUME = 64L * 1024 * 1024;
    private static final String AIR = "minecraft:air";

    private SpongeSchematicWriter() {}

    /** @return the number of non-air blocks written */
    public static int write(Clipboard clipboard, Path file) throws IOException {
        if (clipboard == null || clipboard.getBlockCount() == 0) {
            throw new IOException("Clipboard is empty");
        }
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
        palette.put(AIR, 0);                         // unset cells stay air
        int[] data = new int[w * h * l];
        Map<Block, String> states = new HashMap<>();
        NbtList blockEntities = new NbtList();
        int solid = 0;
        for (ClipboardBlockEntry e : entries) {
            String state = states.computeIfAbsent(e.block(), SpongeSchematicWriter::stateString);
            Integer idx = palette.get(state);
            if (idx == null) {
                idx = palette.size();
                palette.put(state, idx);
            }
            BlockPos3i p = e.position();
            data[((p.getY() - min[1]) * l + (p.getZ() - min[2])) * w + (p.getX() - min[0])] = idx;
            if (idx != 0) solid++;
            NbtCompound be = blockEntityEntry(e.block(),
                p.getX() - min[0], p.getY() - min[1], p.getZ() - min[2]);
            if (be != null) blockEntities.add(be);
        }

        ByteArrayOutputStream varints = new ByteArrayOutputStream(data.length);
        for (int v : data) {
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

        BlockPos3i origin = clipboard.getOrigin();
        NbtCompound schem = new NbtCompound();
        schem.putInt("Version", 3);
        schem.putInt("DataVersion", SharedConstants.getGameVersion().getSaveVersion().getId());
        schem.putShort("Width", (short) w);
        schem.putShort("Height", (short) h);
        schem.putShort("Length", (short) l);
        schem.putIntArray("Offset", new int[]{
            min[0] - origin.getX(), min[1] - origin.getY(), min[2] - origin.getZ()});
        schem.put("Blocks", blocks);
        NbtCompound meta = new NbtCompound();
        meta.putLong("Date", System.currentTimeMillis());
        schem.put("Metadata", meta);

        NbtCompound root = new NbtCompound();
        root.put("Schematic", schem);
        NbtIo.writeCompressed(root, file);           // named root "" — the v3 file layout
        return solid;
    }

    /**
     * v3 block-entity entry {Pos:[x,y,z], Id, Data} for a block carrying data, or null.
     * The type id comes from the data's own "id", else from the block's entity type.
     */
    private static NbtCompound blockEntityEntry(Block block, int x, int y, int z) {
        NbtCompound nbt = FabricBlockStates.blockEntityNbt(block);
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

    /** Canonical "id[k=v,...]" with every property, as WorldEdit writes palettes. */
    private static String stateString(Block block) {
        String id = block.getId();
        Identifier ident = Identifier.tryParse(id);
        if (ident != null && Registries.BLOCK.containsId(ident)) {
            return FabricBlockStates.toStateString(FabricBlockStates.withProperties(
                Registries.BLOCK.get(ident).getDefaultState(), block.getProperties()));
        }
        // unknown to this game (e.g. a missing mod): keep what we were given
        Map<String, String> props = block.getProperties();
        if (props == null || props.isEmpty()) return id;
        StringBuilder sb = new StringBuilder(id).append('[');
        boolean first = true;
        for (Map.Entry<String, String> e : new TreeMap<>(props).entrySet()) {
            if (!first) sb.append(',');
            sb.append(e.getKey()).append('=').append(e.getValue());
            first = false;
        }
        return sb.append(']').toString();
    }
}
