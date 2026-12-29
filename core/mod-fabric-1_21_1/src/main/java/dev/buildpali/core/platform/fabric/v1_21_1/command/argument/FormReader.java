package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.core.logic.command.form.CommandForm;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.OptionException;
import dev.buildpali.core.logic.command.syntax.PosOption;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.type.Direction;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.command.argument.Vec3ArgumentType;
import net.minecraft.server.command.ServerCommandSource;

/**
 * The one place that names the registry type of a command argument, and the reader of a parsed command into its
 * standard form ({@link CommandForm}); the command list with types ({@link #signatures}) and pre-execution validator
 * ({@link #validate}) come from the same naming.
 *
 * <p>Parts: {@link #type} (argument to registry type expression), {@link #read} (parsed command to form),
 * {@link #signatures} (the typed command list, the frame of the generated spec),
 * {@link #validate} (pre-execution command and option validation).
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
        if (t instanceof RatioArgumentType) return "number(0..1)";
        if (t instanceof BoolArgumentType) return "boolean";
        if (t instanceof StringArgumentType s) return s.getType() == StringArgumentType.StringType.SINGLE_WORD ? "word" : "string";
        if (t instanceof PatternArgumentType) return "pattern";
        if (t instanceof MaskArgumentType) return "mask";
        if (t instanceof PointArgumentType) return "point";
        if (t instanceof DirectionArgumentType) return "direction";
        if (t instanceof AxisArgumentType) return "axis";
        if (t instanceof ExpressionArgumentType) return "expression";
        if (t instanceof IdentifierArgumentType) return "id";
        if (t instanceof EntityArgumentType) return "entities";
        return null;
    }

    /** What number {@code word} is when {@code node} reads it, {@code VALUE} when it is read as a text. */
    public static CommandOptions.Kind numberKind(CommandNode<?> node, String word) {
        if (!(node instanceof ArgumentCommandNode<?, ?> arg)) return CommandOptions.Kind.VALUE;
        if (arg.getCustomSuggestions() instanceof OptionsArgument.Completion options) {
            CommandOptions.Kind kind = options.declared().get(word.substring(0, Math.max(0, word.indexOf('='))));
            return kind == CommandOptions.Kind.NUMBER || kind == CommandOptions.Kind.WHOLE ? kind : CommandOptions.Kind.VALUE;
        }
        ArgumentType<?> t = arg.getType();
        if (t instanceof IntegerArgumentType || t instanceof LongArgumentType || t instanceof PointArgumentType
            || t instanceof BlockPosArgumentType) return CommandOptions.Kind.WHOLE;
        if (t instanceof DoubleArgumentType || t instanceof FloatArgumentType || t instanceof RatioArgumentType
            || t instanceof Vec3ArgumentType) return CommandOptions.Kind.NUMBER;
        return CommandOptions.Kind.VALUE;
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

    /**
     * Validates a single {@code /bp} command line against the Brigadier tree and {@link OptionsArgument} declarations
     * without running it or mutating the world.
     */
    @SuppressWarnings("unchecked")
    public static CommandValidation.Result validate(Object dispatcherObj, Object sourceObj, String line) {
        String raw = line == null ? "" : line.trim();
        String clean = raw.startsWith("/") ? raw.substring(1).trim() : raw;
        if (clean.isEmpty()) {
            return CommandValidation.Result.fail("", 0, "Empty command", List.of("bp"), "/bp help");
        }
        if (!(dispatcherObj instanceof CommandDispatcher<?>)) {
            return CommandValidation.Result.fail(clean, 0, "Dispatcher unavailable", List.of("bp"), "/bp help");
        }
        CommandDispatcher<ServerCommandSource> dispatcher = (CommandDispatcher<ServerCommandSource>) dispatcherObj;
        ServerCommandSource src = sourceObj instanceof ServerCommandSource s ? s : null;
        ParseResults<ServerCommandSource> parsed = dispatcher.parse(clean, src);

        CommandContextBuilder<ServerCommandSource> deepest = parsed.getContext();
        while (deepest.getChild() != null) deepest = deepest.getChild();
        CommandNode<ServerCommandSource> deepestNode = deepest.getNodes().isEmpty()
            ? dispatcher.getRoot()
            : deepest.getNodes().get(deepest.getNodes().size() - 1).getNode();
        String parsedPrefix = prefixText(clean, deepest);

        if (!parsed.getExceptions().isEmpty()) {
            CommandSyntaxException ex = deepestException(parsed.getExceptions());
            int pos = Math.max(0, Math.min(clean.length(), ex.getCursor()));
            String msg = ex.getRawMessage().getString();
            List<String> expected = expectedChildren(deepestNode, src);
            String example = exampleForFailure(parsedPrefix, deepestNode, src);
            return CommandValidation.Result.fail(clean, pos, msg, expected, example);
        }
        if (parsed.getReader().canRead()) {
            int pos = parsed.getReader().getCursor();
            List<String> expected = expectedChildren(deepestNode, src);
            String example = exampleForFailure(parsedPrefix, deepestNode, src);
            return CommandValidation.Result.fail(clean, pos, "Unexpected argument", expected, example);
        }
        if (deepest.getCommand() == null) {
            List<String> expected = expectedChildren(deepestNode, src);
            String example = exampleForFailure(parsedPrefix, deepestNode, src);
            return CommandValidation.Result.fail(clean, clean.length(), "Incomplete command", expected, example);
        }

        for (ParsedCommandNode<ServerCommandSource> pNode : allParsedNodes(parsed.getContext())) {
            if (pNode.getNode() instanceof ArgumentCommandNode<ServerCommandSource, ?> arg
                    && arg.getCustomSuggestions() instanceof OptionsArgument.Completion comp) {
                String text = pNode.getRange().get(clean);
                int optStart = pNode.getRange().getStart();
                String beforeOpts = clean.substring(0, optStart).trim();
                List<String> optExpected = optionExpected(comp.declared());
                String optExample = optionExample(beforeOpts, comp.declared());
                CommandOptions opts;
                try {
                    opts = OptionsArgument.read(text, comp.declared(), src);
                } catch (OptionException e) {
                    return CommandValidation.Result.fail(clean, optStart,
                        "Invalid option '" + e.word() + "' (" + e.key() + ")", optExpected, optExample);
                }
                String optValueError = validateOptionValues(opts, comp.values());
                if (optValueError != null) {
                    return CommandValidation.Result.fail(clean, optStart, optValueError, optExpected, optExample);
                }
            }
        }
        return CommandValidation.Result.ok(clean);
    }

    private static List<ParsedCommandNode<ServerCommandSource>> allParsedNodes(CommandContextBuilder<ServerCommandSource> root) {
        List<ParsedCommandNode<ServerCommandSource>> nodes = new ArrayList<>();
        for (CommandContextBuilder<ServerCommandSource> c = root; c != null; c = c.getChild()) {
            nodes.addAll(c.getNodes());
        }
        return nodes;
    }

    private static CommandSyntaxException deepestException(Map<CommandNode<ServerCommandSource>, CommandSyntaxException> map) {
        CommandSyntaxException best = null;
        for (CommandSyntaxException e : map.values()) {
            if (best == null || e.getCursor() > best.getCursor()) best = e;
        }
        return best;
    }

    private static String prefixText(String clean, CommandContextBuilder<ServerCommandSource> ctx) {
        List<ParsedCommandNode<ServerCommandSource>> nodes = ctx.getNodes();
        if (nodes.isEmpty()) return "";
        int end = nodes.get(nodes.size() - 1).getRange().getEnd();
        end = Math.max(0, Math.min(clean.length(), end));
        return clean.substring(0, end).trim();
    }

    private static List<String> expectedChildren(CommandNode<ServerCommandSource> node, ServerCommandSource src) {
        if (node == null) return List.of();
        List<String> out = new ArrayList<>();
        for (CommandNode<ServerCommandSource> child : node.getChildren()) {
            if (src != null && !child.canUse(src)) continue;
            if (child instanceof LiteralCommandNode<?> lit) {
                out.add(lit.getLiteral());
            } else if (child instanceof ArgumentCommandNode<?, ?> arg) {
                if (arg.getCustomSuggestions() instanceof OptionsArgument.Completion comp) {
                    for (Map.Entry<String, CommandOptions.Kind> e : comp.declared().entrySet()) {
                        out.add(e.getKey() + "=" + (e.getValue() == CommandOptions.Kind.BOOLEAN ? "true" : ""));
                    }
                } else {
                    String t = type(arg);
                    out.add("<" + arg.getName() + ":" + (t == null ? "?" : t) + ">");
                }
            }
        }
        return out;
    }

    private static String exampleForFailure(String prefix, CommandNode<ServerCommandSource> node, ServerCommandSource src) {
        if (node == null) return "/bp help";
        StringBuilder sb = new StringBuilder();
        String p = prefix == null ? "" : prefix.trim();
        if (p.isEmpty()) sb.append("/bp");
        else sb.append('/').append(p);

        CommandNode<ServerCommandSource> cur = node;
        for (int depth = 0; depth < 8 && cur != null; depth++) {
            if (cur.getCommand() != null && depth > 0) break;
            CommandNode<ServerCommandSource> next = pickSampleChild(cur, src);
            if (next == null) break;
            if (next instanceof LiteralCommandNode<?> lit) {
                sb.append(' ').append(lit.getLiteral());
            } else if (next instanceof ArgumentCommandNode<?, ?> arg) {
                String sample = sampleValue(arg);
                if (!sample.isEmpty()) sb.append(' ').append(sample);
            }
            cur = next;
        }
        return sb.toString();
    }

    private static CommandNode<ServerCommandSource> pickSampleChild(CommandNode<ServerCommandSource> parent,
                                                                    ServerCommandSource src) {
        CommandNode<ServerCommandSource> fallback = null;
        for (CommandNode<ServerCommandSource> child : parent.getChildren()) {
            if (src != null && !child.canUse(src)) continue;
            if (child instanceof ArgumentCommandNode<?, ?> arg
                    && arg.getCustomSuggestions() instanceof OptionsArgument.Completion) {
                if (parent.getCommand() != null) return null;
                fallback = child;
                continue;
            }
            return child;
        }
        return fallback;
    }

    private static String sampleValue(ArgumentCommandNode<?, ?> arg) {
        if (arg.getCustomSuggestions() instanceof OptionsArgument.Completion comp) {
            return optionTokenSample(comp.declared());
        }
        String t = type(arg);
        if (t == null) return "stone";
        if (t.startsWith("integer")) return sampleRangedNumber(arg.getType());
        if (t.startsWith("number")) return sampleRangedNumber(arg.getType());
        return switch (t) {
            case "pattern" -> "stone";
            case "mask" -> "air";
            case "boolean" -> "true";
            case "direction" -> "north";
            case "axis" -> "y";
            case "point" -> "0,64,0";
            case "expression" -> "x**2+z**2<16";
            case "id" -> "minecraft:plains";
            default -> "example";
        };
    }

    private static String sampleRangedNumber(ArgumentType<?> t) {
        if (t instanceof IntegerArgumentType i) {
            int v = Math.max(i.getMinimum(), Math.min(i.getMaximum(), 5));
            return Integer.toString(v);
        }
        if (t instanceof LongArgumentType l) {
            long v = Math.max(l.getMinimum(), Math.min(l.getMaximum(), 5L));
            return Long.toString(v);
        }
        if (t instanceof DoubleArgumentType d) {
            double v = Math.max(d.getMinimum(), Math.min(d.getMaximum(), 5.0));
            return plain(v);
        }
        if (t instanceof RatioArgumentType) return "0.5";
        if (t instanceof FloatArgumentType f) {
            float v = Math.max(f.getMinimum(), Math.min(f.getMaximum(), 5.0f));
            return plain(v);
        }
        return "5";
    }

    private static List<String> optionExpected(Map<String, CommandOptions.Kind> declared) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, CommandOptions.Kind> e : declared.entrySet()) {
            out.add(e.getKey() + "=" + (e.getValue() == CommandOptions.Kind.BOOLEAN ? "true" : ""));
        }
        return out;
    }

    private static String optionExample(String prefix, Map<String, CommandOptions.Kind> declared) {
        String base = prefix == null || prefix.isEmpty() ? "/bp" : "/" + prefix;
        String sample = optionTokenSample(declared);
        return sample.isEmpty() ? base : base + " " + sample;
    }

    private static String optionTokenSample(Map<String, CommandOptions.Kind> declared) {
        if (declared.containsKey("mask")) return "mask=air";
        if (declared.containsKey("at")) return "at=0,64,0";
        if (declared.containsKey("box")) return "box=0,64,0..10,70,10";
        if (declared.containsKey("hollow")) return "hollow=true";
        for (Map.Entry<String, CommandOptions.Kind> e : declared.entrySet()) {
            return e.getKey() + "=" + (e.getValue() == CommandOptions.Kind.BOOLEAN ? "true" : "value");
        }
        return "";
    }

    private static String validateOptionValues(CommandOptions opts, Map<String, String[]> allowedValues) {
        if (opts.has("dir")) {
            String dir = opts.value("dir", "");
            if (!Direction.SET.accepts(dir)) {
                return "Invalid dir=" + dir + " (expected: " + String.join(", ", Direction.SET.canonicalWords()) + ")";
            }
            String canonical = Direction.SET.parse(dir).word();
            String[] allowedDirs = allowedValues == null ? null : allowedValues.get("dir");
            if (allowedDirs != null && !containsWord(allowedDirs, canonical)) {
                return "Invalid dir=" + dir + " (expected: " + String.join(", ", allowedDirs) + ")";
            }
        }
        if (opts.has("at")) {
            String at = opts.value("at", "").trim();
            if (!isPointWord(at)) {
                try {
                    PosOption.parse(at);
                } catch (OptionException e) {
                    return "Invalid at=" + at + " (expected: x,y,z, me, aim, pos1, or pos2)";
                }
            }
        }
        if (opts.has("at") && opts.has("box")) return "at= and box= cannot be used together";
        if (opts.has("mask")) {
            try {
                MaskParser.parse(opts.value("mask", ""));
            } catch (RuntimeException e) {
                return "Invalid mask=" + opts.value("mask", "") + ": " + e.getMessage();
            }
        }
        if (opts.has("box")) {
            String box = opts.value("box", "").trim();
            String[] ends = box.split("\\.\\.", -1);
            if (ends.length != 2) {
                return "Invalid box=" + box + " (expected: x1,y1,z1..x2,y2,z2)";
            }
            for (String end : ends) {
                String trimmed = end.trim();
                if (!"pos1".equals(trimmed) && !"pos2".equals(trimmed)) {
                    try {
                        PosOption.parse(trimmed);
                    } catch (OptionException e) {
                        return "Invalid box endpoint '" + trimmed + "' (expected: x,y,z, pos1, or pos2)";
                    }
                }
            }
        }
        return null;
    }

    private static boolean containsWord(String[] allowed, String target) {
        for (String a : allowed) if (target.equals(a)) return true;
        return false;
    }

    private static boolean isPointWord(String raw) {
        String lower = raw.toLowerCase(Locale.ROOT);
        return "me".equals(lower) || "aim".equals(lower) || "pos1".equals(lower) || "pos2".equals(lower);
    }

    private static String plain(double v) {
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? Long.toString((long) v) : Double.toString(v);
    }
}
