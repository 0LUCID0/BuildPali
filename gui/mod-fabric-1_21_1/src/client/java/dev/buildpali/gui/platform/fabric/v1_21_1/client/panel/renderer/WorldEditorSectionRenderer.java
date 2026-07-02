package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * 월드 에디터 도킹 패널의 개별 섹션 렌더러 계약.
 *
 * <p>SRP: 각 구현체는 정확히 하나의 섹션(SHAPE, TERRAIN 등)에 대한
 * 렌더링과 클릭 처리만 담당한다.</p>
 *
 * <p>DIP: 상위 계층({@code WorldEditorPanelRenderer} 파사드)은
 * 구체 클래스가 아닌 이 인터페이스에 의존한다.</p>
 *
 * <p>OCP: 새로운 섹션 추가는 구현체 클래스를 추가하고 {@code SectionRendererRegistry}에
 * 등록하는 것만으로 완료된다. 기존 코드는 변경하지 않는다.</p>
 */
public interface WorldEditorSectionRenderer {

    /** 섹션 UI 렌더링. */
    void render(DrawContext ctx, TextRenderer tr,
                int px, int py, int pw, int ph,
                int mouseX, int mouseY,
                WorldEditorPanelState state);

    /**
     * 섹션 내 클릭 처리.
     * @return 클릭이 소비되었으면 true
     */
    boolean handleClick(double mx, double my,
                        int px, int py, int pw,
                        WorldEditorPanelState state);
}

