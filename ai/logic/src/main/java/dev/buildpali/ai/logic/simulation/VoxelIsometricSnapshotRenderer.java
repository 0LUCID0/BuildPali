package dev.buildpali.ai.logic.simulation;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.List;

/**
 * 복셀 세계(VirtualVoxelWorld 또는 블록 맵)를 고해상도 인게임 3D 아이소메트릭 스냅샷 이미지로 렌더링하는 렌더러.
 * <p>
 * 순수 Java 표준 그래픽스(AWT BufferedImage / ImageIO)를 사용하여
 * 별도의 마인크래프트 GUI 윈도우나 OpenGL 컨텍스트 없이도 완전한 음영, 뎁스 소팅,
 * 블록 팔레트 색상, 조명 효과를 입힌 건축물 스냅샷을 생성합니다. (Java 8 호환)
 * </p>
 */
public final class VoxelIsometricSnapshotRenderer {

    private static final Map<String, Integer> PALETTE = new HashMap<String, Integer>();

    static {
        // 석재 계열
        PALETTE.put("stone", 0x828282);
        PALETTE.put("stone_bricks", 0x7c7c7c);
        PALETTE.put("cracked_stone_bricks", 0x6e6e6e);
        PALETTE.put("mossy_stone_bricks", 0x6f7d64);
        PALETTE.put("chiseled_stone_bricks", 0x757575);
        PALETTE.put("cobblestone", 0x686868);
        PALETTE.put("mossy_cobblestone", 0x5a6d54);
        PALETTE.put("smooth_stone", 0x9e9e9e);
        PALETTE.put("andesite", 0x888889);
        PALETTE.put("polished_andesite", 0x848585);
        PALETTE.put("deepslate", 0x3d3d43);
        PALETTE.put("deepslate_bricks", 0x353539);

        // 목재 계열
        PALETTE.put("oak_planks", 0xa07f4f);
        PALETTE.put("oak_log", 0x675231);
        PALETTE.put("oak_wood", 0x675231);
        PALETTE.put("spruce_planks", 0x684e2e);
        PALETTE.put("spruce_log", 0x3b2713);
        PALETTE.put("dark_oak_planks", 0x422a15);
        PALETTE.put("dark_oak_log", 0x2e1e0f);
        PALETTE.put("birch_planks", 0xc4b076);
        PALETTE.put("birch_log", 0xd0cfca);

        // 지형/환경
        PALETTE.put("grass_block", 0x598c36);
        PALETTE.put("dirt", 0x866043);
        PALETTE.put("sand", 0xd8cb9b);
        PALETTE.put("water", 0x3f76e4);

        // 기능 및 장식 블록
        PALETTE.put("glass", 0xd0e6f5);
        PALETTE.put("iron_bars", 0x8a8a8a);
        PALETTE.put("iron_block", 0xd8d8d8);
        PALETTE.put("gold_block", 0xf5cf3a);
        PALETTE.put("torch", 0xffd23a);
        PALETTE.put("wall_torch", 0xffd23a);
        PALETTE.put("lantern", 0xf5a538);
        PALETTE.put("sea_lantern", 0xbfe4dd);
        PALETTE.put("glowstone", 0xd6993a);
        PALETTE.put("oak_door", 0x866336);
        PALETTE.put("iron_door", 0xc4c4c4);
        PALETTE.put("oak_fence", 0x967341);
    }

    private VoxelIsometricSnapshotRenderer() {}

    private static class VoxelCube implements Comparable<VoxelCube> {
        final int x, y, z;
        final String blockId;
        final int baseRgb;
        final boolean isLightSource;

        VoxelCube(int x, int y, int z, String blockId, int baseRgb, boolean isLightSource) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockId = blockId;
            this.baseRgb = baseRgb;
            this.isLightSource = isLightSource;
        }

