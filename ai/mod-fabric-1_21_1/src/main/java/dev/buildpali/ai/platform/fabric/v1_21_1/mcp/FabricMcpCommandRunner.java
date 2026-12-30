package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.ai.logic.execution.EditWatch;
import dev.buildpali.ai.logic.mcp.McpCallerContext;
import dev.buildpali.ai.logic.mcp.McpCommandLineRunner;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiCommandPolicy;
import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.core.platform.fabric.v1_21_1.command.KnownBuilders;
import dev.buildpali.core.platform.fabric.v1_21_1.command.OwnedBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Runs an outside program's command lines through the server's own dispatcher as its {@link OwnedBuilder}, so a tool call
 * is checked (types, ranges, permission nodes) exactly as the same command typed in chat by its owner.
 */
public final class FabricMcpCommandRunner implements McpCommandLineRunner {

    private final MinecraftServer server;

    public FabricMcpCommandRunner(MinecraftServer server) {
        this.server = server;
    }

    @Override
    public Result run(McpCallerContext caller, String line, boolean approved) {
        UUID id = UUID.fromString(caller.getId());
        try (EditWatch watch = EditWatch.open(caller.getId())) {
            OwnedBuilder[] by = new OwnedBuilder[1];
            int code = ServerThread.call(server, () -> {
                by[0] = FabricMcpWorldAccess.builder(server, caller);
                FabricMcpWorldAccess.begin(caller, approved);
                return dispatch(by[0], line);
            });
            // the edit runs over the next ticks: its own messages (how many blocks, what was left out) come at its end
            boolean done = ServerThread.await(server, () -> KnownBuilders.settle(id) && !watch.hasPending());
            List<String> said = new ArrayList<>(by[0].told());
            if (watch.refusal() != null) said.add(watch.refusal());
            if (!done) said.add("(still running)");
            return new Result(watch.refusal() != null || watch.wasReverted() ? 0 : code, said);
        }
    }

    private int dispatch(OwnedBuilder builder, String line) {
        ServerCommandSource source = source(builder);
        String refused = AiCommandPolicy.refused(server.getCommandManager().getDispatcher(), source, line);
        if (refused != null) {
            builder.sendMessage(Text.literal("an outside program may not run " + refused), false);
            return 0;
        }
        try {
            return CommandValidation.run(source, line);
        } catch (Exception e) {
            builder.sendMessage(Text.literal(String.valueOf(e.getMessage())), false);
            return 0;
        }
    }

    private static ServerCommandSource source(OwnedBuilder builder) {
        return builder.getCommandSource().withOutput(new CommandOutput() {
            @Override public void sendMessage(Text message) { builder.sendMessage(message, false); }
            @Override public boolean shouldReceiveFeedback() { return true; }
            @Override public boolean shouldTrackOutput() { return true; }
            @Override public boolean shouldBroadcastConsoleToOps() { return false; }
        });
    }

    @Override
    public List<String> lines(McpCallerContext caller, String line) {
        return ServerThread.call(server, () ->
            CommandValidation.lines(source(FabricMcpWorldAccess.builder(server, caller)), line));
    }

    @Override
    public CommandValidation.Result validate(McpCallerContext caller, String line) {
        if (!CommandValidation.isAvailable()) return McpCommandLineRunner.super.validate(caller, line);
        String trimmed = line == null ? "" : line.trim();
        String clean = trimmed.startsWith("/") ? trimmed.substring(1).trim() : trimmed;
        return ServerThread.call(server, () -> CommandValidation.validate(server.getCommandManager().getDispatcher(),
            source(FabricMcpWorldAccess.builder(server, caller)), clean));
    }
}
