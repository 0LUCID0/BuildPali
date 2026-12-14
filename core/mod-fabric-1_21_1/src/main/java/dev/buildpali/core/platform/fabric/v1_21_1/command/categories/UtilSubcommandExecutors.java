package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTransform;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.edit.ImagePalette;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushExtras;
import dev.buildpali.core.platform.fabric.v1_21_1.service.LightEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UtilEditEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

/**
 * Execution handlers for miscellaneous util commands (gtexture, gsmask, timeout, extinguish, perf, light).
 */
final class UtilSubcommandExecutors {

    private UtilSubcommandExecutors() {}

    private static final long LIGHT_MAX_VOLUME = 4_000_000L;

    static int setGtexture(CommandContext<ServerCommandSource> ctx, String value) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        String v = value.trim();
        Predicate<String> allowed;
        if (v.equalsIgnoreCase("none")) {
            ImagePalette.restrict(id, null);
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.gtexture.cleared"), false);
            return 1;
        }
        if (v.equalsIgnoreCase("clipboard()") || v.equalsIgnoreCase("#clipboard") || v.equalsIgnoreCase("#copy")) {
            var clipboard = BuildPaliCoreFabricMod.getPlayerClipboard(id);
            Set<String> ids = new HashSet<>();
            if (clipboard != null) clipboard.streamBlocks().forEach(e -> { if (e.block() != null) ids.add(e.block().getId()); });
            allowed = ids::contains;
        } else {
            try {
                var mask = MaskParser.parse(v);
                allowed = blockId -> mask.test(BlockPos3i.ZERO, blockId);
            } catch (Exception e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg(
                    "msg.error", "message", e));
                return 0;
            }
        }
        int count = ImagePalette.count(allowed);
        if (count == 0) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.util.gtexture.none", "value", v));
            return 0;
        }
        ImagePalette.restrict(id, allowed);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.gtexture.set",
            "count", String.valueOf(count), "value", v), false);
        return 1;
    }

    static int setGlobalExtra(CommandContext<ServerCommandSource> ctx, boolean source, String value) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        String v = value.trim();
        boolean off = v.equalsIgnoreCase("none");
        try {
            if (source) {
                if (!off) MaskParser.parse(v);
                BrushExtras.setGlobalSourceMask(id, off ? null : v);
            } else {
                BrushExtras.setGlobalTransform(id,
                    off ? null : BrushTransform.parse(v));
            }
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg(
                "msg.error", "message", e));
            return 0;
        }
        String key = source
            ? (off ? "msg.util.gsmask.cleared" : "msg.util.gsmask.set")
            : (off ? "msg.util.gtransform.cleared" : "msg.util.gtransform.set");
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(key, "value", v), false);
        return 1;
    }

    static int timeout(CommandContext<ServerCommandSource> ctx, long ms) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        if (ms >= 0) Placement.setTimeout(id, ms);
        long now = Placement.timeout(id);
        player.sendMessage(BuildPaliCoreFabricMod.msg(now <= 0 ? "msg.util.timeout.none" : "msg.util.timeout",
            "ms", String.valueOf(now)), false);
        return 1;
    }

    /** The point an {@code at=} names, else {@code fallback} ("me" or "aim"); null after the error is sent. */
    private static BlockPos point(CommandContext<ServerCommandSource> ctx, CommandOptions options, String fallback) {
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return null;
        if (at != null) return new BlockPos(at[0], at[1], at[2]);
        return dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PointArgumentType.resolve(ctx.getSource(),
            "aim".equals(fallback) ? dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PointArgumentType.aim()
                : dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PointArgumentType.me());
    }

    /** {@code /bp near dress}: the Clentaminator around the player (or {@code at=}), {@code density=} percent of spots. */
    static int dress(CommandContext<ServerCommandSource> ctx, String mode, String option, CommandOptions options)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = ctx.getSource().getPlayerOrThrow();
        int radius = NumberArguments.brushRadius(ctx, "radius");
        BlockPos centre = point(ctx, options, "me");
        if (centre == null) return 0;
        String d = options.value("density", "100");
        int density;
        try {
            density = Integer.parseInt(d);
        } catch (NumberFormatException e) {
            density = -1;
        }
        if (density < 1 || density > 100) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", "density=" + d,
                "allowed", "1-100"));
            return 0;
        }
        dev.buildpali.core.platform.fabric.v1_21_1.service.Clentaminator.apply(player, mode, option,
            radius, density, centre, options.value("mask", null));
        return 1;
    }

    /** {@code /bp near state <property>}: the block looked at (or {@code at=}) with that property turned on by one. */
    static int blockState(CommandContext<ServerCommandSource> ctx, CommandOptions options)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = ctx.getSource().getPlayerOrThrow();
        BlockPos pos = point(ctx, options, "aim");
        if (pos == null) return 0;
        dev.buildpali.core.platform.fabric.v1_21_1.service.BlockStateEdits.flip(player, pos,
            StringArgumentType.getString(ctx, "property"));
        return 1;
    }

    /** {@code /bp near sign}: the sign looked at (or {@code at=}) gets the first {@code lines} line arguments. */
    static int signText(CommandContext<ServerCommandSource> ctx, int lines, CommandOptions options)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = ctx.getSource().getPlayerOrThrow();
        BlockPos pos = point(ctx, options, "aim");
        if (pos == null) return 0;
        StringBuilder text = new StringBuilder();
        for (int i = 1; i <= lines; i++) {
            if (i > 1) text.append('\n');
            text.append(StringArgumentType.getString(ctx, "line" + i));
        }
        dev.buildpali.core.platform.fabric.v1_21_1.service.BlockStateEdits.signText(player, pos, text.toString());
        return 1;
    }

    static int extinguish(CommandContext<ServerCommandSource> ctx, int radius) {
        return extinguish(ctx, radius, CommandOptions.none());
    }

    static int extinguish(CommandContext<ServerCommandSource> ctx, int radius, CommandOptions options) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        var world = player.getServerWorld();
        var centre = at != null ? new BlockPos(at[0], at[1], at[2]) : player.getBlockPos();
        BlockPos3i centreBp = BlockPos3i.of(centre.getX(), centre.getY(), centre.getZ());
        String playerId = player.getUuidAsString();
        long seed = SessionEditRunner.seedFor(playerId);
        final Mask mask;
        try {
            mask = UtilEditEngine.resolvePlayerMask(player, new FabricWorldAccess(world), centreBp,
                options.value("mask", null), seed);
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)));
            return 0;
        }
        SessionEditRunner.apply(player, session -> {
            if (mask != null) {
                var sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                boolean hasSel = sel != null && sel.isComplete();
                MaskBinding.bind(mask, new FabricWorldAccess(world), hasSel ? sel.getMin() : null,
                    hasSel ? sel.getMax() : null, centreBp, playerId, seed);
                session.declareReads(ReadDistance.of(mask));
            }
            var air = new FabricBlockImpl("minecraft:air");
            long r2 = (long) radius * radius;
            int n = 0;
            for (BlockPos p : BlockPos.iterate(
                    centre.add(-radius, -radius, -radius), centre.add(radius, radius, radius))) {
                if (p.getSquaredDistance(centre) > r2 || world.isOutOfHeightLimit(p)) continue;
                var state = world.getBlockState(p);
                if (!state.isIn(BlockTags.FIRE)) continue;
                BlockPos3i pos = BlockPos3i.of(p.getX(), p.getY(), p.getZ());
                if (mask != null && !mask.test(pos, Registries.BLOCK.getId(state.getBlock()).toString())) continue;
                session.setBlock(pos, air);
                n++;
            }
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.extinguished",
                "count", String.valueOf(n), "radius", String.valueOf(radius)), false);
        });
        return 1;
    }

    static int showPlacement(CommandContext<ServerCommandSource> ctx) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.placement",
            "placement", Placement.describe(player)), false);
        return 1;
    }

    static int setPlacement(CommandContext<ServerCommandSource> ctx, int dx, int dy, int dz) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String name = StringArgumentType.getString(ctx, "type");
        var type = Placement.parse(name);
        if (type == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.util.placement.unknown", "type", name));
            return 0;
        }
        Placement.set(player, type, dx, dy, dz);
        return showPlacement(ctx);
    }

    static int executePhysics(CommandContext<ServerCommandSource> ctx, Boolean on) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        boolean next = on != null ? on : !PlacementPhysics.isEnabled(id);
        PlacementPhysics.setEnabled(id, next);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(next ? "msg.physics.on" : "msg.physics.off"), false);
        return 1;
    }

    static int setLight(CommandContext<ServerCommandSource> ctx, Boolean sky, int level) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        var sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
        if (sel == null || !sel.isComplete()) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.no_selection")));
            return 0;
        }
        var min = sel.getMin();
        var max = sel.getMax();
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > LIGHT_MAX_VOLUME) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.light.too_big",
                "count", String.valueOf(volume), "max", String.valueOf(LIGHT_MAX_VOLUME)));
            return 0;
        }
        LightType[] types = sky == null
            ? new LightType[]{LightType.BLOCK, LightType.SKY}
            : new LightType[]{sky ? LightType.SKY : LightType.BLOCK};
        String what = BuildPaliCoreFabricMod.getLocalizedString(
            sky == null ? "msg.light.type.both" : sky ? "msg.light.type.sky" : "msg.light.type.block");
        SessionEditRunner.inOrder(player, () -> {
            var history = CommandServices.getHistoryService();
            if (history != null && types.length > 1) history.startCompound(id, "Remove lighting");
            int changed = 0, skipped = 0;
            try {
                for (LightType t : types) {
                    var r = LightEdits.set(player.getServerWorld(), id, min, max, t, level);
                    if (r.change() != null && history != null) history.record(id, r.change());
                    changed += r.changed();
                    skipped += r.skipped();
                }
            } finally {
                if (history != null && types.length > 1) history.endCompound(id);
            }
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.light.set",
                "type", what, "level", String.valueOf(level), "count", String.valueOf(changed),
                "skipped", String.valueOf(skipped)), false);
            return CompletableFuture.completedFuture(null);
        });
        return 1;
    }

    private static String effectName(SideEffects.Effect e) {
        return BuildPaliCoreFabricMod.getLocalizedString("msg.perf.effect." + e.id());
    }

    private static String stateName(SideEffects.State s) {
        return BuildPaliCoreFabricMod.getLocalizedString("msg.perf.state." + s.id());
    }

    static int perfBox(CommandContext<ServerCommandSource> ctx) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        SideEffects.Settings now = SideEffects.of(player.getUuidAsString());
        MutableText box = BuildPaliCoreFabricMod.msg("msg.perf.title").formatted(Formatting.GOLD);
        for (SideEffects.Effect e : SideEffects.Effect.values()) {
            MutableText line = Text.literal("\n ");
            SideEffects.State[] shown = e.canDelay ? SideEffects.State.values()
                : new SideEffects.State[]{SideEffects.State.ON, SideEffects.State.OFF};
            for (SideEffects.State s : shown) {
                MutableText opt = Text.literal("[" + stateName(s) + "]");
                if (now.get(e) == s) {
                    opt.formatted(Formatting.GREEN, Formatting.BOLD)
                        .styled(st -> st.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                            BuildPaliCoreFabricMod.msg("msg.perf.current"))));
                } else {
                    opt.formatted(Formatting.GRAY)
                        .styled(st -> st.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                "/bp system performance " + e.id() + " " + s.id()))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                BuildPaliCoreFabricMod.msg("msg.perf.change_to", "state", stateName(s)))));
                }
                line.append(opt).append(" ");
            }
            line.append(Text.literal(effectName(e)).formatted(Formatting.WHITE))
                .append(Text.literal(" - ").formatted(Formatting.DARK_GRAY))
                .append(BuildPaliCoreFabricMod.msg("msg.perf.effect." + e.id() + ".desc")
                    .formatted(Formatting.GRAY));
            box.append(line);
        }
        player.sendMessage(box, false);
        return 1;
    }

    static int perf(CommandContext<ServerCommandSource> ctx, String effectArg, String stateArg) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        boolean all = "all".equalsIgnoreCase(effectArg);
        SideEffects.Effect effect = all ? null : SideEffects.Effect.parse(effectArg);
        if (!all && effect == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.perf.unknown", "effect", effectArg));
            return 0;
        }
        if (stateArg == null) {
            if (all) return perfBox(ctx);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.perf.get",
                "effect", effectName(effect), "state", stateName(SideEffects.of(id).get(effect))), false);
            return 1;
        }
        SideEffects.State state = SideEffects.State.parse(stateArg);
        if (state == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.perf.bad_state", "state", stateArg));
            return 0;
        }
        if (all) {
            SideEffects.setAll(id, state);
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.perf.set_all",
                "state", stateName(state)), false);
            return 1;
        }
        if (state == SideEffects.State.DELAYED && !effect.canDelay) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.perf.no_delay",
                "effect", effectName(effect)));
            return 0;
        }
        if (SideEffects.of(id).get(effect) == state) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.perf.already",
                "effect", effectName(effect), "state", stateName(state)), false);
            return 1;
        }
        SideEffects.set(id, effect, state);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.perf.set",
            "effect", effectName(effect), "state", stateName(state)), false);
        return 1;
    }
}
