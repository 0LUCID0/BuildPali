package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.PatternSuggestionProvider;

/**
 * Shape commands with full argument support for tab-completion.
 * Structure: /bp shape <subcommand> ...
 * Subcommands: sphere, cylinder (cyl), pyramid, cone, torus, dome, ellipsoid, circle
 * All shapes support [h|hollow] option for hollow variants
 */
public final class ShapeCommands {
    private ShapeCommands() {}

    @SuppressWarnings("unused")
    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> shape = CommandManager.literal("shape")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.shape", 2))
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "shape"));

        // ========== SPHERE ==========
        // /bp shape sphere <block> <radius> [x y z] [h|hollow]
        shape.then(CommandManager.literal("sphere")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "sphere"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "sphere"))
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .executes(ctx -> executeSphere(ctx, false, null))
                    .then(CommandManager.literal("h")
                        .executes(ctx -> executeSphere(ctx, true, null)))
                    .then(CommandManager.literal("hollow")
                        .executes(ctx -> executeSphere(ctx, true, null)))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executeSphere(ctx, false, getCoords(ctx)))
                                .then(CommandManager.literal("h")
                                    .executes(ctx -> executeSphere(ctx, true, getCoords(ctx))))
                                .then(CommandManager.literal("hollow")
                                    .executes(ctx -> executeSphere(ctx, true, getCoords(ctx))))))))));

        // ========== CUBOID ==========
        // /bp shape cuboid <block> <width> <height> <depth> [x y z] [h|hollow]
        shape.then(CommandManager.literal("cuboid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "cuboid"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("width", IntegerArgumentType.integer(1, 256))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 256))
                        .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256))
                            .executes(ctx -> executeCuboid(ctx, false, null))
                            .then(CommandManager.literal("h")
                                .executes(ctx -> executeCuboid(ctx, true, null)))
                            .then(CommandManager.literal("hollow")
                                .executes(ctx -> executeCuboid(ctx, true, null)))
                            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                        .executes(ctx -> executeCuboid(ctx, false, getCoords(ctx)))
                                        .then(CommandManager.literal("h")
                                            .executes(ctx -> executeCuboid(ctx, true, getCoords(ctx))))
                                        .then(CommandManager.literal("hollow")
                                            .executes(ctx -> executeCuboid(ctx, true, getCoords(ctx))))))))))));

        // ========== CYLINDER ==========
        // /bp shape cylinder <block> <radius> <height> [x y z] [h|hollow]
        shape.then(CommandManager.literal("cylinder")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "cylinder"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 1000))
                        .executes(ctx -> executeCylinder(ctx, false, null))
                        .then(CommandManager.literal("h")
                            .executes(ctx -> executeCylinder(ctx, true, null)))
                        .then(CommandManager.literal("hollow")
                            .executes(ctx -> executeCylinder(ctx, true, null)))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeCylinder(ctx, false, getCoords(ctx)))
                                    .then(CommandManager.literal("h")
                                        .executes(ctx -> executeCylinder(ctx, true, getCoords(ctx))))
                                    .then(CommandManager.literal("hollow")
                                        .executes(ctx -> executeCylinder(ctx, true, getCoords(ctx)))))))))));

        // /bp shape cyl (alias)
        shape.then(CommandManager.literal("cyl")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "cylinder"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 1000))
                        .executes(ctx -> executeCylinder(ctx, false, null))
                        .then(CommandManager.literal("h")
                            .executes(ctx -> executeCylinder(ctx, true, null)))
                        .then(CommandManager.literal("hollow")
                            .executes(ctx -> executeCylinder(ctx, true, null)))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeCylinder(ctx, false, getCoords(ctx)))
                                    .then(CommandManager.literal("h")
                                        .executes(ctx -> executeCylinder(ctx, true, getCoords(ctx))))
                                    .then(CommandManager.literal("hollow")
                                        .executes(ctx -> executeCylinder(ctx, true, getCoords(ctx)))))))))));

        // ========== PYRAMID ==========
        // /bp shape pyramid <block> <size> [x y z] [h|hollow]
        shape.then(CommandManager.literal("pyramid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "pyramid"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 500))
                    .executes(ctx -> executePyramid(ctx, false, null))
                    .then(CommandManager.literal("h")
                        .executes(ctx -> executePyramid(ctx, true, null)))
                    .then(CommandManager.literal("hollow")
                        .executes(ctx -> executePyramid(ctx, true, null)))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executePyramid(ctx, false, getCoords(ctx)))
                                .then(CommandManager.literal("h")
                                    .executes(ctx -> executePyramid(ctx, true, getCoords(ctx))))
                                .then(CommandManager.literal("hollow")
                                    .executes(ctx -> executePyramid(ctx, true, getCoords(ctx))))))))));

        // ========== CONE ==========
        // /bp shape cone <block> <radius> <height> [x y z] [h|hollow]
        shape.then(CommandManager.literal("cone")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "cone"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 1000))
                        .executes(ctx -> executeCone(ctx, false, null))
                        .then(CommandManager.literal("h")
                            .executes(ctx -> executeCone(ctx, true, null)))
                        .then(CommandManager.literal("hollow")
                            .executes(ctx -> executeCone(ctx, true, null)))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeCone(ctx, false, getCoords(ctx)))
                                    .then(CommandManager.literal("h")
                                        .executes(ctx -> executeCone(ctx, true, getCoords(ctx))))
                                    .then(CommandManager.literal("hollow")
                                        .executes(ctx -> executeCone(ctx, true, getCoords(ctx)))))))))));

        // ========== TORUS ==========
        // /bp shape torus <block> <majorRadius> <minorRadius> [x y z] [h|hollow]
        shape.then(CommandManager.literal("torus")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "torus"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("majorRadius", DoubleArgumentType.doubleArg(1, 500))
                    .then(CommandManager.argument("minorRadius", DoubleArgumentType.doubleArg(0.1, 100))
                        .executes(ctx -> executeTorus(ctx, false, null))
                        .then(CommandManager.literal("h")
                            .executes(ctx -> executeTorus(ctx, true, null)))
                        .then(CommandManager.literal("hollow")
                            .executes(ctx -> executeTorus(ctx, true, null)))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeTorus(ctx, false, getCoords(ctx)))
                                    .then(CommandManager.literal("h")
                                        .executes(ctx -> executeTorus(ctx, true, getCoords(ctx))))
                                    .then(CommandManager.literal("hollow")
                                        .executes(ctx -> executeTorus(ctx, true, getCoords(ctx)))))))))));

        // ========== DOME ==========
        // /bp shape dome <block> <radius> [x y z] [h|hollow]
        shape.then(CommandManager.literal("dome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "dome"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .executes(ctx -> executeDome(ctx, false, null))
                    .then(CommandManager.literal("h")
                        .executes(ctx -> executeDome(ctx, true, null)))
                    .then(CommandManager.literal("hollow")
                        .executes(ctx -> executeDome(ctx, true, null)))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executeDome(ctx, false, getCoords(ctx)))
                                .then(CommandManager.literal("h")
                                    .executes(ctx -> executeDome(ctx, true, getCoords(ctx))))
                                .then(CommandManager.literal("hollow")
                                    .executes(ctx -> executeDome(ctx, true, getCoords(ctx))))))))));

        // ========== ELLIPSOID ==========
        // /bp shape ellipsoid <block> <rx> <ry> <rz> [x y z] [h|hollow]
        shape.then(CommandManager.literal("ellipsoid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "ellipsoid"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("rx", DoubleArgumentType.doubleArg(0.1, 500))
                    .then(CommandManager.argument("ry", DoubleArgumentType.doubleArg(0.1, 500))
                        .then(CommandManager.argument("rz", DoubleArgumentType.doubleArg(0.1, 500))
                            .executes(ctx -> executeEllipsoid(ctx, false, null))
                            .then(CommandManager.literal("h")
                                .executes(ctx -> executeEllipsoid(ctx, true, null)))
                            .then(CommandManager.literal("hollow")
                                .executes(ctx -> executeEllipsoid(ctx, true, null)))
                            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                        .executes(ctx -> executeEllipsoid(ctx, false, getCoords(ctx)))
                                        .then(CommandManager.literal("h")
                                            .executes(ctx -> executeEllipsoid(ctx, true, getCoords(ctx))))
                                        .then(CommandManager.literal("hollow")
                                            .executes(ctx -> executeEllipsoid(ctx, true, getCoords(ctx))))))))))));

        // ========== CIRCLE ==========
        // /bp shape circle <block> <radius> [axis] [x y z] [h|hollow]
        shape.then(CommandManager.literal("circle")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "circle"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .executes(ctx -> executeCircle(ctx, "y", false, null))
                    .then(CommandManager.literal("h")
                        .executes(ctx -> executeCircle(ctx, "y", true, null)))
                    .then(CommandManager.literal("hollow")
                        .executes(ctx -> executeCircle(ctx, "y", true, null)))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executeCircle(ctx, "y", false, getCoords(ctx)))
                                .then(CommandManager.literal("h")
                                    .executes(ctx -> executeCircle(ctx, "y", true, getCoords(ctx))))
                                .then(CommandManager.literal("hollow")
                                    .executes(ctx -> executeCircle(ctx, "y", true, getCoords(ctx)))))))
                    .then(CommandManager.argument("axis", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            builder.suggest("x").suggest("y").suggest("z");
                            return builder.buildFuture();
                        })
                        .executes(ctx -> executeCircle(ctx, StringArgumentType.getString(ctx, "axis"), false, null))
                        .then(CommandManager.literal("h")
                            .executes(ctx -> executeCircle(ctx, StringArgumentType.getString(ctx, "axis"), true, null)))
                        .then(CommandManager.literal("hollow")
                            .executes(ctx -> executeCircle(ctx, StringArgumentType.getString(ctx, "axis"), true, null)))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeCircle(ctx, StringArgumentType.getString(ctx, "axis"), false, getCoords(ctx)))
                                    .then(CommandManager.literal("h")
                                        .executes(ctx -> executeCircle(ctx, StringArgumentType.getString(ctx, "axis"), true, getCoords(ctx))))
                                    .then(CommandManager.literal("hollow")
                                        .executes(ctx -> executeCircle(ctx, StringArgumentType.getString(ctx, "axis"), true, getCoords(ctx)))))))))));


        // ========== NATURE GENERATION ==========

        // /bp shape forest <type> <radius> [density] — WorldEdit's /forestgen: trees on the ground
        //     of density% (5) of the columns in a cube of ±radius around you
        shape.then(CommandManager.literal("forest")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "forest"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> net.minecraft.command.CommandSource.suggestMatching(
                    dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter.treeTypes(), builder))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 100))
                    .executes(ctx -> executeForest(ctx, 5))
                    .then(CommandManager.argument("density", DoubleArgumentType.doubleArg(0, 100))
                        .executes(ctx -> executeForest(ctx, DoubleArgumentType.getDouble(ctx, "density")))))));

        // /bp shape pumpkins [radius] [density] — WorldEdit's /pumpkins: pumpkin patches on the grass
        //     of density% (2) of the columns around you
        shape.then(CommandManager.literal("pumpkins")
            .executes(ctx -> executePumpkins(ctx, 10, 2))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executePumpkins(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 2))
                .then(CommandManager.argument("density", DoubleArgumentType.doubleArg(0, 100))
                    .executes(ctx -> executePumpkins(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                        DoubleArgumentType.getDouble(ctx, "density"))))));

        // /bp shape flora [radius] [density]
        shape.then(CommandManager.literal("flora")
            .executes(ctx -> executeShapeFlora(ctx, 10, 20))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeShapeFlora(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 20))
                .then(CommandManager.argument("density", IntegerArgumentType.integer(1, 100))
                    .executes(ctx -> executeShapeFlora(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"),
                        IntegerArgumentType.getInteger(ctx, "density"))))));

        // Register the shape category
        parent.then(shape);
    }

    // ========== Helper Methods ==========


    /**
     * 범용 Shape 명령어 실행 메서드 - 중복 코드 제거
     */
    private static int executeGenericShape(CommandContext<ServerCommandSource> ctx, String block,
            String commandName, boolean hollow, String params, int[] coords) {
        String cmd = "shape " + commandName + " " + block + " " + params;
        if (hollow) cmd += " h";

        // ✅ 직접 ShapeCommandExecutor 호출 (BuildPaliCoreFabricMod 레이어 제거)
        return ShapeCommandExecutor.execute(ctx, cmd, coords);
    }

    // ========== Helper Methods ==========

    /**
     * 명령어 컨텍스트에서 x, y, z 좌표를 추출
     * @param ctx 명령어 컨텍스트
     * @return 좌표 배열 [x, y, z] 또는 null (좌표 없을 때)
     */
    private static int[] getCoords(CommandContext<ServerCommandSource> ctx) {
        try {
            int x = IntegerArgumentType.getInteger(ctx, "x");
            int y = IntegerArgumentType.getInteger(ctx, "y");
            int z = IntegerArgumentType.getInteger(ctx, "z");
            return new int[]{x, y, z};
        } catch (Exception e) {
            // 좌표가 없으면 null 반환 (선택적 인자이므로 정상)
            return null;
        }
    }

    // ========== Execute Methods ==========

    private static int executeSphere(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        return executeGenericShape(ctx, block, "sphere", hollow, String.valueOf(radius), coords);  // ✅ 간단해짐
    }

    private static int executeCuboid(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        int width = IntegerArgumentType.getInteger(ctx, "width");
        int height = IntegerArgumentType.getInteger(ctx, "height");
        int depth = IntegerArgumentType.getInteger(ctx, "depth");
        String cmd = "cuboid " + block + " " + width + " " + height + " " + depth;
        if (hollow) cmd += " h";
        // ✅ 직접 ShapeCommandExecutor 호출
        return ShapeCommandExecutor.execute(ctx, cmd, coords);
    }

    private static int executeCylinder(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        int height = IntegerArgumentType.getInteger(ctx, "height");
        return executeGenericShape(ctx, block, "cylinder", hollow, radius + " " + height, coords);  // ✅ 간단해짐
    }

    private static int executePyramid(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        int size = IntegerArgumentType.getInteger(ctx, "size");
        return executeGenericShape(ctx, block, "pyramid", hollow, String.valueOf(size), coords);  // ✅ 간단해짐
    }

    private static int executeCone(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        int height = IntegerArgumentType.getInteger(ctx, "height");
        return executeGenericShape(ctx, block, "cone", hollow, radius + " " + height, coords);  // ✅ 간단해짐
    }

    private static int executeTorus(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double majorRadius = DoubleArgumentType.getDouble(ctx, "majorRadius");
        double minorRadius = DoubleArgumentType.getDouble(ctx, "minorRadius");
        return executeGenericShape(ctx, block, "torus", hollow, majorRadius + " " + minorRadius, coords);  // ✅ 간단해짐
    }

    private static int executeDome(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        return executeGenericShape(ctx, block, "dome", hollow, String.valueOf(radius), coords);  // ✅ 간단해짐
    }

    private static int executeEllipsoid(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double rx = DoubleArgumentType.getDouble(ctx, "rx");
        double ry = DoubleArgumentType.getDouble(ctx, "ry");
        double rz = DoubleArgumentType.getDouble(ctx, "rz");
        return executeGenericShape(ctx, block, "ellipsoid", hollow, rx + " " + ry + " " + rz, coords);  // ✅ 간단해짐
    }

    private static int executeCircle(CommandContext<ServerCommandSource> ctx, String axis, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        return executeGenericShape(ctx, block, "circle", hollow, radius + " " + axis, coords);  // ✅ 간단해짐
    }

    // ========== Nature Generation ==========

    // forest and pumpkins grow vanilla's trees and pumpkin patches: they routed to engine
    // commands that never existed, and did nothing
    private static int executeForest(CommandContext<ServerCommandSource> ctx, double density) {
        String type = StringArgumentType.getString(ctx, "type");
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        return dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter.report(ctx.getSource(),
            dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter.forestGen(player, radius, type, density), type);
    }

    private static int executePumpkins(CommandContext<ServerCommandSource> ctx, int radius, double density) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        return dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter.report(ctx.getSource(),
            dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter.pumpkins(player, radius, density), "pumpkins");
    }

    private static int executeShapeFlora(CommandContext<ServerCommandSource> ctx, int radius, int density) {
        // ✅ 직접 ShapeCommandExecutor 호출
        return ShapeCommandExecutor.execute(ctx, "flora " + radius + " " + density);
    }
}
