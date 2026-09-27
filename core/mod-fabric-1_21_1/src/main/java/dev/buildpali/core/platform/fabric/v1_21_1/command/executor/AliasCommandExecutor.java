package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias.AliasMutationCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias.AliasQueryCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias.AliasSharingCommandHandler;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Executor for alias commands.
 * Acts as a clean facade delegating to specialized alias mutation, query, and sharing handlers.
 */
public final class AliasCommandExecutor {

    private AliasCommandExecutor() {}

    public static int executeAliasAdd(CommandContext<ServerCommandSource> ctx) {
        return AliasMutationCommandHandler.executeAliasAdd(ctx);
    }

    public static int executeAliasList(CommandContext<ServerCommandSource> ctx) {
        return AliasQueryCommandHandler.executeAliasList(ctx);
    }

    public static int executeAliasListAll(CommandContext<ServerCommandSource> ctx) {
        return AliasQueryCommandHandler.executeAliasListAll(ctx);
    }

    public static int executeAliasRemove(CommandContext<ServerCommandSource> ctx) {
        return AliasMutationCommandHandler.executeAliasRemove(ctx);
    }

    public static int executeAliasShareWithPlayer(CommandContext<ServerCommandSource> ctx) {
        return AliasSharingCommandHandler.executeAliasShareWithPlayer(ctx);
    }

    public static int executeAliasUnshareFromPlayer(CommandContext<ServerCommandSource> ctx) {
        return AliasSharingCommandHandler.executeAliasUnshareFromPlayer(ctx);
    }

    public static int executeAliasGlobal(CommandContext<ServerCommandSource> ctx) {
        return AliasSharingCommandHandler.executeAliasGlobal(ctx);
    }

    public static int executeAliasUnglobal(CommandContext<ServerCommandSource> ctx) {
        return AliasSharingCommandHandler.executeAliasUnglobal(ctx);
    }

    public static int executeAliasRename(CommandContext<ServerCommandSource> ctx) {
        return AliasMutationCommandHandler.executeAliasRename(ctx);
    }

    public static int executeAliasInfo(CommandContext<ServerCommandSource> ctx) {
        return AliasQueryCommandHandler.executeAliasInfo(ctx);
    }

    public static int executeAliasClear(CommandContext<ServerCommandSource> ctx) {
        return AliasMutationCommandHandler.executeAliasClear(ctx);
    }

    public static int executeAliasListGlobal(CommandContext<ServerCommandSource> ctx) {
        return AliasQueryCommandHandler.executeAliasListGlobal(ctx);
    }

    public static int executeRunAlias(CommandContext<ServerCommandSource> ctx, String argsString) {
        return AliasMutationCommandHandler.executeRunAlias(ctx, argsString);
    }
}
