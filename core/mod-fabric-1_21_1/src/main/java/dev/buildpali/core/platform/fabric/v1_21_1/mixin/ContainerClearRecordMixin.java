package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaChanges;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.Clearable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** {@code /fill} and others empty a container before they replace it: {@code /bp run} notes it while it is still full. */
@Mixin(Clearable.class)
public interface ContainerClearRecordMixin {

    @Inject(method = "clear(Ljava/lang/Object;)V", at = @At("HEAD"), require = 1)
    private static void buildpali$beforeClear(Object cleared, CallbackInfo ci) {
        if (cleared instanceof BlockEntity data) VanillaChanges.beforeData(data);
    }
}
