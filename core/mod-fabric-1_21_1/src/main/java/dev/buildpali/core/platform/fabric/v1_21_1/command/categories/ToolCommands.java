package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelCommandExecutor;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.event.BrushEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler.ClickType;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler.ToolType;
import com.mojang.brigadier.Command;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SymmetryState;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace;
import dev.buildpali.core.platform.fabric.v1_21_1.service.WandItems;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.ToolHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ScrollActions;
import net.minecraft.item.Item;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.RegistryKeys;

/**
 * Tool commands — bind click tools to the held item ({@code /bp tool bind ...}), manage tool/brush bindings, and
 * configure held-item tool and brush settings ({@code size}, {@code mask}, {@code source}, {@code transform},
 * {@code scroll}, {@code primary}, {@code secondary}, {@code apply}, {@code range}, {@code target}, {@code seed},
 * {@code tracemask}, {@code symmetry}).
 *
 * <p>Parts: command registration ({@code register}), tool binding helpers ({@code bind}, {@code executeLrBuild}),
 * trace/seed/symmetry handlers ({@code setTarget}, {@code setSeed}, {@code setTraceMask}, {@code executeSymmetry}),
 * and held-item inspection/unbinding ({@code executeToolInfo}, {@code executeToolNone}).</p>
 */
public final class ToolCommands {
    private ToolCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        // The subcommands hang straight off the caller's "tool" node (ModCommandRegister).
        LiteralArgumentBuilder<ServerCommandSource> tool = parent;

        // ========== TOOL MANAGEMENT ==========

        // /bp tool unbind - unbind tool and brushes from the held item
        tool.then(CommandManager.literal("unbind")
            .executes(ToolCommands::executeToolNone));

        // /bp tool info - show current tool/brush info for the held item
        tool.then(CommandManager.literal("info")
            .executes(ToolCommands::executeToolInfo));

        // /bp tool list - list all bound tools and brushes
        tool.then(CommandManager.literal("list")
            .executes(ToolCommands::executeToolList));

        // /bp tool give selection - give the configured wand
        tool.then(CommandManager.literal("give")
            .then(CommandManager.literal("selection").executes(SelCommandExecutor::executeWand)));

        // ========== TOOL & BRUSH SETTINGS (HELD ITEM / SESSION) ==========

