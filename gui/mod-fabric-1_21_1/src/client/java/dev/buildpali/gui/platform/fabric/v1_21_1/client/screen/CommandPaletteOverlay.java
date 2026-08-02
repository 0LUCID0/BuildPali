package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * 커맨드팔레트 오버레이 (VSCode 스타일)
 * 간단한 구현: 현재는 기본 팰리트 화면만 제공
 */
public class CommandPaletteOverlay extends Screen {

    private final Screen parentScreen;

    public CommandPaletteOverlay(Screen parentScreen) {
        super(Text.literal("Command Palette"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();
    }

    @Override
    public void close() {
        client.setScreen(parentScreen);
    }

    @Override
    public void render(DrawContext drawContext, int mouseX, int mouseY, float delta) {
        // 반투명 배경
        drawContext.fill(0, 0, width, height, 0xCC000000);

        // 중앙에 팰리트 제목 표시
        int centerX = width / 2;
        int centerY = height / 3;
        
        drawContext.drawCenteredTextWithShadow(this.textRenderer, 
            Text.literal("Command Palette (Ctrl+P)"), 
            centerX, centerY, 0xFFFFFF);
        
        drawContext.drawCenteredTextWithShadow(this.textRenderer,
            Text.literal("Enter command, block, or AI query"),
            centerX, centerY + 20, 0xAAAAAA);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == 256) { // ESC
            close();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    public boolean isPauseScreen() {
        return false;
    }
}
