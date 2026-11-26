package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Real-time category keyword search and matching engine for Settings Modal.
 */
public final class SettingsCategorySearchEngine {

    public static final String[][] CATEGORY_KEYWORDS = {
            {"keymap", "hotkey", "blender", "worldedit", "vscode", "binding", "onboarding", "keys", "shortcut",
             "단축키", "키바인딩", "키맵", "핫키", "프리셋", "충돌", "블렌더", "월드에딧"},
            {"ui", "theme", "scale", "color", "hex", "dark", "light", "selection", "ghost", "opacity", "glass", "style", "hologram",
             "테마", "색상", "투명도", "유리", "배율", "크기", "다크", "라이트", "스타일", "홀로그램", "윤곽선"},
            {"camera", "speed", "freecam", "flight", "ctrl", "shift", "sprint",
             "카메라", "프리캠", "비행", "속도", "가속", "배율", "이동"},
            {"building", "snap", "brush", "gizmo", "overlap", "ghost", "wand", "history", "undo", "clipboard",
             "ray", "raytrace", "fluid", "water", "lava", "tick", "budget", "persistence", "disk", "memory", "mapping", "fallback", "volume",
             "건축", "빌딩", "스냅", "그리드", "기즈모", "고스트", "완드", "광선", "거리", "유체", "물", "용암",
             "틱", "예산", "성능", "히스토리", "언두", "실행취소", "스냅샷", "영속성", "메모리", "디스크", "매핑", "클립보드", "볼륨", "체적"},
            {"ai", "agent", "llm", "ollama", "qwen", "claude", "gemini", "gpt", "api", "key", "url", "prompt", "temperature", "token",
             "인공지능", "에이전트", "코파일럿", "모델", "프롬프트", "온도", "토큰", "올라마", "제미나이", "클로드"},
            {"bridge", "websocket", "external", "editor", "connect", "port",
             "브릿지", "웹소켓", "외부", "연결", "포트", "서버"},
            {"module", "version", "buildpali", "license", "info", "about", "sync", "runtime", "fabric",
             "모듈", "버전", "정보", "라이선스", "동기화", "호환성", "런타임"}
    };

    private SettingsCategorySearchEngine() {}

    public static void applyCatHighlight(ButtonComponent btn, int catIndex, int selectedCategory) {
        boolean active = selectedCategory == catIndex;
        btn.setMessage(EditorStyle.styledButtonText(btn.getMessage(), active));
        btn.renderer(EditorStyle.chip(active));
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
    }

    public static boolean categoryMatches(int catIndex, String query, List<ButtonComponent> catButtons) {
        if (catIndex < 0 || catIndex >= CATEGORY_KEYWORDS.length) return false;
        if (query == null || query.isBlank()) return true;
        if (catButtons != null && catIndex < catButtons.size()) {
            String title = catButtons.get(catIndex).getMessage().getString().toLowerCase(Locale.ROOT);
            if (title.contains(query) || (title.length() >= 3 && query.contains(title))) return true;
        }
        for (String kw : CATEGORY_KEYWORDS[catIndex]) {
            if (kw.contains(query) || (kw.length() >= 3 && query.contains(kw))) return true;
        }
        return false;
    }

    public static boolean filterCategories(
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
            return true;
        }

        int firstMatch = -1;
        for (int i = 0; i < catButtons.size(); i++) {
            boolean matches = categoryMatches(i, searchFilter, catButtons);
            ButtonComponent btn = catButtons.get(i);
            if (matches) {
                if (firstMatch == -1) firstMatch = i;
                boolean sel = selectedCategory == i;
                if (sel) {
                    btn.setMessage(EditorStyle.styledButtonText(btn.getMessage(), true));
                    btn.renderer(EditorStyle.chip(true));
                } else {
                    int tintIdle = EditorStyle.tone(Token.BUTTON, Token.ACCENT, 0.22f);
                    int tintHover = EditorStyle.tone(Token.BUTTON_HOVERED, Token.ACCENT, 0.28f);
                    btn.setMessage(EditorStyle.styledTextOn(btn.getMessage(), tintIdle));
                    btn.renderer((ctx, b, d) -> EditorStyle.drawSemanticButtonChrome(
                            ctx, b, tintIdle, tintHover, EditorStyle.get(Token.ACCENT)));
                }
            } else {
                btn.setMessage(Text.literal(btn.getMessage().getString())
                        .styled(s -> s.withColor(EditorStyle.get(Token.TEXT_MUTED))));
                btn.renderer((ctx, b, d) -> EditorStyle.drawSemanticButtonChrome(
                        ctx, b, EditorStyle.get(Token.BUTTON_DISABLED), EditorStyle.get(Token.BUTTON), EditorStyle.get(Token.SEPARATOR)));
            }
            btn.textShadow(false);
            UIButtonStyler.markCustomRenderer(btn);
        }

        if (firstMatch != -1 && !categoryMatches(selectedCategory, searchFilter, catButtons)) {
            onCategorySelect.accept(firstMatch);
        }
        return firstMatch != -1;
    }
}
