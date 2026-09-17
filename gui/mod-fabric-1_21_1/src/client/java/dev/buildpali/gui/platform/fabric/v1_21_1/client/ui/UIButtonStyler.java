package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import net.minecraft.text.Text;

import java.util.Map;
import java.util.WeakHashMap;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;

/**
 * Applies a unified themed style to all owo buttons in a component tree.
 */
public final class UIButtonStyler {

    private static final Map<ButtonComponent, String> ORIGINAL_LABELS = new WeakHashMap<ButtonComponent, String>();
    private static final java.util.Set<ButtonComponent> CUSTOM_RENDERER_BUTTONS = java.util.Collections.newSetFromMap(new WeakHashMap<>());

    private UIButtonStyler() {}

    public static void markCustomRenderer(ButtonComponent button) {
        if (button != null) {
            CUSTOM_RENDERER_BUTTONS.add(button);
        }
    }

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
        if (CUSTOM_RENDERER_BUTTONS.contains(button)) {
            return; // 전용 커스텀 렌더러가 설정된 버튼은 스타일러 덮어쓰기 건너뜀
        }
        if (button.getMessage() == null || button.getMessage().getString().isEmpty()) {
            return; // keep custom icon renderers for image buttons
        }
        String original = ORIGINAL_LABELS.computeIfAbsent(button, b -> b.getMessage().getString());
        
        // 개발자가 지정한 고유 라벨(단어/기호)을 100% 훼손 없이 보존
        button.setMessage(Text.literal(original));
        tooltip(button, Text.literal(original));

        int idle = UIThemeManager.getColor("surface_variant");
        int hover = UIThemeManager.getLightenColor(idle, 0.12f);
        int pressed = UIThemeManager.getDarkenColor(idle, 0.24f);
        var flatRenderer = ButtonComponent.Renderer.flat(idle, hover, pressed);
        button.renderer((context, btn, delta) -> {
            flatRenderer.draw(context, btn, delta);
            Component c = (Component) (Object) btn;
            var handler = c.focusHandler();
            if (handler != null && handler.focused() == c) {
                EditorStyle.drawFocusOutline(context, btn.getX(), btn.getY(), btn.getWidth(), btn.getHeight());
            }
        });
        button.textShadow(false);
    }


    private static void styleTextBox(TextBoxComponent textBox) {
        textBox.setEditableColor(UIThemeManager.getColor("text_primary"));
        textBox.setUneditableColor(UIThemeManager.getColor("text_tertiary"));
    }
}
