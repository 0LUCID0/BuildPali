package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import net.minecraft.server.world.ChunkHolder;
import net.minecraft.server.world.ServerChunkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * {@code ServerChunkManager.getChunkHolder} is private, so telling the clients about a block goes through
 * {@code markForUpdate}, which looks the chunk's holder up again for every block — a million times in a big edit.
 * A bulk write takes the holder once per chunk (see FabricWorldAccess) and marks the blocks on it directly.
 */
@Mixin(ServerChunkManager.class)
public interface ChunkHolderLookupInvoker {

    @Invoker("getChunkHolder")
    ChunkHolder buildpali$getChunkHolder(long chunkPos);
}
