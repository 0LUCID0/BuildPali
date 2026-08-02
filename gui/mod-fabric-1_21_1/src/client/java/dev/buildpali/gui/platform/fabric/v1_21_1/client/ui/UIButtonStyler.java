package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;

/**
 * Applies a unified themed style to all owo buttons in a component tree.
 */
public final class UIButtonStyler {

    private UIButtonStyler() {}

    public static void apply(FlowLayout root) {
        if (root == null) return;
        applyRecursive(root);
    }

    private static void applyRecursive(Component component) {
        if (component == null) return;

        if (component instanceof ButtonComponent button) {
            styleButton(button);
        }

        if (component instanceof TextBoxComponent textBox) {
            styleTextBox(textBox);
        }

        if (component instanceof FlowLayout layout) {
            for (Component child : layout.children()) {
                applyRecursive(child);
            }
        }
    }

    private static void styleButton(ButtonComponent button) {
        int idle = UIThemeManager.getColor("surface_variant");
        int hover = UIThemeManager.getLightenColor(idle, 0.12f);
        int pressed = UIThemeManager.getDarkenColor(idle, 0.24f);
        button.renderer(ButtonComponent.Renderer.flat(idle, hover, pressed));
        button.textShadow(false);
    }

    private static void styleTextBox(TextBoxComponent textBox) {
        textBox.setEditableColor(UIThemeManager.getColor("text_primary"));
        textBox.setUneditableColor(UIThemeManager.getColor("text_tertiary"));
    }
}
