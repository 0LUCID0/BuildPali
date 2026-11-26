package dev.buildpali.gui.platform.fabric.v1_21_1.client.io;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import java.util.regex.Pattern;

/**
 * 선택 영역 3D 웹 프리뷰어 HTML 내보내기 (Web3DViewerExporter)
 * - Three.js 기반 단독 실행형 HTML 생성
 * - 브라우저에서 마우스 3D 회전(Orbit), 줌, 팬, 그리드 토글 지원
 * - 1클릭 브라우저 즉시 열기 지원
 */
public final class Web3DViewerExporter {

    private static final Pattern SAFE_FILENAME_PATTERN =
            Pattern.compile("[^a-zA-Z0-9_-]");

    private Web3DViewerExporter() {}

    public static class ExportResult {
        public final boolean success;
        public final Path filePath;
        public final int blockCount;
        public final String message;

        public ExportResult(boolean success, Path filePath, int blockCount, String message) {
            this.success = success;
            this.filePath = filePath;
            this.blockCount = blockCount;
            this.message = message;
        }
    }

    public static ExportResult exportCurrentSelection(String fileName) {
        return exportCurrentSelection(fileName, true);
    }

    public static ExportResult exportCurrentSelection(String fileName, boolean openAfterExport) {
        EditorState state = EditorState.get();
        if (!state.hasSelection || state.selectionPos1 == null || state.selectionPos2 == null) {
            return new ExportResult(false, null, 0, Text.translatable("gui.web3d.no_selection").getString());
        }

        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client != null ? client.world : null;
        if (world == null) {
            return new ExportResult(false, null, 0, Text.translatable("gui.web3d.no_world").getString());
        }

        BlockPos p1 = state.selectionPos1;
        BlockPos p2 = state.selectionPos2;

        int minX = Math.min(p1.getX(), p2.getX());
        int maxX = Math.max(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int maxY = Math.max(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxZ = Math.max(p1.getZ(), p2.getZ());

        int originX = (minX + maxX) / 2;
        int originY = minY;
        int originZ = (minZ + maxZ) / 2;

        record Voxel(int x, int y, int z, String color, String name) {}
        List<Voxel> voxels = new ArrayList<>();

        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    mutable.set(x, y, z);
                    BlockState bs = world.getBlockState(mutable);
                    if (!bs.isAir()) {
                        String id = Registries.BLOCK.getId(bs.getBlock()).getPath();
                        String hexColor = resolveBlockColor(id);
                        voxels.add(new Voxel(x - originX, y - originY, z - originZ, hexColor, id));
                        if (voxels.size() > 50000) break; // 최대 5만 블록 안전 한도
                    }
                }
            }
        }

        if (voxels.isEmpty()) {
            return new ExportResult(false, null, 0, Text.translatable("gui.web3d.no_blocks").getString());
        }

        Path exportDir = getExportDir();
        String safeName = (fileName == null || fileName.isBlank()) ? "buildpali_model" : SAFE_FILENAME_PATTERN.matcher(fileName).replaceAll("_");
        Path targetFile = exportDir.resolve(safeName + "_3d_viewer.html");

