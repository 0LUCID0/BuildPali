package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.util.ChunkRefDebug;
import net.minecraft.server.world.ServerChunkLoadingManager;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.AbstractChunkHolder;
import net.minecraft.world.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.atomic.AtomicInteger;

/** DEBUG: records each chunk holder's loads (with who asked) and reference releases; see {@link ChunkRefDebug}. */
@Mixin(AbstractChunkHolder.class)
public abstract class ChunkLoadRefDebugMixin {

    @Shadow @Final protected ChunkPos pos;
    @Shadow @Final private AtomicInteger refCount;

    @Inject(method = "load", at = @At("RETURN"))
    private void buildpali$recordLoad(ChunkStatus status, ServerChunkLoadingManager manager,
                                      CallbackInfoReturnable<?> cir) {
        if (!ChunkRefDebug.ON) return;
        ChunkRefDebug.record(pos.toLong(), "load " + status + " -> ref " + refCount.get() + " by " + ChunkRefDebug.caller());
    }

    @Inject(method = "incrementRefCount", at = @At("RETURN"))
    private void buildpali$recordTake(CallbackInfo ci) {
        if (!ChunkRefDebug.ON) return;
        ChunkRefDebug.record(pos.toLong(), "take -> ref " + refCount.get());
    }

    @Inject(method = "decrementRefCount", at = @At("RETURN"))
    private void buildpali$recordRelease(CallbackInfo ci) {
        if (!ChunkRefDebug.ON) return;
        ChunkRefDebug.record(pos.toLong(), "release -> ref " + refCount.get());
    }
}
