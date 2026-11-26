package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.IntSupplier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Row, section header, and filter chip builders for {@link BuildPaliCommandPaletteModal}.
 */
final class CommandPaletteRowHelper {

    record PaletteRow(FlowLayout root, LabelComponent name, LabelComponent desc) {}

    private CommandPaletteRowHelper() {}

    static Component groupLabel(String text) {
        LabelComponent l = Components.label(Text.literal(text));
        l.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(3, 1, 2, 0));
        row.child(w(l));
        return row;
    }

    static PaletteRow buildRow(int index, IntSupplier selectedIndex, int rowWidth, Identifier icon,
                               String label, String right, Runnable onSelect) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.gap(5);
        row.padding(Insets.of(0, 4, 0, 4));
        if (icon != null) {
            FlowLayout ic = Containers.horizontalFlow(Sizing.fixed(12), Sizing.fixed(12));
            ic.surface((ctx, c) -> {
                int tint = index == selectedIndex.getAsInt()
                        ? EditorStyle.contrastTextOn(EditorStyle.get(Token.CHIP_ARMED))
                        : EditorStyle.get(Token.TEXT);
                ctx.getMatrices().push();
                ctx.getMatrices().translate(c.x(), c.y(), 0);
                ctx.getMatrices().scale(0.75f, 0.75f, 1f);
                GuiIconResources.draw(ctx, icon, 0, 0, tint);
                ctx.getMatrices().pop();
            });
            row.child(ic);
        }
        var font = MinecraftClient.getInstance().textRenderer;
        int room = rowWidth - 8 - (icon != null ? 17 : 0);
        String nameText = font.trimToWidth(label, room);
        int left = room - font.getWidth(nameText) - 10;
        LabelComponent name = Components.label(Text.literal(nameText));
        name.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        name.shadow(false);
        row.child(w(name));
        row.child(Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
        LabelComponent desc = null;
        if (right != null && !right.isEmpty() && left > 24) {
            String r = font.trimToWidth(right, left);
            if (r.length() < right.length()) r = font.trimToWidth(right, left - font.getWidth("…")) + "…";
            desc = Components.label(Text.literal(r));
            desc.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            desc.shadow(false);
            row.child(w(desc));
        }
        row.mouseEnter().subscribe(() -> {
            if (index != selectedIndex.getAsInt()) {
                row.surface(EditorStyle.surface(Token.BUTTON_HOVERED));
            }
        });
        row.mouseLeave().subscribe(() -> {
            if (index != selectedIndex.getAsInt()) {
                row.surface(Surface.BLANK);
            }
        });
        row.mouseDown().subscribe((x, y, b) -> {
            if (b != 0) return false;
            onSelect.run();
            return true;
        });
        return new PaletteRow(row, name, desc);
    }

    static void highlightRows(List<PaletteRow> rows, int selected) {
        int armedFg = EditorStyle.contrastTextOn(EditorStyle.get(Token.CHIP_ARMED));
        int normalFg = EditorStyle.get(Token.TEXT);
        int mutedFg = EditorStyle.get(Token.TEXT_MUTED);
        for (int i = 0; i < rows.size(); i++) {
            boolean sel = i == selected;
            PaletteRow pr = rows.get(i);
            pr.root().surface(sel ? EditorStyle.surface(Token.CHIP_ARMED) : Surface.BLANK);
            pr.name().color(Color.ofArgb(sel ? armedFg : normalFg));
            if (pr.desc() != null) {
                pr.desc().color(Color.ofArgb(sel ? armedFg : mutedFg));
            }
        }
    }

    static Component chip(String label, boolean on, Runnable onClick) {
        var b = Components.button(EditorStyle.styledButtonText(Text.literal(label), on), btn -> onClick.run());
        size(b, Sizing.content(), Sizing.fixed(14));
        b.renderer(EditorStyle.chip(on));
        b.textShadow(false);
        UIButtonStyler.markCustomRenderer(b);
        return w(b);
    }
}
