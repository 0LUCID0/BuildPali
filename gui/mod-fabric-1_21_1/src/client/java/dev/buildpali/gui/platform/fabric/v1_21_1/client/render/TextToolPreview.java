package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.BlockText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The text tool's ghost: the letters where a click puts them, in the material, laid out by the same
 * {@link BlockText#placed} the server uses (the block aimed at, the camera's facing, the panel's text, scale, depth,
 * standing or lying, font). The tool showed nothing before the click.
 */
final class TextToolPreview {

    /** More blocks than this and no ghost (the server refuses far more; a ghost that big costs frames). */
    private static final int MAX_BLOCKS = 20_000;

    private static final GhostMesh MESH = GhostMesh.blocks();
    private static Object key;
    private static String fontKey;
    private static java.awt.Font font;

    private TextToolPreview() {}

    static void render(MatrixStack matrices, Vec3d cam, EditorState st) {
        if (!"text_place".equals(st.activeTool)) return;
        String text = st.textToolText == null ? "" : st.textToolText.replace('|', '\n');
        if (text.isBlank() || text.length() > 256) return;
        BlockHitResult hit = ViewportRaycastManager.getCurrentHit();
        if (hit == null || hit.getType() == HitResult.Type.MISS) return;
        BlockPos at = hit.getBlockPos();
        float yaw = EditorCameraManager.isActive() ? EditorCameraManager.getYaw(1f) : 0f;
        Direction away = Direction.fromRotation(yaw);
        String material = CurrentMaterial.get();
        BlockState state = GhostBlockRenderer.stateOf(material == null || material.isBlank() ? "stone" : material);
        if (state == null) state = Blocks.STONE.getDefaultState();
        int scale = Math.clamp(st.textToolScale, 1, 6), depth = Math.clamp(st.textToolDepth, 1, 8);
        Object k = List.of(text, scale, depth, st.textToolFloor, away, String.valueOf(st.textToolFont), state);
        if (!Objects.equals(k, key) || !MESH.builtFor(key)) {
            key = k;
            java.awt.Font f = font(st.textToolFont, 12f + (scale - 1) * 3f);
            List<BlockPos3i> blocks = BlockText.placed(text, scale, depth, BlockPos3i.of(0, 0, 0),
                away.getOffsetX(), away.getOffsetZ(), st.textToolFloor, f);
            Map<BlockPos, BlockState> cells = new HashMap<>();
            if (blocks.size() <= MAX_BLOCKS) for (BlockPos3i p : blocks) cells.put(new BlockPos(p.getX(), p.getY(), p.getZ()), state);
            MESH.buildBlocks(key, cells, PreviewPalette.A_BLOCK);
        }
        MESH.draw(matrices, cam, at);
    }

    /** The font the server reads for {@code spec} (null: the dot-matrix one), kept while the spec and size stay. */
    private static java.awt.Font font(String spec, float size) {
        String k = spec + "@" + size;
        if (k.equals(fontKey)) return font;
        fontKey = k;
        font = null;
        if (spec == null || spec.isBlank() || "pixel".equals(spec)) return null;
        try {
            if ("suit".equals(spec)) {
                try (InputStream in = TextToolPreview.class.getResourceAsStream("/assets/buildpali/font/suit_medium.ttf")) {
                    if (in != null) font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in).deriveFont(size);
                }
                return font;
            }
            if (spec.contains("..") || spec.contains("/") || spec.contains("\\")) return null;
            Path dir = FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("fonts").normalize();
            Path file = dir.resolve(spec).normalize();
            if (!file.startsWith(dir) || !Files.isRegularFile(file)) return null;
            try (InputStream in = Files.newInputStream(file)) {
                font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in).deriveFont(size);
            }
        } catch (Exception ignored) {
            font = null;
        }
        return font;
    }
}
