package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.expression.ExpressionParser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The {@code ;}-separated commands a command brush runs at each point, in the same notation as every other template:
 * {@code $x} {@code $y} {@code $z} are the point, {@code $size} the radius, {@code $$name} the player's own variable.
 */
public final class BrushCommandText {

    /** The names a brush command can use. */
    public static final List<String> NAMES = Collections.unmodifiableList(Arrays.asList("x", "y", "z", "size"));

    private static final Pattern BRACES = Pattern.compile("\\{(x|y|z|size)\\}");

    private final List<String> commands;

    /**
     * @throws InputException when a command cannot be filled at any point (an unknown name, a place in braces): said when
     *                        the brush is bound, not at the first click
     */
    public BrushCommandText(String text) {
        List<String> read = new ArrayList<>();
        for (String part : text.split(";")) {
            String command = part.trim();
            if (command.startsWith("/")) command = command.substring(1);
            if (!command.isEmpty()) read.add(command);
        }
        this.commands = Collections.unmodifiableList(read);
        Matcher braces = BRACES.matcher(text);
        if (braces.find()) {
            String fixed = "$" + braces.group(1);
            throw new InputException("msg.parse.template.write_as", "Write it " + fixed, "fixed", fixed);
        }
        try {
            at(101, 67, 37, 5);
        } catch (InputException refused) {
            // a result that is no number at this point may be one at another
            boolean atThisPoint = refused.getCause() instanceof InputException
                && "msg.parse.template.not_finite".equals(((InputException) refused.getCause()).getKey());
            if (!atThisPoint) throw refused;
        }
    }

    /** The commands as written, without their leading slashes. */
    public List<String> commands() {
        return commands;
    }

    /** The commands to run at one point. */
    public List<String> at(int x, int y, int z, int size) {
        ValueTemplate.Scope scope = new ValueTemplate.Scope() {
            @Override
            public String value(String name) {
                switch (name) {
                    case "x": return String.valueOf(x);
                    case "y": return String.valueOf(y);
                    case "z": return String.valueOf(z);
                    case "size": return String.valueOf(size);
                    default: return null;
                }
            }

            @Override
            public Collection<String> names() {
                return NAMES;
            }
        };
        List<String> out = new ArrayList<>(commands.size());
        for (String command : commands) out.add(ValueTemplate.fill(command, scope, ExpressionParser.VALUES));
        return out;
    }
}
