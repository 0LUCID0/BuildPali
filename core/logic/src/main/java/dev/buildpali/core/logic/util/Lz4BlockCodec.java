package dev.buildpali.core.logic.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Compresses internal runtime data (undo batches, clipboard swap) with a dependency-free LZ4, plus fast byte buffers.
 *
 * <p>Parts: framed compress/decompress · raw LZ4 block encoder · block decoder · {@code FastByteWriter} ·
 * {@code FastByteReader}
 *
 * <p>Designed for internal runtime data (batch undo compression, clipboard disk swap,
 * streaming deltas) where external format compatibility is unnecessary and low-CPU,
 * allocation-light compression is preferred over GZIP.</p>
 */
public final class Lz4BlockCodec {

    private static final int MIN_MATCH = 4;
    private static final int LAST_LITERALS = 5;
    private static final int MF_LIMIT = 12;
    private static final int MAX_DISTANCE = 65535;
    private static final int HASH_LOG = 12;
    private static final int HASH_SIZE = 1 << HASH_LOG;
    private static final int SKIP_TRIGGER = 6;

    // Internal frame header: "BPC1" (4B) + codec (1B) + uncompressedLength (4B)
    private static final byte MAGIC_0 = 'B';
    private static final byte MAGIC_1 = 'P';
    private static final byte MAGIC_2 = 'C';
    private static final byte MAGIC_3 = '1';
    private static final int FRAME_HEADER_BYTES = 9;
    private static final byte CODEC_NONE = 0;
    private static final byte CODEC_LZ4 = 1;

    private Lz4BlockCodec() {}

    /**
     * Returns true if {@code data} starts with the {@code BPC1} frame magic header.
     */
    public static boolean isFrame(byte[] data) {
        return data != null
            && data.length >= FRAME_HEADER_BYTES
            && data[0] == MAGIC_0
            && data[1] == MAGIC_1
            && data[2] == MAGIC_2
            && data[3] == MAGIC_3;
    }

    /**
     * Compresses {@code raw[0..rawLen)} into a framed byte array, falling back to
     * uncompressed storage if LZ4 does not reduce size.
     */
    public static byte[] compressFrame(byte[] raw, int rawLen) {
        if (rawLen < 0 || rawLen > raw.length) {
            throw new IllegalArgumentException("Invalid rawLen: " + rawLen);
        }
        if (rawLen == 0) {
            byte[] empty = new byte[FRAME_HEADER_BYTES];
            writeFrameHeader(empty, CODEC_NONE, 0);
            return empty;
        }

        byte[] lz4Buf = new byte[maxCompressedLength(rawLen)];
        int lz4Len = compressBlockInto(raw, 0, rawLen, lz4Buf, 0);
        if (lz4Len < rawLen) {
            byte[] frame = new byte[FRAME_HEADER_BYTES + lz4Len];
            writeFrameHeader(frame, CODEC_LZ4, rawLen);
            System.arraycopy(lz4Buf, 0, frame, FRAME_HEADER_BYTES, lz4Len);
            return frame;
        }

        byte[] frame = new byte[FRAME_HEADER_BYTES + rawLen];
        writeFrameHeader(frame, CODEC_NONE, rawLen);
        System.arraycopy(raw, 0, frame, FRAME_HEADER_BYTES, rawLen);
        return frame;
    }

    /**
     * Decompresses a {@code BPC1} frame created by {@link #compressFrame(byte[], int)}.
     */
    public static byte[] decompressFrame(byte[] frame) throws IOException {
        if (!isFrame(frame)) {
            throw new IOException("Invalid BPC1 frame header");
        }
        byte codec = frame[4];
        int uncompressedLen = readIntBE(frame, 5);
        if (uncompressedLen < 0) {
            throw new IOException("Negative uncompressed length: " + uncompressedLen);
        }
        int payloadLen = frame.length - FRAME_HEADER_BYTES;
        if (codec == CODEC_NONE) {
            if (payloadLen != uncompressedLen) {
                throw new IOException("Corrupt raw frame length: expected " + uncompressedLen + ", got " + payloadLen);
            }
            return Arrays.copyOfRange(frame, FRAME_HEADER_BYTES, frame.length);
        }
        if (codec == CODEC_LZ4) {
            try {
                return decompressBlock(frame, FRAME_HEADER_BYTES, payloadLen, uncompressedLen);
            } catch (IllegalArgumentException e) {
                throw new IOException("Corrupt LZ4 frame payload", e);
            }
        }
        throw new IOException("Unsupported BPC1 codec id: " + codec);
    }

