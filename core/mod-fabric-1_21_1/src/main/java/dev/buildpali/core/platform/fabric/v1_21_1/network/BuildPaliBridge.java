package dev.buildpali.core.platform.fabric.v1_21_1.network;

import dev.buildpali.api.network.BridgeConnection;
import dev.buildpali.core.logic.network.CommonBridgeClient;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fabric 플랫폼 환경의 마인크래프트 서버와 공통 웹소켓 클라이언트(CommonBridgeClient) 간 가교 역할을 수행하는 클래스.
 */
public class BuildPaliBridge implements BridgeConnection {
    private static final Logger LOG = LoggerFactory.getLogger(BuildPaliBridge.class);
    private static final String DEFAULT_BRIDGE_WS_URL = "ws://localhost:3000";
    private static final String BRIDGE_WS_URL_PROPERTY = "buildpali.bridgeUrl";
    private static final String BRIDGE_JOIN_NAME = "Minecraft_BuildPali";
    private static final double POSITION_ROUND_SCALE = 10.0;
    private static final long RECONNECT_COOLDOWN_MS = 15000L;

    private final Gson gson = new Gson();
    private final MinecraftServer server;
    private final CommonBridgeClient client = CommonBridgeClient.getInstance();
    private long lastConnectAttempt = 0L;

    public BuildPaliBridge(MinecraftServer server) {
        this.server = server;
        this.client.registerMessageHandler(this::handleMessage);
    }

    @Override
    public void connect(String url, String clientName, String securityToken) {
        client.connect(url, clientName, securityToken);
    }

    private void handleMessage(String text) {
        try {
            JsonObject data = gson.fromJson(text, JsonObject.class);
            if (data.has("type") && "MC_EXEC".equals(data.get("type").getAsString())) {
                String cmd = data.get("command").getAsString();
                server.execute(() -> {
                    LOG.info("Executing remote command: {}", cmd);
                    server.getCommandManager().executeWithPrefix(server.getCommandSource(), cmd);
                });
            }
        } catch (Exception e) {
            LOG.warn("Core Bridge message handle error: {}", e.getMessage());
        }
    }

    public void sync() {
        if (!client.isConnected()) {
            long now = System.currentTimeMillis();
            if (now - lastConnectAttempt < RECONNECT_COOLDOWN_MS) {
                return;
            }
            lastConnectAttempt = now;
            String bridgeUrl = System.getProperty(BRIDGE_WS_URL_PROPERTY, DEFAULT_BRIDGE_WS_URL);
            connect(bridgeUrl, BRIDGE_JOIN_NAME, "");
            return;
        }
        
        try {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                JsonObject sync = new JsonObject();
                sync.addProperty("type", "MC_SYNC");
                sync.addProperty("player", player.getName().getString());
                sync.addProperty("world", player.getServerWorld().getRegistryKey().getValue().toString());
                sync.addProperty("x", Math.round(player.getX() * POSITION_ROUND_SCALE) / POSITION_ROUND_SCALE);
                sync.addProperty("y", Math.round(player.getY() * POSITION_ROUND_SCALE) / POSITION_ROUND_SCALE);
                sync.addProperty("z", Math.round(player.getZ() * POSITION_ROUND_SCALE) / POSITION_ROUND_SCALE);
                sync.addProperty("hand", player.getMainHandStack().getItem().getName().getString());

                String selInfo = "none";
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
                sync.addProperty("selection", selInfo);

                sendMessage(gson.toJson(sync));
                break;
            }
        } catch (Exception e) {
            LOG.warn("Sync error: {}", e.getMessage());
        }
    }

    @Override
    public void disconnect() {
        client.disconnect();
    }

    @Override
    public boolean isConnected() {
        return client.isConnected();
    }

    @Override
    public void sendMessage(String json) {
        client.sendMessage(json);
    }

    @Override
    public void registerMessageHandler(Consumer<String> handler) {
        client.registerMessageHandler(handler);
    }
}
