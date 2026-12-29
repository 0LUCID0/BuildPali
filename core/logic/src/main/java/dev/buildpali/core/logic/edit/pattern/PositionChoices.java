package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.expression.ExpressionParser;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** Resolves the bounded values of pick(...) for block data and entity placement before an edit writes to the world. */
public final class PositionChoices {
    static final ValueTemplate.Scope EMPTY = new ValueTemplate.Scope() {
        @Override public String value(String name) { return null; }
        @Override public Collection<String> names() { return Collections.emptyList(); }
    };

    private PositionChoices() {}

    public static boolean isChoice(String value) {
        return value.startsWith("pick(") && value.endsWith(")");
    }

    static List<String> values(String expression, ValueTemplate.Scope scope) {
        String body = expression.substring(5, expression.length() - 1).trim();
        List<String> options = new ArrayList<>();
        if (body.startsWith("list(") || body.contains("..") && body.indexOf(',') < 0) {
            for (ValueTemplate.Scope row : ValueTemplate.combinations(Collections.singletonMap("choice", body),
                    null, scope, ExpressionParser.VALUES)) {
                options.add(row.value("choice"));
            }
        } else {
            for (String word : MaskParser.splitTop(body, ',', false)) {
                options.add(ValueTemplate.fill(word.trim(), scope, ExpressionParser.VALUES));
            }
            if (options.size() < 2 || options.contains("") || body.startsWith(",") || body.endsWith(",") || body.contains(",,")) {
                throw new InputException("msg.parse.template.bad_range", "Invalid choice: " + body, "range", body);
            }
        }
        requireRoom(1, options.size(), expression);
        return options;
    }

    static void requireRoom(int count, int width, String expression) {
        if ((long) count * width > ValueTemplate.MAX_EXPANSIONS) {
            throw new InputException("msg.parse.template.range_too_long", "Too many choices in " + expression,
                "range", expression, "max", ValueTemplate.MAX_EXPANSIONS);
        }
    }

    /** One value for an entity field at its destination, reproducible across runs and independent of other fields. */
    public static String at(String expression, String field, long seed, BlockPos3i pos) {
        List<String> options = values(expression, EMPTY);
        long salt = PositionRandom.salt(field, expression);
        int index = PositionRandom.nextInt(PositionRandom.hash(seed, salt, pos.getX(), pos.getY(), pos.getZ()), options.size());
        return options.get(index);
    }
}
