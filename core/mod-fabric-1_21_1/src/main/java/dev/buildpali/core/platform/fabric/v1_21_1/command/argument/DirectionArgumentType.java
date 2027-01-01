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
 * Brigadier argument type accepting cardinal/vertical directions ({@code north}, {@code south},
 * {@code east}, {@code west}, {@code up}, {@code down}), relative ones ({@code me}, {@code forward}, {@code back},
 * {@code left}, {@code right}) and the alias packs' short forms ({@code n}, {@code u}),
 * rejecting option tokens such as {@code box=...} or {@code -s} cleanly so optional sibling slots parse.
 */
public final class DirectionArgumentType implements ArgumentType<String> {

    private static final DirectionArgumentType INSTANCE = new DirectionArgumentType();
    /** The words come from the direction keyword set; only canonical words are suggested. */
    private static final List<String> SUGGESTIONS = dev.buildpali.core.logic.type.Direction.SET.canonicalWords();
    private static final DynamicCommandExceptionType INVALID_DIRECTION =
        new DynamicCommandExceptionType(v -> LocalizationService.translated("msg.arg.invalid_direction", v));

    private DirectionArgumentType() {}

    public static DirectionArgumentType direction() {
        return INSTANCE;
    }

    /** One of the six directions; a relative word is read from where the source looks. */
    public static String getDirection(CommandContext<?> context, String name) {
        String direction = context.getArgument(name, String.class);
        return resolve(context.getSource(), dev.buildpali.core.logic.type.Direction.SET.parse(direction)).word();
    }

    /**
     * {@link #resolve} of {@code me}: where the command source looks. Read when the command is parsed, so a queued edit
     * keeps the look it was issued with.
     */
    public static String look(CommandContext<?> context) {
        return resolve(context.getSource(), dev.buildpali.core.logic.type.Direction.ME).word();
    }

    /**
     * The block direction {@code direction} is for {@code source}
     * ({@link dev.buildpali.core.logic.type.Direction#resolve}); without an entity {@code me} is up and {@code forward} north.
     */
    public static dev.buildpali.core.logic.type.Direction resolve(Object source, dev.buildpali.core.logic.type.Direction direction) {
        if (source instanceof net.minecraft.server.command.ServerCommandSource s && s.getEntity() != null)
            return direction.resolve(s.getEntity().getYaw(), s.getEntity().getPitch());
        return direction.resolve(180f, -90f);
    }

    /** What a completion says beside a direction word. */
    static String hint(String word) {
        return dev.buildpali.core.logic.type.Direction.block(word) == null ? "direction (player look)" : "direction";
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
                builder.suggest(w, Text.literal(hint(w)));
            }
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return SUGGESTIONS;
    }
}
