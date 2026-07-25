package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Visualizer 핸드셰이크 커스텀 페이로드 (14 Bytes 정밀 구조체)
 * 
 * [패킷 필드 구성 - 총 14 Bytes]
 *  - version   : int   (4 Bytes) — 모드 프로토콜 버전
 *  - timestamp : long  (8 Bytes) — 세션 생성 타임스탬프
 *  - flags     : short (2 Bytes) — 클라이언트 GUI 렌더링 옵션 플래그
 */
public record VisualizerHandshakePayload(int version, long timestamp, short flags) implements CustomPayload {

    public static final CustomPayload.Id<VisualizerHandshakePayload> ID =
        new CustomPayload.Id<>(Identifier.of("buildpali", "visualizer_handshake"));

    public static final PacketCodec<PacketByteBuf, VisualizerHandshakePayload> CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    buf.writeInt(payload != null ? payload.version() : 1);
                    buf.writeLong(payload != null ? payload.timestamp() : System.currentTimeMillis());
                    buf.writeShort(payload != null ? payload.flags() : 0);
                } catch (Throwable t) {
                    buf.writeInt(1);
                    buf.writeLong(0L);
                    buf.writeShort((short) 0);
                }
            },
            buf -> {
                try {
                    int ver = buf.readableBytes() >= 4 ? buf.readInt() : 1;
                    long ts = buf.readableBytes() >= 8 ? buf.readLong() : System.currentTimeMillis();
                    short fl = buf.readableBytes() >= 2 ? buf.readShort() : 0;
                    return new VisualizerHandshakePayload(ver, ts, fl);
                } catch (Throwable t) {
                    return new VisualizerHandshakePayload(1, 0L, (short) 0);
                }
            }
        );

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
