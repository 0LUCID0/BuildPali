package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

/**
 * 향상된 기능 패널 관리 클래스
 *
 * 책임:
 * - 10가지 향상된 기능 패널 상태 관리
 * - 패널 토글
 * - 패널 인터랙션 처리
 */
public class EnhancedFeaturePanelManager {

    private boolean[] panelOpen = new boolean[10];

    /**
     * 패널 토글
     */
    public void togglePanel(int panelIndex) {
        if (panelIndex >= 0 && panelIndex < 10) {
            panelOpen[panelIndex] = !panelOpen[panelIndex];
            System.out.println("[BuildPali] Panel " + panelIndex + ": " +
                (panelOpen[panelIndex] ? "OPEN" : "CLOSED"));
        }
    }

    /**
     * 패널이 열려있는지 확인
     */
    public boolean isPanelOpen(int panelIndex) {
        return panelIndex >= 0 && panelIndex < 10 && panelOpen[panelIndex];
    }

    /**
     * 패널 인터랙션 처리
     */
    public boolean handleInteractions(double mouseX, double mouseY,
                                     int startX, int startY, int panelWidth) {
        // 닫기 버튼 처리
        if (handleCloseButtons(mouseX, mouseY, startX, startY, panelWidth)) {
            return true;
        }

        // 개별 패널 인터랙션 처리
        for (int i = 0; i < 10; i++) {
            if (panelOpen[i]) {
                // TODO: 각 패널의 인터랙션 처리
                // 현재는 닫기 버튼만 처리
            }
        }

        return false;
    }

    /**
     * 닫기 버튼 처리
     */
    private boolean handleCloseButtons(double mouseX, double mouseY,
                                      int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;

        if (mouseX >= closeX && mouseX < closeX + 20 &&
            mouseY >= closeY && mouseY < closeY + 20) {

            // 열린 패널 찾아서 닫기
            for (int i = 0; i < 10; i++) {
                if (panelOpen[i]) {
                    panelOpen[i] = false;
                    return true;
                }
            }
        }

        return false;
    }
}

