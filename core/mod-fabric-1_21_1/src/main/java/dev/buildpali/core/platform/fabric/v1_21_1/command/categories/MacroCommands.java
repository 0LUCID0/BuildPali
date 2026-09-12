package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRecursionGuard;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import dev.buildpali.core.platform.fabric.v1_21_1.service.MacroService;

import java.util.List;

/**
 * 매크로 명령어 카테고리
 * 명령어 시퀀스를 녹화하고 재생할 수 있습니다.
 *
 * 명령어:
 * - /bp macro record <name> : 녹화 시작
 * - /bp macro stop : 녹화 중지 및 저장
 * - /bp macro play <name> : 매크로 재생
 * - /bp macro list : 매크로 목록
 * - /bp macro delete <name> : 매크로 삭제
 * - /bp macro info <name> : 매크로 정보
 * - /bp macro cancel : 녹화 취소
 */
public final class MacroCommands {
    private MacroCommands() {}

    private static final SuggestionProvider<ServerCommandSource> MACRO_SUGGESTIONS = (ctx, builder) -> {
        try {
            ServerPlayerEntity player = ctx.getSource().getPlayer();
            if (player != null) {
                MacroService.getInstance().listMacros(player.getUuidAsString())
                    .forEach(name -> builder.suggest(name.replace("[G] ", "")));
            }
        } catch (Exception ignored) {}
        return builder.buildFuture();
    };

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> macro = CommandManager.literal("macro")
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "macro"));

        // /bp macro record <name>
        macro.then(CommandManager.literal("record")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "macro", "record"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(MacroCommands::executeRecord)
            )
        );

        // /bp macro stop
        macro.then(CommandManager.literal("stop")
            .executes(MacroCommands::executeStop)
        );

        // /bp macro cancel
        macro.then(CommandManager.literal("cancel")
            .executes(MacroCommands::executeCancel)
        );

        // /bp macro play <name>
        macro.then(CommandManager.literal("play")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "macro", "play"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(MACRO_SUGGESTIONS)
                .executes(MacroCommands::executePlay)
            )
        );

        // /bp macro list
        macro.then(CommandManager.literal("list")
            .executes(MacroCommands::executeList)
        );

        // /bp macro delete <name>
        macro.then(CommandManager.literal("delete")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "macro", "delete"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(MACRO_SUGGESTIONS)
                .executes(MacroCommands::executeDelete)
            )
        );

        // /bp macro info <name>
        macro.then(CommandManager.literal("info")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "macro", "info"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(MACRO_SUGGESTIONS)
                .executes(MacroCommands::executeInfo)
            )
        );

        // /bp macro root <name> - mounts macro as root slash command (/name and //name)
        macro.then(CommandManager.literal("root")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "macro", "root"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(MACRO_SUGGESTIONS)
                .executes(MacroCommands::executeRootMount)
            )
        );

        // /bp macro unroot <name> - unmounts root slash command
        macro.then(CommandManager.literal("unroot")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "macro", "unroot"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(MACRO_SUGGESTIONS)
                .executes(MacroCommands::executeRootUnmount)
            )
        );

        parent.then(macro);
    }

    private static int executeRecord(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String name = StringArgumentType.getString(ctx, "name");
        String playerId = player.getUuidAsString();
        MacroService service = MacroService.getInstance();

        if (service.isRecording(playerId)) {
            String current = service.getRecordingName(playerId);
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.already_recording", "name", current), false);
            return 0;
        }

        if (service.startRecording(playerId, name)) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.recording.start", "name", name), false);
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.recording.hint"), false);
            return 1;
        }

        return 0;
    }

    private static int executeStop(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String playerId = player.getUuidAsString();
        MacroService service = MacroService.getInstance();

        if (!service.isRecording(playerId)) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.not_recording"), false);
            return 0;
        }

        String name = service.getRecordingName(playerId);
        int count = service.stopRecording(playerId);

        CommandUtils.syncCommandTree(player);

        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.recording.stop",
            "name", name, "count", String.valueOf(count)), false);
        return 1;
    }

    private static int executeCancel(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String playerId = player.getUuidAsString();
        MacroService service = MacroService.getInstance();

        if (!service.isRecording(playerId)) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.not_recording"), false);
            return 0;
        }

        service.cancelRecording(playerId);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.recording.cancel"), false);
        return 1;
    }

    private static int executePlay(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        if (!CommandRecursionGuard.checkAndPush()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.recursion_limit",
                "max", String.valueOf(CommandRecursionGuard.MAX_DEPTH)), false);
            return 0;
        }

        String name = StringArgumentType.getString(ctx, "name");
        String playerId = player.getUuidAsString();
        MacroService service = MacroService.getInstance();

        List<String> commands = service.getMacro(playerId, name);
        if (commands == null || commands.isEmpty()) {
            CommandRecursionGuard.pop();
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.not_found", "name", name), false);
            return 0;
        }

        HistoryService histSvc = CommandServices.getHistoryService();
        if (histSvc != null) {
            histSvc.startCompound(playerId, "Macro: " + name);
        }

        try {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.play.start",
                "name", name, "count", String.valueOf(commands.size())), false);

            var server = ctx.getSource().getServer();
            for (String command : commands) {
                try {
                    String fullCommand = command.startsWith("/") ? command.substring(1) : command;
                    if (!fullCommand.startsWith("bp ")) {
                        fullCommand = "bp " + fullCommand;
                    }
                    server.getCommandManager().executeWithPrefix(ctx.getSource(), "/" + fullCommand);
                } catch (Exception e) {
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.play.error",
                        "command", command, "error", e.getMessage()), false);
                }
            }

            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.play.complete", "name", name), false);
            return 1;
        } finally {
            if (histSvc != null) {
                histSvc.endCompound(playerId);
            }
            CommandRecursionGuard.pop();
        }
    }

    private static int executeList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String playerId = player.getUuidAsString();
        MacroService service = MacroService.getInstance();

        var macros = service.listMacros(playerId);
        if (macros.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.list.empty"), false);
            return 1;
        }

        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.list.header",
            "count", String.valueOf(macros.size())), false);

        for (String name : macros) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.list.entry", "name", name), false);
        }
        return 1;
    }

    private static int executeDelete(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String name = StringArgumentType.getString(ctx, "name");
        String playerId = player.getUuidAsString();
        MacroService service = MacroService.getInstance();

        if (service.deleteMacro(playerId, name)) {
            var server = ctx.getSource().getServer();
            if (server != null) {
                DynamicRootCommandManager.unregisterRoot(server.getCommandManager().getDispatcher(), server, name);
            }
            CommandUtils.syncCommandTree(player);
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.deleted", "name", name), false);
            return 1;
        } else {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.not_found", "name", name), false);
            return 0;
        }
    }

    private static int executeRootMount(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String name = StringArgumentType.getString(ctx, "name");
        String playerId = player.getUuidAsString();
        MacroService service = MacroService.getInstance();
        List<String> commands = service.getMacro(playerId, name);
        if (commands == null || commands.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.not_found", "name", name), false);
            return 0;
        }

        var server = ctx.getSource().getServer();
        var dispatcher = server.getCommandManager().getDispatcher();
        boolean success = DynamicRootCommandManager.registerRoot(dispatcher, server, name, "bp macro play " + name, playerId, true);
        if (success) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.root.mounted", "name", name), false);
            return 1;
        } else {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("alias.root.failed", "name", name));
            return 0;
        }
    }

    private static int executeRootUnmount(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        var server = ctx.getSource().getServer();
        var dispatcher = server.getCommandManager().getDispatcher();
        boolean success = DynamicRootCommandManager.unregisterRoot(dispatcher, server, name);
        if (success) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.root.unmounted", "name", name), false);
            return 1;
        } else {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("alias.root.not_found", "name", name));
            return 0;
        }
    }

    private static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String name = StringArgumentType.getString(ctx, "name");
        String playerId = player.getUuidAsString();
        MacroService service = MacroService.getInstance();

        var info = service.getMacroInfo(playerId, name);
        if (info == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.not_found", "name", name), false);
            return 0;
        }

        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.info.header", "name", name), false);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.info.count",
            "count", String.valueOf(info.commandCount())), false);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.info.global",
            "status", info.isGlobal() ? "Yes" : "No"), false);   // the key says {status}

        // 처음 5개 명령어 표시
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.commands_header"), false);
        int limit = Math.min(5, info.commands().size());
        for (int idx = 0; idx < limit; idx++) {
            final int lineNum = idx + 1;
            final String cmd = info.commands().get(idx);
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.command_line",
                "lineNum", String.valueOf(lineNum), "cmd", cmd), false);
        }
        if (info.commands().size() > 5) {
            final int more = info.commands().size() - 5;
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.macro.more",
                "more", String.valueOf(more)), false);
        }

        return 1;
    }
}