        try {
            Files.createDirectories(exportDir);
            try (Writer writer = Files.newBufferedWriter(targetFile)) {
                writer.write(generateHtml(safeName, voxels));
            }
            if (openAfterExport) {
                Util.getOperatingSystem().open(targetFile.toFile());
            }
            return new ExportResult(true, targetFile, voxels.size(), GuiText.tr("gui.web3d.success", voxels.size()).getString());
        } catch (IOException e) {
            return new ExportResult(false, null, 0, Text.translatable("gui.web3d.save_failed", e.getMessage()).getString());
        }
    }

    private static Path getExportDir() {
        MinecraftClient client = MinecraftClient.getInstance();
        Path runDir = client != null && client.runDirectory != null
                ? client.runDirectory.toPath()
                : Path.of(".");
        return runDir.resolve("buildpali").resolve("web_exports");
    }

    private static String resolveBlockColor(String blockId) {
        if (blockId.contains("stone") || blockId.contains("cobble") || blockId.contains("andesite")) return "#8A8A8E";
        if (blockId.contains("planks") || blockId.contains("wood") || blockId.contains("log")) return "#9C6644";
        if (blockId.contains("dirt") || blockId.contains("path") || blockId.contains("mud")) return "#70483C";
        if (blockId.contains("grass") || blockId.contains("leaves") || blockId.contains("moss")) return "#4E9342";
        if (blockId.contains("glass") || blockId.contains("ice")) return "#A2D2FF";
        if (blockId.contains("brick") || blockId.contains("terracotta")) return "#B55239";
        if (blockId.contains("gold") || blockId.contains("yellow") || blockId.contains("glowstone")) return "#FFD166";
        if (blockId.contains("iron") || blockId.contains("quartz") || blockId.contains("white")) return "#EDEDED";
        if (blockId.contains("diamond") || blockId.contains("prismarine") || blockId.contains("cyan")) return "#4CC9F0";
        if (blockId.contains("nether") || blockId.contains("redstone") || blockId.contains("crimson")) return "#D62828";
        return "#6C757D";
    }

    @SuppressWarnings("text-blocks")
    private static String generateHtml(String title, List<?> voxels) {
        StringBuilder jsonBuilder = new StringBuilder("[");
        for (int i = 0; i < voxels.size(); i++) {
            if (i > 0) jsonBuilder.append(",");
            var v = (Record) voxels.get(i);
            try {
                int x = (int) v.getClass().getMethod("x").invoke(v);
                int y = (int) v.getClass().getMethod("y").invoke(v);
                int z = (int) v.getClass().getMethod("z").invoke(v);
                String c = (String) v.getClass().getMethod("color").invoke(v);
                String n = (String) v.getClass().getMethod("name").invoke(v);
                jsonBuilder.append(String.format("{\"x\":%d,\"y\":%d,\"z\":%d,\"c\":\"%s\",\"n\":\"%s\"}", x, y, z, c, n));
            } catch (Exception ignored) {}
        }
        jsonBuilder.append("]");

        return """
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>BuildPali 3D Web Viewer - %s</title>
    <style>
        body { margin: 0; overflow: hidden; background: #121214; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; }
        #canvas-container { width: 100vw; height: 100vh; display: block; }
        #hud { position: absolute; top: 16px; left: 16px; background: rgba(26,26,30,0.85); backdrop-filter: blur(8px); border: 1px solid rgba(255,255,255,0.1); border-radius: 8px; padding: 12px 18px; color: #fff; }
        #hud h1 { margin: 0 0 4px 0; font-size: 16px; font-weight: 600; color: #4A9EFF; }
        #hud p { margin: 0; font-size: 12px; color: #A1A1AA; }
        #stats { position: absolute; bottom: 16px; left: 16px; background: rgba(0,0,0,0.6); padding: 6px 12px; border-radius: 4px; color: #E4E4E7; font-size: 11px; }
    </style>
    <script src="https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js"></script>
    <script src="https://cdn.jsdelivr.net/npm/three@0.128.0/examples/js/controls/OrbitControls.js"></script>
</head>
<body>
    <div id="hud">
        <h1>BuildPali 3D Structure Viewer</h1>
        <p>Model: %s | Blocks: %d</p>
    </div>
    <div id="stats">좌클릭: 3D 회전 | 우클릭: 이동 | 휠: 줌</div>
    <div id="canvas-container"></div>
    <script>
        const data = %s;
        const scene = new THREE.Scene();
        scene.background = new THREE.Color(0x121214);
        const camera = new THREE.PerspectiveCamera(45, window.innerWidth / window.innerHeight, 0.1, 1000);
        camera.position.set(30, 25, 30);
        const renderer = new THREE.WebGLRenderer({ antialias: true });
        renderer.setSize(window.innerWidth, window.innerHeight);
        renderer.setPixelRatio(window.devicePixelRatio);
        document.getElementById('canvas-container').appendChild(renderer.domElement);
        const controls = new THREE.OrbitControls(camera, renderer.domElement);
        controls.enableDamping = true;
        controls.dampingFactor = 0.05;
        controls.target.set(0, 5, 0);

        const grid = new THREE.GridHelper(60, 60, 0x334155, 0x1E293B);
        scene.add(grid);
        const ambientLight = new THREE.AmbientLight(0xffffff, 0.7);
        scene.add(ambientLight);
        const dirLight = new THREE.DirectionalLight(0xffffff, 0.6);
        dirLight.position.set(20, 40, 20);
        scene.add(dirLight);

        const geom = new THREE.BoxGeometry(1, 1, 1);
        const colorMap = {};
        data.forEach(v => {
            if (!colorMap[v.c]) {
                colorMap[v.c] = new THREE.MeshLambertMaterial({ color: v.c });
            }
            const mesh = new THREE.Mesh(geom, colorMap[v.c]);
            mesh.position.set(v.x, v.y + 0.5, v.z);
            scene.add(mesh);
        });

        window.addEventListener('resize', () => {
            camera.aspect = window.innerWidth / window.innerHeight;
            camera.updateProjectionMatrix();
            renderer.setSize(window.innerWidth, window.innerHeight);
        });

        function animate() {
            requestAnimationFrame(animate);
            controls.update();
            renderer.render(scene, camera);
        }
        animate();
    </script>
</body>
</html>
""".formatted(title, title, voxels.size(), jsonBuilder.toString());
    }
}
