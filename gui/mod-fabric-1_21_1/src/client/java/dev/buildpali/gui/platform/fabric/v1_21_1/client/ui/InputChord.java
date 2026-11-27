package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * A key and mouse chord drawn as icons: Ctrl, Alt and Shift as keycaps, the mouse buttons and wheel as their icons,
 * joined by "+" ([Ctrl] + middle button), where the guide and the settings wrote "Ctrl + middle drag" in words.
 */
public final class InputChord {

    private InputChord() {}

    /** A keycap: the key's name in a small framed box, the height of an icon. */
    public static final class KeyCap extends BaseComponent {
        final String label;

        public KeyCap(String label) {
            this.label = label;
            sizing(Sizing.fixed(width(label)), Sizing.fixed(GuiIconResources.SIZE));
        }

        public static int width(String label) {
            return MinecraftClient.getInstance().textRenderer.getWidth(label) + 6;
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            int top = y + 2, bottom = y + GuiIconResources.SIZE - 2;
            int border = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            ctx.fill(x, top, x + width, bottom, border);
            ctx.fill(x + 1, top + 1, x + width - 1, bottom - 1, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            // a key's lower edge, thicker, so it reads as a key
            ctx.fill(x + 1, bottom - 2, x + width - 1, bottom - 1, EditorStyle.blend(border, EditorStyle.get(EditorStyle.Token.SECTION_BG), 0.5f));
            var font = MinecraftClient.getInstance().textRenderer;
            ctx.drawText(font, label, x + 3, top + (bottom - top - 8) / 2 + 1, EditorStyle.get(EditorStyle.Token.TEXT), false);
        }
    }

    /** A 16 px icon, tinted. */
    public static final class Icon extends BaseComponent {
        final Identifier id;
        final int argb;

        public Icon(String name, int argb) {
            this.id = GuiIconResources.icon16(name);
            this.argb = argb;
            sizing(Sizing.fixed(GuiIconResources.SIZE), Sizing.fixed(GuiIconResources.SIZE));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            GuiIconResources.draw(ctx, id, x, y, argb);
        }
    }

    /** The keycap names: "ctrl", "alt", "shift". */
    public static String keyName(String mod) {
        return switch (mod) {
            case "ctrl" -> "Ctrl";
            case "alt" -> "Alt";
            case "shift" -> "Shift";
            default -> mod;
        };
    }

    /**
     * {@code mods} as keycaps then the mouse icon ({@code mouseIcon}: mouse_left, mouse_right, mouse_middle,
     * mouse_wheel), joined by "+"; {@code note} (may be null) after it in muted text.
     */
    public static FlowLayout row(String[] mods, String mouseIcon, String note) {
        FlowLayout row = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.gap(2);
        int muted = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        for (String m : mods) {
            if (m == null || m.isEmpty()) continue;
            row.child(new KeyCap(keyName(m)));
            row.child(Components.label(Text.literal("+")).color(Color.ofArgb(muted)));
        }
        row.child(new Icon(mouseIcon, EditorStyle.get(EditorStyle.Token.TEXT)));
        if (note != null && !note.isEmpty()) row.child(Components.label(Text.literal(note)).color(Color.ofArgb(muted)));
        return row;
    }
}
