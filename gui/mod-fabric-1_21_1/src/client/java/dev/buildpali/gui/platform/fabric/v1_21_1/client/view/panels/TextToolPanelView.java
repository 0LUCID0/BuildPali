package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * UI panel for 3D voxel text generation tool.
 */
public final class TextToolPanelView {

    private TextToolPanelView() {}

    /** The text tool's options in the quick tools: the text, scale, depth, wall or floor; a click in the viewport places it. */
    public static void buildTextSection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(new LiveVoxelTextCanvas());
        var textBox = Components.textBox(Sizing.fill(100), st.textToolText);
        textBox.setMaxLength(120);
        textBox.onChanged().subscribe(v -> st.textToolText = v == null ? "" : v);
        content.child(w(textBox));
        content.child(buildSliderRow(Text.translatable("gui.panel.text.scale").getString(), 1, 6,
                Math.clamp(st.textToolScale, 1, 6), v -> st.textToolScale = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.text.depth").getString(), 1, 8,
                Math.clamp(st.textToolDepth, 1, 8), v -> st.textToolDepth = v));
        content.child(halfBtnRow(
                (st.textToolFloor ? "§7" : "§e▶ ") + Text.translatable("gui.panel.text.wall").getString(), b -> {
                    st.textToolFloor = false;
                    if (onRebuild != null) onRebuild.run();
                },
                (st.textToolFloor ? "§e▶ " : "§7") + Text.translatable("gui.panel.text.floor").getString(), b -> {
                    st.textToolFloor = true;
                    if (onRebuild != null) onRebuild.run();
                }));
        content.child(infoLabel(Text.translatable("gui.text.place_hint").getString()));
    }

    /** Places the text on {@code anchor}, facing the way the camera looks. */
    public static void place(BlockPos anchor) {
        EditorState st = EditorState.get();
        {
            float yaw = EditorCameraManager.isActive()
                    ? EditorCameraManager.getYaw(1f) : 0f;
            String facing = Direction.fromRotation(yaw).asString();
            String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
            GuiEditorPackets.text(st.textToolText.replace('|', '\n'), material, st.textToolScale, st.textToolDepth,
                    st.textToolFloor, facing, anchor);
        }
    }

    /**
     * 60fps 3D Voxel Text Extrusion Preview Banner:
     * Renders the typed text with a 3D depth offset shadow, scale/depth telemetry, and live camera facing badge.
     */
    private static final class LiveVoxelTextCanvas extends io.wispforest.owo.ui.base.BaseComponent {
        LiveVoxelTextCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(38));
            this.margins(io.wispforest.owo.ui.core.Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(io.wispforest.owo.ui.core.OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            ctx.fill(bx, by, bx + bw, by + bh, 0xFF131722);
            ctx.drawBorder(bx, by, bw, bh, 0xFF283246);

            EditorState st = EditorState.get();
            String txt = (st.textToolText == null || st.textToolText.isBlank()) ? "BUILDPALI" : st.textToolText.replace('|', ' ');
            String clipped = font.trimToWidth(txt, Math.max(20, bw - 14));

            // Draw 3D extrusion depth layers behind the text
            int depthPx = Math.min(4, Math.max(1, st.textToolDepth / 2));
            for (int d = depthPx; d >= 1; d--) {
                ctx.drawText(font, clipped, bx + 6 + d, by + 6 + d, 0xFF1E3A8A, false);
            }
            ctx.drawText(font, clipped, bx + 6, by + 6, 0xFFFACC15, false);

            float yaw = EditorCameraManager.isActive() ? EditorCameraManager.getYaw(partialTicks) : 0f;
            String facing = Direction.fromRotation(yaw).asString().toUpperCase(java.util.Locale.ROOT);
            String mode = st.textToolFloor ? "Floor" : "Wall";
            String meta = String.format(java.util.Locale.ROOT, "%s · %dx · D:%d · 🧭 %s", mode, st.textToolScale, st.textToolDepth, facing);
            ctx.drawText(font, font.trimToWidth(meta, Math.max(20, bw - 12)), bx + 6, by + 23, 0xFF38BDF8, false);
        }
    }
}
