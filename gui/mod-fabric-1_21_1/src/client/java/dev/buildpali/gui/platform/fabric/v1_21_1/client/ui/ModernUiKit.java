package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.ActivitySidebarLayoutCalculator;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Reusable Phase-1 UI Kit primitives on top of owo-ui and {@link EditorStyle} tokens:
 * chamfered option cards, active-tool header badges, icon dropdown triggers, and pill toggle rows.
 */
public final class ModernUiKit {

    private ModernUiKit() {}

    /** True on narrower / higher-GUI-scale viewports where tighter padding keeps controls from looking chunky. */
    public static boolean isCompactUi() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc != null && mc.getWindow() != null
            && ActivitySidebarLayoutCalculator.isCompactViewport(mc.getWindow().getScaledWidth());
    }

    /** Elevated chamfered container card for grouping active tool options inside docks. */
    public static FlowLayout card(Sizing horizontal, Sizing vertical) {
        boolean compact = isCompactUi();
        FlowLayout card = Containers.verticalFlow(horizontal, vertical);
        card.surface(EditorStyle.softCardSurface());
        card.padding(Insets.of(compact ? 4 : 6));
        card.gap(compact ? 3 : 5);
        return card;
    }

    /** Header badge inside an options card displaying an icon and high-contrast tool title. */
    public static FlowLayout activeToolChip(Identifier icon, Text title) {
        boolean compact = isCompactUi();
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(compact ? 19 : 22));
        row.surface(EditorStyle.softBadgeSurface());
        row.padding(Insets.of(2, 2, compact ? 5 : 7, compact ? 4 : 5));
        row.gap(4);
        row.verticalAlignment(VerticalAlignment.CENTER);

        if (icon != null) {
            row.child(new TintedIconComponent(icon));
        }

        var label = Components.label(title != null ? title : Text.empty());
        size(label, Sizing.expand(), Sizing.content());
        label.color(Color.ofArgb(EditorStyle.contrastTextOn(EditorStyle.softBadgeBgArgb())));
        label.shadow(false);
        row.child(w(label));
        return row;
    }

    /** Full-width chamfered dropdown selector button with optional leading 16x16 icon and chevron. */
    public static ButtonComponent dropdownTrigger(Identifier icon, String label, String id,
                                                  Text tooltipText, Runnable onPress) {
        boolean compact = isCompactUi();
        final String rawLabel = label == null ? "" : label;
        var btn = Components.button(Text.empty(), b -> {
            if (onPress != null) onPress.run();
        });
        size(btn, Sizing.fill(100), Sizing.fixed(compact ? 18 : 20));
        if (id != null && !id.isBlank()) w(btn).id(id);
        if (tooltipText != null) tooltip(btn, tooltipText);

        btn.renderer((context, b, delta) -> {
            EditorStyle.drawModernButtonChrome(context, b, false);
            int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
            int fg = EditorStyle.get(b.active() ? EditorStyle.Token.TEXT : EditorStyle.Token.TEXT_MUTED);
            if (icon != null) {
                GuiIconResources.draw(context, icon, x + 4, y + (h - GuiIconResources.SIZE) / 2, fg);
            }
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            int textX = x + (icon != null ? 23 : 6);
            int chevronSpace = 14;
            int avail = Math.max(0, w - (textX - x) - chevronSpace);
            String txt = rawLabel;
            if (tr.getWidth(txt) > avail) {
                txt = tr.trimToWidth(txt, Math.max(0, avail - tr.getWidth("…"))) + "…";
            }
            int textY = y + (h - 8) / 2;
            context.drawText(tr, txt, textX, textY, fg, false);
            int chevronColor = EditorStyle.get(b.isHovered() ? EditorStyle.Token.ACCENT : EditorStyle.Token.TEXT_MUTED);
            drawCaret(context, x + w - 8, y + h / 2, chevronColor);
        });
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
        return btn;
    }

    /**
     * A 5 px wide caret pointing down, centred on (cx, cy): the open-a-list mark of drop-down buttons. Drawn, since
     * a unicode arrow in the text breaks at GUI scale 1.
     */
    public static void drawCaret(net.minecraft.client.gui.DrawContext ctx, int cx, int cy, int color) {
        for (int row = 0; row < 3; row++) {
            int half = 2 - row;
            ctx.fill(cx - half, cy - 1 + row, cx + half + 1, cy + row, color);
        }
    }

    /** The same caret pointing right (a closed fold). */
    public static void drawCaretRight(net.minecraft.client.gui.DrawContext ctx, int cx, int cy, int color) {
        for (int col = 0; col < 3; col++) {
            int half = 2 - col;
            ctx.fill(cx - 1 + col, cy - half, cx + col, cy + half + 1, color);
        }
    }

    /** Capsule toggle row backed by {@link LeverComponent} with deterministic component id and tooltip. */
    public static Component pillSwitchRow(String label, String id,
                                          BooleanSupplier state, Consumer<Boolean> onToggle, Text tip) {
        var lever = new LeverComponent(Text.literal(label), state::getAsBoolean, onToggle);
        size(lever, Sizing.fill(100), Sizing.fixed(isCompactUi() ? 18 : 20));
        if (id != null && !id.isBlank()) w(lever).id(id);
        if (tip != null) tooltip(lever, tip);
        return w(lever);
    }

    private static final class TintedIconComponent extends BaseComponent {
        private final Identifier icon;

        private TintedIconComponent(Identifier icon) {
            this.icon = icon;
            sizing(Sizing.fixed(GuiIconResources.SIZE), Sizing.fixed(GuiIconResources.SIZE));
        }

        @Override
        public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
            int fg = EditorStyle.contrastTextOn(EditorStyle.softBadgeBgArgb());
            GuiIconResources.draw(context, icon, this.x, this.y, fg);
        }
    }
}
