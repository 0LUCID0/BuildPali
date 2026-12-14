"""Minimal headless Minecraft 1.21.1 (protocol 767) client bot for dedicated-server edit benchmarks."""
import hashlib
import socket
import struct
import sys
import threading
import time
import uuid
import zlib

PROTOCOL_1_21_1 = 767


def pack_varint(val: int) -> bytes:
    val &= 0xFFFFFFFF
    out = bytearray()
    while True:
        b = val & 0x7F
        val >>= 7
        if val:
            out.append(b | 0x80)
        else:
            out.append(b)
            return bytes(out)


def unpack_varint(buf: bytes, offset: int = 0):
    num = 0
    for i in range(5):
        if offset + i >= len(buf):
            raise EOFError("truncated varint")
        b = buf[offset + i]
        num |= (b & 0x7F) << (7 * i)
        if not (b & 0x80):
            if num >= (1 << 31):
                num -= 1 << 32
            return num, offset + i + 1
    raise ValueError("varint too big")


def pack_string(text: str) -> bytes:
    raw = text.encode("utf-8")
    return pack_varint(len(raw)) + raw


def unpack_string(buf: bytes, offset: int):
    length, pos = unpack_varint(buf, offset)
    return buf[pos:pos + length].decode("utf-8", "replace"), pos + length


def offline_uuid(username: str) -> bytes:
    digest = bytearray(hashlib.md5(("OfflinePlayer:" + username).encode("utf-8")).digest())
    digest[6] = (digest[6] & 0x0F) | 0x30
    digest[8] = (digest[8] & 0x3F) | 0x80
    return bytes(uuid.UUID(bytes=bytes(digest)).bytes)


