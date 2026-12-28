package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.PatternSuggestionProvider;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.logic.shape.maze.MazeOptionNames;
import java.util.Locale;

/**
 * Command registrations for edit maze and generate maze, blob, tree and text: edit maze fills the selection, while generators build at a point.
 */
public final class GenMazeAndShapeCommandHandler {
    private GenMazeAndShapeCommandHandler() {}

    /**
     * Registers {@code edit maze}: a maze fills the selection (its shape follows the selection; {@code at=} only turns
     * a half or quarter maze), so it is an edit, not a generator at a point.
     */
    public static void registerMaze(LiteralArgumentBuilder<ServerCommandSource> edit) {
        // /bp edit maze <pattern> [room] [thickness] [name=value ...] in any order (MAZE_OPTIONS)
        edit.then(CommandManager.literal("maze")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "maze"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> GenExecutionHelper.executeMaze(ctx, 5, 1, dev.buildpali.core.logic.shape.maze.MazeAlgorithmKind.DFS.word(), null))
                .then(CommandManager.argument("room", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> GenExecutionHelper.executeMaze(ctx, IntegerArgumentType.getInteger(ctx, "room"), 1, dev.buildpali.core.logic.shape.maze.MazeAlgorithmKind.DFS.word(), null))
                    .then(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 10))
                        .executes(ctx -> GenExecutionHelper.executeMaze(ctx,
                            IntegerArgumentType.getInteger(ctx, "room"),
                            IntegerArgumentType.getInteger(ctx, "thickness"), dev.buildpali.core.logic.shape.maze.MazeAlgorithmKind.DFS.word(), null))
                        .then(OptionsArgument.slot(MAZE_DECLARED, MAZE_VALUES,
                                (ctx, o) -> GenExecutionHelper.executeMazeOptions(ctx,
                                    IntegerArgumentType.getInteger(ctx, "room"),
                                    IntegerArgumentType.getInteger(ctx, "thickness"), mazeLine(o))))))));
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp generate text <pattern> "<text>" [at=] [scale=1..6] [depth=1..8] [dir=] [floor] [font=]
        var textOpts = OptionsArgument.declare("at", CommandOptions.Kind.WHOLE, "scale", CommandOptions.Kind.NUMBER,
            "depth", CommandOptions.Kind.WHOLE, "dir", CommandOptions.Kind.VALUE, "floor", CommandOptions.Kind.BOOLEAN,
            "font", CommandOptions.Kind.VALUE);
        gen.then(CommandManager.literal("text")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "text"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(OptionsArgument.attach(CommandManager.argument("text", StringArgumentType.string()),
                    textOpts, java.util.Map.of("dir", GEN_MAZE_VALUES.get("dir")),
                    GenMazeAndShapeCommandHandler::executeText))));

        // /bp generate blob <pattern> <radius> [frequency amplitude] [at=x,y,z]
        gen.then(CommandManager.literal("blob")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(OptionsArgument.attach(
                    CommandManager.argument("radius", DoubleArgumentType.doubleArg(1, 64))
                        .then(CommandManager.argument("frequency", DoubleArgumentType.doubleArg(0.05, 16))
                            .then(OptionsArgument.attach(CommandManager.argument("amplitude", DoubleArgumentType.doubleArg(0, 1)),
                                OptionsArgument.AT, (ctx, o) -> {
                                    int[] pos = OptionsArgument.at(ctx, o);
                                    return pos == OptionsArgument.INVALID_POS ? 0
                                        : blob(ctx, DoubleArgumentType.getDouble(ctx, "frequency"),
                                            DoubleArgumentType.getDouble(ctx, "amplitude"), pos);
                                }))),
                    OptionsArgument.AT, (ctx, o) -> {
                        int[] pos = OptionsArgument.at(ctx, o);
                        return pos == OptionsArgument.INVALID_POS ? 0 : blob(ctx, 1.0, 0.5, pos);
                    }))));

        // /bp generate tree <type> [at=x,y,z] [seed=<n>]
        gen.then(CommandManager.literal("tree")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "tree"))
            .then(OptionsArgument.attach(
                CommandManager.argument("type", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        // a wood grows its own tree (an unknown wood gets oak blocks); bamboo is its own plant
                        for (String t : dev.buildpali.core.logic.generator.tree.TreeWoods.from(net.minecraft.registry.Registries.BLOCK.getIds().stream().map(Object::toString).toList())) builder.suggest(t);
                        builder.suggest("bamboo");
                        return builder.buildFuture();
                    }),
                OptionsArgument.declare("at", CommandOptions.Kind.WHOLE, "seed", CommandOptions.Kind.WHOLE),
                (ctx, o) -> {
                    int[] pos = OptionsArgument.at(ctx, o);
                    if (pos == OptionsArgument.INVALID_POS) return 0;
                    long salt = 0L;
                    if (o.has("seed")) {
                        String raw = o.value("seed", "");
                        try {
                            salt = Long.parseLong(raw);
                        } catch (NumberFormatException e) {
                            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                                "word", "seed=" + raw, "allowed", "integer"));
                            return 0;
                        }
                    }
                    return GenExecutionHelper.executeTree(ctx, pos, salt);
                })));

        // /bp generate maze <pattern> <width> <depth> [room] [thickness] [<opts>]
        var mazeWallThickness = attachGenerateMazeOptions(
            CommandManager.argument("thickness", IntegerArgumentType.integer(1, 10)),
            ctx -> IntegerArgumentType.getInteger(ctx, "room"),
            ctx -> IntegerArgumentType.getInteger(ctx, "thickness"));
        var mazeRoomSize = attachGenerateMazeOptions(
            CommandManager.argument("room", IntegerArgumentType.integer(1, 50)).then(mazeWallThickness),
            ctx -> IntegerArgumentType.getInteger(ctx, "room"),
            ctx -> 1);
        var mazeDepth = attachGenerateMazeOptions(
            CommandManager.argument("depth", IntegerArgumentType.integer(1, 256)).then(mazeRoomSize),
            ctx -> 5,
            ctx -> 1);
        gen.then(CommandManager.literal("maze")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "maze"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("width", IntegerArgumentType.integer(1, 256))
                    .then(mazeDepth))));
    }

    private static <T extends ArgumentBuilder<ServerCommandSource, T>> T attachGenerateMazeOptions(
            T node,
            java.util.function.ToIntFunction<CommandContext<ServerCommandSource>> roomSize,
            java.util.function.ToIntFunction<CommandContext<ServerCommandSource>> wallThickness) {
        node.executes(ctx -> runGenerateMaze(ctx, roomSize.applyAsInt(ctx), wallThickness.applyAsInt(ctx), CommandOptions.none()));
        node.then(OptionsArgument.slot(GEN_MAZE_DECLARED, GEN_MAZE_VALUES,
            (ctx, o) -> runGenerateMaze(ctx, roomSize.applyAsInt(ctx), wallThickness.applyAsInt(ctx), o)));
        return node;
    }

    private static int runGenerateMaze(CommandContext<ServerCommandSource> ctx, int roomSize, int wallThickness, CommandOptions options) {
        return GenExecutionHelper.executeGeneratedMaze(
            ctx,
            IntegerArgumentType.getInteger(ctx, "width"),
            IntegerArgumentType.getInteger(ctx, "depth"),
            roomSize,
            wallThickness,
            options,
            mazeEngineOptions(options));
    }

    private static final String[][] MAZE_OPTIONS = MazeOptionNames.OPTIONS;

    private static final java.util.Map<String, CommandOptions.Kind> MAZE_DECLARED = new java.util.LinkedHashMap<>();
    private static final java.util.Map<String, String[]> MAZE_VALUES = new java.util.HashMap<>();
    private static final java.util.Map<String, CommandOptions.Kind> GEN_MAZE_DECLARED = new java.util.LinkedHashMap<>();
    private static final java.util.Map<String, String[]> GEN_MAZE_VALUES = new java.util.HashMap<>();
    static {
        for (String[] o : MAZE_OPTIONS) {
            CommandOptions.Kind kind = switch (o[0]) {
                case "levels", "width", "height", "seed", "at" -> CommandOptions.Kind.WHOLE;
                case "up", "loops" -> CommandOptions.Kind.NUMBER;
                default -> CommandOptions.Kind.VALUE;
            };
            MAZE_DECLARED.put(o[0], kind);
            if (!o[1].isEmpty()) {
                GEN_MAZE_DECLARED.put(o[0], kind);
            }
            if (!o[2].isEmpty()) {
                String[] values = o[2].split("[|]");
                MAZE_VALUES.put(o[0], values);
                if (!o[1].isEmpty()) {
                    GEN_MAZE_VALUES.put(o[0], values);
                }
            }
        }
        GEN_MAZE_DECLARED.put("at", CommandOptions.Kind.WHOLE);
        GEN_MAZE_DECLARED.put("dir", CommandOptions.Kind.VALUE);
        GEN_MAZE_DECLARED.put("mask", CommandOptions.Kind.VALUE);
        var dirWords = new java.util.ArrayList<>(dev.buildpali.core.logic.type.Direction.horizontalWords());
        dirWords.add(dev.buildpali.core.logic.type.Direction.ME.word());
        GEN_MAZE_VALUES.put("dir", dirWords.toArray(new String[0]));
    }

    /** The engine's option line without {@code at=}: {@code "algo=prim shape=circle"} (names, never letters). */
    public static String mazeEngineOptions(CommandOptions options) {
        StringBuilder line = new StringBuilder();
        for (String[] o : MAZE_OPTIONS) {
            if (o[1].isEmpty() || !options.has(o[0])) continue;
            line.append(' ').append(o[0]).append('=').append(options.value(o[0], ""));
        }
        return line.toString().trim();
    }

    /** The engine's option line for {@code edit maze}: {@link #mazeEngineOptions} plus trailing {@code x y z} from {@code at=}. */
    static String mazeLine(CommandOptions options) {
        StringBuilder line = new StringBuilder(mazeEngineOptions(options));
        if (options.has("at")) {
            if (line.length() > 0) line.append(' ');
            line.append(options.value("at", "").replace(',', ' '));
        }
        return line.toString().trim();
    }

    public static int blob(CommandContext<ServerCommandSource> ctx, double frequency, double amplitude, int[] coords) {
        String cmd = String.format(Locale.ROOT, "blob %s %.2f %.2f %.2f", PatternArgumentType.getPattern(ctx, "pattern"),
            DoubleArgumentType.getDouble(ctx, "radius"), frequency, amplitude);
        if (coords != null) cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    /** {@code /bp generate text}: the text in blocks centred on {@code at=} (the player), read by someone facing {@code dir=}. */
    private static int executeText(CommandContext<ServerCommandSource> ctx, CommandOptions o)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = ctx.getSource().getPlayerOrThrow();
        int[] at = OptionsArgument.at(ctx, o);
        if (at == OptionsArgument.INVALID_POS) return 0;
        net.minecraft.util.math.BlockPos c = at == null ? player.getBlockPos() : new net.minecraft.util.math.BlockPos(at[0], at[1], at[2]);
        String dir = OptionsArgument.dir(ctx, o, "me", true);
        if (dir == null) return 0;
        Integer scale = number(ctx, o, "scale", 1, 6, 1);
        Integer depth = number(ctx, o, "depth", 1, 8, 1);
        if (scale == null || depth == null) return 0;
        boolean placed = dev.buildpali.core.platform.fabric.v1_21_1.service.BlockTextPlacer.place(player,
            StringArgumentType.getString(ctx, "text"), PatternArgumentType.getPattern(ctx, "pattern"), scale, depth,
            o.flag("floor"), dir, o.value("font", "pixel"), c);
        return placed ? 1 : 0;
    }

    /** A whole-number option within {@code min..max} ({@code fallback} when not given); null after the error is sent. */
    private static Integer number(CommandContext<ServerCommandSource> ctx, CommandOptions o, String name, int min, int max,
                                  int fallback) {
        String v = o.value(name, String.valueOf(fallback));
        try {
            int n = Integer.parseInt(v);
            if (n >= min && n <= max) return n;
        } catch (NumberFormatException ignored) {
        }
        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", name + "=" + v,
            "allowed", min + "-" + max));
        return null;
    }
}
