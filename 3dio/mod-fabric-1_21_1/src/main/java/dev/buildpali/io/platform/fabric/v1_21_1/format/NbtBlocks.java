package dev.buildpali.io.platform.fabric.v1_21_1.format;

import dev.buildpali.core.logic.util.InputDepth;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.clipboard.StoredBlock;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Blocks between files and clipboards: canonical state strings, and block-entity data as SNBT. */
final class NbtBlocks {

    static final String AIR = "minecraft:air";

    private NbtBlocks() {}

    /** A clipboard block from a file: state string and optional block-entity data (kept as SNBT, with its "id"). */
    static Block block(String state, NbtCompound blockEntity) {
        return StoredBlock.parse(state, blockEntity == null ? null : blockEntity.asString());
    }

    /** Data version of 1.20.4, assumed for a file that records none (the placement fixer upgrades from it). */
    private static final int UNKNOWN_FILE_VERSION = 3837;

    /**
     * Block-entity data from a file, stamped with the file's data version when that is older than this game, so
     * placement upgrades it from there; data without a stamp counts as current.
     */
    static NbtCompound stampFileVersion(NbtCompound blockEntity, int fileDataVersion) {
        if (blockEntity == null || blockEntity.contains(SharedConstants.DATA_VERSION_KEY, NbtElement.NUMBER_TYPE)) {
            return blockEntity;
        }
        int version = fileDataVersion > 0 ? fileDataVersion : UNKNOWN_FILE_VERSION;
        if (version < SharedConstants.getGameVersion().getSaveVersion().getId()) {
            blockEntity.putInt(SharedConstants.DATA_VERSION_KEY, version);
        }
        return blockEntity;
    }

    /** The block's data as NBT (see {@link Block#getDataKey()}), or null. */
    static NbtCompound blockEntityNbt(Block block) {
        String snbt = block == null ? null : block.getDataKey();
        if (snbt == null || snbt.isEmpty()) return null;
        try {
            return StringNbtReader.parse(InputDepth.checkNbt(snbt));
        } catch (Exception e) {
            return null;
        }
    }

    /** "id[k=v,...]" with every property of the state, sorted, as WorldEdit and the game write them. */
    static String stateString(Block block) {
        Identifier ident = Identifier.tryParse(block.getId());
        Map<String, String> props = block.getProperties();
        if (ident != null && Registries.BLOCK.containsId(ident)) {
            BlockState state = Registries.BLOCK.get(ident).getDefaultState();
            if (props != null) {
                for (Map.Entry<String, String> e : props.entrySet()) {
                    Property<?> p = state.getBlock().getStateManager().getProperty(e.getKey());
                    if (p != null && e.getValue() != null) state = with(state, p, e.getValue());
                }
            }
            Map<String, String> all = new HashMap<>();
            for (Property<?> p : state.getProperties()) all.put(p.getName(), nameOf(state, p));
            return join(Registries.BLOCK.getId(state.getBlock()).toString(), all);
        }
        // unknown to this game (a missing mod): keep what we were given
        return join(block.getId(), props);
    }

    private static String join(String id, Map<String, String> props) {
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

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> prop, String value) {
        Optional<T> parsed = prop.parse(value);
        return parsed.isPresent() ? state.with(prop, parsed.get()) : state;
    }

    private static <T extends Comparable<T>> String nameOf(BlockState state, Property<T> prop) {
        return prop.name(state.get(prop));
    }
}
