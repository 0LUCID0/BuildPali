package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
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
        var textBox = Components.textBox(Sizing.fill(100), st.textToolText);
        textBox.setMaxLength(120);
        textBox.onChanged().subscribe(v -> st.textToolText = v == null ? "" : v);
        content.child(w(textBox));
        content.child(buildSliderRow(Text.translatable("gui.panel.text.scale").getString(), 1, 6,
                Math.clamp(st.textToolScale, 1, 6), v -> st.textToolScale = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.text.depth").getString(), 1, 8,
                Math.clamp(st.textToolDepth, 1, 8), v -> st.textToolDepth = v));
        content.child(halfBtnRow(
                (st.textToolFloor ? "§7" : "§e▸ ") + Text.translatable("gui.panel.text.wall").getString(), b -> {
                    st.textToolFloor = false;
                    if (onRebuild != null) onRebuild.run();
                },
                (st.textToolFloor ? "§e▸ " : "§7") + Text.translatable("gui.panel.text.floor").getString(), b -> {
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
}
