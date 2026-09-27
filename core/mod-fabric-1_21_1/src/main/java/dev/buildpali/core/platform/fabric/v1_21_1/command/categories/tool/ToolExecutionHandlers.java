package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.tool;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler.ClickType;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler.ToolType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.tool.ToolActionService.*;

/**
 * Handlers for executing tool management, selection, block, nature, and info commands.
 */
public final class ToolExecutionHandlers {

    private ToolExecutionHandlers() {}

    // ========== Tool Management ==========

    public static int executeToolNone(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String item = heldItemId(player);
        if (item == null) return 0;
        ToolEventHandler.unbindTool(player.getUuidAsString(), item);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.unbound", "click", "both", "item", item), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeToolInfo(CommandContext<ServerCommandSource> ctx) {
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

    public static int executeToolList(CommandContext<ServerCommandSource> ctx) {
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

    public static int executeSelWand(CommandContext<ServerCommandSource> ctx) {
        return runAsPlayer(ctx, "/bp sel wand");
    }

    public static int executeFarWand(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.farwand"), false);
        return runAsPlayer(ctx, "/bp sel wand");
    }

    public static int executeNavWand(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        if (!player.getMainHandStack().isOf(Items.COMPASS)) player.giveItemStack(new ItemStack(Items.COMPASS));
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.navwand"), false);
        return Command.SINGLE_SUCCESS;
    }

    // ========== Block Tools ==========

    public static int executeRepl(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.REPL, ClickType.BOTH, PatternArgumentType.getPattern(ctx, "block"));
    }

    public static int executeCycler(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.CYCLER, "");
    }

    public static int executeFlood(CommandContext<ServerCommandSource> ctx, int range) {
        return bind(ctx, ToolType.FLOOD, PatternArgumentType.getPattern(ctx, "block") + " " + range);
    }

    public static int executeLrBuild(CommandContext<ServerCommandSource> ctx) {
        String left = PatternArgumentType.getPattern(ctx, "leftClick");
        String right = PatternArgumentType.getPattern(ctx, "rightClick");
        int r = bind(ctx, ToolType.BUILD, ClickType.LEFT, left);
        return r == 0 ? 0 : bind(ctx, ToolType.BUILD, ClickType.RIGHT, right);
    }

    // ========== Nature Tools ==========

    public static int executeTree(CommandContext<ServerCommandSource> ctx, String type) {
        return bind(ctx, ToolType.TREE, "oak".equals(type) ? "" : type);
    }

    public static int executeDelTree(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.DELTREE, "");
    }

    // ========== Info Tools ==========

    public static int executeBlockInfo(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.INFO, "");
    }

    // ========== Custom Bind ==========

    public static int executeBind(CommandContext<ServerCommandSource> ctx) {
        return bind(ctx, ToolType.COMMAND, StringArgumentType.getString(ctx, "command"));
    }
}
