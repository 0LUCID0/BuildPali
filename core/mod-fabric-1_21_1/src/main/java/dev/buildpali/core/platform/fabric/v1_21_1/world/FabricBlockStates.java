package dev.buildpali.core.platform.fabric.v1_21_1.world;

import net.minecraft.block.BlockState;
import net.minecraft.state.property.Property;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import dev.buildpali.core.logic.util.InputDepth;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Converts between Minecraft block states and the API's {@code id + name→value}
 * property maps — the one place both directions live.
 *
 * <p>Uses typed calls, not reflection: the earlier reflective lookup of
 * {@code BlockState.with(Property, Object)} could never succeed (the erased
 * signature is {@code with(Property, Comparable)}, and production names are
 * intermediary), so every write silently fell back to the default state —
 * stairs, logs, slabs and doors lost their orientation on paste <em>and</em>
 * on undo.</p>
 */
public final class FabricBlockStates {

    private FabricBlockStates() {}

    /**
     * Applies {@code props} to {@code state}. Names the block doesn't have, and
     * values that don't parse, are skipped — the rest still apply.
     */
    public static BlockState withProperties(BlockState state, Map<String, String> props) {
        if (state == null || props == null || props.isEmpty()) return state;
        for (Map.Entry<String, String> e : props.entrySet()) {
            Property<?> prop = state.getBlock().getStateManager().getProperty(e.getKey());
            if (prop != null && e.getValue() != null) {
                state = with(state, prop, e.getValue());
            }
        }
        return state;
    }

    private static final Map<BlockState, Map<String, String>> PROPERTIES_CACHE = new ConcurrentHashMap<>();

    /** Property values spelled exactly as Minecraft's own state strings spell them. */
    public static Map<String, String> propertiesOf(BlockState state) {
        if (state == null || state.getProperties().isEmpty()) return Collections.emptyMap();
        Map<String, String> cached = PROPERTIES_CACHE.get(state);
        if (cached != null) return cached;
        Map<String, String> out = new HashMap<>(state.getProperties().size() * 2);
        for (Property<?> prop : state.getProperties()) {
            out.put(prop.getName(), nameOf(state, prop));
        }
        Map<String, String> immutable = Collections.unmodifiableMap(out);
        PROPERTIES_CACHE.putIfAbsent(state, immutable);
        return immutable;
    }

    /** Cheap presence check for block-entity data without parsing SNBT. */
    public static boolean hasBlockEntityData(Block block) {
        if (block instanceof PlatformBlock pb) {
            return pb.hasBlockEntityNbt();
        }
        String snbt = block == null ? null : block.getDataKey();
        return snbt != null && !snbt.isEmpty();
    }

    /**
     * The block-entity data a block carries: exact from a world capture, else parsed
     * from its SNBT data key (blocks read back from a file); null when it has none.
     */
    public static NbtCompound blockEntityNbt(Block block) {
        if (block instanceof PlatformBlock pb) {
            return pb.getBlockEntityNbt();
        }
        String snbt = block == null ? null : block.getDataKey();
        if (snbt == null || snbt.isEmpty()) return null;
        try {
            return StringNbtReader.parse(InputDepth.checkNbt(snbt));
        } catch (Exception e) {
            return null;
        }
    }

    /** "minecraft:oak_stairs[facing=east,half=top,...]" — properties sorted by name. */
    public static String toStateString(BlockState state) {
        String id = Registries.BLOCK.getId(state.getBlock()).toString();
        Map<String, String> props = propertiesOf(state);
        if (props.isEmpty()) return id;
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
