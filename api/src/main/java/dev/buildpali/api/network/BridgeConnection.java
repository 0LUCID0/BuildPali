package dev.buildpali.api.network;
import java.util.function.Consumer;


/**
 * 외부 에디터 브리지와의 웹소켓 연결을 추상화하는 API 인터페이스.
 */
public interface BridgeConnection {
    void connect(String url, String clientName, String securityToken);
    void disconnect();
    boolean isConnected();
    void sendMessage(String json);
    void registerMessageHandler(Consumer<String> handler);
}
