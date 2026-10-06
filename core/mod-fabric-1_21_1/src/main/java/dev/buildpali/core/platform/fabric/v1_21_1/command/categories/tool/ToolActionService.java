package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.tool;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler.ClickType;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler.ToolType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Locale;

/**
 * Service for binding, configuring, and inspecting player tools and raycast trace parameters.
 */
public final class ToolActionService {

    private ToolActionService() {}

    /** Id of the item in the player's main hand, or null (and a message) when it is empty. */
    public static String heldItemId(ServerPlayerEntity player) {
        ItemStack held = player.getMainHandStack();
        if (held.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.no_item"), false);
            return null;
        }
        return Registries.ITEM.getId(held.getItem()).toString();
    }

    public static int bind(CommandContext<ServerCommandSource> ctx, ToolType type, String arg) {
        return bind(ctx, type, ToolEventHandler.getDefaultClickType(type), arg);
    }

    public static int bind(CommandContext<ServerCommandSource> ctx, ToolType type, ClickType click, String arg) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String item = heldItemId(player);
        if (item == null) return 0;
        ToolEventHandler.bindTool(player.getUuidAsString(), item, type, click, arg);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.bound",
                "tool", toolName(type, arg), "item", item, "click", click.name().toLowerCase(Locale.ROOT)), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setTarget(CommandContext<ServerCommandSource> ctx, String mode, Integer offset) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        ToolTrace.Target target = ToolTrace.target(player);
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

    public static int setTraceMask(CommandContext<ServerCommandSource> ctx, String mask) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        if (mask != null && !mask.isBlank()) {
            try {
                MaskParser.parse(mask.trim());
            } catch (RuntimeException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e.getMessage())));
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

    public static int bindStacker(CommandContext<ServerCommandSource> ctx, int range, String mask) {
        if (mask != null && !mask.isBlank()) {
            try {
                MaskParser.parse(mask.trim());
            } catch (RuntimeException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e.getMessage())));
                return 0;
            }
        }
        return bind(ctx, ToolType.STACK, mask == null || mask.isBlank() ? String.valueOf(range) : range + " " + mask.trim());
    }

    public static String toolName(ToolType type, String arg) {
        String name = type.name().toLowerCase(Locale.ROOT);
        return arg == null || arg.isBlank() ? name : name + " " + arg;
    }

    public static String describe(ToolType type, String arg) {
        return type == ToolType.NONE ? "-" : toolName(type, arg);
    }

    /** Runs another /bp command as the player (e.g. wands handed out by /bp sel wand). */
    public static int runAsPlayer(CommandContext<ServerCommandSource> ctx, String command) {
        ctx.getSource().getServer().getCommandManager().executeWithPrefix(ctx.getSource(), command);
        return Command.SINGLE_SUCCESS;
    }
}