    /**
     * Returns the worst-case compressed size for a standard LZ4 block of {@code inputLen} bytes.
     */
    public static int maxCompressedLength(int inputLen) {
        if (inputLen < 0) {
            throw new IllegalArgumentException("Negative inputLen: " + inputLen);
        }
        return inputLen + (inputLen / 255) + 16;
    }

    /**
     * Compresses {@code src[srcOff..srcOff+srcLen)} into a standard LZ4 block byte array.
     */
    public static byte[] compressBlock(byte[] src, int srcOff, int srcLen) {
        if (srcOff < 0 || srcLen < 0 || srcOff + srcLen > src.length) {
            throw new IllegalArgumentException("Invalid source bounds");
        }
        byte[] dst = new byte[maxCompressedLength(srcLen)];
        int len = compressBlockInto(src, srcOff, srcLen, dst, 0);
        return Arrays.copyOf(dst, len);
    }

    private static int compressBlockInto(byte[] src, int srcOff, int srcLen, byte[] dst, int dstOff) {
        int outPos = dstOff;
        int srcEnd = srcOff + srcLen;
        int anchor = srcOff;

        if (srcLen >= MF_LIMIT + 1) {
            int[] hashTable = new int[HASH_SIZE];
            int mfLimit = srcEnd - MF_LIMIT;
            int matchLimit = srcEnd - LAST_LITERALS;
            int ip = srcOff + 1;

            outer:
            while (true) {
                int forwardIp = ip;
                int step = 1;
                int searchMatchNb = 1 << SKIP_TRIGGER;
                int ref;

                while (true) {
                    ip = forwardIp;
                    forwardIp += step;
                    step = searchMatchNb++ >>> SKIP_TRIGGER;

                    if (forwardIp > mfLimit) {
                        break outer;
                    }

                    int val = readIntLE(src, ip);
                    int h = hash4(val);
                    // Store (offsetFromSrcOff + 1) so 0 cleanly means empty
                    ref = srcOff + hashTable[h] - 1;
                    hashTable[h] = (ip - srcOff) + 1;

                    if (ref >= srcOff && (ip - ref) <= MAX_DISTANCE && readIntLE(src, ref) == val) {
                        break;
                    }
                }

                // Extend backwards toward anchor
                while (ip > anchor && ref > srcOff && src[ip - 1] == src[ref - 1]) {
                    ip--;
                    ref--;
                }

                int litLen = ip - anchor;
                int tokenPos = outPos++;
                int token;
                if (litLen >= 15) {
                    token = 0xF0;
                    outPos = writeExtendedLength(dst, outPos, litLen - 15);
                } else {
                    token = litLen << 4;
                }
                System.arraycopy(src, anchor, dst, outPos, litLen);
                outPos += litLen;

                // Encode match and check for consecutive matches
                while (true) {
                    int offset = ip - ref;
                    dst[outPos++] = (byte) offset;
                    dst[outPos++] = (byte) (offset >>> 8);

                    ip += MIN_MATCH;
                    ref += MIN_MATCH;
                    int matchStart = ip;
                    while (ip < matchLimit && src[ip] == src[ref]) {
                        ip++;
                        ref++;
                    }
                    int extraMatchLen = ip - matchStart;
                    if (extraMatchLen >= 15) {
                        dst[tokenPos] = (byte) (token | 0x0F);
                        outPos = writeExtendedLength(dst, outPos, extraMatchLen - 15);
                    } else {
                        dst[tokenPos] = (byte) (token | extraMatchLen);
                    }

                    anchor = ip;
                    if (ip > mfLimit) {
                        break outer;
                    }

                    hashTable[hash4(readIntLE(src, ip - 2))] = (ip - 2 - srcOff) + 1;
                    int nextVal = readIntLE(src, ip);
                    int h = hash4(nextVal);
                    ref = srcOff + hashTable[h] - 1;
                    hashTable[h] = (ip - srcOff) + 1;

                    if (ref >= srcOff && (ip - ref) <= MAX_DISTANCE && readIntLE(src, ref) == nextVal) {
                        tokenPos = outPos++;
                        token = 0;
                    } else {
                        ip++;
                        break;
                    }
                }
            }
        }

        // Emit trailing literals
        int lastLiterals = srcEnd - anchor;
        if (lastLiterals > 0 || outPos == dstOff) {
            if (lastLiterals >= 15) {
                dst[outPos++] = (byte) 0xF0;
                outPos = writeExtendedLength(dst, outPos, lastLiterals - 15);
            } else {
                dst[outPos++] = (byte) (lastLiterals << 4);
            }
            System.arraycopy(src, anchor, dst, outPos, lastLiterals);
            outPos += lastLiterals;
        }

        return outPos - dstOff;
    }

