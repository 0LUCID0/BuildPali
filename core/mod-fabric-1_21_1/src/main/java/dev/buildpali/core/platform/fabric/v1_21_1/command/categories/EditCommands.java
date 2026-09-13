package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import com.mojang.brigadier.suggestion.SuggestionProvider;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import java.util.function.Function;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditOperations;

/**
 * Edit commands - operations that require a selection.
 * Structure: /bp edit <subcommand> ...
 *
 * All commands in this category operate on the player's current selection.
 * Optional coordinates [x1 y1 z1 x2 y2 z2] can override the selection.
 *
 * Subcommands:
 * - set, replace: Basic block placement
 * - walls, faces, outline, center: Structure edges
 * - line: Draw line between pos1 and pos2
 * - hollow: Make selection hollow
 * - smooth, naturalize, overlay: Terrain editing
 * - flora, green, snow, thaw: Nature effects
 * - move, stack: Copy/move selection
 * - regen: Regenerate terrain
 */
public final class EditCommands {
    private EditCommands() {}

    /**
     * Creates a chain of 6 coordinate arguments (x1 y1 z1 x2 y2 z2) for selection override.
     */
    private static RequiredArgumentBuilder<ServerCommandSource, Integer> coordsArgument(
            Function<CommandContext<ServerCommandSource>, Integer> executor) {
        return CommandManager.argument("x1", IntegerArgumentType.integer())
            .then(CommandManager.argument("y1", IntegerArgumentType.integer())
                .then(CommandManager.argument("z1", IntegerArgumentType.integer())
                    .then(CommandManager.argument("x2", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y2", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z2", IntegerArgumentType.integer())
                                .executes(ctx -> executor.apply(ctx)))))));
    }

    /**
     * Executes a command with coordinate override.
     */
    private static int executeWithCoords(CommandContext<ServerCommandSource> ctx, String baseCommand) {
        int x1 = IntegerArgumentType.getInteger(ctx, "x1");
        int y1 = IntegerArgumentType.getInteger(ctx, "y1");
        int z1 = IntegerArgumentType.getInteger(ctx, "z1");
        int x2 = IntegerArgumentType.getInteger(ctx, "x2");
        int y2 = IntegerArgumentType.getInteger(ctx, "y2");
        int z2 = IntegerArgumentType.getInteger(ctx, "z2");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx,
            baseCommand + " " + x1 + " " + y1 + " " + z1 + " " + x2 + " " + y2 + " " + z2);
    }

    private static final String[] DIRECTIONS = {"up", "down", "north", "south", "east", "west", "me"};

    // 재질 타입 (remap용)
    private static final String[] MATERIALS = {
        "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped",
        "stone", "cobblestone", "mossy_cobblestone", "stone_brick", "mossy_stone_brick",
        "deepslate", "cobbled_deepslate", "polished_deepslate", "deepslate_brick", "deepslate_tile",
        "granite", "diorite", "andesite", "polished_granite", "polished_diorite", "polished_andesite",
        "sandstone", "red_sandstone", "smooth_sandstone", "smooth_red_sandstone",
        "brick", "nether_brick", "red_nether_brick", "end_stone_brick",
        "prismarine", "prismarine_brick", "dark_prismarine",
        "quartz", "smooth_quartz",
        "blackstone", "polished_blackstone", "polished_blackstone_brick",
        "copper", "exposed_copper", "weathered_copper", "oxidized_copper",
        "cut_copper", "exposed_cut_copper", "weathered_cut_copper", "oxidized_cut_copper",
        "tuff", "polished_tuff", "tuff_brick",
        "mud_brick"
    };

    private static final SuggestionProvider<ServerCommandSource> MATERIAL_SUGGESTIONS =
        (ctx, builder) -> {
            for (String mat : MATERIALS) builder.suggest(mat);
            return builder.buildFuture();
        };

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> edit = CommandManager.literal("edit")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.edit", 2))
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "edit"));

        // ========== BASIC BLOCK OPERATIONS ==========

        // /bp edit set <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "set"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommands::executeSet)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "set " + pattern);
                }))));

        // /bp edit replace <from> <to> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("replace")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "replace"))
            .then(CommandManager.argument("from", PatternArgumentType.pattern())
                .executes(ctx -> executeReplaceNonAir(ctx))
                .then(CommandManager.argument("to", PatternArgumentType.pattern())
                    .executes(EditCommands::executeReplace)
                    .then(coordsArgument(ctx2 -> {
                        String from = PatternArgumentType.getPattern(ctx2, "from");
                        String to = PatternArgumentType.getPattern(ctx2, "to");
                        return executeWithCoords(ctx2, "replace " + from + " " + to);
                    })))));

        // ========== STRUCTURE EDGES ==========

        // /bp edit walls <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("walls")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "walls"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommands::executeWalls)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "walls " + pattern);
                }))));

        // /bp edit faces <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("faces")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "faces"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommands::executeFaces)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "faces " + pattern);
                }))));

        // /bp edit outline <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("outline")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "outline"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommands::executeOutline)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "outline " + pattern);
                }))));

        // /bp edit center <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("center")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "center"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommands::executeCenter)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "center " + pattern);
                }))));

        // /bp edit line <pattern> [x1 y1 z1 x2 y2 z2]
        edit.then(CommandManager.literal("line")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "line"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommands::executeLine)
                .then(coordsArgument(ctx2 -> {
                    String pattern = PatternArgumentType.getPattern(ctx2, "pattern");
                    return executeWithCoords(ctx2, "line " + pattern);
                }))));

        // /bp edit hollow [thickness]
        edit.then(CommandManager.literal("hollow")
            .executes(ctx -> executeHollow(ctx, 1))
            .then(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 10))
                .executes(ctx -> executeHollow(ctx, IntegerArgumentType.getInteger(ctx, "thickness")))));

        // ========== TERRAIN EDITING ==========

        // /bp edit smooth [iterations]
        edit.then(CommandManager.literal("smooth")
            .executes(ctx -> executeSmooth(ctx, 1))
            .then(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10))
                .executes(ctx -> executeSmooth(ctx, IntegerArgumentType.getInteger(ctx, "iterations")))));

        // /bp edit naturalize
        edit.then(CommandManager.literal("naturalize")
            .executes(EditCommands::executeNaturalize));

        // /bp edit overlay <pattern>
        edit.then(CommandManager.literal("overlay")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "overlay"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(EditCommands::executeOverlay)));

        // ========== NATURE EFFECTS ==========

        // /bp edit flora [density]
        edit.then(CommandManager.literal("flora")
            .executes(ctx -> executeFlora(ctx, 10))
            .then(CommandManager.argument("density", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeFlora(ctx, IntegerArgumentType.getInteger(ctx, "density")))));

        // /bp edit forest [type] [density] — WorldEdit's //forest: trees on the selection's ground
        edit.then(CommandManager.literal("forest")
            .executes(ctx -> executeForest(ctx, "tree", 5))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> net.minecraft.command.CommandSource.suggestMatching(
                    dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter.treeTypes(), builder))
                .executes(ctx -> executeForest(ctx, StringArgumentType.getString(ctx, "type"), 5))
                .then(CommandManager.argument("density", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0, 100))
                    .executes(ctx -> executeForest(ctx, StringArgumentType.getString(ctx, "type"),
                        com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "density"))))));

        // /bp edit green
        edit.then(CommandManager.literal("green")
            .executes(EditCommands::executeGreen));

        // /bp edit snow
        edit.then(CommandManager.literal("snow")
            .executes(EditCommands::executeSnow));

        // /bp edit thaw
        edit.then(CommandManager.literal("thaw")
            .executes(EditCommands::executeThaw));

        // ========== MOVE/STACK ==========

        // /bp edit move <count> [direction] [-s]
        edit.then(CommandManager.literal("move")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "move"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", false))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        StringArgumentType.getString(ctx, "direction"), false))
                    .then(CommandManager.literal("-s")
                        .executes(ctx -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                            StringArgumentType.getString(ctx, "direction"), true))))));

        // /bp edit stack <count> [direction] [-s]
        edit.then(CommandManager.literal("stack")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "stack"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", false))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        StringArgumentType.getString(ctx, "direction"), false))
                    .then(CommandManager.literal("-s")
                        .executes(ctx -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                            StringArgumentType.getString(ctx, "direction"), true))))));

        // /bp edit clone <count> [direction] [-s] — like stack, but non-destructive
        // to the "count" (a single copy placed at count*direction, source untouched).
        edit.then(CommandManager.literal("clone")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "clone"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "count"), "me", false))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String dir : DIRECTIONS) builder.suggest(dir);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        StringArgumentType.getString(ctx, "direction"), false))
                    .then(CommandManager.literal("-s")
                        .executes(ctx -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                            StringArgumentType.getString(ctx, "direction"), true))))));

        // /bp edit rotate <degrees> — rotate the selection in place about its centre
        edit.then(CommandManager.literal("rotate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "rotate"))
            .then(CommandManager.argument("degrees", IntegerArgumentType.integer(-270, 270))
                .executes(ctx -> executeInPlace(ctx, IntegerArgumentType.getInteger(ctx, "degrees"), null))));

        // /bp edit flip <x|y|z> — mirror the selection in place
        edit.then(CommandManager.literal("flip")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "flip"))
            .then(CommandManager.argument("axis", StringArgumentType.word())
                .suggests((ctx, b) -> { b.suggest("x"); b.suggest("y"); b.suggest("z"); return b.buildFuture(); })
                .executes(ctx -> executeInPlace(ctx, 0, StringArgumentType.getString(ctx, "axis")))));

        // /bp edit extrude <amount> <direction> — push a face out (or carve it in when negative)
        edit.then(CommandManager.literal("extrude")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "extrude"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(-64, 64))
                .then(CommandManager.argument("direction", StringArgumentType.word())
                    .suggests((ctx, b) -> { for (String dir : DIRECTIONS) if (!"me".equals(dir)) b.suggest(dir); return b.buildFuture(); })
                    .executes(ctx -> executeExtrude(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        StringArgumentType.getString(ctx, "direction"))))));

        // /bp edit regen
        edit.then(CommandManager.literal("regen")
            .executes(EditCommands::executeRegen));

        // /bp edit lay <pattern> — FastAsyncWorldEdit's //lay: each column's top block becomes the pattern
        edit.then(CommandManager.literal("lay")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "lay"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> executeCommand(ctx, "lay " + PatternArgumentType.getPattern(ctx, "pattern")))));
        // /bp edit fall — FastAsyncWorldEdit's //fall: floating blocks in the selection fall
        edit.then(CommandManager.literal("fall")
            .executes(ctx -> executeCommand(ctx, "fall")));
        // /bp edit air — FastAsyncWorldEdit's //air: the selection becomes air
        edit.then(CommandManager.literal("air")
            .executes(ctx -> executeCommand(ctx, "set air")));
        // /bp edit fixblocks — FastAsyncWorldEdit's //fixblocks: the shapes and connections (edit update)
        edit.then(CommandManager.literal("fixblocks")
            .executes(ctx -> executeUpdate(ctx, false)));

        // /bp edit snowsmooth [iterations] [maxStack] — WorldEdit's //snowsmooth
        edit.then(CommandManager.literal("snowsmooth")
            .executes(ctx -> executeSnowSmooth(ctx, 1, 1))
            .then(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10))
                .executes(ctx -> executeSnowSmooth(ctx, IntegerArgumentType.getInteger(ctx, "iterations"), 1))
                .then(CommandManager.argument("maxStack", IntegerArgumentType.integer(0, 8))
                    .executes(ctx -> executeSnowSmooth(ctx, IntegerArgumentType.getInteger(ctx, "iterations"),
                        IntegerArgumentType.getInteger(ctx, "maxStack"))))));

        // /bp edit update [shapes|physics] — WorldEdit's //update
        edit.then(CommandManager.literal("update")
            .executes(ctx -> executeUpdate(ctx, false))
            .then(CommandManager.literal("shapes").executes(ctx -> executeUpdate(ctx, false)))
            .then(CommandManager.literal("physics").executes(ctx -> executeUpdate(ctx, true))));

        // /bp edit light - 주변 light 업데이트
        edit.then(CommandManager.literal("light")
            .executes(EditCommands::executeLight));

        // ========== SWAP/REMAP ==========

        // /bp edit swap <block1> <block2> - 두 블록 종류를 서로 교환
        edit.then(CommandManager.literal("swap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "swap"))
            .then(CommandManager.argument("block1", PatternArgumentType.pattern())
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "swap"))
                .then(CommandManager.argument("block2", PatternArgumentType.pattern())
                    .executes(EditCommands::executeSwap))));

        // /bp edit remap <from_material> <to_material> - 재질 단위 교체
        // 예: /bp edit remap oak spruce -> oak_log→spruce_log, oak_planks→spruce_planks 등
        edit.then(CommandManager.literal("remap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "remap"))
            .then(CommandManager.argument("from_material", StringArgumentType.word())
                .suggests(MATERIAL_SUGGESTIONS)
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "remap"))
                .then(CommandManager.argument("to_material", StringArgumentType.word())
                    .suggests(MATERIAL_SUGGESTIONS)
                    .executes(EditCommands::executeRemap))));

        // ========== DEFORM ==========

        // /bp edit deform <expression> - 표현식 기반 영역 변형
        // 표현식: x, y, z 좌표를 변형하는 수식
        // 예: /bp edit deform "y+=sin(x/5)*3" - 사인파 지형
        edit.then(CommandManager.literal("deform")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "deform"))
            .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                .executes(EditCommands::executeDeform)));









        // Register the edit category
        parent.then(edit);
    }

    // ========== Basic Block Operations ==========

    private static int executeSet(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        // FastAsyncWorldEdit's biome pattern: //set $desert (or #biome[desert]) sets the selection's
        // biome and leaves the blocks — the selection biome writer behind /bp gen generatebiome
        java.util.regex.Matcher biome = BIOME_PATTERN.matcher(pattern.trim());
        var player = ctx.getSource().getPlayer();
        // $name is also the player's own argument (/bp sys args, $rainbow...): that wins, as it always did
        boolean isArg = player != null && pattern.trim().startsWith("$")
            && !dev.buildpali.core.platform.fabric.v1_21_1.service.ArgsService.getInstance()
                .resolveArgs(player.getUuidAsString(), pattern.trim()).equals(pattern.trim());
        if (biome.matches() && !isArg) {
            String id = biome.group(1) != null ? biome.group(1) : biome.group(2);
            if (dev.buildpali.core.logic.edit.PlatformBlockInfo.get().biomeExists(dev.buildpali.core.logic.edit.PlatformBlockInfo.namespaced(id))) {
                if (id.startsWith("minecraft:")) id = id.substring("minecraft:".length());
                ctx.getSource().getServer().getCommandManager().executeWithPrefix(ctx.getSource(), "/bp gen generatebiome " + id);
                return 1;
            }
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "set " + pattern);
    }

    /** {@code $plains} or {@code #biome[plains]}. */
    private static final java.util.regex.Pattern BIOME_PATTERN =
        java.util.regex.Pattern.compile("\\$([a-z0-9_.:/-]+)|#biome\\[([a-z0-9_.:/-]+)]", java.util.regex.Pattern.CASE_INSENSITIVE);

    private static int executeReplace(CommandContext<ServerCommandSource> ctx) {
        String from = PatternArgumentType.getPattern(ctx, "from");
        String to = PatternArgumentType.getPattern(ctx, "to");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "replace " + from + " " + to);
    }

    private static int executeReplaceNonAir(CommandContext<ServerCommandSource> ctx) {
        String to = PatternArgumentType.getPattern(ctx, "from");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "replace !air " + to);
    }

    // ========== Helper Methods ==========

    private static int executeCommand(CommandContext<ServerCommandSource> ctx, String command) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, command);
    }

    // ========== Structure Edges ==========

    private static int executeWalls(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "walls " + pattern);
    }

    private static int executeFaces(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "faces " + pattern);
    }

    private static int executeOutline(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "outline " + pattern);
    }

    private static int executeCenter(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "center " + pattern);
    }

    private static int executeLine(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "line " + pattern);
    }

    private static int executeHollow(CommandContext<ServerCommandSource> ctx, int thickness) {
        return executeCommand(ctx, "hollow " + thickness);
    }

    // ========== Terrain Editing ==========

    private static int executeSmooth(CommandContext<ServerCommandSource> ctx, int iterations) {
        return executeCommand(ctx, "smooth " + iterations);
    }

    private static int executeNaturalize(CommandContext<ServerCommandSource> ctx) {
        return executeCommand(ctx, "naturalize");
    }

    private static int executeOverlay(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "overlay " + pattern);
    }

    // ========== Nature Effects ==========

    private static int executeFlora(CommandContext<ServerCommandSource> ctx, int density) {
        return executeCommand(ctx, "flora " + density);
    }

    private static int executeForest(CommandContext<ServerCommandSource> ctx, String type, double density) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        return dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter.report(ctx.getSource(),
            dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter.forest(player, type, density), type);
    }

    private static int executeGreen(CommandContext<ServerCommandSource> ctx) {
        return executeCommand(ctx, "green");
    }

    private static int executeSnow(CommandContext<ServerCommandSource> ctx) {
        return executeCommand(ctx, "snow");
    }

    private static int executeThaw(CommandContext<ServerCommandSource> ctx) {
        return executeCommand(ctx, "thaw");
    }

    // ========== Move/Stack ==========

    private static int executeMove(CommandContext<ServerCommandSource> ctx, int count, String direction, boolean moveSelection) {
        String cmd = "move " + count + " " + direction;
        if (moveSelection) cmd += " -s";
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeStack(CommandContext<ServerCommandSource> ctx, int count, String direction, boolean moveSelection) {
        String cmd = "stack " + count + " " + direction;
        if (moveSelection) cmd += " -s";
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeClone(CommandContext<ServerCommandSource> ctx, int count, String direction, boolean moveSelection) {
        String cmd = "clone " + count + " " + direction;
        if (moveSelection) cmd += " -s";
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeExtrude(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        ServerCommandSource source = ctx.getSource();
        try {
            var player = source.getPlayerOrThrow();
            int n = dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardEngine.extrude(player, direction, amount);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                return 0;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    /** In-place selection rotate (axis == null) or flip. */
    private static int executeInPlace(CommandContext<ServerCommandSource> ctx, int degrees, String axis) {
        ServerCommandSource source = ctx.getSource();
        try {
            var player = source.getPlayerOrThrow();
            int n = axis == null
                ? dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardEngine.rotateSelectionInPlace(player, degrees)
                : dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardEngine.flipSelectionInPlace(player, axis);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                return 0;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    private static int executeSnowSmooth(CommandContext<ServerCommandSource> ctx, int iterations, int maxStack) {
        ServerCommandSource source = ctx.getSource();
        var player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        int r = dev.buildpali.core.platform.fabric.v1_21_1.service.SnowSmoothing.run(player, iterations, maxStack);
        if (r == dev.buildpali.core.platform.fabric.v1_21_1.service.SnowSmoothing.ERR_NO_SELECTION) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
            return 0;
        }
        if (r == dev.buildpali.core.platform.fabric.v1_21_1.service.SnowSmoothing.ERR_TOO_LARGE) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
            return 0;
        }
        return 1;
    }

    private static int executeUpdate(CommandContext<ServerCommandSource> ctx, boolean physics) {
        ServerCommandSource source = ctx.getSource();
        var player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        int r = dev.buildpali.core.platform.fabric.v1_21_1.service.BlockUpdates.update(player, physics);
        if (r == dev.buildpali.core.platform.fabric.v1_21_1.service.BlockUpdates.ERR_NO_SELECTION) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
            return 0;
        }
        if (r == dev.buildpali.core.platform.fabric.v1_21_1.service.BlockUpdates.ERR_TOO_LARGE) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
            return 0;
        }
        return 1;
    }

    /** Routed to a "regen" selection command that never existed ("Unknown command"). */
    private static int executeRegen(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            var player = source.getPlayerOrThrow();
            int n = dev.buildpali.core.platform.fabric.v1_21_1.service.RegenEngine.regenerate(player);
            if (n == dev.buildpali.core.platform.fabric.v1_21_1.service.RegenEngine.ERR_NO_SELECTION) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                return 0;
            }
            if (n == dev.buildpali.core.platform.fabric.v1_21_1.service.RegenEngine.ERR_TOO_LARGE) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
                return 0;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    /**
     * Light: recompute lighting for the selection.
     * Updates both block light and skylight for the affected area.
     */
    private static int executeLight(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "light");
    }

    // ========== Swap/Remap ==========

    /**
     * 선택 영역 내 두 블록 종류를 서로 교환
     * 예: swap stone dirt -> stone이 있던 곳에 dirt, dirt가 있던 곳에 stone
     */
    private static int executeSwap(CommandContext<ServerCommandSource> ctx) {
        String block1 = PatternArgumentType.getPattern(ctx, "block1");
        String block2 = PatternArgumentType.getPattern(ctx, "block2");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "swap " + block1 + " " + block2);
    }

    /**
     * 재질 단위로 블록 교체 (oak→spruce 등)
     * 예: remap oak spruce -> oak_log→spruce_log, oak_planks→spruce_planks, oak_stairs→spruce_stairs 등
     */
    private static int executeRemap(CommandContext<ServerCommandSource> ctx) {
        String fromMaterial = StringArgumentType.getString(ctx, "from_material");
        String toMaterial = StringArgumentType.getString(ctx, "to_material");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "remap " + fromMaterial + " " + toMaterial);
    }

    /**
     * 표현식 기반 영역 변형
     * 예: deform "y+=sin(x/5)*3" - 사인파 지형
     */
    private static int executeDeform(CommandContext<ServerCommandSource> ctx) {
        String expression = StringArgumentType.getString(ctx, "expression");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "deform " + expression);
    }
}


