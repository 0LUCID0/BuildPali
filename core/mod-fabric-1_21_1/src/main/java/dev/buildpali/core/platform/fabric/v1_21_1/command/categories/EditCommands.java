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
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;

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
            .executes(EditCommands::executeDistr)
            .then(CommandManager.literal("-d")
                .executes(EditCommands::executeDistrDetailed)));

        // ========== NBT VIEWER ==========
        // /bp edit nbt  — 시선 블록 엔티티 NBT 데이터 표시
        edit.then(CommandManager.literal("nbt")
            .executes(EditCommands::executeNbt));

        // ========== DRAIN ==========
        // /bp edit drain [radius]  — 물/용암 제거 (선택 영역 또는 반경)
        edit.then(CommandManager.literal("drain")
            .executes(ctx -> executeDrain(ctx, 0))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 512))
                .executes(ctx -> executeDrain(ctx,
                    IntegerArgumentType.getInteger(ctx, "radius")))));

        // ========== FILL ==========
        // /bp edit fill <pattern> <radius> [depth]  — 구멍 채우기
        edit.then(CommandManager.literal("fill")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "fill"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                    .executes(ctx -> executeFill(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"), 0))
                    .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> executeFill(ctx,
                            IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "depth")))))));

        // /bp edit fillr <pattern> <radius>  — 재귀 채우기
        edit.then(CommandManager.literal("fillr")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "fillr"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                    .executes(ctx -> executeFillRecursive(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"))))));

        // ========== REMOVEABOVE / REMOVEBELOW ==========
        // /bp edit removeabove [size] [height]
        edit.then(CommandManager.literal("removeabove")
            .executes(ctx -> executeRemoveAbove(ctx, 1, 256))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 512))
                .executes(ctx -> executeRemoveAbove(ctx,
                    IntegerArgumentType.getInteger(ctx, "size"), 256))
                .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 512))
                    .executes(ctx -> executeRemoveAbove(ctx,
                        IntegerArgumentType.getInteger(ctx, "size"),
                        IntegerArgumentType.getInteger(ctx, "height"))))));

        // /bp edit removebelow [size] [depth]
        edit.then(CommandManager.literal("removebelow")
            .executes(ctx -> executeRemoveBelow(ctx, 1, 256))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 512))
                .executes(ctx -> executeRemoveBelow(ctx,
                    IntegerArgumentType.getInteger(ctx, "size"), 256))
                .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 512))
                    .executes(ctx -> executeRemoveBelow(ctx,
                        IntegerArgumentType.getInteger(ctx, "size"),
                        IntegerArgumentType.getInteger(ctx, "depth"))))));

        // ========== EXTINGUISH ==========
        // /bp edit extinguish [radius]  — 불 끄기
        edit.then(CommandManager.literal("extinguish")
            .executes(ctx -> executeExtinguish(ctx, 0))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 512))
                .executes(ctx -> executeExtinguish(ctx,
                    IntegerArgumentType.getInteger(ctx, "radius")))));
        // alias: ext
        edit.then(CommandManager.literal("ext")
            .executes(ctx -> executeExtinguish(ctx, 0))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 512))
                .executes(ctx -> executeExtinguish(ctx,
                    IntegerArgumentType.getInteger(ctx, "radius")))));

        // ========== FALL ==========
        // /bp edit fall [reverse]  — 중력 시뮬레이션
        edit.then(CommandManager.literal("fall")
            .executes(ctx -> executeFall(ctx, false))
            .then(CommandManager.literal("reverse")
                .executes(ctx -> executeFall(ctx, true))));

        // ========== BUTCHER ==========
        // /bp edit butcher [radius] [-p peaceful] [-n npc] [-g golems]
        edit.then(CommandManager.literal("butcher")
            .executes(ctx -> executeButcher(ctx, 10, false, false, false))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 512))
                .executes(ctx -> executeButcher(ctx,
                    IntegerArgumentType.getInteger(ctx, "radius"), false, false, false))
                .then(CommandManager.literal("-p")
                    .executes(ctx -> executeButcher(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"), true, false, false)))
                .then(CommandManager.literal("-n")
                    .executes(ctx -> executeButcher(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"), false, true, false)))
                .then(CommandManager.literal("-a")
                    .executes(ctx -> executeButcher(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"), true, true, true)))));

        // ========== EXPAND VERT ==========
        // /bp edit expandvert  — 선택 영역을 월드 높이 전체로 확장
        edit.then(CommandManager.literal("expandvert")
            .executes(EditCommands::executeExpandVert));

        // ========== FIX LIGHTING ==========
        // /bp edit fixlighting  — 선택 영역 조명 강제 갱신
        edit.then(CommandManager.literal("fixlighting")
            .executes(EditCommands::executeFixLighting));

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

    /**
     * /bp edit distr -d — 블록 상태(block state)까지 포함한 세부 분포.
     */
    private static int executeDistrDetailed(CommandContext<ServerCommandSource> ctx) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        SelectionService sel = getSelection(player);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r선택 영역이 없습니다."), false);
            return 0;
        }

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        // Count block states (id + full property string)
        java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
        int total = 0;

        for (int x = min.getX(); x <= max.getX(); x++)
            for (int y = min.getY(); y <= max.getY(); y++)
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    net.minecraft.util.math.BlockPos p =
                        new net.minecraft.util.math.BlockPos(x, y, z);
                    net.minecraft.block.BlockState state = world.getBlockState(p);
                    String id = net.minecraft.registry.Registries.BLOCK
                        .getId(state.getBlock()).toString();
                    // Append properties if non-trivial
                    String stateStr = state.toString();
                    String key = stateStr.contains("[") ? stateStr : id;
                    counts.merge(key, 1, Integer::sum);
                    total++;
                }

        java.util.List<java.util.Map.Entry<String, Integer>> sorted =
            new java.util.ArrayList<>(counts.entrySet());
        sorted.sort((a, b) -> b.getValue() - a.getValue());

        final int tot = total;
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r세부 분포 (§b" + tot + "§r 블록, §e" + sorted.size() + "§r 종):"), false);

        int shown = 0;
        for (java.util.Map.Entry<String, Integer> e : sorted) {
            if (shown++ >= 25) break;
            double pct = e.getValue() * 100.0 / tot;
            player.sendMessage(net.minecraft.text.Text.literal(
                "  §b" + e.getValue() + " §7(" + String.format("%.1f", pct) + "%§7) §e"
                + e.getKey()), false);
        }
        if (sorted.size() > 25) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "  §7... 외 §e" + (sorted.size()-25) + "§7 종"), false);
        }
        return 1;
    }

    // ========== NBT Viewer ==========

    /**
     * /bp edit nbt
     * Displays the NBT data of the block entity the player is looking at.
     */
    private static int executeNbt(CommandContext<ServerCommandSource> ctx) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        // Raytrace to find target block
        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        net.minecraft.util.math.Vec3d eye  = player.getEyePos();
        net.minecraft.util.math.Vec3d look = player.getRotationVec(1.0F);
        net.minecraft.util.math.Vec3d end  = eye.add(look.multiply(10.0));
        net.minecraft.util.hit.BlockHitResult hit = world.raycast(
            new net.minecraft.world.RaycastContext(eye, end,
                net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE, player));

        if (hit == null || hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r바라보는 블록이 없습니다 (최대 10블록)."), false);
            return 0;
        }

        net.minecraft.util.math.BlockPos bp = hit.getBlockPos();
        net.minecraft.block.BlockState state = world.getBlockState(bp);
        String blockId = net.minecraft.registry.Registries.BLOCK.getId(state.getBlock()).toString();

        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §rNBT 뷰어: §e" + blockId
            + " §7(" + bp.getX() + "," + bp.getY() + "," + bp.getZ() + ")"), false);

        // Block state properties
        String stateStr = state.toString();
        if (stateStr.contains("[")) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "  §7블록 상태: §b" + stateStr.substring(stateStr.indexOf('['))), false);
        }

        // Block entity NBT
        net.minecraft.block.entity.BlockEntity be = world.getBlockEntity(bp);
        if (be == null) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "  §7블록 엔티티 없음 (일반 블록)"), false);
        } else {
            net.minecraft.nbt.NbtCompound nbt = be.createNbtWithId(world.getRegistryManager());
            // Display each top-level key
            player.sendMessage(net.minecraft.text.Text.literal(
                "  §7블록 엔티티 NBT (§e" + nbt.getKeys().size() + "§7 키):"), false);
            int shown = 0;
            for (String key : nbt.getKeys()) {
                if (shown++ >= 20) {
                    player.sendMessage(net.minecraft.text.Text.literal(
                        "  §7... 외 §e" + (nbt.getKeys().size()-20) + "§7 키"), false);
                    break;
                }
                net.minecraft.nbt.NbtElement el = nbt.get(key);
                String val = el != null ? el.asString() : "null";
                if (val.length() > 60) val = val.substring(0, 57) + "...";
                player.sendMessage(net.minecraft.text.Text.literal(
                    "  §e" + key + "§7: §f" + val), false);
            }
        }
        return 1;
    }

    // =====================================================================
    // ==================== WORLD-ACCESS COMMANDS ==========================
    // =====================================================================

    // Helper: require player and return null with message if console
    private static net.minecraft.server.network.ServerPlayerEntity requirePlayer(
            CommandContext<ServerCommandSource> ctx) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null)
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
        return player;
    }

    // Helper: get player selection or null
    private static SelectionService
            getSelection(net.minecraft.server.network.ServerPlayerEntity player) {
        return BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
    }

    // ========== DRAIN ==========

    /**
     * /bp edit drain [radius]
     * Removes all water/lava blocks from the player's selection (radius=0)
     * or within the given radius from the player.
     */
    private static int executeDrain(CommandContext<ServerCommandSource> ctx, int radius) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        net.minecraft.util.math.BlockPos center = player.getBlockPos();

        int removed = 0;
        if (radius > 0) {
            // Drain in sphere radius
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if ((long)dx*dx+(long)dy*dy+(long)dz*dz > (long)radius*radius) continue;
                        net.minecraft.util.math.BlockPos p =
                            center.add(dx, dy, dz);
                        if (isFluid(world, p)) {
                            world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                            removed++;
                        }
                    }
                }
            }
        } else {
            // Drain selection
            SelectionService sel = getSelection(player);
            if (sel == null || !sel.isComplete()) {
                player.sendMessage(net.minecraft.text.Text.literal(
                    "§c[BuildPali] §r선택 영역 없음. /bp sel wand 으로 선택하거나 반경을 지정하세요."), false);
                return 0;
            }
            BlockPos3i min = sel.getMin();
            BlockPos3i max = sel.getMax();
            for (int x = min.getX(); x <= max.getX(); x++)
                for (int y = min.getY(); y <= max.getY(); y++)
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        net.minecraft.util.math.BlockPos p =
                            new net.minecraft.util.math.BlockPos(x, y, z);
                        if (isFluid(world, p)) {
                            world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                            removed++;
                        }
                    }
        }
        final int r = removed;
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r물/용암 §b" + r + "§r블록 제거 완료."), false);
        return r > 0 ? 1 : 0;
    }

    private static boolean isFluid(net.minecraft.server.world.ServerWorld world,
                                   net.minecraft.util.math.BlockPos p) {
        net.minecraft.block.BlockState s = world.getBlockState(p);
        return s.getBlock() == net.minecraft.block.Blocks.WATER
            || s.getBlock() == net.minecraft.block.Blocks.LAVA
            || !s.getFluidState().isEmpty();
    }

    // ========== FILL ==========

    /**
     * /bp edit fill <pattern> <radius> [depth]
     * Fills air holes (air blocks) from the player's feet downward within radius.
     */
    private static int executeFill(CommandContext<ServerCommandSource> ctx, int radius, int depth) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        net.minecraft.block.Block block = resolveBlock(pattern);
        if (block == null) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r알 수 없는 블록: §e" + pattern), false);
            return 0;
        }

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        net.minecraft.util.math.BlockPos origin = player.getBlockPos();
        int effectiveDepth = depth <= 0 ? 256 : depth;
        int filled = 0;

        // Flood-fill downward from origin within radius cylinder
        java.util.Deque<net.minecraft.util.math.BlockPos> queue = new java.util.ArrayDeque<>();
        java.util.Set<net.minecraft.util.math.BlockPos> visited = new java.util.HashSet<>();
        queue.add(origin);
        visited.add(origin);

        while (!queue.isEmpty()) {
            net.minecraft.util.math.BlockPos cur = queue.poll();
            if (!world.getBlockState(cur).isAir()) continue;
            if (origin.getY() - cur.getY() > effectiveDepth) continue;
            double dx = cur.getX() - origin.getX(), dz = cur.getZ() - origin.getZ();
            if (dx*dx + dz*dz > (double)radius*radius) continue;

            world.setBlockState(cur, block.getDefaultState());
            filled++;

            for (net.minecraft.util.math.Direction dir : net.minecraft.util.math.Direction.values()) {
                net.minecraft.util.math.BlockPos nb = cur.offset(dir);
                if (!visited.contains(nb)) {
                    visited.add(nb);
                    if (world.getBlockState(nb).isAir()) queue.add(nb);
                }
            }
        }

        final int f = filled;
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §rfill: §b" + f + "§r블록 채움 완료."), false);
        return f > 0 ? 1 : 0;
    }

    /**
     * /bp edit fillr <pattern> <radius>
     * Recursive fill — same as fill but without depth limit.
     */
    private static int executeFillRecursive(CommandContext<ServerCommandSource> ctx, int radius) {
        return executeFill(ctx, radius, 0); // depth=0 means unlimited
    }

    // ========== REMOVEABOVE / REMOVEBELOW ==========

    /**
     * /bp edit removeabove [size] [height]
     * Removes non-air blocks above the player up to <height> blocks, within <size> radius.
     */
    private static int executeRemoveAbove(CommandContext<ServerCommandSource> ctx,
                                          int size, int height) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        net.minecraft.util.math.BlockPos origin = player.getBlockPos();
        int removed = 0;

        for (int dx = -size; dx <= size; dx++)
            for (int dz = -size; dz <= size; dz++)
                for (int dy = 1; dy <= height; dy++) {
                    net.minecraft.util.math.BlockPos p = origin.add(dx, dy, dz);
                    if (!world.isInBuildLimit(p)) continue;
                    if (!world.getBlockState(p).isAir()) {
                        world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                        removed++;
                    }
                }

        final int r = removed;
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §rremoveabove: §b" + r + "§r블록 제거."), false);
        return r > 0 ? 1 : 0;
    }

    /**
     * /bp edit removebelow [size] [depth]
     * Removes non-air blocks below the player down to <depth> blocks, within <size> radius.
     */
    private static int executeRemoveBelow(CommandContext<ServerCommandSource> ctx,
                                          int size, int depth) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        net.minecraft.util.math.BlockPos origin = player.getBlockPos();
        int removed = 0;

        for (int dx = -size; dx <= size; dx++)
            for (int dz = -size; dz <= size; dz++)
                for (int dy = 1; dy <= depth; dy++) {
                    net.minecraft.util.math.BlockPos p = origin.add(dx, -dy, dz);
                    if (!world.isInBuildLimit(p)) continue;
                    if (!world.getBlockState(p).isAir()) {
                        world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                        removed++;
                    }
                }

        final int r = removed;
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §rremovebelow: §b" + r + "§r블록 제거."), false);
        return r > 0 ? 1 : 0;
    }

    // ========== EXTINGUISH ==========

    /**
     * /bp edit extinguish [radius]
     * Removes fire blocks from selection (radius=0) or within sphere radius.
     */
    private static int executeExtinguish(CommandContext<ServerCommandSource> ctx, int radius) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        net.minecraft.util.math.BlockPos center = player.getBlockPos();
        int removed = 0;

        if (radius > 0) {
            for (int dx = -radius; dx <= radius; dx++)
                for (int dy = -radius; dy <= radius; dy++)
                    for (int dz = -radius; dz <= radius; dz++) {
                        if ((long)dx*dx+(long)dy*dy+(long)dz*dz > (long)radius*radius) continue;
                        net.minecraft.util.math.BlockPos p = center.add(dx, dy, dz);
                        if (isFire(world, p)) {
                            world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                            removed++;
                        }
                    }
        } else {
            SelectionService sel = getSelection(player);
            if (sel == null || !sel.isComplete()) {
                // default: 40-block radius
                return executeExtinguish(ctx, 40);
            }
            BlockPos3i min = sel.getMin();
            BlockPos3i max = sel.getMax();
            for (int x = min.getX(); x <= max.getX(); x++)
                for (int y = min.getY(); y <= max.getY(); y++)
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        net.minecraft.util.math.BlockPos p =
                            new net.minecraft.util.math.BlockPos(x, y, z);
                        if (isFire(world, p)) {
                            world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                            removed++;
                        }
                    }
        }

        final int r = removed;
        if (r == 0) {
            player.sendMessage(net.minecraft.text.Text.literal("§e[BuildPali] §r끌 불이 없습니다."), false);
        } else {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§a[BuildPali] §r불 §b" + r + "§r블록 제거 완료."), false);
        }
        return 1;
    }

    private static boolean isFire(net.minecraft.server.world.ServerWorld world,
                                   net.minecraft.util.math.BlockPos p) {
        net.minecraft.block.Block b = world.getBlockState(p).getBlock();
        return b == net.minecraft.block.Blocks.FIRE
            || b == net.minecraft.block.Blocks.SOUL_FIRE;
    }

    // ========== FALL ==========

    /**
     * /bp edit fall [reverse]
     * Simulates gravity: floating blocks fall down to the first solid surface.
     * reverse=true: floating blocks fall UP (anti-gravity).
     */
    private static int executeFall(CommandContext<ServerCommandSource> ctx, boolean reverse) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        SelectionService sel = getSelection(player);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r선택 영역이 필요합니다."), false);
            return 0;
        }

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();
        int moved = 0;

        // Per-column fall simulation
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                if (!reverse) {
                    // Normal fall: scan top-to-bottom, drop blocks down
                    int emptyY = min.getY(); // lowest air position in column
                    for (int y = min.getY(); y <= max.getY(); y++) {
                        net.minecraft.util.math.BlockPos p =
                            new net.minecraft.util.math.BlockPos(x, y, z);
                        net.minecraft.block.BlockState state = world.getBlockState(p);
                        if (!state.isAir()) {
                            if (y > emptyY) {
                                world.setBlockState(
                                    new net.minecraft.util.math.BlockPos(x, emptyY, z), state);
                                world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                                moved++;
                            }
                            emptyY++;
                        }
                    }
                } else {
                    // Reverse fall: scan bottom-to-top
                    int emptyY = max.getY();
                    for (int y = max.getY(); y >= min.getY(); y--) {
                        net.minecraft.util.math.BlockPos p =
                            new net.minecraft.util.math.BlockPos(x, y, z);
                        net.minecraft.block.BlockState state = world.getBlockState(p);
                        if (!state.isAir()) {
                            if (y < emptyY) {
                                world.setBlockState(
                                    new net.minecraft.util.math.BlockPos(x, emptyY, z), state);
                                world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
                                moved++;
                            }
                            emptyY--;
                        }
                    }
                }
            }
        }

        final int m = moved;
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §rfall" + (reverse ? " reverse" : "") + ": §b" + m + "§r블록 이동."), false);
        return m > 0 ? 1 : 0;
    }

    // ========== BUTCHER ==========

    /**
     * /bp edit butcher [radius] [-p] [-n] [-a]
     * Kills hostile mobs (and optionally peaceful/NPCs/all) within radius.
     */
    private static int executeButcher(CommandContext<ServerCommandSource> ctx,
                                      int radius, boolean killPeaceful,
                                      boolean killNpcs, boolean killAll) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        net.minecraft.util.math.Box box = net.minecraft.util.math.Box.of(
            player.getPos(), radius * 2.0, radius * 2.0, radius * 2.0);

        java.util.List<net.minecraft.entity.mob.MobEntity> mobs =
            world.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class, box,
                e -> {
                    double d = e.squaredDistanceTo(player);
                    if (d > (double)radius*radius) return false;
                    if (killAll) return true;
                    // Always kill hostiles
                    if (e instanceof net.minecraft.entity.mob.HostileEntity) return true;
                    // Kill peaceful if flag set
                    if (killPeaceful && e instanceof net.minecraft.entity.passive.PassiveEntity)
                        return true;
                    // Kill NPCs (villagers) if flag set
                    if (killNpcs && e instanceof net.minecraft.entity.passive.VillagerEntity)
                        return true;
                    return false;
                });

        int killed = mobs.size();
        for (net.minecraft.entity.mob.MobEntity mob : mobs) {
            mob.discard();
        }

        final int k = killed;
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §rbutcher: §b" + k + "§r개 몹 제거 (반경 §e" + radius + "§r블록)."), false);
        return 1;
    }

    // ========== EXPAND VERT ==========

    /**
     * /bp edit expandvert
     * Expands the selection to encompass the full world height (minY to maxY).
     */
    private static int executeExpandVert(CommandContext<ServerCommandSource> ctx) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        SelectionService sel = getSelection(player);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r선택 영역이 필요합니다."), false);
            return 0;
        }

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        int minY = world.getBottomY();
        int maxY = world.getTopY() - 1;

        BlockPos3i p1 = sel.getPos1();
        BlockPos3i p2 = sel.getPos2();

        BuildPaliCoreFabricMod.setPlayerPos1(player.getUuidAsString(),
            new BlockPos3i(p1.getX(), minY, p1.getZ()));
        BuildPaliCoreFabricMod.setPlayerPos2(player.getUuidAsString(),
            new BlockPos3i(p2.getX(), maxY, p2.getZ()));

        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r선택 영역 수직 확장: Y=§e" + minY + "§r ~ Y=§e" + maxY + "§r"), false);
        return 1;
    }

    // ========== Helper ==========

    // ========== Fix Lighting ==========

    /**
     * /bp edit fixlighting
     * Forces Minecraft to re-evaluate all lighting in the current selection.
     * Iterates each block and triggers a block-update notification.
     */
    private static int executeFixLighting(CommandContext<ServerCommandSource> ctx) {
        net.minecraft.server.network.ServerPlayerEntity player = requirePlayer(ctx);
        if (player == null) return 0;

        SelectionService sel = getSelection(player);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r선택 영역이 필요합니다."), false);
            return 0;
        }

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();
        int updated = 0;

        for (int x = min.getX(); x <= max.getX(); x++)
            for (int y = min.getY(); y <= max.getY(); y++)
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    net.minecraft.util.math.BlockPos p =
                        new net.minecraft.util.math.BlockPos(x, y, z);
                    net.minecraft.block.BlockState state = world.getBlockState(p);
                    // Re-set same state to trigger light recalculation
                    world.setBlockState(p, state,
                        net.minecraft.block.Block.NOTIFY_LISTENERS
                        | net.minecraft.block.Block.FORCE_STATE);
                    updated++;
                }

        final int u = updated;
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r조명 갱신 완료: §b" + u + "§r 블록."), false);
        return 1;
    }

    private static net.minecraft.block.Block resolveBlock(String pattern) {
        try {
            String id = pattern.contains(":") ? pattern : "minecraft:" + pattern;
            net.minecraft.util.Identifier identifier = net.minecraft.util.Identifier.of(id);
            return net.minecraft.registry.Registries.BLOCK.getOrEmpty(identifier).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }
}


