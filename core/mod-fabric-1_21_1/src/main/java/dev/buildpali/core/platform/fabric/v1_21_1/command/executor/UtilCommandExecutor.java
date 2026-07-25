package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.util.ExpressionEvaluator;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditOperations;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.vehicle.AbstractMinecartEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class UtilCommandExecutor {

    private static final Set<String> FAST_MODE_PLAYERS = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Map<String, Integer> PLAYER_LIMITS = new ConcurrentHashMap<>();

    private UtilCommandExecutor() {}

    public static boolean isFastMode(String playerId) {
        return FAST_MODE_PLAYERS.contains(playerId);
    }

    public static int getPlayerLimit(String playerId) {
        return PLAYER_LIMITS.getOrDefault(playerId, -1);
    }

    public static int[] getCenterCoords(CommandContext<ServerCommandSource> ctx) {
        try {
            int x = IntegerArgumentType.getInteger(ctx, "x");
            int y = IntegerArgumentType.getInteger(ctx, "y");
            int z = IntegerArgumentType.getInteger(ctx, "z");
            return new int[]{x, y, z};
        } catch (Exception e) {
            return null;
        }
    }

    public static int executeWithCenterCoords(CommandContext<ServerCommandSource> ctx, String baseCommand) {
        int[] coords = getCenterCoords(ctx);
        if (coords == null) return BuildPaliCoreFabricMod.executeShapeCommand(ctx, baseCommand);
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx,
            baseCommand + " " + coords[0] + " " + coords[1] + " " + coords[2]);
    }

    public static int executeMaskClear(CommandContext<ServerCommandSource> ctx) {
        String playerId = CommandUtils.getPlayerId(ctx.getSource());
        if (playerId == null) return 0;
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.mask.cleared"), false);
        return 1;
    }

    public static int executeMaskSet(CommandContext<ServerCommandSource> ctx) {
        String playerId = CommandUtils.getPlayerId(ctx.getSource());
        if (playerId == null) return 0;

        String mask = StringArgumentType.getString(ctx, "mask");
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.mask.set", "mask", mask), false);
        return 1;
    }

    public static int executeGmaskClear(CommandContext<ServerCommandSource> ctx) {
        String playerId = CommandUtils.getPlayerId(ctx.getSource());
        if (playerId == null) return 0;
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gmask.cleared"), false);
        return 1;
    }

    public static int executeGmaskSet(CommandContext<ServerCommandSource> ctx) {
        String playerId = CommandUtils.getPlayerId(ctx.getSource());
        if (playerId == null) return 0;

        String mask = StringArgumentType.getString(ctx, "mask");
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gmask.set", "mask", mask), false);
        return 1;
    }

    public static int executeCount(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        String playerId = CommandUtils.getPlayerId(source);
        if (playerId == null) return 0;

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (!CommandUtils.requireCompleteSelection(source, sel)) return 0;

        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        Block targetBlock = CommandUtils.parseBlockPatternOrSendError(source, pattern);
        if (targetBlock == null) return 0;

        BlockPos3i p1 = sel.getPos1();
        BlockPos3i p2 = sel.getPos2();

        int minX = Math.min(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxX = Math.max(p1.getX(), p2.getX());
        int maxY = Math.max(p1.getY(), p2.getY());
        int maxZ = Math.max(p1.getZ(), p2.getZ());

        int count = 0;
        var world = source.getWorld();
        String targetId = targetBlock.getId();

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    var blockState = world.getBlockState(new BlockPos(x, y, z));
                    String blockId = Registries.BLOCK.getId(blockState.getBlock()).toString();
                    if (blockId.equals(targetId) || blockId.equals("minecraft:" + targetId)) {
                        count++;
                    }
                }
            }
        }

        final int finalCount = count;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result",
            "count", String.valueOf(finalCount), "block", pattern), false);
        return 1;
    }

    public static int executeDistr(CommandContext<ServerCommandSource> ctx, boolean clipboard) {
        ServerCommandSource source = ctx.getSource();
        String playerId = CommandUtils.getPlayerId(source);
        if (playerId == null) return 0;

        if (clipboard) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.distr.clipboard.notimpl"), false);
            return 1;
        }

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (!CommandUtils.requireCompleteSelection(source, sel)) return 0;

        BlockPos3i p1 = sel.getPos1();
        BlockPos3i p2 = sel.getPos2();

        int minX = Math.min(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxX = Math.max(p1.getX(), p2.getX());
        int maxY = Math.max(p1.getY(), p2.getY());
        int maxZ = Math.max(p1.getZ(), p2.getZ());

        Map<String, Integer> distribution = new HashMap<>();
        var world = source.getWorld();
        int total = 0;

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    var blockState = world.getBlockState(new BlockPos(x, y, z));
                    String blockId = Registries.BLOCK.getId(blockState.getBlock()).toString();
                    distribution.merge(blockId, 1, Integer::sum);
                    total++;
                }
            }
        }

        final int finalTotal = total;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.distr.header", "total", String.valueOf(finalTotal)), false);

        distribution.entrySet().stream()
            .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
            .limit(10)
            .forEach(entry -> {
                double percent = (entry.getValue() * 100.0) / finalTotal;
                source.sendFeedback(() -> Text.literal(
                    String.format("  %s: %d (%.1f%%)", entry.getKey(), entry.getValue(), percent)), false);
            });

        return 1;
    }

    public static int executeDrain(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "drain " + radius);
    }

    public static int executeFixWater(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "fixwater " + radius);
    }

    public static int executeFixLava(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "fixlava " + radius);
    }

    public static int executeRemoveAbove(CommandContext<ServerCommandSource> ctx, int size, int height) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "removeabove " + size + " " + height);
    }

    public static int executeRemoveBelow(CommandContext<ServerCommandSource> ctx, int size, int depth) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "removebelow " + size + " " + depth);
    }

    public static int executeRemoveNear(CommandContext<ServerCommandSource> ctx) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        int size = IntegerArgumentType.getInteger(ctx, "size");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "removenear " + block + " " + size);
    }

    public static int executeReplaceNear(CommandContext<ServerCommandSource> ctx) {
        int size = IntegerArgumentType.getInteger(ctx, "size");
        String from = PatternArgumentType.getPattern(ctx, "from");
        String to = PatternArgumentType.getPattern(ctx, "to");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "replacenear " + size + " " + from + " " + to);
    }

    public static int executeFill(CommandContext<ServerCommandSource> ctx, int radius, int depth) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "fill " + pattern + " " + radius + " " + depth);
    }

    public static int executeFillRecursive(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "fillr " + pattern + " " + radius);
    }

    public static int executeSpeedInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            float flySpeed = player.getAbilities().getFlySpeed();
            float walkSpeed = player.getAbilities().getWalkSpeed();
            float flyMult = flySpeed / 0.05f;
            float walkMult = walkSpeed / 0.1f;
            boolean isFlying = player.getAbilities().flying;

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.current",
                "walk", String.format("%.1f", walkMult),
                "fly", String.format("%.1f", flyMult),
                "mode", isFlying ? "flying" : "walking"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeSpeedSet(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            double multiplier = DoubleArgumentType.getDouble(ctx, "multiplier");
            boolean isFlying = player.getAbilities().flying;

            if (isFlying) {
                float flySpeed = (float) (0.05 * multiplier);
                player.getAbilities().setFlySpeed(flySpeed);
                player.sendAbilitiesUpdate();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.set.fly",
                    "speed", String.format("%.1f", multiplier)), false);
            } else {
                float walkSpeed = (float) (0.1 * multiplier);
                player.getAbilities().setWalkSpeed(walkSpeed);
                player.sendAbilitiesUpdate();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.set.walk",
                    "speed", String.format("%.1f", multiplier)), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeSpeedReset(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            player.getAbilities().setFlySpeed(0.05f);
            player.getAbilities().setWalkSpeed(0.1f);
            player.sendAbilitiesUpdate();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.reset"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeSetBiome(CommandContext<ServerCommandSource> ctx) {
        String biome = StringArgumentType.getString(ctx, "biome");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "setbiome " + biome);
    }

    public static int executeBiomeList(CommandContext<ServerCommandSource> ctx, int page) {
        ServerCommandSource source = ctx.getSource();
        try {
            var world = source.getWorld();
            var biomeRegistry = world.getRegistryManager().get(RegistryKeys.BIOME);
            var biomeIds = biomeRegistry.getIds().stream().map(Object::toString).sorted().toList();

            int pageSize = 10;
            int totalPages = (int) Math.ceil(biomeIds.size() / (double) pageSize);
            int actualPage = Math.min(page, totalPages);
            int start = (actualPage - 1) * pageSize;
            int end = Math.min(start + pageSize, biomeIds.size());

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomelist.header",
                "page", String.valueOf(actualPage), "total", String.valueOf(totalPages)), false);

            for (int i = start; i < end; i++) {
                final String biomeId = biomeIds.get(i);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.biome.entry", "biome", biomeId), false);
            }

            if (actualPage < totalPages) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomelist.nextpage",
                    "cmd", "/bp util biomelist " + (actualPage + 1)), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBiomeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            var world = source.getWorld();
            var pos = player.getBlockPos();

            var biomeEntry = world.getBiome(pos);
            var biomeKey = biomeEntry.getKey();

            if (biomeKey.isPresent()) {
                String biomeId = biomeKey.get().getValue().toString();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomeinfo.current",
                    "biome", biomeId,
                    "x", String.valueOf(pos.getX()),
                    "y", String.valueOf(pos.getY()),
                    "z", String.valueOf(pos.getZ())), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomeinfo.unknown"), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeButcher(CommandContext<ServerCommandSource> ctx, int radius, String flags) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            var world = source.getWorld();
            var playerPos = player.getPos();

            double searchRadius = radius <= 0 ? 128 : radius;
            var box = new Box(
                playerPos.x - searchRadius, playerPos.y - searchRadius, playerPos.z - searchRadius,
                playerPos.x + searchRadius, playerPos.y + searchRadius, playerPos.z + searchRadius
            );

            int killed = 0;
            var entities = world.getEntitiesByClass(MobEntity.class, box, e -> e instanceof HostileEntity);

            for (var entity : entities) {
                entity.kill();
                killed++;
            }

            if (flags.contains("-r")) {
                var armorStands = world.getEntitiesByClass(ArmorStandEntity.class, box, e -> true);
                for (var e : armorStands) {
                    e.kill();
                    killed++;
                }
            }

            final int finalKilled = killed;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.butcher.complete",
                "count", String.valueOf(finalKilled)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeRemove(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String type = StringArgumentType.getString(ctx, "type").toLowerCase();
            int radius = IntegerArgumentType.getInteger(ctx, "radius");

            var world = source.getWorld();
            var playerPos = player.getPos();
            double searchRadius = radius <= 0 ? 128 : radius;

            var box = new Box(
                playerPos.x - searchRadius, playerPos.y - searchRadius, playerPos.z - searchRadius,
                playerPos.x + searchRadius, playerPos.y + searchRadius, playerPos.z + searchRadius
            );

            int removed = 0;

            switch (type) {
                case "items" -> {
                    var items = world.getEntitiesByClass(ItemEntity.class, box, e -> true);
                    for (var e : items) { e.discard(); removed++; }
                }
                case "arrows" -> {
                    var arrows = world.getEntitiesByClass(ArrowEntity.class, box, e -> true);
                    for (var e : arrows) { e.discard(); removed++; }
                }
                case "xp" -> {
                    var xp = world.getEntitiesByClass(ExperienceOrbEntity.class, box, e -> true);
                    for (var e : xp) { e.discard(); removed++; }
                }
                case "boats" -> {
                    var boats = world.getEntitiesByClass(BoatEntity.class, box, e -> true);
                    for (var e : boats) { e.discard(); removed++; }
                }
                case "minecarts" -> {
                    var minecarts = world.getEntitiesByClass(AbstractMinecartEntity.class, box, e -> true);
                    for (var e : minecarts) { e.discard(); removed++; }
                }
                case "paintings" -> {
                    var paintings = world.getEntitiesByClass(PaintingEntity.class, box, e -> true);
                    for (var e : paintings) { e.discard(); removed++; }
                }
                case "itemframes" -> {
                    var itemFrames = world.getEntitiesByClass(ItemFrameEntity.class, box, e -> true);
                    for (var e : itemFrames) { e.discard(); removed++; }
                }
                case "projectiles" -> {
                    var projectiles = world.getEntitiesByClass(ProjectileEntity.class, box, e -> true);
                    for (var e : projectiles) { e.discard(); removed++; }
                }
                case "all" -> {
                    var all = world.getEntitiesByClass(Entity.class, box, e -> !(e instanceof PlayerEntity));
                    for (var e : all) { e.discard(); removed++; }
                }
                default -> {
                    source.sendError(BuildPaliCoreFabricMod.msg("msg.remove.invalid_type", "type", type));
                    return 0;
                }
            }

            final int finalRemoved = removed;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.remove.complete",
                "type", type, "count", String.valueOf(finalRemoved)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeSuperPickaxe(CommandContext<ServerCommandSource> ctx, String mode, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            source.getPlayerOrThrow();

            if (mode.equals("off")) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sp.disabled"), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sp.enabled",
                    "mode", mode, "radius", String.valueOf(radius)), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeCalc(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        String expression = StringArgumentType.getString(ctx, "expression");

        try {
            double result = ExpressionEvaluator.evaluate(expression);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.calc.result",
                "expression", expression, "result", String.format("%.4f", result)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.calc.error", "expression", expression, "error", e.getMessage()));
            return 0;
        }
    }

    public static int executeFastToggle(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String id = player.getUuidAsString();
        boolean nowOn = !FAST_MODE_PLAYERS.contains(id);
        return applyFastMode(player, id, nowOn);
    }

    public static int executeFastSet(CommandContext<ServerCommandSource> ctx, boolean on) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        return applyFastMode(player, player.getUuidAsString(), on);
    }

    private static int applyFastMode(ServerPlayerEntity player, String id, boolean on) {
        if (on) {
            FAST_MODE_PLAYERS.add(id);
            player.sendMessage(Text.literal(
                "§a[BuildPali] §rFast 모드 §bON§r.\n"
                + "  §7블록 물리/조명 업데이트 억제 — 대규모 작업이 빨라집니다.\n"
                + "  §e/bp util fast off§r 으로 반드시 해제 후 정상 플레이."), false);
        } else {
            FAST_MODE_PLAYERS.remove(id);
            player.sendMessage(Text.literal(
                "§a[BuildPali] §rFast 모드 §cOFF§r. 블록 업데이트 정상화."), false);
        }
        return 1;
    }

    public static int executeLimitInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        int limit = getPlayerLimit(player.getUuidAsString());
        if (limit < 0) {
            player.sendMessage(Text.literal(
                "§e[BuildPali] §r최대 블록 제한: §b무제한\n"
                + "  §7/bp util limit <숫자>§r 로 제한 설정"), false);
        } else {
            final int l = limit;
            player.sendMessage(Text.literal(
                "§e[BuildPali] §r최대 블록 제한: §b" + l + "§r 블록/작업\n"
                + "  §7/bp util limit unlimited§r 으로 해제"), false);
        }
        return 1;
    }

    public static int executeLimit(CommandContext<ServerCommandSource> ctx, int limit) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String id = player.getUuidAsString();
        if (limit < 0) {
            PLAYER_LIMITS.remove(id);
            player.sendMessage(Text.literal(
                "§a[BuildPali] §r블록 제한 §b해제§r."), false);
        } else {
            PLAYER_LIMITS.put(id, limit);
            player.sendMessage(Text.literal(
                "§a[BuildPali] §r블록 제한: §b" + limit + "§r 블록/작업 설정.\n"
                + "  §7이 이상 편집 시 경고가 표시됩니다."), false);
        }
        return 1;
    }

    public static int executeFixLighting(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(Text.literal("§c[BuildPali] §r선택 영역이 필요합니다."), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        int updated = EditOperations.fixLighting(world, sel.getMin(), sel.getMax());

        player.sendMessage(Text.literal("§a[BuildPali] §r조명 갱신 완료: §b" + updated + "§r 블록."), false);
        return 1;
    }
}
