package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

public class LinePanelView {

    public static void buildLineView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.line.header").getString()));
        if (st.lineStart == null) {
            content.child(infoLabel(Text.translatable("gui.panel.line.hint_start").getString()));
        } else {
            content.child(infoLabel(GuiText.tr("gui.panel.line.hint_end",
                    st.lineStart.getX(), st.lineStart.getY(), st.lineStart.getZ()).getString()));
            content.child(fullWidthBtn(Text.translatable("gui.panel.line.reset").getString(), b -> {
                st.lineStart = null;
                if (onRebuild != null) onRebuild.run();
            }));
        }
        content.child(infoLabel(Text.translatable("gui.panel.line.pattern").getString()));
        var patBox = Components.textBox(Sizing.fill(100), st.linePattern != null ? st.linePattern : "stone");
        patBox.onChanged().subscribe(val -> st.linePattern = val.trim());
        content.child(w(patBox));
        content.child(fullWidthBtn(Text.translatable("gui.pattern.btn.open_editor").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openPatternModal();
        }));
    }

    public static void buildCatenaryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.catenary.header").getString()));
        if (st.catenaryStart == null) {
            content.child(infoLabel(Text.translatable("gui.panel.catenary.hint_start").getString()));
        } else {
            content.child(infoLabel(GuiText.tr("gui.panel.catenary.hint_end",
                    st.catenaryStart.getX(), st.catenaryStart.getY(), st.catenaryStart.getZ()).getString()));
            content.child(fullWidthBtn(Text.translatable("gui.panel.catenary.reset").getString(), b -> {
                st.catenaryStart = null;
                if (onRebuild != null) onRebuild.run();
            }));
        }
        content.child(infoLabel(Text.translatable("gui.panel.catenary.pattern").getString()));
        var patBox = Components.textBox(Sizing.fill(100), st.catenaryPattern != null ? st.catenaryPattern : "chain");
        patBox.onChanged().subscribe(val -> st.catenaryPattern = val.trim());
        content.child(w(patBox));

        // 처짐 (Slack): 1.0 ~ 5.0 (슬라이더 및 휠 연동)
        content.child(buildSliderRow(Text.translatable("gui.panel.catenary.slack").getString(), 10, 50, (int) Math.round(st.catenarySlack * 10), v -> {
            st.catenarySlack = v / 10.0;
        }));
        // 두께 (Thickness): 0 ~ 5
        content.child(buildSliderRow(Text.translatable("gui.panel.catenary.thickness").getString(), 0, 5, st.catenaryThickness, v -> {
            st.catenaryThickness = v;
        }));
    }
}
