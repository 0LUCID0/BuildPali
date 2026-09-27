package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.CommandAutoCompleteHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.CommandAutoCompleteHelper.SuggestionItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * AI 및 옴니채팅 입력창 이벤트, 자동완성 제안, 키 바인딩 컨트롤러.
 */
public final class AiChatInputController {

    private static TextBoxComponent currentPromptField = null;
    private static FlowLayout currentSuggestionsBox = null;
    private static Runnable currentOnRebuild = null;
    private static List<SuggestionItem> activeSuggestions = new ArrayList<>();

    private AiChatInputController() {}

    public static void bindInput(TextBoxComponent promptField, FlowLayout suggestionsBox, Runnable onRebuild) {
        currentPromptField = promptField;
        currentSuggestionsBox = suggestionsBox;
        currentOnRebuild = onRebuild;
    }

    public static TextBoxComponent getCurrentPromptField() {
        return currentPromptField;
    }

    public static boolean isChatInputFocused() {
        return currentPromptField != null && currentPromptField.isFocused();
    }

    public static void executeSendMessage(Runnable onRebuild) {
        if (currentPromptField == null) return;
        String text = currentPromptField.getText();
        if (text != null && !text.isBlank()) {
            OmniChatManager.getInstance().sendMessage(text.trim());
            currentPromptField.setText("");
            activeSuggestions.clear();
            if (currentSuggestionsBox != null) currentSuggestionsBox.clearChildren();
            if (onRebuild != null) onRebuild.run();
        }
    }

    public static boolean handleChatInputKey(int keyCode, int scanCode, int modifiers) {
        if (!isChatInputFocused()) {
            return false;
        }

        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            executeSendMessage(currentOnRebuild);
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_TAB) {
            if (!activeSuggestions.isEmpty()) {
                applySuggestion(activeSuggestions.get(0));
                return true;
            }
        }

        return false;
    }

    public static void updateAutoCompleteSuggestions(String input, int cursor) {
        if (currentSuggestionsBox == null) return;
        if (input == null || input.isBlank() || (!input.startsWith("/") && !input.contains("@"))) {
            activeSuggestions.clear();
            currentSuggestionsBox.clearChildren();
            return;
        }

        CommandAutoCompleteHelper.getSuggestions(input, cursor).thenAccept(list -> {
            MinecraftClient.getInstance().execute(() -> {
                activeSuggestions = list;
                currentSuggestionsBox.clearChildren();
                if (list.isEmpty()) return;

                int limit = Math.min(list.size(), 6);
                for (int i = 0; i < limit; i++) {
                    SuggestionItem item = list.get(i);
                    var chip = Components.button(Text.literal(item.displayText), b -> applySuggestion(item));
                    size(chip, Sizing.content(), Sizing.fixed(15));
                    chip.renderer(ButtonComponent.Renderer.flat(0xFF1E293B, 0xFF334155, 0xFF0F172A));
                    chip.textShadow(false);
                    if (item.tooltip != null && !item.tooltip.isBlank()) {
                        tooltip(chip, Text.literal(item.tooltip));
                    }
                    currentSuggestionsBox.child(w(chip));
                }
            });
        });
    }

    public static void applySuggestion(SuggestionItem item) {
        if (currentPromptField == null || item == null) return;
        String cur = currentPromptField.getText();
        int s = Math.min(item.start, cur.length());
        int e = Math.min(item.end, cur.length());
        String before = cur.substring(0, s);
        String after = cur.substring(e);
        String newText = before + item.insertText + after;
        currentPromptField.setText(newText);
        currentPromptField.setCursor(before.length() + item.insertText.length(), false);
        activeSuggestions.clear();
        if (currentSuggestionsBox != null) currentSuggestionsBox.clearChildren();
    }
}
