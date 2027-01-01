package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import java.util.Arrays;
import java.util.Collection;

/**
 * Brigadier argument type for mathematical deform/generation expressions.
 * Reads either a quoted string ({@code "x**2 + z**2 < 100"}) or a single unquoted token preserving
 * balanced parentheses/brackets (such as {@code y+=sin(x, z)*3}), stopping at top-level whitespace so
 * trailing {@code OptionsArgument} options ({@code raw=true}, {@code origin=true}, {@code mask=}, {@code box=})
 * can follow.
 */
public final class ExpressionArgumentType implements ArgumentType<String> {

    private static final ExpressionArgumentType INSTANCE = new ExpressionArgumentType();
    private static final SimpleCommandExceptionType EMPTY_EXPRESSION =
        new SimpleCommandExceptionType(LocalizationService.translated("msg.arg.empty_expression"));
    private static final Collection<String> EXAMPLES = Arrays.asList(
        "y-=2",
        "y+=sin(x/5)*3",
        "\"x**2+y**2+z**2 < 200\""
    );

    private ExpressionArgumentType() {}

    public static ExpressionArgumentType expression() {
        return INSTANCE;
    }

    public static String getExpression(CommandContext<?> context, String name) {
        return context.getArgument(name, String.class);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        if (!reader.canRead()) {
            throw EMPTY_EXPRESSION.createWithContext(reader);
        }
        if (reader.peek() == '"') {
            String quoted = reader.readQuotedString();
            if (quoted.isBlank()) {
                throw EMPTY_EXPRESSION.createWithContext(reader);
            }
            return quoted;
        }
        int start = reader.getCursor();
        int depth = 0;
        while (reader.canRead() && (depth > 0 || !Character.isWhitespace(reader.peek()))) {
            char ch = reader.peek();
            if (ch == '(' || ch == '[' || ch == '{') depth++;
            else if ((ch == ')' || ch == ']' || ch == '}') && depth > 0) depth--;
            reader.skip();
        }
        String raw = reader.getString().substring(start, reader.getCursor());
        if (raw.isEmpty()) {
            throw EMPTY_EXPRESSION.createWithContext(reader);
        }
        return raw;
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }
}
