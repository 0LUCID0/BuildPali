package dev.buildpali.gui.platform.fabric.v1_21_1.client.init;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BrushCircleRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SculptPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SelectionBoxRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.VerificationRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGizmoRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.SchematicProgressHud;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.SchematicProgressTracker;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ClickInteractionHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ToolHotbarBinding;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali GUI Fabric Client Mod Initializer.
 *
 * <p><b>키 바인딩은 여기서 등록하지 않는다.</b> 모든 키 바인딩은
 * {@code dev.buildpali.gui.fabric.GuiEventHandler} 에서 통합 관리한다.
 * 과거에 등록되었던 {@code openGuiKey (G)} 와 {@code sculptKey (B)} 는
 * {@code GuiEventHandler} 의 B(메인 GUI)/G(Face Grab)/V(Sculpt) 와
 * 서로 다른 액션에 같은 키를 이중 바인딩하여 tick 마다 두 액션이 동시
 * 실행되는 버그를 유발했으므로 제거되었다.
 * 자세한 배경: {@code docs/guides/gui-development/AXIOM_UNIFICATION_PLAN.md}</p>
 *
 * <p>이 클래스가 담당하는 유일한 책임은 <b>3D 렌더러와 입력 핸들러의 초기 등록</b>이다.</p>
 */
@Environment(EnvType.CLIENT)
public class BuildPaliGuiClientMod implements ClientModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui-client");

    @Override
    public void onInitializeClient() {
        LOGGER.info("BuildPali GUI Client initializing...");

        // ── Tick handlers (키 바인딩과 무관한 매 tick 렌더러 갱신) ──
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            SculptModeHandler.onClientTick(mc);
            SculptPreviewRenderer.onClientTick(mc);
            SchematicProgressTracker.onClientTick();
        });

        // ── 3D renderers ──
        GhostBlockRenderer.register();
        SelectionGizmoRenderer.register();
        SelectionBoxRenderer.register();
        BrushCircleRenderer.register();
        VerificationRenderer.register();
        SchematicProgressHud.register();
        SculptPreviewRenderer.register();

        // ── Input handlers ──
        ToolHotbarBinding.register();
        ClickInteractionHandler.register();

        LOGGER.info("BuildPali GUI Client initialized successfully!");
    }
}
