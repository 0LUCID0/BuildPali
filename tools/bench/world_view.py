"""What a Minecraft 1.21.1 client knows of the world, so a benchmark can tell a packet that changed something from a resend.

Reads chunk, light, section and block packets (protocol 767) only; nothing here looks inside a server.
"""

import struct
import sys

BLOCK, CHUNK, LIGHT, SECTION = 0x09, 0x27, 0x2A, 0x49
WORLD_PACKETS = (BLOCK, CHUNK, LIGHT, SECTION)
MIN_SECTION = -4
AIR = 0
DARK = bytes(2048)


class Reader:
    """Cursor over one packet's payload."""

    def __init__(self, buf: bytes):
        self.buf = buf
        self.pos = 0

    def varint(self) -> int:
        num = shift = 0
        while True:
            b = self.buf[self.pos]
            self.pos += 1
            num |= (b & 0x7F) << shift
            if not b & 0x80:
                return num
            shift += 7

    def take(self, n: int) -> bytes:
        out = self.buf[self.pos:self.pos + n]
        if len(out) != n:
            raise ValueError("packet ends early")
        self.pos += n
        return out

    def unpack(self, fmt: str):
        return struct.unpack(fmt, self.take(struct.calcsize(fmt)))

    def bits(self) -> int:
        """A BitSet: longs, lowest first."""
        longs = self.unpack(f">{self.varint()}Q")
        return sum(v << (64 * i) for i, v in enumerate(longs))

    def skip_nbt(self):
        """Network NBT: the root tag has no name."""
        kind = self.take(1)[0]
        if kind:
            self._skip_tag(kind)

    def _skip_tag(self, kind: int):
        fixed = {1: 1, 2: 2, 3: 4, 4: 8, 5: 4, 6: 8}
        if kind in fixed:
            self.take(fixed[kind])
        elif kind in (7, 11, 12):
            self.take(self.unpack(">i")[0] * {7: 1, 11: 4, 12: 8}[kind])
        elif kind == 8:
            self.take(self.unpack(">H")[0])
        elif kind == 9:
            item, count = self.unpack(">bi")
            for _ in range(count):
                self._skip_tag(item)
        elif kind == 10:
            while True:
                child = self.take(1)[0]
                if not child:
                    return
                self.take(self.unpack(">H")[0])
                self._skip_tag(child)
        else:
            raise ValueError(f"unknown NBT tag {kind}")


def read_container(r: Reader, size: int, max_palette_bits: int):
    """One paletted container as (raw bytes, state list maker): decoding waits until the raw bytes differ."""
    start = r.pos
    bits = r.take(1)[0]
    if bits == 0:
        value = r.varint()
        r.take(r.varint() * 8)
        return r.buf[start:r.pos], lambda: [value] * size
    palette = [r.varint() for _ in range(r.varint())] if bits <= max_palette_bits else None
    longs = r.unpack(f">{r.varint()}Q")

    def states():
        per, mask, out = 64 // bits, (1 << bits) - 1, []
        for v in longs:
            for _ in range(per):
                out.append(v & mask)
                v >>= bits
        del out[size:]
        return [palette[i] for i in out] if palette is not None else out

    return r.buf[start:r.pos], states


class ChunkView:
    """The last known content of one chunk."""

    def __init__(self):
        self.raw = {}
        self.blocks = {}
        self.light = {}

    def set_section(self, sy: int, raw: bytes, states) -> bool:
        if self.raw.get(sy) == raw:
            return False
        new = states()
        changed = self.blocks.get(sy) != new
        self.raw[sy], self.blocks[sy] = raw, new
        return changed

    def set_block(self, sy: int, index: int, state: int) -> bool:
        cells = self.blocks.get(sy)
        if cells is None:
            cells = self.blocks[sy] = [AIR] * 4096
        self.raw.pop(sy, None)
        if cells[index] == state:
            return False
        cells[index] = state
        return True

    def set_light(self, r: Reader) -> bool:
        masks = [r.bits() for _ in range(4)]
        changed = False
        for kind, (full, empty) in enumerate(((masks[0], masks[2]), (masks[1], masks[3]))):
            arrays = [r.take(r.varint()) for _ in range(r.varint())]
            for i in range(max(full.bit_length(), empty.bit_length())):
                if full >> i & 1:
                    new = arrays.pop(0)
                elif empty >> i & 1:
                    new = DARK
                else:
                    continue
                if self.light.get((kind, i)) != new:
                    self.light[(kind, i)] = new
                    changed = True
        return changed


