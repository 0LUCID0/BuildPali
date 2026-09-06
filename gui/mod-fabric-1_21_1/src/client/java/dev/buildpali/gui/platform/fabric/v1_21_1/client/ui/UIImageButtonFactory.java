package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Shared themed image-button factory for owo screens.
 */
public final class UIImageButtonFactory {

    private UIImageButtonFactory() {}

    public static Component create(Identifier icon, int sizePx, String tipText, Consumer<ButtonComponent> onPress) {
        ButtonComponent btn = Components.button(Text.empty(), onPress::accept);
        size(btn, Sizing.fixed(sizePx), Sizing.fixed(sizePx));
        btn.textShadow(false);
        btn.renderer(GuiIconResources.themedFlatWithIcon(icon));
        tooltip(btn, Text.literal(tipText));
        return w(btn);
    }
}
