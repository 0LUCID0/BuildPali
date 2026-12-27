package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.LineVariables;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A completion request for a {@code /bp} line that ends in a {@code $name} is answered with the player's variables. */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class CommandCompletionMixin {

    @Redirect(method = "onRequestCommandCompletions", at = @At(value = "INVOKE", remap = false,
        target = "Lcom/mojang/brigadier/CommandDispatcher;getCompletionSuggestions(Lcom/mojang/brigadier/ParseResults;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Suggestions> buildpali$completeVariables(CommandDispatcher<ServerCommandSource> dispatcher,
                                                                       ParseResults<ServerCommandSource> parse) {
        return LineVariables.complete(dispatcher, parse);
    }
}