def chunk_of(pid: int, payload: bytes):
    """The chunk a world packet is about."""
    r = Reader(payload)
    if pid == CHUNK:
        return r.unpack(">ii")
    if pid == LIGHT:
        return signed(r.varint(), 32), signed(r.varint(), 32)
    pos = r.unpack(">Q")[0]
    if pid == SECTION:
        return signed(pos >> 42, 22), signed(pos >> 20 & 0x3FFFFF, 22)
    return signed(pos >> 38, 26) >> 4, signed(pos >> 12 & 0x3FFFFFF, 26) >> 4


class Area:
    """
    The box an edit writes. Water, plants and the like change by themselves around the player, so only blocks in the box's
    sections count, and light in its chunks and their neighbours (light reaches 15 blocks).
    """

    def __init__(self, box):
        x1, y1, z1, x2, y2, z2 = (v >> 4 for v in box)
        self.x, self.y, self.z = (x1, x2), (y1, y2), (z1, z2)

    def near(self, x: int, z: int, reach: int = 1) -> bool:
        return self.x[0] - reach <= x <= self.x[1] + reach and self.z[0] - reach <= z <= self.z[1] + reach

    def holds(self, x: int, sy: int, z: int) -> bool:
        return self.near(x, z, 0) and self.y[0] <= sy <= self.y[1]


class WorldView:
    """Replays world packets in order and says which of them changed blocks or light the client already had."""

    def __init__(self):
        self.chunks = {}

    def apply(self, pid: int, payload: bytes, area: Area = None):
        """
        Returns (blocks changed, light changed), in the area when one is given. A chunk seen for the first time is no
        change: it only came into view.
        """
        cx, cz = chunk_of(pid, payload)
        counts = lambda sy: area is None or area.holds(cx, sy, cz)
        lit = area is None or area.near(cx, cz)
        r = Reader(payload)
        if pid == CHUNK:
            x, z = r.unpack(">ii")
            r.skip_nbt()
            data = Reader(r.take(r.varint()))
            first = (x, z) not in self.chunks
            chunk = self.chunks.setdefault((x, z), ChunkView())
            blocks, sy = False, MIN_SECTION
            while data.pos < len(data.buf):
                data.take(2)
                raw, states = read_container(data, 4096, 8)
                read_container(data, 64, 3)
                blocks |= chunk.set_section(sy, raw, states) and counts(sy)
                sy += 1
            for _ in range(r.varint()):
                r.take(3)
                r.varint()
                r.skip_nbt()
            light = chunk.set_light(r) and lit
            return (False, False) if first else (blocks, light)
        if pid == LIGHT:
            key = (r.varint(), r.varint())
            key = tuple(signed(v, 32) for v in key)
            if key not in self.chunks:
                return False, False
            return False, self.chunks[key].set_light(r) and lit
        if pid == SECTION:
            pos = r.unpack(">Q")[0]
            x, z, y = pos >> 42, pos >> 20 & 0x3FFFFF, pos & 0xFFFFF
            chunk = self.chunks.get((signed(x, 22), signed(z, 22)))
            changed = False
            for _ in range(r.varint()):
                v = r.varint()
                cell = v & 0xFFF
                if chunk is not None:
                    changed |= chunk.set_block(signed(y, 20), (cell & 15) << 8 | (cell >> 4 & 15) << 4 | cell >> 8, v >> 12)
            return changed and counts(signed(y, 20)), False
        if pid == BLOCK:
            pos = r.unpack(">Q")[0]
            x, z, y = signed(pos >> 38, 26), signed(pos >> 12 & 0x3FFFFFF, 26), signed(pos & 0xFFF, 12)
            chunk = self.chunks.get((x >> 4, z >> 4))
            if chunk is None:
                return False, False
            return chunk.set_block(y >> 4, (y & 15) << 8 | (z & 15) << 4 | x & 15, r.varint()) and counts(y >> 4), False
        return False, False


