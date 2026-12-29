package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.core.logic.clipboard.ClipboardEntity;
import dev.buildpali.core.platform.fabric.v1_21_1.util.LegacyNbtFixer;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtDouble;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;

import java.util.List;
import java.util.Set;

/**
 * Entities between schematic files and clipboards: every format reads and writes them through here, whatever its layout.
 */
public final class FileEntities {

    /** Kept in the block they hang on: without its place the game can't load one. */
    private static final Set<String> HANGING = Set.of("minecraft:painting", "minecraft:item_frame", "minecraft:glow_item_frame",
        "minecraft:leash_knot");

    private FileEntities() {}

    /**
     * An entity of a file as a clipboard holds it, or null for a type this game doesn't know.
     *
     * @param at its place counted from the clipboard's cell 0, 0, 0
     * @param fileVersion the file's data version (0: none recorded)
     */
    public static ClipboardEntity read(String id, NbtCompound data, double[] at, int fileVersion) {
        NbtCompound nbt = data.copy();
        nbt.putString("id", id);
        nbt = LegacyNbtFixer.fixEntity(nbt, fileVersion);
        if (at.length != 3 || EntityType.get(nbt.getString("id")).isEmpty()) return null;
        if (HANGING.contains(EntityType.getId(EntityType.get(nbt.getString("id")).get()).toString())) nbt.putInt("TileX", 0);
        ClipboardEntity read = new ClipboardEntity(at[0], at[1], at[2], nbt, true);
        return EntityCopies.asNew(List.of(read)).get(0);
    }

    /** The entities to write with {@code clipboard}. */
    public static List<ClipboardEntity> of(Clipboard clipboard) {
        return ClipboardEngine.entitiesOf(clipboard);
    }

    /** Its data for a file, type included; places are the format's to write. */
    public static NbtCompound data(ClipboardEntity e) {
        return ((NbtCompound) e.data).copy();
    }

    public static NbtList place(double x, double y, double z) {
        NbtList l = new NbtList();
        l.add(NbtDouble.of(x));
        l.add(NbtDouble.of(y));
        l.add(NbtDouble.of(z));
        return l;
    }

    /** Three doubles under {@code key}, or an empty array. */
    public static double[] place(NbtCompound nbt, String key) {
        NbtList l = nbt.getList(key, NbtElement.DOUBLE_TYPE);
        return l.size() == 3 ? new double[]{l.getDouble(0), l.getDouble(1), l.getDouble(2)} : new double[0];
    }
}
