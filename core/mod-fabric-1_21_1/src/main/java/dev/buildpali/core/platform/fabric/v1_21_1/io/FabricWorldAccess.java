package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.registry.Registries;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.state.property.Property;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtString;

import java.util.Collections;
import java.util.Map;
import java.util.HashMap;
import java.util.Objects;

/**
 * Minimal WorldAccess adapter for Fabric server worlds.
 * Provides get/set using block resource IDs and preserves state properties where possible.
 */
public class FabricWorldAccess implements WorldAccess {
    private final ServerWorld world;

    public FabricWorldAccess(ServerWorld world) {
        this.world = world;
    }

    @Override
    public dev.buildpali.api.world.Block getBlock(BlockPos3i pos) {
        try {
            BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            BlockState st = world.getBlockState(bp);
            Identifier id = Registries.BLOCK.getId(st.getBlock());
            String sid = id != null ? id.toString() : "minecraft:air";

            // Extract state properties into a simple map (name -> stringValue)
            Map<String, String> props = new HashMap<>();
            try {
                for (Property<?> p : st.getBlock().getStateManager().getProperties()) {
                    try {
                        Object val = st.get(p);
                        props.put(p.getName(), Objects.toString(val, ""));
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable ignored) {}

            // Read block entity NBT if present
            Map<String, Object> beNbt = null;
            try {
                BlockEntity be = world.getBlockEntity(bp);
                if (be != null) {
                    NbtCompound tag = createNbtSafely(be);
                    if (tag != null) beNbt = nbtToMap(tag);
                }
            } catch (Throwable ignored) {}

            return new dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock(sid, Collections.unmodifiableMap(props), beNbt);
        } catch (Throwable t) {
            return new dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock("minecraft:air", Collections.emptyMap());
        }
    }

    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        if (block == null) return;
        try {
            String idStr = block.getId();
            Identifier id = Identifier.tryParse(idStr);
            net.minecraft.block.Block mcBlock = null;
            if (id != null) {
                mcBlock = Registries.BLOCK.get(id);
            }
            if (mcBlock == null) mcBlock = net.minecraft.block.Blocks.AIR;
            BlockState state = mcBlock.getDefaultState();

            // Apply provided properties if any (use StateManager to lookup Property by name)
            try {
                Map<String, String> props = block.getProperties();
                if (props != null && !props.isEmpty()) {
                    for (Map.Entry<String, String> e : props.entrySet()) {
                        try {
                            String name = e.getKey();
                            String sval = e.getValue();
                            Property<?> prop = mcBlock.getStateManager().getProperty(name);
                            if (prop == null) continue;
                            // parse the string value using the Property's parse method
                            // Use raw Property to avoid generic inference issues; parse via raw.parse()
                            @SuppressWarnings({"rawtypes", "unchecked"})
                            Property raw = (Property) prop;
                            try {
                                java.util.Optional parsed = raw.parse(sval);
                                if (parsed.isPresent()) {
                                    Object parsedVal = parsed.get();
                                    try {
                                        java.lang.reflect.Method withMethod = BlockState.class.getMethod("with", Property.class, Object.class);
                                        Object newState = withMethod.invoke(state, raw, parsedVal);
                                        if (newState instanceof BlockState) state = (BlockState) newState;
                                    } catch (NoSuchMethodException nsme) {
                                        // Fallback: attempt direct call with casted Comparable (best-effort)
                                        try { state = (BlockState) ((Object) state).getClass().getMethod("with", Property.class, Object.class).invoke(state, raw, parsedVal); } catch (Throwable inner) { /* ignore */ }
                                    } catch (Throwable ignored) {}
                                }
                            } catch (Throwable ignored) {}
                        } catch (Throwable ignored) {}
                    }
                }
            } catch (Throwable ignored) {}

            BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            // Schedule on server thread if not on main thread
            try {
                // Make final copies for lambda capture
                final BlockPos bpFinal = bp;
                final BlockState stateFinal = state;
                var srv = world.getServer();
                if (srv != null) {
                    srv.execute(() -> {
                        try { world.setBlockState(bpFinal, stateFinal, 3); } catch (Throwable ignored) {}
                        // After placing, apply block entity NBT if provided
                        try {
                            if (block instanceof dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock pb) {
                                Map<String, Object> nbtMap = pb.getNbt();
                                if (nbtMap != null && !nbtMap.isEmpty()) {
                                    BlockEntity beNew = world.getBlockEntity(bpFinal);
                                    if (beNew != null) {
                                        try {
                                            NbtCompound newTag = mapToNbt(nbtMap);
                                            applyNbtSafely(beNew, newTag);
                                            beNew.markDirty();
                                        } catch (Throwable ignored) {}
                                    }
                                }
                            }
                        } catch (Throwable ignored) {}
                    });
                } else {
                    world.setBlockState(bp, state, 3);
                }
            } catch (Throwable t) {
                // fallback
                world.setBlockState(bp, state, 3);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void setBlockPacked(long packedPos, int blockId) {
        // Optional: not implemented for now
    }

    @Override
    public String getWorldName() {
        try {
            return world.getRegistryKey().getValue().toString();
        } catch (Throwable t) {
            return "unknown";
        }
    }

    @Override
    public void flush() { /* no-op */ }

    @Override
    public void spawnEntity(dev.buildpali.api.world.EntityData entity) { /* no-op */ }

    @Override
    public void removeEntity(dev.buildpali.api.world.EntityData entity) { /* no-op */ }

    @Override
    public void modifyEntity(dev.buildpali.api.world.EntityData before, dev.buildpali.api.world.EntityData after) { /* no-op */ }

    // Helper: convert NbtCompound to Map<String,Object> (recursive conversion for compounds and lists)
    private static Map<String, Object> nbtToMap(NbtCompound tag) {
        Map<String, Object> out = new HashMap<>();
        try {
            for (String k : tag.getKeys()) {
                try {
                    NbtElement v = tag.get(k);
                    if (v == null) continue;
                    int t = v.getType();
                    switch (t) {
                        case 1: out.put(k, tag.getByte(k)); break;
                        case 2: out.put(k, tag.getShort(k)); break;
                        case 3: out.put(k, tag.getInt(k)); break;
                        case 4: out.put(k, tag.getLong(k)); break;
                        case 5: out.put(k, tag.getFloat(k)); break;
                        case 6: out.put(k, tag.getDouble(k)); break;
                        case 7: out.put(k, tag.getByteArray(k)); break;
                        case 11: out.put(k, tag.getIntArray(k)); break;
                        case 12: out.put(k, tag.getLongArray(k)); break;
                        case 8: out.put(k, tag.getString(k)); break;
                        case 9: // list
                        {
                            try {
                                NbtList list = (NbtList) v;
                                java.util.List<Object> arr = new java.util.ArrayList<>();
                                for (int i = 0; i < list.size(); i++) {
                                    try {
                                        NbtElement elem = list.get(i);
                                        if (elem == null) { arr.add(null); continue; }
                                        if (elem.getType() == NbtElement.COMPOUND_TYPE) {
                                            arr.add(nbtToMap((NbtCompound) elem));
                                        } else if (elem.getType() == NbtElement.LIST_TYPE) {
                                            // nested lists: convert recursively
                                            java.util.List<Object> nested = new java.util.ArrayList<>();
                                            NbtList nl = (NbtList) elem;
                                            for (int j = 0; j < nl.size(); j++) nested.add(nbtElementToObject(nl.get(j)));
                                            arr.add(nested);
                                        } else {
                                            // primitive in list: store as string for safety
                                            arr.add(elem.asString());
                                        }
                                    } catch (Throwable ignored) {}
                                }
                                out.put(k, arr);
                            } catch (Throwable ignored) { out.put(k, v.asString()); }
                            break;
                        }
                        case 10: // compound
                            out.put(k, nbtToMap((NbtCompound) v));
                            break;
                        default:
                            out.put(k, v.asString());
                            break;
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private static Object nbtElementToObject(NbtElement elem) {
        if (elem == null) return null;
        try {
            int t = elem.getType();
            switch (t) {
                case 10: return nbtToMap((NbtCompound) elem);
                case 9: {
                    NbtList list = (NbtList) elem;
                    java.util.List<Object> arr = new java.util.ArrayList<>();
                    for (int i = 0; i < list.size(); i++) arr.add(nbtElementToObject(list.get(i)));
                    return arr;
                }
                default: return elem.asString();
            }
        } catch (Throwable ignored) { return elem.asString(); }
    }

    // Helper: convert Map<String,Object> (primitive/string/list/compound) to NbtCompound (recursive)
    private static NbtCompound mapToNbt(Map<String, Object> map) {
        NbtCompound tag = new NbtCompound();
        try {
            for (Map.Entry<String, Object> e : map.entrySet()) {
                try {
                    String k = e.getKey();
                    Object v = e.getValue();
                    if (v == null) continue;
                    if (v instanceof Map) {
                        @SuppressWarnings("unchecked")
                        NbtCompound c = mapToNbt((Map<String, Object>) v);
                        tag.put(k, c);
                    } else if (v instanceof java.util.List) {
                        NbtList list = new NbtList();
                        for (Object it : (java.util.List<?>) v) {
                            try {
                                if (it instanceof Map) {
                                    list.add(mapToNbt((Map<String, Object>) it));
                                } else if (it instanceof java.util.List) {
                                    // nested list: serialize elements as strings or nested lists recursively
                                    // flatten nested list into NbtList of strings/compounds
                                    NbtList nl = new NbtList();
                                    for (Object ni : (java.util.List<?>) it) nl.add(NbtString.of(String.valueOf(ni)));
                                    list.add(nl);
                                } else {
                                    list.add(NbtString.of(String.valueOf(it)));
                                }
                            } catch (Throwable ignored) {}
                        }
                        tag.put(k, list);
                    } else if (v instanceof Byte) tag.putByte(k, (Byte) v);
                    else if (v instanceof Short) tag.putShort(k, (Short) v);
                    else if (v instanceof Integer) tag.putInt(k, (Integer) v);
                    else if (v instanceof Long) tag.putLong(k, (Long) v);
                    else if (v instanceof Float) tag.putFloat(k, (Float) v);
                    else if (v instanceof Double) tag.putDouble(k, (Double) v);
                    else if (v instanceof byte[]) tag.putByteArray(k, (byte[]) v);
                    else if (v instanceof int[]) tag.putIntArray(k, (int[]) v);
                    else if (v instanceof long[]) tag.putLongArray(k, (long[]) v);
                    else tag.putString(k, String.valueOf(v));
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return tag;
    }

    // Reflection helpers to adapt to different MCP mappings / method signatures across versions
    private static NbtCompound createNbtSafely(BlockEntity be) {
        try {
            // try zero-arg createNbt()
            try {
                java.lang.reflect.Method m = be.getClass().getMethod("createNbt");
                Object res = m.invoke(be);
                if (res instanceof NbtCompound) return (NbtCompound) res;
            } catch (NoSuchMethodException ignored) {}
            // try createNbt(NbtCompound)
            try {
                java.lang.reflect.Method m2 = be.getClass().getMethod("createNbt", NbtCompound.class);
                NbtCompound tmp = new NbtCompound();
                Object res = m2.invoke(be, tmp);
                if (res instanceof NbtCompound) return (NbtCompound) res;
                return tmp;
            } catch (NoSuchMethodException ignored) {}
            // try writeNbt / toNbt style
            try {
                java.lang.reflect.Method write = be.getClass().getMethod("writeNbt", NbtCompound.class);
                NbtCompound tmp = new NbtCompound();
                write.invoke(be, tmp);
                return tmp;
            } catch (NoSuchMethodException ignored) {}
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean applyNbtSafely(BlockEntity be, NbtCompound tag) {
        try {
            // try readNbt(NbtCompound) public
            try {
                java.lang.reflect.Method m = be.getClass().getMethod("readNbt", NbtCompound.class);
                m.invoke(be, tag);
                return true;
            } catch (NoSuchMethodException ignored) {}
            // try protected readNbt(NbtCompound, RegistryWrapper) via declared method and setAccessible
            try {
                java.lang.reflect.Method dm = be.getClass().getDeclaredMethod("readNbt", NbtCompound.class, Class.forName("net.minecraft.registry.RegistryWrapper$WrapperLookup"));
                dm.setAccessible(true);
                dm.invoke(be, tag, (Object) null);
                return true;
            } catch (Throwable ignored) {}
            // try writeNbt equivalent (some mappings use fromTag) - try declared method names
            try {
                java.lang.reflect.Method fromTag = be.getClass().getDeclaredMethod("fromTag", NbtCompound.class);
                fromTag.setAccessible(true);
                fromTag.invoke(be, tag);
                return true;
            } catch (Throwable ignored) {}
            // fallback: try a public method named readNbt with two params and pass null for second
            try {
                for (java.lang.reflect.Method m : be.getClass().getMethods()) {
                    if (m.getName().equals("readNbt") && m.getParameterCount() == 2) {
                        m.invoke(be, tag, (Object) null);
                        return true;
                    }
                }
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
        return false;
    }

}
