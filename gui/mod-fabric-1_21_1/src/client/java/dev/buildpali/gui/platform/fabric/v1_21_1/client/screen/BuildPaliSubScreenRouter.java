package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen.LeftToolMenu;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * AXIOM 스타일 단일 통합 에디터 패널 라우터 (BuildPaliSubScreenRouter)
 * 독립된 18개의 스크린을 띄우지 않고, 단일 메인 에디터 화면(BuildPaliOwoMainScreen) 내의
 * 좌/우측 독(Dock) 또는 인스크린 모달로 즉시 인플레이스 활성화/전환한다.
 */
public class BuildPaliSubScreenRouter {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-panel-router");

    /**
     * 지정된 panelKey에 해당하는 기능을 메인 에디터 화면의 독(Dock)에 인플레이스로 즉시 전환한다.
     */
    public static void routeToPanel(BuildPaliOwoMainScreen parent, String panelKey) {
        if (parent == null) return;
        MinecraftClient client = MinecraftClient.getInstance();

        if (!ModuleAvailabilityRegistry.isOwoPanelAvailable(panelKey)) {
            notifyModuleMissing(client, panelKey);
            return;
        }

        Consumer<BuildPaliOwoMainScreen> open = ROUTES.get(panelKey);
        if (open == null) {
            LOGGER.warn("Unknown integrated panel key: {}", panelKey);
            EditorState.get().showToast(Text.translatable("gui.toast.unknown_panel", panelKey).getString(), true);
            return;
        }
        open.accept(parent);
    }

    /** Whether {@code panelKey} opens something (the editor test harness checks every command-centre jump). */
    public static boolean knows(String panelKey) {
        return panelKey != null && ROUTES.containsKey(panelKey);
    }

    /** Panel keys (and their aliases) to what they open. */
    private static final Map<String, Consumer<BuildPaliOwoMainScreen>> ROUTES = new HashMap<>();

    /** {@code keys("a", "b").open(p -> ...)}: those keys open that. */
    private static Keys keys(String... names) {
        return new Keys(names);
    }

    private record Keys(String[] names) {
        void open(Consumer<BuildPaliOwoMainScreen> action) {
            for (String n : names) ROUTES.put(n, action);
        }
    }

    static {
        keys("ops", "operations").open(p -> {
            p.selectLeftToolMenu(LeftToolMenu.EDIT_CORE);
            p.activateRightPanel(DockablePanel.PanelType.OPERATIONS);
        });
        keys("brush").open(p -> {
            p.selectLeftToolMenu(LeftToolMenu.BRUSH_SCULPT);
            p.activateRightPanel(DockablePanel.PanelType.BRUSH);
        });
        keys("shape").open(p -> {
            p.selectLeftToolMenu(LeftToolMenu.SHAPE_STAMP);
            p.activateRightPanel(DockablePanel.PanelType.SHAPE);
        });
        keys("pat", "pattern", "palette").open(p -> {
            p.selectLeftToolMenu(LeftToolMenu.MATERIAL_PAINT);
            p.activateRightPanel(DockablePanel.PanelType.PATTERN);
        });
        keys("sel", "selection", "multisel").open(p -> p.activateRightPanel(DockablePanel.PanelType.SELECTION));
        keys("trn", "terrain").open(p -> p.activateRightPanel(DockablePanel.PanelType.TERRAIN));
        keys("io", "schem", "schematic").open(p -> p.activateRightPanel(DockablePanel.PanelType.IO));
        keys("ai").open(p -> p.activateRightPanel(DockablePanel.PanelType.AI));
        keys("clip", "clipboard").open(p -> p.activateRightPanel(DockablePanel.PanelType.CLIPBOARD));
        keys("hist", "history").open(p -> p.activateRightPanel(DockablePanel.PanelType.HISTORY));
        keys("nbt", "prop", "properties").open(p -> p.activateRightPanel(DockablePanel.PanelType.PROPERTIES));
        keys("inv", "inventory").open(p -> p.activateRightPanel(DockablePanel.PanelType.INVENTORY));
        keys("creative").open(p -> p.activateRightPanel(DockablePanel.PanelType.CREATIVE));
        keys("mask").open(p -> p.activateRightPanel(DockablePanel.PanelType.MASK));
        keys("region").open(p -> p.activateRightPanel(DockablePanel.PanelType.REGION_INFO));
        keys("preset", "macro").open(p -> p.activateRightPanel(DockablePanel.PanelType.SETTINGS));
        keys("obj", "object").open(p -> p.activateRightPanel(DockablePanel.PanelType.OBJECT));
        keys("gen", "generate").open(p -> p.activateRightPanel(DockablePanel.PanelType.GENERATE));
        keys("jobs", "job", "task", "tasks", "monitoring", "sys", "system").open(p -> p.activateRightPanel(DockablePanel.PanelType.MONITORING));
        keys("entity", "entities").open(p -> p.activateRightPanel(DockablePanel.PanelType.ENTITY_MANAGER));
        keys("gradient", "grad").open(p -> p.activateRightPanel(DockablePanel.PanelType.GRADIENT_BUILDER));
        keys("color", "colors").open(p -> p.activateRightPanel(DockablePanel.PanelType.COLOR_FILTER));
        keys("propfilter", "props").open(p -> p.activateRightPanel(DockablePanel.PanelType.PROPERTY_FILTER));
        keys("fav", "favorites", "collection").open(p -> p.activateRightPanel(DockablePanel.PanelType.CUSTOM_COLLECTION));
        keys("palettes", "palette_manager").open(p -> p.activateRightPanel(DockablePanel.PanelType.PALETTE_MANAGER));
        keys("blockhist", "block_history").open(p -> p.activateRightPanel(DockablePanel.PanelType.BLOCK_HISTORY));
        keys("inspect3d", "viewport3d", "block_viewport").open(p -> p.activateRightPanel(DockablePanel.PanelType.BLOCK_STATE_INSPECTOR));
        keys("recipe", "recipes").open(p -> p.activateRightPanel(DockablePanel.PanelType.RECIPE_VIEWER));
        keys("state", "blockstate").open(p -> p.activateRightPanel(DockablePanel.PanelType.BLOCK_STATE_INSPECTOR));
        keys("set", "settings", "settings_modal").open(p -> p.modals().openSettingsModal());
    }

    private static void notifyModuleMissing(MinecraftClient client, String panelKey) {
        String mod = ModuleAvailabilityRegistry.getOwoPanelRequiredModule(panelKey);
        if (client != null && client.player != null) {
            client.player.sendMessage(
                Text.translatable("gui.module.required_verbose", mod), true);
        }
    }
}
