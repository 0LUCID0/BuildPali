package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.MaskRecipe;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;

/**
 * The mask field, made as the pattern field is ({@link MaterialFieldView}): a bar showing the mask - its conditions as
 * chips, "not" ones marked - that turns into a text box when clicked (Enter or leaving it keeps the text when the
 * server would read it, Esc drops it), and a button beside it opening the mask builder. One look for every mask in
 * the editor (the selection filter, the mask panel), as patterns have one.
 */
public final class MaskFieldView {

    private MaskFieldView() {}

    /** A mask field bound to {@code getter} / {@code setter}, under {@code label} (none when null). */
    public static FlowLayout createBound(String label, String idPrefix, Supplier<String> getter, Consumer<String> setter) {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        box.gap(2);
        if (label != null && !label.isEmpty()) box.child(infoLabel(label));
        FlowLayout slot = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        showBar(slot, idPrefix, getter, setter);
        box.child(slot);
        return box;
    }

    private static String read(Supplier<String> getter) {
        String v = getter == null ? null : getter.get();
        return v == null ? "" : v.trim();
    }

    /** The bar and the builder button beside it. */
    private static void showBar(FlowLayout slot, String idPrefix, Supplier<String> getter, Consumer<String> setter) {
        slot.clearChildren();
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(2);
        row.verticalAlignment(VerticalAlignment.CENTER);
        ButtonComponent bar = Components.button(Text.empty(), b -> showInput(slot, idPrefix, getter, setter));
        size(bar, Sizing.expand(), Sizing.fixed(16));
        bar.renderer((ctx, btn, delta) -> drawChips(ctx, btn, read(getter)));
        tooltip(bar, Text.translatable("gui.mask_field.click_to_type", read(getter).isEmpty()
            ? Text.translatable("gui.mask_builder.everything").getString() : read(getter)));
        ((Component) bar).id(idPrefix + ".bar");
        row.child(w(bar));
        row.child(builderButton(idPrefix, getter, setter, slot));
        slot.child(row);
    }

    /** The mask's conditions as chips across the bar: "not" ones in the accent colour, the rest muted. */
    private static void drawChips(net.minecraft.client.gui.DrawContext ctx, ButtonComponent btn, String mask) {
        int x = btn.getX(), y = btn.getY(), w = btn.getWidth(), h = btn.getHeight();
        int bg = EditorStyle.get(btn.isHovered() ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.SECTION_BG);
        ctx.fill(x, y, x + w, y + h, bg);
        ctx.drawBorder(x, y, w, h, EditorStyle.get(btn.isHovered() ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER));
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int cx = x + 3, ty = y + (h - 8) / 2;
        ctx.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        if (mask.isEmpty()) {
            ctx.drawText(tr, Text.translatable("gui.mask_builder.everything"), cx, ty, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
        } else {
            List<List<MaskRecipe.Cond>> groups = MaskRecipe.parse(mask).groups;
            for (int gi = 0; gi < groups.size(); gi++) {
                if (gi > 0) {
                    String or = Text.translatable("gui.mask_builder.or").getString();
                    ctx.drawText(tr, or, cx, ty, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
                    cx += tr.getWidth(or) + 4;
                }
                for (MaskRecipe.Cond c : groups.get(gi)) {
                    String t = c.text();
                    int tw = tr.getWidth(t);
                    int chipBg = EditorStyle.get(c.not ? EditorStyle.Token.CHIP_ARMED : EditorStyle.Token.PILL_BG);
                    ctx.fill(cx - 1, y + 2, cx + tw + 2, y + h - 2, chipBg);
                    ctx.drawText(tr, t, cx + 1, ty, c.not ? EditorStyle.contrastTextOn(chipBg) : EditorStyle.get(EditorStyle.Token.TEXT), false);
                    cx += tw + 6;
                    if (cx > x + w) break;
                }
            }
        }
        ctx.disableScissor();
    }

    /** The mask's text in place of the bar. */
    private static void showInput(FlowLayout slot, String idPrefix, Supplier<String> getter, Consumer<String> setter) {
        slot.clearChildren();
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(2);
        row.verticalAlignment(VerticalAlignment.CENTER);
        String initial = read(getter);
        TextBoxComponent input = Components.textBox(Sizing.expand(), initial);
        size(input, Sizing.expand(), Sizing.fixed(16));
        input.setMaxLength(1024);
        Component inputC = (Component) (Object) input;
        inputC.id(idPrefix + ".input");
        String[] typed = { initial };
        input.onChanged().subscribe(v -> typed[0] = v == null ? "" : v);
        boolean[] done = { false };
        inputC.keyPress().subscribe((key, scan, mods) -> {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (commit(typed[0], setter)) {
                    done[0] = true;
                    MinecraftClient.getInstance().execute(() -> showBar(slot, idPrefix, getter, setter));
                }
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                done[0] = true;
                MinecraftClient.getInstance().execute(() -> showBar(slot, idPrefix, getter, setter));
                return true;
            }
            return false;
        });
        inputC.focusLost().subscribe(() -> {
            if (done[0]) return;
            done[0] = true;
            commit(typed[0], setter);
            MinecraftClient.getInstance().execute(() -> showBar(slot, idPrefix, getter, setter));
        });
        row.child(w(input));
        row.child(builderButton(idPrefix, getter, setter, slot));
        slot.child(row);
        MinecraftClient.getInstance().execute(() -> {
            var fh = inputC.focusHandler();
            if (fh != null) fh.focus(inputC, Component.FocusSource.MOUSE_CLICK);
        });
    }

    private static Component builderButton(String idPrefix, Supplier<String> getter, Consumer<String> setter, FlowLayout slot) {
        var btn = Components.button(Text.empty(), b -> {
            if (MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr) {
                scr.modals().openMaskBuilderModal(read(getter), text -> {
                    if (setter != null) setter.accept(text);
                    showBar(slot, idPrefix, getter, setter);
                    scr.rebuildAllDockTabs();
                });
            }
        });
        size(btn, Sizing.fixed(16), Sizing.fixed(16));
        btn.renderer(GuiIconResources.themedFlatWithIcon(GuiIconResources.EDIT));
        tooltip(btn, Text.translatable("gui.mask_builder.open"));
        ((Component) btn).id(idPrefix + ".build");
        return w(btn);
    }

    /** Keeps {@code text} when the server's parser takes it (or it cannot be checked here); says why not otherwise. */
    static boolean commit(String text, Consumer<String> setter) {
        String t = text == null ? "" : text.trim();
        try {
            dev.buildpali.core.logic.edit.mask.MaskParser.parse(t);
        } catch (RuntimeException e) {
            EditorState.get().showToast(Text.translatable("gui.mask_builder.bad",
                e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()).getString(), true);
            return false;
        } catch (Throwable ignored) {
            // no block registry on this side: the server checks it when used
        }
        if (setter != null) setter.accept(t);
        return true;
    }
}
