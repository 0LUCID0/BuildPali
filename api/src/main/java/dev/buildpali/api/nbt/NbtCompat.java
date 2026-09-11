package dev.buildpali.api.nbt;
import java.io.ByteArrayOutputStream;
import java.util.List;


import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.*;

/**
 * 공용 NBT 유틸리티: 간단한 NBT 값 읽기/쓰기 및 helper 메서드
 * 이 클래스는 경량화된 내부 구현을 제공하며 프로젝트 전반에서 중복 제거용으로 사용됩니다.
 */
public final class NbtCompat {

    private NbtCompat() {}

    public static Object readNbtValue(DataInputStream dis, int type) throws IOException {
        switch (type) {
            case 1: return dis.readByte();
            case 2: return dis.readShort();
            case 3: return dis.readInt();
            case 4: return dis.readLong();
            case 5: return dis.readFloat();
            case 6: return dis.readDouble();
            case 7: {
                int len = dis.readInt(); byte[] a = new byte[len]; dis.readFully(a); return a;
            }
            case 8: return dis.readUTF();
            case 9: return readNbtList(dis);
            case 10: return readNbtCompound(dis);
            case 11: {
                int len = dis.readInt(); int[] a = new int[len]; for (int i=0;i<len;i++) a[i]=dis.readInt(); return a;
            }
            case 12: {
                int len = dis.readInt(); long[] a = new long[len]; for (int i=0;i<len;i++) a[i]=dis.readLong(); return a;
            }
            default: return null;
        }
    }

    public static List<Object> readNbtList(DataInputStream dis) throws IOException {
        byte listType = dis.readByte();
        int listLen = dis.readInt();
        List<Object> list = new ArrayList<>(listLen);
        for (int i = 0; i < listLen; i++) {
            list.add(readNbtValue(dis, listType));
        }
        return list;
    }

    public static Map<String,Object> readNbtCompound(DataInputStream dis) throws IOException {
        Map<String,Object> map = new LinkedHashMap<>();
        while (true) {
            byte t = dis.readByte(); if (t==0) break;
            String name = dis.readUTF();
            Object v = readNbtValue(dis, t);
            map.put(name, v);
        }
        return map;
    }

    public static void skipTag(DataInputStream dis, int type) throws IOException {
        switch (type) {
            case 1: dis.readByte(); break;
            case 2: dis.readShort(); break;
            case 3: dis.readInt(); break;
            case 4: dis.readLong(); break;
            case 5: dis.readFloat(); break;
            case 6: dis.readDouble(); break;
            case 7: { int len = dis.readInt(); dis.skipBytes(len); break; }
            case 8: dis.readUTF(); break;
            case 9: {
                byte listType = dis.readByte();
                int listLen = dis.readInt();
                for (int i = 0; i < listLen; i++) skipTag(dis, listType);
                break;
            }
            case 10: {
                while (true) {
                    byte t = dis.readByte(); if (t==0) break; // end
                    dis.readUTF();
                    skipTag(dis, t);
                }
                break;
            }
            case 11: { int len = dis.readInt(); dis.skipBytes(len * 4); break; }
            case 12: { int len = dis.readInt(); dis.skipBytes(len * 8); break; }
        }
    }

    public static void writeTagName(DataOutputStream dos, int type, String name) throws IOException {
        dos.writeByte(type);
        dos.writeUTF(name);
    }

    public static void writeCompoundStart(DataOutputStream dos, String name) throws IOException {
        writeTagName(dos, 10, name);
    }

    public static void writeCompoundEnd(DataOutputStream dos) throws IOException {
        dos.writeByte(0);
    }

    public static void writeShort(DataOutputStream dos, String name, short value) throws IOException {
        writeTagName(dos, 2, name);
        dos.writeShort(value);
    }

    public static void writeInt(DataOutputStream dos, String name, int value) throws IOException {
        writeTagName(dos, 3, name);
        dos.writeInt(value);
    }

    public static void writeLong(DataOutputStream dos, String name, long value) throws IOException {
        writeTagName(dos, 4, name);
        dos.writeLong(value);
    }

    public static void writeString(DataOutputStream dos, String name, String value) throws IOException {
        writeTagName(dos, 8, name);
        dos.writeUTF(value != null ? value : "");
    }

    public static void writeByteArray(DataOutputStream dos, String name, byte[] data) throws IOException {
        writeTagName(dos, 7, name);
        dos.writeInt(data.length);
        dos.write(data);
    }

    public static void writeIntArray(DataOutputStream dos, String name, int[] arr) throws IOException {
        writeTagName(dos, 11, name);
        dos.writeInt(arr.length);
        for (int v: arr) dos.writeInt(v);
    }

