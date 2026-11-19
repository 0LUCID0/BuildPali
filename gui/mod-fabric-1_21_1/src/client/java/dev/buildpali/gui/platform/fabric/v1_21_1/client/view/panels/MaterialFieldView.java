package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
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
import java.util.function.Consumer;
import java.util.function.Supplier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;

/**
 * Unified pattern/material selector used across all tools and panels:
 * displays the current pattern as a 100% visual {@link PatternBar} that turns into an inline text editor
 * on click (with a live 4px preview strip underneath), plus a palette button opening {@code BuildPaliBlockPatternModal}.
 *
 * <ul>
 *   <li>{@link #create()} binds to the shared {@link CurrentMaterial} (Brush, Shape, Text, Operations, Selection Pattern).</li>
 *   <li>{@link #createBound(String, String, Supplier, Consumer)} binds the exact same tool UX to any tool-specific slot
 *       (e.g. Replace From/To, Line, Catenary, Gradient, Ore, Palette Replace).</li>
 * </ul>
 */
public final class MaterialFieldView {

    private MaterialFieldView() {}

    /** Global material/pattern field bound to {@link CurrentMaterial}. */
    public static FlowLayout create() {
        return create(Text.translatable("gui.material.label").getString());
    }

    /** Global material/pattern field bound to {@link CurrentMaterial} with a custom label. */
    public static FlowLayout create(String label) {
        return buildField(label, "material", CurrentMaterial::get, CurrentMaterial::set, false);
    }

    /** Custom-bound material/pattern field sharing the exact same PatternBar + inline editor + Pattern Modal UX. */
    public static FlowLayout createBound(String label, String idPrefix,
                                         Supplier<String> getter, Consumer<String> setter) {
        return buildField(label, idPrefix, getter, setter, true);
    }

    private static FlowLayout buildField(String label, String idPrefix,
                                         Supplier<String> getter, Consumer<String> setter, boolean boundModal) {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        box.gap(2);
        if (label != null && !label.isEmpty()) {
            box.child(infoLabel(label));
        }
        FlowLayout slot = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        slot.gap(1);
        showBar(slot, idPrefix, getter, setter, boundModal);
        box.child(slot);
        return box;
    }

    private static String safeRead(Supplier<String> getter) {
        String v = getter != null ? getter.get() : null;
        return (v == null || v.isBlank()) ? "stone" : v;
    }

    /** The bar, and the editor button beside it. */
    private static void showBar(FlowLayout slot, String idPrefix,
                                Supplier<String> getter, Consumer<String> setter, boolean boundModal) {
        slot.clearChildren();
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(2);
        row.verticalAlignment(VerticalAlignment.CENTER);
        var bar = PatternBar.readOnly(() -> safeRead(getter), 16,
                () -> showInput(slot, idPrefix, getter, setter, boundModal));
        bar.horizontalSizing(Sizing.expand());
        bar.id(idPrefix + ".bar");
        row.child(bar);
        row.child(editorButton(getter, setter, boundModal));
        slot.child(row);
    }

    /** The pattern's text in place of the bar, a thin bar of what is typed under it. */
    private static void showInput(FlowLayout slot, String idPrefix,
                                  Supplier<String> getter, Consumer<String> setter, boolean boundModal) {
        slot.clearChildren();
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(2);
        row.verticalAlignment(VerticalAlignment.CENTER);
        String initial = safeRead(getter);
        TextBoxComponent input = Components.textBox(Sizing.expand(), initial);
        size(input, Sizing.expand(), Sizing.fixed(16));
        input.setMaxLength(256);
        Component inputC = (Component) (Object) input;
        inputC.id(idPrefix + ".input");
        String[] typed = { initial };
        input.onChanged().subscribe(v -> typed[0] = v == null ? "" : v);
        boolean[] done = { false };
        inputC.keyPress().subscribe((key, scan, mods) -> {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (commit(typed[0], setter)) {
                    done[0] = true;
                    MinecraftClient.getInstance().execute(() -> showBar(slot, idPrefix, getter, setter, boundModal));
                }
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                done[0] = true;
                MinecraftClient.getInstance().execute(() -> showBar(slot, idPrefix, getter, setter, boundModal));
                return true;
            }
            return false;
        });
        inputC.focusLost().subscribe(() -> {
            if (done[0]) return;
            done[0] = true;
            commit(typed[0], setter);
            MinecraftClient.getInstance().execute(() -> showBar(slot, idPrefix, getter, setter, boundModal));
        });
        row.child(w(input));
        row.child(editorButton(getter, setter, boundModal));
        slot.child(row);
        var preview = PatternBar.readOnly(() -> typed[0].isBlank() ? "stone" : typed[0], 4, () -> { });
        slot.child(preview);
        MinecraftClient.getInstance().execute(() -> {
            var fh = inputC.focusHandler();
            if (fh != null) fh.focus(inputC, Component.FocusSource.MOUSE_CLICK);
        });
    }

    private static Component editorButton(Supplier<String> getter, Consumer<String> setter, boolean boundModal) {
        var btn = Components.button(Text.empty(), b -> {
            if (boundModal) openEditor(safeRead(getter), setter);
            else openEditor();
        });
        size(btn, Sizing.fixed(16), Sizing.fixed(16));
        btn.renderer(GuiIconResources.flatWithIcon(GuiIconResources.icon16("palette"), 0xFF282830, 0xFF3A3A42, 0xFF1A1A1E));
        tooltip(btn, Text.translatable("gui.material.editor_tip"));
        return w(btn);
    }

    /** Puts {@code text} into {@link CurrentMaterial} if valid; says which block isn't. */
    static boolean commit(String text) {
        return commit(text, CurrentMaterial::set);
    }

    /** Puts {@code text} into {@code setter} if every plain block id in it is a block; says which one isn't. */
    static boolean commit(String text, Consumer<String> setter) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return false;
        List<String> unknown = unknownBlocks(t);
        if (!unknown.isEmpty()) {
            EditorState.get().showToast(Text.translatable("gui.material.unknown", String.join(", ", unknown)).getString(), true);
            return false;
        }
        if (setter != null) setter.accept(t);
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
        if (MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr) {
            scr.modals().openPatternModal();
        }
    }

    public static void openEditor(String initialPattern, Consumer<String> onApply) {
        if (MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr) {
            scr.modals().openPatternModal(initialPattern, onApply);
        }
    }
}
