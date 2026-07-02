package dev.buildpali.api.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 플랫폼 독립적으로 웹소켓 브리지 연결 인스턴스를 보관하고,
 * 연결 수립 전이라도 메시지 수신 핸들러를 등록할 수 있게 하는 범용 레지스트리.
 */
public final class BridgeClientRegistry {
    private static BridgeConnection activeConnection;
    private static final List<Consumer<String>> globalHandlers = new ArrayList<>();

    private BridgeClientRegistry() {}

    public static synchronized void setConnection(BridgeConnection connection) {
        activeConnection = connection;
        if (connection != null) {
            synchronized (globalHandlers) {
                for (Consumer<String> handler : globalHandlers) {
                    connection.registerMessageHandler(handler);
                }
            }
        }
    }

    public static synchronized BridgeConnection getConnection() {
        return activeConnection;
    }

    public static void registerGlobalMessageHandler(Consumer<String> handler) {
        synchronized (globalHandlers) {
            globalHandlers.add(handler);
            if (activeConnection != null) {
                activeConnection.registerMessageHandler(handler);
            }
        }
    }
}
