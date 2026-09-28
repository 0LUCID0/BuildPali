package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.BrushCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

public class TerrainPanelView {

    public static void buildTerrainView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 지형 도구: 모드 + 반경/강도.
        content.child(infoLabel(Text.translatable("gui.panel.terrain.mode").getString()));
        final String[] mode = { "smooth" };
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.terrain.mode.smooth").getString(),
            Text.translatable("gui.panel.terrain.mode.raise").getString(),
            Text.translatable("gui.panel.terrain.mode.lower").getString(),
            Text.translatable("gui.panel.terrain.mode.flatten").getString()
        }, i -> {
            mode[0] = switch (i) { case 1 -> "raise"; case 2 -> "lower"; case 3 -> "flatten"; default -> "smooth"; };
            EditorState.get().showToast(Text.translatable("gui.panel.terrain.toast", mode[0]).getString(), false);
        }));
        var ts = WorldEditorPanelState.get();
        content.child(buildSliderRow(Text.translatable("gui.panel.terrain.radius").getString(), 1, 20,
            ts != null ? Math.clamp(Math.round(ts.terrainSize), 1, 20) : 8,
            v -> { if (ts != null) ts.terrainSize = v; }));
        content.child(buildSliderRow(Text.translatable("gui.panel.terrain.strength").getString(), 1, 10,
            ts != null ? Math.clamp(Math.round(ts.terrainStrength * 5), 1, 10) : 5,
            v -> { if (ts != null) ts.terrainStrength = v / 5.0; }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.terrain.apply").getString(), b -> {
            int radius = ts != null ? (int) Math.round(ts.terrainSize) : 8;
            if ("flatten".equals(mode[0])) BrushCommandHelper.sendTerrainGenerateCommand("flat", radius);
            else BrushCommandHelper.sendTerrainBrushCommand(mode[0], radius, ts != null ? ts.terrainStrength : 1.0);
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.terrain.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(4)));
    }
}
