"""Passes a real game client's connection to a local server through and notes what the server sent it: command lists, completions, mod messages."""
import socket
import threading
import zlib

import server_safety as base
from mc1211_bot import unpack_string, unpack_varint

LOGIN, CONFIGURATION, PLAY = range(3)
OWN_TYPES_FROM = 54   # the argument types of Minecraft 1.21.1 itself are numbered 0 to 53
SCORE_HOLDER = 30


class WireTap:
    """Listens on {@code port}; {@code trees}, {@code completions} and {@code channels} are of the latest connection."""

    def __init__(self, port=25571):
        self.port = port
        self.trees, self.completions, self.channels = [], [], []
        self.listener = socket.create_server(("127.0.0.1", port))
        threading.Thread(target=self._accept, daemon=True).start()

    def close(self):
        self.listener.close()

    def _accept(self):
        while True:
            try:
                client, _ = self.listener.accept()
            except OSError:
                return
            self.trees, self.completions, self.channels = [], [], []
            server = socket.create_connection(("127.0.0.1", base.bench.SERVER_PORT))
            threading.Thread(target=self._pass, args=(client, server, None), daemon=True).start()
            threading.Thread(target=self._pass, args=(server, client, _Reader(self)), daemon=True).start()

    @staticmethod
    def _pass(source, target, reader):
        try:
            while data := source.recv(65536):
                target.sendall(data)
                if reader:
                    reader.feed(data)
        except OSError:
            pass
        for s in (source, target):
            try:
                s.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass

    @staticmethod
    def types_of(tree, name="pattern"):
        """The numbers that follow an argument called {@code name} (after a word of that name: another node's flags, below 30)."""
        key, at, found = base.pack_string(name), -1, set()
        while (at := tree.find(key, at + 1)) >= 0:
            found.add(unpack_varint(tree, at + len(key))[0])
        return found


class _Reader:
    """What the server sends, cut into packets; an offline server does not encrypt."""

    def __init__(self, tap):
        self.tap, self.data, self.phase, self.packed = tap, b"", LOGIN, False

    def feed(self, data):
        self.data += data
        while True:
            try:
                size, start = unpack_varint(self.data, 0)
            except EOFError:   # the size itself is not all here yet
                return
            if len(self.data) < start + size:
                return
            body, self.data = self.data[start:start + size], self.data[start + size:]
            if self.packed:
                full, at = unpack_varint(body, 0)
                body = zlib.decompress(body[at:]) if full else body[at:]
            number, at = unpack_varint(body, 0)
            self.packet(number, body[at:])

    def packet(self, number, body):
        if self.phase == LOGIN:
            if number == 0x03:
                self.packed = unpack_varint(body, 0)[0] >= 0
            elif number == 0x02:
                self.phase = CONFIGURATION
        elif self.phase == CONFIGURATION:
            if number == 0x01:
                self.tap.channels.append(unpack_string(body, 0)[0])
            elif number == 0x03:
                self.phase = PLAY
        elif number == 0x11:
            self.tap.trees.append(body)
        elif number == 0x10:
            self.tap.completions.append(body)
        elif number == 0x19:
            self.tap.channels.append(unpack_string(body, 0)[0])
        elif number == 0x69:
            self.phase = CONFIGURATION
