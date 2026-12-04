/**
 * The editor's unified chat: routes typed lines, sorts incoming chat into rooms, tracks unread state, completes commands.
 * <p>Typed lines go to commands, the AI session, whispers or group rooms. Client-side only; server chat delivery is unchanged.
 * <p>Entry points: {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager}, {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatDispatcher}, {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatReceiver}.
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;
