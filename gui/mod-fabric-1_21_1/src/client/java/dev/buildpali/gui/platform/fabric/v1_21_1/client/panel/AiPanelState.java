package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import java.util.ArrayList;
import java.util.List;

/**
 * AI Assistant chat and prompt editing state.
 */
public class AiPanelState {
    private static AiPanelState INSTANCE;

    public static AiPanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new AiPanelState();
        }
        return INSTANCE;
    }

    public String  aiPrompt         = "";
    public String  aiStatus         = "Idle";
    public boolean aiPromptFocused  = false;
    public int     aiCursorPos      = 0;
    public int     aiSelectionStart = -1;
    public int     aiSelectionEnd   = -1;

    public List<AiChatMessage> aiChatHistory = new ArrayList<>();
    public int aiChatScrollOffset = 0;

    public static class AiChatMessage {
        public String role;
        public String text;
        public long timestamp;

        public AiChatMessage(String role, String text) {
            this.role = role;
            this.text = text;
            this.timestamp = System.currentTimeMillis();
        }
    }
}
