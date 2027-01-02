package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandExecutionHelper;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler.inTurn;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.AxisArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.ShareClipboardHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import java.util.Map;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;

/**
 * Clipboard commands with full argument support.
 * Structure: /bp clipboard <subcommand> ...
 *
 * Subcommands:
 * - copy, cut: Copy/cut selection to clipboard (copy accepts lazy=true)
 * - paste: Paste clipboard
 * - rotate, flip, scale: Transform clipboard
 * - apply: Apply hollow shell or center mark to clipboard
 * - clear, info, share: Clear, inspect, or share active clipboard
 */
public final class ClipCommands {
    private ClipCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> clip = CommandManager.literal("clipboard")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.clipboard", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "clipboard"));

        // ========== BASIC CLIPBOARD OPERATIONS ==========

        // /bp clipboard copy [entities=off|decor|all|-e] [biomes=true|-b] [lazy=true] [mask=]
        clip.then(OptionsArgument.attach(CommandManager.literal("copy"),
            OptionsArgument.declare("entities", CommandOptions.Kind.VALUE, "lazy", CommandOptions.Kind.BOOLEAN,
                "biomes", CommandOptions.Kind.BOOLEAN, "mask", CommandOptions.Kind.VALUE),
            Map.of("entities", new String[]{"off", "decor", "all"}),
            (ctx, o) -> {
                if (o.flag("lazy")) {
                    if (o.flag("biomes")) {
                        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.not_together", "word", "lazy, biomes"));
                        return 0;
                    }
                    var player = ctx.getSource().getPlayer();
                    if (player == null) return 0;
                    String mask = o.value("mask", null);
                    if (mask != null && CommandExecutionHelper.prepareMask(ctx.getSource(), mask) == null) return 0;
                    int n = ClipboardEngine.lazyCopy(player, mask == null ? null : MaskParser.parse(mask));
                    if (n == ClipboardEngine.ERR_TOO_LARGE) {
                        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
                        return 0;
                    }
                    if (n < 0) {
                        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                        return 0;
                    }
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clipboard.lazycopied", "count", String.valueOf(n)), false);
                    return 1;
                }
                return BasicClipboardActionHandler.executeCopy(ctx, o);
            }));

        // /bp clipboard cut [entities=off|decor|all|-e] [biomes=true|-b] [mask=] [fill=]
        clip.then(OptionsArgument.attach(CommandManager.literal("cut"),
            OptionsArgument.declare("entities", CommandOptions.Kind.VALUE, "mask", CommandOptions.Kind.VALUE,
                "biomes", CommandOptions.Kind.BOOLEAN, "fill", CommandOptions.Kind.VALUE),
            Map.of("entities", new String[]{"off", "decor", "all"}),
            BasicClipboardActionHandler::executeCut));

        // /bp clipboard paste [skipair=true|-a] [origin=true|-o] [corner=true] [moveselection=true|-s] [selectonly=true] [biomes=true|-b] [mask=] [at=]
        clip.then(OptionsArgument.attach(CommandManager.literal("paste"),
            BasicClipboardActionHandler.PASTE_OPTIONS,
            (ctx, o) -> BasicClipboardActionHandler.executePaste(ctx, o)));

        // ========== CLIPBOARD TRANSFORMATION ==========

        clip.then(CommandManager.literal("rotate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clipboard", "rotate"))
            .then(CommandManager.argument("angle", IntegerArgumentType.integer(-360, 360))
                .suggests((ctx, builder) -> {
                    builder.suggest("90").suggest("180").suggest("270").suggest("-90");
                    return builder.buildFuture();
                })
                .executes(ctx -> inTurn(ctx, c -> BasicClipboardActionHandler.executeRotate(ctx, "y")))
                .then(CommandManager.argument("axis", AxisArgumentType.axis())
                    .executes(ctx -> inTurn(ctx, c -> BasicClipboardActionHandler.executeRotate(ctx, AxisArgumentType.getAxis(ctx, "axis")))))));

        clip.then(CommandManager.literal("flip")
            .executes(ctx -> {
                String axis = AxisArgumentType.look(ctx);   // where the player looks now, not when its turn comes
                return inTurn(ctx, c -> BasicClipboardActionHandler.executeFlip(ctx, axis));
            })
            .then(CommandManager.argument("axis", AxisArgumentType.axis())
                .executes(ctx -> inTurn(ctx, c -> BasicClipboardActionHandler.executeFlip(ctx, AxisArgumentType.getAxis(ctx, "axis"))))));

        // /bp clipboard scale <factor> — 0.25..4, nearest block (Axiom's Rotate/Scale Placement)
        clip.then(CommandManager.literal("scale")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clipboard", "scale"))
            .then(CommandManager.argument("factor", DoubleArgumentType.doubleArg(0.25, 4.0))
                .suggests((ctx, builder) -> {
                    builder.suggest("0.5").suggest("2").suggest("3");
                    return builder.buildFuture();
                })
                .executes(ctx -> inTurn(ctx, BasicClipboardActionHandler::executeScale))));

        // ========== CLIPBOARD INFO/MANAGEMENT ==========

        clip.then(CommandManager.literal("clear")
            .executes(ctx -> inTurn(ctx, BasicClipboardActionHandler::executeClear)));

        clip.then(CommandManager.literal("info")
            .executes(ctx -> inTurn(ctx, BasicClipboardActionHandler::executeInfo)));

        // ========== CLIPBOARD APPLY ==========

        clip.then(CommandManager.literal("apply")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clipboard", "apply"))
            .then(CommandManager.literal("hollow")
                .executes(ctx -> inTurn(ctx, c -> BasicClipboardActionHandler.executeApplyHollow(ctx, 1)))
                .then(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 10))
                    .executes(ctx -> inTurn(ctx, c -> BasicClipboardActionHandler.executeApplyHollow(ctx, IntegerArgumentType.getInteger(ctx, "thickness"))))))
            .then(CommandManager.literal("center")
                .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .executes(ctx -> inTurn(ctx, BasicClipboardActionHandler::executeApplyCenter)))));

        // ========== CLIPBOARD SHARE ==========

        clip.then(CommandManager.literal("share")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clipboard", "share"))
            .then(CommandManager.argument("target", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    MinecraftServer server = ctx.getSource().getServer();
                    if (server != null) {
                        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                            builder.suggest(p.getName().getString());
                        }
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> inTurn(ctx, c -> ShareClipboardHandler.executeShare(ctx,
                    StringArgumentType.getString(ctx, "target"))))));

        clip.then(CommandManager.literal("received")
            .executes(ctx -> inTurn(ctx, c -> ShareClipboardHandler.executeListReceived(ctx)))
            .then(CommandManager.argument("index", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                .executes(ctx -> inTurn(ctx, c -> ShareClipboardHandler.executeTakeReceived(ctx,
                    com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index"))))));

        parent.then(clip);
    }
}