package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.NamedSlotClipboardHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.ShareClipboardHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;

/**
 * Clipboard commands with full argument support.
 * Structure: /bp clip <subcommand> ...
 *
 * Subcommands:
 * - copy, cut: Copy/cut selection to clipboard
 * - paste: Paste clipboard
 * - rotate, flip: Transform clipboard
 * - clear: Clear clipboard
 * - info: Show clipboard info
 * - history: Clipboard history management (list, undo, redo, slot)
 * - schematic: Save/load clipboard (alias for /bp schem)
 */
public final class ClipCommands {
    private ClipCommands() {}

    private static final String[] DIRECTIONS = {"north", "south", "east", "west", "up", "down", "me"};

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> clip = CommandManager.literal("clip")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.clip", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "clip"));

        // ========== BASIC CLIPBOARD OPERATIONS ==========

        clip.then(CommandManager.literal("copy")
            .executes(BasicClipboardActionHandler::executeCopy)
            .then(CommandManager.literal("-e")
                .executes(ctx -> BasicClipboardActionHandler.executeCopyWithOptions(ctx, true, false)))
            .then(CommandManager.literal("-b")
                .executes(ctx -> BasicClipboardActionHandler.executeCopyWithOptions(ctx, false, true)))
            .then(CommandManager.literal("-eb")
                .executes(ctx -> BasicClipboardActionHandler.executeCopyWithOptions(ctx, true, true))));

        // /bp clip lazycopy — FastAsyncWorldEdit's //lazycopy: the selection by reference; each paste reads it as it is then
        clip.then(CommandManager.literal("lazycopy")
            .executes(ctx -> {
                var player = ctx.getSource().getPlayer();
                if (player == null) return 0;
                int n = ClipboardEngine.lazyCopy(player);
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
            }));

        clip.then(CommandManager.literal("cut")
            .executes(BasicClipboardActionHandler::executeCut)
            .then(CommandManager.literal("-e")
                .executes(ctx -> BasicClipboardActionHandler.executeCutWithOptions(ctx, true, false)))
            .then(CommandManager.literal("-b")
                .executes(ctx -> BasicClipboardActionHandler.executeCutWithOptions(ctx, false, true))));

        clip.then(CommandManager.literal("paste")
            .executes(ctx -> BasicClipboardActionHandler.executePaste(ctx, false, false, false))
            .then(CommandManager.literal("-a")
                .executes(ctx -> BasicClipboardActionHandler.executePaste(ctx, true, false, false))
                .then(CommandManager.literal("-o")
                    .executes(ctx -> BasicClipboardActionHandler.executePaste(ctx, true, true, false))
                    .then(CommandManager.literal("-s")
                        .executes(ctx -> BasicClipboardActionHandler.executePaste(ctx, true, true, true)))))
            .then(CommandManager.literal("-o")
                .executes(ctx -> BasicClipboardActionHandler.executePaste(ctx, false, true, false))
                .then(CommandManager.literal("-a")
                    .executes(ctx -> BasicClipboardActionHandler.executePaste(ctx, true, true, false))))
            .then(CommandManager.literal("-s")
                .executes(ctx -> BasicClipboardActionHandler.executePaste(ctx, false, false, true)))
            .then(CommandManager.literal("-n")
                .executes(BasicClipboardActionHandler::executePasteNoUndo)));

        // ========== CLIPBOARD TRANSFORMATION ==========

        clip.then(CommandManager.literal("rotate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "rotate"))
            .then(CommandManager.argument("angle", IntegerArgumentType.integer(-360, 360))
                .suggests((ctx, builder) -> {
                    builder.suggest("90").suggest("180").suggest("270").suggest("-90");
                    return builder.buildFuture();
                })
                .executes(ctx -> BasicClipboardActionHandler.executeRotate(ctx, "y"))
                .then(CommandManager.argument("axis", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        builder.suggest("x").suggest("y").suggest("z");
                        return builder.buildFuture();
                    })
                    .executes(ctx -> BasicClipboardActionHandler.executeRotate(ctx, StringArgumentType.getString(ctx, "axis"))))));

        clip.then(CommandManager.literal("flip")
            .executes(ctx -> BasicClipboardActionHandler.executeFlip(ctx, "me"))
            .then(CommandManager.argument("direction", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String dir : DIRECTIONS) builder.suggest(dir);
                    return builder.buildFuture();
                })
                .executes(ctx -> BasicClipboardActionHandler.executeFlip(ctx, StringArgumentType.getString(ctx, "direction")))));

        // /bp clip scale <factor> — 0.25..4, nearest block (Axiom's Rotate/Scale Placement)
        clip.then(CommandManager.literal("scale")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "scale"))
            .then(CommandManager.argument("factor", DoubleArgumentType.doubleArg(0.25, 4.0))
                .suggests((ctx, builder) -> {
                    builder.suggest("0.5").suggest("2").suggest("3");
                    return builder.buildFuture();
                })
                .executes(BasicClipboardActionHandler::executeScale)));

        // ========== CLIPBOARD INFO/MANAGEMENT ==========

        clip.then(CommandManager.literal("clear")
            .executes(BasicClipboardActionHandler::executeClear));

        clip.then(CommandManager.literal("info")
            .executes(BasicClipboardActionHandler::executeInfo));

        // ========== CLIPBOARD HISTORY ==========

        clip.then(CommandManager.literal("history")
            .executes(BasicClipboardActionHandler::executeHistoryList)
            .then(CommandManager.literal("list")
                .executes(BasicClipboardActionHandler::executeHistoryList))
            .then(CommandManager.literal("undo")
                .executes(BasicClipboardActionHandler::executeHistoryUndo))
            .then(CommandManager.literal("redo")
                .executes(BasicClipboardActionHandler::executeHistoryRedo))
            .then(CommandManager.literal("slot")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "history slot"))
                .then(CommandManager.argument("index", IntegerArgumentType.integer(0, 9))
                    .executes(BasicClipboardActionHandler::executeHistorySlot)))
            .then(CommandManager.literal("clear")
                .executes(BasicClipboardActionHandler::executeHistoryClear)));

        // ========== CLIPBOARD APPLY ==========

        clip.then(CommandManager.literal("apply")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "apply"))
            .then(CommandManager.literal("hollow")
                .executes(ctx -> BasicClipboardActionHandler.executeApplyHollow(ctx, 1))
                .then(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 10))
                    .executes(ctx -> BasicClipboardActionHandler.executeApplyHollow(ctx, IntegerArgumentType.getInteger(ctx, "thickness")))))
            .then(CommandManager.literal("center")
                .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .executes(BasicClipboardActionHandler::executeApplyCenter))));

        // ========== NAMED CLIPBOARD SLOTS ==========

        clip.then(CommandManager.literal("save")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "save"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> NamedSlotClipboardHandler.executeSaveSlot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        clip.then(CommandManager.literal("load")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "load"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(NamedSlotClipboardHandler::suggestSlotNames)
                .executes(ctx -> NamedSlotClipboardHandler.executeLoadSlot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        clip.then(CommandManager.literal("slots")
            .executes(NamedSlotClipboardHandler::executeListSlots));

        clip.then(CommandManager.literal("delete")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "delete"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(NamedSlotClipboardHandler::suggestSlotNames)
                .executes(ctx -> NamedSlotClipboardHandler.executeDeleteSlot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        // ========== CLIPBOARD SHARE ==========

        clip.then(CommandManager.literal("share")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "share"))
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
                .executes(ctx -> ShareClipboardHandler.executeShare(ctx,
                    StringArgumentType.getString(ctx, "target")))));

        parent.then(clip);
    }
}