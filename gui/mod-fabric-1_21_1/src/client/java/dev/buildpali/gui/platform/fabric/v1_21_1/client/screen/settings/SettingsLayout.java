package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

/** Layout pieces the settings pages share, so they space and align alike. */
public final class SettingsLayout {

    private SettingsLayout() {}

    /** Two settings side by side, each in half the width ({@code right} null: an empty right half, for alignment). */
    public static FlowLayout pair(Component left, Component right, VerticalAlignment align) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(12);
        row.verticalAlignment(align);
        row.child(half(left));
        row.child(half(right));
        return row;
    }

    private static FlowLayout half(Component c) {
        FlowLayout col = Containers.verticalFlow(Sizing.expand(50), Sizing.content());
        if (c != null) col.child(c);
        return col;
    }

    /** A label and the controls it names, kept close (2 px) so a page's 6 px gaps fall between groups. */
    public static FlowLayout group() {
        FlowLayout g = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        g.gap(2);
        return g;
    }

    /** An action and the key that does it: the name on the left, the key in a small box on the right. */
    public static FlowLayout keyRow(Text action, Text key) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.verticalAlignment(VerticalAlignment.CENTER);
        var name = Components.label(action);
        name.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        name.horizontalSizing(Sizing.expand());
        row.child(name);
        FlowLayout box = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(16));
        box.surface(EditorStyle.modalInsetSurface());
        box.padding(Insets.of(0, 0, 6, 6));
        box.verticalAlignment(VerticalAlignment.CENTER);
        var keyLbl = Components.label(key);
        keyLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        box.child(keyLbl);
        row.child(box);
        return row;
    }
}
