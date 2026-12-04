package dev.buildpali.gui.platform.fabric.v1_21_1.client.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.SharedConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that dock layouts save and restore their tab state and that stored panel type names parse back.
 */
@DisplayName("DockLayoutStore Layout Persistence & Type Parsing Tests")
class DockLayoutStoreTest {

    @BeforeAll
    static void setUp() {
        SharedConstants.createGameVersion();
    }

    @Test
    @DisplayName("parsePanelType: 정규 이름, 축약 별칭 및 무효 문자열에 대한 내결함성 검증")
    void testParsePanelType() {
        // 정규 표준 이름
        assertEquals(DockablePanel.PanelType.PROPERTIES, DockLayoutStore.parsePanelType("PROPERTIES"));
        assertEquals(DockablePanel.PanelType.AI, DockLayoutStore.parsePanelType("AI"));
        assertEquals(DockablePanel.PanelType.HISTORY, DockLayoutStore.parsePanelType("HISTORY"));
        assertEquals(DockablePanel.PanelType.BRUSH, DockLayoutStore.parsePanelType("brush"));

        // 하위 호환 별칭(Aliases)
        assertEquals(DockablePanel.PanelType.PROPERTIES, DockLayoutStore.parsePanelType("PROPS"));
        assertEquals(DockablePanel.PanelType.PROPERTIES, DockLayoutStore.parsePanelType("property"));
        assertEquals(DockablePanel.PanelType.REGION_INFO, DockLayoutStore.parsePanelType("REGIONINFO"));
        assertEquals(DockablePanel.PanelType.REGION_INFO, DockLayoutStore.parsePanelType("region_information"));
        assertEquals(DockablePanel.PanelType.NBT_EDITOR, DockLayoutStore.parsePanelType("NBT"));
        assertEquals(DockablePanel.PanelType.RECIPE_VIEWER, DockLayoutStore.parsePanelType("RECIPE"));
        assertEquals(DockablePanel.PanelType.ENTITY_MANAGER, DockLayoutStore.parsePanelType("ENTITY"));

        // 무효/알 수 없는 문자열 및 빈 값에 대한 null 안전 반환
        assertNull(DockLayoutStore.parsePanelType("INVALID_PANEL_XYZ"));
        assertNull(DockLayoutStore.parsePanelType(""));
        assertNull(DockLayoutStore.parsePanelType(null));
        assertNull(DockLayoutStore.parsePanelType("   "));
    }

    @Test
    @DisplayName("saveAndRestoreTabManagerState: 탭 매니저 상태의 정확한 직렬화 및 복원 검증")
    void testSaveAndRestoreTabManagerState() {
        TabManager source = new TabManager();
        DockablePanel panel1 = new DockablePanel(180, 500, 620, 30, GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.PROPERTIES);
        panel1.splitRatio = 0.65f;
        source.addTab("속성", panel1, true);

        DockablePanel panel2 = new DockablePanel(180, 500, 620, 30, GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.HISTORY);
        source.addTab("히스토리", panel2, true);
        source.setActiveTab(1);

        // 1. 상태 저장 (TabManager -> TabManagerData)
        PanelConfig.TabManagerData data = new PanelConfig.TabManagerData();
        DockLayoutStore.saveTabManagerState(data, source);

        assertEquals(2, data.tabs.size());
        assertEquals(1, data.activeTabIndex);
        assertEquals("속성", data.tabs.get(0).name);
        assertEquals("PROPERTIES", data.tabs.get(0).panelType);
        assertEquals(0.65f, data.tabs.get(0).panelData.splitRatio);
        assertEquals("HISTORY", data.tabs.get(1).panelType);

        // 2. 상태 복원 (TabManagerData -> 새 TabManager)
        TabManager restored = new TabManager();
        DockLayoutStore.restoreTabManagerInto(restored, data);

        assertEquals(2, restored.getTabs().size());
        assertEquals(1, restored.getActiveTabIndex());
        assertEquals("속성", restored.getTabs().get(0).name);
        assertEquals(DockablePanel.PanelType.PROPERTIES, restored.getTabs().get(0).panel.panelType);
        assertEquals(0.65f, restored.getTabs().get(0).panel.splitRatio);
        assertEquals(DockablePanel.PanelType.HISTORY, restored.getTabs().get(1).panel.panelType);
    }
}
