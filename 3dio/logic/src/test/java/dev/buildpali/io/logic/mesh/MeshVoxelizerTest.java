package dev.buildpali.io.logic.mesh;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pins that voxelizing an OBJ pyramid yields blocks, stair blocks with facing on its slopes, and valid /bp edit set commands. */
public class MeshVoxelizerTest {

    @Test
    public void testMeshParsingAndMinecraftStyling() {
        // 간단한 경사 피라미드 OBJ 텍스트 (정점 5개, 4개 경사 삼각면)
        String pyramidObj =
                "v 0.0 1.0 0.0\n" +   // 1: 정상
                "v -1.0 0.0 -1.0\n" + // 2: 밑면 NW
                "v 1.0 0.0 -1.0\n" +  // 3: 밑면 NE
                "v 1.0 0.0 1.0\n" +   // 4: 밑면 SE
                "v -1.0 0.0 1.0\n" +  // 5: 밑면 SW
                "f 1 2 3\n" + // 북쪽 경사면
                "f 1 3 4\n" + // 동쪽 경사면
                "f 1 4 5\n" + // 남쪽 경사면
                "f 1 5 2\n";  // 서쪽 경사면

        TriangleMesh mesh = TriangleMesh.parseObj(pyramidObj);
        assertNotNull(mesh);
        assertEquals(4, mesh.getTriangles().size(), "Should have 4 triangular faces");

        VoxelizationConfig config = VoxelizationConfig.builder()
                .targetDimensions(10, 8, 10)
                .smoothSlopes(true)
                .palette("minecraft:stone_bricks",
                         "minecraft:stone_brick_stairs",
                         "minecraft:stone_brick_slab",
                         "minecraft:smooth_stone",
                         "minecraft:deepslate_bricks")
                .build();

        MeshVoxelizer.VoxelizedMeshResult result = MeshVoxelizer.voxelize(mesh, config, 0, 64, 0);

        assertNotNull(result);
        assertFalse(result.blocks().isEmpty(), "Must produce voxels");
        assertFalse(result.commands().isEmpty(), "Must generate /bp edit commands");

        // 경사면 스무딩에 의해 계단(Stairs) 블록이 생성되었는지 검증
        assertTrue(result.stairCount() > 0, "Angled slopes must be reinterpreted as stairs");

        boolean hasFacing = false;
        for (String cmd : result.commands()) {
            assertTrue(cmd.startsWith("/bp edit set "), "Command must be valid format: " + cmd);
            if (cmd.contains("facing=")) {
                hasFacing = true;
            }
        }
        assertTrue(hasFacing, "Commands must contain stair directional facing state");
    }
}
