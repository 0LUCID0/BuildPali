package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.pattern;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Controller and UI builder for pattern manipulation tools (Normalize, Equalize, Reset)
 * and pattern expression text input with real-time model synchronization.
 */
public final class PatternToolsAndExpressionBar {

    private final BlockPatternModel model;
    private final Runnable onPlayClickSound;
    private final Runnable onEntriesRebuild;

    private TextBoxComponent exprBox;

    public PatternToolsAndExpressionBar(
            BlockPatternModel model,
            Runnable onPlayClickSound,
            Runnable onEntriesRebuild
    ) {
        this.model = model;
        this.onPlayClickSound = onPlayClickSound;
        this.onEntriesRebuild = onEntriesRebuild;

        model.addListener(this::syncExpressionText);
    }

    public FlowLayout buildToolRow() {
        FlowLayout toolRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        toolRow.gap(4);

        var normBtn = BPViewBuilder.squareIconBtn(GuiIconResources.NORMALIZE, 20, "pattern.normalize",
                Text.translatable("gui.pattern.tip.normalize"), b -> {
            model.normalize();
            if (onPlayClickSound != null) onPlayClickSound.run();
            if (onEntriesRebuild != null) onEntriesRebuild.run();
        });
        toolRow.child(w(normBtn));

        var eqBtn = BPViewBuilder.squareIconBtn(GuiIconResources.EQUALIZE, 20, "pattern.equalize",
                Text.translatable("gui.pattern.tip.equalize"), b -> {
            model.equalize();
            if (onPlayClickSound != null) onPlayClickSound.run();
            if (onEntriesRebuild != null) onEntriesRebuild.run();
        });
        toolRow.child(w(eqBtn));

        var clearBtn = BPViewBuilder.squareDangerBtn(GuiIconResources.REFRESH, 20, "pattern.reset",
                Text.translatable("gui.pattern.tip.reset"), b -> {
            model.clear();
            if (onPlayClickSound != null) onPlayClickSound.run();
            if (onEntriesRebuild != null) onEntriesRebuild.run();
        });
        toolRow.child(w(clearBtn));

        return toolRow;
    }

    public FlowLayout buildExpressionRow() {
        FlowLayout exprRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        exprRow.verticalAlignment(VerticalAlignment.CENTER);
        exprRow.gap(3);

        var exprLbl = Components.label(Text.translatable("gui.pattern.expr_label"));
        exprLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        exprRow.child(w(exprLbl));
        exprBox = Components.textBox(Sizing.expand(), "");
        // the text field's default length cut a long pattern (five blocks and more) short; set it before the text
        exprBox.setMaxLength(4096);
        exprBox.setText(model.toPatternString());
        exprRow.child(w(exprBox));

        Runnable parseAction = () -> {
            String text = exprBox.getText();
            if (model.loadFromPatternString(text)) {
                if (onPlayClickSound != null) onPlayClickSound.run();
                if (onEntriesRebuild != null) onEntriesRebuild.run();
                EditorState.get().showToast(Text.translatable("gui.pattern.toast.loaded").getString(), false);
            } else {
                EditorState.get().showToast(Text.translatable("gui.pattern.toast.invalid").getString(), true);
            }
        };

        ((io.wispforest.owo.ui.core.Component) (Object) exprBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
                parseAction.run();
                return true;
            }
            return false;
        });

        var parseBtn = BPViewBuilder.squareIconBtn(GuiIconResources.ARROW_UP, 20, "pattern.load",
                Text.translatable("gui.pattern.btn.load"), b -> parseAction.run());
        exprRow.child(w(parseBtn));

        return exprRow;
    }

    public void syncExpressionText() {
        if (exprBox != null) {
            exprBox.setText(model.toPatternString());
        }
    }
}
