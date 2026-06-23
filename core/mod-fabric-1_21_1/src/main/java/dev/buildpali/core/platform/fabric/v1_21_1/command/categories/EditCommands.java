package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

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

    private static final com.mojang.brigadier.suggestion.SuggestionProvider<ServerCommandSource> MATERIAL_SUGGESTIONS =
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

        // /bp edit regen
        edit.then(CommandManager.literal("regen")
            .executes(EditCommands::executeRegen));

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

        // ========== MASK / GLOBAL MASK ==========

        // /bp edit mask [expression] - 선택 마스크 설정 (인자 없으면 해제)
        edit.then(CommandManager.literal("mask")
            .executes(ctx -> executeMask(ctx, null))
            .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                .executes(ctx -> executeMask(ctx, StringArgumentType.getString(ctx, "expression")))));

        // /bp edit unmask - 마스크 해제
        edit.then(CommandManager.literal("unmask")
            .executes(ctx -> executeMask(ctx, null)));

        // /bp edit gmask [expression] - 글로벌 마스크 설정 (인자 없으면 해제)
        edit.then(CommandManager.literal("gmask")
            .executes(ctx -> executeGmask(ctx, null))
            .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                .executes(ctx -> executeGmask(ctx, StringArgumentType.getString(ctx, "expression")))));

        // ========== COUNT / DISTRIBUTION ==========

        // /bp edit count [block] - 선택 영역 내 블록 수 세기
        edit.then(CommandManager.literal("count")
            .executes(ctx -> executeCount(ctx, null))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .executes(ctx -> executeCount(ctx, PatternArgumentType.getPattern(ctx, "block")))));

        // /bp edit distr - 선택 영역 블록 분포 통계
        edit.then(CommandManager.literal("distr")
            .executes(EditCommands::executeDistr));

        // Register the edit category
        parent.then(edit);
    }

    // ========== Basic Block Operations ==========

    private static int executeSet(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "set " + pattern);
    }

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

    private static int executeRegen(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "regen");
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

    // ========== Mask ==========

    /**
     * 마스크 설정/해제. null이면 해제.
     */
    private static int executeMask(CommandContext<ServerCommandSource> ctx, String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "mask");
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "mask " + expression);
    }

    /**
     * 글로벌 마스크 설정/해제. null이면 해제.
     */
    private static int executeGmask(CommandContext<ServerCommandSource> ctx, String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "gmask");
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "gmask " + expression);
    }

    // ========== Count / Distribution ==========

    /**
     * 선택 영역 내 블록 수 세기.
     */
    private static int executeCount(CommandContext<ServerCommandSource> ctx, String block) {
        if (block == null) {
            return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "count");
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "count " + block);
    }

    /**
     * 선택 영역 블록 분포 통계.
     */
    private static int executeDistr(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "distr");
    }
}
