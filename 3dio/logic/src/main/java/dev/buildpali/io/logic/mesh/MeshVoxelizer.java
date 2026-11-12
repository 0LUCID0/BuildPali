package dev.buildpali.io.logic.mesh;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Vector3f;

import java.util.*;

/**
 * 일반 3D 삼각 메쉬를 마인크래프트 양식(계단, 반블록, 음영 하이라이트)으로 변환하는 지능형 복셀라이저.
 *
 * <p>단순한 사각 큐브의 계단 현상(Aliasing)을 방지하기 위해,
 * 삼각 면의 법선 벡터(Normal Vector)를 분석하여 경사면에 계단 블록(Stairs)을 올바른 방향({@code facing}, {@code half})으로
 * 자동 치환하고 수직/수평면에 음영 그라디언트를 적용합니다.</p>
 */
public final class MeshVoxelizer {

    public static final class VoxelizedMeshResult {
        private final Map<BlockPos3i, String> blocks;
        private final List<String> commands;
        private final int width;
        private final int height;
        private final int length;
        private final int stairCount;

        public VoxelizedMeshResult(Map<BlockPos3i, String> blocks, List<String> commands,
                                  int width, int height, int length, int stairCount) {
            this.blocks = Collections.unmodifiableMap(new LinkedHashMap<>(blocks));
            this.commands = Collections.unmodifiableList(new ArrayList<>(commands));
            this.width = width;
            this.height = height;
            this.length = length;
            this.stairCount = stairCount;
        }

        public Map<BlockPos3i, String> blocks() { return blocks; }
        public List<String> commands() { return commands; }
        public int totalBlocks() { return blocks.size(); }
        public int stairCount() { return stairCount; }
        public int width() { return width; }
        public int height() { return height; }
        public int length() { return length; }
    }

    private MeshVoxelizer() {}

    /**
     * 메쉬를 마인크래프트 블록 형태로 복셀화 및 재해석합니다.
     *
     * @param mesh 3D 삼각 메쉬
     * @param config 복셀화 및 팔레트 설정
     * @param originX 배치 중심 X
     * @param originY 배치 기준 바닥 Y
     * @param originZ 배치 중심 Z
     * @return 마인크래프트 양식으로 재해석된 복셀 결과
     */
    public static VoxelizedMeshResult voxelize(TriangleMesh mesh, VoxelizationConfig config,
                                              int originX, int originY, int originZ) {
        if (mesh == null || mesh.getTriangles().isEmpty()) {
            return new VoxelizedMeshResult(Collections.<BlockPos3i, String>emptyMap(),
                    Collections.<String>emptyList(), 0, 0, 0, 0);
        }

        float meshW = Math.max(0.001f, mesh.getWidth());
        float meshH = Math.max(0.001f, mesh.getHeight());
        float meshL = Math.max(0.001f, mesh.getLength());

        float scaleX = config.targetWidth() / meshW;
        float scaleY = config.targetHeight() / meshH;
        float scaleZ = config.targetLength() / meshL;
        float scale = Math.min(scaleX, Math.min(scaleY, scaleZ));

        float scaledW = meshW * scale;
        float scaledL = meshL * scale;

        float offsetX = originX - scaledW / 2f - mesh.getMinX() * scale;
        float offsetY = originY - mesh.getMinY() * scale;
        float offsetZ = originZ - scaledL / 2f - mesh.getMinZ() * scale;

        Map<BlockPos3i, Vector3f> surfaceNormals = new HashMap<>();

        // 1. 삼각 면 표면 복셀화
        for (TriangleMesh.Triangle tri : mesh.getTriangles()) {
            Vector3f p1 = transform(tri.v1, scale, offsetX, offsetY, offsetZ);
            Vector3f p2 = transform(tri.v2, scale, offsetX, offsetY, offsetZ);
            Vector3f p3 = transform(tri.v3, scale, offsetX, offsetY, offsetZ);

            int minVX = (int) Math.floor(Math.min(p1.getX(), Math.min(p2.getX(), p3.getX())));
            int maxVX = (int) Math.ceil(Math.max(p1.getX(), Math.max(p2.getX(), p3.getX())));
            int minVY = (int) Math.floor(Math.min(p1.getY(), Math.min(p2.getY(), p3.getY())));
            int maxVY = (int) Math.ceil(Math.max(p1.getY(), Math.max(p2.getY(), p3.getY())));
            int minVZ = (int) Math.floor(Math.min(p1.getZ(), Math.min(p2.getZ(), p3.getZ())));
            int maxVZ = (int) Math.ceil(Math.max(p1.getZ(), Math.max(p2.getZ(), p3.getZ())));

            for (int vx = minVX; vx <= maxVX; vx++) {
                for (int vy = minVY; vy <= maxVY; vy++) {
                    for (int vz = minVZ; vz <= maxVZ; vz++) {
                        float distSq = pointTriangleDistanceSq(vx + 0.5f, vy + 0.5f, vz + 0.5f, p1, p2, p3);
                        if (distSq <= 0.65f) { // 복셀 중심과 삼각면 거리 체크
                            BlockPos3i pos = new BlockPos3i(vx, vy, vz);
                            Vector3f exist = surfaceNormals.get(pos);
                            if (exist == null) {
                                surfaceNormals.put(pos, tri.normal);
                            } else {
                                // 법선 평균
                                surfaceNormals.put(pos, new Vector3f(
                                        (exist.getX() + tri.normal.getX()) * 0.5f,
                                        (exist.getY() + tri.normal.getY()) * 0.5f,
                                        (exist.getZ() + tri.normal.getZ()) * 0.5f
                                ));
                            }
                        }
                    }
                }
            }
        }

        // 2. 마인크래프트 양식 재해석 (계단/반블록/음영 변환)
        Map<BlockPos3i, String> finalBlocks = new LinkedHashMap<>();
        List<String> commands = new ArrayList<>();
        int stairCount = 0;

        for (Map.Entry<BlockPos3i, Vector3f> entry : surfaceNormals.entrySet()) {
            BlockPos3i pos = entry.getKey();
            Vector3f normal = entry.getValue();

            String blockState = interpretVoxel(normal, config);
            if (blockState.contains("stairs")) {
                stairCount++;
            }

            finalBlocks.put(pos, blockState);
            commands.add(String.format(Locale.ROOT, "/bp edit set %s @%d,%d,%d",
                    blockState, pos.getX(), pos.getY(), pos.getZ()));
        }

        return new VoxelizedMeshResult(finalBlocks, commands,
                (int) Math.ceil(scaledW), config.targetHeight(), (int) Math.ceil(scaledL), stairCount);
    }

