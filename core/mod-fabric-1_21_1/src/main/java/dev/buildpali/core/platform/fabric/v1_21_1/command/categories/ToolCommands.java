package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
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

/**
 * Tool commands - manage all WorldEdit-style tools.
 * Structure: /bp tool <subcommand> ...
 *
 * Subcommands:
 * - none: Unbind tool from current item
 * - info: Show tool info for current item
 * - list: List all bound tools
 * - selwand: Selection wand tool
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

        // /bp tool selwand - selection wand
        tool.then(CommandManager.literal("selwand")
            .executes(ToolCommands::executeSelWand));

        // /bp tool farwand - far selection wand (long distance)
        tool.then(CommandManager.literal("farwand")
            .executes(ToolCommands::executeFarWand));

        // /bp tool navwand - navigation wand
        tool.then(CommandManager.literal("navwand")
            .executes(ToolCommands::executeNavWand));

        // ========== BLOCK TOOLS ==========

        // /bp tool repl <block> - block replacer
        tool.then(CommandManager.literal("repl")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "repl"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .executes(ToolCommands::executeRepl)));

        // /bp tool cycler - block state cycler
        tool.then(CommandManager.literal("cycler")
            .executes(ToolCommands::executeCycler));

        // /bp tool flood <block> [range] - flood fill tool
        tool.then(CommandManager.literal("flood")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "flood"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .executes(ctx -> executeFlood(ctx, 5))
                .then(CommandManager.argument("range", IntegerArgumentType.integer(1, 256))
                    .executes(ctx -> executeFlood(ctx, IntegerArgumentType.getInteger(ctx, "range"))))));

        // /bp tool featureplacer <id>, /bp tool structureplacer <id> — FastAsyncWorldEdit's placer tools:
        // a right click puts the vanilla feature in front of the clicked face / the structure in its chunk
        for (String kind : new String[]{"featureplacer", "structureplacer"}) {
            boolean feature = kind.equals("featureplacer");
            tool.then(CommandManager.literal(kind)
                .then(CommandManager.argument("id", net.minecraft.command.argument.IdentifierArgumentType.identifier())
                    .suggests((ctx, builder) -> {
                        try {
                            return net.minecraft.command.CommandSource.suggestIdentifiers(ctx.getSource().getRegistryManager()
                                .get(feature ? net.minecraft.registry.RegistryKeys.CONFIGURED_FEATURE : net.minecraft.registry.RegistryKeys.STRUCTURE).getIds(), builder);
                        } catch (Exception ignored) {
                            return builder.buildFuture();
                        }
                    })
                    .executes(ctx -> bind(ctx, feature ? ToolType.FEATURE : ToolType.STRUCTURE,
                        net.minecraft.command.argument.IdentifierArgumentType.getIdentifier(ctx, "id").toString()))));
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
                    String.valueOf(dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.range(player))), false);
                return 1;
            })
            .then(CommandManager.argument("range", IntegerArgumentType.integer(1, dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.MAX_RANGE))
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayer();
                    if (player == null) return 0;
                    dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.setRange(player, IntegerArgumentType.getInteger(ctx, "range"));
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.range.set", "range",
                        String.valueOf(dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.range(player))), false);
                    return 1;
                })));

        // /bp tool tracemask [mask] — WorldEdit's /tracemask: a long-range click stops at the first block
        // the mask matches (none: the first solid block)
        tool.then(CommandManager.literal("tracemask")
            .executes(ctx -> setTraceMask(ctx, null))
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(ctx -> setTraceMask(ctx, StringArgumentType.getString(ctx, "mask")))));

        // /bp tool stacker [range] [mask] — WorldEdit's stacker: right click repeats the clicked block
        // out of the clicked face, left click out of the opposite one, into the cells the mask allows
        tool.then(CommandManager.literal("stacker")
            .executes(ctx -> bindStacker(ctx, 10, null))
            .then(CommandManager.argument("range", IntegerArgumentType.integer(1, ToolEventHandler.MAX_STACK))
                .executes(ctx -> bindStacker(ctx, IntegerArgumentType.getInteger(ctx, "range"), null))
                .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                    .executes(ctx -> bindStacker(ctx, IntegerArgumentType.getInteger(ctx, "range"),
                        StringArgumentType.getString(ctx, "mask"))))));

        // /bp tool lrbuild <left> <right> - left/right click build
        tool.then(CommandManager.literal("lrbuild")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "lrbuild"))
            .then(CommandManager.argument("leftClick", PatternArgumentType.pattern())
                .then(CommandManager.argument("rightClick", PatternArgumentType.pattern())
                    .executes(ToolCommands::executeLrBuild))));

        // ========== NATURE TOOLS ==========

        // /bp tool tree [type] - tree generator
        tool.then(CommandManager.literal("tree")
            .executes(ctx -> executeTree(ctx, "oak"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    builder.suggest("oak").suggest("birch").suggest("spruce").suggest("jungle")
                        .suggest("acacia").suggest("dark_oak").suggest("cherry").suggest("mangrove")
                        .suggest("big_tree").suggest("random");
                    return builder.buildFuture();
                })
                .executes(ctx -> executeTree(ctx, StringArgumentType.getString(ctx, "type")))));

        // /bp tool deltree - tree remover
        tool.then(CommandManager.literal("deltree")
            .executes(ToolCommands::executeDelTree));

        // ========== INFO TOOLS ==========

        // /bp tool blockinfo - block information tool
        tool.then(CommandManager.literal("blockinfo")
            .executes(ToolCommands::executeBlockInfo));

        // Alias: /bp tool inspect
        tool.then(CommandManager.literal("inspect")
            .executes(ToolCommands::executeBlockInfo));

        // ========== CUSTOM BIND ==========

        // /bp tool bind <command> - bind custom command to tool
        tool.then(CommandManager.literal("bind")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool", "bind"))
            .then(CommandManager.argument("command", StringArgumentType.greedyString())
                .executes(ToolCommands::executeBind)));

        // /bp tool unbind - alias for none
        tool.then(CommandManager.literal("unbind")
            .executes(ToolCommands::executeToolNone));

        // /bp tool superpickaxe (sp) - left click removes the connected blocks of that kind
        // WorldEdit's modes: single (the clicked block), area <r> (that kind of block in the cube
        // around it), recursive <r> (connected, within r); no mode: connected, up to 256 blocks
        for (String name : new String[]{"superpickaxe", "sp"}) {
            tool.then(CommandManager.literal(name)
                .executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, ""))
                .then(CommandManager.literal("single").executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, "single")))
                .then(CommandManager.literal("area")
                    .executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, "area 2"))
                    .then(CommandManager.argument("range", IntegerArgumentType.integer(0, 16))
                        .executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, "area " + IntegerArgumentType.getInteger(ctx, "range")))))
                .then(CommandManager.literal("recursive")
                    .executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, "recursive 5"))
                    .then(CommandManager.argument("range", IntegerArgumentType.integer(0, 64))
                        .executes(ctx -> bind(ctx, ToolType.SUPER_PICKAXE, "recursive " + IntegerArgumentType.getInteger(ctx, "range"))))));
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
        dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.Target target =
            dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.target(player);
        if (mode != null) {
            try {
                target = dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.Target.valueOf(mode.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.tool.target.unknown", "mode", mode));
                return 0;
            }
        }
        int off = offset != null ? offset : dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.offset(player);
        dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.setTarget(player, target, off);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.target.set", "mode", target.name().toLowerCase(Locale.ROOT),
            "offset", String.valueOf(off)), false);
        return 1;
    }

    private static int setTraceMask(CommandContext<ServerCommandSource> ctx, String mask) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        if (mask != null && !mask.isBlank()) {
            try {
                dev.buildpali.core.logic.edit.mask.MaskParser.parse(mask.trim());
            } catch (RuntimeException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid mask: " + e.getMessage()));
                return 0;
            }
        }
        dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.setMask(player, mask);
        String now = dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace.mask(player);
        player.sendMessage(now == null
            ? BuildPaliCoreFabricMod.msg("msg.tool.tracemask.cleared")
            : BuildPaliCoreFabricMod.msg("msg.tool.tracemask.set", "mask", now), false);
        return 1;
    }

    private static int bindStacker(CommandContext<ServerCommandSource> ctx, int range, String mask) {
        if (mask != null && !mask.isBlank()) {
            try {
                dev.buildpali.core.logic.edit.mask.MaskParser.parse(mask.trim());
            } catch (RuntimeException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid mask: " + e.getMessage()));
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

    /** Runs another /bp command as the player (the wands are handed out by /bp sel wand). */
    private static int runAsPlayer(CommandContext<ServerCommandSource> ctx, String command) {
        ctx.getSource().getServer().getCommandManager().executeWithPrefix(ctx.getSource(), command);
        return Command.SINGLE_SUCCESS;
    }

    // ========== Tool Management ==========

    private static int executeToolNone(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String item = heldItemId(player);
        if (item == null) return 0;
        ToolEventHandler.unbindTool(player.getUuidAsString(), item);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.unbound", "click", "both", "item", item), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeToolInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String item = heldItemId(player);
        if (item == null) return 0;
        ToolEventHandler.ToolBinding b = ToolEventHandler.getToolBinding(player.getUuidAsString(), item);
        if (b == null || b.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.binding.none", "item", item), false);
        } else {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.binding", "item", item,
                "left", describe(b.leftClick, b.leftArg), "right", describe(b.rightClick, b.rightArg)), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int executeToolList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Map<String, ToolEventHandler.ToolBinding> all = ToolEventHandler.getPlayerBindings(player.getUuidAsString());
        if (all.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.list.empty"), false);
            return Command.SINGLE_SUCCESS;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.list.header", "count", String.valueOf(all.size())), false);
        for (Map.Entry<String, ToolEventHandler.ToolBinding> e : all.entrySet()) {
            ToolEventHandler.ToolBinding b = e.getValue();
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.list.entry", "item", e.getKey(),
                "left", describe(b.leftClick, b.leftArg), "right", describe(b.rightClick, b.rightArg)), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    // ========== Selection Tools ==========

    private static int executeSelWand(CommandContext<ServerCommandSource> ctx) {
        return runAsPlayer(ctx, "/bp sel wand");
    }

    private static int executeFarWand(CommandContext<ServerCommandSource> ctx) {
        // the far wand is the wand's shift-click (WandEventHandler)
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.farwand"), false);
        return runAsPlayer(ctx, "/bp sel wand");
    }

    private static int executeNavWand(CommandContext<ServerCommandSource> ctx) {
        // the compass is the navigation wand (CompassEventHandler: left = jumpto, right = thru)
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        if (!player.getMainHandStack().isOf(Items.COMPASS)) player.giveItemStack(new ItemStack(Items.COMPASS));
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.navwand"), false);
        return Command.SINGLE_SUCCESS;
    }

    // ========== Block Tools ==========

    private static int executeRepl(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.REPL, ClickType.BOTH, PatternArgumentType.getPattern(ctx, "block"));
    }

    private static int executeCycler(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.CYCLER, "");
    }

    private static int executeFlood(CommandContext<ServerCommandSource> ctx, int range) {
        return bind(ctx, ToolType.FLOOD, PatternArgumentType.getPattern(ctx, "block") + " " + range);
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
}
