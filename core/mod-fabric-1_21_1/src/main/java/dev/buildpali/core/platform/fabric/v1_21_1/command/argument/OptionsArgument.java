package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.BoxOption;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.FlagDictionary;
import dev.buildpali.core.logic.command.syntax.OptionException;
import dev.buildpali.core.logic.command.syntax.PosOption;
import dev.buildpali.core.logic.edit.mask.MaskCompletion;
import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.pattern.PatternCompletion;
import dev.buildpali.core.logic.edit.pattern.PatternFunctions;
import dev.buildpali.core.logic.type.Direction;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRegistryState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.PatternSuggestionProvider;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PlayerOutput;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.text.Texts;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Gives a /bp command its options slot ({@code <opts>}): the one way every command reads {@code name=value} words and
 * one-letter flags, so options parse, complete and fail the same everywhere.
 *
 * <p>Parts: declaration and slot attachment ({@link #declare}, {@link #attach}, {@link #slot}), typed option readers
 * ({@link #choice}, {@link #dir}, {@link #box}, {@link #at}), {@link Completion} holder, and declaration-driven tab
 * completion ({@link #suggestions}).
 */
public final class OptionsArgument {

    /** The argument's name in the tree ("bp clipboard copy &lt;opts&gt;"). */
    public static final String NAME = "opts";

    private OptionsArgument() {}

    /** What the command does with the options it was given. */
    @FunctionalInterface
    public interface Run {
        int run(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws CommandSyntaxException;
    }

    /** Builds a declaration: {@code declare("entities", BOOLEAN, "biomes", BOOLEAN)}. */
    public static Map<String, CommandOptions.Kind> declare(Object... nameKind) {
        Map<String, CommandOptions.Kind> d = new LinkedHashMap<>();
        for (int i = 0; i + 1 < nameKind.length; i += 2) d.put((String) nameKind[i], (CommandOptions.Kind) nameKind[i + 1]);
        return d;
    }

    /** Makes {@code node} run without options, and with an {@code <opts>} slot read against {@code declared}. */
    public static <T extends ArgumentBuilder<ServerCommandSource, T>> T attach(
            T node, Map<String, CommandOptions.Kind> declared, Run run) {
        return attach(node, declared, Map.of(), run);
    }

    /** Makes {@code node} run without options, and with an {@code <opts>} slot completing {@code values} after {@code name=}. */
    public static <T extends ArgumentBuilder<ServerCommandSource, T>> T attach(
            T node, Map<String, CommandOptions.Kind> declared, Map<String, String[]> values, Run run) {
        node.executes(ctx -> run.run(ctx, CommandOptions.none()));
        node.then(slot(declared, values, run));
        return node;
    }

    /** The {@code <opts>} argument alone, for a node whose run without options is set elsewhere. */
    public static RequiredArgumentBuilder<ServerCommandSource, String> slot(Map<String, CommandOptions.Kind> declared, Run run) {
        return slot(declared, Map.of(), run);
    }

    /** As {@link #slot(Map, Run)}, completing {@code name=value} from {@code values} once a name and "=" are typed. */
    public static RequiredArgumentBuilder<ServerCommandSource, String> slot(Map<String, CommandOptions.Kind> declared,
                                                                          Map<String, String[]> values, Run run) {
        return CommandManager.argument(NAME, StringArgumentType.greedyString())
            .suggests(suggestions(declared, values))
            .executes(ctx -> {
                CommandOptions options;
                try {
                    options = CommandOptions.parse(StringArgumentType.getString(ctx, NAME), declared,
                        flags(), owner(ctx.getSource()));
                } catch (OptionException e) {
                    var nodes = ctx.getNodes();
                    Text number = nodes.size() < 2 ? null
                        : numberRefusal(nodes.get(nodes.size() - 2).getNode(), StringArgumentType.getString(ctx, NAME));
                    if (number != null) {
                        ctx.getSource().sendError(number);
                        return 0;
                    }
                    String hint = declared.isEmpty() ? null : String.join(", ", declared.keySet());
                    PlayerOutput.error(ctx.getSource(),
                        BuildPaliCoreFabricMod.msg("msg.option." + e.key(), "word", e.word()), hint);
                    return 0;
                }
                return run.run(ctx, options);
            });
    }

    /**
     * Why the number that starts {@code raw} was not taken by the number argument beside this slot under {@code parent}
     * ("30" where a share 0..1 is due); null when no number was typed. The slot takes any text, so without this the
     * number would be reported as an unknown option.
     */
    static Text numberRefusal(CommandNode<ServerCommandSource> parent, String raw) {
        if (!raw.matches("-?\\.?\\d.*")) return null;
        for (CommandNode<ServerCommandSource> child : parent.getChildren()) {
            if (!(child instanceof ArgumentCommandNode<?, ?> arg)) continue;
            var type = arg.getType();
            if (!(type instanceof RatioArgumentType || type instanceof IntegerArgumentType || type instanceof DoubleArgumentType)) continue;
            try {
                type.parse(new StringReader(raw));
            } catch (CommandSyntaxException refused) {
                return Texts.toText(refused.getRawMessage());
            }
        }
        return null;
    }

    /**
     * The value of option {@code name} when it is one of {@code allowed} ({@code fallback} when not given), or null after
     * telling the player which word is wrong.
     */
    public static String choice(CommandContext<ServerCommandSource> ctx, CommandOptions options, String name,
                                String fallback, String... allowed) {
        String v = options.value(name, fallback);
        for (String a : allowed) if (a.equals(v)) return v;
        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
            "word", name + "=" + v, "allowed", String.join(", ", allowed)));
        return null;
    }

    /** A whole-number option between min and max ({@code fallback} when not given), or -1 after telling the player it is wrong. */
    public static int whole(CommandContext<ServerCommandSource> ctx, CommandOptions options, String name, int fallback, int min, int max) {
        String raw = options.value(name, String.valueOf(fallback));
        try {
            int v = Integer.parseInt(raw);
            if (v >= min && v <= max) return v;
        } catch (NumberFormatException ignored) {}
        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", name + "=" + raw, "allowed", min + ".." + max));
        return -1;
    }

    /**
     * The {@code dir=} option as a canonical direction word ({@code fallback} when not given): any direction word or
     * synonym, a relative one read from the player's look. With {@code horizontal} (doors, arches, walls) {@code me} takes
     * the horizontal part of the look and up/down are refused with the reason. Null after telling the player what is wrong.
     */
    public static String dir(CommandContext<ServerCommandSource> ctx, CommandOptions options, String fallback,
                             boolean horizontal) {
        String v = options.value("dir", fallback);
        if (!dev.buildpali.core.logic.type.Direction.SET.accepts(v)) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", "dir=" + v,
                "allowed", String.join(", ", dev.buildpali.core.logic.type.Direction.SET.canonicalWords())));
            return null;
        }
        dev.buildpali.core.logic.type.Direction d = dev.buildpali.core.logic.type.Direction.SET.parse(v);
        if (horizontal && d == dev.buildpali.core.logic.type.Direction.ME) d = dev.buildpali.core.logic.type.Direction.FORWARD;
        d = DirectionArgumentType.resolve(ctx.getSource(), d);
        if (horizontal && d.dy() != 0) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.horizontal_only", "word", "dir=" + v));
            return null;
        }
        return d.word();
    }

    /** Only {@code hollow} ({@code -h}): the shapes and shape brushes. */
    public static final Map<String, CommandOptions.Kind> HOLLOW = declare("hollow", CommandOptions.Kind.BOOLEAN);

    /** Per-command {@code mask=<expr>} option on edit commands, and {@code seed=} for their random patterns. */
    public static final Map<String, CommandOptions.Kind> MASK = declare("mask", CommandOptions.Kind.VALUE, "seed", CommandOptions.Kind.WHOLE);

    /** Per-command {@code box=x1,y1,z1..x2,y2,z2} option on edit commands without a mask parameter. */
    public static final Map<String, CommandOptions.Kind> BOX = declare("box", CommandOptions.Kind.WHOLE);

    /** Per-command {@code mask=<expr>} and {@code box=x1,y1,z1..x2,y2,z2} options on edit commands, and {@code seed=} for random patterns. */
    public static final Map<String, CommandOptions.Kind> EDIT =
        declare("mask", CommandOptions.Kind.VALUE, "box", CommandOptions.Kind.WHOLE, "seed", CommandOptions.Kind.WHOLE);

    /** {@link #EDIT} and {@code at=x,y,z}, one cell in place of the selection: {@code edit set}. */
    public static final Map<String, CommandOptions.Kind> SET =
        declare("at", CommandOptions.Kind.WHOLE, "mask", CommandOptions.Kind.VALUE, "box", CommandOptions.Kind.WHOLE,
            "seed", CommandOptions.Kind.WHOLE);

    /** Sentinel returned by {@link #box} when {@code box=} fails validation and the error has been sent. */
    public static final BlockPos3i[] INVALID_BOX = new BlockPos3i[0];

    /**
     * Parses {@code box=x1,y1,z1..x2,y2,z2} when present: {@code null} if unset, two corners if valid, or
     * {@link #INVALID_BOX} after reporting the syntax error.
     */
    public static BlockPos3i[] box(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String raw = options.value("box", null);
        if (raw == null) return null;
        try {
            return BoxOption.parse(raw, owner(ctx.getSource()));
        } catch (OptionException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option." + e.key(), "word", e.word()));
            return INVALID_BOX;
        }
    }

    /** {@link #box}, or the one cell {@code at=} names; the two together are refused. */
    public static BlockPos3i[] boxOrCell(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        if (!options.has("at")) return box(ctx, options);
        if (options.has("box")) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.not_together", "word", "at=, box="));
            return INVALID_BOX;
        }
        int[] at = at(ctx, options);
        if (at == INVALID_POS) return INVALID_BOX;
        BlockPos3i cell = BlockPos3i.of(at[0], at[1], at[2]);
        return new BlockPos3i[]{cell, cell};
    }

    /** {@code hollow} ({@code -h}) and per-command {@code mask=<expr>} on shape commands, plus {@code seed=}. */
    public static final Map<String, CommandOptions.Kind> HOLLOW_MASK =
        declare("hollow", CommandOptions.Kind.BOOLEAN, "mask", CommandOptions.Kind.VALUE, "seed", CommandOptions.Kind.WHOLE);

    /** Per-command {@code at=x,y,z} option on position-overridable commands. */
    public static final Map<String, CommandOptions.Kind> AT = declare("at", CommandOptions.Kind.WHOLE);

    /** Per-command {@code at=x,y,z} and {@code mask=<expr>} options on near commands. */
    public static final Map<String, CommandOptions.Kind> AT_MASK =
        declare("at", CommandOptions.Kind.WHOLE, "mask", CommandOptions.Kind.VALUE);

    /**
     * {@code hollow} ({@code -h}), {@code mask=}, {@code at=}, {@code dir=} (where its top points), {@code scale=} and
     * {@code diameter=true} (sizes are widths, not radii) on shapes, {@code seed=} for random patterns, {@code object=true}
     * (keep a round shape as an object).
     */
    public static final Map<String, CommandOptions.Kind> SHAPE =
        declare("hollow", CommandOptions.Kind.BOOLEAN, "mask", CommandOptions.Kind.VALUE, "at", CommandOptions.Kind.WHOLE,
            "dir", CommandOptions.Kind.VALUE, "scale", CommandOptions.Kind.NUMBER, "seed", CommandOptions.Kind.WHOLE,
            "diameter", CommandOptions.Kind.BOOLEAN, "object", CommandOptions.Kind.BOOLEAN);

    /** Sentinel returned by {@link #at} when {@code at=} fails validation and the error has been sent. */
    public static final int[] INVALID_POS = new int[0];

    /**
     * Parses {@code at=x,y,z} (or {@code me}, {@code aim}, {@code pos1}, {@code pos2}) when present: {@code null} if unset, {@code int[3]} if valid, or
     * {@link #INVALID_POS} after reporting the syntax error.
     */
    public static int[] at(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String raw = options.value("at", null);
        if (raw == null) return null;
        if ("me".equals(raw) || "aim".equals(raw)) {   // the words PointArgumentType resolves; pos1/pos2 go through PosOption
            var pos = PointArgumentType.resolve(ctx.getSource(), new PointArgumentType.Point(raw, null));
            return pos == null ? INVALID_POS : new int[]{pos.getX(), pos.getY(), pos.getZ()};
        }
        try {
            return PosOption.parse(raw, owner(ctx.getSource()));
        } catch (OptionException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option." + e.key(), "word", e.word()));
            return INVALID_POS;
        }
    }

    /**
     * The completion of an {@code <opts>} slot; it also keeps what the slot declares, so a parsed command's options
     * can be read again outside its run ({@code FormReader}).
     */
    public static final class Completion implements SuggestionProvider<ServerCommandSource> {
        private final Map<String, CommandOptions.Kind> declared;
        private final Map<String, String[]> values;
        private final SuggestionProvider<ServerCommandSource> inner;

        Completion(Map<String, CommandOptions.Kind> declared, Map<String, String[]> values,
                   SuggestionProvider<ServerCommandSource> inner) {
            this.declared = declared;
            this.values = values == null ? Map.of() : values;
            this.inner = inner;
        }

        /** The options the slot takes, by name. */
        public Map<String, CommandOptions.Kind> declared() {
            return declared;
        }

        /** Suggested or restricted option values declared for this slot, by option name. */
        public Map<String, String[]> values() {
            return values;
        }

        @Override
        public java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> getSuggestions(
                CommandContext<ServerCommandSource> ctx, com.mojang.brigadier.suggestion.SuggestionsBuilder builder)
                throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            return inner.getSuggestions(ctx, builder);
        }
    }

    /** Reads {@code text} as the options {@code declared}, with the default flags and the player's own. */
    public static CommandOptions read(String text, Map<String, CommandOptions.Kind> declared, ServerCommandSource source)
            throws OptionException {
        return CommandOptions.parse(text, declared, flags(), owner(source));
    }

    private static FlagDictionary flags() {
        return CommandRegistryState.getAliasRegistry().flags();
    }

    private static String owner(ServerCommandSource source) {
        if (source == null) return null;
        ServerPlayerEntity player = source.getPlayer();
        return player == null ? null : player.getUuidAsString();
    }

    /** Completes the last word from {@code declared} and {@code values}, skipping options already given. */
    static SuggestionProvider<ServerCommandSource> suggestions(Map<String, CommandOptions.Kind> declared,
                                                               Map<String, String[]> values) {
        Map<String, String[]> safeValues = values == null ? Map.of() : values;
        return new Completion(declared, safeValues, (ctx, builder) -> {
            String typed = builder.getRemaining();
            int cut = CommandOptions.lastWordStart(typed);
            String partial = typed.substring(cut).toLowerCase(Locale.ROOT);
            SuggestionsBuilder next = builder.createOffset(builder.getStart() + cut);
            String ownerId = owner(ctx.getSource());
            FlagDictionary dict = flags();
            Set<String> used = CommandOptions.specifiedNames(typed.substring(0, cut), dict, ownerId);
            int eq = partial.indexOf('=');
            ServerPlayerEntity player = ctx.getSource() == null ? null : ctx.getSource().getPlayer();
            if (eq > 0) {
                String name = partial.substring(0, eq);
                CommandOptions.Kind kind = declared.get(name);
                if (kind == null) return next.buildFuture();
                if (kind == CommandOptions.Kind.BOOLEAN) {
                    for (String bool : new String[]{"true", "false"}) {
                        String suggestion = name + "=" + bool;
                        if (suggestion.startsWith(partial)) next.suggest(suggestion, Text.literal("boolean (true|false)"));
                    }
                    return next.buildFuture();
                }
                String[] known = safeValues.get(name);
                if (known != null) {
                    Text hint = Text.literal(optionHint(name, kind, known));
                    for (String v : known) {
                        String suggestion = name + "=" + v;
                        if (suggestion.startsWith(partial)) next.suggest(suggestion, hint);
                    }
                    return next.buildFuture();
                }
                if ("at".equals(name) || "box".equals(name)) {
                    int dots = partial.indexOf("..", eq + 1);
                    String prefix = dots >= 0 ? partial.substring(0, dots + 2) : name + "=";
                    for (String point : "at".equals(name) ? new String[]{"me", "aim", "pos1", "pos2"} : new String[]{"pos1", "pos2"}) {
                        String suggestion = prefix + point;
                        if ("box".equals(name) && dots < 0) suggestion += "..";
                        if (suggestion.startsWith(partial)) next.suggest(suggestion, Text.literal(pointHint(point)));
                    }
                    if ("at".equals(name) && player != null) {
                        String coord = "at=" + player.getBlockX() + "," + player.getBlockY() + "," + player.getBlockZ();
                        if (coord.startsWith(partial)) next.suggest(coord, Text.literal("point: player pos"));
                    }
                    return next.buildFuture();
                }
                if ("dir".equals(name)) {
                    for (String w : Direction.SET.canonicalWords()) {
                        String suggestion = "dir=" + w;
                        if (suggestion.startsWith(partial)) {
                            next.suggest(suggestion, Text.literal(DirectionArgumentType.hint(w)));
                        }
                    }
                    return next.buildFuture();
                }
                String val = partial.substring(eq + 1);
                if ("mask".equals(name) || "ground".equals(name)) {
                    PatternCompletion.Point p = MaskCompletion.at(val);
                    String trimmedWord = p.word.stripLeading();
                    String head = name + "=" + p.head + p.word.substring(0, p.word.length() - trimmedWord.length());
                    for (String fn : MaskCompletion.functions(trimmedWord)) {
                        String key = fn.substring(0, fn.indexOf('('));
                        String usage = MaskFunctions.USAGE.get(key);
                        if (usage != null) next.suggest(head + fn, Text.literal(usage));
                        else next.suggest(head + fn);
                    }
                    return PatternSuggestionProvider.suggestBlocks(next, head, trimmedWord);
                }
                if ("mid".equals(name) || "base".equals(name) || "fill".equals(name)) {
                    PatternCompletion.Point p = PatternCompletion.at(val);
                    String trimmedWord = p.word.stripLeading();
                    String head = name + "=" + p.head + p.word.substring(0, p.word.length() - trimmedWord.length());
                    for (String tpl : PatternCompletion.numberTemplates(new PatternCompletion.Point(p.head, trimmedWord))) {
                        next.suggest(head + tpl);
                    }
                    for (String fn : PatternCompletion.functions(trimmedWord)) {
                        String key = fn.substring(0, fn.indexOf('('));
                        String usage = PatternFunctions.USAGE.get(key);
                        if (usage != null) next.suggest(head + fn, Text.literal(usage));
                        else next.suggest(head + fn);
                    }
                    return PatternSuggestionProvider.suggestBlocks(next, head, trimmedWord);
                }
                return next.buildFuture();
            }
            // for=(...) is taken off before any command reads its options, so every command has it
            if ("for=(".startsWith(partial) && !used.contains("for")) {
                next.suggest("for=(i=1..5)", Text.literal("repeat, $i each number"));
            }
            if (partial.startsWith("for=(") && !used.contains("for")) {
                for (String list : BuildPaliCoreFabricMod.valueLists().names()) {
                    String repeat = "for=(line=list(" + list + "))";
                    if (repeat.startsWith(partial)) next.suggest(repeat, Text.literal("repeat, $line each line of the list"));
                }
            }
            for (Map.Entry<String, CommandOptions.Kind> e : declared.entrySet()) {
                String name = e.getKey();
                if (used.contains(name)) continue;
                CommandOptions.Kind kind = e.getValue();
                String s = name + "=" + (kind == CommandOptions.Kind.BOOLEAN ? "true" : "");
                if (s.startsWith(partial)) {
                    next.suggest(s, Text.literal(optionHint(name, kind, safeValues.get(name))));
                }
                if ("at".equals(name) && player != null) {
                    String coord = "at=" + player.getBlockX() + "," + player.getBlockY() + "," + player.getBlockZ();
                    if (coord.startsWith(partial)) next.suggest(coord, Text.literal("point: player pos"));
                }
            }
            Map<Character, String> all = new LinkedHashMap<>(FlagDictionary.builtIn());
            if (ownerId != null) all.putAll(dict.userFlags(ownerId));
            for (Map.Entry<Character, String> f : all.entrySet()) {
                if (!fits(f.getValue(), declared) || anyUsed(f.getValue(), used)) continue;
                String s = "-" + f.getKey();
                if (s.startsWith(partial)) next.suggest(s, Text.literal(f.getValue()));
            }
            return next.buildFuture();
        });
    }

    /** Whether any option name expanded by the flag is already present earlier in the line. */
    private static boolean anyUsed(String expansion, Set<String> used) {
        if (used.isEmpty()) return false;
        for (String word : expansion.trim().split("\\s+")) {
            int eq = word.indexOf('=');
            if (eq > 0 && used.contains(word.substring(0, eq))) return true;
        }
        return false;
    }

    private static String optionHint(String name, CommandOptions.Kind kind, String[] known) {
        if (kind == CommandOptions.Kind.BOOLEAN) return "boolean (true|false)";
        if (known != null && known.length > 0) return String.join("|", known);
        if ("width".equals(name) && kind == CommandOptions.Kind.WHOLE) return "integer, or start..end";
        return switch (name) {
            case "at" -> "point (x,y,z|me|aim|pos1|pos2)";
            case "box" -> "box (x1,y1,z1..x2,y2,z2)";
            case "dir" -> "direction (" + String.join("|", Direction.SET.canonicalWords()) + ")";
            case "mask", "ground" -> "mask expression";
            case "mid", "base", "fill" -> "pattern";
            case "seed" -> "integer seed";
            case "scale", "sides" -> "number";
            case "density", "up", "loops" -> "number 0..1";
            case "depth", "radius", "height", "width", "levels" -> "integer";
            case "points" -> "points (x,y,z;x,y,z;...)";
            default -> "value";
        };
    }

    private static String pointHint(String word) {
        return switch (word) {
            case "me" -> "point: player pos";
            case "aim" -> "point: looked-at block";
            case "pos1" -> "point: selection corner 1";
            case "pos2" -> "point: selection corner 2";
            default -> "point";
        };
    }

    /** Whether every name the flag expands to is one the command declares. */
    private static boolean fits(String expansion, Map<String, CommandOptions.Kind> declared) {
        for (String word : expansion.trim().split("\\s+")) {
            int eq = word.indexOf('=');
            if (eq <= 0 || !declared.containsKey(word.substring(0, eq))) return false;
        }
        return true;
    }
}
