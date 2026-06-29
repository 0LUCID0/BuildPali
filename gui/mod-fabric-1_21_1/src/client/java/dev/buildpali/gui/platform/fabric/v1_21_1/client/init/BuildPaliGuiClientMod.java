package dev.buildpali.gui.platform.fabric.v1_21_1.client.init;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliGuiScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali GUI Fabric Client Mod Initializer
 * 토글 방식으로 GUI를 열고 닫습니다.
 */
@Environment(EnvType.CLIENT)
public class BuildPaliGuiClientMod implements ClientModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui-client");
    private static KeyBinding openGuiKey;
    private static boolean wasKeyPressed = false;
    private static boolean guiOpen = false;

    @Override
    public void onInitializeClient() {
        LOGGER.info("BuildPali GUI Client initializing...");

        // 키 바인딩 등록 (기본값: G 키)
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.buildpali.toggle_gui",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            "category.buildpali"
        ));

        // 클라이언트 틱마다 키 입력 확인 (토글 방식)
        ClientTickEvents.END_CLIENT_TICK.register(BuildPaliGuiClientMod::onClientTick);

        // ── 3D 기즈모 + 고스트 렌더러 등록 ──
        dev.buildpali.gui.platform.fabric.v1_21_1.client.GhostBlockRenderer.register();
        dev.buildpali.gui.platform.fabric.v1_21_1.client.SelectionGizmoRenderer.register();

        LOGGER.info("BuildPali GUI Client initialized successfully!");
    }

    /**
     * 매 틱마다 호출되어 키 입력을 확인합니다.
     * wasPressed()는 키가 누러진 상태를 계속 반환하므로, 플래그를 사용하여 한 번만 토글되도록 합니다.
     */
    private static void onClientTick(MinecraftClient client) {
        // GUI가 다른 방법(ESC, close() 등)으로 닫혔는지 먼저 확인
        if (guiOpen && !(client.currentScreen instanceof BuildPaliGuiScreen)) {
            guiOpen = false;
            LOGGER.info("GUI closed externally");
        }

        boolean isKeyPressed = openGuiKey.isPressed();

        // 키가 새로 눌렸을 때만 토글
        if (isKeyPressed && !wasKeyPressed) {
            if (client.player != null) {
                if (guiOpen) {
                    // GUI가 열려있으면 닫기
                    client.setScreen(null);
                    guiOpen = false;
                    LOGGER.info("GUI closed via keybind");
                } else {
                    // GUI가 닫혀있으면 열기
                    client.setScreen(new BuildPaliGuiScreen());
                    guiOpen = true;
                    LOGGER.info("GUI opened via keybind");
                }
            }
        }

        // 현재 키 상태를 저장 (다음 틱에서 비교하기 위해)
        wasKeyPressed = isKeyPressed;
    }
}

