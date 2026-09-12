package dev.buildpali.gui.fabric;

import dev.buildpali.gui.GuiManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BrushCircleRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SelectionBoxRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ServerResponseParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;

/**
 * Fabric client entry point for BuildPali GUI.
 */
@Environment(EnvType.CLIENT)
public class GuiClientInitializer implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        GuiManager.initialize(MinecraftClient.getInstance());
        GuiEventHandler.initialize();

        // 3D 선택 박스 렌더러 등록
        SelectionBoxRenderer.register();
        // Axiom's building capabilities: replace mode, tinker, angel placement, fast place
        dev.buildpali.gui.platform.fabric.v1_21_1.client.input.CapabilityClient.register();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(
            mc -> dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild.tick());
        // notes pinned to blocks (the World panel's Annotations)
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AnnotationRenderer.register();
        GhostBlockRenderer.register();
        // 브러시 반경 원형 HUD
        BrushCircleRenderer.register();
        ServerResponseParser.register();

        // 자동화 테스트 하네스 러너 (-Dbuildpali.testHarness=true)
        dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MinecraftTestHarnessRunner.register();
        // 에디터 인터랙션 회귀 하네스 (-Dbuildpali.editorTest=true)
        dev.buildpali.gui.platform.fabric.v1_21_1.client.util.EditorInteractionTestHarness.register();
    }
}
