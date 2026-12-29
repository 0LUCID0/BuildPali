package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.ai.logic.mcp.McpToolServer.McpToolException;
import net.minecraft.server.MinecraftServer;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Runs what an MCP call reads or changes on the server thread; a call that gets no answer fails instead of guessing one. */
final class ServerThread {

    static final int SECONDS = 10;

    private ServerThread() {}

    static <T> T call(MinecraftServer server, Supplier<T> work) {
        if (server.isOnThread()) return work.get();
        try {
            return server.submit(work).get(SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            throw new McpToolException("TIMEOUT", "The server did not answer within " + SECONDS + " s", -32000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new McpToolException("TIMEOUT", "Interrupted", -32000);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof McpToolException known) throw known;
            throw new McpToolException("FAILED", String.valueOf(e.getCause()), -32000);
        }
    }

    /** Waits for {@code done} (asked on the server thread); false when it takes too long, or on that thread itself. */
    static boolean await(MinecraftServer server, BooleanSupplier done) {
        if (server.isOnThread()) return done.getAsBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(SECONDS);
        while (!call(server, done::getAsBoolean)) {
            if (System.nanoTime() > end) return false;
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return true;
    }
}
