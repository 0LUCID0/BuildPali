package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.PatternSuggestionProvider;
import net.minecraft.server.command.ServerCommandSource;


import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Pattern argument: reads one pattern up to the next space ({@code stone,dirt}, {@code weight(80,minecraft:oak_log),glass})
 * and completes it through {@link dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.PatternSuggestionProvider}.
 */
public class PatternArgumentType implements ArgumentType<String> {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");

    private static final Collection<String> EXAMPLES = Arrays.asList(
        "stone",
        "minecraft:oak_log",
        "stone,dirt",
        "weight(80,minecraft:acacia_leaves),weight(20,minecraft:oak_log)"
    );

    private PatternArgumentType() {
    }

    public static PatternArgumentType pattern() {
        return new PatternArgumentType();
    }

    public static String getPattern(final CommandContext<?> context, final String name) {
        return context.getArgument(name, String.class);
    }

    @Override
    public String parse(final StringReader reader) throws CommandSyntaxException {
        return readToken(reader);
    }

    /** One pattern or mask: up to a space outside brackets (the one splitting rule both argument types use). */
    static String readToken(final StringReader reader) {
        final int start = reader.getCursor();

        // Read up to a space outside brackets, as Minecraft reads @e[type=zombie, distance=..5]: a space inside
        // touching(stone, 1..3) or oak_stairs[facing=north, half=top] stays in the argument
        int depth = 0;
        while (reader.canRead() && (depth > 0 || !Character.isWhitespace(reader.peek()))) {
            char ch = reader.peek();
            if (ch == '(' || ch == '[' || ch == '{') depth++;
            else if ((ch == ')' || ch == ']' || ch == '}') && depth > 0) depth--;
            reader.skip();
        }

        return reader.getString().substring(start, reader.getCursor());
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        // If running on server, delegate to our PatternSuggestionProvider to produce pattern suggestions.
        try {
            // Always delegate to PatternSuggestionProvider. The provider implementation is safe to run
            // without a ServerCommandSource (its 'source' parameter is not required for suggestions).
            return PatternSuggestionProvider.suggestPattern((ServerCommandSource) null, builder);
        } catch (Throwable t) {
            // If anything goes wrong, log minimally and return empty suggestions so tab doesn't hang.
            LOG.debug("Pattern suggestions failed", t);
            return Suggestions.empty();
        }
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }
}
