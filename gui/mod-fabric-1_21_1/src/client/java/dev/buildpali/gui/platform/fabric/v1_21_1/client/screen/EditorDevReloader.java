package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiWindowManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Captures and restores dev-environment UI reload snapshots across live hotswap screen reconstructions.
 */
final class EditorDevReloader {

    record Snapshot(
        EditorScreenId.RightGroup activeRightGroup,
        EditorScreenId activeRightPanel,
        String settingsCategory,
        String activeSavedView,
        boolean leftCollapsed,
        boolean rightCollapsed,
        EditorScreenId activeModal,
        List<EditorScreenId> openWindowIds
    ) {}

    private static volatile Snapshot pending;

    private EditorDevReloader() {}

    static boolean isDevEnvironment() {
        try {
            return FabricLoader.getInstance().isDevelopmentEnvironment();
        } catch (Throwable ignored) {
            return false;
        }
    }

    static Snapshot consumePending() {
        Snapshot snap = pending;
        pending = null;
        return snap;
    }

    static void captureAndReload(MinecraftClient client, ImGuiWindowManager windowManager, ImGuiLayoutState layoutState,
                                 EditorActivityDockController activityDock, String settingsCategory,
                                 SavedViewBarRenderer savedViewBar, Runnable saveWorkspaceLayout,
                                 Runnable markPreserveSession) {
        if (client == null || !isDevEnvironment()) return;
        saveWorkspaceLayout.run();
        windowManager.saveSessionWindows();
        List<EditorScreenId> openIds = new ArrayList<>();
        for (ImGuiWindowManager.WindowRect rect : windowManager.windowsSnapshot()) {
            if (rect != null && rect.id != null) {
                openIds.add(rect.id);
            }
        }
        ImGuiThemeBridge.attachListener();
        ImGuiThemeBridge.markDirty();
        BlockCatalogRegistry.invalidate();

        pending = new Snapshot(
            activityDock.activeRightGroup(),
            activityDock.activeRightPanel(),
            settingsCategory,
            savedViewBar.activeSavedView(),
            layoutState.isLeftCollapsed(),
            layoutState.isRightCollapsed(),
            windowManager.activeModal(),
            openIds
        );
        markPreserveSession.run();
        client.setScreen(new BuildPaliEditorScreen());
    }

    static void restoreWindows(Snapshot snap, ImGuiWindowManager windowManager, ImGuiLayoutState.Rect vp, EditorState st) {
        for (EditorScreenId id : snap.openWindowIds()) {
            windowManager.openWindowInViewport(id, vp.x(), vp.y(), vp.width(), vp.height());
        }
        if (snap.activeModal() != null) {
            windowManager.openModal(snap.activeModal());
        }
        if (st != null) {
            st.showToast(Text.translatable("gui.toast.dev_ui_reloaded").getString(), false);
        }
    }
}
