package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.ai.logic.mcp.McpCallerContext;
import dev.buildpali.ai.logic.mcp.McpCommandLineRunner;
import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.api.msg.InputException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Runs MCP command.run lines as the calling player on the server thread, through the server's own dispatcher, so
 * a tool call is checked (types, ranges, permission nodes) exactly as the same command typed in chat.
 */
public final class FabricMcpCommandRunner implements McpCommandLineRunner {

    private static final long TIMEOUT_SECONDS = 10;

    private final MinecraftServer server;

    public FabricMcpCommandRunner(MinecraftServer server) {
        this.server = server;
    }

    @Override
    public Result run(McpCallerContext caller, String line) {
        UUID id;
        try {
            id = UUID.fromString(caller.getPlayerId());
        } catch (RuntimeException e) {
            return refused("the MCP caller is not a player: " + caller.getPlayerId());
        }
        try {
            return server.submit(() -> runOnServer(id, line)).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException e) {
            return refused("the server did not run the command within " + TIMEOUT_SECONDS + " s");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return refused("interrupted");
        } catch (java.util.concurrent.ExecutionException e) {
            return refused(String.valueOf(e.getCause()));
        }
    }

    @Override
    public CommandValidation.Result validate(McpCallerContext caller, String line) {
        String trimmed = line == null ? "" : line.trim();
        final String clean = trimmed.startsWith("/") ? trimmed.substring(1).trim() : trimmed;
        UUID id;
        try {
            id = UUID.fromString(caller.getPlayerId());
        } catch (RuntimeException e) {
            return CommandValidation.Result.fail(clean, 0, "the MCP caller is not a player: " + caller.getPlayerId(),
                Collections.emptyList(), "/bp help");
        }
        try {
            return server.submit(() -> validateOnServer(id, clean)).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException e) {
            return CommandValidation.Result.fail(clean, 0,
                "the server did not validate the command within " + TIMEOUT_SECONDS + " s", Collections.emptyList(), "");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return CommandValidation.Result.fail(clean, 0, "interrupted", Collections.emptyList(), "");
        } catch (java.util.concurrent.ExecutionException e) {
            return CommandValidation.Result.fail(clean, 0, String.valueOf(e.getCause()), Collections.emptyList(), "");
        }
    }

    private CommandValidation.Result validateOnServer(UUID id, String clean) {
        ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
        if (player == null) {
            return CommandValidation.Result.fail(clean, 0, "the player is not online", Collections.emptyList(), "");
        }
        if (CommandValidation.isAvailable()) {
            return CommandValidation.validate(server.getCommandManager().getDispatcher(), player.getCommandSource(), clean);
        }
        return McpCommandLineRunner.super.validate(McpCallerContext.operator(id.toString(), "validate"), clean);
    }

    private Result runOnServer(UUID id, String line) {
        ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
        if (player == null) return refused("the player is not online");
        List<String> said = new ArrayList<>();
        CommandOutput capture = new CommandOutput() {
            @Override public void sendMessage(Text message) { said.add(message.getString()); }
            @Override public boolean shouldReceiveFeedback() { return true; }
            @Override public boolean shouldTrackOutput() { return true; }
            @Override public boolean shouldBroadcastConsoleToOps() { return false; }
        };
        ServerCommandSource source = player.getCommandSource().withOutput(capture);
        try {
            // past CommandManager, so the line is filled here
            String filled = CommandValidation.fillLine(source, line);
            return new Result(server.getCommandManager().getDispatcher().execute(filled, source), said);
        } catch (InputException e) {
            said.add(e.getMessage());
            return new Result(0, said);
        } catch (CommandSyntaxException e) {
            said.add(e.getMessage());
            return new Result(0, said);
        }
    }

    private static Result refused(String why) {
        List<String> one = new ArrayList<>();
        one.add(why);
        return new Result(0, one);
    }
}