class Mc1211Bot:
    """Offline-mode Minecraft 1.21.1 player connection measuring real wire bytes and world update packets."""

    WORLD_PACKET_IDS = {
        0x09: "block",
        0x27: "chunk",
        0x2A: "light",
        0x49: "section",
    }

    def __init__(self, host: str, port: int, username: str = "BenchPlayer"):
        self.host = host
        self.port = port
        self.username = username
        self.sock = None
        self.state = "handshake"
        self.compression_threshold = -1
        self.closed = False
        self.joined = threading.Event()
        self.disconnect_reason = None
        self._send_lock = threading.Lock()
        self._metrics_lock = threading.Lock()
        self._rx_thread = None
        self._last_pos = (0.0, 200.0, 0.0)
        self.reset_metrics()

    def reset_metrics(self):
        with self._metrics_lock:
            self._t0 = time.perf_counter()
            self.wire_bytes = 0
            self.uncompressed_bytes = 0
            self.total_packets = 0
            self.chunk_packets = 0
            self.section_delta_packets = 0
            self.block_update_packets = 0
            self.light_packets = 0
            self.last_world_packet_ms = -1.0

    def get_metrics(self) -> dict:
        with self._metrics_lock:
            return {
                "wireBytes": self.wire_bytes,
                "uncompressedBytes": self.uncompressed_bytes,
                "totalPackets": self.total_packets,
                "chunkPackets": self.chunk_packets,
                "sectionDeltaPackets": self.section_delta_packets,
                "blockUpdatePackets": self.block_update_packets,
                "lightPackets": self.light_packets,
                "worldPackets": (
                    self.chunk_packets + self.section_delta_packets
                    + self.block_update_packets + self.light_packets
                ),
                "lastWorldPacketMs": round(self.last_world_packet_ms, 2),
            }

    def connect(self, timeout_s: float = 30.0):
        self.sock = socket.create_connection((self.host, self.port), timeout=60.0)
        self.sock.settimeout(60.0)
        self.state = "login"
        self._send_packet(0x00, (
            pack_varint(PROTOCOL_1_21_1)
            + pack_string(self.host)
            + struct.pack(">H", self.port)
            + pack_varint(2)
        ))
        self._send_packet(0x00, pack_string(self.username) + offline_uuid(self.username))
        self._rx_thread = threading.Thread(target=self._read_loop, daemon=True)
        self._rx_thread.start()
        if not self.joined.wait(timeout=timeout_s):
            reason = self.disconnect_reason or "timed out waiting for Play join"
            raise TimeoutError(f"Mc1211Bot join failed: {reason}")

    def send_command(self, command: str):
        cmd = command.lstrip("/") if command.startswith("//") or command.startswith("/") else command
        # Preserve one slash for WE commands ("//set stone" -> "/set stone"), strip single "/" for "/bp ..." -> "bp ..."
        if command.startswith("//"):
            cmd = command[1:]
        elif command.startswith("/"):
            cmd = command[1:]
        else:
            cmd = command
        self._send_packet(0x04, pack_string(cmd))

    def close(self):
        self.closed = True
        if self.sock is not None:
            try:
                self.sock.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass
            try:
                self.sock.close()
            except OSError:
                pass
            self.sock = None

    def _recv_exact(self, n: int) -> bytes:
        buf = bytearray()
        while len(buf) < n:
            chunk = self.sock.recv(n - len(buf))
            if not chunk:
                raise EOFError("socket closed")
            buf.extend(chunk)
        return bytes(buf)

    def _read_varint_wire(self):
        num = 0
        raw_len = 0
        for i in range(5):
            b = self._recv_exact(1)[0]
            raw_len += 1
            num |= (b & 0x7F) << (7 * i)
            if not (b & 0x80):
                if num >= (1 << 31):
                    num -= 1 << 32
                return num, raw_len
        raise ValueError("wire varint too big")

    def _send_packet(self, packet_id: int, payload: bytes):
        body = pack_varint(packet_id) + payload
        with self._send_lock:
            if self.sock is None or self.closed:
                return
            if self.compression_threshold >= 0:
                if len(body) >= self.compression_threshold:
                    comp = zlib.compress(body)
                    inner = pack_varint(len(body)) + comp
                else:
                    inner = pack_varint(0) + body
            else:
                inner = body
            frame = pack_varint(len(inner)) + inner
            self.sock.sendall(frame)

    def _send_client_info(self):
        payload = (
            pack_string("en_us")
            + struct.pack(">b", 10)
            + pack_varint(0)
            + b"\x01"
            + struct.pack(">B", 0x7F)
            + pack_varint(1)
            + b"\x00\x01"
        )
        self._send_packet(0x00, payload)

    def _read_loop(self):
        while not self.closed:
            try:
                packet_len, len_bytes = self._read_varint_wire()
                raw = self._recv_exact(packet_len)
                wire_total = len_bytes + packet_len
                if self.compression_threshold >= 0:
                    data_len, pos = unpack_varint(raw, 0)
                    body = zlib.decompress(raw[pos:]) if data_len > 0 else raw[pos:]
                else:
                    body = raw
                pid, ppos = unpack_varint(body, 0)
                payload = body[ppos:]
                self._handle_packet(pid, payload, wire_total, len(body))
            except (EOFError, OSError, TimeoutError):
                break
            except Exception as exc:
                self.disconnect_reason = str(exc)
                break
        self.joined.set()

    def _handle_packet(self, pid: int, payload: bytes, wire_total: int, uncomp_total: int):
        if self.state == "login":
            if pid == 0x00:
                self.disconnect_reason, _ = unpack_string(payload, 0)
                self.closed = True
            elif pid == 0x03:
                self.compression_threshold, _ = unpack_varint(payload, 0)
            elif pid == 0x02:
                self._send_packet(0x03, b"")
                self.state = "config"
                self._send_client_info()
            return

        if self.state == "config":
            if pid == 0x00:
                key, _ = unpack_string(payload, 0)
                self._send_packet(0x01, pack_string(key) + b"\x00")
            elif pid == 0x02:
                self.disconnect_reason = "config disconnect"
                self.closed = True
            elif pid == 0x03:
                self._send_packet(0x03, b"")
                self.state = "play"
            elif pid == 0x04:
                self._send_packet(0x04, payload[:8])
            elif pid == 0x05:
                self._send_packet(0x05, payload[:4])
            elif pid == 0x0E:
                self._send_packet(0x07, pack_varint(0))
            return

        # Play state (protocol 767)
        with self._metrics_lock:
            self.wire_bytes += wire_total
            self.uncompressed_bytes += uncomp_total
            self.total_packets += 1
            kind = self.WORLD_PACKET_IDS.get(pid)
            if kind is not None:
                self.last_world_packet_ms = (time.perf_counter() - self._t0) * 1000.0
                if kind == "chunk":
                    self.chunk_packets += 1
                elif kind == "section":
                    self.section_delta_packets += 1
                elif kind == "block":
                    self.block_update_packets += 1
                elif kind == "light":
                    self.light_packets += 1

        if pid == 0x2B:
            self.joined.set()
        elif pid == 0x26:
            self._send_packet(0x18, payload[:8])
        elif pid == 0x35:
            self._send_packet(0x27, payload[:4])
        elif pid == 0x0C:
            self._send_packet(0x08, struct.pack(">f", 64.0))
        elif pid == 0x40:
            x, y, z, _yaw, _pitch, _flags = struct.unpack(">dddffB", payload[:33])
            tid, _ = unpack_varint(payload, 33)
            self._last_pos = (x, y, z)
            self._send_packet(0x00, pack_varint(tid))
            self._send_packet(0x1A, struct.pack(">ddd", x, y, z) + b"\x00")
        elif pid == 0x1D:
            self.disconnect_reason = "play disconnect"
            self.closed = True


def _self_test():
    for val in (0, 1, 127, 128, 767, 25565, 2097151, -1):
        enc = pack_varint(val)
        dec, end = unpack_varint(enc, 0)
        assert dec == val and end == len(enc), (val, dec, end)
    s_enc = pack_string("bp edit set stone")
    s_dec, s_end = unpack_string(s_enc, 0)
    assert s_dec == "bp edit set stone" and s_end == len(s_enc)
    assert len(offline_uuid("BenchPlayer")) == 16
    print("mc1211_bot self-test OK")


if __name__ == "__main__":
    if "--self-test" in sys.argv:
        _self_test()
