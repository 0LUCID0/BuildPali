package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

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
 * Subcommands: sphere, hsphere, cylinder, cyl, pyramid, cone, torus, dome, ellipsoid, circle
 */
public final class ShapeCommands {
    private ShapeCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> shape = CommandManager.literal("shape")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.shape", 2))
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "shape"));

        // ========== SPHERE ==========
        // /bp shape sphere <block> <radius> [h|hollow] [x y z]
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

        // /bp shape hsphere <block> <radius> [x y z]
        shape.then(CommandManager.literal("hsphere")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "sphere"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .executes(ctx -> executeSphere(ctx, true, null))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executeSphere(ctx, true, getCoords(ctx)))))))));

        // ========== CYLINDER ==========
        // /bp shape cylinder <block> <radius> <height> [h] [x y z]
        shape.then(CommandManager.literal("cylinder")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "cylinder"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 1000))
                        .executes(ctx -> executeCylinder(ctx, false, null))
                        .then(CommandManager.literal("h")
                            .executes(ctx -> executeCylinder(ctx, true, null)))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeCylinder(ctx, false, getCoords(ctx)))
                                    .then(CommandManager.literal("h")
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
                            .executes(ctx -> executeCylinder(ctx, true, null)))))));

        // /bp shape hcylinder, /bp shape hcyl
        shape.then(CommandManager.literal("hcylinder")
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 1000))
                        .executes(ctx -> executeCylinder(ctx, true, null))))));

        shape.then(CommandManager.literal("hcyl")
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 1000))
                        .executes(ctx -> executeCylinder(ctx, true, null))))));

        // ========== PYRAMID ==========
        // /bp shape pyramid <block> <size> [h] [x y z]
        shape.then(CommandManager.literal("pyramid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "pyramid"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 500))
                    .executes(ctx -> executePyramid(ctx, false, null))
                    .then(CommandManager.literal("h")
                        .executes(ctx -> executePyramid(ctx, true, null)))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executePyramid(ctx, false, getCoords(ctx)))))))));

        shape.then(CommandManager.literal("hpyramid")
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 500))
                    .executes(ctx -> executePyramid(ctx, true, null)))));

        // ========== CONE ==========
        // /bp shape cone <block> <radius> <height> [h] [x y z]
        shape.then(CommandManager.literal("cone")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "cone"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 1000))
                        .executes(ctx -> executeCone(ctx, false, null))
                        .then(CommandManager.literal("h")
                            .executes(ctx -> executeCone(ctx, true, null)))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeCone(ctx, false, getCoords(ctx))))))))));

        shape.then(CommandManager.literal("hcone")
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 1000))
                        .executes(ctx -> executeCone(ctx, true, null))))));

        // ========== TORUS ==========
        // /bp shape torus <block> <majorRadius> <minorRadius> [h] [x y z]
        shape.then(CommandManager.literal("torus")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "torus"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("majorRadius", DoubleArgumentType.doubleArg(1, 500))
                    .then(CommandManager.argument("minorRadius", DoubleArgumentType.doubleArg(0.1, 100))
                        .executes(ctx -> executeTorus(ctx, false, null))
                        .then(CommandManager.literal("h")
                            .executes(ctx -> executeTorus(ctx, true, null)))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeTorus(ctx, false, getCoords(ctx))))))))));

        // ========== DOME ==========
        // /bp shape dome <block> <radius> [h] [x y z]
        shape.then(CommandManager.literal("dome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "dome"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .executes(ctx -> executeDome(ctx, false, null))
                    .then(CommandManager.literal("h")
                        .executes(ctx -> executeDome(ctx, true, null)))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executeDome(ctx, false, getCoords(ctx)))))))));

        shape.then(CommandManager.literal("hdome")
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .executes(ctx -> executeDome(ctx, true, null)))));

        // ========== ELLIPSOID ==========
        // /bp shape ellipsoid <block> <rx> <ry> <rz> [h] [x y z]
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
                            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                        .executes(ctx -> executeEllipsoid(ctx, false, getCoords(ctx)))))))))));

        // ========== CIRCLE ==========
        // /bp shape circle <block> <radius> [axis] [h] [x y z]
        shape.then(CommandManager.literal("circle")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "circle"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .executes(ctx -> executeCircle(ctx, "y", false, null))
                    .then(CommandManager.argument("axis", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            builder.suggest("x").suggest("y").suggest("z");
                            return builder.buildFuture();
                        })
                        .executes(ctx -> executeCircle(ctx, StringArgumentType.getString(ctx, "axis"), false, null))
                        .then(CommandManager.literal("h")
                            .executes(ctx -> executeCircle(ctx, StringArgumentType.getString(ctx, "axis"), true, null)))))));

        // ========== NATURE GENERATION ==========

        // /bp shape forest <type> <radius>
        shape.then(CommandManager.literal("forest")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "forest"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    builder.suggest("oak").suggest("birch").suggest("spruce").suggest("jungle")
                        .suggest("acacia").suggest("dark_oak").suggest("cherry").suggest("mangrove");
                    return builder.buildFuture();
                })
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 100))
                    .executes(ShapeCommands::executeForest))));

        // /bp shape pumpkins [radius]
        shape.then(CommandManager.literal("pumpkins")
            .executes(ctx -> executePumpkins(ctx, 10))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executePumpkins(ctx, IntegerArgumentType.getInteger(ctx, "radius")))));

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

    private static int[] getCoords(CommandContext<ServerCommandSource> ctx) {
        try {
            int x = IntegerArgumentType.getInteger(ctx, "x");
            int y = IntegerArgumentType.getInteger(ctx, "y");
            int z = IntegerArgumentType.getInteger(ctx, "z");
            return new int[]{x, y, z};
        } catch (Exception e) {
            return null;
        }
    }

    // ========== Execute Methods ==========

    private static int executeSphere(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        String cmd = (hollow ? "hsphere " : "sphere ") + block + " " + radius;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeCylinder(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        int height = IntegerArgumentType.getInteger(ctx, "height");
        String cmd = (hollow ? "hcyl " : "cyl ") + block + " " + radius + " " + height;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executePyramid(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        int size = IntegerArgumentType.getInteger(ctx, "size");
        String cmd = (hollow ? "hpyramid " : "pyramid ") + block + " " + size;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeCone(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        int height = IntegerArgumentType.getInteger(ctx, "height");
        String cmd = (hollow ? "hcone " : "cone ") + block + " " + radius + " " + height;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeTorus(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double majorRadius = DoubleArgumentType.getDouble(ctx, "majorRadius");
        double minorRadius = DoubleArgumentType.getDouble(ctx, "minorRadius");
        String cmd = "torus " + block + " " + majorRadius + " " + minorRadius + (hollow ? " h" : "");
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeDome(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        String cmd = (hollow ? "hdome " : "dome ") + block + " " + radius;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeEllipsoid(CommandContext<ServerCommandSource> ctx, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double rx = DoubleArgumentType.getDouble(ctx, "rx");
        double ry = DoubleArgumentType.getDouble(ctx, "ry");
        double rz = DoubleArgumentType.getDouble(ctx, "rz");
        String cmd = (hollow ? "hellipsoid " : "ellipsoid ") + block + " " + rx + " " + ry + " " + rz;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeCircle(CommandContext<ServerCommandSource> ctx, String axis, boolean hollow, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        String cmd = (hollow ? "hcircle " : "circle ") + block + " " + radius + " " + axis;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    // ========== Nature Generation ==========

    private static int executeForest(CommandContext<ServerCommandSource> ctx) {
        String type = StringArgumentType.getString(ctx, "type");
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "forest " + type + " " + radius);
    }

    private static int executePumpkins(CommandContext<ServerCommandSource> ctx, int radius) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "pumpkins " + radius);
    }

    private static int executeShapeFlora(CommandContext<ServerCommandSource> ctx, int radius, int density) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "flora " + radius + " " + density);
    }
}
