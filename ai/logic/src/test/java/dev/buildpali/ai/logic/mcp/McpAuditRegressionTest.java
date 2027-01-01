package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonObject;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies MCP single-snapshot region inspection and HTTP request body size cap / executor shutdown.
 */
class McpAuditRegressionTest {

    private static CoreServices stubServices() {
        return (CoreServices) Proxy.newProxyInstance(
                CoreServices.class.getClassLoader(),
                new Class<?>[]{CoreServices.class},
                (proxy, method, args) -> null);
    }

    @Test
    void regionInspectUsesSingleReadBlockIdsSnapshot() {
        final InMemoryMcpWorldAccess delegate = new InMemoryMcpWorldAccess("test", -64, 319);
        delegate.setBlockId(BlockPos3i.of(1, 1, 1), "minecraft:stone");
        final AtomicInteger singleReads = new AtomicInteger();
        final AtomicInteger bulkReads = new AtomicInteger();

        McpWorldAccess counted = new McpWorldAccess() {
            @Override public Block getBlock(BlockPos3i pos) { singleReads.incrementAndGet(); return delegate.getBlock(pos); }
            @Override public String getBlockId(BlockPos3i pos) { singleReads.incrementAndGet(); return delegate.getBlockId(pos); }
            @Override public String[] readBlockIds(BlockPos3i min, BlockPos3i max) {
                bulkReads.incrementAndGet();
                return delegate.readBlockIds(min, max);
            }
            @Override public void setBlock(BlockPos3i pos, Block block) { delegate.setBlock(pos, block); }
            @Override public void setBlockId(BlockPos3i pos, String blockId) { delegate.setBlockId(pos, blockId); }
            @Override public String getWorldName() { return delegate.getWorldName(); }
            @Override public void flush() { delegate.flush(); }
        };

        McpServerConfig cfg = McpServerConfig.builder().build();
        McpToolServer server = new McpToolServer(stubServices(), counted, cfg);
        McpCallerContext caller = TestCallers.withRights(
                "00000000-0000-0000-0000-000000000001", AccessLevel.SELECTION, "buildpali.region.read");

        JsonObject min = new JsonObject();
        min.addProperty("x", 0); min.addProperty("y", 0); min.addProperty("z", 0);
        JsonObject max = new JsonObject();
        max.addProperty("x", 3); max.addProperty("y", 3); max.addProperty("z", 3);
        JsonObject args = new JsonObject();
        args.add("min", min);
        args.add("max", max);

        JsonObject result = McpRegionEditTools.handleRegionInspect(server, args, caller);
        assertEquals(1, bulkReads.get());
        assertEquals(0, singleReads.get());
        assertEquals(1, result.get("nonAirBlocks").getAsInt());
        assertEquals(1, result.get("isolatedFloatingBlocks").getAsInt());
    }

    @Test
    void httpServerRejectsOversizedBodyWith413() throws Exception {
        McpServerConfig cfg = McpServerConfig.builder().bindAddress("127.0.0.1").port(0).build();
        McpToolServer toolServer = new McpToolServer(stubServices(), new InMemoryMcpWorldAccess("test", -64, 319), cfg);
        McpCallerContext caller = TestCallers.withRights(
                "00000000-0000-0000-0000-000000000001", AccessLevel.LOOK, "buildpali.region.read");

        try (McpHttpServer http = new McpHttpServer(cfg, toolServer, key -> "secret".equals(key) ? caller : null)) {
            http.start();
            HttpURLConnection conn = (HttpURLConnection) new URL(http.getEndpointUrl()).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Authorization", "Bearer secret");
            byte[] huge = new byte[2 * 1024 * 1024 + 128];
            for (int i = 0; i < huge.length; i++) huge[i] = 'a';
            try (OutputStream os = conn.getOutputStream()) {
                os.write(huge);
            }
            assertEquals(413, conn.getResponseCode());
        }
    }
}
