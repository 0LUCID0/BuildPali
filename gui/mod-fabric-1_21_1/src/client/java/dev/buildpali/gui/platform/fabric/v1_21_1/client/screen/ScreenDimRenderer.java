package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory.InventorySyncManager;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GuiRenderDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 모달 표시 시 에디터 배경을 오프스크린 FBO에 렌더링하고,
 * 텍스트 배칭 번짐을 차단하기 위해 화면 전체에 밝기 배수 tint를 합성하는 전담 렌더러.
 */
@Environment(EnvType.CLIENT)
public class ScreenDimRenderer {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-screen-dim");
    private Framebuffer settingsBgFbo;

    /**
     * 에디터를 오프스크린 FBO에 렌더한 뒤 텍스처로 어둡게 합성하고, 그 위에 모달만 선명히 그립니다.
     */
    public void renderEditorDimmedThenModal(
            BuildPaliOwoMainScreen screen,
            DrawContext context,
            int mouseX,
            int mouseY,
            float delta,
            BuildPaliModalCoordinator modalCoordinator,
            GuiRenderDispatcher renderDispatcher,
            GuiStateManager guiStateManager,
            TabManager[] allTabManagers,
            DockablePanel inventoryPanel,
            BuildPaliActivitySidebar activitySidebarManager) {

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;

        var window = mc.getWindow();
        int fbw = window.getFramebufferWidth();
        int fbh = window.getFramebufferHeight();
        FlowLayout root = screen.getRootComponent();
        List<FlowLayout> overlays = modalCoordinator != null
                ? modalCoordinator.getActiveDimModalOverlays(root)
                : List.of();
        List<FlowLayout> detached = new ArrayList<>(overlays.size());
        List<io.wispforest.owo.ui.core.ParentComponent> detachedParents = new ArrayList<>(overlays.size());

        try {
            if (settingsBgFbo == null) {
                settingsBgFbo = new SimpleFramebuffer(fbw, fbh, true, MinecraftClient.IS_SYSTEM_MAC);
            } else if (settingsBgFbo.textureWidth != fbw || settingsBgFbo.textureHeight != fbh) {
                settingsBgFbo.resize(fbw, fbh, MinecraftClient.IS_SYSTEM_MAC);
            }

            // 1) 에디터를 FBO에 렌더
            // 열린 모든 모달 오버레이를 원래 Z-순서대로 임시 분리해야 하위/상위 모달이 FBO에 구워지지 않음
            for (FlowLayout ov : overlays) {
                if (ov != null && ov.parent() != null) {
                    detached.add(ov);
                    detachedParents.add(ov.parent());
                    ov.parent().removeChild(ov);
                }
            }

            try {
                settingsBgFbo.setClearColor(0.0f, 0.0f, 0.0f, 0.0f);
                settingsBgFbo.clear(MinecraftClient.IS_SYSTEM_MAC);
                settingsBgFbo.beginWrite(true);

                if (renderDispatcher != null && activitySidebarManager != null) {
                    if (mc.player != null) {
                        InventorySyncManager.checkForExternalChanges(mc.player);
                    }
                    renderDispatcher.dispatch(context, mouseX, mouseY, delta,
                            guiStateManager, allTabManagers, inventoryPanel,
                            activitySidebarManager.getLeftActivityWidth(),
                            activitySidebarManager.getLeftDockWidth(),
                            activitySidebarManager.getRightDockWidth(),
                            activitySidebarManager.getRightActivityWidth());
                }

                try {
                    context.disableScissor();
                } catch (Exception ignored) {}

                screen.renderRootComponentDirect(context, mouseX, mouseY, delta);
                context.draw(); // 배칭된 에디터 텍스트/버텍스를 FBO에 flush(텍스처로 구움)
            } finally {
                // FBO 렌더 직후 원래 순서 그대로 재부착하여 Z-order 및 클릭 히트테스트 순서 보존
                for (int i = 0; i < detached.size(); i++) {
                    FlowLayout ov = detached.get(i);
                    var parent = detachedParents.get(i);
                    if (ov.parent() == null) {
                        if (parent instanceof FlowLayout flowParent) {
                            flowParent.child(ov);
                        } else if (root != null) {
                            root.child(ov);
                        }
                    }
                }
            }

            // 2) 메인 프레임버퍼 복귀 (마인크래프트 실시간 3D 월드가 렌더링된 메인 버퍼)
            mc.getFramebuffer().beginWrite(true);

            // 3) 라이브 3D 월드 위에 은은한 딤(약 33% 다크)을 합성하여 모달 가독성 확보
            RenderSystem.disableDepthTest();
            context.fill(0, 0, screen.width, screen.height, 0x55000000);

            // 4) FBO 텍스처(에디터 UI 및 텍스트)를 라이브 월드 위에 블렌딩 합성.
            //    FBO가 투명(alpha 0)으로 비워졌으므로 중앙 뷰포트는 실시간 마인크래프트 월드가 그대로 투과되며,
            //    에디터 UI/텍스트는 FBO 텍스처에 이미 구워졌으므로 z-order 번짐 없이 완벽히 디밍됩니다.
            drawDimmedTexture(context, settingsBgFbo.getColorAttachment(), 0.35f, screen.width, screen.height);
        } catch (Throwable e) {
            LOGGER.error("settings bg fbo render failed, fallback to flat dim", e);
            RenderSystem.disableDepthTest();
            context.fill(0, 0, screen.width, screen.height, 0x880A0A0F);
        }

        // 4) 모달 스택을 하위 -> 상위 순으로 각각 flush + Z-레이어 분리하여 선명히 그린다.
        try {
            RenderSystem.disableDepthTest();
            if (!overlays.isEmpty()) {
                var owoCtx = OwoUIDrawContext.of(context);
                for (int i = 0; i < overlays.size(); i++) {
                    FlowLayout ov = overlays.get(i);
                    RenderSystem.disableDepthTest();
                    RenderSystem.enableBlend();
                    RenderSystem.defaultBlendFunc();
                    GlStateManager._enableScissorTest();
                    GlStateManager._scissorBox(0, 0, window.getFramebufferWidth(), window.getFramebufferHeight());
                    context.getMatrices().push();
                    context.getMatrices().translate(0, 0, i * 200f);
                    ov.draw(owoCtx, mouseX, mouseY, delta, delta);
                    context.draw();
                    context.getMatrices().pop();
                }
                GlStateManager._disableScissorTest();
            } else {
                context.draw();
            }
        } finally {
            RenderSystem.enableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }

    /**
     * 주어진 GL 텍스처(FBO 컬러)를 화면 전체에 밝기 배수 tint로 그립니다.
     */
    private void drawDimmedTexture(DrawContext context, int glTexId, float brightness, int width, int height) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        RenderSystem.setShaderTexture(0, glTexId);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();

        int c = Math.max(0, Math.min(255, (int) (brightness * 255)));
        Matrix4f mat = context.getMatrices().peek().getPositionMatrix();
        var tess = Tessellator.getInstance();
        var bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        bb.vertex(mat, 0, 0, 0).texture(0f, 1f).color(c, c, c, 255);
        bb.vertex(mat, 0, height, 0).texture(0f, 0f).color(c, c, c, 255);
        bb.vertex(mat, width, height, 0).texture(1f, 0f).color(c, c, c, 255);
        bb.vertex(mat, width, 0, 0).texture(1f, 1f).color(c, c, c, 255);
        BufferRenderer.drawWithGlobalProgram(bb.end());
    }

    public void dispose() {
        if (settingsBgFbo != null) {
            try {
                settingsBgFbo.delete();
            } catch (Exception ignored) {}
            settingsBgFbo = null;
        }
    }
}
