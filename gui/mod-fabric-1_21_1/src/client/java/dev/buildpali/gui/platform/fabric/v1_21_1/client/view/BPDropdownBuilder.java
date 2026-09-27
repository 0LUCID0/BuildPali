package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 인라인 드롭다운(콤보박스) 컴포넌트 빌더.
 */
public final class BPDropdownBuilder {

    private BPDropdownBuilder() {}

    /** 클릭 시 아래로 펼쳐지는 인라인 드롭다운(콤보박스). 옵션 선택 시 접히며, 외부 클릭/포커스 상실/ESC 시 자동 닫힘. */
    public static FlowLayout buildDropdown(String[] options, int current, Consumer<Integer> onSelect) {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        box.gap(1);
        final String[] opts = (options == null || options.length == 0) ? new String[]{""} : options;
        final int[] sel = { Math.max(0, Math.min(opts.length - 1, current)) };
        final boolean[] open = { false };

        FlowLayout list = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        list.gap(1);

        ButtonComponent display = Components.button(Text.literal(opts[sel[0]] + "   \u25be"), b -> {});
        size(display, Sizing.fill(100), Sizing.fixed(20));
        display.renderer(EditorStyle.button());

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            display.setMessage(Text.literal(opts[sel[0]] + (open[0] ? "   \u25b4" : "   \u25be")));
            list.clearChildren();
            if (open[0]) {
                for (int i = 0; i < opts.length; i++) {
                    final int idx = i;
                    boolean cur = idx == sel[0];
                    var opt = Components.button(Text.literal((cur ? "\u25cf " : "\u25cb ") + opts[idx]), bb -> {
                        sel[0] = idx;
                        open[0] = false;
                        onSelect.accept(idx);
                        rebuild[0].run();
                    });
                    size(opt, Sizing.fill(100), Sizing.fixed(18));
                    opt.renderer(EditorStyle.chip(cur));
                    opt.textShadow(false);
                    list.child(w(opt));
                }
            }
        };

        Component displayComp = (Component) (Object) display;

        display.onPress(b -> {
            open[0] = !open[0];
            rebuild[0].run();
            if (open[0]) {
                FocusHandler handler = displayComp.focusHandler();
                if (handler != null) {
                    handler.focus(displayComp, Component.FocusSource.MOUSE_CLICK);
                }
            }
        });

        // 포커스 상실 시 (드롭다운 외부 클릭 등) 자동 닫힘
        displayComp.focusLost().subscribe(() -> {
            if (!open[0]) return;
            MinecraftClient.getInstance().execute(() -> {
                if (!open[0]) return;
                FocusHandler handler = displayComp.focusHandler();
                Component focused = handler != null ? handler.focused() : null;
                if (focused != null && isDescendantOf(focused, box)) {
                    return;
                }
                open[0] = false;
                rebuild[0].run();
            });
        });

        // 키보드 조작: ESC로 닫기, 위/아래 방향키로 옵션 탐색, Enter로 선택/닫기
        displayComp.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (open[0] && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                open[0] = false;
                rebuild[0].run();
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN) {
                if (!open[0]) {
                    open[0] = true;
                    rebuild[0].run();
                } else if (sel[0] < opts.length - 1) {
                    sel[0]++;
                    onSelect.accept(sel[0]);
                    rebuild[0].run();
                }
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP) {
                if (!open[0]) {
                    open[0] = true;
                    rebuild[0].run();
                } else if (sel[0] > 0) {
                    sel[0]--;
                    onSelect.accept(sel[0]);
                    rebuild[0].run();
                }
                return true;
            }
            if (open[0] && (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
                open[0] = false;
                rebuild[0].run();
                return true;
            }
            return false;
        });

        box.child(w(display));
        box.child(list);
        rebuild[0].run();
        return box;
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
