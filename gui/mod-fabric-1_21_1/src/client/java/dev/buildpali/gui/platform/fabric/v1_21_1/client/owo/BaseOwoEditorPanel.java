package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.jetbrains.annotations.NotNull;

/**
 * owo-lib 기반 에디터 패널의 추상 기반 클래스.
 */
public abstract class BaseOwoEditorPanel extends BaseOwoScreen<FlowLayout> {

    protected static final int PANEL_WIDTH = 260;
    protected static final int COL_BG      = 0xFF1A1A1A;
    protected static final int COL_SURFACE = 0xFF242424;
    protected static final int COL_SECTION = 0xFF2C2C2C;
    protected static final int COL_ACCENT  = 0xFF4A9EFF;
    protected static final int COL_TEXT    = 0xFFEEEEEE;
    protected static final int COL_MUTED   = 0xFF888888;
    protected static final int COL_BORDER  = 0xFF3A3A3A;

    private final Screen parentScreen;
    private Runnable embeddedRefresh = null;

    protected BaseOwoEditorPanel(Text panelTitle, Screen parentScreen) {
        super(panelTitle);
        this.parentScreen = parentScreen;
    }

    @Override
    protected @NotNull OwoUIAdapter<FlowLayout> createAdapter() {
        return OwoUIAdapter.create(this, Containers::verticalFlow);
    }

    @Override
    protected void build(FlowLayout root) {
        root.padding(Insets.of(0));
        root.gap(0);

        FlowLayout titleBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(26));
        titleBar.surface(Surface.flat(COL_SURFACE)).padding(Insets.of(5, 8, 5, 8));
        titleBar.child(Components.label(super.getTitle()).color(Color.ofArgb(COL_ACCENT)));
        // spacer
        titleBar.child(Components.label(Text.empty()).sizing(Sizing.fill(), Sizing.content()));
        // close button - use explicit cast since ButtonComponent doesn't compile-time implement Component
        ButtonComponent closeBtn = Components.button(Text.translatable("gui.button.close"), btn -> close());
        ((io.wispforest.owo.ui.core.Component)(Object) closeBtn).sizing(Sizing.fixed(18), Sizing.fixed(16));
        titleBar.child((io.wispforest.owo.ui.core.Component)(Object) closeBtn);

        root.child(titleBar);
        root.child(separator());

        FlowLayout contentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        contentArea.padding(Insets.of(8));
        contentArea.gap(4);
        buildContent(contentArea);
        root.child(contentArea);
    }

    protected abstract void buildContent(FlowLayout content);

    @Override public void close() { if (this.client != null) this.client.setScreen(parentScreen); }
    @Override public boolean shouldPause() { return false; }

    public void buildContentEmbedded(FlowLayout container, Runnable refreshCallback) {
        this.embeddedRefresh = refreshCallback;
        if (this.client == null) this.client = net.minecraft.client.MinecraftClient.getInstance();
        buildContent(container);
    }

    protected void refreshOrReopen(net.minecraft.client.gui.screen.Screen screen) {
        if (embeddedRefresh != null) embeddedRefresh.run();
        else if (this.client != null) this.client.setScreen(screen);
    }

    // ── Shared helpers ──────────────────────────────────────────────────

    protected FlowLayout sectionHeader(String label) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.surface(Surface.flat(COL_SECTION)).padding(Insets.of(3, 6, 3, 6));
        row.child(Components.label(Text.literal(label)).color(Color.ofArgb(COL_ACCENT)));
        return row;
    }

    protected FlowLayout separator() {
        FlowLayout line = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        line.surface(Surface.flat(COL_BORDER));
        return line;
    }

    protected FlowLayout fullWidthBtn(String label, java.util.function.Consumer<ButtonComponent> onPress) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.padding(Insets.of(0, 0, 2, 0));
        row.child(w(sizedBtn(Components.button(Text.literal(label), onPress::accept), Sizing.fill(100), Sizing.fixed(20))));
        return row;
    }

    protected FlowLayout halfBtnRow(
            String lbl1, java.util.function.Consumer<ButtonComponent> p1,
            String lbl2, java.util.function.Consumer<ButtonComponent> p2) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4); row.padding(Insets.of(0, 0, 2, 0));
        int half = (PANEL_WIDTH - 20) / 2;
        row.child(w(sizedBtn(Components.button(Text.literal(lbl1), p1::accept), Sizing.fixed(half), Sizing.fixed(20))));
        row.child(w(sizedBtn(Components.button(Text.literal(lbl2), p2::accept), Sizing.fixed(half), Sizing.fixed(20))));
        return row;
    }

    protected FlowLayout infoLabel(String text) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(1, 0, 3, 2));
        row.child(Components.label(Text.literal(text)).color(Color.ofArgb(COL_MUTED)));
        return row;
    }

    protected FlowLayout labelBtnRow(String labelText, String btnText,
            java.util.function.Consumer<ButtonComponent> onPress) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4); row.padding(Insets.of(0, 0, 2, 0));
        row.child(Components.label(Text.literal(labelText)).color(Color.ofArgb(COL_MUTED)).sizing(Sizing.fill(), Sizing.content()));
        row.child(w(sizedBtn(Components.button(Text.literal(btnText), onPress::accept), Sizing.fixed(70), Sizing.fixed(18))));
        return row;
    }

    // ── owo mixin bridge helpers ─────────────────────────────────────────

    /**
     * Cast any widget to owo Component (safe: mixin injects at runtime).
     * Use for TextBoxComponent, SliderComponent etc. that don't compile-time extend Component.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    protected static io.wispforest.owo.ui.core.Component w(Object widget) {
        return (io.wispforest.owo.ui.core.Component)(Object) widget;
    }

    /**
     * Apply sizing to widget and return as Component.
     * Use for ButtonComponent etc. that don't have sizing() at compile time.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    protected static io.wispforest.owo.ui.core.Component ws(Object widget, Sizing h, Sizing v) {
        io.wispforest.owo.ui.core.Component c = (io.wispforest.owo.ui.core.Component)(Object) widget;
        c.sizing(h, v);
        return c;
    }

    /**
     * Apply sizing to ButtonComponent and return the ButtonComponent.
     * Different from ws() which returns Component — use when the button type is needed.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    protected static ButtonComponent sizedBtn(ButtonComponent btn, Sizing h, Sizing v) {
        ((io.wispforest.owo.ui.core.Component)(Object) btn).sizing(h, v);
        return btn;
    }
}
