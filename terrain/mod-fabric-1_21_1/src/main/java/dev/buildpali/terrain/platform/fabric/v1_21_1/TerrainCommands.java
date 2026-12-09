package dev.buildpali.terrain.platform.fabric.v1_21_1;
import net.minecraft.block.BlockState;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.FlagDictionary;
import dev.buildpali.core.logic.command.syntax.OptionException;
import dev.buildpali.core.logic.command.syntax.PosOption;
import dev.buildpali.terrain.logic.BuildPaliTerrainExtension;
import dev.buildpali.api.terrain.brush.TerrainBrush;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import dev.buildpali.api.platform.PermissionUtil;
import net.minecraft.server.world.ServerWorld;
import dev.buildpali.api.terrain.noise.NoiseGenerator;
import dev.buildpali.api.terrain.noise.PerlinNoise;
import dev.buildpali.api.terrain.noise.SimplexNoise;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Identifier;
import net.minecraft.block.Blocks;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.registry.Registries;

/**
 * Terrain 관련 명령어 구현.
 *
 * <h2>명령어 목록</h2>
 * <ul>
 *   <li>/bp terrain brush [type] [radius] [intensity] - 지형 브러시 설정</li>
 *   <li>/bp terrain generate [type] [radius] - 노이즈 기반 지형 생성</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class TerrainCommands {

    // 플레이어별 브러시 설정
    private static final Map<UUID, BrushSettings> playerBrushes = new HashMap<>();

    private static final Map<String, CommandOptions.Kind> AT_OPT =
        Collections.singletonMap("at", CommandOptions.Kind.VALUE);

    private static final SuggestionProvider<ServerCommandSource> AT_SUGGESTIONS = (ctx, builder) -> {
        builder.suggest("at=");
        builder.suggest("at=pos1");
        builder.suggest("at=pos2");
        ServerPlayerEntity p = ctx.getSource() == null ? null : ctx.getSource().getPlayer();
        if (p != null) {
            builder.suggest("at=" + p.getBlockX() + "," + p.getBlockY() + "," + p.getBlockZ());
        }
        return builder.buildFuture();
    };

    // Extension 인스턴스 (lazy init)
    private static BuildPaliTerrainExtension extension;

    /**
     * 명령어 등록
     */
    public static void register() {
        CommandRegistrationCallback.EVENT.register(TerrainCommands::registerTerrainCommands);
    }

    private static BuildPaliTerrainExtension getExtension() {
        if (extension == null) {
            extension = new BuildPaliTerrainExtension();
            extension.onEnable(null); // CoreServices는 null (독립 실행 가능)
        }
        return extension;
    }

    public static void registerTerrainCommands(CommandDispatcher<ServerCommandSource> dispatcher, Object registryAccess, Object environment) {
        dispatcher.register(
            CommandManager.literal("bp")
                .then(CommandManager.literal("terrain")
                    .requires(source -> PermissionUtil.hasPermission(source, "buildpali.terrain", 2))
                    .executes(ctx -> {
                        try {
                            Class<?> helpCommands = Class.forName(
                                    "dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands");
                            Object result = helpCommands
                                    .getMethod("showCategoryPage", ServerCommandSource.class, String.class)
                                    .invoke(null, ctx.getSource(), "terrain");
                            return result instanceof Integer ? (Integer) result : 1;
                        } catch (Throwable ignored) {
                            return 1;
                        }
                    })
                     // /bp terrain brush <type> [radius] [intensity]
                    .then(CommandManager.literal("brush")
                        .then(CommandManager.argument("type", StringArgumentType.word())
                            .suggests((ctx, builder) -> {
                                builder.suggest("smooth");
                                builder.suggest("erode");
                                builder.suggest("raise");
                                builder.suggest("lower");
                                return builder.buildFuture();
                            })
                            .executes(ctx -> executeBrush(ctx, 5, 0.5))
                            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 50))
                                .executes(ctx -> executeBrush(ctx,
                                    IntegerArgumentType.getInteger(ctx, "radius"), 0.5))
                                .then(CommandManager.argument("intensity", DoubleArgumentType.doubleArg(0.0, 1.0))
                                    .executes(ctx -> executeBrush(ctx,
                                        IntegerArgumentType.getInteger(ctx, "radius"),
                                        DoubleArgumentType.getDouble(ctx, "intensity")))
                                )
                            )
                        )
                    )
                    // /bp terrain generate <type> [radius] [seed] [at=x,y,z]
                    .then(CommandManager.literal("generate")
                        .then(CommandManager.argument("type", StringArgumentType.word())
                            .suggests((ctx, builder) -> {
                                builder.suggest("perlin");
                                builder.suggest("simplex");
                                builder.suggest("flat");
                                return builder.buildFuture();
                            })
                            .executes(ctx -> executeGenerate(ctx, 32, System.currentTimeMillis(), false))
                            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 128))
                                .executes(ctx -> executeGenerate(ctx,
                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                    System.currentTimeMillis(), false))
                                .then(CommandManager.argument("seed", LongArgumentType.longArg())
                                    .executes(ctx -> executeGenerate(ctx,
                                        IntegerArgumentType.getInteger(ctx, "radius"),
                                        LongArgumentType.getLong(ctx, "seed"), false))
                                    .then(CommandManager.argument("opts", StringArgumentType.greedyString())
                                        .suggests(AT_SUGGESTIONS)
                                        .executes(ctx -> executeGenerate(ctx,
                                            IntegerArgumentType.getInteger(ctx, "radius"),
                                            LongArgumentType.getLong(ctx, "seed"), true)))
                                )
                                .then(CommandManager.argument("opts", StringArgumentType.greedyString())
                                    .suggests(AT_SUGGESTIONS)
                                    .executes(ctx -> executeGenerate(ctx,
                                        IntegerArgumentType.getInteger(ctx, "radius"),
                                        System.currentTimeMillis(), true)))
                            )
                            .then(CommandManager.argument("opts", StringArgumentType.greedyString())
                                .suggests(AT_SUGGESTIONS)
                                .executes(ctx -> executeGenerate(ctx, 32, System.currentTimeMillis(), true)))
                        )
                    )
                    // /bp terrain apply [at=x,y,z] - 현재 브러시 적용
                    .then(CommandManager.literal("apply")
                        .executes(ctx -> executeApply(ctx, false))
                        .then(CommandManager.argument("opts", StringArgumentType.greedyString())
                            .suggests(AT_SUGGESTIONS)
                            .executes(ctx -> executeApply(ctx, true)))
                    )
                )
        );
    }

    private static int executeBrush(CommandContext<ServerCommandSource> context, int radius, double intensity) {
        String type = StringArgumentType.getString(context, "type");
        ServerCommandSource source = context.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();

            TerrainBrush brush = getExtension().getBrush(type);
            if (brush == null) {
                source.sendFeedback(() -> Text.translatable("terrain.brush.unknown_type", type), false);
                return 0;
            }

            // 브러시 설정 저장
            playerBrushes.put(player.getUuid(), new BrushSettings(type, radius, intensity));

            source.sendFeedback(() -> Text.translatable("terrain.brush.set",
                type, radius, String.format("%.2f", intensity)), false);
            source.sendFeedback(() -> Text.translatable("terrain.brush.hint_apply"), false);
            return 1;

        } catch (Exception e) {
            source.sendFeedback(() -> Text.translatable("terrain.error", e.getMessage()), false);
            return 0;
        }
    }

    private static BlockPos resolvePos(CommandContext<ServerCommandSource> ctx, BlockPos fallback, boolean hasOpts)
            throws OptionException {
        if (!hasOpts) {
            return fallback;
        }
        CommandOptions parsed = CommandOptions.parse(
            StringArgumentType.getString(ctx, "opts"), AT_OPT, new FlagDictionary(), null);
        if (parsed.has("at")) {
            BlockPos3i p = PosOption.parsePos(parsed.value("at", ""), ctx.getSource().getPlayer() == null ? null : ctx.getSource().getPlayer().getUuidAsString());
            return new BlockPos(p.getX(), p.getY(), p.getZ());
        }
        return fallback;
    }

    private static int executeApply(CommandContext<ServerCommandSource> context, boolean hasOpts) {
        ServerCommandSource source = context.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            ServerWorld world = source.getWorld();

            BrushSettings settings = playerBrushes.get(player.getUuid());
            if (settings == null) {
                source.sendFeedback(() -> Text.translatable("terrain.apply.no_brush"), false);
                return 0;
            }

            TerrainBrush brush = getExtension().getBrush(settings.type);
            if (brush == null) {
                source.sendFeedback(() -> Text.translatable("terrain.apply.brush_not_found", settings.type), false);
                return 0;
            }

            // 플레이어 발 아래 위치 (또는 at=x,y,z)
            BlockPos playerPos = player.getBlockPos();
            BlockPos targetPos = resolvePos(
                context, new BlockPos(playerPos.getX(), playerPos.getY() - 1, playerPos.getZ()), hasOpts);
            BlockPos3i center = BlockPos3i.of(targetPos.getX(), targetPos.getY(), targetPos.getZ());

            // 높이 제공자 (월드에서 최상단 블록 찾기) - BlockPos.Mutable로 할당 제거
            BlockPos.Mutable scanPos = new BlockPos.Mutable();
            TerrainBrush.HeightProvider heightProvider = (x, z) -> {
                for (int y = world.getTopY(); y >= world.getBottomY(); y--) {
                    scanPos.set(x, y, z);
                    if (!world.getBlockState(scanPos).isAir()) {
                        return y;
                    }
                }
                return -1;
            };

            // 브러시 적용
            Iterable<TerrainBrush.TerrainChange> changes = brush.apply(
                center, settings.radius, settings.intensity, heightProvider
            );

            int count = 0;
            BlockPos.Mutable changePos = new BlockPos.Mutable();
            for (TerrainBrush.TerrainChange change : changes) {
                changePos.set(
                    change.getPosition().getX(),
                    change.getPosition().getY(),
                    change.getPosition().getZ()
                );

                switch (change.getType()) {
                    case PLACE:
                    case REPLACE:
                        BlockState state = parseBlockState(change.getBlockId());
                        world.setBlockState(changePos, state);
                        break;
                    case REMOVE:
                        world.setBlockState(changePos, Blocks.AIR.getDefaultState());
                        break;
                }
                count++;
            }

            final int finalCount = count;
            source.sendFeedback(() -> Text.translatable("terrain.apply.done", settings.type, finalCount), false);
            return 1;

        } catch (OptionException e) {
            source.sendFeedback(() -> Text.translatable("terrain.bad_option", e.getMessage()), false);
            return 0;
        } catch (Exception e) {
            source.sendFeedback(() -> Text.translatable("terrain.error", e.getMessage()), false);
            return 0;
        }
    }

    private static int executeGenerate(CommandContext<ServerCommandSource> context, int radius, long seed, boolean hasOpts) {
        String type = StringArgumentType.getString(context, "type");
        ServerCommandSource source = context.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            ServerWorld world = source.getWorld();
            BlockPos centerPos = resolvePos(context, player.getBlockPos(), hasOpts);

            NoiseGenerator noise;
            switch (type.toLowerCase(Locale.ROOT)) {
                case "perlin":
                    noise = new PerlinNoise(seed);
                    break;
                case "simplex":
                    noise = new SimplexNoise(seed);
                    break;
                case "flat":
                    noise = null; // 평평한 지형
                    break;
                default:
                    source.sendFeedback(() -> Text.translatable("terrain.generate.unknown", type), false);
                    return 0;
            }

            int baseY = centerPos.getY();
            int blocksPlaced = 0;
            BlockPos.Mutable pos = new BlockPos.Mutable();

            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > radius * radius) continue;

                    int x = centerPos.getX() + dx;
                    int z = centerPos.getZ() + dz;

                    int height;
                    if (noise == null) {
                        height = baseY;
                    } else {
                        double value = noise.fbm2D(x * 0.02, z * 0.02, 4, 0.5, 2.0);
                        height = baseY + (int)(value * 10);
                    }

                    // 기둥 생성
                    for (int y = baseY - 5; y <= height; y++) {
                        pos.set(x, y, z);
                        if (y == height) {
                            world.setBlockState(pos, Blocks.GRASS_BLOCK.getDefaultState());
                        } else if (y > height - 3) {
                            world.setBlockState(pos, Blocks.DIRT.getDefaultState());
                        } else {
                            world.setBlockState(pos, Blocks.STONE.getDefaultState());
                        }
                        blocksPlaced++;
                    }
                }
            }

            final int finalBlocks = blocksPlaced;
            source.sendFeedback(() -> Text.translatable("terrain.generate.done", type, finalBlocks), false);
            return 1;

        } catch (OptionException e) {
            source.sendFeedback(() -> Text.translatable("terrain.bad_option", e.getMessage()), false);
            return 0;
        } catch (Exception e) {
            source.sendFeedback(() -> Text.translatable("terrain.error", e.getMessage()), false);
            return 0;
        }
    }

    private static BlockState parseBlockState(String blockId) {
        if (blockId == null || blockId.trim().isEmpty()) {
            return Blocks.DIRT.getDefaultState();
        }
        String idStr = blockId.trim();
        Identifier id = Identifier.tryParse(idStr.contains(":") ? idStr : "minecraft:" + idStr);
        if (id != null && Registries.BLOCK.containsId(id)) {
            return Registries.BLOCK.get(id).getDefaultState();
        }
        return Blocks.DIRT.getDefaultState();
    }

    /**
         * 플레이어별 브러시 설정
         */
        private record BrushSettings(String type, int radius, double intensity) {
    }

    // permission check delegated to shared PermissionUtil
}
