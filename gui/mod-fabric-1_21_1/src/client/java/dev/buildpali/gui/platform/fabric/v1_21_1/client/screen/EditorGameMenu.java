package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;

/** Vanilla owns the menu and its child screens. Both resume controls return to the originating editor. */
final class EditorGameMenu extends GameMenuScreen {
    private final BuildPaliEditorScreen editor;

    EditorGameMenu(BuildPaliEditorScreen editor) {
        super(true);
        this.editor = editor;
    }

    @Override
    protected void init() {
        super.init();
        for (var child : List.copyOf(children())) {
            if (child instanceof ButtonWidget button && button.getMessage().equals(Text.translatable("menu.returnToGame"))) {
                remove(button);
                addDrawableChild(ButtonWidget.builder(button.getMessage(), ignored -> close())
                    .dimensions(button.getX(), button.getY(), button.getWidth(), button.getHeight()).build());
                break;
            }
        }
    }

    @Override
    public void close() {
        editor.resumeFromGameMenu();
    }
}