    /**
     * Decompresses a standard LZ4 block whose exact decompressed length is {@code expectedOutLen}.
     */
    public static byte[] decompressBlock(byte[] src, int srcOff, int srcLen, int expectedOutLen) {
        if (srcOff < 0 || srcLen < 0 || expectedOutLen < 0 || srcOff + srcLen > src.length) {
            throw new IllegalArgumentException("Invalid source or output length");
        }
        if (expectedOutLen == 0) {
            return new byte[0];
        }

        byte[] dst = new byte[expectedOutLen];
        int ip = srcOff;
        int srcEnd = srcOff + srcLen;
        int op = 0;

        while (ip < srcEnd) {
            int token = src[ip++] & 0xFF;

            int litLen = token >>> 4;
            if (litLen == 15) {
                int add;
                do {
                    if (ip >= srcEnd) {
                        throw new IllegalArgumentException("Truncated LZ4 literal length");
                    }
                    add = src[ip++] & 0xFF;
                    litLen += add;
                } while (add == 255);
            }

            if (ip + litLen > srcEnd || op + litLen > expectedOutLen) {
                throw new IllegalArgumentException("Corrupt LZ4 literal bounds");
            }
            System.arraycopy(src, ip, dst, op, litLen);
            ip += litLen;
            op += litLen;

            if (ip >= srcEnd) {
                break;
            }

            if (ip + 2 > srcEnd) {
                throw new IllegalArgumentException("Truncated LZ4 match offset");
            }
            int offset = (src[ip] & 0xFF) | ((src[ip + 1] & 0xFF) << 8);
            ip += 2;
            if (offset <= 0 || offset > op) {
                throw new IllegalArgumentException("Invalid LZ4 match offset: " + offset);
            }

            int matchLen = (token & 0x0F) + MIN_MATCH;
            if ((token & 0x0F) == 15) {
                int add;
                do {
                    if (ip >= srcEnd) {
                        throw new IllegalArgumentException("Truncated LZ4 match length");
                    }
                    add = src[ip++] & 0xFF;
                    matchLen += add;
                } while (add == 255);
            }

            if (op + matchLen > expectedOutLen) {
                throw new IllegalArgumentException("LZ4 match overflows expected output length");
            }

            if (offset >= matchLen) {
                System.arraycopy(dst, op - offset, dst, op, matchLen);
                op += matchLen;
            } else if (offset == 1) {
                Arrays.fill(dst, op, op + matchLen, dst[op - 1]);
                op += matchLen;
            } else {
                for (int i = 0; i < matchLen; i++) {
                    dst[op + i] = dst[op - offset + i];
                }
                op += matchLen;
            }
        }

        if (op != expectedOutLen) {
            throw new IllegalArgumentException("Decompressed length mismatch: expected " + expectedOutLen + ", got " + op);
        }
        return dst;
    }

    private static int writeExtendedLength(byte[] dst, int outPos, int len) {
        while (len >= 255) {
            dst[outPos++] = (byte) 255;
            len -= 255;
        }
        dst[outPos++] = (byte) len;
        return outPos;
    }

    private static int hash4(int val) {
        return ((val * -1640531535) >>> (32 - HASH_LOG)) & (HASH_SIZE - 1);
    }

    private static int readIntLE(byte[] buf, int off) {
        return (buf[off] & 0xFF)
            | ((buf[off + 1] & 0xFF) << 8)
            | ((buf[off + 2] & 0xFF) << 16)
            | ((buf[off + 3] & 0xFF) << 24);
    }

    private static int readIntBE(byte[] buf, int off) {
        return ((buf[off] & 0xFF) << 24)
            | ((buf[off + 1] & 0xFF) << 16)
            | ((buf[off + 2] & 0xFF) << 8)
            | (buf[off + 3] & 0xFF);
    }

