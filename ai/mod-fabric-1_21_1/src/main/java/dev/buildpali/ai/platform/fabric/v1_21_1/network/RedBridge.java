package dev.buildpali.ai.platform.fabric.v1_21_1.network;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RedBridge {
    private static final Logger LOG = LoggerFactory.getLogger(RedBridge.class);
    private static final String DEFAULT_BRIDGE_WS_URL = "ws://localhost:3000";
    private static final String BRIDGE_WS_URL_PROPERTY = "buildpali.ai.redBridgeUrl";
    private static final String BRIDGE_JOIN_TYPE = "BRIDGE_JOIN";
    private static final String BRIDGE_JOIN_NAME = "Minecraft_BuildPali";
    private static final String MESSAGE_TYPE_KEY = "type";
    private static final String MESSAGE_NAME_KEY = "name";
    private static final String MESSAGE_COMMAND_KEY = "command";
    private static final String MESSAGE_PLAYER_KEY = "player";
    private static final String MESSAGE_WORLD_KEY = "world";
    private static final String MESSAGE_HAND_KEY = "hand";
    private static final String MESSAGE_SELECTION_KEY = "selection";
    private static final String COORD_X_KEY = "x";
    private static final String COORD_Y_KEY = "y";
    private static final String COORD_Z_KEY = "z";
    private static final String MC_EXEC_TYPE = "MC_EXEC";
    private static final String MC_SYNC_TYPE = "MC_SYNC";
    private static final String SELECTION_NONE = "none";
    private static final double POSITION_ROUND_SCALE = 10.0;

    private static final Gson gson = new Gson();
    private static final HttpClient httpClient = HttpClient.newHttpClient();
    private WebSocket webSocket;
    private final MinecraftServer server;
    private boolean connecting = false;

    public RedBridge(MinecraftServer server) {
        this.server = server;
    }

    public void connect() {
        if (webSocket != null || connecting) return;
        connecting = true;
        
        String bridgeUrl = System.getProperty(BRIDGE_WS_URL_PROPERTY, DEFAULT_BRIDGE_WS_URL);

        httpClient.newWebSocketBuilder()
            .buildAsync(URI.create(bridgeUrl), new WebSocket.Listener() {
                @Override
                public void onOpen(WebSocket webSocket) {
                    RedBridge.this.webSocket = webSocket;
                    connecting = false;
                    JsonObject join = new JsonObject();
                    join.addProperty(MESSAGE_TYPE_KEY, BRIDGE_JOIN_TYPE);
                    join.addProperty(MESSAGE_NAME_KEY, BRIDGE_JOIN_NAME);
                    webSocket.sendText(gson.toJson(join), true);
                    webSocket.request(1);
                    LOG.info("Connected to RED Server: {}", bridgeUrl);
                }

                @Override
                public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                    handleMessage(data.toString());
                    webSocket.request(1);
                    return null;
                }

                @Override
                public void onError(WebSocket webSocket, Throwable error) {
                    LOG.warn("Bridge error: {}", error.getMessage());
                    RedBridge.this.webSocket = null;
                    connecting = false;
                }

                @Override
                public CompletableFuture<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                    LOG.info("Bridge closed: {}", reason);
                    RedBridge.this.webSocket = null;
                    connecting = false;
                    return null;
                }
            });
    }

    private void handleMessage(String text) {
        try {
            JsonObject data = gson.fromJson(text, JsonObject.class);
            if (data.has(MESSAGE_TYPE_KEY) && MC_EXEC_TYPE.equals(data.get(MESSAGE_TYPE_KEY).getAsString())) {
                String cmd = data.get(MESSAGE_COMMAND_KEY).getAsString();
                server.execute(() -> {
                    LOG.info("Executing remote command: {}", cmd);
                    server.getCommandManager().executeWithPrefix(server.getCommandSource(), cmd);
                });
            }
        } catch (Exception e) {
            LOG.warn("Message handle error: {}", e.getMessage());
        }
    }

    public void sync() {
        if (webSocket == null) {
            if (!connecting) connect();
            return;
        }
        
        try {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                JsonObject sync = new JsonObject();
                sync.addProperty(MESSAGE_TYPE_KEY, MC_SYNC_TYPE);
                sync.addProperty(MESSAGE_PLAYER_KEY, player.getName().getString());
                sync.addProperty(MESSAGE_WORLD_KEY, player.getServerWorld().getRegistryKey().getValue().toString());
                sync.addProperty(COORD_X_KEY, Math.round(player.getX() * POSITION_ROUND_SCALE) / POSITION_ROUND_SCALE);
                sync.addProperty(COORD_Y_KEY, Math.round(player.getY() * POSITION_ROUND_SCALE) / POSITION_ROUND_SCALE);
                sync.addProperty(COORD_Z_KEY, Math.round(player.getZ() * POSITION_ROUND_SCALE) / POSITION_ROUND_SCALE);

                // Add hand item info
                sync.addProperty(MESSAGE_HAND_KEY, player.getMainHandStack().getItem().getName().getString());

                // Add selection info using reflection from core mod
                String selInfo = SELECTION_NONE;
                try {
                    Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
                    Object selService = coreModClass.getMethod("getPlayerSelection", String.class)
                            .invoke(null, player.getUuidAsString());
                    if (selService != null) {
                        boolean isComplete = (boolean) selService.getClass().getMethod("isComplete").invoke(selService);
                        if (isComplete) {
                            Object min = selService.getClass().getMethod("getMin").invoke(selService);
                            Object max = selService.getClass().getMethod("getMax").invoke(selService);
                            if (min != null && max != null) {
                                int x1 = (int) min.getClass().getMethod("getX").invoke(min);
                                int y1 = (int) min.getClass().getMethod("getY").invoke(min);
                                int z1 = (int) min.getClass().getMethod("getZ").invoke(min);
                                int x2 = (int) max.getClass().getMethod("getX").invoke(max);
                                int y2 = (int) max.getClass().getMethod("getY").invoke(max);
                                int z2 = (int) max.getClass().getMethod("getZ").invoke(max);
                                selInfo = String.format("%dx%dx%d", (x2-x1+1), (y2-y1+1), (z2-z1+1));
                            }
                        }
                    }
                } catch (Exception ignored) {}
                sync.addProperty(MESSAGE_SELECTION_KEY, selInfo);

                webSocket.sendText(gson.toJson(sync), true);
                break; // Just sync first player for now
            }
        } catch (Exception e) {
            LOG.warn("Sync error: {}", e.getMessage());
        }
    }
}
