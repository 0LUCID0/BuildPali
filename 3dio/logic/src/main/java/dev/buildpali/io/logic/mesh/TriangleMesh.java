package dev.buildpali.io.logic.mesh;

import dev.buildpali.api.world.Vector3f;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 3차원 삼각 메쉬(Triangle Mesh) 데이터 모델.
 *
 * <p>Wavefront .OBJ 형식의 텍스트로부터 정점 및 면(Face)을 파싱하고,
 * 바운딩 박스 및 각 면의 법선 벡터(Normal Vector)를 연산합니다.</p>
 */
public final class TriangleMesh {

    public static final class Triangle {
        public final Vector3f v1;
        public final Vector3f v2;
        public final Vector3f v3;
        public final Vector3f normal;

        public Triangle(Vector3f v1, Vector3f v2, Vector3f v3) {
            this.v1 = v1;
            this.v2 = v2;
            this.v3 = v3;
            this.normal = computeNormal(v1, v2, v3);
        }

        private static Vector3f computeNormal(Vector3f a, Vector3f b, Vector3f c) {
            float abX = b.getX() - a.getX();
            float abY = b.getY() - a.getY();
            float abZ = b.getZ() - a.getZ();

            float acX = c.getX() - a.getX();
            float acY = c.getY() - a.getY();
            float acZ = c.getZ() - a.getZ();

            float nx = abY * acZ - abZ * acY;
            float ny = abZ * acX - abX * acZ;
            float nz = abX * acY - abY * acX;

            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-6f) return new Vector3f(0f, 1f, 0f);
            return new Vector3f(nx / len, ny / len, nz / len);
        }
    }

    private final List<Triangle> triangles;
    private final float minX, minY, minZ;
    private final float maxX, maxY, maxZ;

    public TriangleMesh(List<Triangle> triangles) {
        this.triangles = (triangles != null)
                ? Collections.unmodifiableList(new ArrayList<>(triangles))
                : Collections.<Triangle>emptyList();

        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;

        for (Triangle t : this.triangles) {
            minX = Math.min(minX, Math.min(t.v1.getX(), Math.min(t.v2.getX(), t.v3.getX())));
            minY = Math.min(minY, Math.min(t.v1.getY(), Math.min(t.v2.getY(), t.v3.getY())));
            minZ = Math.min(minZ, Math.min(t.v1.getZ(), Math.min(t.v2.getZ(), t.v3.getZ())));

            maxX = Math.max(maxX, Math.max(t.v1.getX(), Math.max(t.v2.getX(), t.v3.getX())));
            maxY = Math.max(maxY, Math.max(t.v1.getY(), Math.max(t.v2.getY(), t.v3.getY())));
            maxZ = Math.max(maxZ, Math.max(t.v1.getZ(), Math.max(t.v2.getZ(), t.v3.getZ())));
        }

        if (this.triangles.isEmpty()) {
            this.minX = this.minY = this.minZ = 0f;
            this.maxX = this.maxY = this.maxZ = 0f;
        } else {
            this.minX = minX; this.minY = minY; this.minZ = minZ;
            this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
        }
    }

    public List<Triangle> getTriangles() { return triangles; }
    public float getMinX() { return minX; }
    public float getMinY() { return minY; }
    public float getMinZ() { return minZ; }
    public float getMaxX() { return maxX; }
    public float getMaxY() { return maxY; }
    public float getMaxZ() { return maxZ; }
    public float getWidth() { return maxX - minX; }
    public float getHeight() { return maxY - minY; }
    public float getLength() { return maxZ - minZ; }

    /**
     * .OBJ 포맷 텍스트 문자열로부터 TriangleMesh를 파싱합니다.
     */
    public static TriangleMesh parseObj(String objContent) {
        if (objContent == null || objContent.trim().isEmpty()) {
            return new TriangleMesh(Collections.<Triangle>emptyList());
        }

        List<Vector3f> vertices = new ArrayList<>();
        List<Triangle> tris = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new StringReader(objContent))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("#") || line.isEmpty()) continue;

                if (line.startsWith("v ")) {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 4) {
                        float x = Float.parseFloat(parts[1]);
                        float y = Float.parseFloat(parts[2]);
                        float z = Float.parseFloat(parts[3]);
                        vertices.add(new Vector3f(x, y, z));
                    }
                } else if (line.startsWith("f ")) {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 4) {
                        int i1 = parseVertexIndex(parts[1], vertices.size());
                        int i2 = parseVertexIndex(parts[2], vertices.size());
                        int i3 = parseVertexIndex(parts[3], vertices.size());
                        if (i1 >= 0 && i2 >= 0 && i3 >= 0) {
                            tris.add(new Triangle(vertices.get(i1), vertices.get(i2), vertices.get(i3)));
                        }
                        // Quads to triangles (i1, i3, i4)
                        if (parts.length >= 5) {
                            int i4 = parseVertexIndex(parts[4], vertices.size());
                            if (i4 >= 0) {
                                tris.add(new Triangle(vertices.get(i1), vertices.get(i3), vertices.get(i4)));
                            }
                        }
                    }
                }
            }
        } catch (IOException ignored) {}

        return new TriangleMesh(tris);
    }

    private static int parseVertexIndex(String token, int totalVertices) {
        String idxStr = token;
        int slash = token.indexOf('/');
        if (slash != -1) idxStr = token.substring(0, slash);
        try {
            int idx = Integer.parseInt(idxStr);
            if (idx > 0) return idx - 1; // 1-based index to 0-based
            if (idx < 0) return totalVertices + idx; // negative index
        } catch (NumberFormatException ignored) {}
        return -1;
    }
}
