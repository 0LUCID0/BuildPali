package dev.buildpali.ai.platform.fabric.v1_21_1.network;

import dev.buildpali.core.platform.fabric.v1_21_1.network.AiChatPackets;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Sends the steps of an AI turn (status, reply, progress, done, error) to a player's editor as structured events, so that
 * it need not read them out of the chat.
 */
public final class AiChatEventBridge {

    public static final String KIND_STATUS = "status";
    public static final String KIND_REPLY = "reply";
    public static final String KIND_PROGRESS = "progress";
    public static final String KIND_DONE = "done";
    public static final String KIND_ERROR = "error";

    private AiChatEventBridge() {}

    public static String newTurnId() {
        return "t_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    public static boolean supportsStructured(ServerPlayerEntity player) {
        return AiChatPackets.canSend(player);
    }

    public static boolean sendStatus(ServerPlayerEntity player, String turnId, String statusText) {
        return sendRaw(player, turnId, KIND_STATUS, statusText, Collections.emptyList(), 0, 0, false, "");
    }

    public static boolean sendReply(ServerPlayerEntity player,
                                    String turnId,
                                    String replyText,
                                    List<String> commands,
                                    boolean pendingApproval,
                                    String jobId) {
        List<String> safeCmds = commands != null ? commands : Collections.emptyList();
        return sendRaw(player, turnId, KIND_REPLY, replyText, safeCmds, 0, safeCmds.size(), pendingApproval, jobId);
    }

    public static boolean sendProgress(ServerPlayerEntity player,
                                       String turnId,
                                       int current,
                                       int total,
                                       String stepText) {
        return sendRaw(player, turnId, KIND_PROGRESS, stepText, Collections.emptyList(), current, total, false, "");
    }

    public static boolean sendDone(ServerPlayerEntity player,
                                   String turnId,
                                   int succeeded,
                                   int total,
                                   String summaryText) {
        return sendRaw(player, turnId, KIND_DONE, summaryText, Collections.emptyList(), succeeded, total, false, "");
    }

    public static boolean sendError(ServerPlayerEntity player, String turnId, String errorText) {
        return sendRaw(player, turnId, KIND_ERROR, errorText, Collections.emptyList(), 0, 0, false, "");
    }

    private static boolean sendRaw(ServerPlayerEntity player,
                                   String turnId,
                                   String kind,
                                   String text,
                                   List<String> commands,
                                   int current,
                                   int total,
                                   boolean pendingApproval,
                                   String jobId) {
        if (player == null || turnId == null || turnId.isBlank()) {
            return false;
        }
        return AiChatPackets.send(player, turnId, kind == null ? KIND_STATUS : kind, text == null ? "" : text,
            commands == null ? Collections.emptyList() : commands, current, total, pendingApproval, jobId == null ? "" : jobId);
    }
}
