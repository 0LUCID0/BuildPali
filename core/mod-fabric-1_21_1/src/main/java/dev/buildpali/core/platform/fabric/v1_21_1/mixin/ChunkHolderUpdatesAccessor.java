package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import it.unimi.dsi.fastutil.shorts.ShortSet;
import net.minecraft.server.world.ChunkHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes {@code ChunkHolder.blockUpdatesBySection} and {@code pendingBlockUpdates} so whole-section writes can
 * register one full-section delta packet directly without 4,096 per-block hash inserts.
 */
@Mixin(ChunkHolder.class)
public interface ChunkHolderUpdatesAccessor {

    @Accessor("blockUpdatesBySection")
    ShortSet[] buildpali$getBlockUpdatesBySection();

    @Accessor("pendingBlockUpdates")
    void buildpali$setPendingBlockUpdates(boolean pending);
}
