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
 * Brigadier argument type accepting flip/mirror directions ({@code north}, {@code south}, {@code east},
 * {@code west}, {@code up}, {@code down}, axes {@code x/y/z}, {@code me}, or {@code n/s/e/w/u/d}),
 * rejecting option tokens such as {@code box=...} cleanly so optional sibling slots parse.
 */
public final class FlipDirectionArgumentType implements ArgumentType<String> {

    private static final FlipDirectionArgumentType INSTANCE = new FlipDirectionArgumentType();
    /** The axis keyword set: x y z, me and every direction word; suggestions are its canonical words plus the directions. */
    private static final List<String> SUGGESTIONS = suggestions();

    private static List<String> suggestions() {
        List<String> words = new java.util.ArrayList<>(dev.buildpali.core.logic.type.Direction.SET.canonicalWords());
        for (String w : dev.buildpali.core.logic.type.Axis.SET.canonicalWords()) if (!words.contains(w)) words.add(w);
        return List.copyOf(words);
    }
    private static final DynamicCommandExceptionType INVALID_FLIP_DIRECTION =
        new DynamicCommandExceptionType(v -> Text.translatable("msg.arg.invalid_flip_direction", v));

    private FlipDirectionArgumentType() {}

    public static FlipDirectionArgumentType flipDirection() {
        return INSTANCE;
    }

    public static String getDirection(CommandContext<?> context, String name) {
        return context.getArgument(name, String.class);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        String word = reader.readUnquotedString();
        String lower = word.toLowerCase(Locale.ROOT);
        if (!dev.buildpali.core.logic.type.Axis.SET.accepts(lower) || (reader.canRead() && !Character.isWhitespace(reader.peek()))) {
            reader.setCursor(start);
            throw INVALID_FLIP_DIRECTION.createWithContext(reader, word);
        }
        // a direction word stays a direction (n -> north); x, y, z and me stay as typed
        return dev.buildpali.core.logic.type.Direction.SET.accepts(lower) ? DirectionArgumentType.normalize(lower) : dev.buildpali.core.logic.type.Axis.SET.parse(lower).word();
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