        // /bp tool target <block|face|point> [offset] and /bp tool target offset <offset>
        tool.then(CommandManager.literal("target")
            .then(CommandManager.literal("offset")
                .then(CommandManager.argument("offset", IntegerArgumentType.integer(-64, 64))
                    .executes(ctx -> setTarget(ctx, null, IntegerArgumentType.getInteger(ctx, "offset")))))
            .then(CommandManager.argument("mode", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String m : new String[]{"block", "face", "point"}) builder.suggest(m);
                    return builder.buildFuture();
                })
                .executes(ctx -> setTarget(ctx, StringArgumentType.getString(ctx, "mode"), null))
                .then(CommandManager.argument("offset", IntegerArgumentType.integer(-64, 64))
                    .executes(ctx -> setTarget(ctx, StringArgumentType.getString(ctx, "mode"), IntegerArgumentType.getInteger(ctx, "offset"))))));

        // /bp tool range <blocks> — how far a long-range click (tool or brush) reaches
        tool.then(CommandManager.literal("range")
            .executes(ctx -> {
                var player = ctx.getSource().getPlayer();
                if (player == null) return 0;
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.range.set", "range",
                    String.valueOf(ToolTrace.range(player))), false);
                return 1;
            })
            .then(CommandManager.argument("range", IntegerArgumentType.integer(1, ToolTrace.MAX_RANGE))
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayer();
                    if (player == null) return 0;
                    String pid = player.getUuidAsString();
                    int range = IntegerArgumentType.getInteger(ctx, "range");
                    ToolTrace.Settings before = ToolTrace.snapshot(pid);
                    ToolTrace.setRange(player, range);
                    ToolTrace.Settings after = ToolTrace.snapshot(pid);
                    if (!Objects.equals(before, after)) {
                        ToolHistoryService.record(pid, "range " + after.range(),
                            () -> ToolTrace.restore(pid, before), () -> ToolTrace.restore(pid, after));
                    }
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.range.set", "range",
                        String.valueOf(ToolTrace.range(player))), false);
                    return 1;
                })));

        // /bp tool seed [number|off] — pinned seed for brush dabs and tool clicks
        tool.then(CommandManager.literal("seed")
            .executes(ctx -> setSeed(ctx, null))
            .then(CommandManager.argument("seed", StringArgumentType.word())
                .suggests((ctx, b) -> net.minecraft.command.CommandSource.suggestMatching(java.util.List.of("off"), b))
                .executes(ctx -> setSeed(ctx, StringArgumentType.getString(ctx, "seed")))));

        // /bp tool tracemask [mask] — stop long-range clicks at the first matching block
        tool.then(CommandManager.literal("tracemask")
            .executes(ctx -> setTraceMask(ctx, null))
            .then(CommandManager.argument("mask", MaskArgumentType.mask())
                .executes(ctx -> setTraceMask(ctx, StringArgumentType.getString(ctx, "mask")))));

        // /bp tool symmetry <axes|off> [at=]
        tool.then(CommandManager.literal("symmetry")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "symmetry"))
            .then(OptionsArgument.attach(CommandManager.argument("axes", StringArgumentType.word())
                    .suggests((ctx, b) -> net.minecraft.command.CommandSource.suggestMatching(
                        java.util.List.of("x", "z", "xz", "xyz", "r4", "r6", "r8", "xzr4", "off"), b)),
                OptionsArgument.AT, ToolCommands::executeSymmetry)));

        // Brush settings on the held item (moved from /bp tool brush ... under /bp tool ...)
        // /bp tool size <radius>
        tool.then(CommandManager.literal("size")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.brush", 2))
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "size"))
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .executes(BrushCommandExecutor::executeBrushSize)));

        // /bp tool mask [mask]
        tool.then(CommandManager.literal("mask")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.brush", 2))
            .executes(ctx -> BrushCommandExecutor.executeBrushMask(ctx, null))
            .then(CommandManager.argument("mask", MaskArgumentType.mask())
                .executes(ctx -> BrushCommandExecutor.executeBrushMask(ctx, StringArgumentType.getString(ctx, "mask")))));

        // /bp tool source <mask|none>
        tool.then(CommandManager.literal("source")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.brush", 2))
            .then(CommandManager.argument("mask", MaskArgumentType.mask())
                .executes(ctx -> BrushBindingHelpers.setBrushExtra(ctx, true, StringArgumentType.getString(ctx, "mask")))));

        // /bp tool transform <steps|none>
        tool.then(CommandManager.literal("transform")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.brush", 2))
            .then(CommandManager.argument("transform", StringArgumentType.greedyString())
                .suggests((ctx, b) -> CommandSource.suggestMatching(
                    List.of("none", "offset 0 1 0", "spread 2", "scale 2", "rotate 90"), b))
                .executes(ctx -> BrushBindingHelpers.setBrushExtra(ctx, false, StringArgumentType.getString(ctx, "transform")))));

        // /bp tool scroll <none|size|range|target|targetoffset>
        tool.then(CommandManager.literal("scroll")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.brush", 2))
            .then(CommandManager.argument("action", StringArgumentType.word())
                .suggests((ctx, b) -> CommandSource.suggestMatching(
                    List.of("none", "size", "range", "target", "targetoffset"), b))
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayer();
                    if (player == null) return 0;
                    var held = player.getMainHandStack();
                    if (held.isEmpty()) {
                        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.tool.no_item"));
                        return 0;
                    }
                    String name = StringArgumentType.getString(ctx, "action");
                    var action = ScrollActions.parse(name);
                    if (action == null) {
                        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                            BuildPaliCoreFabricMod.getLocalizedString("msg.brush.scroll.unknown", "name", name)));
                        return 0;
                    }
                    String pid = player.getUuidAsString();
                    String item = Registries.ITEM.getId(held.getItem()).toString();
                    ScrollActions.Action before = ScrollActions.get(pid, item);
                    ScrollActions.set(pid, item, action);
                    ScrollActions.Action after = ScrollActions.get(pid, item);
                    if (before != after) {
                        ToolHistoryService.record(pid, "scroll " + action.name().toLowerCase(Locale.ROOT),
                            () -> ScrollActions.set(pid, item, before), () -> ScrollActions.set(pid, item, after));
                    }
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.scroll.set",
                        "action", action.name().toLowerCase(Locale.ROOT), "item", item), false);
                    return 1;
                })));

        // /bp tool primary <brush...> and /bp tool secondary <brush...>
        tool.then(CommandManager.literal("primary")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.brush", 2))
            .then(CommandManager.argument("brush", StringArgumentType.greedyString())
                .executes(ctx -> dispatcher.execute("bp tool brush " + StringArgumentType.getString(ctx, "brush"), ctx.getSource()))));
        tool.then(CommandManager.literal("secondary")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.brush", 2))
            .then(CommandManager.argument("brush", StringArgumentType.greedyString())
                .executes(ctx -> BrushBindingHelpers.bindSecondary(ctx, dispatcher, StringArgumentType.getString(ctx, "brush")))));

        // /bp tool apply - apply active brush at looked-at block
        tool.then(CommandManager.literal("apply")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.brush", 2))
            .executes(BrushCommandExecutor::executeBrushApply));

        // ========== TOOL BINDINGS (/bp tool bind ...) ==========

        LiteralArgumentBuilder<ServerCommandSource> bindNode = CommandManager.literal("bind")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "bind"));

        bindNode.then(CommandManager.literal("selection")
            .executes(ctx -> bind(ctx, ToolType.SEL_WAND, ClickType.BOTH, "")));
        bindNode.then(CommandManager.literal("command")
            .then(CommandManager.argument("command", StringArgumentType.greedyString())
                .executes(ToolCommands::executeBind)));
        bindNode.then(CommandManager.literal("blockinfo")
            .executes(ToolCommands::executeBlockInfo));
        bindNode.then(CommandManager.literal("cycler")
            .executes(ToolCommands::executeCycler));
        bindNode.then(CommandManager.literal("deletetree")
            .executes(ToolCommands::executeDelTree));
        bindNode.then(CommandManager.literal("navwand")
            .executes(ToolCommands::executeNavWand));
        bindNode.then(CommandManager.literal("replace")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool bind", "replace"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ToolCommands::executeRepl)));
        bindNode.then(CommandManager.literal("flood")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool bind", "flood"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> executeFlood(ctx, 5))
                .then(CommandManager.argument("radius", NumberArguments.workloadRadius())
                    .executes(ctx -> executeFlood(ctx, NumberArguments.workloadRadius(ctx, "radius"))))));
        bindNode.then(CommandManager.literal("longrangebuild")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool bind", "longrangebuild"))
            .then(CommandManager.argument("left", PatternArgumentType.pattern())
                .then(CommandManager.argument("right", PatternArgumentType.pattern())
                    .executes(ToolCommands::executeLrBuild))));
        bindNode.then(CommandManager.literal("stacker")
            .executes(ctx -> bindStacker(ctx, 10, null))
            .then(CommandManager.argument("count", NumberArguments.workloadRadius())
                .executes(ctx -> bindStacker(ctx, NumberArguments.workloadRadius(ctx, "count"), null))
                .then(CommandManager.argument("mask", MaskArgumentType.mask())
                    .executes(ctx -> bindStacker(ctx, NumberArguments.workloadRadius(ctx, "count"),
                        StringArgumentType.getString(ctx, "mask"))))));
        bindNode.then(CommandManager.literal("tree")
            .executes(ctx -> executeTree(ctx, "oak"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> net.minecraft.command.CommandSource.suggestMatching(
                    dev.buildpali.core.logic.generator.tree.TreeWoods.from(net.minecraft.registry.Registries.BLOCK.getIds().stream().map(Object::toString).toList()), builder))
                .executes(ctx -> executeTree(ctx, StringArgumentType.getString(ctx, "type")))));

        // /bp tool bind feature <id> and /bp tool bind structure <id>
        for (String kind : new String[]{"feature", "structure"}) {
            boolean feature = kind.equals("feature");
            bindNode.then(CommandManager.literal(kind)
                .then(CommandManager.argument("id", IdentifierArgumentType.identifier())
                    .suggests((ctx, builder) -> {
                        try {
                            return CommandSource.suggestIdentifiers(ctx.getSource().getRegistryManager()
                                .get(feature ? RegistryKeys.CONFIGURED_FEATURE : RegistryKeys.STRUCTURE).getIds(), builder);
                        } catch (Exception ignored) {
                            return builder.buildFuture();
                        }
                    })
                    .executes(ctx -> bind(ctx, feature ? ToolType.FEATURE : ToolType.STRUCTURE,
                        IdentifierArgumentType.getIdentifier(ctx, "id").toString()))));
        }

        // /bp tool bind superpickaxe [single|area [r]|recursive [r]]
        bindNode.then(CommandManager.literal("superpickaxe")
            .executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, ""))
            .then(CommandManager.literal("single").executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, "single")))
            .then(CommandManager.literal("area")
                .executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, "area 2"))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 16))
                    .executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, "area " + IntegerArgumentType.getInteger(ctx, "radius")))))
            .then(CommandManager.literal("recursive")
                .executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, "recursive 5"))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 64))
                    .executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, "recursive " + IntegerArgumentType.getInteger(ctx, "radius"))))));

        tool.then(bindNode);
    }

    // ========== Helper Methods ==========
    // Tools are bound to the item in the main hand and act on click (ToolEventHandler); the
    // commands only bind, unbind and report. They used to be forwarded as "tool <sub>" to the
    // legacy edit engine, which has no tool commands, so none of them did anything.

    /** Id of the item in the player's main hand, or null (and a message) when it is empty. */
    private static String heldItemId(ServerPlayerEntity player) {
        ItemStack held = player.getMainHandStack();
        if (held.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.no_item"), false);
            return null;
        }
        return Registries.ITEM.getId(held.getItem()).toString();
    }

    private static int bind(CommandContext<ServerCommandSource> ctx, ToolType type, String arg) {
        return bind(ctx, type, ToolEventHandler.getDefaultClickType(type), arg);
    }

    private static int bind(CommandContext<ServerCommandSource> ctx, ToolType type, ClickType click, String arg) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String item = heldItemId(player);
        if (item == null) return 0;
        String pid = player.getUuidAsString();
        ToolEventHandler.BindingSnapshot before = ToolEventHandler.snapshot(pid, item);
        ToolEventHandler.bindTool(pid, item, type, click, arg);
        ToolEventHandler.BindingSnapshot after = ToolEventHandler.snapshot(pid, item);
        if (!Objects.equals(before, after)) {
            ToolHistoryService.record(pid, "bind " + toolName(type, arg),
                () -> ToolEventHandler.restore(pid, item, before),
                () -> ToolEventHandler.restore(pid, item, after));
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.bound",
            "tool", toolName(type, arg), "item", item, "click", click.name().toLowerCase(Locale.ROOT)), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int setTarget(CommandContext<ServerCommandSource> ctx, String mode, Integer offset) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        ToolTrace.Target target =
            ToolTrace.target(player);
        if (mode != null) {
            try {
                target = ToolTrace.Target.valueOf(mode.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.tool.target.unknown", "mode", mode));
                return 0;
            }
        }
        int off = offset != null ? offset : ToolTrace.offset(player);
        String pid = player.getUuidAsString();
        ToolTrace.Settings before = ToolTrace.snapshot(pid);
        ToolTrace.setTarget(player, target, off);
        ToolTrace.Settings after = ToolTrace.snapshot(pid);
        if (!Objects.equals(before, after)) {
            ToolHistoryService.record(pid, "target " + target.name().toLowerCase(Locale.ROOT) + " " + after.offset(),
                () -> ToolTrace.restore(pid, before), () -> ToolTrace.restore(pid, after));
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.target.set", "mode", target.name().toLowerCase(Locale.ROOT),
            "offset", String.valueOf(off)), false);
        return 1;
    }

    /** /bp tool seed: shows (null), pins (a whole number) or unpins ("off") the seed of brush and tool sessions. */
    private static int setSeed(CommandContext<ServerCommandSource> ctx, String value) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        if (value != null) {
            Long next;
            if (value.equalsIgnoreCase("off")) {
                next = null;
            } else {
                try {
                    next = Long.parseLong(value);
                } catch (NumberFormatException e) {
                    ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                        BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_seed", "word", value)));
                    return 0;
                }
            }
            Long before = SessionEditRunner.pinnedSeed(id);
            SessionEditRunner.pinSeed(id, next);
            Long after = SessionEditRunner.pinnedSeed(id);
            if (!Objects.equals(before, after)) {
                ToolHistoryService.record(id, after == null ? "seed off" : "seed " + after,
                    () -> SessionEditRunner.pinSeed(id, before),
                    () -> SessionEditRunner.pinSeed(id, after));
            }
        }
        Long pinned = SessionEditRunner.pinnedSeed(id);
        ctx.getSource().sendFeedback(() -> pinned == null
            ? BuildPaliCoreFabricMod.msg("msg.tool.seed.off")
            : BuildPaliCoreFabricMod.msg("msg.tool.seed.set", "seed", String.valueOf(pinned)), false);
        return 1;
    }

    private static int setTraceMask(CommandContext<ServerCommandSource> ctx, String mask) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        if (mask != null && !mask.isBlank()) {
            try {
                MaskParser.parse(mask.trim());
            } catch (RuntimeException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)));
                return 0;
            }
        }
        String pid = player.getUuidAsString();
        ToolTrace.Settings before = ToolTrace.snapshot(pid);
        ToolTrace.setMask(player, mask);
        ToolTrace.Settings after = ToolTrace.snapshot(pid);
        String now = ToolTrace.mask(player);
        if (!Objects.equals(before, after)) {
            ToolHistoryService.record(pid, now == null ? "tracemask off" : "tracemask " + now,
                () -> ToolTrace.restore(pid, before), () -> ToolTrace.restore(pid, after));
        }
        player.sendMessage(now == null
            ? BuildPaliCoreFabricMod.msg("msg.tool.tracemask.cleared")
            : BuildPaliCoreFabricMod.msg("msg.tool.tracemask.set", "mask", now), false);
        return 1;
    }

    private static int bindStacker(CommandContext<ServerCommandSource> ctx, int range, String mask) {
        if (mask != null && !mask.isBlank()) {
            try {
                MaskParser.parse(mask.trim());
            } catch (RuntimeException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)));
                return 0;
            }
        }
        return bind(ctx, ToolType.STACK, mask == null || mask.isBlank() ? String.valueOf(range) : range + " " + mask.trim());
    }

    private static String toolName(ToolType type, String arg) {
        String name = type.name().toLowerCase(Locale.ROOT);
        return arg == null || arg.isBlank() ? name : name + " " + arg;
    }

    private static String describe(ToolType type, String arg) {
        return type == ToolType.NONE ? "-" : toolName(type, arg);
    }

    // ========== Tool Management ==========

    // Brushes (BrushManager) and tools (ToolEventHandler) are both bindings on an item, so none/info/list cover both.

    /** Unbinds everything on the held item: its tool and its brushes on either click. */
    private static int executeToolNone(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String item = heldItemId(player);
        if (item == null) return 0;
        String pid = player.getUuidAsString();
        String secKey = item + BrushEventHandler.SECONDARY;
        ToolEventHandler.BindingSnapshot beforeTool = ToolEventHandler.snapshot(pid, item);
        BrushManager brushes = BrushCommandExecutor.getBrushManager();
        BrushTool beforePrimary = brushes.getPlayerBrush(pid, item);
        BrushTool beforeSecondary = brushes.getPlayerBrush(pid, secKey);
        boolean had = beforeTool != null || beforePrimary != null || beforeSecondary != null;
        ToolEventHandler.unbindTool(pid, item);
        brushes.unbindBrush(pid, item);
        brushes.unbindBrush(pid, secKey);
        if (had) {
            ToolHistoryService.record(pid, "unbind " + item,
                () -> {
                    ToolEventHandler.restore(pid, item, beforeTool);
                    BrushCommandExecutor.restoreBrush(brushes, pid, item, beforePrimary);
                    BrushCommandExecutor.restoreBrush(brushes, pid, secKey, beforeSecondary);
                },
                () -> {
                    ToolEventHandler.unbindTool(pid, item);
                    brushes.unbindBrush(pid, item);
                    brushes.unbindBrush(pid, secKey);
                });
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg(had ? "msg.tool.unbound.all" : "msg.tool.binding.none", "item", item), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeToolInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String item = heldItemId(player);
        if (item == null) return 0;
        String[] clicks = clicks(player.getUuidAsString(), item);
        if (clicks == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.binding.none", "item", item), false);
        } else {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.binding", "item", item,
                "left", clicks[0], "right", clicks[1]), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int executeToolList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String pid = player.getUuidAsString();
        java.util.Set<String> items = new java.util.TreeSet<>(ToolEventHandler.getPlayerBindings(pid).keySet());
        Map<String, BrushManager.BrushBinding> brushes = BrushCommandExecutor.getBrushManager().getPlayerBindings(pid);
        if (brushes != null) {
            for (String key : brushes.keySet()) items.add(key.endsWith(BrushEventHandler.SECONDARY)
                ? key.substring(0, key.length() - BrushEventHandler.SECONDARY.length()) : key);
        }
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        for (String item : items) {
            String[] clicks = clicks(pid, item);
            if (clicks != null) rows.add(new String[]{item, clicks[0], clicks[1]});
        }
        if (rows.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.list.empty"), false);
            return Command.SINGLE_SUCCESS;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.list.header", "count", String.valueOf(rows.size())), false);
        for (String[] r : rows) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.list.entry", "item", r[0], "left", r[1], "right", r[2]), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    /**
     * What the left and right click of {@code item} do, or null when nothing is bound. A brush on a click wins over a
     * tool on it, as in the game (BrushEventHandler runs before ToolEventHandler).
     */
    private static String[] clicks(String pid, String item) {
        BrushManager brushes = BrushCommandExecutor.getBrushManager();
        BrushTool right = brushes.getPlayerBrush(pid, item);
        BrushTool left = brushes.getPlayerBrush(pid, item + BrushEventHandler.SECONDARY);
        ToolEventHandler.ToolBinding tool = ToolEventHandler.getToolBinding(pid, item);
        boolean hasTool = tool != null && !tool.isEmpty();
        if (right == null && left == null && !hasTool) return null;
        String l = left != null ? brushName(left) : hasTool ? describe(tool.leftClick, tool.leftArg) : "-";
        String r = right != null ? brushName(right) : hasTool ? describe(tool.rightClick, tool.rightArg) : "-";
        return new String[]{l, r};
    }

    private static String brushName(BrushTool brush) {
        return "brush " + brush.getBrushId() + " " + brush.getSize();
    }

    // ========== Selection Tools ==========

    private static int executeNavWand(CommandContext<ServerCommandSource> ctx) {
        // the compass (or custom nav wand) navigates: left = jumpto, right = thru
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        ItemStack held = player.getMainHandStack();
        if (!held.isEmpty() && !WandItems.isConfiguredNavWand(held)) {
            return bind(ctx, ToolType.NAV_WAND, ClickType.BOTH, "");
        }
        Item navItem = WandItems.navWandItem();
        if (!held.isOf(navItem)) player.giveItemStack(new ItemStack(navItem));
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.navwand"), false);
        return Command.SINGLE_SUCCESS;
    }

    // ========== Block Tools ==========

    private static int executeRepl(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.REPL, ClickType.BOTH, PatternArgumentType.getPattern(ctx, "pattern"));
    }

    private static int executeCycler(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.CYCLER, "");
    }

    private static int executeFlood(CommandContext<ServerCommandSource> ctx, int range) {
        return bind(ctx, ToolType.FLOOD, PatternArgumentType.getPattern(ctx, "pattern") + " " + range);
    }

    private static int executeLrBuild(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String item = heldItemId(player);
        if (item == null) return 0;
        String pid = player.getUuidAsString();
        String left = PatternArgumentType.getPattern(ctx, "left");
        String right = PatternArgumentType.getPattern(ctx, "right");
        ToolEventHandler.BindingSnapshot before = ToolEventHandler.snapshot(pid, item);
        ToolEventHandler.bindTool(pid, item, ToolType.BUILD, ClickType.LEFT, left);
        ToolEventHandler.bindTool(pid, item, ToolType.BUILD, ClickType.RIGHT, right);
        ToolEventHandler.BindingSnapshot after = ToolEventHandler.snapshot(pid, item);
        if (!Objects.equals(before, after)) {
            ToolHistoryService.record(pid, "bind longrangebuild",
                () -> ToolEventHandler.restore(pid, item, before),
                () -> ToolEventHandler.restore(pid, item, after));
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.bound",
            "tool", toolName(ToolType.BUILD, left + " / " + right), "item", item, "click", "both"), false);
        return Command.SINGLE_SUCCESS;
    }

    // ========== Nature Tools ==========

    private static int executeTree(CommandContext<ServerCommandSource> ctx, String type) {
        return bind(ctx, ToolType.TREE, "oak".equals(type) ? "" : type);
    }

    private static int executeDelTree(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.DELTREE, "");
    }

    // ========== Info Tools ==========

    private static int executeBlockInfo(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.INFO, "");
    }

    // ========== Custom Bind ==========

    private static int executeBind(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.COMMAND, StringArgumentType.getString(ctx, "command"));
    }

    private static int executeSymmetry(CommandContext<ServerCommandSource> ctx, CommandOptions o)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = ctx.getSource().getPlayerOrThrow();
        String axes = StringArgumentType.getString(ctx, "axes").toLowerCase(java.util.Locale.ROOT);
        if (!axes.equals("off") && SymmetryState.slices(axes) == 0) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", axes,
                "allowed", "x, y, z, r2-r" + SymmetryState.MAX_SLICES + " (together: xzr6), off"));
            return 0;
        }
        int[] at = OptionsArgument.at(ctx, o);
        if (at == OptionsArgument.INVALID_POS) return 0;
        var origin = at != null ? dev.buildpali.api.world.BlockPos3i.of(at[0], at[1], at[2])
            : dev.buildpali.api.world.BlockPos3i.of(player.getBlockX(), player.getBlockY(), player.getBlockZ());
        UUID uuid = player.getUuid();
        String pid = uuid.toString();
        SymmetryState.Mirror before = SymmetryState.get(uuid);
        SymmetryState.set(uuid, axes.equals("off") ? "" : axes, origin);
        SymmetryState.Mirror after = SymmetryState.get(uuid);
        if (!Objects.equals(before, after)) {
            ToolHistoryService.record(pid, "symmetry " + axes,
                () -> SymmetryState.restore(uuid, before),
                () -> SymmetryState.restore(uuid, after));
        }
        return 1;
    }
}
