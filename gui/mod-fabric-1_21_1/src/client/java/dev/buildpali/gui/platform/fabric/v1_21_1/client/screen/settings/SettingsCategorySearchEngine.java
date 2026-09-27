package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import io.wispforest.owo.ui.component.ButtonComponent;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Real-time category keyword search and matching engine for Settings Modal.
 */
public final class SettingsCategorySearchEngine {

    public static final String[][] CATEGORY_KEYWORDS = {
            {"keymap", "hotkey", "blender", "worldedit", "vscode", "binding", "onboarding", "keys"},
            {"ui", "theme", "scale", "color", "hex", "dark", "light", "selection", "ghost"},
            {"camera", "speed", "freecam", "flight", "ctrl"},
            {"building", "snap", "brush", "gizmo", "overlap", "ghost", "wand", "history", "undo", "clipboard"},
            {"ai", "agent", "llm", "ollama", "qwen", "claude", "gemini", "gpt", "api", "key", "url", "prompt"},
            {"bridge", "websocket", "external", "editor"},
            {"module", "version", "buildpali", "license", "info", "about"}
    };

    private SettingsCategorySearchEngine() {}

    public static void applyCatHighlight(ButtonComponent btn, int catIndex, int selectedCategory) {
        boolean active = selectedCategory == catIndex;
        btn.renderer(ButtonComponent.Renderer.flat(
                active ? 0xFF3A3A3C : 0xFF1E1E20,
                0xFF2A2A2D,
                0xFF141416
        ));
    }

    public static boolean categoryMatches(int catIndex, String query, List<ButtonComponent> catButtons) {
        if (catIndex < 0 || catIndex >= CATEGORY_KEYWORDS.length) return false;
        if (catIndex < catButtons.size()) {
            String title = catButtons.get(catIndex).getMessage().getString().toLowerCase(Locale.ROOT);
            if (title.contains(query) || query.contains(title)) return true;
        }
        for (String kw : CATEGORY_KEYWORDS[catIndex]) {
            if (kw.contains(query) || query.contains(kw)) return true;
        }
        return false;
    }

    public static void filterCategories(
            String query,
            List<ButtonComponent> catButtons,
            int selectedCategory,
            Consumer<Integer> onCategorySelect
    ) {
        String searchFilter = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        AccordionSection.setExpandAllSearching(!searchFilter.isEmpty());

        if (searchFilter.isEmpty()) {
            for (int i = 0; i < catButtons.size(); i++) {
                applyCatHighlight(catButtons.get(i), i, selectedCategory);
            }
            return;
        }

        int firstMatch = -1;
        for (int i = 0; i < catButtons.size(); i++) {
            boolean matches = categoryMatches(i, searchFilter, catButtons);
            ButtonComponent btn = catButtons.get(i);
            if (matches) {
                if (firstMatch == -1) firstMatch = i;
                btn.renderer(ButtonComponent.Renderer.flat(
                        selectedCategory == i ? 0xFF357ABD : 0xFF25384D,
                        0xFF4A9EFF,
                        0xFF1E2836
                ));
            } else {
                btn.renderer(ButtonComponent.Renderer.flat(
                        0xFF18181A,
                        0xFF222224,
                        0xFF101012
                ));
            }
        }

        if (firstMatch != -1 && !categoryMatches(selectedCategory, searchFilter, catButtons)) {
            onCategorySelect.accept(firstMatch);
        }
    }
}
