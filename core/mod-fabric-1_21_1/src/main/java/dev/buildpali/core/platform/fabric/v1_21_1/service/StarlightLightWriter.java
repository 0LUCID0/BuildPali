package dev.buildpali.core.platform.fabric.v1_21_1.service;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.WorldChunk;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stored light levels written into a Starlight engine's own arrays - ScalableLux's and Moonrise's keep each chunk's
 * light in SWMRNibbleArrays beside the game's storage and ignore light data handed to the engine the way chunk data
 * arrives (Moonrise's enqueueSectionData does nothing): /bp world setblocklight, setskylight and removelighting set
 * nothing with them. Found by reflection (neither mod is a dependency): the chunk's getBlockNibbles / getSkyNibbles
 * (ScalableLux) or starlight$getBlockNibbles / starlight$getSkyNibbles (Moonrise), the array's set, updateVisible.
 */
final class StarlightLightWriter {

    private StarlightLightWriter() {}

    private record Access(Method nibbles, Method initialised, Method nonNull, Method set, Method publish) {}

    /** Per chunk class and light type: how to reach its arrays, or none (the game's own engine). */
    private static final Map<String, Access> ACCESS = new ConcurrentHashMap<>();
    private static final Access NONE = new Access(null, null, null, null, null);

    /**
     * Writes {@code sections} (each a whole section's levels) into the chunk's Starlight arrays; false when the light
     * engine is the game's (no such arrays) and nothing was written.
     */
    static boolean write(ServerWorld world, LightType type, Map<Long, ChunkNibbleArray> sections) {
        int minLightSection = world.getBottomSectionCoord() - 1;
        for (Map.Entry<Long, ChunkNibbleArray> e : sections.entrySet()) {
            if (e.getValue() == null) continue;
            ChunkSectionPos sp = ChunkSectionPos.from(e.getKey());
            WorldChunk chunk = world.getChunkManager().getWorldChunk(sp.getSectionX(), sp.getSectionZ());
            if (chunk == null) continue;
            Access a = access(chunk, type);
            if (a == NONE) return false;
            try {
                Object[] arrays = (Object[]) a.nibbles().invoke(chunk);
                int i = sp.getSectionY() - minLightSection;
                if (arrays == null || i < 0 || i >= arrays.length || arrays[i] == null) continue;
                Object nib = arrays[i];
                if (!(Boolean) a.initialised().invoke(nib)) a.nonNull().invoke(nib);
                ChunkNibbleArray levels = e.getValue();
                for (int y = 0; y < 16; y++)
                    for (int z = 0; z < 16; z++)
                        for (int x = 0; x < 16; x++) a.set().invoke(nib, x, y, z, levels.get(x, y, z));
                a.publish().invoke(nib);
                chunk.setNeedsSaving(true);
            } catch (ReflectiveOperationException | RuntimeException ex) {
                throw new IllegalStateException("could not write light into the light engine's arrays", ex);
            }
        }
        return true;
    }

    private static Access access(WorldChunk chunk, LightType type) {
        return ACCESS.computeIfAbsent(chunk.getClass().getName() + "|" + type, k -> {
            String kind = type == LightType.SKY ? "Sky" : "Block";
            for (String name : new String[]{"get" + kind + "Nibbles", "starlight$get" + kind + "Nibbles"}) {
                try {
                    Method m = chunk.getClass().getMethod(name);
                    Class<?> nib = m.getReturnType().getComponentType();
                    return new Access(m, nib.getMethod("isInitialisedUpdating"), nib.getMethod("setNonNull"),
                        nib.getMethod("set", int.class, int.class, int.class, int.class), nib.getMethod("updateVisible"));
                } catch (NoSuchMethodException ignored) {
                }
            }
            return NONE;
        });
    }
}
