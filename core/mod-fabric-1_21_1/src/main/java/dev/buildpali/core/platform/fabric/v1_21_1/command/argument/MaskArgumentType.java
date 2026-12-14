package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.core.logic.edit.mask.MaskCompletion;
import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.pattern.PatternCompletion;
import dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.PatternSuggestionProvider;
import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.text.Text;

/**
 * Mask argument: one mask up to the next space outside brackets ({@code #solid&!stone}, {@code above(stone)}), the
 * slot that matches blocks where a pattern places them, so options can follow it and Tab offers mask functions and blocks.
 */
public final class MaskArgumentType implements ArgumentType<String> {

    private static final Collection<String> EXAMPLES = Arrays.asList("stone", "#solid&!stone", "above(grass_block)", "existing()");

    private MaskArgumentType() {
    }

    public static MaskArgumentType mask() {
        return new MaskArgumentType();
    }

    public static String getMask(CommandContext<?> context, String name) {
        return context.getArgument(name, String.class);
    }

    @Override
    public String parse(StringReader reader) {
        return PatternArgumentType.readToken(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        PatternCompletion.Point point = MaskCompletion.at(builder.getRemaining().toLowerCase(Locale.ROOT));
        for (String f : MaskCompletion.functions(point.word)) {
            String key = f.substring(0, f.indexOf('('));
            String usage = MaskFunctions.USAGE.get(key);
            if (usage != null) builder.suggest(point.head + f, Text.literal(usage));
            else builder.suggest(point.head + f);
        }
        return PatternSuggestionProvider.suggestBlocks(builder, point.head, point.word);
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }
}
