package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.function.Function;

/**
 * Local-only Streamable HTTP transport for {@link McpToolServer}: the bearer key says which outside program calls.
 */
public final class McpHttpServer implements AutoCloseable {

    private final McpServerConfig config;
    private final McpToolServer toolServer;
    private final Function<String, McpCallerContext> callerByKey;
    private final HttpServer httpServer;

    public McpHttpServer(
            McpServerConfig config,
            McpToolServer toolServer,
            Function<String, McpCallerContext> callerByKey) throws IOException {
        this.config = Objects.requireNonNull(config, "config");
        this.toolServer = Objects.requireNonNull(toolServer, "toolServer");
        this.callerByKey = Objects.requireNonNull(callerByKey, "callerByKey");

        InetAddress bindInet = InetAddress.getByName(config.getBindAddress());
        if (!bindInet.isLoopbackAddress()) {
            throw new IllegalArgumentException(
                    "Refusing to bind MCP HTTP server to non-loopback address: " + config.getBindAddress());
        }

        this.httpServer = HttpServer.create(new InetSocketAddress(bindInet, config.getPort()), 0);
        this.httpServer.setExecutor(Executors.newCachedThreadPool());
        this.httpServer.createContext("/mcp", new McpEndpointHandler());
    }

    public void start() {
        httpServer.start();
    }

    public int getPort() {
        return httpServer.getAddress().getPort();
    }

    public String getEndpointUrl() {
        return "http://" + config.getBindAddress() + ":" + getPort() + "/mcp";
    }

    @Override
    public void close() {
        httpServer.stop(0);
    }

    private final class McpEndpointHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 405, errorPayload("METHOD_NOT_ALLOWED", "Only POST /mcp is supported"));
                return;
            }

            String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
            String key = bearerKey(authHeader);
            McpCallerContext caller = key == null ? null : callerByKey.apply(key);
            if (caller == null) {
                writeJson(exchange, 401, errorPayload("UNAUTHORIZED", "Valid Authorization: Bearer <key> header required"));
                return;
            }

            String body = readUtf8(exchange.getRequestBody());
            JsonObject rpcReq;
            try {
                JsonElement el = JsonParser.parseString(body);
                if (!el.isJsonObject()) {
                    writeJson(exchange, 400, errorPayload("INVALID_REQUEST", "Request body must be a JSON object"));
                    return;
                }
                rpcReq = el.getAsJsonObject();
            } catch (RuntimeException e) {
                writeJson(exchange, 400, errorPayload("PARSE_ERROR", "Malformed JSON request"));
                return;
            }

            JsonObject rpcResp = toolServer.handleJsonRpc(rpcReq, caller);
            writeJson(exchange, 200, rpcResp.toString());
        }
    }

    static String bearerKey(String authorizationHeader) {
        if (authorizationHeader == null) return null;
        String trimmed = authorizationHeader.trim();
        if (!trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) return null;
        String key = trimmed.substring(7).trim();
        return key.isEmpty() ? null : key;
    }

    private static String errorPayload(String code, String message) {
        JsonObject err = new JsonObject();
        err.addProperty("error", code);
        err.addProperty("message", message);
        return err.toString();
    }

    private static String readUtf8(InputStream is) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) >= 0) {
            baos.write(buf, 0, n);
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void writeJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
