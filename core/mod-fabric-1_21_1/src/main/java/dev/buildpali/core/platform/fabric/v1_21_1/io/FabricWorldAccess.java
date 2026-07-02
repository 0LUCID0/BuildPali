package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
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
import dev.buildpali.api.world.BlockPos3i;

/**
 * Minimal WorldAccess adapter for Fabric server worlds.
 * Provides get/set using block resource IDs and preserves state properties where possible.
 */
public class FabricWorldAccess implements WorldAccess {
    private final ServerWorld world;
    private static final java.util.logging.Logger LOGGER = java.util.logging.Logger.getLogger(FabricWorldAccess.class.getName());

    public FabricWorldAccess(ServerWorld world) {
        this.world = world;
    }

    @Override
    public dev.buildpali.api.world.Block getBlock(BlockPos3i pos) {
        try {
            BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            BlockState st = world.getBlockState(bp);
            Identifier id = Registries.BLOCK.getId(st.getBlock());
            String sid = java.util.Objects.toString(id, "minecraft:air");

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
            int bottomY = world.getBottomY();
            int topY = world.getTopY();
            if (pos.getY() < bottomY || pos.getY() >= topY) {
                LOGGER.warning("setBlock out of world bounds: " + pos + " (worldY=" + bottomY + ".." + (topY - 1) + ")");
                return;
            }
            String idStr = block.getId();
            Identifier id = Identifier.tryParse(idStr);
            if (id == null) {
                LOGGER.warning("Invalid block id: " + idStr + " at " + pos);
            }
            net.minecraft.block.Block mcBlock = null;
            if (id != null) {
                mcBlock = Registries.BLOCK.get(id);
            }
            if (mcBlock == null) {
                LOGGER.warning("Block not found in registry: " + idStr + " at " + pos + " (placing air)");
                mcBlock = net.minecraft.block.Blocks.AIR;
            }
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
                            // Keep generics and avoid raw cast - parse() returns Optional<?> on Property<?>
                            Property<?> raw = prop;
                            try {
                                java.util.Optional<?> parsed = raw.parse(sval);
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
                        try {
                            boolean placed = world.setBlockState(bpFinal, stateFinal, 3);
                            if (!placed) {
                                LOGGER.warning("setBlockState returned false at " + bpFinal + " for " + idStr);
                            }
                        } catch (Throwable t) {
                            LOGGER.warning("setBlockState failed at " + bpFinal + " for " + idStr + ": " + t.getMessage());
                        }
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
                    boolean placed = world.setBlockState(bp, state, 3);
                    if (!placed) {
                        LOGGER.warning("setBlockState returned false at " + bp + " for " + idStr);
                    }
                }
            } catch (Throwable t) {
                // fallback
                world.setBlockState(bp, state, 3);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void setBlockPacked(long packedPos, int blockId) {
        // Unpack coordinates from packed format
        try {
            int x = (int) ((packedPos >>> 38) & ((1L << 26) - 1L));
            int z = (int) ((packedPos >>> 12) & ((1L << 26) - 1L));
            int y = (int) (packedPos & ((1L << 12) - 1L));

            BlockPos3i pos = new BlockPos3i(x, y, z);
            BlockPos mcPos = new BlockPos(x, y, z);

            // Try GlobalBlockPalette first to get Block object
            Block block = null;
            try {
                Class<?> paletteClass = Class.forName("dev.buildpali.core.logic.palette.GlobalBlockPalette");
                Object blockObj = paletteClass.getMethod("getBlock", int.class).invoke(null, blockId);
                if (blockObj instanceof Block) {
                    block = (Block) blockObj;
                }
            } catch (Exception ignored) {}

            if (block != null) {
                // GlobalBlockPalette에서 가져온 블록 사용
                setBlock(pos, block);
                return;
            }

            // GlobalBlockPalette 없이도 작동하도록 fallback 추가
            // blockId로부터 블록을 재구성할 수 없으므로 적어도 돌(stone)이라도 배치
            // 더 나은 방법: 캐시된 블록 정보를 사용
            try {
                Class<?> paletteClass = Class.forName("dev.buildpali.core.logic.palette.GlobalBlockPalette");
                String canonical = (String) paletteClass.getMethod("getCanonical", int.class).invoke(null, blockId);
                if (canonical != null && !canonical.isEmpty()) {
                    // 정확한 블록 ID 획득
                    Identifier id = Identifier.tryParse(canonical);
                    if (id != null) {
                        net.minecraft.block.Block mcBlock = Registries.BLOCK.get(id);
                        if (mcBlock != null) {
                            BlockState state = mcBlock.getDefaultState();
                            var srv = world.getServer();
                            if (srv != null) {
                                srv.execute(() -> world.setBlockState(mcPos, state, 3));
                            } else {
                                world.setBlockState(mcPos, state, 3);
                            }
                            return;
                        }
                    }
                }
            } catch (Exception ignored) {}

            // 최후의 수단: setBlock with AIR (안전한 fallback)
            setBlock(pos, new SimpleBlock("minecraft:air", Collections.emptyMap()));
        } catch (Throwable t) {
            // Silent fail
        }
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
    @SuppressWarnings({"unchecked", "rawtypes"})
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
                                for (NbtElement elem : list) {
                                    try {
                                        if (elem == null) { arr.add(null); continue; }
                                        if (elem.getType() == NbtElement.COMPOUND_TYPE) {
                                            arr.add(nbtToMap((NbtCompound) elem));
                                        } else if (elem.getType() == NbtElement.LIST_TYPE) {
                                            // nested lists: convert recursively
                                            java.util.List<Object> nested = new java.util.ArrayList<>();
                                            NbtList nl = (NbtList) elem;
                                            for (NbtElement ne : nl) nested.add(nbtElementToObject(ne));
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
                     for (NbtElement ne : list) arr.add(nbtElementToObject(ne));
                     return arr;
                 }
                 default: return elem.asString();
             }
         } catch (Throwable ignored) { return elem.asString(); }
     }

    // Helper: convert Map<String,Object> (primitive/string/list/compound) to NbtCompound (recursive)
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static NbtCompound mapToNbt(Map<String, Object> map) {
         NbtCompound tag = new NbtCompound();
         try {
             for (Map.Entry<String, Object> e : map.entrySet()) {
                 try {
                     String k = e.getKey();
                     Object v = e.getValue();
                     if (v == null) continue;
                     if (v instanceof Map) {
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