    private static void writeFrameHeader(byte[] buf, byte codec, int uncompressedLen) {
        buf[0] = MAGIC_0;
        buf[1] = MAGIC_1;
        buf[2] = MAGIC_2;
        buf[3] = MAGIC_3;
        buf[4] = codec;
        buf[5] = (byte) (uncompressedLen >>> 24);
        buf[6] = (byte) (uncompressedLen >>> 16);
        buf[7] = (byte) (uncompressedLen >>> 8);
        buf[8] = (byte) uncompressedLen;
    }

    /**
     * Growable flat byte-array writer supporting VarInt, ZigZag VarLong, and UTF-8 strings
     * without {@code DataOutputStream} overhead.
     */
    public static final class FastByteWriter {
        private byte[] buf;
        private int size;

        public FastByteWriter(int initialCapacity) {
            this.buf = new byte[Math.max(16, initialCapacity)];
        }

        public byte[] buffer() {
            return buf;
        }

        public int size() {
            return size;
        }

        public byte[] toFramedBytes() {
            return compressFrame(buf, size);
        }

        public byte[] toRawBytes() {
            return Arrays.copyOf(buf, size);
        }

        public void writeByte(int b) {
            ensureCapacity(1);
            buf[size++] = (byte) b;
        }

        public void writeBoolean(boolean v) {
            writeByte(v ? 1 : 0);
        }

        public void writeShortBE(int v) {
            ensureCapacity(2);
            buf[size++] = (byte) (v >>> 8);
            buf[size++] = (byte) v;
        }

        public void writeIntBE(int v) {
            ensureCapacity(4);
            buf[size++] = (byte) (v >>> 24);
            buf[size++] = (byte) (v >>> 16);
            buf[size++] = (byte) (v >>> 8);
            buf[size++] = (byte) v;
        }

        public void writeLongBE(long v) {
            ensureCapacity(8);
            buf[size++] = (byte) (v >>> 56);
            buf[size++] = (byte) (v >>> 48);
            buf[size++] = (byte) (v >>> 40);
            buf[size++] = (byte) (v >>> 32);
            buf[size++] = (byte) (v >>> 24);
            buf[size++] = (byte) (v >>> 16);
            buf[size++] = (byte) (v >>> 8);
            buf[size++] = (byte) v;
        }

        public void writeDouble(double v) {
            writeLongBE(Double.doubleToRawLongBits(v));
        }

        public void writeBytes(byte[] src, int off, int len) {
            if (len < 0 || off < 0 || off + len > src.length) {
                throw new IllegalArgumentException("Invalid byte slice");
            }
            if (len == 0) {
                return;
            }
            ensureCapacity(len);
            System.arraycopy(src, off, buf, size, len);
            size += len;
        }

        public void writeVarInt(int value) {
            ensureCapacity(5);
            int v = value;
            while ((v & ~0x7F) != 0) {
                buf[size++] = (byte) ((v & 0x7F) | 0x80);
                v >>>= 7;
            }
            buf[size++] = (byte) v;
        }

        public void writeZigZagVarInt(int value) {
            writeVarInt((value << 1) ^ (value >> 31));
        }

        public void writeVarLong(long value) {
            ensureCapacity(10);
            long v = value;
            while ((v & ~0x7FL) != 0L) {
                buf[size++] = (byte) (((int) v & 0x7F) | 0x80);
                v >>>= 7;
            }
            buf[size++] = (byte) v;
        }

        public void writeZigZagVarLong(long value) {
            writeVarLong((value << 1) ^ (value >> 63));
        }

        public void writeString(String s) {
            if (s == null || s.isEmpty()) {
                writeVarInt(0);
                return;
            }
            byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
            writeVarInt(utf8.length);
            ensureCapacity(utf8.length);
            System.arraycopy(utf8, 0, buf, size, utf8.length);
            size += utf8.length;
        }

        private void ensureCapacity(int extra) {
            int required = size + extra;
            if (required <= buf.length) {
                return;
            }
            int next = Math.max(required, buf.length + (buf.length >>> 1) + 16);
            buf = Arrays.copyOf(buf, next);
        }
    }

