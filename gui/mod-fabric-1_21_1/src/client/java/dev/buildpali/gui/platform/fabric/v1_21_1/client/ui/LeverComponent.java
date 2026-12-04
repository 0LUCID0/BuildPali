package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * An on/off lever backed by vanilla {@link ButtonWidget}: the label on the left, the state word
 * and a switch on the right; a click (or Enter/Space) flips it.
 */
public class LeverComponent extends ButtonWidget {

    private final Supplier<Boolean> state;
    private final Consumer<Boolean> onSet;
    private final String onWord;
    private final String offWord;
    private float knob = -1f;
    private long lastNanos;
    private boolean compact;

    public static final int SWITCH_W = 24, SWITCH_H = 12;

    public LeverComponent(Text label, Supplier<Boolean> state, Consumer<Boolean> onSet) {
        super(0, 0, 120, 18, label, b -> ((LeverComponent) b).flip(), DEFAULT_NARRATION_SUPPLIER);
        this.state = state;
        this.onSet = onSet;
        this.onWord = Text.translatable("gui.panel.sym.on").getString();
        this.offWord = Text.translatable("gui.panel.sym.off").getString();
    }

    /** Just the switch: for a row in a list, where the row itself says what the lever is. */
    public LeverComponent compact() {
        this.compact = true;
        return this;
    }

    /** The width that shows {@code label}, the longer state word and the switch whole: for a row of levers. */
    public static int fitWidth(Text label) {
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int word = Math.max(tr.getWidth(Text.translatable("gui.panel.sym.on")), tr.getWidth(Text.translatable("gui.panel.sym.off")));
        return 6 + tr.getWidth(label) + 6 + word + 4 + SWITCH_W + 5;
    }

    /**
     * The switch as the lever draws it (a chamfered pill track, accented when on, and a knob at {@code knob}: 0 off, 1 on), for
     * toggles drawn by hand outside owo so they look the same.
     */
    public static void drawSwitch(DrawContext ctx, int tx, int ty, Boolean on, float knob) {
        int track = on == null ? EditorStyle.get(EditorStyle.Token.BUTTON_DISABLED)
            : on ? EditorStyle.tone(EditorStyle.Token.ACCENT, EditorStyle.Token.CHIP_ARMED, 0.25f)
                 : EditorStyle.tone(EditorStyle.Token.WINDOW_BG, EditorStyle.Token.BORDER, 0.45f);
        int border = on != null && on ? EditorStyle.get(EditorStyle.Token.ACCENT) : EditorStyle.get(EditorStyle.Token.BORDER);
        EditorStyle.drawChamferedFrame(ctx, tx, ty, SWITCH_W, SWITCH_H, track, border, 0);
        int ks = SWITCH_H - 4;
        int kx = tx + 2 + Math.round(knob * (SWITCH_W - 4 - ks));
        int thumb = EditorStyle.contrastTextOn(track);
        EditorStyle.drawChamferedFrame(ctx, kx, ty + 2, ks, ks, thumb, thumb, 0);
    }

    /** On, off, or null before the state is known. */
    public Boolean on() {
        return state.get();
    }

    /** Put the lever to {@code on}, whichever way it stands. */
    public void set(boolean on) {
        onSet.accept(on);
    }

    private void flip() {
        Boolean cur = state.get();
        if (cur != null) set(!cur);
    }

    @Override
    public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        Boolean on = state.get();

        int rowBg = EditorStyle.get(!active ? EditorStyle.Token.BUTTON_DISABLED
            : isHovered() ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON);
        int rowBorder = isHovered() ? EditorStyle.get(EditorStyle.Token.BORDER) : EditorStyle.get(EditorStyle.Token.SEPARATOR);
        EditorStyle.drawChamferedFrame(ctx, x, y, w, h, rowBg, rowBorder, 0);
        if (isFocused()) EditorStyle.drawFocusOutline(ctx, x, y, w, h);

        // the switch: a track and a square knob that slides between its ends
        int tw = SWITCH_W, th = SWITCH_H;
        int tx = compact ? x + (w - tw) / 2 : x + w - tw - 5, ty = y + (h - th) / 2;
        float target = on == null ? 0.5f : on ? 1f : 0f;
        long now = System.nanoTime();
        if (knob < 0) {
            knob = target;
        } else {
            float step = Math.min(1f, (now - lastNanos) / 90_000_000f);   // ~90 ms end to end
            knob = knob < target ? Math.min(target, knob + step) : Math.max(target, knob - step);
        }
        lastNanos = now;
        drawSwitch(ctx, tx, ty, on, knob);
        if (compact) return;

        // the state word, then the label in what is left
        String word = on == null ? "…" : on ? onWord : offWord;
        int wordX = tx - 4 - tr.getWidth(word);
        int textY = y + (h - 8) / 2;
        ctx.drawText(tr, word, wordX, textY,
            on != null && on ? EditorStyle.get(EditorStyle.Token.ACCENT) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
        int room = Math.max(0, wordX - 6 - (x + 6));
        String label = getMessage().getString();
        if (tr.getWidth(label) > room) label = tr.trimToWidth(label, Math.max(0, room - tr.getWidth("…"))) + "…";
        ctx.drawText(tr, label, x + 6, textY,
            EditorStyle.get(active ? EditorStyle.Token.TEXT : EditorStyle.Token.TEXT_MUTED), false);
    }
}