        // Painter's algorithm depth: back-to-front
        @Override
        public int compareTo(VoxelCube o) {
            int depthThis = (this.x + this.z) - this.y * 2;
            int depthOther = (o.x + o.z) - o.y * 2;
            if (depthThis != depthOther) {
                return Integer.compare(depthThis, depthOther);
            }
            if (this.y != o.y) return Integer.compare(this.y, o.y);
            return Integer.compare(this.x, o.x);
        }
    }

    private static int resolveColor(String blockId) {
        if (blockId == null) return 0x828282;
        String clean = blockId.toLowerCase(Locale.ROOT);
        if (clean.startsWith("minecraft:")) clean = clean.substring("minecraft:".length());
        int bracket = clean.indexOf('[');
        if (bracket >= 0) clean = clean.substring(0, bracket);

        Integer c = PALETTE.get(clean);
        if (c != null) return c;

        // 접미사 기반 폴백
        if (clean.contains("stone") || clean.contains("brick")) return 0x7c7c7c;
        if (clean.contains("plank") || clean.contains("wood")) return 0x907040;
        if (clean.contains("log")) return 0x5a4020;
        if (clean.contains("leaf") || clean.contains("leaves")) return 0x3d7022;
        if (clean.contains("glass")) return 0xd0e6f5;
        if (clean.contains("torch") || clean.contains("lantern")) return 0xffd23a;
        return 0x7a7a7a;
    }

    private static Color shade(int rgb, double factor) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int sr = Math.min(255, (int) Math.round(r * factor));
        int sg = Math.min(255, (int) Math.round(g * factor));
        int sb = Math.min(255, (int) Math.round(b * factor));
        return new Color(sr, sg, sb);
    }

    public static BufferedImage render(Map<String, String> voxels, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = image.createGraphics();

        // 앤티에일리어싱
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        // 1. 하늘 배경 그라데이션
        GradientPaint sky = new GradientPaint(
                0, 0, new Color(0x78, 0xaa, 0xe6),
                0, height, new Color(0xd8, 0xe8, 0xf8)
        );
        g2.setPaint(sky);
        g2.fillRect(0, 0, width, height);

        if (voxels == null || voxels.isEmpty()) {
            g2.dispose();
            return image;
        }

        // 2. 바운딩 박스 계산
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;

        List<VoxelCube> cubes = new ArrayList<VoxelCube>();
        for (Map.Entry<String, String> entry : voxels.entrySet()) {
            String[] p = entry.getKey().split(",");
            if (p.length != 3) continue;
            try {
                int x = Integer.parseInt(p[0]);
                int y = Integer.parseInt(p[1]);
                int z = Integer.parseInt(p[2]);
                String id = entry.getValue();
                if (id == null || "minecraft:air".equals(id) || "air".equals(id)) continue;

                minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);

                int color = resolveColor(id);
                boolean light = id.contains("torch") || id.contains("lantern") || id.contains("glowstone");
                cubes.add(new VoxelCube(x, y, z, id, color, light));
            } catch (NumberFormatException ignored) {}
        }

        if (cubes.isEmpty()) {
            g2.dispose();
            return image;
        }

        // 3. 지면 베이스플레이트 추가 (건축물 하단 주변 녹지 잔디 바닥)
        int margin = 3;
        int groundY = minY;
        for (int gx = minX - margin; gx <= maxX + margin; gx++) {
            for (int gz = minZ - margin; gz <= maxZ + margin; gz++) {
                String existing = voxels.get(gx + "," + (groundY - 1) + "," + gz);
                if (existing == null || existing.contains("air")) {
                    cubes.add(new VoxelCube(gx, groundY - 1, gz, "minecraft:grass_block", 0x598c36, false));
                }
            }
        }

        // 뎁스 정렬 (Painter's algorithm)
        Collections.sort(cubes);

        // 4. 아이소메트릭 스케일 및 오프셋 계산
        int spanX = (maxX - minX + 1 + margin * 2);
        int spanY = (maxY - minY + 2);
        int spanZ = (maxZ - minZ + 1 + margin * 2);

        // 픽셀 당 큐브 크기 s
        double s = Math.min((width * 0.75) / ((spanX + spanZ) * 1.732 / 2.0),
                            (height * 0.70) / ((spanX + spanZ) * 0.5 + spanY));
        if (s < 8.0) s = 8.0;
        if (s > 36.0) s = 36.0;

        double hw = s * (Math.sqrt(3.0) / 2.0); // 가로 절반
        double hh = s * 0.5;                    // 세로 사분면/절반

        // 건축물 중심 좌표
        double midX = (minX + maxX) / 2.0;
        double midY = (minY + maxY) / 2.0;
        double midZ = (minZ + maxZ) / 2.0;

        double originX = width / 2.0;
        double originY = height / 2.0 + (midY - minY) * (s * 0.5);

        // 5. 큐브 렌더링
        for (VoxelCube c : cubes) {
            double rx = c.x - midX;
            double ry = c.y - minY;
            double rz = c.z - midZ;

            // 스크린 아이소메트릭 투영 좌표
            int cx = (int) Math.round(originX + (rx - rz) * hw);
            int cy = (int) Math.round(originY + (rx + rz) * hh - ry * s);

            if (c.isLightSource) {
                // 광원: 횃불 / 랜턴의 온화한 노란색/주황색 글로우
                g2.setColor(new Color(0xff, 0xea, 0x70, 0x88));
                g2.fillOval((int) (cx - hw * 0.9), (int) (cy - s * 0.8), (int) (hw * 1.8), (int) (s * 1.5));
            }

            // 상단 면 (Top Face - Sunlight 1.0x)
            int[] topX = {cx, (int) Math.round(cx + hw), cx, (int) Math.round(cx - hw)};
            int[] topY = {(int) Math.round(cy - s), (int) Math.round(cy - hh), cy, (int) Math.round(cy - hh)};
            Polygon topFace = new Polygon(topX, topY, 4);
            g2.setColor(shade(c.baseRgb, 1.05));
            g2.fillPolygon(topFace);

            // 좌측 면 (East/Left Face - Shadow 0.70x)
            int[] leftX = {(int) Math.round(cx - hw), cx, cx, (int) Math.round(cx - hw)};
            int[] leftY = {(int) Math.round(cy - hh), cy, (int) Math.round(cy + hh), (int) Math.round(cy)};
            Polygon leftFace = new Polygon(leftX, leftY, 4);
            g2.setColor(shade(c.baseRgb, 0.70));
            g2.fillPolygon(leftFace);

            // 우측 면 (South/Right Face - Indirect light 0.85x)
            int[] rightX = {cx, (int) Math.round(cx + hw), (int) Math.round(cx + hw), cx};
            int[] rightY = {cy, (int) Math.round(cy - hh), (int) Math.round(cy), (int) Math.round(cy + hh)};
            Polygon rightFace = new Polygon(rightX, rightY, 4);
            g2.setColor(shade(c.baseRgb, 0.85));
            g2.fillPolygon(rightFace);

            // 큐브 윤곽선 (미세 그리드/블록 경계선)
            g2.setColor(new Color(0, 0, 0, 0x22));
            g2.drawPolygon(topFace);
            g2.drawPolygon(leftFace);
            g2.drawPolygon(rightFace);
        }

        // 6. 워터마크 및 건축물 정보 뱃지
        g2.setColor(new Color(0, 0, 0, 0x66));
        g2.fillRoundRect(16, height - 54, 380, 38, 8, 8);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 13));
        g2.drawString("BuildPali AI Architecture In-Game Snapshot", 26, height - 34);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.drawString("Voxels: " + cubes.size() + " | Bounding: " + spanX + "x" + spanY + "x" + spanZ, 26, height - 20);

        g2.dispose();
        return image;
    }

    public static File renderToFile(Map<String, String> voxels, File outFile, int width, int height) throws IOException {
        BufferedImage img = render(voxels, width, height);
        File parent = outFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        ImageIO.write(img, "PNG", outFile);
        return outFile;
    }

    public static File renderToFile(VirtualVoxelWorld world, File outFile, int width, int height) throws IOException {
        return renderToFile(world.getRawVoxels(), outFile, width, height);
    }
}
