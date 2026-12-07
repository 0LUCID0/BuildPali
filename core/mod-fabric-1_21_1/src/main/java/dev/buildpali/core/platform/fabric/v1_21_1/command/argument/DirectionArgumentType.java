package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.command.CommandSource;
import net.minecraft.text.Text;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Brigadier argument type accepting cardinal/vertical directions ({@code north}, {@code south},
 * {@code east}, {@code west}, {@code up}, {@code down}, {@code me}, or short forms {@code n/s/e/w/u/d}),
 * rejecting option tokens such as {@code box=...} or {@code -s} cleanly so optional sibling slots parse.
 */
public final class DirectionArgumentType implements ArgumentType<String> {

    private static final DirectionArgumentType INSTANCE = new DirectionArgumentType();
    private static final List<String> SUGGESTIONS = List.of("north", "south", "east", "west", "up", "down", "me");
    private static final Set<String> VALID = Set.of(
        "north", "south", "east", "west", "up", "down", "me",
        "n", "s", "e", "w", "u", "d"
    );
    private static final java.util.Map<String, String> SHORT_ALIASES = java.util.Map.of(
        "n", "north",
        "s", "south",
        "e", "east",
        "w", "west",
        "u", "up",
        "d", "down"
    );
    private static final DynamicCommandExceptionType INVALID_DIRECTION =
        new DynamicCommandExceptionType(v -> Text.translatable("msg.arg.invalid_direction", v));

    private DirectionArgumentType() {}

    public static DirectionArgumentType direction() {
        return INSTANCE;
    }

    public static String getDirection(CommandContext<?> context, String name) {
        return context.getArgument(name, String.class);
    }

    static String normalize(String lower) {
        return SHORT_ALIASES.getOrDefault(lower, lower);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        String word = reader.readUnquotedString();
        String lower = word.toLowerCase(Locale.ROOT);
        if (!VALID.contains(lower) || (reader.canRead() && !Character.isWhitespace(reader.peek()))) {
            reader.setCursor(start);
            throw INVALID_DIRECTION.createWithContext(reader, word);
        }
        return normalize(lower);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        return CommandSource.suggestMatching(SUGGESTIONS, builder);
    }

    @Override
    public Collection<String> getExamples() {
        return SUGGESTIONS;
    }
}
