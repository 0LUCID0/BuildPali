package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BlockAutocomplete;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.ws;

/**
 * 블록 ID 자동완성 필드.
 *
 * <p>입력하면 {@link BlockAutocomplete} 제안이 드롭다운으로 표시됨.
 * Axiom의 블록 검색 필드와 동일한 UX.</p>
 *
 * <h3>사용법</h3>
 * <pre>{@code
 * FlowLayout blockInput = OwoBlockField.create("stone", value -> fillBlock = value);
 * content.child(blockInput);
 * }</pre>
 */
public final class OwoBlockField {

    private static final int C_INPUT_BG   = 0xFF1A1A1A;
    private static final int C_INPUT_BD   = 0xFF3A3A3A;
    private static final int C_VALID      = 0xFF4CAF50;
    private static final int C_INVALID    = 0xFFFF5555;
    private static final int C_SUGGEST_BG = 0xFF222222;
    private static final int C_SUGGEST_HV = 0xFF2A4A6A;
    private static final int C_TEXT_MUTED = 0xFF888888;

    private OwoBlockField() {}

    /**
     * 자동완성이 있는 블록 입력 필드를 생성한다.
     *
     * @param initialValue 초기 블록 ID
     * @param onChange     값 변경 콜백
     * @return 배치 가능한 FlowLayout 컴포넌트
     */
    public static FlowLayout create(String initialValue, Consumer<String> onChange) {
        return create(initialValue, onChange, 260); // 기본 너비
    }

    /**
     * @param panelWidth 패널 너비 (버튼/제안 너비 계산용)
     */
    public static FlowLayout create(String initialValue, Consumer<String> onChange,
                                    int panelWidth) {
        FlowLayout container = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        container.gap(2).padding(Insets.of(0, 0, 4, 0));

        // ── 입력 행 ──────────────────────────────────
        FlowLayout inputRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        inputRow.gap(3);

        TextBoxComponent textBox = Components.textBox(Sizing.fill(), initialValue);

        // 제안 전용 서브 컨테이너 (안전한 clearChildren() 사용)
        FlowLayout suggestionsBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        suggestionsBox.gap(2);

        // 유효성 표시 레이블
        final String[] currentValue = {initialValue};

        textBox.onChanged().subscribe(v -> {
            currentValue[0] = v;
            onChange.accept(v);
            // 제안 드롭다운 업데이트
            rebuildSuggestions(suggestionsBox, textBox, v, onChange, currentValue);
        });

        inputRow.child(w(textBox));

        // 유효성 검사 아이콘 버튼 (클릭하면 자동완성 첫 번째 선택)
        inputRow.child(ws(
            Components.button(Text.translatable("gui.button.confirm"), b -> {
                String[] sug = BlockAutocomplete.suggest(currentValue[0]);
                if (sug.length > 0) {
                    textBox.setText(sug[0]);
                    currentValue[0] = sug[0];
                    onChange.accept(sug[0]);
                }
            }), Sizing.fixed(20), Sizing.fixed(18)
        ));

        container.child(inputRow);
        container.child(suggestionsBox);

        // 자동완성 제안 초기 빌드
        rebuildSuggestions(suggestionsBox, textBox, initialValue, onChange, currentValue);

        return container;
    }

    private static void rebuildSuggestions(FlowLayout suggestionsBox, TextBoxComponent textBox,
                                            String query, Consumer<String> onChange,
                                            String[] currentValue) {
        if (suggestionsBox == null) return;
        suggestionsBox.clearChildren();

        if (query == null || query.isBlank()) return;

        String[] suggestions = BlockAutocomplete.suggest(query);
        if (suggestions.length == 0) return;

        // 최대 4개 제안
        int maxSug = Math.min(4, suggestions.length);
        for (int i = 0; i < maxSug; i++) {
            final String sug = suggestions[i];
            // 입력과 정확히 같으면 생략
            if (sug.equalsIgnoreCase(query)) continue;

            String shortId = sug.replace("minecraft:", "");
            FlowLayout sugRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
            sugRow.padding(Insets.of(0, 2, 0, 2));

            sugRow.child(ws(
                Components.button(Text.literal("§8↳ §7" + shortId), b -> {
                    textBox.setText(sug);
                    currentValue[0] = sug;
                    onChange.accept(sug);
                }), Sizing.fill(100), Sizing.fixed(14)
            ));
            suggestionsBox.child(sugRow);
        }
    }
}


