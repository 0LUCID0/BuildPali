package dev.buildpali.core.platform.fabric.v1_21_1.mixin.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.LineVariables;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.screen.ChatInputSuggestor;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.command.CommandSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The chat and command block input: a {@code $name} in a {@code /bp} line is not marked red where a number, direction or
 * point is due, the arguments after it still complete, and the name itself completes. Without it only the display is worse.
 */
@Mixin(ChatInputSuggestor.class)
public abstract class ChatVariablesMixin {

    @Shadow
    @Final
    TextFieldWidget textField;

    @Redirect(method = "refresh", require = 0, at = @At(value = "INVOKE", remap = false,
        target = "Lcom/mojang/brigadier/CommandDispatcher;parse(Lcom/mojang/brigadier/StringReader;Ljava/lang/Object;)Lcom/mojang/brigadier/ParseResults;"))
    private ParseResults<CommandSource> buildpali$readPlaces(CommandDispatcher<CommandSource> dispatcher,
                                                             StringReader reader, Object source) {
        return LineVariables.read(dispatcher, reader, (CommandSource) source);
    }

    @Redirect(method = "refresh", require = 0, at = @At(value = "INVOKE", remap = false,
        target = "Lcom/mojang/brigadier/CommandDispatcher;getCompletionSuggestions(Lcom/mojang/brigadier/ParseResults;I)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Suggestions> buildpali$completeNames(CommandDispatcher<CommandSource> dispatcher,
                                                                   ParseResults<CommandSource> parse, int cursor) {
        return LineVariables.complete(dispatcher, parse, this.textField.getText(), cursor);
    }
}
