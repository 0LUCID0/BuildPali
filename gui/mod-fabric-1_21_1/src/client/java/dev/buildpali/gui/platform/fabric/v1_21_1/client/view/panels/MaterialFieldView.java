package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * A tool's material in its options: the current pattern as a 100% bar that is also its text box. A click on the bar
 * turns it into the pattern's text ("60%stone,40%andesite"), with a thin bar under it showing what is typed; Enter or
 * clicking elsewhere puts it in use, Esc leaves it as it was. The 🎨 button beside it opens the pattern editor. Every
 * tool shows the same material ({@link CurrentMaterial}).
 */
public final class MaterialFieldView {

    private MaterialFieldView() {}

    public static FlowLayout create() {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        box.gap(2);
        box.child(infoLabel(Text.translatable("gui.material.label").getString()));
        FlowLayout slot = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        slot.gap(1);
        showBar(slot);
        box.child(slot);
        return box;
    }

    /** The bar, and the editor button beside it. */
    private static void showBar(FlowLayout slot) {
        slot.clearChildren();
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(2);
        row.verticalAlignment(VerticalAlignment.CENTER);
        var bar = PatternBar.readOnly(CurrentMaterial::get, 16, () -> showInput(slot));
        bar.horizontalSizing(Sizing.expand());
        bar.id("material.bar");
        row.child(bar);
        row.child(editorButton());
        slot.child(row);
    }

    /** The pattern's text in place of the bar, a thin bar of what is typed under it. */
    private static void showInput(FlowLayout slot) {
        slot.clearChildren();
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(2);
        row.verticalAlignment(VerticalAlignment.CENTER);
        TextBoxComponent input = Components.textBox(Sizing.expand(), CurrentMaterial.get());
        size(input, Sizing.expand(), Sizing.fixed(16));
        input.setMaxLength(256);
        Component inputC = (Component) (Object) input;
        inputC.id("material.input");
        String[] typed = { CurrentMaterial.get() };
        input.onChanged().subscribe(v -> typed[0] = v == null ? "" : v);
        boolean[] done = { false };
        inputC.keyPress().subscribe((key, scan, mods) -> {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (commit(typed[0])) {
                    done[0] = true;
                    MinecraftClient.getInstance().execute(() -> showBar(slot));
                }
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                done[0] = true;
                MinecraftClient.getInstance().execute(() -> showBar(slot));
                return true;
            }
            return false;
        });
        // clicking elsewhere puts it in use too (or leaves it, if it isn't a pattern)
        inputC.focusLost().subscribe(() -> {
            if (done[0]) return;
            done[0] = true;
            commit(typed[0]);
            MinecraftClient.getInstance().execute(() -> showBar(slot));
        });
        row.child(w(input));
        row.child(editorButton());
        slot.child(row);
        var preview = PatternBar.readOnly(() -> typed[0].isBlank() ? "stone" : typed[0], 4, () -> { });
        slot.child(preview);
        MinecraftClient.getInstance().execute(() -> {
            var fh = inputC.focusHandler();
            if (fh != null) fh.focus(inputC, Component.FocusSource.MOUSE_CLICK);
        });
    }

    private static Component editorButton() {
        var btn = Components.button(Text.empty(), b -> openEditor());   // the palette icon is drawn by the renderer
        size(btn, Sizing.fixed(16), Sizing.fixed(16));
        btn.renderer(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.flatWithIcon(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.icon16("palette"), 0xFF282830, 0xFF3A3A42, 0xFF1A1A1E));
        tooltip(btn, Text.translatable("gui.material.editor_tip"));
        return w(btn);
    }

    /** Puts {@code text} in use if every plain block id in it is a block; says which one isn't. */
    static boolean commit(String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return false;
        List<String> unknown = unknownBlocks(t);
        if (!unknown.isEmpty()) {
            EditorState.get().showToast(Text.translatable("gui.material.unknown", String.join(", ", unknown)).getString(), true);
            return false;
        }
        CurrentMaterial.set(t);
        return true;
    }

    /**
     * The plain block ids in a pattern ("60%stone,oak_log[axis=x]") that no block has. Anything else in it - a tag
     * (#...), a mask-like or special pattern (^, $, *) - is left to the server.
     */
    static List<String> unknownBlocks(String pattern) {
        List<String> out = new ArrayList<>();
        for (String raw : pattern.split(",")) {
            String token = raw.trim();
            int pct = token.indexOf('%');
            if (pct >= 0) token = token.substring(pct + 1);
            int state = token.indexOf('[');
            if (state >= 0) token = token.substring(0, state);
            if (token.isEmpty() || !token.matches("[a-z0-9_.\\-]+(:[a-z0-9_./\\-]+)?")) continue;
            Identifier id = Identifier.tryParse(token.contains(":") ? token : "minecraft:" + token);
            if (id == null || !Registries.BLOCK.containsId(id)) out.add(token);
        }
        return out;
    }

    public static void openEditor() {
        if (MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openPatternModal();
    }
}
