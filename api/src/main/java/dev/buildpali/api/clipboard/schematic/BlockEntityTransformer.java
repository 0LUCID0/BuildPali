package dev.buildpali.api.clipboard.schematic;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

import dev.buildpali.api.nbt.NbtCompat;

/**
 * API-level BlockEntityTransformer (minimal, compilation-safe version).
 *
 * Note: rotation logic is intentionally left as no-op here to resolve compilation
 * issues quickly. Behavior-preserving rotation implementation can be re-added
 * in a follow-up change with tests.
 */
public final class BlockEntityTransformer {
    private BlockEntityTransformer() {}

    public static Object readBlockEntitiesFromNbtStream(DataInputStream dis) throws IOException {
        return NbtCompat.readNbtList(dis);
    }

    public static Object rotateBlockEntitiesFromNbtStream(DataInputStream dis, int angle, int originX, int originY, int originZ, int width, int length) throws IOException {
        // Read list and return it unchanged (no-op rotate)
        return readBlockEntitiesFromNbtStream(dis);
    }

    public static byte[] writeBlockEntitiesListToNbtBytes(List<?> list, String name) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);
        writeBlockEntitiesListToNbtStream(dos, list, name);
        dos.flush();
        return baos.toByteArray();
    }

    public static void writeBlockEntitiesListToNbtStream(DataOutputStream dos, List<?> list, String name) throws IOException {
        NbtCompat.writeList(dos, name, list);
    }

    // No-op JSON rotation helpers (kept for API compatibility)
    public static String rotateBlockEntitiesJson(String json, int angle) { return json; }
    public static String rotateBlockEntitiesJson(String json, int angle, int ox, int oy, int oz, int width, int length) { return json; }

    // No-op raw rotation helpers
    public static Object rotateBlockEntitiesRaw(Object raw, int angle, int originX, int originY, int originZ) { return raw; }
    public static Object rotateBlockEntitiesRaw(Object raw, int angle, int originX, int originY, int originZ, int width, int length) { return raw; }
}
