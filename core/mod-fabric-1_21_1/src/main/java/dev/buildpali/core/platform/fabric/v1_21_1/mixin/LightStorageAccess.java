package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.light.LightStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Section-level light storage access on the light thread, so a proven-dark area is written once per section, not per cell.
 */
@Mixin(LightStorage.class)
public interface LightStorageAccess {

    /** The light thread's working array, or null when the section has none. */
    @Invoker("getLightSection")
    ChunkNibbleArray buildpali$workingSection(long sectionPos, boolean cached);

    /** The working array made writable (copied once per update and marked dirty), or null when the section has none. */
    @Invoker("method_51547")
    ChunkNibbleArray buildpali$writableSection(long sectionPos);

    /** Queues the section and its neighbours for the client light update at the end of the light pass. */
    @Invoker("addNotifySections")
    void buildpali$notifyAround(long sectionPos);
}
