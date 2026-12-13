package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelCommandExecutor;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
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
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import java.util.Locale;
import java.util.Map;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace;
import dev.buildpali.core.platform.fabric.v1_21_1.service.WandItems;
import net.minecraft.item.Item;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.RegistryKeys;

/**
 * Tool commands - manage all WorldEdit-style tools.
 * Structure: /bp tool <subcommand> ...
 *
 * Subcommands:
 * - none: Unbind tool from current item
 * - info: Show tool info for current item
 * - list: List all bound tools
 * - give selection: Give the configured selection wand
 * - navwand: Navigation wand tool
 * - tree: Tree generator tool
 * - repl: Block replacer tool
 * - cycler: Block state cycler tool
 * - flood: Flood fill tool
 * - deltree: Tree remover tool
 * - farwand: Far wand (long distance selection)
 * - lrbuild: Left/right click build tool
 * - info (block): Block info tool
 * - bind: Bind command to tool
 * - superpickaxe / sp: left click removes the connected blocks of one kind
 *
 * Each binds to the item in the main hand; ToolEventHandler runs it on click.
 */
public final class ToolCommands {
    private ToolCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        // The subcommands hang straight off the caller's "tool" node (ModCommandRegister).
        // A second "tool" literal built here made every path /bp tool tool <sub>.
        LiteralArgumentBuilder<ServerCommandSource> tool = parent;

        // ========== TOOL MANAGEMENT ==========

        // /bp tool none - unbind tool
        tool.then(CommandManager.literal("none")
            .executes(ToolCommands::executeToolNone));

        // /bp tool info - show current tool info
        tool.then(CommandManager.literal("info")
            .executes(ToolCommands::executeToolInfo));

        // /bp tool list - list all bound tools
        tool.then(CommandManager.literal("list")
            .executes(ToolCommands::executeToolList));

        // ========== SELECTION TOOLS ==========

        // /bp tool give selection - give the configured wand
        tool.then(CommandManager.literal("give")
            .then(CommandManager.literal("selection").executes(SelCommandExecutor::executeWand)));

        // /bp tool farwand - far selection wand (long distance)
        tool.then(CommandManager.literal("farwand")
            .executes(ToolCommands::executeFarWand));

        // /bp tool navwand - navigation wand
        tool.then(CommandManager.literal("navwand")
            .executes(ToolCommands::executeNavWand));

        // ========== BLOCK TOOLS ==========

