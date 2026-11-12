package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;

/**
 * AXIOM 스타일 마이크로 아이콘 버튼.
 *
 * <p>아이콘(아이템/텍스처/심볼)과 2~4글자의 마이크로 라벨(+5, -5, Wand, Pos1, Sph, Ext 등)을
 * 컴팩트하게 결합하여, 좁은 공간에서도 0.1초 만에 기능을 인지할 수 있도록 돕는다.</p>
 */
public final class MicroIconButton {

    private MicroIconButton() {}

    /**
     * 바닐라 아이템 + 마이크로 라벨 버튼 생성.
     */
    public static ButtonComponent item(ItemStack stack, String microLabel, String tooltipText,
                                       boolean selected, Consumer<ButtonComponent> onPress) {
        return create(stack, null, null, microLabel, tooltipText, selected, onPress);
    }

    /**
     * 텍스처 아이콘 + 마이크로 라벨 버튼 생성.
     */
    public static ButtonComponent icon(Identifier icon, String microLabel, String tooltipText,
                                       boolean selected, Consumer<ButtonComponent> onPress) {
        return create(null, icon, null, microLabel, tooltipText, selected, onPress);
    }

    /**
     * 기호(심볼) + 마이크로 라벨 버튼 생성.
     */
    public static ButtonComponent symbol(String symbol, String microLabel, String tooltipText,
                                         boolean selected, Consumer<ButtonComponent> onPress) {
        return create(null, null, symbol, microLabel, tooltipText, selected, onPress);
    }

    /**
     * 넓은 도크(>=175px)용 가로형 16px 아이콘 + 라벨 버튼 생성.
     */
    public static ButtonComponent wideIconLabel(Identifier icon, String label, String tooltipText,
                                                boolean selected, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress != null ? onPress : b -> {});
        size(btn, Sizing.fill(100), Sizing.fixed(20));

        btn.renderer((context, button, delta) -> {
            drawButtonChrome(context, button, selected);
            int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
            int iconX = x + 3;
            int iconY = y + (h - dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.SIZE) / 2;
            if (icon != null) {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.draw(context, icon, iconX, iconY,
                    selected ? EditorFixedColors.Semantic.ICON_WHITE
                        : (button.isHovered() ? EditorFixedColors.Semantic.ICON_HOVER_TINT : EditorFixedColors.Semantic.ICON_IDLE_TINT));
            }
            if (label != null && !label.isEmpty() && w > 24) {
                TextRenderer tr = MinecraftClient.getInstance().textRenderer;
                int textCol = selected ? EditorFixedColors.Semantic.ICON_WHITE
                    : (button.isHovered() ? EditorStyle.get(EditorStyle.Token.TEXT) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
                int maxTextW = Math.max(4, w - 24);
                String shown = tr.getWidth(label) > maxTextW ? tr.trimToWidth(label, Math.max(4, maxTextW - tr.getWidth("…"))) + "…" : label;
                context.drawText(tr, shown, x + 21, y + (h - 8) / 2, textCol, false);
            }
        });

        UIButtonStyler.markCustomRenderer(btn);
        if (tooltipText != null && !tooltipText.isEmpty()) {
            tooltip(btn, Text.literal(tooltipText));
        }
        return btn;
    }

    private static void drawButtonChrome(DrawContext context, ButtonComponent button, boolean selected) {
        EditorStyle.drawModernButtonChrome(context, button, selected);
    }

    private static ButtonComponent create(ItemStack item, Identifier icon, String symbol,
                                         String microLabel, String tooltipText,
                                         boolean selected, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress != null ? onPress : b -> {});
        size(btn, Sizing.fixed(26), Sizing.fixed(28));

        btn.renderer((context, button, delta) -> {
            drawButtonChrome(context, button, selected);
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();

            TextRenderer tr = MinecraftClient.getInstance().textRenderer;

            // 3. 상단 비주얼 (아이템 / 텍스처 / 심볼)
            if (item != null && !item.isEmpty()) {
                int itemX = x + (w - 16) / 2;
                int itemY = y + 1;
                context.drawItem(item, itemX, itemY);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.items++;
            } else if (icon != null) {
                int iconX = x + (w - dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.SIZE) / 2;
                int iconY = y + 1;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.draw(context, icon, iconX, iconY,
                    selected ? EditorFixedColors.Semantic.ICON_WHITE
                        : (button.isHovered() ? EditorFixedColors.Semantic.ICON_HOVER_TINT : EditorFixedColors.Semantic.ICON_IDLE_TINT));
            } else if (symbol != null && !symbol.isEmpty()) {
                int symW = tr.getWidth(symbol);
                int symX = x + (w - symW) / 2;
                int symY = y + 2;
                int symCol = selected ? EditorFixedColors.Semantic.ICON_WHITE
                    : (button.isHovered() ? EditorFixedColors.Semantic.ICON_HOVER_TINT : EditorFixedColors.Semantic.SYMBOL_IDLE_TINT);
                context.drawTextWithShadow(tr, symbol, symX, symY, symCol);
            }

            // 4. the label under it, at 1x: a label wider than the button is cut to it (the tooltip has it whole);
            //    scaling it down (0.8x and the like) blurred Latin text and broke Korean glyphs apart
            if (microLabel != null && !microLabel.isEmpty()) {
                int textCol = selected ? EditorFixedColors.Semantic.ICON_WHITE
                    : (button.isHovered() ? EditorStyle.get(EditorStyle.Token.TEXT) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
                String shown = tr.getWidth(microLabel) > w - 2 ? tr.trimToWidth(microLabel, w - 2) : microLabel;
                context.drawText(tr, shown, x + (w - tr.getWidth(shown)) / 2, y + h - 9, textCol, false);
            }
        });

        UIButtonStyler.markCustomRenderer(btn);
        if (tooltipText != null && !tooltipText.isEmpty()) {
            tooltip(btn, Text.literal(tooltipText));
        }
        return btn;
    }
}
