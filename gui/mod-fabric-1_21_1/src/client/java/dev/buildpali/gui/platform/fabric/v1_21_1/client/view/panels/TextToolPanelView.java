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

    public static void buildTextSection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.text.header").getString()));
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
        content.child(fullWidthBtn(Text.translatable("gui.panel.text.place").getString(), b -> {
            BlockPos anchor = CommandContextHelper.getCrosshairTarget();
            if (anchor == null) {
                EditorState.get().showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                return;
            }
            float yaw = EditorCameraManager.isActive()
                    ? EditorCameraManager.getYaw(1f) : 0f;
            String facing = Direction.fromRotation(yaw).asString();
            String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
            GuiEditorPackets.text(st.textToolText.replace('|', '\n'), material, st.textToolScale, st.textToolDepth,
                    st.textToolFloor, facing, anchor);
        }));
    }
}
