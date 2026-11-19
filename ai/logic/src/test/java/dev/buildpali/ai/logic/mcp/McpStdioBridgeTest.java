package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.spi.CommandHandler;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.shape.ShapeRegistry;
import dev.buildpali.api.spi.BrushRegistry;
import dev.buildpali.api.spi.ClipboardAccess;
import dev.buildpali.api.spi.ConfigAccess;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.spi.SelectionAccess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end test for {@link McpStdioBridge} forwarding NDJSON requests over HTTP to {@link McpHttpServer}.
 */
class McpStdioBridgeTest {

    @TempDir
    Path tempDir;

    @Test
    void forwardsInitializeToolsListAndHandlesMalformedJson() throws Exception {
        Path tokenFile = tempDir.resolve("mcp-token.txt");
        McpTokenManager tokenManager = McpTokenManager.loadOrCreate(tokenFile);
        McpServerConfig config = McpServerConfig.builder()
                .bindAddress("127.0.0.1")
                .port(0)
                .tokenFile(tokenFile)
                .build();
        McpToolServer toolServer = new McpToolServer(
                new MinimalCoreServices(), new InMemoryMcpWorldAccess("test", -64, 319), config);
        McpCallerContext caller = McpCallerContext.operator("bridge-player", "bridge-sess");

        try (McpHttpServer http = new McpHttpServer(config, toolServer, tokenManager, ex -> caller)) {
            http.start();

            String ndjson = ""
                    + "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}\n"
                    + "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}\n"
                    + "{not-valid-json\n";

            McpStdioBridge bridge = new McpStdioBridge(http.getEndpointUrl(), tokenManager.getToken());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            int count = bridge.run(new ByteArrayInputStream(ndjson.getBytes(StandardCharsets.UTF_8)), out);
            assertEquals(3, count);

            String[] lines = new String(out.toByteArray(), StandardCharsets.UTF_8).trim().split("\\r?\\n");
            assertEquals(3, lines.length);

            JsonObject initResp = JsonParser.parseString(lines[0]).getAsJsonObject();
            assertEquals(1, initResp.get("id").getAsInt());
            assertEquals("buildpali-mcp",
                    initResp.getAsJsonObject("result").getAsJsonObject("serverInfo").get("name").getAsString());

            JsonObject listResp = JsonParser.parseString(lines[1]).getAsJsonObject();
            assertEquals(2, listResp.get("id").getAsInt());
            assertTrue(listResp.getAsJsonObject("result").getAsJsonArray("tools").size() >= 10);

            JsonObject errResp = JsonParser.parseString(lines[2]).getAsJsonObject();
            assertEquals(-32700, errResp.getAsJsonObject("error").get("code").getAsInt());
        }
    }

    private static final class MinimalCoreServices implements CoreServices {
        @Override public SelectionAccess getSelection(String playerId) { return null; }
        @Override public ClipboardAccess getClipboard(String playerId) { return null; }
        @Override public HistoryService getHistoryService() {
            return new HistoryService() {
                @Override public void record(String sourceId, ChangeSet changeSet) {}
                @Override public int undo(String sourceId, int times, WorldAccess world) { return 0; }
                @Override public int redo(String sourceId, int times, WorldAccess world) { return 0; }
                @Override public void clearHistory(String sourceId) {}
            };
        }
        @Override public BatchQueue createBatchQueue(WorldAccess worldAccess) { return null; }
        @Override public CommandRegistry getCommandRegistry() {
            return new CommandRegistry() {
                @Override public void register(CommandSpec spec, CommandHandler handler) {}
                @Override public CommandSpec getCommand(String name) { return null; }
                @Override public CommandHandler getHandler(String name) { return null; }
                @Override public boolean hasCommand(String name) { return false; }
                @Override public void unregister(String name) {}
            };
        }
        @Override public BrushRegistry getBrushRegistry() { return null; }
        @Override public Scheduler getScheduler() { return null; }
        @Override public ConfigAccess getConfig() { return null; }
        @Override public ShapeRegistry getShapeRegistry() { return null; }
    }
}
