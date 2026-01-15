package dev.buildpali.terrain.platform.fabric.v1_21_1;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.terrain.logic.BuildPaliTerrainExtension;
import dev.buildpali.terrain.logic.brush.TerrainBrush;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import dev.buildpali.api.platform.PermissionUtil;
import net.minecraft.server.world.ServerWorld;
import dev.buildpali.terrain.logic.noise.NoiseGenerator;
import dev.buildpali.terrain.logic.noise.PerlinNoise;
import dev.buildpali.terrain.logic.noise.SimplexNoise;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.Blocks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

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
                    // /bp terrain generate <type> [radius] [seed]
                    .then(CommandManager.literal("generate")
                        .then(CommandManager.argument("type", StringArgumentType.word())
                            .suggests((ctx, builder) -> {
                                builder.suggest("perlin");
                                builder.suggest("simplex");
                                builder.suggest("flat");
                                return builder.buildFuture();
                            })
                            .executes(ctx -> executeGenerate(ctx, 32, System.currentTimeMillis()))
                            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 128))
                                .executes(ctx -> executeGenerate(ctx,
                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                    System.currentTimeMillis()))
                            )
                        )
                    )
                    // /bp terrain apply - 현재 브러시 적용
                    .then(CommandManager.literal("apply")
                        .executes(TerrainCommands::executeApply)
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
                source.sendFeedback(() -> Text.literal(
                    "§c[BuildPali Terrain] Unknown brush type: " + type
                ), false);
                return 0;
            }

            // 브러시 설정 저장
            playerBrushes.put(player.getUuid(), new BrushSettings(type, radius, intensity));

            source.sendFeedback(() -> Text.literal(
                "§a[BuildPali Terrain] Brush set: " + type +
                " (radius=" + radius + ", intensity=" + String.format("%.2f", intensity) + ")"
            ), false);
            source.sendFeedback(() -> Text.literal(
                "§7Use '/bp terrain apply' to apply the brush at your position."
            ), false);
            return 1;

        } catch (Exception e) {
            source.sendFeedback(() -> Text.literal(
                "§c[BuildPali Terrain] Error: " + e.getMessage()
            ), false);
            return 0;
        }
    }

    private static int executeApply(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            ServerWorld world = source.getWorld();

            BrushSettings settings = playerBrushes.get(player.getUuid());
            if (settings == null) {
                source.sendFeedback(() -> Text.literal(
                    "§c[BuildPali Terrain] No brush selected! Use '/bp terrain brush <type>' first."
                ), false);
                return 0;
            }

            TerrainBrush brush = getExtension().getBrush(settings.type);
            if (brush == null) {
                source.sendFeedback(() -> Text.literal(
                    "§c[BuildPali Terrain] Brush not found: " + settings.type
                ), false);
                return 0;
            }

            // 플레이어 발 아래 위치
            BlockPos playerPos = player.getBlockPos();
            BlockPos3i center = BlockPos3i.of(playerPos.getX(), playerPos.getY() - 1, playerPos.getZ());

            // 높이 제공자 (월드에서 최상단 블록 찾기)
            TerrainBrush.HeightProvider heightProvider = (x, z) -> {
                for (int y = world.getTopY(); y >= world.getBottomY(); y--) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!world.getBlockState(pos).isAir()) {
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
            for (TerrainBrush.TerrainChange change : changes) {
                BlockPos pos = new BlockPos(
                    change.getPosition().getX(),
                    change.getPosition().getY(),
                    change.getPosition().getZ()
                );

                switch (change.getType()) {
                    case PLACE:
                    case REPLACE:
                        net.minecraft.block.BlockState state = parseBlockState(change.getBlockId());
                        world.setBlockState(pos, state);
                        break;
                    case REMOVE:
                        world.setBlockState(pos, Blocks.AIR.getDefaultState());
                        break;
                }
                count++;
            }

            final int finalCount = count;
            source.sendFeedback(() -> Text.literal(
                "§a[BuildPali Terrain] Applied " + settings.type + " brush: " + finalCount + " blocks changed"
            ), false);
            return 1;

        } catch (Exception e) {
            source.sendFeedback(() -> Text.literal(
                "§c[BuildPali Terrain] Error: " + e.getMessage()
            ), false);
            return 0;
        }
    }

    private static int executeGenerate(CommandContext<ServerCommandSource> context, int radius, long seed) {
        String type = StringArgumentType.getString(context, "type");
        ServerCommandSource source = context.getSource();

        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            ServerWorld world = source.getWorld();
            BlockPos playerPos = player.getBlockPos();

            NoiseGenerator noise;
            switch (type.toLowerCase()) {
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
                    source.sendFeedback(() -> Text.literal(
                        "§c[BuildPali Terrain] Unknown generator: " + type
                    ), false);
                    return 0;
            }

            int baseY = playerPos.getY();
            int blocksPlaced = 0;

            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > radius * radius) continue;

                    int x = playerPos.getX() + dx;
                    int z = playerPos.getZ() + dz;

                    int height;
                    if (noise == null) {
                        height = baseY;
                    } else {
                        double value = noise.fbm2D(x * 0.02, z * 0.02, 4, 0.5, 2.0);
                        height = baseY + (int)(value * 10);
                    }

                    // 기둥 생성
                    for (int y = baseY - 5; y <= height; y++) {
                        BlockPos pos = new BlockPos(x, y, z);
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
            source.sendFeedback(() -> Text.literal(
                "§a[BuildPali Terrain] Generated " + type + " terrain: " + finalBlocks + " blocks"
            ), false);
            return 1;

        } catch (Exception e) {
            source.sendFeedback(() -> Text.literal(
                "§c[BuildPali Terrain] Error: " + e.getMessage()
            ), false);
            return 0;
        }
    }

    private static net.minecraft.block.BlockState parseBlockState(String blockId) {
        return switch (blockId) {
            case "minecraft:grass_block" -> Blocks.GRASS_BLOCK.getDefaultState();
            case "minecraft:dirt" -> Blocks.DIRT.getDefaultState();
            case "minecraft:stone" -> Blocks.STONE.getDefaultState();
            case "minecraft:air" -> Blocks.AIR.getDefaultState();
            default -> Blocks.DIRT.getDefaultState();
        };
    }

    /**
     * 플레이어별 브러시 설정
     */
    private static class BrushSettings {
        final String type;
        final int radius;
        final double intensity;

        BrushSettings(String type, int radius, double intensity) {
            this.type = type;
            this.radius = radius;
            this.intensity = intensity;
        }
    }

    // permission check delegated to shared PermissionUtil
}
