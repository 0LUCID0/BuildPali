package dev.buildpali.gui.platform.fabric.v1_21_1.client.focus;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.CheckboxComponent;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.ParentComponent;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.EditBoxWidget;

import java.util.ArrayList;
import java.util.List;

/**
 * 활성 패널(도크/헤더바) 내부의 위젯 간 순차 포커스 순환(Tab / Shift+Tab)을 전담하는 내비게이터.
 */
public final class ChildFocusNavigator {

    private ChildFocusNavigator() {}

    /**
     * 특정 컨테이너 내부의 모든 상호작용 가능한 위젯(버튼, 텍스트박스, 슬라이더, 체크박스 등)을 순서대로 수집합니다.
     */
    public static List<Component> collectFocusableComponents(ParentComponent root) {
        List<Component> list = new ArrayList<>();
        collectRecursive(root, list);
        return list;
    }

    private static void collectRecursive(Component comp, List<Component> list) {
        if (comp == null) return;
        if (isActionable(comp)) {
            list.add(comp);
        }
        if (comp instanceof ParentComponent parent) {
            for (Component child : parent.children()) {
                collectRecursive(child, list);
            }
        }
    }

    public static boolean isActionable(Component comp) {
        if (comp == null) return false;
        if (comp instanceof ClickableWidget cw && !cw.active) return false;
        return comp instanceof ButtonComponent
            || comp instanceof TextBoxComponent
            || comp instanceof EditBoxWidget
            || comp instanceof DiscreteSliderComponent
            || comp instanceof CheckboxComponent;
    }

    /**
     * 현재 포커스된 위젯에 대해 기본 키보드 액션(체크박스 토글, 버튼 실행)을 수행합니다.
     * @return 액션이 성공적으로 처리되었으면 true
     */
    public static boolean executeFocusedAction(Component focused) {
        if (focused == null) return false;
        if (focused instanceof CheckboxComponent checkbox) {
            checkbox.checked(!checkbox.isChecked());
            return true;
        }
        if (focused instanceof ButtonComponent button) {
            button.onPress();
            return true;
        }
        return false;
    }

    /**
     * 컨테이너 내부의 위젯들 간에 순차적으로 포커스를 순환 이동(Tab / Shift+Tab)시킵니다.
     */
    public static boolean cycleChildFocus(ParentComponent container, boolean forward) {
        if (container == null) return false;
        List<Component> list = collectFocusableComponents(container);
        if (list.isEmpty()) return false;

        FocusHandler handler = container.focusHandler();
        if (handler == null) return false;

        Component currentFocused = handler.focused();
        int currentIndex = -1;
        if (currentFocused != null) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i) == currentFocused) {
                    currentIndex = i;
                    break;
                }
            }
        }

        int nextIndex;
        if (currentIndex == -1) {
            nextIndex = forward ? 0 : list.size() - 1;
        } else {
            if (forward) {
                nextIndex = (currentIndex + 1) % list.size();
            } else {
                nextIndex = (currentIndex - 1 + list.size()) % list.size();
            }
        }

        Component target = list.get(nextIndex);
        handler.focus(target, Component.FocusSource.KEYBOARD_CYCLE);
        return true;
    }
}
