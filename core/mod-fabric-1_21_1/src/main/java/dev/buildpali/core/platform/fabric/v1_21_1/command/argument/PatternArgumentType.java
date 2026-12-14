package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;
import dev.buildpali.core.logic.edit.mask.MaskParser;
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
        int start = reader.getCursor();
        String token = readToken(reader);
        // Let sibling <opts> slots take "name=value" options without <pattern> swallowing them.
        if (MaskParser.splitTop(token, '=', false).size() > 1) {
            reader.setCursor(start);
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().createWithContext(reader);
        }
        return token;
    }

    /** One pattern or mask: up to a space outside brackets (the one splitting rule both argument types use). */
    static String readToken(final StringReader reader) {
        String token = MaskParser.splitTop(reader.getRemaining(), ' ', false).get(0);
        reader.setCursor(reader.getCursor() + token.length());
        return token;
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
