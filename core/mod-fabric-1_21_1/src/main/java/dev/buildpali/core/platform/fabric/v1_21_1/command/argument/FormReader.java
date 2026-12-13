package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.core.logic.command.form.CommandForm;
import dev.buildpali.core.logic.command.syntax.OptionException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.server.command.ServerCommandSource;

/**
 * The one place that names the registry type of a command argument, and the reader of a parsed command into its
 * standard form ({@link CommandForm}); the command list with types ({@link #signatures}) comes from the same naming.
 *
 * <p>Parts: {@link #type} (argument to registry type expression), {@link #read} (parsed command to form),
 * {@link #signatures} (the typed command list, the frame of the generated spec, ROADMAP item 4 step 2).
 */
public final class FormReader {

    private FormReader() {}

    /**
     * The registry type expression of an argument node ({@code integer(1..256)}, {@code mask}, {@code options}), or
     * null for an argument type no registry type stands for (a test keeps the command tree free of those).
     */
    public static String type(ArgumentCommandNode<?, ?> node) {
        if (node.getCustomSuggestions() instanceof OptionsArgument.Completion) return "options";
        ArgumentType<?> t = node.getType();
        if (t instanceof IntegerArgumentType i)
            return ranged("integer", i.getMinimum(), Integer.MIN_VALUE, i.getMaximum(), Integer.MAX_VALUE);
        if (t instanceof LongArgumentType l)
            return ranged("integer", l.getMinimum(), Long.MIN_VALUE, l.getMaximum(), Long.MAX_VALUE);
        if (t instanceof DoubleArgumentType d)
            return ranged("number", d.getMinimum(), -Double.MAX_VALUE, d.getMaximum(), Double.MAX_VALUE);
        if (t instanceof FloatArgumentType f)
            return ranged("number", f.getMinimum(), -Float.MAX_VALUE, f.getMaximum(), Float.MAX_VALUE);
        if (t instanceof BoolArgumentType) return "boolean";
        if (t instanceof StringArgumentType s) return s.getType() == StringArgumentType.StringType.SINGLE_WORD ? "word" : "string";
        if (t instanceof PatternArgumentType) return "pattern";
        if (t instanceof MaskArgumentType) return "mask";
        if (t instanceof PointArgumentType) return "point";
        if (t instanceof DirectionArgumentType) return "direction";
        if (t instanceof AxisArgumentType) return "axis";
        if (t instanceof ExpressionArgumentType) return "expression";
        if (t instanceof IdentifierArgumentType) return "id";
        if (t instanceof dev.buildpali.core.platform.fabric.v1_21_1.command.argument.LayerBandsArgument) return "layers";
        return null;
    }

    /**
     * The standard form of a parsed command: its literal words, each argument with its registry type and typed text,
     * and its options read against what the slot declares (flags expanded).
     */
    public static CommandForm read(CommandContext<ServerCommandSource> ctx) throws OptionException {
        List<String> path = new ArrayList<>();
        List<CommandForm.Slot> slots = new ArrayList<>();
        Map<String, String> options = new LinkedHashMap<>();
        for (ParsedCommandNode<ServerCommandSource> parsed : ctx.getNodes()) {
            CommandNode<ServerCommandSource> node = parsed.getNode();
            String text = parsed.getRange().get(ctx.getInput());
            if (node instanceof LiteralCommandNode) {
                path.add(node.getName());
            } else if (node instanceof ArgumentCommandNode<ServerCommandSource, ?> arg) {
                if (arg.getCustomSuggestions() instanceof OptionsArgument.Completion c) {
                    options.putAll(OptionsArgument.read(text, c.declared(), ctx.getSource()).values());
                } else {
                    String type = type(arg);
                    slots.add(new CommandForm.Slot(arg.getName(), type == null ? "string" : type, text));
                }
            }
        }
        return new CommandForm(path, slots, options);
    }

    /**
     * One line per command that runs, below {@code root}: its words and its arguments as {@code <name:type>}
     * ({@code bp edit replace <from:mask> <to:pattern> <opts:options>}); an argument with no registry type shows
     * {@code ?}.
     */
    public static <S> List<String> signatures(CommandNode<S> root) {
        List<String> out = new ArrayList<>();
        walk(root, root.getName(), out, 0);
        return out;
    }

    /** {@link #signatures} of a dispatcher's {@code bp} root, for {@code CommandCatalog} (empty without one). */
    public static List<String> signaturesOf(Object dispatcher) {
        if (!(dispatcher instanceof com.mojang.brigadier.CommandDispatcher<?> d)) return List.of();
        CommandNode<?> bp = d.getRoot().getChild("bp");
        return bp == null ? List.of() : signatures(bp);
    }

    private static <S> void walk(CommandNode<S> node, String line, List<String> out, int depth) {
        if (depth > 24) return;
        if (node.getCommand() != null) out.add(line);
        if (node.getRedirect() != null) return;
        for (CommandNode<S> child : node.getChildren()) {
            String word = child instanceof ArgumentCommandNode<S, ?> a
                ? "<" + a.getName() + ":" + (type(a) == null ? "?" : type(a)) + ">"
                : child.getName();
            walk(child, line + " " + word, out, depth + 1);
        }
    }

    private static String ranged(String base, double min, double openMin, double max, double openMax) {
        boolean lo = min != openMin, hi = max != openMax;
        if (!lo && !hi) return base;
        return base + "(" + (lo ? plain(min) : "") + ".." + (hi ? plain(max) : "") + ")";
    }

    private static String plain(double v) {
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? Long.toString((long) v) : Double.toString(v);
    }
}
