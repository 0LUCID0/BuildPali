package dev.buildpali.gui.fabric;

import dev.buildpali.core.platform.fabric.v1_21_1.client.BuildPaliCoreFabricModClient;
import dev.buildpali.gui.GuiManager;
import dev.buildpali.gui.integration.CoreEditorView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BrushCircleRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SelectionBoxRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ServerResponseParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.CapabilityClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AnnotationRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.UpdateNotice;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.MinecraftTestHarnessRunner;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGizmoRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.FirstPersonBuilderHud;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.SchematicProgressHud;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.SchematicProgressTracker;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ClickInteractionHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ToolClickGuard;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorUpload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.RulerLabelRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SculptPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.VerificationRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.VlmCritiqueOverlayRenderer;

/**
 * Fabric client entry point for BuildPali GUI.
 */
@Environment(EnvType.CLIENT)
public class GuiClientInitializer implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        GuiManager.initialize(MinecraftClient.getInstance());
        GuiEventHandler.initialize();
        BuildPaliCoreFabricModClient.setEditor(new CoreEditorView());

        // once the settings can be read: whether there is a newer version
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            EditorConfigPersistenceManager.ensureLoaded();
            UpdateNotice.askOnce();
        });
        // 3D 선택 박스 렌더러 등록
        SelectionBoxRenderer.register();
        // Axiom's building capabilities: replace mode, tinker, angel placement, fast place
        CapabilityClient.register();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
            client.execute(() -> dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode
                .syncFromPlayerAbilities(client)));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState.resetAll();
            dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode.resetConnectionState();
            dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager.getInstance().resetConnectionState();
            dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.getInstance().resetConnectionState();
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(
            mc -> AnimatedRebuild.tick());
        // notes pinned to blocks (the World panel's Annotations)
        AnnotationRenderer.register();
        RulerLabelRenderer.register();
        // block faces measured from the loaded pack, dropped when the resources reload
        BlockFaceTable.register();
        // ... and their colours sent to the server, for this player's colour patterns and pictures
        BlockColorUpload.register();
        GhostBlockRenderer.register();
        // 브러시 반경 원형 HUD
        BrushCircleRenderer.register();

        // These were registered only by the old BuildPaliGuiClientMod, dropped from the entry points on
        // 2026-05-29: since then sculpt mode (V, Alt+2) did nothing, the selection gizmo's handles were
        // invisible, Alt+1..9 and the click tools (click-replace, selection points, mesh deform, biome,
        // tree) had no handler, and schematic verification drew nothing.
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            SculptModeHandler.onClientTick(mc);
            SculptPreviewRenderer.onClientTick(mc);
            SchematicProgressTracker.onClientTick();
        });
        SelectionGizmoRenderer.register();
        dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoRenderer.register();
        VerificationRenderer.register();
        VlmCritiqueOverlayRenderer.register();
        SchematicProgressHud.register();
        FirstPersonBuilderHud.register();
        SculptPreviewRenderer.register();
        // ToolHotbarBinding(Alt+1..9)은 GuiEventHandler의 tool_preset_1..5(Alt+1..5)와 이중 발화하므로 등록 제거 (SSOT: BuildPaliKeybindingManager)
        ClickInteractionHandler.register();
        // a click tool's clicks aren't also a vanilla break or place
        ToolClickGuard.register();
        ServerResponseParser.register();

        // 자동화 테스트 하네스 러너 (-Dbuildpali.testHarness=true)
        MinecraftTestHarnessRunner.register();
        // 에디터 인터랙션 회귀 하네스 (-Dbuildpali.editorTest=true)
        EditorInteractionTestHarness.register();
    }
}
