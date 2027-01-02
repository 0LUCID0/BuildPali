package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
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
 * Brigadier argument type for the axis keyword set ({@code x}, {@code y}, {@code z}, {@code me}, or a direction word
 * meaning its axis: {@code north} = {@code z}), rejecting coordinates and trailing option tokens cleanly so sibling arguments parse without ambiguity.
 */
public final class AxisArgumentType implements ArgumentType<String> {

    private static final AxisArgumentType INSTANCE = new AxisArgumentType();
    private static final List<String> AXES = dev.buildpali.core.logic.type.Axis.SET.canonicalWords();
    private static final DynamicCommandExceptionType INVALID_AXIS =
        new DynamicCommandExceptionType(v -> LocalizationService.translated("msg.arg.invalid_axis", v));

    private AxisArgumentType() {}

    public static AxisArgumentType axis() {
        return INSTANCE;
    }

    /** {@code x}, {@code y} or {@code z}; {@code me} becomes {@link #look}. */
    public static String getAxis(CommandContext<?> context, String name) {
        String axis = context.getArgument(name, String.class);
        return "me".equals(axis) ? look(context) : axis;
    }

    /** The axis of {@link DirectionArgumentType#look}: the one the player looks along. */
    public static String look(CommandContext<?> context) {
        return dev.buildpali.core.logic.type.Direction.SET.parse(DirectionArgumentType.look(context)).axis().word();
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
        if (!dev.buildpali.core.logic.type.Axis.SET.accepts(lower) || (reader.canRead() && !Character.isWhitespace(reader.peek()))) {
            reader.setCursor(start);
            throw INVALID_AXIS.createWithContext(reader, word);
        }
        return dev.buildpali.core.logic.type.Axis.SET.parse(lower).word();
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        String rem = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String w : AXES) {
            if (w.startsWith(rem)) {
                builder.suggest(w, Text.literal("me".equals(w) ? "axis (player look)" : "axis"));
            }
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return AXES;
    }
}
