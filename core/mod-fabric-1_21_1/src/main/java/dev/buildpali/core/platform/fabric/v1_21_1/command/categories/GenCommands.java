package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.CurveGenerator;
import dev.buildpali.core.logic.shape.MeshDeformEngine;

/**
 * Advanced generation commands grouped under /bp gen (maze, heightmap, layers, generate, generatebiome).
 * 📍 모든 gen 명령어는 선택적으로 마지막에 [x y z] 좌표를 받을 수 있습니다.
 */
public final class GenCommands {
    private GenCommands() {}

    @SuppressWarnings("unused")
    public static void register(LiteralArgumentBuilder<ServerCommandSource> bp, CommandDispatcher<ServerCommandSource> dispatcher) {
        // dispatcher parameter is reserved for future use
        // Root category: /bp gen
        LiteralArgumentBuilder<ServerCommandSource> gen = CommandManager.literal("gen")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.gen", 2))
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "gen"));

        // /bp gen maze <wallBlock> [roomSize] [wallThickness] [-a algorithm] [x y z]
        gen.then(CommandManager.literal("maze")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "maze"))
            .then(CommandManager.argument("wallBlock", PatternArgumentType.pattern())
                .executes(ctx -> executeMaze(ctx, 5, 1, "dfs", null))
                .then(CommandManager.argument("roomSize", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> executeMaze(ctx, IntegerArgumentType.getInteger(ctx, "roomSize"), 1, "dfs", null))
                    .then(CommandManager.argument("wallThickness", IntegerArgumentType.integer(1, 10))
                        .executes(ctx -> executeMaze(ctx,
                            IntegerArgumentType.getInteger(ctx, "roomSize"),
                            IntegerArgumentType.getInteger(ctx, "wallThickness"), "dfs", null))
                        .then(CommandManager.literal("-a")
                            .then(CommandManager.argument("algorithm", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("dfs");
                                    builder.suggest("prim");
                                    builder.suggest("kruskal");
                                    builder.suggest("bsp");
                                    builder.suggest("grow");
                                    builder.suggest("div");
                                    builder.suggest("eller");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> executeMaze(ctx,
                                    IntegerArgumentType.getInteger(ctx, "roomSize"),
                                    IntegerArgumentType.getInteger(ctx, "wallThickness"),
                                    StringArgumentType.getString(ctx, "algorithm"), null))
                                // 좌표 옵션 추가
                                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                            .executes(ctx -> executeMaze(ctx,
                                                IntegerArgumentType.getInteger(ctx, "roomSize"),
                                                IntegerArgumentType.getInteger(ctx, "wallThickness"),
                                                StringArgumentType.getString(ctx, "algorithm"),
                                                getCoords(ctx))))))))))));

        // /bp gen heightmap <file> <pattern> [maxHeight] [x y z]
        gen.then(CommandManager.literal("heightmap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "heightmap"))
            .then(CommandManager.argument("file", StringArgumentType.word())
                .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .executes(ctx -> executeHeightmap(ctx, 255, null))
                    .then(CommandManager.argument("maxHeight", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> executeHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "maxHeight"), null))
                        // 좌표 옵션 추가
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "maxHeight"), getCoords(ctx)))))))
                    // 좌표만 있고 maxHeight 없는 경우도 지원
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executeHeightmap(ctx, 255, getCoords(ctx)))))))));

        // /bp gen layers <layers> [x y z]
        gen.then(CommandManager.literal("layers")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "layers"))
            .then(CommandManager.argument("layers", StringArgumentType.greedyString())
                .executes(ctx -> executeLayers(ctx, null))));
                // 참고: greedyString 때문에 좌표 옵션 추가가 복잡함 - 현재는 플레이어 기준으로 실행

        // /bp gen generate <pattern> <expression> [x y z]
        gen.then(CommandManager.literal("generate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generate"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                    .executes(ctx -> executeGenerate(ctx, null)))));
                // 참고: greedyString 때문에 좌표 옵션 추가가 복잡함 - 현재는 플레이어 기준으로 실행

        // /bp gen generatebiome <biome> [x y z]
        gen.then(CommandManager.literal("generatebiome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generatebiome"))
            .then(CommandManager.argument("biome", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    try {
                        var world = ctx.getSource().getWorld();
                        var biomeRegistry = world.getRegistryManager().get(net.minecraft.registry.RegistryKeys.BIOME);
                        biomeRegistry.getIds().forEach(id -> builder.suggest(id.toString()));
                    } catch (Exception ignored) {}
                    return builder.buildFuture();
                })
                .executes(ctx -> executeGenerateBiome(ctx, null))
                // 좌표 옵션 추가
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> executeGenerateBiome(ctx, getCoords(ctx))))))));

        // ========== NEW GEN COMMANDS ==========

        // /bp gen tree <type> [x y z]
        // 지원 타입: oak, birch, spruce, jungle, acacia, dark_oak, cherry, mangrove, bamboo, azalea
        gen.then(CommandManager.literal("tree")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "tree"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"oak","birch","spruce","jungle","acacia","dark_oak",
                            "cherry","mangrove","bamboo","azalea","big_oak","mega_spruce","mega_jungle"}) {
                        builder.suggest(t);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> executeTree(ctx, null, 0L))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> executeTree(ctx, getCoords(ctx), 0L))
                            .then(CommandManager.argument("salt", com.mojang.brigadier.arguments.LongArgumentType.longArg())
                                .executes(ctx -> executeTree(ctx, getCoords(ctx),
                                    com.mojang.brigadier.arguments.LongArgumentType.getLong(ctx, "salt"))))))))));

        // /bp gen ore <block> <size> <count> [x y z]
        gen.then(CommandManager.literal("ore")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "ore"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 64))
                    .executes(ctx -> executeOre(ctx, IntegerArgumentType.getInteger(ctx, "size"), 1, null))
                    .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> executeOre(ctx,
                            IntegerArgumentType.getInteger(ctx, "size"),
                            IntegerArgumentType.getInteger(ctx, "count"), null))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeOre(ctx,
                                        IntegerArgumentType.getInteger(ctx, "size"),
                                        IntegerArgumentType.getInteger(ctx, "count"),
                                        getCoords(ctx))))))))));

        // /bp gen noise <type> <scale> [x y z]
        // 타입: perlin, simplex, worley, value, cellular, ridged, billow, voronoi
        gen.then(CommandManager.literal("noise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "noise"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"perlin","simplex","worley","value","cellular","ridged","billow","voronoi"}) {
                        builder.suggest(t);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> executeNoise(ctx, 1.0, null))
                .then(CommandManager.argument("scale", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.01, 100.0))
                    .executes(ctx -> executeNoise(ctx, com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "scale"), null))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executeNoise(ctx,
                                    com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "scale"),
                                    getCoords(ctx)))))))));

        // /bp gen caves [density] [x y z]
        gen.then(CommandManager.literal("caves")
            .executes(ctx -> executeCaves(ctx, 0.5, null))
            .then(CommandManager.argument("density", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.1, 1.0))
                .executes(ctx -> executeCaves(ctx,
                    com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "density"), null))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> executeCaves(ctx,
                                com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "density"),
                                getCoords(ctx))))))));

        // ========== CURVE (Catmull-Rom spline) ==========

        // /bp gen curve waypoint [x y z]  — add a waypoint at player/coords
        // /bp gen curve run <pattern> [tension] [thickness]  — generate the spline
        // /bp gen curve clear            — clear stored waypoints
        // /bp gen curve list             — show stored waypoints
        LiteralArgumentBuilder<net.minecraft.server.command.ServerCommandSource> curveNode =
            CommandManager.literal("curve")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "curve"));

        // waypoint sub-command
        curveNode.then(CommandManager.literal("waypoint")
            .executes(ctx -> executeCurveWaypoint(ctx, null))
            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(ctx -> executeCurveWaypoint(ctx,
                            new int[]{
                                IntegerArgumentType.getInteger(ctx, "x"),
                                IntegerArgumentType.getInteger(ctx, "y"),
                                IntegerArgumentType.getInteger(ctx, "z")
                            }))))));

        // run sub-command
        curveNode.then(CommandManager.literal("run")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "curve run"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> executeCurveRun(ctx, 0.5, 0))
                .then(CommandManager.argument("tension", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.0, 1.0))
                    .executes(ctx -> executeCurveRun(ctx,
                        com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "tension"), 0))
                    .then(CommandManager.argument("thickness", IntegerArgumentType.integer(0, 16))
                        .executes(ctx -> executeCurveRun(ctx,
                            com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "tension"),
                            IntegerArgumentType.getInteger(ctx, "thickness")))))));

        // clear sub-command
        curveNode.then(CommandManager.literal("clear")
            .executes(GenCommands::executeCurveClear));

        // list sub-command
        curveNode.then(CommandManager.literal("list")
            .executes(GenCommands::executeCurveList));

        gen.then(curveNode);

        // ========== MESH DEFORM ==========
        // /bp gen deform <op> <radius> [strength] [falloff] [x y z]
        // op: raise, lower, smooth, spike, flatten
        // falloff: cosine(기본), gaussian, linear, sharp
        LiteralArgumentBuilder<net.minecraft.server.command.ServerCommandSource> deformNode =
            CommandManager.literal("deform")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "deform"));

        for (String opName : new String[]{"raise","lower","smooth","spike","flatten"}) {
            deformNode.then(CommandManager.literal(opName)
                .executes(ctx -> executeDeform(ctx, opName, 10, 5.0, "cosine", null, null))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 128))
                    .executes(ctx -> executeDeform(ctx, opName,
                        IntegerArgumentType.getInteger(ctx, "radius"), 5.0, "cosine", null, null))
                    .then(CommandManager.argument("strength",
                            com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.1, 50.0))
                        .executes(ctx -> executeDeform(ctx, opName,
                            IntegerArgumentType.getInteger(ctx, "radius"),
                            com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "strength"),
                            "cosine", null, null))
                        .then(CommandManager.argument("falloff", StringArgumentType.word())
                            .suggests((ctx, builder) -> {
                                for (String f : new String[]{"cosine","gaussian","linear","sharp"})
                                    builder.suggest(f);
                                return builder.buildFuture();
                            })
                            .executes(ctx -> executeDeform(ctx, opName,
                                IntegerArgumentType.getInteger(ctx, "radius"),
                                com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "strength"),
                                StringArgumentType.getString(ctx, "falloff"), null, null))
                            .then(CommandManager.argument("material", PatternArgumentType.pattern())
                                .executes(ctx -> executeDeform(ctx, opName,
                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                    com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "strength"),
                                    StringArgumentType.getString(ctx, "falloff"),
                                    null,
                                    PatternArgumentType.getPattern(ctx, "material"))))))));
        }

        gen.then(deformNode);

        // Attach the category to /bp
        bp.then(gen);
    }

    // ========== Curve Executors ==========

    private static int executeCurveWaypoint(CommandContext<net.minecraft.server.command.ServerCommandSource> ctx, int[] coords) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();
        BlockPos3i pos;
        if (coords != null) {
            pos = new BlockPos3i(coords[0], coords[1], coords[2]);
        } else {
            net.minecraft.util.math.BlockPos bp = player.getBlockPos();
            pos = new BlockPos3i(bp.getX(), bp.getY(), bp.getZ());
        }
        int count = CurveGenerator.addWaypoint(playerId, pos);
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r웨이포인트 §e" + count + "§r 추가: §b(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")§r"
            + (count >= 2 ? "  §7— /bp gen curve run <패턴> 으로 생성" : "")), false);
        return 1;
    }

    private static int executeCurveRun(CommandContext<net.minecraft.server.command.ServerCommandSource> ctx,
                                       double tension, int thickness) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();
        java.util.List<BlockPos3i> waypoints =
            CurveGenerator.getWaypoints(playerId);

        if (waypoints.size() < 2) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r최소 2개의 웨이포인트가 필요합니다. "
                + "현재: §e" + waypoints.size() + "§r개. /bp gen curve waypoint 로 추가하세요."), false);
            return 0;
        }

        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        java.util.List<BlockPos3i> curvePts =
            CurveGenerator.catmullRom(waypoints, tension, thickness);

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        // Place blocks along the curve
        int placed = 0;
        for (BlockPos3i pos : curvePts) {
            net.minecraft.util.math.BlockPos bp =
                new net.minecraft.util.math.BlockPos(pos.getX(), pos.getY(), pos.getZ());
            if (!world.isInBuildLimit(bp)) continue;
            // Resolve pattern to block ID (simple single-block support for now)
            net.minecraft.block.Block block = resolveBlock(pattern);
            if (block != null) {
                world.setBlockState(bp, block.getDefaultState());
                placed++;
            }
        }

        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r곡선 생성 완료: §b" + placed + "§r개 블록"
            + " (웨이포인트 §e" + waypoints.size() + "§r개, 텐션 §e" + tension + "§r, 두께 §e" + thickness + "§r)"), false);
        return 1;
    }

    private static int executeCurveClear(CommandContext<net.minecraft.server.command.ServerCommandSource> ctx) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        CurveGenerator.clearWaypoints(player.getUuidAsString());
        player.sendMessage(net.minecraft.text.Text.literal("§a[BuildPali] §r웨이포인트 초기화 완료."), false);
        return 1;
    }

    private static int executeCurveList(CommandContext<net.minecraft.server.command.ServerCommandSource> ctx) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        java.util.List<BlockPos3i> pts =
            CurveGenerator.getWaypoints(player.getUuidAsString());
        if (pts.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§e[BuildPali] §r저장된 웨이포인트가 없습니다. /bp gen curve waypoint 로 추가하세요."), false);
            return 1;
        }
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r웨이포인트 목록 (" + pts.size() + "개):"), false);
        for (int i = 0; i < pts.size(); i++) {
            BlockPos3i p = pts.get(i);
            player.sendMessage(net.minecraft.text.Text.literal(
                "  §e" + (i+1) + ". §b(" + p.getX() + ", " + p.getY() + ", " + p.getZ() + ")"), false);
        }
        return 1;
    }

    /** Resolves a block ID string to a Minecraft Block. Returns null on failure. */
    private static net.minecraft.block.Block resolveBlock(String pattern) {
        try {
            String id = pattern.contains(":") ? pattern : "minecraft:" + pattern;
            net.minecraft.util.Identifier identifier = net.minecraft.util.Identifier.of(id);
            return net.minecraft.registry.Registries.BLOCK.getOrEmpty(identifier).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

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

    private static int executeMaze(CommandContext<ServerCommandSource> ctx, int roomSize, int wallThickness, String algorithm, int[] coords) {
        String wallBlock = PatternArgumentType.getPattern(ctx, "wallBlock");
        String cmd = "maze " + wallBlock + " " + roomSize + " " + wallThickness + " -a " + algorithm;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeHeightmap(CommandContext<ServerCommandSource> ctx, int maxHeight, int[] coords) {
        String file = StringArgumentType.getString(ctx, "file");
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        String cmd = "heightmap " + file + " " + pattern + " " + maxHeight;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeLayers(CommandContext<ServerCommandSource> ctx, int[] coords) {
        String layers = StringArgumentType.getString(ctx, "layers");
        String cmd = "layers " + layers;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeGenerate(CommandContext<ServerCommandSource> ctx, int[] coords) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        String expression = StringArgumentType.getString(ctx, "expression");
        String cmd = "generate " + pattern + " " + expression;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeGenerateBiome(CommandContext<ServerCommandSource> ctx, int[] coords) {
        String biome = StringArgumentType.getString(ctx, "biome");
        String cmd = "generatebiome " + biome;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    // ========== New Gen Executors ==========

    private static int executeTree(CommandContext<ServerCommandSource> ctx, int[] coords, long salt) {
        String type = StringArgumentType.getString(ctx, "type");
        String cmd = "tree " + type;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
            if (salt != 0L) cmd += " " + salt;
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeOre(CommandContext<ServerCommandSource> ctx, int size, int count, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        String cmd = "ore " + block + " " + size + " " + count;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeNoise(CommandContext<ServerCommandSource> ctx, double scale, int[] coords) {
        String type = StringArgumentType.getString(ctx, "type");
        String cmd = String.format("noise %s %.2f", type, scale);
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeCaves(CommandContext<ServerCommandSource> ctx, double density, int[] coords) {
        String cmd = String.format("caves %.2f", density);
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    // ========== Mesh Deform Executor ==========

    /**
     * /bp gen deform <op> <radius> [strength] [falloff] [material]
     *
     * <p>Executes smooth, falloff-weighted terrain deformation at the player's
     * crosshair position (or explicit coordinates).  Uses {@link MeshDeformEngine}
     * for the per-column weight calculations.</p>
     */
    private static int executeDeform(
            CommandContext<ServerCommandSource> ctx,
            String opName, int radius, double strength,
            String falloffName, int[] coords, String material) {

        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        // Resolve centre
        net.minecraft.util.math.BlockPos centre;
        if (coords != null) {
            centre = new net.minecraft.util.math.BlockPos(coords[0], coords[1], coords[2]);
        } else {
            // Raytrace to find crosshair target
            net.minecraft.server.world.ServerWorld world = player.getServerWorld();
            net.minecraft.util.math.Vec3d eye  = player.getEyePos();
            net.minecraft.util.math.Vec3d look = player.getRotationVec(1.0f);
            net.minecraft.util.math.Vec3d end  = eye.add(look.multiply(16.0));
            net.minecraft.util.hit.BlockHitResult hit = world.raycast(
                new net.minecraft.world.RaycastContext(eye, end,
                    net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                    net.minecraft.world.RaycastContext.FluidHandling.NONE, player));
            centre = (hit != null && hit.getType() != net.minecraft.util.hit.HitResult.Type.MISS)
                ? hit.getBlockPos() : player.getBlockPos();
        }

        // Resolve op + falloff + material
        MeshDeformEngine.Op op;
        try { op = MeshDeformEngine.Op.valueOf(opName.toUpperCase()); }
        catch (IllegalArgumentException e) { op = MeshDeformEngine.Op.RAISE; }

        MeshDeformEngine.Falloff falloff;
        try { falloff = MeshDeformEngine.Falloff.valueOf(
                (falloffName != null ? falloffName : "cosine").toUpperCase()); }
        catch (IllegalArgumentException e) { falloff = MeshDeformEngine.Falloff.COSINE; }

        String mat = (material != null && !material.isBlank()) ? material : "grass_block";
        net.minecraft.server.world.ServerWorld world = player.getServerWorld();

        BlockPos3i centerBp = new BlockPos3i(
            centre.getX(), centre.getY(), centre.getZ());

        // Surface finder: returns top-most non-air Y in column (bx, bz)
        java.util.function.BiFunction<Integer, Integer, Integer> surfaceFinder = (bx, bz) -> {
            int topY = world.getTopY() - 1;
            for (int y = topY; y >= world.getBottomY(); y--) {
                net.minecraft.block.BlockState bs = world.getBlockState(
                    new net.minecraft.util.math.BlockPos(bx, y, bz));
                if (!bs.isAir()) return y;
            }
            return -1;
        };

        // World accessor
        java.util.function.BiFunction<BlockPos3i, String, String> accessor =
            (pos, ignored) -> {
                net.minecraft.block.BlockState bs = world.getBlockState(
                    new net.minecraft.util.math.BlockPos(pos.getX(), pos.getY(), pos.getZ()));
                return net.minecraft.registry.Registries.BLOCK.getId(bs.getBlock()).toString();
            };

        // Compute changes
        java.util.List<MeshDeformEngine.BlockChange> changes =
            MeshDeformEngine.compute(
                surfaceFinder, accessor, centerBp,
                radius, strength, op, falloff, mat,
                centre.getY() /* targetY for flatten */);

        // Fast mode flag
        boolean fastMode = UtilCommands
            .isFastMode(player.getUuidAsString());
        int notifyFlags = fastMode
            ? (net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE)
            : (net.minecraft.block.Block.NOTIFY_ALL);

        // Apply changes
        int applied = 0;
        for (MeshDeformEngine.BlockChange c : changes) {
            BlockPos3i p = c.pos();
            net.minecraft.util.math.BlockPos mcPos =
                new net.minecraft.util.math.BlockPos(p.getX(), p.getY(), p.getZ());
            if (!world.isInBuildLimit(mcPos)) continue;
            try {
                String id = c.blockId().contains(":") ? c.blockId() : "minecraft:" + c.blockId();
                net.minecraft.util.Identifier ident = net.minecraft.util.Identifier.of(id);
                net.minecraft.block.Block block =
                    net.minecraft.registry.Registries.BLOCK.getOrEmpty(ident).orElse(null);
                if (block == null) continue;
                world.setBlockState(mcPos, block.getDefaultState(), notifyFlags);
                applied++;
            } catch (Exception ignored) {}
        }

        final int a = applied;
        final String opStr = opName;
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r메시 변형 §e" + opStr + "§r: §b" + a + "§r 블록 변경\n"
            + "  §7반경 §e" + radius + "§r 강도 §e" + strength + "§r 감쇠 §e" + falloffName), false);
        return a > 0 ? 1 : 0;
    }
}


