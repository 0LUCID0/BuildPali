package dev.buildpali.terrain.platform.fabric.v1_21_1;


import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.api.shape.BlockSampling;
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
import dev.buildpali.api.terrain.brush.TerrainBrush;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import dev.buildpali.api.platform.PermissionUtil;
import net.minecraft.server.world.ServerWorld;
import dev.buildpali.api.terrain.noise.NoiseGenerator;
import dev.buildpali.api.terrain.noise.PerlinNoise;
import dev.buildpali.api.terrain.noise.SimplexNoise;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.Blocks;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;

/**
 * Registers /bp generate terrain, the terrain module's local terrain generation from noise around a point; the
 * category is core's (COMMAND_STRUCTURE_DESIGN 2.7), so its permission node is buildpali.generate.
 */
public class TerrainCommands {

    // 플레이어별 브러시 설정

    private static final Map<String, CommandOptions.Kind> AT_OPT =
        Collections.singletonMap("at", CommandOptions.Kind.WHOLE);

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

    /** Registers the command when the server builds its command tree. */
    public static void register() {
        CommandRegistrationCallback.EVENT.register(TerrainCommands::registerTerrainCommands);
    }

    public static void registerTerrainCommands(CommandDispatcher<ServerCommandSource> dispatcher, Object registryAccess, Object environment) {
        // merged into core's /bp generate; the gate is repeated because whichever registers first keeps its own
        dispatcher.register(
            CommandManager.literal("bp")
                .then(CommandManager.literal("generate")
                    .requires(source -> PermissionUtil.hasPermission(source, "buildpali.generate", 2))
                    // /bp generate terrain <type> [radius] [seed] [at=x,y,z]
                    .then(CommandManager.literal("terrain")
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
                )
        );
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
                    source.sendFeedback(() -> LocalizationService.translated("terrain.generate.unknown", type), false);
                    return 0;
            }

            int baseY = centerPos.getY();
            int blocksPlaced = 0;
            BlockPos.Mutable pos = new BlockPos.Mutable();

            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > BlockSampling.reachSquared(radius)) continue;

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
            source.sendFeedback(() -> LocalizationService.translated("terrain.generate.done", type, finalBlocks), false);
            return 1;

        } catch (OptionException e) {
            source.sendFeedback(() -> LocalizationService.translated("terrain.bad_option", e.getMessage()), false);
            return 0;
        } catch (Exception e) {
            source.sendFeedback(() -> LocalizationService.translated("terrain.error", e.getMessage()), false);
            return 0;
        }
    }


    // permission check delegated to shared PermissionUtil
}
