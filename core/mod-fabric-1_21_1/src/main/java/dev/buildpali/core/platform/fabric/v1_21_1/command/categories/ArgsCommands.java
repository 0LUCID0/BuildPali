package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import com.mojang.brigadier.Command;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;

import java.util.Map;

// ArgsCommands: manage per-player and global argument shortcuts (list/add/remove/info/clear)
// See ArgsService for storage and behavior.
/**
 * Registers /bp custom arguments, where players and admins add, list and remove the named $variables that commands can use.
 */
public final class ArgsCommands {
    private ArgsCommands() {}

    private static final SuggestionProvider<ServerCommandSource> ARG_SUGGESTIONS = (ctx, builder) -> {
        try {
            ServerPlayerEntity player = ctx.getSource().getPlayer();
            if (player != null) {
                ArgsService.getInstance().listArgs(player.getUuidAsString())
                    .keySet().forEach(builder::suggest);
            }
        } catch (Exception ignored) {}
        return builder.buildFuture();
    };

    private static final SuggestionProvider<ServerCommandSource> GLOBAL_ARG_SUGGESTIONS = (ctx, builder) -> {
        ArgsService.getInstance().listGlobalArgs().keySet().forEach(builder::suggest);
        return builder.buildFuture();
    };

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        assert dispatcher != null;
        LiteralArgumentBuilder<ServerCommandSource> args = CommandManager.literal("arguments")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "custom arguments"));

        // /bp custom arguments add <name> <value>
        args.then(CommandManager.literal("add")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "custom arguments", "add"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "custom arguments", "add"))
                .then(CommandManager.argument("value", StringArgumentType.greedyString())
                    .executes(ArgsCommands::executeAdd)
                )
            )
        );

        // /bp custom arguments delete <name>
        args.then(CommandManager.literal("delete")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "custom arguments", "delete"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(ARG_SUGGESTIONS)
                .executes(ArgsCommands::executeRemove)
            )
        );

        // /bp args list
        args.then(CommandManager.literal("list")
            .executes(ArgsCommands::executeList)
        );

        // /bp custom arguments info <name>
        args.then(CommandManager.literal("info")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "custom arguments", "info"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(ARG_SUGGESTIONS)
                .executes(ArgsCommands::executeInfo)
            )
        );

        // /bp args clear
        args.then(CommandManager.literal("clear")
            .executes(ArgsCommands::executeClear)
        );

        // /bp args global ...
        LiteralArgumentBuilder<ServerCommandSource> global = CommandManager.literal("global")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.args.global", 2)); // permission-node or OP fallback

        // /bp args global add <name> <value>
        global.then(CommandManager.literal("add")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .then(CommandManager.argument("value", StringArgumentType.greedyString())
                    .executes(ArgsCommands::executeGlobalAdd)
                )
            )
        );

        // /bp args global delete <name>
        global.then(CommandManager.literal("delete")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests(GLOBAL_ARG_SUGGESTIONS)
                .executes(ArgsCommands::executeGlobalRemove)
            )
        );

        // /bp args global list
        global.then(CommandManager.literal("list")
            .executes(ArgsCommands::executeGlobalList)
        );

        args.then(global);
        parent.then(args);
    }

    /** Whether a variable may be called {@code name}; tells the source why not. */
    private static boolean mayDeclare(ServerCommandSource source, String name) {
        try {
            ValueTemplate.requireFree(name);
            return true;
        } catch (InputException refused) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", refused));
            return false;
        }
    }

    private static int executeAdd(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String name = StringArgumentType.getString(ctx, "name");
        String value = StringArgumentType.getString(ctx, "value");
        String playerId = player.getUuidAsString();
        if (!mayDeclare(ctx.getSource(), name)) return 0;

        ArgsService.getInstance().setArg(playerId, name, value);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.added",
            "name", name, "value", value), false);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.usage_hint", "name", name), false);
        return 1;
    }

    private static int executeRemove(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String name = StringArgumentType.getString(ctx, "name");
        String playerId = player.getUuidAsString();

        if (ArgsService.getInstance().removeArg(playerId, name)) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.removed", "name", name), false);
            return 1;
        } else {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.not_found", "name", name), false);
            return 0;
        }
    }

    private static int executeList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String playerId = player.getUuidAsString();
        ArgsService service = ArgsService.getInstance();

        Map<String, String> playerArgs = service.listPlayerArgs(playerId);
        Map<String, String> globalArgs = service.listGlobalArgs();

        if (playerArgs.isEmpty() && globalArgs.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.list.empty"), false);
            return 1;
        }

        int total = playerArgs.size() + globalArgs.size();
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.list.header",
            "count", String.valueOf(total)), false);

        // 플레이어 인자
        if (!playerArgs.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.list.your"), false);
            for (Map.Entry<String, String> entry : playerArgs.entrySet()) {
                String k = entry.getKey();
                String v = entry.getValue();
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.list.entry_personal",
                    "name", k, "value", truncate(v)), false);
            }
        }

        // 전역 인자
        if (!globalArgs.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.list.global"), false);
            for (Map.Entry<String, String> entry : globalArgs.entrySet()) {
                String k = entry.getKey();
                String v = entry.getValue();
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.list.entry_global",
                    "name", k, "value", truncate(v)), false);
            }
        }

        return 1;
    }

    private static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String name = StringArgumentType.getString(ctx, "name");
        String playerId = player.getUuidAsString();

        var info = ArgsService.getInstance().getArgInfo(playerId, name);
        if (info == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.not_found", "name", name), false);
            return 0;
        }

        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.info.header", "name", name), false);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.info.value", "value", String.valueOf(info.value())), false);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.info.scope",
            "scope", BuildPaliCoreFabricMod.getLocalizedString(info.isGlobal() ? "msg.args.scope.global" : "msg.args.scope.personal")), false);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.info.usage", "name", name), false);
        return 1;
    }

    private static int executeClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        String playerId = player.getUuidAsString();
        int count = ArgsService.getInstance().clearArgs(playerId);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.cleared",
            "count", String.valueOf(count)), false);
        return 1;
    }

    private static int executeGlobalAdd(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        String value = StringArgumentType.getString(ctx, "value");
        if (!mayDeclare(ctx.getSource(), name)) return 0;

        ArgsService.getInstance().setGlobalArg(name, value);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.global.added",
            "name", name, "value", value), false);
        return 1;
    }

    private static int executeGlobalRemove(CommandContext<ServerCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "name");

        if (ArgsService.getInstance().removeGlobalArg(name)) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.global.removed", "name", name), false);
            return 1;
        } else {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.not_found", "name", name), false);
            return 0;
        }
    }

    private static int executeGlobalList(CommandContext<ServerCommandSource> ctx) {
        Map<String, String> globalArgs = ArgsService.getInstance().listGlobalArgs();

        if (globalArgs.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.global.list.empty"), false);
            return 1;
        }

        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.global.list.header",
            "count", String.valueOf(globalArgs.size())), false);

        for (Map.Entry<String, String> entry : globalArgs.entrySet()) {
            String k = entry.getKey();
            String v = entry.getValue();
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.args.list.entry_global",
                "name", k, "value", truncate(v)), false);
        }

        return Command.SINGLE_SUCCESS;
    }

    private static String truncate(String s) {
        final int MAX = 40;
        if (s.length() <= MAX) return s;
        return s.substring(0, MAX - 3) + "...";
    }
}
