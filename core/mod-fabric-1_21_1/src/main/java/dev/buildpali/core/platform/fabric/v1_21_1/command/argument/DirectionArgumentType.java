package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import dev.buildpali.core.logic.command.syntax.CommandVariables;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.text.Text;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Brigadier argument type accepting cardinal/vertical directions ({@code north}, {@code south},
 * {@code east}, {@code west}, {@code up}, {@code down}, {@code me}, or short forms {@code n/s/e/w/u/d}),
 * rejecting option tokens such as {@code box=...} or {@code -s} cleanly so optional sibling slots parse.
 */
public final class DirectionArgumentType implements ArgumentType<String> {

    private static final DirectionArgumentType INSTANCE = new DirectionArgumentType();
    /** The words come from the direction keyword set; only canonical words are suggested. */
    private static final List<String> SUGGESTIONS = dev.buildpali.core.logic.type.Direction.SET.canonicalWords();
    private static final DynamicCommandExceptionType INVALID_DIRECTION =
        new DynamicCommandExceptionType(v -> Text.translatable("msg.arg.invalid_direction", v));

    private DirectionArgumentType() {}

    public static DirectionArgumentType direction() {
        return INSTANCE;
    }

    /** One of the six directions; {@code me} becomes {@link #look}. */
    public static String getDirection(CommandContext<?> context, String name) {
        String direction = context.getArgument(name, String.class);
        return "me".equals(direction) ? look(context) : direction;
    }

    /**
     * Where the command source looks, by {@link dev.buildpali.core.logic.type.Direction#fromLook} (the one rule for
     * {@code me}); {@code up} without an entity. Read when the command is parsed, so a queued edit keeps the look it was
     * issued with.
     */
    public static String look(CommandContext<?> context) {
        if (context.getSource() instanceof net.minecraft.server.command.ServerCommandSource source && source.getEntity() != null)
            return dev.buildpali.core.logic.type.Direction.fromLook(source.getEntity().getYaw(), source.getEntity().getPitch()).word();
        return "up";
    }

    static String normalize(String lower) {
        return dev.buildpali.core.logic.type.Direction.SET.parse(lower).word();
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        int place = CommandVariables.takesPlace(reader.getRemaining());
        if (place > 0) {
            reader.setCursor(start + place);
            return "me";
        }
        String word = reader.readUnquotedString();
        String lower = word.toLowerCase(Locale.ROOT);
        if (!dev.buildpali.core.logic.type.Direction.SET.accepts(lower) || (reader.canRead() && !Character.isWhitespace(reader.peek()))) {
            reader.setCursor(start);
            throw INVALID_DIRECTION.createWithContext(reader, word);
        }
        return normalize(lower);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        String rem = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String w : SUGGESTIONS) {
            if (w.startsWith(rem)) {
                builder.suggest(w, Text.literal("me".equals(w) ? "direction (player look)" : "direction"));
            }
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return SUGGESTIONS;
    }
}
