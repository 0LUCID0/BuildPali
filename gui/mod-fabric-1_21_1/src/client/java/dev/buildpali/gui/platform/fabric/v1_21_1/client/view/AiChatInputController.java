package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.CommandAutoCompleteHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.CommandAutoCompleteHelper.SuggestionItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.vlm.VlmImageAttachmentManager;
import java.util.Locale;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * AI 및 옴니채팅 입력창 이벤트, 자동완성 제안, 첨부 컨텍스트 Pill, 키 바인딩 컨트롤러.
 */
public final class AiChatInputController {

    public record ContextTag(String id, String displayLabel, String wireToken) {}

    private static TextBoxComponent currentPromptField = null;
    private static FlowLayout currentSuggestionsBox = null;
    private static Runnable currentOnRebuild = null;
    private static List<SuggestionItem> activeSuggestions = new ArrayList<>();
    private static final Map<String, ContextTag> attachedContextTags = new LinkedHashMap<>();
    private static String preservedDraft = "";

    private AiChatInputController() {}

    public static void bindInput(TextBoxComponent promptField, FlowLayout suggestionsBox, Runnable onRebuild) {
        currentPromptField = promptField;
        currentSuggestionsBox = suggestionsBox;
        currentOnRebuild = onRebuild;
    }

    public static String getPreservedDraft() {
        return preservedDraft;
    }

    public static void setPreservedDraft(String draft) {
        preservedDraft = draft != null ? draft : "";
    }

    public static void clearComposerState() {
        preservedDraft = "";
        attachedContextTags.clear();
        activeSuggestions.clear();
    }

    public static void toggleContextTag(String id, String displayLabel, String wireToken) {
        if (id == null) return;
        if (attachedContextTags.containsKey(id)) {
            attachedContextTags.remove(id);
        } else {
            attachedContextTags.put(id, new ContextTag(id, displayLabel, wireToken));
        }
    }

    public static void removeContextTag(String id) {
        if (id != null) attachedContextTags.remove(id);
    }

    public static boolean hasContextTag(String id) {
        return id != null && attachedContextTags.containsKey(id);
    }

    public static List<ContextTag> getAttachedContextTags() {
        return new ArrayList<>(attachedContextTags.values());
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
        var vlmMgr = VlmImageAttachmentManager.getInstance();
        boolean isAiChannel = OmniChatManager.getInstance().getActiveChannel() == OmniChatManager.Channel.AI;
        boolean hasAttachment = vlmMgr.hasAttachment() && isAiChannel;
        boolean hasTags = isAiChannel && !attachedContextTags.isEmpty();

        if ((text != null && !text.isBlank()) || hasAttachment || hasTags) {
            StringBuilder composed = new StringBuilder();
            if (hasAttachment) {
                String prefix = vlmMgr.isViewportSnapshot()
                    ? Text.translatable("gui.ai.context.vlm_snapshot").getString()
                    : Text.translatable("gui.ai.context.vlm_ref", vlmMgr.getAttachmentName()).getString();
                composed.append(prefix).append(' ');
                vlmMgr.clearAttachment();
            }
            if (hasTags) {
                for (ContextTag tag : attachedContextTags.values()) {
                    if (tag.wireToken() != null && !tag.wireToken().isBlank()) {
                        composed.append(tag.wireToken()).append(' ');
                    }
                }
                attachedContextTags.clear();
            }

            String trimmed = text != null ? text.trim() : "";
            if (trimmed.isEmpty() && hasAttachment) {
                composed.append(Text.translatable("gui.vlm.default_critique_prompt").getString());
            } else {
                composed.append(trimmed);
            }

            String fullText = composed.toString().trim();

            // Deictic context injection ("여기", "저기", "이 벽" etc. crosshair raycast)
            if (isAiChannel && containsDeicticWord(fullText)) {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc.crosshairTarget instanceof BlockHitResult blockHit && mc.world != null) {
                    BlockPos hitPos = blockHit.getBlockPos();
                    Direction side = blockHit.getSide();
                    String blockId = Registries.BLOCK.getId(mc.world.getBlockState(hitPos).getBlock()).toString();
                    fullText += " " + GuiText.tr("gui.ai.context.crosshair",
                        blockId, hitPos.getX(), hitPos.getY(), hitPos.getZ(), side.getName()).getString();
                }
            }
            OmniChatManager.getInstance().sendMessage(fullText);
            preservedDraft = "";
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
                    chip.renderer(EditorStyle.button());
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

    /**
     * Appends or inserts a live 3D workspace context token (e.g., selection bounds, brush material, coordinates)
     * into the active prompt input field and focuses it.
     */
    public static void appendContextToken(String token) {
        if (currentPromptField == null || token == null || token.isBlank()) return;
        String cur = currentPromptField.getText();
        String next;
        if (cur == null || cur.isEmpty()) {
            next = token;
        } else if (cur.endsWith(" ")) {
            next = cur + token;
        } else {
            next = cur + " " + token;
        }
        currentPromptField.setText(next);
        currentPromptField.setCursorToEnd(false);
        currentPromptField.setFocused(true);
    }

    private static boolean containsDeicticWord(String msg) {
        if (msg == null) return false;
        String lower = msg.toLowerCase(Locale.ROOT);
        return lower.contains("여기") || lower.contains("저기") || lower.contains("이곳")
                || lower.contains("이 벽") || lower.contains("이 바닥") || lower.contains("이 블록")
                || lower.contains("이 문") || lower.contains("이 기둥")
                || lower.contains("here") || lower.contains("there")
                || lower.contains("this block") || lower.contains("this wall")
                || lower.contains("this floor");
    }
}

