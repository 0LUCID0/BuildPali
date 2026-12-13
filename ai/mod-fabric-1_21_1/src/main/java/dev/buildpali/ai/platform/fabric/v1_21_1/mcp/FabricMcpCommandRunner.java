package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.ai.logic.mcp.McpCallerContext;
import dev.buildpali.ai.logic.mcp.McpCommandLineRunner;
import java.util.ArrayList;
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
            return new Result(server.getCommandManager().getDispatcher().execute(line, source), said);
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
