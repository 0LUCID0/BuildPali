package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.ParentComponent;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Combo box builder.
 */
public final class BPDropdownBuilder {

    private BPDropdownBuilder() {}

    /**
     * A combo box: a button showing the choice; clicked, its options open as a list over the page below it.
     *
     * <p>The list is not part of the page's layout: it opens above it (in the topmost container under the screen's
     * root, which for a modal is the modal itself, drawn on its own path), so opening it neither pushes the rows below
     * down nor gets clipped by a fixed-height row. It follows the button while the page scrolls and goes away when the
     * button does. Picking an option, clicking elsewhere, or Esc closes it; arrow keys move the choice.</p>
     */
    public static FlowLayout buildDropdown(String[] options, int current, Consumer<Integer> onSelect) {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        final String[] opts = (options == null || options.length == 0) ? new String[]{""} : options;
        final int[] sel = { Math.max(0, Math.min(opts.length - 1, current)) };
        final boolean[] open = { false };

        ButtonComponent display = Components.button(Text.literal(opts[sel[0]]), b -> {});
        size(display, Sizing.fill(100), Sizing.fixed(20));
        // the caret is drawn (a unicode arrow in the text breaks at GUI scale 1): down closed, up open
        display.renderer((ctx, btn, delta) -> {
            EditorStyle.button().draw(ctx, btn, delta);
            drawCaret(ctx, btn.getX() + btn.getWidth() - 10, btn.getY() + btn.getHeight() / 2, open[0],
                EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
        });
        Component displayComp = (Component) (Object) display;

        FlowLayout list = Containers.verticalFlow(Sizing.fixed(1), Sizing.content());
        list.gap(1);
        list.padding(Insets.of(1));
        // owo moves each child by its z-index and the GUI layer depth-tests, so drawing last is not enough to be on
        // top: without a high z the page's own deeper layers (card, scroll, fields) covered the list
        list.zIndex(400);
        final ParentComponent[] host = { null };
        final int[] shownAt = { Integer.MIN_VALUE, Integer.MIN_VALUE, -1 };

        final Runnable[] rebuild = new Runnable[1];
        final Runnable close = () -> {
            if (!open[0]) return;
            open[0] = false;
            rebuild[0].run();
        };

        // drawn every frame while open: keep the list under the button, or drop it once the button is gone
        list.surface((ctx, comp) -> {
            if (!open[0]) return;
            if (host[0] == null || !isDescendantOf(displayComp, (Component) host[0])) {
                MinecraftClient.getInstance().send(close);   // the page was rebuilt or closed (not while drawing)
                return;
            }
            int x = displayComp.x() - host[0].x(), y = displayComp.y() + displayComp.height() - host[0].y();
            if (x != shownAt[0] || y != shownAt[1] || displayComp.width() != shownAt[2]) {
                shownAt[0] = x;
                shownAt[1] = y;
                shownAt[2] = displayComp.width();
                list.positioning(Positioning.absolute(x, y));
                list.horizontalSizing(Sizing.fixed(displayComp.width()));
            }
            EditorStyle.borderedSurface(EditorStyle.Token.POPUP_BG, EditorStyle.Token.BORDER).draw(ctx, comp);
        });

        rebuild[0] = () -> {
            display.setMessage(Text.literal(opts[sel[0]]));
            if (open[0]) {
                // attach first, then fill: owo does not lay out a detached container again when its children change,
                // so a list filled while detached kept the height it had when emptied (1 px) from the second opening
                ParentComponent h = topContainer(box);
                if (h != host[0]) {
                    if (host[0] != null) host[0].removeChild(list);
                    host[0] = h;
                }
                if (h != null && !list.hasParent()) {
                    shownAt[0] = shownAt[1] = Integer.MIN_VALUE;
                    list.positioning(Positioning.absolute(displayComp.x() - h.x(), displayComp.y() + displayComp.height() - h.y()));
                    list.horizontalSizing(Sizing.fixed(Math.max(1, displayComp.width())));
                    ((FlowLayout) h).child(list);   // last child: drawn above the page and first to get clicks
                }
                list.clearChildren();
                for (int i = 0; i < opts.length; i++) {
                    final int idx = i;
                    var opt = Components.button(Text.literal(opts[idx]), bb -> {
                        sel[0] = idx;
                        open[0] = false;
                        onSelect.accept(idx);
                        rebuild[0].run();
                    });
                    size(opt, Sizing.fill(100), Sizing.fixed(18));
                    opt.renderer(EditorStyle.chip(idx == sel[0]));
                    opt.textShadow(false);
                    list.child(w(opt));
                }
            } else if (host[0] != null) {
                host[0].removeChild(list);
                host[0] = null;
                list.clearChildren();
            }
        };

        display.onPress(b -> {
            open[0] = !open[0];
            rebuild[0].run();
            if (open[0]) {
                FocusHandler handler = displayComp.focusHandler();
                if (handler != null) handler.focus(displayComp, Component.FocusSource.MOUSE_CLICK);
            }
        });

        // clicking elsewhere closes it (an option click moves the focus into the list first, and keeps it open).
        // send, not execute: on the render thread execute runs at once, before the click has moved the focus, so
        // it closed the list under an option click and reopened it under a click on the button (no response)
        displayComp.focusLost().subscribe(() -> {
            if (!open[0]) return;
            MinecraftClient.getInstance().send(() -> {
                if (!open[0]) return;
                FocusHandler handler = displayComp.focusHandler();
                Component focused = handler != null ? handler.focused() : null;
                if (focused != null && (isDescendantOf(focused, box) || isDescendantOf(focused, list))) return;
                close.run();
            });
        });

        // Esc closes, up/down move the choice, Enter closes
        displayComp.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (open[0] && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                close.run();
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP) {
                boolean down = keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN;
                if (!open[0]) {
                    open[0] = true;
                } else if (down ? sel[0] < opts.length - 1 : sel[0] > 0) {
                    sel[0] += down ? 1 : -1;
                    onSelect.accept(sel[0]);
                }
                rebuild[0].run();
                return true;
            }
            if (open[0] && (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
                close.run();
                return true;
            }
            return false;
        });

        box.child(w(display));
        rebuild[0].run();
        return box;
    }

    /** A 5 px wide caret centred on (cx, cy): pointing down, or up when {@code up}. */
    private static void drawCaret(net.minecraft.client.gui.DrawContext ctx, int cx, int cy, boolean up, int color) {
        for (int row = 0; row < 3; row++) {
            int half = up ? row : 2 - row;
            int y = cy - 1 + row;
            ctx.fill(cx - half, y, cx + half + 1, y + 1, color);
        }
    }

    /** The container right under the screen's root that holds {@code c} (a modal overlay, a dock), if it is a FlowLayout. */
    private static ParentComponent topContainer(Component c) {
        Component cur = c;
        while (cur != null && cur.hasParent()) {
            ParentComponent p = cur.parent();
            if (p == null || !((Component) p).hasParent()) {
                return cur instanceof FlowLayout f ? f : (p instanceof FlowLayout pf ? pf : null);
            }
            cur = (Component) p;
        }
        return null;
    }

    private static boolean isDescendantOf(Component child, Component targetParent) {
        Component cur = child;
        while (cur != null) {
            if (cur == targetParent) return true;
            if (!cur.hasParent()) break;
            cur = (Component) cur.parent();
        }
        return false;
    }
}
