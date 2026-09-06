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
        if (button.getMessage() == null || button.getMessage().getString().isEmpty()) {
            return; // keep custom icon renderers for image buttons
        }
        String original = ORIGINAL_LABELS.computeIfAbsent(button, b -> b.getMessage().getString());
        
        // 텍스트가 이미 상세한 액션 레이블(2글자 초과)인 경우 텍스트를 보존하고 툴팁만 부가
        // 단축 버튼(1~2자 심볼/글리프)인 경우에만 정규화
        if (original.length() <= 2 || isSymbolLike(original.trim())) {
            String iconGlyph = iconForLabel(original);
            button.setMessage(Text.literal(iconGlyph));
        } else {
            button.setMessage(Text.literal(original));
        }
        tooltip(button, Text.literal(original));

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

    private static String iconForLabel(String label) {
        if (label == null || label.isBlank()) return "•";
        String trimmed = label.trim();
        if (isSymbolLike(trimmed)) return trimmed;
        String lower = trimmed.toLowerCase();

        if (containsAny(lower, "save", "저장")) return "💾";
        if (containsAny(lower, "close", "닫기", "취소")) return "✖";
        if (containsAny(lower, "settings", "설정")) return "⚙";
        if (containsAny(lower, "search", "검색", "palette")) return "🔍";
        if (containsAny(lower, "apply", "실행", "run", "exec")) return "▶";
        if (containsAny(lower, "reset", "restore", "복원")) return "↺";
        if (containsAny(lower, "history", "undo", "redo", "히스토리")) return "🕘";
        if (containsAny(lower, "ai")) return "🤖";
        if (containsAny(lower, "terrain", "지형")) return "⛰";
        if (containsAny(lower, "shape", "palette", "브러시", "brush")) return "🧩";
        if (containsAny(lower, "module", "모듈", "info", "정보")) return "ℹ";
        if (containsAny(lower, "theme", "테마", "color", "색상")) return "🎨";
        if (containsAny(lower, "key", "shortcut", "단축키")) return "⌨";
        if (containsAny(lower, "copy", "paste", "clipboard", "클립")) return "📋";
        if (containsAny(lower, "list", "show")) return "☰";
        if (containsAny(lower, "add", "new", "생성")) return "＋";
        if (containsAny(lower, "delete", "remove", "clear", "삭제")) return "🗑";

        return "•";
    }

    private static boolean containsAny(String text, String... tokens) {
        for (String token : tokens) {
            if (text.contains(token)) return true;
        }
        return false;
    }

    private static boolean isSymbolLike(String value) {
        if (value.length() == 1) return true;
        int cp = value.codePointAt(0);
        return Character.getType(cp) == Character.OTHER_SYMBOL;
    }
}