def signed(value: int, bits: int) -> int:
    return value - (1 << bits) if value >> (bits - 1) & 1 else value


def _varint(v: int) -> bytes:
    out = bytearray()
    while True:
        out.append(v & 0x7F | (0x80 if v > 0x7F else 0))
        v >>= 7
        if not v:
            return bytes(out)


def _self_test():
    biome = b"\x00\x01\x00"

    def light_data(sky=None):
        if sky is None:
            return b"\x00\x00\x00\x00\x00\x00"
        return b"\x01" + struct.pack(">Q", 1) + b"\x00\x00\x00" + b"\x01" + _varint(2048) + sky + b"\x00"

    def chunk(sections, sky=None):
        data = b"".join(b"\x00\x00" + s + biome for s in sections)
        heightmaps = b"\x0a" + b"\x0c" + struct.pack(">H", 1) + b"M" + struct.pack(">iq", 1, 5) + b"\x00"
        return struct.pack(">ii", -1, 2) + heightmaps + _varint(len(data)) + data + b"\x00" + light_data(sky)

    stone = b"\x00\x01\x00"
    # the same uniform section written with a two-entry palette
    wide = b"\x04" + _varint(2) + _varint(1) + _varint(9) + _varint(256) + struct.pack(">256Q", *[0] * 256)
    view = WorldView()
    assert view.apply(CHUNK, chunk([stone])) == (False, False), "first sight is no change"
    assert view.apply(CHUNK, chunk([stone])) == (False, False), "identical resend"
    assert view.apply(CHUNK, chunk([wide])) == (False, False), "same blocks, other palette"
    assert view.apply(CHUNK, chunk([b"\x00\x02\x00"])) == (True, False)
    pos = (0x3FFFFF << 42) | (2 << 20) | (-4 & 0xFFFFF)
    delta = struct.pack(">Q", pos) + _varint(1) + _varint(7 << 12 | 3 << 8 | 5 << 4 | 1)
    assert view.apply(SECTION, delta) == (True, False)
    assert view.apply(SECTION, delta) == (False, False), "repeated delta"
    assert view.chunks[(-1, 2)].blocks[-4][1 << 8 | 5 << 4 | 3] == 7
    # the same cell as a single block packet: x=-13, y=-63, z=37
    one = struct.pack(">Q", (-13 & 0x3FFFFFF) << 38 | 37 << 12 | (-63 & 0xFFF))
    assert view.apply(BLOCK, one + _varint(7)) == (False, False), "both packets name the same cell"
    assert view.apply(BLOCK, one + _varint(8)) == (True, False)
    where = _varint(0xFFFFFFFF) + _varint(2)
    lit = bytes([255]) * 2048
    assert view.apply(LIGHT, where + light_data(lit)) == (False, True)
    assert view.apply(LIGHT, where + light_data(lit)) == (False, False), "repeated light"
    assert view.apply(LIGHT, where + light_data()) == (False, False), "nothing sent, nothing changed"
    # x=-13..-10, z=37: chunk (-1, 2), its light reaches chunk (-2, 2); a box two chunks away sees neither
    here, away = Area((-13, -63, 37, -10, -60, 37)), Area((32, -63, 37, 40, -60, 37))
    above = Area((-13, 0, 37, -10, 5, 37))
    assert view.apply(BLOCK, one + _varint(9), here) == (True, False)
    assert view.apply(BLOCK, one + _varint(8), away) == (False, False), "a change elsewhere is not the edit's"
    assert view.apply(BLOCK, one + _varint(9), above) == (False, False), "nor one in another section"
    assert view.apply(LIGHT, where + light_data(DARK), away) == (False, False)
    assert view.apply(LIGHT, where + light_data(lit), Area((0, 0, 32, 5, 5, 40))) == (False, True), "light of a neighbour"
    assert [chunk_of(*p) for p in ((CHUNK, chunk([stone])), (LIGHT, where), (SECTION, delta), (BLOCK, one))] == [(-1, 2)] * 4
    print("world_view self-test OK")


if __name__ == "__main__":
    if "--self-test" in sys.argv:
        _self_test()
