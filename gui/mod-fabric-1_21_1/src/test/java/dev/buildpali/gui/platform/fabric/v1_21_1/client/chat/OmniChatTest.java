package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.Channel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.ChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.MessageType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for OmniChat message parsing, bounded room storage, unread tracking, input history, and disconnect reset.
 */
class OmniChatTest {

    @BeforeEach
    void resetManager() {
        OmniChatManager.getInstance().resetConnectionState();
    }

    @Test
    void stripColorCodesRemovesMinecraftFormatting() {
        assertEquals("[VIP] Steve: hello", OmniChatPatternParser.stripColorCodes("§6[VIP] §aSteve§r: hello"));
        assertEquals("", OmniChatPatternParser.stripColorCodes(null));
    }

    @Test
    void parsePlayerChatExtractsTitleSenderAndBody() {
        ChatMessage msg = OmniChatPatternParser.parsePlayerChat("§6[Builder] §fAlex: build a tower", "Alex", "Steve");
        assertNotNull(msg);
        assertEquals("Alex", msg.senderName);
        assertEquals("[Builder]", msg.playerTitle);
        assertEquals("build a tower", msg.content);
        assertFalse(msg.isSelf);
    }

    @Test
    void parsePlayerChatHandlesVanillaAngleBrackets() {
        ChatMessage msg = OmniChatPatternParser.parsePlayerChat("<Steve> testing chat", "Steve", "Steve");
        assertNotNull(msg);
        assertEquals("Steve", msg.senderName);
        assertNull(msg.playerTitle);
        assertEquals("testing chat", msg.content);
        assertTrue(msg.isSelf);
    }

    @Test
    void parsePlayerChatClassifiesServerSayBroadcast() {
        ChatMessage msg = OmniChatPatternParser.parsePlayerChat("[Server] Hello from Minecraft!", null, "Steve");
        assertNotNull(msg);
        assertEquals(MessageType.SYSTEM_NOTICE, msg.type);
        assertEquals("Server", msg.senderName);
        assertEquals("Hello from Minecraft!", msg.content);
    }

    @Test
    void parseGameMessageClassifiesWhispersGroupsAndNotices() {
        var inWhisper = OmniChatPatternParser.parseGameMessage(
                "Alex whispers to you: meet at spawn", true, "Steve", OmniChatManager.GROUP_CHANNELS);
        assertNotNull(inWhisper);
        assertEquals(OmniChatPatternParser.ParsedResult.Kind.WHISPER_IN, inWhisper.kind());
        assertEquals("Alex", inWhisper.whisperTarget());
        assertEquals("meet at spawn", inWhisper.message().content);

        var guild = OmniChatPatternParser.parseGameMessage(
                "[Guild] <Alex> ready?", true, "Steve", OmniChatManager.GROUP_CHANNELS);
        assertNotNull(guild);
        assertEquals(OmniChatPatternParser.ParsedResult.Kind.GROUP, guild.kind());
        assertEquals("guild", guild.groupId());
        assertEquals("Alex", guild.message().senderName);
        assertEquals("ready?", guild.message().content);

        var aiIgnored = OmniChatPatternParser.parseGameMessage(
                "[AI] generating plan...", true, "Steve", OmniChatManager.GROUP_CHANNELS);
        assertNotNull(aiIgnored);
        assertEquals(OmniChatPatternParser.ParsedResult.Kind.IGNORED, aiIgnored.kind());
    }

    @Test
    void roomStorageCapsGlobalAndAllMessagesToPreventUnboundedGrowth() {
        OmniChatRoomStorage storage = new OmniChatRoomStorage();
        int total = OmniChatRoomStorage.MAX_ALL_MESSAGES + 50;
        for (int i = 0; i < total; i++) {
            storage.addGlobalMessage(new ChatMessage(Channel.GLOBAL, MessageType.PLAYER_CHAT, "Alex", false, "m" + i, null));
        }
        assertEquals(OmniChatRoomStorage.MAX_GLOBAL_MESSAGES, storage.getGlobalMessages().size());
        assertEquals(OmniChatRoomStorage.MAX_ALL_MESSAGES, storage.getAllMessages().size());
        assertEquals("m" + (total - 1), storage.getGlobalMessages().get(storage.getGlobalMessages().size() - 1).content);
    }

    @Test
    void inputHistoryRecallsUpAndDownAndRestoresDraft() {
        OmniChatManager chat = OmniChatManager.getInstance();
        chat.recordInputHistory("first");
        chat.recordInputHistory("second");

        assertEquals("second", chat.recallPreviousInput("typing..."));
        assertEquals("first", chat.recallPreviousInput("second"));
        assertEquals("first", chat.recallPreviousInput("first"));
        assertEquals("second", chat.recallNextInput());
        assertEquals("typing...", chat.recallNextInput());
        assertNull(chat.recallNextInput());
    }

    @Test
    void resetConnectionStateClearsTransientMessagesUnreadAndRoomSelection() {
        OmniChatManager chat = OmniChatManager.getInstance();
        chat.onReceiveGameMessage("Alex whispers to you: hi", true);
        assertEquals(1, chat.getTotalUnreadWhispers());

        chat.setActiveChannel(Channel.WHISPER);
        chat.setSelectedWhisperPlayer("Alex");
        assertEquals(0, chat.getTotalUnreadWhispers());

        chat.resetConnectionState();
        assertEquals(Channel.AI, chat.getActiveChannel());
        assertNull(chat.getSelectedWhisperPlayer());
        assertNull(chat.getSelectedGroupId());
        assertTrue(chat.getAllMessages().isEmpty());
        assertTrue(chat.getWhisperRooms().isEmpty());
    }
}
