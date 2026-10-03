package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * A tool's material in its options: "Material:" and the current pattern as a small 100% bar; a click on the bar opens
 * the pattern modal. Every tool shows the same material ({@link CurrentMaterial}).
 */
public final class MaterialFieldView {

    private MaterialFieldView() {}

    public static FlowLayout create() {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        box.gap(2);
        box.child(infoLabel(Text.translatable("gui.material.label").getString()));
        var bar = PatternBar.readOnly(CurrentMaterial::get, 12, MaterialFieldView::openEditor);
        bar.id("material.bar");
        box.child(bar);
        return box;
    }

    public static void openEditor() {
        if (MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openPatternModal();
    }
}
