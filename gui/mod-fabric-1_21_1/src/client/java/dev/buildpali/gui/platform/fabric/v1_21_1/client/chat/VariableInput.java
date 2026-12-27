package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.core.logic.command.syntax.CommandVariables;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.minecraft.command.CommandSource;

/** Reads and completes the {@code /bp} line typed in the editor's inputs with {@code $name}s in it, as the game's chat does. */
public final class VariableInput {

    private VariableInput() {}

    private static Predicate<String> categories(CommandDispatcher<CommandSource> dispatcher) {
        return word -> {
            var bp = dispatcher.getRoot().getChild("bp");
            return bp != null && bp.getChild(word) instanceof LiteralCommandNode<?>;
        };
    }

    /** Reads {@code command} (without the slash) so that a {@code $name} does not stop it. */
    public static ParseResults<CommandSource> parse(CommandDispatcher<CommandSource> dispatcher, String command, CommandSource source) {
        return CommandVariables.read(command, categories(dispatcher), line -> dispatcher.parse(line, source),
            read -> read.getReader().getCursor());
    }

    /** Completes {@code command} at {@code cursor}; the server knows the variables, so it is asked for a {@code $name}. */
    public static CompletableFuture<Suggestions> complete(CommandDispatcher<CommandSource> dispatcher, String command,
                                                          int cursor, CommandSource source) {
        ParseResults<CommandSource> parse = parse(dispatcher, command, source);
        String typed = command.substring(0, cursor);
        return CommandVariables.typed(typed, categories(dispatcher)) == null
            ? dispatcher.getCompletionSuggestions(parse, cursor)
            : source.getCompletions(parse.getContext().build(typed));
    }
}
