package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Unified modal shell, surface, header/footer chrome, and dismiss helpers shared by all BuildPali modals.
 */
public final class ModalChrome {

    public static final int CARD_PADDING = 10;
    public static final int CARD_GAP = 6;
    public static final int HEADER_HEIGHT = 22;
    public static final int CLOSE_SIZE = 18;
    public static final int HEADER_GAP = 4;
    public static final int FOOTER_HEIGHT = 24;
    public static final int FOOTER_GAP = 6;

    private ModalChrome() {}

    /** Centered modal backdrop with ScreenDimRenderer compatibility (Surface.BLANK) and safe dismiss. */
    public static FlowLayout backdrop(Runnable onDismiss) {
        return backdropWithAlignment(VerticalAlignment.CENTER, null, onDismiss);
    }

    /** Top-aligned modal backdrop (e.g., command palette) with top margin and safe dismiss. */
    public static FlowLayout backdropTop(int topPadding, Runnable onDismiss) {
        return backdropWithAlignment(VerticalAlignment.TOP, Insets.of(topPadding, 0, 0, 0), onDismiss);
    }

    private static FlowLayout backdropWithAlignment(VerticalAlignment vAlign, Insets padding, Runnable onDismiss) {
        FlowLayout overlay = AdaptiveContainer.screenOverlay();
        overlay.positioning(Positioning.absolute(0, 0));
        overlay.surface(Surface.BLANK);
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(vAlign);
        if (padding != null) overlay.padding(padding);
        final long openedMs = System.currentTimeMillis();
        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (System.currentTimeMillis() - openedMs < 80L) {
                return true;
            }
            if (btn == 0 && onDismiss != null) {
                onDismiss.run();
            }
            return true;
        });
        return overlay;
    }

    /** Applies the standard POPUP_BG + crisp 1px BORDER surface, padding, gap, and click absorption to a card. */
    public static FlowLayout styleCard(FlowLayout card) {
        return styleCardWithHook(card, null);
    }

    /** Same as {@link #styleCard(FlowLayout)}, invoking {@code onDrawHook} each frame when the card draws. */
    public static FlowLayout styleCardWithHook(FlowLayout card, Runnable onDrawHook) {
        Surface base = EditorStyle.modalCardSurface();
        if (onDrawHook == null) {
            card.surface(base);
        } else {
            card.surface((context, component) -> {
                base.draw(context, component);
                onDrawHook.run();
            });
        }
        card.padding(Insets.of(CARD_PADDING));
        card.gap(CARD_GAP);
        card.mouseDown().subscribe((x, y, btn) -> true);
        return card;
    }

    /** Builds the standard modal header row: neutral title, optional muted subtitle, trailing actions, and 18x18 close button. */
    public static FlowLayout headerRow(Text title, LabelComponent subtitleOrNull, String closeIdOrNull,
                                       Runnable onClose, Component... trailingActions) {
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(HEADER_HEIGHT));
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.gap(HEADER_GAP);

        LabelComponent titleLbl = Components.label(title);
        titleLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        header.child(w(titleLbl));

        if (subtitleOrNull != null) {
            subtitleOrNull.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            FlowLayout subtitleWrap = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(HEADER_HEIGHT));
            subtitleWrap.verticalAlignment(VerticalAlignment.CENTER);
            subtitleWrap.allowOverflow(false);
            subtitleWrap.child(w(subtitleOrNull));
            header.child(subtitleWrap);
        } else {
            header.child(Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
        }

        if (trailingActions != null) {
            for (Component action : trailingActions) {
                if (action != null) header.child(action);
            }
        }

        ButtonComponent closeBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> {
            if (onClose != null) onClose.run();
        }));
        size(closeBtn, Sizing.fixed(CLOSE_SIZE), Sizing.fixed(CLOSE_SIZE));
        if (closeIdOrNull != null && !closeIdOrNull.isEmpty()) w(closeBtn).id(closeIdOrNull);
        header.child(w(closeBtn));
        return header;
    }

    /** Wraps {@link #headerRow} and a 1px {@link #separator()} as a single header unit (safe with scrollMiddle). */
    public static FlowLayout headerBlock(Text title, LabelComponent subtitleOrNull, String closeIdOrNull,
                                         Runnable onClose, Component... trailingActions) {
        FlowLayout block = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        block.gap(4);
        block.child(headerRow(title, subtitleOrNull, closeIdOrNull, onClose, trailingActions));
        block.child(separator());
        return block;
    }

    /** Full-width 1px theme separator line. */
    public static FlowLayout separator() {
        FlowLayout sep = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        sep.surface(EditorStyle.surface(Token.SEPARATOR));
        return sep;
    }

    /** Elevated modal section card with 1px SEPARATOR outline. */
    public static FlowLayout sectionCard() {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        box.surface(EditorStyle.modalSectionSurface());
        box.padding(Insets.of(8));
        box.gap(5);
        return box;
    }

    /** Inset well container (code boxes, previews, metadata cards) with 1px SEPARATOR outline. */
    public static FlowLayout insetBox() {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        box.surface(EditorStyle.modalInsetSurface());
        box.padding(Insets.of(6));
        box.gap(4);
        return box;
    }

    /** Standard right-aligned modal footer action row. */
    public static FlowLayout footer() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(FOOTER_HEIGHT));
        row.horizontalAlignment(HorizontalAlignment.RIGHT);
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.gap(FOOTER_GAP);
        return row;
    }

    /** Text-labeled neutral secondary modal CTA button (Cancel / Close / Keep Editing). */
    public static ButtonComponent neutralButton(Text label, String idOrNull, Consumer<ButtonComponent> onPress) {
        return textCtaButton(label, EditorStyle.styledButtonText(label, false), EditorStyle.button(), idOrNull, onPress);
    }

    /** Text-labeled primary modal CTA button (Confirm / Apply / Save / Export). */
    public static ButtonComponent primaryButton(Text label, String idOrNull, Consumer<ButtonComponent> onPress) {
        return textCtaButton(label, EditorStyle.styledButtonText(label, true), EditorStyle.primaryButton(), idOrNull, onPress);
    }

    /** Text-labeled destructive modal CTA button (Delete / Discard / Force Save). */
    public static ButtonComponent dangerButton(Text label, String idOrNull, Consumer<ButtonComponent> onPress) {
        return textCtaButton(label, EditorStyle.styledDangerText(label), EditorStyle.dangerButton(), idOrNull, onPress);
    }

    private static ButtonComponent textCtaButton(Text rawLabel, Text styledLabel, ButtonComponent.Renderer renderer,
                                                 String idOrNull, Consumer<ButtonComponent> onPress) {
        var mc = MinecraftClient.getInstance();
        int textW = (mc != null && mc.textRenderer != null)
                ? mc.textRenderer.getWidth(rawLabel)
                : rawLabel.getString().length() * 6;
        int btnW = Math.max(48, Math.min(140, textW + 14));
        ButtonComponent btn = Components.button(styledLabel, onPress);
        size(btn, Sizing.fixed(btnW), Sizing.fixed(20));
        btn.renderer(renderer);
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
        if (idOrNull != null && !idOrNull.isEmpty()) w(btn).id(idOrNull);
        return btn;
    }

    /** Binds Escape key dismissal to {@code card}. */
    public static void bindEscape(FlowLayout card, Runnable onClose) {
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE && onClose != null) {
                onClose.run();
                return true;
            }
            return false;
        });
    }
}
