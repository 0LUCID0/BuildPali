package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * A share of something (density, chance, threshold) from 0 to 1 in every command, as in patterns, masks and vanilla's
 * {@code integrity}; a percentage out of WorldEdit habit is refused with the number to type instead.
 */
public final class RatioArgumentType implements ArgumentType<Double> {

    private static final RatioArgumentType INSTANCE = new RatioArgumentType();
    private static final List<String> COMMON = List.of("0.1", "0.3", "0.5", "1");
    private static final Dynamic2CommandExceptionType PERCENT =
        new Dynamic2CommandExceptionType((typed, ratio) -> LocalizationService.translated("msg.arg.ratio_percent", typed, ratio));
    private static final DynamicCommandExceptionType RANGE =
        new DynamicCommandExceptionType(typed -> LocalizationService.translated("msg.arg.ratio_range", typed));

    private RatioArgumentType() {}

    public static RatioArgumentType ratio() {
        return INSTANCE;
    }

    public static double getRatio(CommandContext<?> context, String name) {
        return context.getArgument(name, Double.class);
    }

    /** The share in whole percent, for the brushes that keep it so. */
    public static int getPercent(CommandContext<?> context, String name) {
        return percent(getRatio(context, name));
    }

    /** {@code ratio} in whole percent; a share above 0 stays above 0. */
    public static int percent(double ratio) {
        return ratio > 0 ? Math.max(1, (int) Math.round(ratio * 100)) : 0;
    }

    /** {@code ratio} without an exponent, for an engine line. */
    public static String text(double ratio) {
        return BigDecimal.valueOf(ratio).stripTrailingZeros().toPlainString();
    }

    /** {@code percent} (a slider's value) as a command writes it: 30 is {@code 0.3}. */
    public static String ofPercent(double percent) {
        return BigDecimal.valueOf(percent).movePointLeft(2).stripTrailingZeros().toPlainString();
    }

    @Override
    public Double parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        double value = reader.readDouble();
        if (value >= 0 && value <= 1) return value;
        String typed = reader.getString().substring(start, reader.getCursor());
        reader.setCursor(start);
        if (value > 1 && value <= 100) throw PERCENT.createWithContext(reader, typed, ofPercent(value));
        throw RANGE.createWithContext(reader, typed);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        for (String s : COMMON) if (s.startsWith(builder.getRemaining())) builder.suggest(s);
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return COMMON;
    }
}