    private static String interpretVoxel(Vector3f normal, VoxelizationConfig config) {
        float ny = normal.getY();
        float nx = normal.getX();
        float nz = normal.getZ();

        // 1) 경사면 스무딩 (법선 경사각이 ~45도 내외일 때 계단 블록 치환)
        if (config.smoothSlopesWithStairs() && Math.abs(ny) >= 0.35f && Math.abs(ny) <= 0.85f) {
            String facing;
            if (Math.abs(nx) >= Math.abs(nz)) {
                facing = (nx > 0) ? "east" : "west";
            } else {
                facing = (nz > 0) ? "south" : "north";
            }
            String half = (ny < 0) ? "top" : "bottom";
            return String.format(Locale.ROOT, "%s[facing=%s,half=%s]", config.stairBlock(), facing, half);
        }

        // 2) 거의 수평인 상향면 (천장/지붕 상단) -> 하이라이트 블록
        if (ny > 0.85f) {
            return config.highlightBlock();
        }

        // 3) 거의 수평인 하향면 (처마 밑/음영 부위) -> 섀도우 블록
        if (ny < -0.85f) {
            return config.shadowBlock();
        }

        // 4) 일반 수직 벽면
        return config.primaryBlock();
    }

    private static Vector3f transform(Vector3f v, float scale, float ox, float oy, float oz) {
        return new Vector3f(v.getX() * scale + ox, v.getY() * scale + oy, v.getZ() * scale + oz);
    }

    private static float pointTriangleDistanceSq(float px, float py, float pz, Vector3f a, Vector3f b, Vector3f c) {
        // 간략화된 투영 거리 계산 (삼각형 중심과의 근사 거리)
        float cx = (a.getX() + b.getX() + c.getX()) / 3f;
        float cy = (a.getY() + b.getY() + c.getY()) / 3f;
        float cz = (a.getZ() + b.getZ() + c.getZ()) / 3f;

        float dx = px - cx;
        float dy = py - cy;
        float dz = pz - cz;
        return dx * dx + dy * dy + dz * dz;
    }
}
