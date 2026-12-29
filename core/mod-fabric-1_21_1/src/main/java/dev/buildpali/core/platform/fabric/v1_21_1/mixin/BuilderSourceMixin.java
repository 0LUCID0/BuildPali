package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.command.HeldResult;
import dev.buildpali.core.platform.fabric.v1_21_1.command.ServerBuilder;
import net.minecraft.command.FixedCommandAction;
import net.minecraft.server.command.AbstractServerCommandSource;
import net.minecraft.server.command.ServerCommandSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The one place where the game runs a command, typed, in a command block or in a function: a command of ours gets who
 * builds when no player does, and a result that can wait for its edit.
 */
@Mixin(FixedCommandAction.class)
public abstract class BuilderSourceMixin {

    @Shadow
    @Final
    private CommandContext<?> context;

    @ModifyVariable(
        method = "execute(Lnet/minecraft/server/command/AbstractServerCommandSource;Lnet/minecraft/command/CommandExecutionContext;Lnet/minecraft/command/Frame;)V",
        at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private AbstractServerCommandSource<?> buildpali$withBuilder(AbstractServerCommandSource<?> source) {
        if (!(source instanceof ServerCommandSource given) || !ServerBuilder.isOurs(this.context)) return source;
        return HeldResult.on(ServerBuilder.forCommand(given, this.context));
    }
}
