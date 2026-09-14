package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen.LeftToolMenu;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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

        switch (panelKey) {
            // ── 좌측 툴 메뉴 컨텍스트 전환 ──
            case "ops", "operations" -> {
                parent.selectLeftToolMenu(LeftToolMenu.EDIT_CORE);
                parent.activateRightPanel(DockablePanel.PanelType.OPERATIONS);
            }
            case "brush" -> {
                parent.selectLeftToolMenu(LeftToolMenu.BRUSH_SCULPT);
                parent.activateRightPanel(DockablePanel.PanelType.BRUSH);
            }
            case "shape" -> {
                parent.selectLeftToolMenu(LeftToolMenu.SHAPE_STAMP);
                parent.activateRightPanel(DockablePanel.PanelType.SHAPE);
            }
            case "pat", "pattern", "palette" -> {
                parent.selectLeftToolMenu(LeftToolMenu.MATERIAL_PAINT);
                parent.activateRightPanel(DockablePanel.PanelType.PATTERN);
            }

            // ── 우측 독 패널 인플레이스 전환 ──
            case "sel", "selection", "multisel" -> parent.activateRightPanel(DockablePanel.PanelType.SELECTION);
            case "ai"                           -> parent.activateRightPanel(DockablePanel.PanelType.AI);
            case "trn", "terrain"               -> parent.activateRightPanel(DockablePanel.PanelType.TERRAIN);
            case "io", "schem", "schematic"     -> parent.activateRightPanel(DockablePanel.PanelType.IO);
            case "clip", "clipboard"            -> parent.activateRightPanel(DockablePanel.PanelType.CLIPBOARD);
            case "hist", "history"              -> parent.activateRightPanel(DockablePanel.PanelType.HISTORY);
            case "nbt", "prop", "properties"    -> parent.activateRightPanel(DockablePanel.PanelType.NBT_EDITOR);
            case "inv", "inventory"             -> parent.activateRightPanel(DockablePanel.PanelType.INVENTORY);
            case "creative"                     -> parent.activateRightPanel(DockablePanel.PanelType.CREATIVE);
            case "mask"                         -> parent.activateRightPanel(DockablePanel.PanelType.MASK);
            case "region"                       -> parent.activateRightPanel(DockablePanel.PanelType.REGION_INFO);
            case "preset", "macro"              -> parent.activateRightPanel(DockablePanel.PanelType.SETTINGS);
            case "obj", "object"                -> parent.activateRightPanel(DockablePanel.PanelType.OBJECT);
            case "gen", "generate"              -> parent.activateRightPanel(DockablePanel.PanelType.GENERATE);
            case "jobs", "job", "task", "tasks", "monitoring", "sys", "system" -> parent.activateRightPanel(DockablePanel.PanelType.MONITORING);
            case "entity", "entities"           -> parent.activateRightPanel(DockablePanel.PanelType.ENTITY_MANAGER);
            case "gradient", "grad"             -> parent.activateRightPanel(DockablePanel.PanelType.GRADIENT_BUILDER);
            case "color", "colors"              -> parent.activateRightPanel(DockablePanel.PanelType.COLOR_FILTER);
            case "propfilter", "props"          -> parent.activateRightPanel(DockablePanel.PanelType.PROPERTY_FILTER);
            case "fav", "favorites", "collection" -> parent.activateRightPanel(DockablePanel.PanelType.CUSTOM_COLLECTION);
            case "palettes", "palette_manager"  -> parent.activateRightPanel(DockablePanel.PanelType.PALETTE_MANAGER);
            case "blockhist", "block_history"   -> parent.activateRightPanel(DockablePanel.PanelType.BLOCK_HISTORY);
            case "inspect3d", "viewport3d", "block_viewport" -> parent.activateRightPanel(DockablePanel.PanelType.BLOCK_VIEWPORT_3D);
            case "recipe", "recipes"            -> parent.activateRightPanel(DockablePanel.PanelType.RECIPE_VIEWER);
            case "state", "blockstate"          -> parent.activateRightPanel(DockablePanel.PanelType.BLOCK_STATE_INSPECTOR);
            case "set", "settings"              -> parent.activateRightPanel(DockablePanel.PanelType.SETTINGS);

            // ── 인스크린 모달 오버레이 ──
            case "modal_settings", "settings_modal" -> parent.openSettingsModal();

            default -> {
                LOGGER.warn("Unknown integrated panel key: {}", panelKey);
                EditorState.get().showToast(Text.translatable("gui.toast.unknown_panel", panelKey).getString(), true);
            }
        }
    }

    private static void notifyModuleMissing(MinecraftClient client, String panelKey) {
        String mod = ModuleAvailabilityRegistry.getOwoPanelRequiredModule(panelKey);
        if (client != null && client.player != null) {
            client.player.sendMessage(
                Text.translatable("gui.module.required_verbose", mod), true);
        }
    }
}
