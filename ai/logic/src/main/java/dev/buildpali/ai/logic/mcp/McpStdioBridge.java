package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

/**
 * Lightweight stdio-to-HTTP JSON-RPC 2.0 bridge so stdio-only MCP clients
 * (Claude Desktop, Cursor, Codex, etc.) can connect to BuildPali's local
 * loopback {@link McpHttpServer}.
 */
public final class McpStdioBridge {

    public static final String DEFAULT_ENDPOINT =
            "http://" + McpServerConfig.DEFAULT_BIND_ADDRESS + ":" + McpServerConfig.DEFAULT_PORT + "/mcp";

    private final String endpointUrl;
    private final String bearerToken;
    private final String playerId;
    private final String sessionId;

    public McpStdioBridge(String endpointUrl, String bearerToken) {
        this(endpointUrl, bearerToken, null, null);
    }

    public McpStdioBridge(String endpointUrl, String bearerToken, String playerId, String sessionId) {
        this.endpointUrl = Objects.requireNonNull(endpointUrl, "endpointUrl");
        this.bearerToken = bearerToken != null ? bearerToken.trim() : "";
        this.playerId = playerId;
        this.sessionId = sessionId;
    }

    /**
     * Reads newline-delimited JSON-RPC messages from {@code in}, forwards each to the HTTP MCP
     * endpoint, and writes one JSON-RPC response line per request to {@code out}.
     *
     * @return number of requests processed
     */
    public int run(InputStream in, OutputStream out) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
        int processed = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String response = forwardLine(trimmed);
            writer.write(response);
            writer.newLine();
            writer.flush();
            processed++;
        }
        return processed;
    }

    public String forwardLine(String rawJson) {
        JsonElement requestId = null;
        try {
            JsonObject parsed = JsonParser.parseString(rawJson).getAsJsonObject();
            if (parsed.has("id")) {
                requestId = parsed.get("id");
            }
        } catch (Exception e) {
            return buildErrorJson(null, -32700, "Parse error: " + e.getMessage());
        }

        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(endpointUrl).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (!bearerToken.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
            }
            if (playerId != null && !playerId.trim().isEmpty()) {
                conn.setRequestProperty("X-BuildPali-Player", playerId.trim());
            }
            if (sessionId != null && !sessionId.trim().isEmpty()) {
                conn.setRequestProperty("X-BuildPali-Session", sessionId.trim());
            }

            byte[] payload = rawJson.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
            }

            int status = conn.getResponseCode();
            InputStream stream = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String body = stream != null ? readAll(stream) : "";
            conn.disconnect();

            if (status >= 400) {
                if (!body.isEmpty() && body.trim().startsWith("{")) {
                    return body.trim().replace("\r", "").replace("\n", " ");
                }
                return buildErrorJson(requestId, -32000, "HTTP " + status + (body.isEmpty() ? "" : ": " + body));
            }
            return body.trim().replace("\r", "").replace("\n", " ");
        } catch (IOException e) {
            return buildErrorJson(requestId, -32000, "Bridge transport error: " + e.getMessage());
        }
    }

    private static String readAll(InputStream is) throws IOException {
        try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[2048];
            int n;
            while ((n = in.read(buf)) >= 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String buildErrorJson(JsonElement id, int code, String message) {
        JsonObject resp = new JsonObject();
        resp.addProperty("jsonrpc", "2.0");
        if (id != null) {
            resp.add("id", id);
        }
        JsonObject err = new JsonObject();
        err.addProperty("code", code);
        err.addProperty("message", message != null ? message : "Unknown error");
        resp.add("error", err);
        return resp.toString();
    }

    public static void main(String[] args) throws IOException {
        String url = DEFAULT_ENDPOINT;
        String token = System.getenv("BUILDPALI_MCP_TOKEN");
        Path tokenFile = null;
        String player = null;
        String session = null;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if ("--url".equals(arg) && i + 1 < args.length) {
                url = args[++i];
            } else if ("--token".equals(arg) && i + 1 < args.length) {
                token = args[++i];
            } else if ("--token-file".equals(arg) && i + 1 < args.length) {
                tokenFile = Paths.get(args[++i]);
            } else if ("--player".equals(arg) && i + 1 < args.length) {
                player = args[++i];
            } else if ("--session".equals(arg) && i + 1 < args.length) {
                session = args[++i];
            }
        }
        if ((token == null || token.trim().isEmpty()) && tokenFile != null && Files.exists(tokenFile)) {
            token = new String(Files.readAllBytes(tokenFile), StandardCharsets.UTF_8).trim();
        }
        McpStdioBridge bridge = new McpStdioBridge(url, token, player, session);
        bridge.run(System.in, System.out);
    }
}