    // Write a list tag for a list of simple values or compound maps
    public static void writeList(DataOutputStream dos, String name, List<?> list) throws IOException {
        dos.writeByte(9);
        dos.writeUTF(name);
        if (list == null || list.isEmpty()) {
            dos.writeByte(0);
            dos.writeInt(0);
            return;
        }
        // Determine element type
        byte elemType = 0;
        for (Object e: list) { if (e!=null) { elemType = tagForObject(e); break; } }
        if (elemType == 0) { dos.writeByte(0); dos.writeInt(0); return; }
        dos.writeByte(elemType);
        dos.writeInt(list.size());
        // For compound elements, write each as compound (assume Map<String,Object>)
        for (Object e: list) {
            writeValueByTag(dos, e, elemType);
        }
    }

    private static byte tagForObject(Object o) {
        if (o == null) return 0;
        if (o instanceof String) return 8;
        if (o instanceof Integer) return 3;
        if (o instanceof Long) return 4;
        if (o instanceof Short) return 2;
        if (o instanceof Byte) return 1;
        if (o instanceof Float) return 5;
        if (o instanceof Double) return 6;
        if (o instanceof byte[]) return 7;
        if (o instanceof int[]) return 11;
        if (o instanceof long[]) return 12;
        if (o instanceof List) return 9;
        if (o instanceof Map) return 10;
        return 8;
    }

    private static void writeValueByTag(DataOutputStream dos, Object obj, byte tag) throws IOException {
        switch (tag) {
            case 8: dos.writeUTF(obj == null ? "" : obj.toString()); break;
            case 3: dos.writeInt(((Number)obj).intValue()); break;
            case 4: dos.writeLong(((Number)obj).longValue()); break;
            case 2: dos.writeShort(((Number)obj).shortValue()); break;
            case 1: dos.writeByte(((Number)obj).byteValue()); break;
            case 5: dos.writeFloat(((Number)obj).floatValue()); break;
            case 6: dos.writeDouble(((Number)obj).doubleValue()); break;
            case 7: { byte[] a=(byte[])obj; dos.writeInt(a.length); dos.write(a); break; }
            case 11: { int[] a=(int[])obj; dos.writeInt(a.length); for (int v: a) dos.writeInt(v); break; }
            case 12: { long[] a=(long[])obj; dos.writeInt(a.length); for (long v: a) dos.writeLong(v); break; }
            case 9: { // nested list
                @SuppressWarnings("unchecked") List<Object> list = (List<Object>)obj;
                if (list.isEmpty()) { dos.writeByte(0); dos.writeInt(0); break; }
                byte elemType = tagForObject(list.get(0));
                dos.writeByte(elemType); dos.writeInt(list.size());
                for (Object e: list) writeValueByTag(dos, e, elemType);
                break; }
            case 10: { // compound
                @SuppressWarnings("unchecked") Map<String,Object> map = (Map<String,Object>)obj;
                for (Map.Entry<String,Object> en: map.entrySet()) {
                    Object v = en.getValue();
                    byte t = tagForObject(v);
                    dos.writeByte(t);
                    dos.writeUTF(en.getKey());
                    writeValueByTag(dos, v, t);
                }
                dos.writeByte(0);
                break; }
            default:
                dos.writeUTF(obj == null ? "" : obj.toString());
                break;
        }
    }

    // Varint encode/decode helpers used by schematic block data encoding
    public static byte[] encodeVarint(byte[] data) {
        if (data == null || data.length == 0) return new byte[0];
        ByteArrayOutputStream baos = new ByteArrayOutputStream(data.length);
        for (byte b : data) {
            int value = b & 0xFF;
            while ((value & ~0x7F) != 0) {
                baos.write((value & 0x7F) | 0x80);
                value >>>= 7;
            }
            baos.write(value);
        }
        return baos.toByteArray();
    }

    /**
     * One unsigned LEB128 varint per value (Sponge schematic block data). Unlike the
     * {@code byte[]} overload this carries palette indices past 255.
     */
    public static byte[] encodeVarint(int[] data) {
        if (data == null || data.length == 0) return new byte[0];
        ByteArrayOutputStream baos = new ByteArrayOutputStream(data.length);
        for (int v : data) {
            int value = v;
            while ((value & ~0x7F) != 0) {
                baos.write((value & 0x7F) | 0x80);
                value >>>= 7;
            }
            baos.write(value);
        }
        return baos.toByteArray();
    }

    public static int[] decodeVarint(byte[] data, int expectedSize) {
        int[] result = new int[expectedSize];
        int index = 0;
        int i = 0;
        while (i < data.length && index < expectedSize) {
            int value = 0;
            int shift = 0;
            while (i < data.length) {
                byte b = data[i++];
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) break;
                shift += 7;
            }
            result[index++] = value;
        }
        return result;
    }
}
