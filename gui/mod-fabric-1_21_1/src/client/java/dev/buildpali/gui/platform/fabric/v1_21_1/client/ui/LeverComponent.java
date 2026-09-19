package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.component.ButtonComponent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * An on/off lever, in place of a pair of opposite buttons ("X off" | "X on"): the label on the
 * left, the state word and a switch on the right; a click (or Enter/Space) flips it.
 *
 * <p>The state is read every frame from {@code state}, so the lever follows the world without a
 * rebuild. Null means not known yet: the knob sits in the middle and a click does nothing. The
 * label is the button's message, so the harness finds a lever by it like any button.</p>
 */
public class LeverComponent extends ButtonComponent {

    /** The switch's green when on; readable on every preset. */
    private static final int ON_COLOR = 0xFF2EA043;

    private final Supplier<Boolean> state;
    private final Consumer<Boolean> onSet;
    private final String onWord;
    private final String offWord;
    /** Where the knob is drawn: 0 off side, 1 on side; slides to where the state says. */
    private float knob = -1f;
    private long lastNanos;

    public LeverComponent(Text label, Supplier<Boolean> state, Consumer<Boolean> onSet) {
        super(label, b -> ((LeverComponent) b).flip());
        this.state = state;
        this.onSet = onSet;
        this.onWord = Text.translatable("gui.panel.sym.on").getString();
        this.offWord = Text.translatable("gui.panel.sym.off").getString();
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

        ctx.fill(x, y, x + w, y + h, EditorStyle.get(!active ? EditorStyle.Token.BUTTON_DISABLED
            : isHovered() ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON));
        if (isFocused()) EditorStyle.drawFocusOutline(ctx, x, y, w, h);

        // the switch: a track and a square knob that slides between its ends
        int tw = 20, th = 10;
        int tx = x + w - tw - 5, ty = y + (h - th) / 2;
        float target = on == null ? 0.5f : on ? 1f : 0f;
        long now = System.nanoTime();
        if (knob < 0) {
            knob = target;
        } else {
            float step = Math.min(1f, (now - lastNanos) / 90_000_000f);   // ~90 ms end to end
            knob = knob < target ? Math.min(target, knob + step) : Math.max(target, knob - step);
        }
        lastNanos = now;
        int track = on == null ? EditorStyle.get(EditorStyle.Token.BUTTON_DISABLED)
            : on ? ON_COLOR : EditorStyle.get(EditorStyle.Token.BORDER);
        ctx.fill(tx, ty, tx + tw, ty + th, track);
        int ks = th - 2;
        int kx = tx + 1 + Math.round(knob * (tw - 2 - ks));
        ctx.fill(kx, ty + 1, kx + ks, ty + 1 + ks, 0xFFF0F0F0);

        // the state word, then the label in what is left
        String word = on == null ? "…" : on ? onWord : offWord;
        int wordX = tx - 4 - tr.getWidth(word);
        int textY = y + (h - 8) / 2;
        ctx.drawText(tr, word, wordX, textY,
            on != null && on ? ON_COLOR : EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
        int room = Math.max(0, wordX - 6 - (x + 6));
        String label = getMessage().getString();
        if (tr.getWidth(label) > room) label = tr.trimToWidth(label, Math.max(0, room - tr.getWidth("…"))) + "…";
        ctx.drawText(tr, label, x + 6, textY,
            EditorStyle.get(active ? EditorStyle.Token.TEXT : EditorStyle.Token.TEXT_MUTED), false);
    }
}
