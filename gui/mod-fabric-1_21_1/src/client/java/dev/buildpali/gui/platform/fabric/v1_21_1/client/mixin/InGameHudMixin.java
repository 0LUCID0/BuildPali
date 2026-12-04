package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ServerResponseParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.EditorHudRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.ShortcutHudRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;

/**
 * Hides the vanilla HUD under BuildPali screens and draws the editor HUD and shortcut panel while the free editor
 * camera is on.
 */
@Mixin(InGameHud.class)
public class InGameHudMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRenderHud(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();

        // BuildPali GUI 계열 화면이 열려있으면 HUD 렌더링 취소
        if (client.currentScreen != null) {
            String simpleName = client.currentScreen.getClass().getSimpleName();
            if (simpleName.contains("BuildPali") || simpleName.contains("Owo")) {
                ci.cancel();
                return;
            }
        }
    }

    /**
     * HUD 렌더링 완료 후 에디터 HUD 오버레이 추가.
     * 또한 오버레이 메시지(ActionBar)를 ServerResponseParser로 전달.
     */
    @Inject(method = "render", at = @At("TAIL"))
    private void onRenderHudTail(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen != null) return;
        if (client.player == null) return;
        if (client.options.hudHidden) return;
        // only while editing in the world with the free camera (F4): the shortcut panel and the
        // selection readout would otherwise sit on every player's screen in normal play
        if (!EditorCameraManager.isActive()) return;

        // 오버레이 메시지 파싱 (ActionBar) — getOverlayRemaining() API removed in 1.21.1
        // Parsing is now handled via ALLOW_GAME_MESSAGE event elsewhere

        EditorHudRenderer.render(context, client.getWindow().getScaledWidth(),
                                           client.getWindow().getScaledHeight());
        ShortcutHudRenderer.render(context, client.getWindow().getScaledWidth(),
                                            client.getWindow().getScaledHeight());
    }
}
