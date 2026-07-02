package dev.buildpali.core.logic.network;

import dev.buildpali.api.network.BridgeConnection;
import dev.buildpali.api.network.BridgeClientRegistry;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * 플랫폼 독립적인 외부 웹소켓 서버 연동용 브리지 클라이언트 구현체 (Java 8 기준).
 * Java-WebSocket 라이브러리를 사용하여 Java 8 호환성을 유지하면서도
 * 플랫폼 독립적으로 소켓 연결을 직접 관리할 수 있습니다.
 */
public final class CommonBridgeClient extends WebSocketClient implements BridgeConnection {
    private static final Logger LOG = Logger.getLogger(CommonBridgeClient.class.getName());
    
    private static CommonBridgeClient instance;
    private final Gson gson = new Gson();
    private final List<Consumer<String>> handlers = new ArrayList<>();
    private final String clientName;
    private final String securityToken;

    private CommonBridgeClient(URI serverUri, String clientName, String securityToken) {
        super(serverUri);
        this.clientName = clientName;
        this.securityToken = securityToken;
    }

    public static synchronized CommonBridgeClient getInstance() {
        if (instance == null) {
            // 초기 더미 플레이스홀더 인스턴스
            instance = new CommonBridgeClient(URI.create("ws://localhost:3000"), "Minecraft_BuildPali", "");
            BridgeClientRegistry.setConnection(instance);
        }
        return instance;
    }

    @Override
    public void connect(String url, String clientName, String securityToken) {
        try {
            if (instance != null && instance.isOpen()) {
                instance.closeBlocking();
            }
            instance = new CommonBridgeClient(URI.create(url), clientName, securityToken);
            // 기존 등록되어 있던 핸들러 목록을 새 인스턴스로 복사
            instance.handlers.addAll(getInstance().handlers);
            BridgeClientRegistry.setConnection(instance);
            instance.connect();
        } catch (Exception e) {
            LOG.warning("Failed to start WebSocket client: " + e.getMessage());
        }
    }

    @Override
    public void disconnect() {
        close();
    }

    @Override
    public boolean isConnected() {
        return isOpen();
    }

    @Override
    public void sendMessage(String json) {
        if (isOpen()) {
            send(json);
        }
    }

    @Override
    public void registerMessageHandler(Consumer<String> handler) {
        synchronized (handlers) {
            handlers.add(handler);
        }
    }

    @Override
    public void onOpen(ServerHandshake handshakedata) {
        JsonObject join = new JsonObject();
        join.addProperty("type", "BRIDGE_JOIN");
        join.addProperty("name", clientName);
        join.addProperty("token", securityToken);
        send(gson.toJson(join));
        LOG.info("Connected to Editor Server via Java-WebSocket client: " + getURI());
    }

    @Override
    public void onMessage(String message) {
        synchronized (handlers) {
            for (Consumer<String> handler : handlers) {
                try {
                    handler.accept(message);
                } catch (Exception ignored) {}
            }
        }
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        LOG.info("Editor connection closed: " + reason);
    }

    @Override
    public void onError(Exception ex) {
        LOG.warning("Editor connection error: " + ex.getMessage());
    }
}
