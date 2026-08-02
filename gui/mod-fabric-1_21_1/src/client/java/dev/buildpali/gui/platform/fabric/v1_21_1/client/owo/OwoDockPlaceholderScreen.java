package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class OwoDockPlaceholderScreen extends BaseOwoEditorPanel {

    private final String message;

    public OwoDockPlaceholderScreen(Screen parentScreen, String title, String message) {
        super(Text.literal(title == null || title.isBlank() ? "패널" : title), parentScreen);
        this.message = message == null || message.isBlank() ? "패널 정보를 표시할 수 없습니다." : message;
    }

    @Override
    protected void buildContent(FlowLayout content) {
        content.child(sectionHeader("▶ 패널 상태"));
        content.child(infoLabel("§7" + message));
    }
}
