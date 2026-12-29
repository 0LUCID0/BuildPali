package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaChanges;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An entity put into the world, unlike one that comes with a loading chunk: {@code /bp run} undoes only the first. */
@Mixin(ServerWorld.class)
public abstract class EntitySpawnRecordMixin {

    @Inject(method = "addEntity", at = @At("HEAD"), require = 1)
    private void buildpali$onSpawn(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        VanillaChanges.spawned(entity);
    }
}
