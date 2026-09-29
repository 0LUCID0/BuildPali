package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * UI controls for brush mode-specific configurations (replace, pattern, script, roughen, fluid, image, etc.).
 */
public final class ModeSpecificBrushParamView {

    private ModeSpecificBrushParamView() {}

    public static void buildModeSpecificParams(FlowLayout content, EditorState st, Runnable onRebuild) {
        boolean isReplace = "replace".equals(st.brushType);
        var matBox = Components.textBox(Sizing.fill(100),
                st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock);
        matBox.onChanged().subscribe(v -> {
            st.brushBlock = (v == null || v.isBlank()) ? "stone" : v.trim();
            if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
        });
        var maskBox = Components.textBox(Sizing.fill(100), st.brushMask == null ? "" : st.brushMask);
        maskBox.setPlaceholder(Text.translatable("gui.panel.brush.mask.hint"));
        maskBox.onChanged().subscribe(v -> {
            st.brushMask = v == null ? "" : v.trim();
            if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
        });

        if (isReplace) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.replace_from").getString()));
            var fromBox = Components.textBox(Sizing.fill(100),
                    st.brushMask == null || st.brushMask.isBlank() ? "grass_block" : st.brushMask);
            fromBox.onChanged().subscribe(v -> {
                st.brushMask = (v == null || v.isBlank()) ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
            });
            content.child(w(fromBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.replace_to").getString()));
            content.child(w(matBox));
        } else if ("pattern".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            matBox.setPlaceholder(Text.translatable("gui.panel.brush.pattern.hint"));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("sphere".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.material").getString()));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("script".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.script").getString()));
            var exprBox = Components.textBox(Sizing.fill(100), st.brushScript);
            exprBox.setMaxLength(200);
            exprBox.onChanged().subscribe(v -> {
                st.brushScript = v == null ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
            });
            content.child(w(exprBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.script.hint").getString()));
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("melt".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.melt.hint").getString()));
        } else if ("roughen".equals(st.brushType)) {
            content.child(optionChips(new String[]{
                    (st.roughenAdd ? "□ " : "■ ") + Text.translatable("gui.panel.brush.roughen.remove").getString(),
                    (st.roughenAdd ? "■ " : "□ ") + Text.translatable("gui.panel.brush.roughen.add").getString()
            }, i -> {
                st.roughenAdd = i == 1;
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
                if (onRebuild != null) onRebuild.run();
            }));
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.roughen.min_faces").getString(), 1, 6,
                    Math.clamp(st.roughenMinFaces, 1, 6), v -> {
                        st.roughenMinFaces = v;
                        if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
                    }));
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.roughen.ratio").getString(), 1, 100,
                    Math.clamp(st.roughenRatio, 1, 100), v -> {
                        st.roughenRatio = v;
                        if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
                    }));
        } else if ("fluid".equals(st.brushType)) {
            String[] kinds = {"water", "lava", "drain"};
            String[] kindLabels = new String[kinds.length];
            for (int i = 0; i < kinds.length; i++) {
                kindLabels[i] = (kinds[i].equals(st.fluidKind) ? "■ " : "□ ")
                        + Text.translatable("gui.panel.brush.fluid." + kinds[i]).getString();
            }
            content.child(optionChips(kindLabels, i -> {
                st.fluidKind = kinds[Math.min(i, kinds.length - 1)];
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
                if (onRebuild != null) onRebuild.run();
            }));
        } else if ("image".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.image.file").getString()));
            var pictureBox = Components.textBox(Sizing.fill(100), st.heightmapImage == null ? "" : st.heightmapImage);
            pictureBox.onChanged().subscribe(v -> {
                st.heightmapImage = v == null ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
            });
            content.child(w(pictureBox));
        } else if ("sweep".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.sweep.hint").getString()));
        } else if ("structure".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.structure.id").getString()));
            var structureBox = Components.textBox(Sizing.fill(100), st.structureId == null ? "minecraft:igloo" : st.structureId);
            structureBox.onChanged().subscribe(v -> {
                st.structureId = v == null || v.isBlank() ? "minecraft:igloo" : v.trim();
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
            });
            content.child(w(structureBox));
        } else if ("recursive".equals(st.brushType) || "surface".equals(st.brushType) || "catenary".equals(st.brushType)
                || "surfacespline".equals(st.brushType) || "shatter".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush." + st.brushType + ".hint").getString()));
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("heightmap".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.heightmap.image").getString()));
            var imageBox = Components.textBox(Sizing.fill(100), st.heightmapImage == null ? "" : st.heightmapImage);
            imageBox.onChanged().subscribe(v -> {
                st.heightmapImage = v == null ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
            });
            content.child(w(imageBox));
            String[] hmModes = {"raise", "erase", "flatten"};
            String[] hmLabels = new String[hmModes.length];
            for (int i = 0; i < hmModes.length; i++) {
                hmLabels[i] = (hmModes[i].equals(st.heightmapMode) ? "■ " : "□ ") + Text.translatable("gui.panel.brush.heightmap." + hmModes[i]).getString();
            }
            content.child(optionChips(hmLabels, i -> {
                st.heightmapMode = hmModes[i];
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
                if (onRebuild != null) onRebuild.run();
            }));
            content.child(leverRow(Text.translatable("gui.panel.brush.heightmap.rotate").getString(),
                () -> st.heightmapRotate, v -> {
                    st.heightmapRotate = v;
                    if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
                }));
        } else if ("deform".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.deform.expr").getString()));
            var deformBox = Components.textBox(Sizing.fill(100), st.deformExpression == null ? "y-=0.2" : st.deformExpression);
            deformBox.onChanged().subscribe(v -> {
                st.deformExpression = v == null || v.isBlank() ? "y-=0.2" : v.trim();
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
            });
            content.child(w(deformBox));
        } else if ("feature".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.feature.id").getString()));
            var featureBox = Components.textBox(Sizing.fill(100), st.featureId == null ? "minecraft:oak" : st.featureId);
            featureBox.onChanged().subscribe(v -> {
                st.featureId = v == null || v.isBlank() ? "minecraft:oak" : v.trim();
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
            });
            content.child(w(featureBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("draw".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.draw.hint").getString()));
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            content.child(w(matBox));
        }
    }
}
