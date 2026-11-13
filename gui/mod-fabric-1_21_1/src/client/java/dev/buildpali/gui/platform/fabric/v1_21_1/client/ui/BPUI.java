package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;
import org.lwjgl.glfw.GLFW;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import java.util.function.Consumer;
import io.wispforest.owo.ui.component.NonScrollableDiscreteSlider;
import io.wispforest.owo.ui.util.FocusHandler;

/**
 * BuildPali Type-Safe UI Facade (BPUI)
 * OwO-UI의 Fabric Loom 제네릭 난독화 결함을 단일 창구에서 래핑하여,
 * 화면 코드에서 (Component)나 w() 등의 번거로운 캐스팅 없이 깔끔하게 컴포넌트를 조립할 수 있게 한다.
 */
public final class BPUI {

    private BPUI() {}

    /** 타입 안전 버튼 생성 */
    public static Component button(Text label, Consumer<ButtonComponent> onPress) {
        ButtonComponent btn = Components.button(label, onPress::accept);
        return OwoCompat.w(btn);
    }

    /** 고정 크기 타입 안전 버튼 생성 */
    public static Component button(Text label, int width, int height, Consumer<ButtonComponent> onPress) {
        ButtonComponent btn = Components.button(label, onPress::accept);
        OwoCompat.size(btn, Sizing.fixed(width), Sizing.fixed(height));
        return OwoCompat.w(btn);
    }

    /** 텍스트 입력창 생성 (자동 onChanged 구독 및 Enter/Esc 포커스 해제 지원) */
    public static Component textBox(int width, String initialText, Consumer<String> onChanged) {
        TextBoxComponent box = Components.textBox(Sizing.fixed(width), initialText == null ? "" : initialText);
        if (onChanged != null) {
            box.onChanged().subscribe(onChanged::accept);
        }
        ((Component) (Object) box).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                FocusHandler handler = ((Component) (Object) box).focusHandler();
                if (handler != null) handler.focus(null, Component.FocusSource.KEYBOARD_CYCLE);
                return true;
            }
            return false;
        });
        return OwoCompat.w(box);
    }

    /** 텍스트 라벨 생성 */
    public static Component label(Text text) {
        LabelComponent lbl = Components.label(text);
        return OwoCompat.w(lbl);
    }

    /** 색상이 지정된 텍스트 라벨 생성 */
    public static Component label(Text text, int colorHex) {
        LabelComponent lbl = Components.label(text);
        lbl.color(Color.ofArgb(colorHex));
        return OwoCompat.w(lbl);
    }

    /** 단계별 슬라이더 생성 */
    public static Component discreteSlider(int width, int min, int max, int initialVal, Consumer<Integer> onChanged) {
        DiscreteSliderComponent slider = new NonScrollableDiscreteSlider(Sizing.fixed(width), min, max);
        slider.setFromDiscreteValue(initialVal);
        if (onChanged != null) {
            slider.onChanged().subscribe(val -> onChanged.accept((int) Math.round(val)));
        }
        return OwoCompat.w(slider);
    }

    /** 가로 플로우 컨테이너 생성 */
    public static FlowLayout row(int gap, Component... children) {
        FlowLayout r = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        r.verticalAlignment(VerticalAlignment.CENTER);
        r.gap(gap);
        for (Component c : children) {
            if (c != null) r.child(c);
        }
        return r;
    }

    /** 세로 플로우 컨테이너 생성 */
    public static FlowLayout column(int gap, Component... children) {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(gap);
        for (Component c : children) {
            if (c != null) col.child(c);
        }
        return col;
    }

    /** 1px 구분선 생성 */
    public static FlowLayout separator(int colorHex) {
        FlowLayout sep = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        sep.surface(Surface.flat(colorHex));
        return sep;
    }

    /** 컴포넌트 크기 조정 */
    public static <T> T size(T component, int w, int h) {
        return OwoCompat.size(component, Sizing.fixed(w), Sizing.fixed(h));
    }

    /** 컴포넌트 툴팁 설정 */
    public static <T> T tooltip(T component, Text tip) {
        return OwoCompat.tooltip(component, tip);
    }
}
