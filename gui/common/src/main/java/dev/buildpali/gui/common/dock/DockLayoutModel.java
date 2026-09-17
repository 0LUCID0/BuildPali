package dev.buildpali.gui.common.dock;

import java.util.HashMap;
import java.util.Map;

/**
 * 플랫폼 비종속 도크 레이아웃 상태 모델 (Dock Layout Model).
 * 독의 너비, 접힘 상태, 활성 탭 식별자를 유지하고 상태 스냅샷을 제공합니다.
 */
public class DockLayoutModel {

    private int leftWidth = 240;
    private int rightWidth = 280;
    private boolean leftCollapsed = false;
    private boolean rightCollapsed = false;
    private String activeLeftTab = "";
    private String activeRightTab = "";
    private final Map<String, String> properties = new HashMap<>();

    public int getLeftWidth() {
        return leftWidth;
    }

    public void setLeftWidth(int leftWidth) {
        this.leftWidth = Math.max(160, Math.min(600, leftWidth));
    }

    public int getRightWidth() {
        return rightWidth;
    }

    public void setRightWidth(int rightWidth) {
        this.rightWidth = Math.max(160, Math.min(600, rightWidth));
    }

    public boolean isLeftCollapsed() {
        return leftCollapsed;
    }

    public void setLeftCollapsed(boolean leftCollapsed) {
        this.leftCollapsed = leftCollapsed;
    }

    public boolean isRightCollapsed() {
        return rightCollapsed;
    }

    public void setRightCollapsed(boolean rightCollapsed) {
        this.rightCollapsed = rightCollapsed;
    }

    public String getActiveLeftTab() {
        return activeLeftTab;
    }

    public void setActiveLeftTab(String activeLeftTab) {
        this.activeLeftTab = activeLeftTab != null ? activeLeftTab : "";
    }

    public String getActiveRightTab() {
        return activeRightTab;
    }

    public void setActiveRightTab(String activeRightTab) {
        this.activeRightTab = activeRightTab != null ? activeRightTab : "";
    }

    public void setProperty(String key, String value) {
        properties.put(key, value);
    }

    public String getProperty(String key, String defaultValue) {
        return properties.getOrDefault(key, defaultValue);
    }

    public Map<String, String> getProperties() {
        return new HashMap<>(properties);
    }
}