    /**
     * Flat byte-array reader matching {@link FastByteWriter}.
     */
    public static final class FastByteReader {
        private final byte[] buf;
        private final int end;
        private int pos;

        public FastByteReader(byte[] buf) {
            this(buf, 0, buf.length);
        }

        public FastByteReader(byte[] buf, int offset, int length) {
            if (offset < 0 || length < 0 || offset + length > buf.length) {
                throw new IllegalArgumentException("Invalid buffer slice");
            }
            this.buf = buf;
            this.pos = offset;
            this.end = offset + length;
        }

        public int position() {
            return pos;
        }

        public int remaining() {
            return end - pos;
        }

        public void seek(int targetPos) throws IOException {
            if (targetPos < 0 || targetPos > end) {
                throw new IOException("Seek out of bounds: " + targetPos);
            }
            this.pos = targetPos;
        }

        public void skip(int n) throws IOException {
            if (n < 0 || pos + n > end) {
                throw new IOException("Skip out of bounds: " + n);
            }
            this.pos += n;
        }

        public int readByte() throws IOException {
            if (pos >= end) {
                throw new IOException("Unexpected end of compressed stream");
            }
            return buf[pos++] & 0xFF;
        }

        public boolean readBoolean() throws IOException {
            return readByte() != 0;
        }

        public int readShortBE() throws IOException {
            if (pos + 2 > end) {
                throw new IOException("Unexpected end of stream reading short");
            }
            int v = ((buf[pos] & 0xFF) << 8) | (buf[pos + 1] & 0xFF);
            pos += 2;
            return v;
        }

        public int readIntBE() throws IOException {
            if (pos + 4 > end) {
                throw new IOException("Unexpected end of stream reading int");
            }
            int v = ((buf[pos] & 0xFF) << 24)
                | ((buf[pos + 1] & 0xFF) << 16)
                | ((buf[pos + 2] & 0xFF) << 8)
                | (buf[pos + 3] & 0xFF);
            pos += 4;
            return v;
        }

        public long readLongBE() throws IOException {
            if (pos + 8 > end) {
                throw new IOException("Unexpected end of stream reading long");
            }
            long v = ((long) (buf[pos] & 0xFF) << 56)
                | ((long) (buf[pos + 1] & 0xFF) << 48)
                | ((long) (buf[pos + 2] & 0xFF) << 40)
                | ((long) (buf[pos + 3] & 0xFF) << 32)
                | ((long) (buf[pos + 4] & 0xFF) << 24)
                | ((long) (buf[pos + 5] & 0xFF) << 16)
                | ((long) (buf[pos + 6] & 0xFF) << 8)
                | ((long) (buf[pos + 7] & 0xFF));
            pos += 8;
            return v;
        }

        public double readDouble() throws IOException {
            return Double.longBitsToDouble(readLongBE());
        }

        public byte[] readBytes(int len) throws IOException {
            if (len < 0 || pos + len > end) {
                throw new IOException("Invalid byte slice length: " + len);
            }
            byte[] out = Arrays.copyOfRange(buf, pos, pos + len);
            pos += len;
            return out;
        }

        public int readVarInt() throws IOException {
            int result = 0;
            int shift = 0;
            while (true) {
                int b = readByte();
                result |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    return result;
                }
                shift += 7;
                if (shift > 28) {
                    throw new IOException("Malformed VarInt");
                }
            }
        }

        public int readZigZagVarInt() throws IOException {
            int encoded = readVarInt();
            return (encoded >>> 1) ^ -(encoded & 1);
        }

        public long readVarLong() throws IOException {
            long result = 0L;
            int shift = 0;
            while (true) {
                long b = readByte();
                result |= (b & 0x7FL) << shift;
                if ((b & 0x80L) == 0L) {
                    return result;
                }
                shift += 7;
                if (shift > 63) {
                    throw new IOException("Malformed VarLong");
                }
            }
        }

        public long readZigZagVarLong() throws IOException {
            long encoded = readVarLong();
            return (encoded >>> 1) ^ -(encoded & 1L);
        }

        public String readString() throws IOException {
            int len = readVarInt();
            if (len < 0 || pos + len > end) {
                throw new IOException("Invalid string length: " + len);
            }
            if (len == 0) {
                return "";
            }
            String s = new String(buf, pos, len, StandardCharsets.UTF_8);
            pos += len;
            return s;
        }
    }
}
