package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import net.minecraft.server.network.ChunkDataSender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the chunks-per-tick rate a client last reported to vanilla's chunk batching, so edit resends follow the
 * same per-client flow control instead of a fixed rate.
 */
@Mixin(ChunkDataSender.class)
public interface ChunkDataSenderAccessor {

    @Accessor("desiredBatchSize")
    float buildpali$getDesiredBatchSize();

    @Accessor("maxUnacknowledgedBatches")
    int buildpali$getMaxUnacknowledgedBatches();
}
