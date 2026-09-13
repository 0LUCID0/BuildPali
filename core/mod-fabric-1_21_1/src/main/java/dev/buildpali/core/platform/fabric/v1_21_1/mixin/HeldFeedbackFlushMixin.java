package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import com.mojang.brigadier.ParseResults;
import dev.buildpali.core.platform.fabric.v1_21_1.service.CompassService;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A tool's last position, still held back from chat while its run of clicks settles (CompassService), goes out
 * before any command of the player's runs: chat shows where the selection went before what was done with it.
 */
@Mixin(CommandManager.class)
public abstract class HeldFeedbackFlushMixin {

    @Inject(method = "execute", at = @At("HEAD"), require = 1)
    private void buildpali$flushHeldFeedback(ParseResults<ServerCommandSource> parse, String command, CallbackInfo ci) {
        CompassService.flushHeld(parse.getContext().getSource().getPlayer());
    }
}
