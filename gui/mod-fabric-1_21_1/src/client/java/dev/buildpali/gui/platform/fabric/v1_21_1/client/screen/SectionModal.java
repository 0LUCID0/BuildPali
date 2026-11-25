package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolPanelView;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import net.minecraft.client.MinecraftClient;

/**
 * One section of the work on the selection (replace, fill, mask...) in a small window, opened from the command
 * palette: the section's own controls, built fresh, and a close button. Esc or the backdrop closes it.
 */
public final class SectionModal {

    private final BuildPaliOwoMainScreen screen;
    private final String title;
    private final Runnable onClose;
    private FlowLayout overlay;
    private FlowLayout body;

    public SectionModal(BuildPaliOwoMainScreen screen, String title, Runnable onClose) {
        this.screen = screen;
        this.title = title;
        this.onClose = onClose;
    }

    /** The components of section {@code title}, from a fresh build of the whole work (or active tool options), or empty. */
    static List<Component> section(BuildPaliOwoMainScreen screen, String title, Runnable onRebuild) {
        FlowLayout built = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        if (Text.translatable("gui.panel.tool_options_header").getString().equals(title)) {
            LeftToolPanelView.buildActiveToolOptions(built, screen, onRebuild);
            List<Component> out = new ArrayList<>(built.children());
            built.clearChildren();
            return out;
        }
        LeftToolPanelView.buildWork(built, screen, onRebuild);
        List<Component> kids = new ArrayList<>(built.children());
        built.clearChildren();
        List<Component> out = new ArrayList<>();
        boolean in = false;
        for (Component c : kids) {
            if (c instanceof FlowLayout header && BPViewBuilder.SECTION_ID.equals(header.id()) && !header.children().isEmpty()
                    && header.children().get(0) instanceof LabelComponent label) {
                in = label.text().getString().equals(title);
                continue;
            }
            if (in) out.add(c);
        }
        return out;
    }

    public FlowLayout buildModal() {
        overlay = ModalChrome.backdrop(this::close);
        FlowLayout card = ModalChrome.styleCard(AdaptiveContainer.autoCard(0.4, 0.7, 240, 360, 160, 420));
        ModalChrome.bindEscape(card, this::close);
        card.child(ModalChrome.headerBlock(Text.literal(title), null, "section.close", this::close));
        body = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        body.gap(3);
        body.id("section.body");
        fill();
        ScrollContainer<FlowLayout> scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), body);
        scroll.scrollbarThiccness(3);
        card.child(scroll);
        overlay.child(card);
        return overlay;
    }

    /** The section's controls, built again (a control that changes what it shows asks for this). */
    private void fill() {
        body.clearChildren();
        List<Component> kids = section(screen, title, () -> MinecraftClient.getInstance().execute(this::fill));
        if (kids.isEmpty()) body.child(w(Components.label(Text.translatable("gui.palette.section_gone", title))));
        for (Component c : kids) body.child(c);
        UIButtonStyler.apply(body);
    }

    public void close() {
        if (overlay != null && overlay.parent() != null) overlay.parent().removeChild(overlay);
        if (onClose != null) onClose.run();
    }
}