        // /bp tool replace <pattern> - block replacer
        tool.then(CommandManager.literal("replace")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "replace"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ToolCommands::executeRepl)));

        // /bp tool cycler - block state cycler
        tool.then(CommandManager.literal("cycler")
            .executes(ToolCommands::executeCycler));

        // /bp tool flood <pattern> [radius] - flood fill tool
        tool.then(CommandManager.literal("flood")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "flood"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> executeFlood(ctx, 5))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                    .executes(ctx -> executeFlood(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))));

        // /bp tool featureplacer <id>, /bp tool structureplacer <id> — FastAsyncWorldEdit's placer tools:
        // a right click puts the vanilla feature in front of the clicked face / the structure in its chunk
        for (String kind : new String[]{"featureplacer", "structureplacer"}) {
            boolean feature = kind.equals("featureplacer");
            tool.then(CommandManager.literal(kind)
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

        // /bp tool target <block|face|point> [offset], /bp tool targetoffset <n> — FastAsyncWorldEdit's //target and
        // //targetoffset: where a brush lands (the block, the one in front of the face, the point at range), moved
        // n blocks along the look
        tool.then(CommandManager.literal("target")
            .then(CommandManager.argument("mode", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String m : new String[]{"block", "face", "point"}) builder.suggest(m);
                    return builder.buildFuture();
                })
                .executes(ctx -> setTarget(ctx, StringArgumentType.getString(ctx, "mode"), null))
                .then(CommandManager.argument("offset", IntegerArgumentType.integer(-64, 64))
                    .executes(ctx -> setTarget(ctx, StringArgumentType.getString(ctx, "mode"), IntegerArgumentType.getInteger(ctx, "offset"))))));
        tool.then(CommandManager.literal("targetoffset")
            .then(CommandManager.argument("offset", IntegerArgumentType.integer(-64, 64))
                .executes(ctx -> setTarget(ctx, null, IntegerArgumentType.getInteger(ctx, "offset")))));

        // /bp tool range <blocks> — WorldEdit's /range: how far a long-range click (tool or brush) reaches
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
                    ToolTrace.setRange(player, IntegerArgumentType.getInteger(ctx, "range"));
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.range.set", "range",
                        String.valueOf(ToolTrace.range(player))), false);
                    return 1;
                })));

        // /bp tool seed [number|off] — the seed brush dabs and tool clicks use; a pinned one repeats their random
        // patterns and %-masks cell for cell (off: each dab or click draws its own)
        tool.then(CommandManager.literal("seed")
            .executes(ctx -> setSeed(ctx, null))
            .then(CommandManager.argument("seed", StringArgumentType.word())
                .suggests((ctx, b) -> net.minecraft.command.CommandSource.suggestMatching(java.util.List.of("off"), b))
                .executes(ctx -> setSeed(ctx, StringArgumentType.getString(ctx, "seed")))));

        // /bp tool tracemask [mask] — WorldEdit's /tracemask: a long-range click stops at the first block
        // the mask matches (none: the first solid block)
        tool.then(CommandManager.literal("tracemask")
            .executes(ctx -> setTraceMask(ctx, null))
            .then(CommandManager.argument("mask", MaskArgumentType.mask())
                .executes(ctx -> setTraceMask(ctx, StringArgumentType.getString(ctx, "mask")))));

        // /bp tool stacker [range] [mask] — WorldEdit's stacker: right click repeats the clicked block
        // out of the clicked face, left click out of the opposite one, into the cells the mask allows
        tool.then(CommandManager.literal("stacker")
            .executes(ctx -> bindStacker(ctx, 10, null))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, ToolEventHandler.MAX_STACK))
                .executes(ctx -> bindStacker(ctx, IntegerArgumentType.getInteger(ctx, "count"), null))
                .then(CommandManager.argument("mask", MaskArgumentType.mask())
                    .executes(ctx -> bindStacker(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        StringArgumentType.getString(ctx, "mask"))))));

        // /bp tool longrangebuild <left> <right> - left/right click build
        tool.then(CommandManager.literal("longrangebuild")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "longrangebuild"))
            .then(CommandManager.argument("leftClick", PatternArgumentType.pattern())
                .then(CommandManager.argument("rightClick", PatternArgumentType.pattern())
                    .executes(ToolCommands::executeLrBuild))));

        // /bp tool symmetry <axes|off> [at=]: brush dabs and editor placements repeated mirrored across x, y, z
        // through the block at at= (the player), plus r2 / r4 copies turned about its vertical axis
        tool.then(CommandManager.literal("symmetry")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "symmetry"))
            .then(OptionsArgument.attach(CommandManager.argument("axes", StringArgumentType.word())
                    .suggests((ctx, b) -> net.minecraft.command.CommandSource.suggestMatching(
                        java.util.List.of("x", "z", "xz", "xyz", "r4", "xzr4", "off"), b)),
                OptionsArgument.AT, ToolCommands::executeSymmetry)));

        // ========== NATURE TOOLS ==========

        // /bp tool tree [type] - tree generator
        tool.then(CommandManager.literal("tree")
            .executes(ctx -> executeTree(ctx, "oak"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> net.minecraft.command.CommandSource.suggestMatching(
                    dev.buildpali.core.logic.generator.tree.TreeWoods.from(net.minecraft.registry.Registries.BLOCK.getIds().stream().map(Object::toString).toList()), builder))
                .executes(ctx -> executeTree(ctx, StringArgumentType.getString(ctx, "type")))));

        // /bp tool deletetree - tree remover
        tool.then(CommandManager.literal("deletetree")
            .executes(ToolCommands::executeDelTree));

        // ========== INFO TOOLS ==========

        // /bp tool blockinfo - block information tool
        tool.then(CommandManager.literal("blockinfo")
            .executes(ToolCommands::executeBlockInfo));

        // Alias: /bp tool inspect
        tool.then(CommandManager.literal("inspect")
            .executes(ToolCommands::executeBlockInfo));

        // ========== CUSTOM BIND ==========

        // Bind a selection tool or a command to the held item type.
        tool.then(CommandManager.literal("bind")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "bind"))
            .then(CommandManager.literal("selection")
                .executes(ctx -> bind(ctx, ToolType.SEL_WAND, ClickType.BOTH, "")))
            .then(CommandManager.literal("command")
                .then(CommandManager.argument("command", StringArgumentType.greedyString())
                    .executes(ToolCommands::executeBind))));

        // /bp tool unbind - alias for none
        tool.then(CommandManager.literal("unbind")
            .executes(ToolCommands::executeToolNone));

        // /bp tool superpickaxe - left click removes the connected blocks of that kind
        // WorldEdit's modes: single (the clicked block), area <r> (that kind of block in the cube
        // around it), recursive <r> (connected, within r); no mode: connected, up to 256 blocks
        for (String name : new String[]{"superpickaxe"}) {
            tool.then(CommandManager.literal(name)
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
        }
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
        ToolEventHandler.bindTool(player.getUuidAsString(), item, type, click, arg);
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
        ToolTrace.setTarget(player, target, off);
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
            if (value.equalsIgnoreCase("off")) {
                SessionEditRunner.pinSeed(id, null);
            } else {
                try {
                    SessionEditRunner.pinSeed(id, Long.parseLong(value));
                } catch (NumberFormatException e) {
                    ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                        BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_seed", "word", value)));
                    return 0;
                }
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
        ToolTrace.setMask(player, mask);
        String now = ToolTrace.mask(player);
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
        ToolEventHandler.ToolBinding tool = ToolEventHandler.getToolBinding(pid, item);
        boolean had = tool != null && !tool.isEmpty();
        ToolEventHandler.unbindTool(pid, item);
        BrushManager brushes = BrushCommandExecutor.getBrushManager();
        had |= brushes.unbindBrush(pid, item) != null;
        had |= brushes.unbindBrush(pid, item + BrushEventHandler.SECONDARY) != null;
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

    private static int executeSelWand(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        ItemStack held = player.getMainHandStack();
        if (!held.isEmpty() && !WandItems.isConfiguredSelWand(held)) {
            return bind(ctx, ToolType.SEL_WAND, ClickType.BOTH, "");
        }
        return SelCommandExecutor.executeWand(ctx);
    }

    private static int executeFarWand(CommandContext<ServerCommandSource> ctx) {
        // the far wand is the wand's shift-click (WandEventHandler)
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.farwand"), false);
        return executeSelWand(ctx);
    }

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
        String left = PatternArgumentType.getPattern(ctx, "leftClick");
        String right = PatternArgumentType.getPattern(ctx, "rightClick");
        int r = bind(ctx, ToolType.BUILD, ClickType.LEFT, left);
        return r == 0 ? 0 : bind(ctx, ToolType.BUILD, ClickType.RIGHT, right);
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
        if (!axes.equals("off") && !axes.matches("(?=.)x?y?z?(r2|r4)?")) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", axes,
                "allowed", "x, y, z, r2, r4 (together: xzr4), off"));
            return 0;
        }
        int[] at = OptionsArgument.at(ctx, o);
        if (at == OptionsArgument.INVALID_POS) return 0;
        var origin = at != null ? dev.buildpali.api.world.BlockPos3i.of(at[0], at[1], at[2])
            : dev.buildpali.api.world.BlockPos3i.of(player.getBlockX(), player.getBlockY(), player.getBlockZ());
        dev.buildpali.core.platform.fabric.v1_21_1.service.SymmetryState.set(player.getUuid(),
            axes.equals("off") ? "" : axes, origin);
        return 1;
    }
}
