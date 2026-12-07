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
import java.util.concurrent.CompletableFuture;

/**
 * Brigadier argument type accepting a single coordinate axis ({@code x}, {@code y}, or {@code z}),
 * rejecting coordinates and trailing option tokens cleanly so sibling arguments parse without ambiguity.
 */
public final class AxisArgumentType implements ArgumentType<String> {

    private static final AxisArgumentType INSTANCE = new AxisArgumentType();
    private static final List<String> AXES = List.of("x", "y", "z");
    private static final DynamicCommandExceptionType INVALID_AXIS =
        new DynamicCommandExceptionType(v -> Text.literal("Axis must be x, y, or z: " + v));

    private AxisArgumentType() {}

    public static AxisArgumentType axis() {
        return INSTANCE;
    }

    public static String getAxis(CommandContext<?> context, String name) {
        return context.getArgument(name, String.class);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        String word = reader.readUnquotedString();
        String lower = word.toLowerCase(Locale.ROOT);
        if ((!"x".equals(lower) && !"y".equals(lower) && !"z".equals(lower))
                || (reader.canRead() && !Character.isWhitespace(reader.peek()))) {
            reader.setCursor(start);
            throw INVALID_AXIS.createWithContext(reader, word);
        }
        return lower;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        return CommandSource.suggestMatching(AXES, builder);
    }

    @Override
    public Collection<String> getExamples() {
        return AXES;
    }
}
