package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import net.minecraft.client.MinecraftClient;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * IDE/Blender 스타일 아코디언 접이식 접힘/펼침 섹션 컴포넌트
 */
public final class AccordionSection {

    private static final List<AccordionSection> ACTIVE_SECTIONS = new ArrayList<>();

    private boolean expanded;
    private final boolean defaultExpanded;
    private final String title;
    private final FlowLayout container;
    private final FlowLayout body;
    private ButtonComponent headerBtn;

    public AccordionSection(String title, boolean initialExpanded) {
        this.title = title;
        // as the user last left it (kept in the settings file), else its default
        Boolean saved = savedOpen().get(title);
        this.expanded = saved != null ? saved : initialExpanded;
        this.defaultExpanded = this.expanded;
        ACTIVE_SECTIONS.add(this);

        container = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        container.surface(EditorStyle.modalSectionSurface());
        container.padding(Insets.of(4));
        container.gap(4);

        // 1. 헤더 (아코디언 토글 버튼)
        FlowLayout headerRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        headerRow.verticalAlignment(VerticalAlignment.CENTER);

        headerBtn = Components.button(EditorStyle.styledButtonText(Text.literal(getHeaderText()), false), b -> toggle());
        size(headerBtn, Sizing.fill(100), Sizing.fixed(20));
        headerBtn.renderer(EditorStyle.button());
        headerBtn.textShadow(false);
        UIButtonStyler.markCustomRenderer(headerBtn);
        headerRow.child(w(headerBtn));

        container.child(headerRow);

        // 2. 바디
        body = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        body.padding(Insets.of(4, 2, 4, 2));
        body.gap(6);

        if (!expanded) {
            body.sizing(Sizing.fill(100), Sizing.fixed(0));
        }

        container.child(body);
    }

    private String getHeaderText() {
        return (expanded ? "▼ " : "▶ ") + title;
    }

    public void toggle() {
        setExpanded(!expanded);
        // only a click is remembered (search opening every section is not)
        savedOpen().put(title, expanded);
        dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.autoSaveSettings();
        MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    public void setExpanded(boolean expand) {
        if (this.expanded == expand) return;
        this.expanded = expand;
        if (headerBtn != null) {
            headerBtn.setMessage(EditorStyle.styledButtonText(Text.literal(getHeaderText()), false));
        }
        if (body != null) {
            body.sizing(Sizing.fill(100), expanded ? Sizing.content() : Sizing.fixed(0));
        }
    }

    private static java.util.Map<String, Boolean> savedOpen() {
        var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
        if (st.settingsSectionsOpen == null) st.settingsSectionsOpen = new java.util.HashMap<>();
        return st.settingsSectionsOpen;
    }

    public boolean isExpanded() {
        return expanded;
    }

    public String getTitle() {
        return title;
    }

    public static void setExpandAllSearching(boolean searching) {
        for (AccordionSection sec : ACTIVE_SECTIONS) {
            sec.setExpanded(searching || sec.defaultExpanded);
        }
    }

    /** Which of the shown sections are open, by title (kept when the settings are laid out again). */
    public static Map<String, Boolean> expandedByTitle() {
        Map<String, Boolean> out = new HashMap<>();
        for (AccordionSection sec : ACTIVE_SECTIONS) out.put(sec.title, sec.expanded);
        return out;
    }

    /** Opens or closes the shown sections as {@code open} says (titles it doesn't name stay as they are). */
    public static void restoreExpanded(Map<String, Boolean> open) {
        if (open == null) return;
        for (AccordionSection sec : ACTIVE_SECTIONS) {
            Boolean was = open.get(sec.title);
            if (was != null) sec.setExpanded(was);
        }
    }

    public static void clearActiveSections() {
        ACTIVE_SECTIONS.clear();
    }

    public FlowLayout getBody() {
        return body;
    }

    public FlowLayout getContainer() {
        return container;
    }
}
