package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import com.mojang.brigadier.ParseResults;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushRecipes;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Saved brushes ({@code /bp tool brush save}): a {@code /bp tool brush} command that binds a brush is
 * remembered as that brush's binding line. Every command passes through here (chat, the GUI's
 * command packet, tool and macro commands); only {@code /bp tool brush} ones cost anything. Nothing
 * is changed or cancelled.
 */
@Mixin(CommandManager.class)
public abstract class BrushRecipeCaptureMixin {

    @Inject(method = "execute", at = @At("HEAD"), require = 1)
    private void buildpali$beforeCommand(ParseResults<ServerCommandSource> parse, String command, CallbackInfo ci) {
        BrushRecipes.before(parse.getContext().getSource(), command);
    }

    @Inject(method = "execute", at = @At("RETURN"), require = 1)
    private void buildpali$afterCommand(ParseResults<ServerCommandSource> parse, String command, CallbackInfo ci) {
        BrushRecipes.after();
    }
}
