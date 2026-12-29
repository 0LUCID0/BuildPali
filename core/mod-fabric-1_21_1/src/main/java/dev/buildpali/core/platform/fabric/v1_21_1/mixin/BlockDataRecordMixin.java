package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaChanges;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.command.BlockDataObject;
import net.minecraft.nbt.NbtCompound;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** {@code /data} on a block changes its data without writing the block: {@code /bp run} notes the data before. */
@Mixin(BlockDataObject.class)
public abstract class BlockDataRecordMixin {

    @Shadow @Final private BlockEntity blockEntity;

    @Inject(method = "setNbt", at = @At("HEAD"), require = 1)
    private void buildpali$beforeData(NbtCompound nbt, CallbackInfo ci) {
        VanillaChanges.beforeData(this.blockEntity);
    }
}
