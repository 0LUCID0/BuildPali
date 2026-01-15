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
 */
public final class ToolCommands {
    private ToolCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> tool = CommandManager.literal("tool")
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "tool"));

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

        // Register the tool category
        parent.then(tool);
    }

    // ========== Tool Management ==========

    private static int executeToolNone(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool none");
    }

    private static int executeToolInfo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool info");
    }

    private static int executeToolList(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool list");
    }

    // ========== Selection Tools ==========

    private static int executeSelWand(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool selwand");
    }

    private static int executeFarWand(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool farwand");
    }

    private static int executeNavWand(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool navwand");
    }

    // ========== Block Tools ==========

    private static int executeRepl(CommandContext<ServerCommandSource> ctx) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool repl " + block);
    }

    private static int executeCycler(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool cycler");
    }

    private static int executeFlood(CommandContext<ServerCommandSource> ctx, int range) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool flood " + block + " " + range);
    }

    private static int executeLrBuild(CommandContext<ServerCommandSource> ctx) {
        String left = PatternArgumentType.getPattern(ctx, "leftClick");
        String right = PatternArgumentType.getPattern(ctx, "rightClick");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool lrbuild " + left + " " + right);
    }

    // ========== Nature Tools ==========

    private static int executeTree(CommandContext<ServerCommandSource> ctx, String type) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool tree " + type);
    }

    private static int executeDelTree(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool deltree");
    }

    // ========== Info Tools ==========

    private static int executeBlockInfo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool info");
    }

    // ========== Custom Bind ==========

    private static int executeBind(CommandContext<ServerCommandSource> ctx) {
        String command = StringArgumentType.getString(ctx, "command");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "tool bind " + command);
    }
}
