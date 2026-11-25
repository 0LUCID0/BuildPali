package dev.buildpali.ai.platform.fabric.v1_21_1.network;

import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Reflection bridge to {@code AiChatPackets} in {@code buildpali-core}.
 * Keeps {@code buildpali-ai} compile-isolated from {@code core:mod-fabric} while emitting
 * structured S2C AI turn events instead of scraping vanilla chat lines.
 */
public final class AiChatEventBridge {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-ai");
    private static final String PACKETS_CLASS =
            "dev.buildpali.core.platform.fabric.v1_21_1.network.AiChatPackets";

    public static final String KIND_STATUS = "status";
    public static final String KIND_REPLY = "reply";
    public static final String KIND_PROGRESS = "progress";
    public static final String KIND_DONE = "done";
    public static final String KIND_ERROR = "error";

    private static volatile boolean resolved = false;
    private static Method canSendMethod;
    private static Method sendMethod;

    private AiChatEventBridge() {}

    public static String newTurnId() {
        return "t_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    public static boolean supportsStructured(ServerPlayerEntity player) {
        if (player == null) return false;
        ensureResolved();
        if (canSendMethod == null) return false;
        try {
            return Boolean.TRUE.equals(canSendMethod.invoke(null, player));
        } catch (Throwable t) {
            return false;
        }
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
        ensureResolved();
        if (sendMethod == null) {
            return false;
        }
        try {
            Object ok = sendMethod.invoke(
                    null,
                    player,
                    turnId,
                    kind == null ? KIND_STATUS : kind,
                    text == null ? "" : text,
                    commands == null ? Collections.emptyList() : commands,
                    current,
                    total,
                    pendingApproval,
                    jobId == null ? "" : jobId
            );
            return Boolean.TRUE.equals(ok);
        } catch (Throwable t) {
            LOG.debug("Failed to forward structured AI chat event ({})", kind, t);
            return false;
        }
    }

    private static void ensureResolved() {
        if (resolved) return;
        synchronized (AiChatEventBridge.class) {
            if (resolved) return;
            try {
                Class<?> c = Class.forName(PACKETS_CLASS);
                canSendMethod = c.getMethod("canSend", ServerPlayerEntity.class);
                sendMethod = c.getMethod(
                        "send",
                        ServerPlayerEntity.class,
                        String.class,
                        String.class,
                        String.class,
                        List.class,
                        int.class,
                        int.class,
                        boolean.class,
                        String.class
                );
            } catch (Throwable t) {
                LOG.debug("AiChatPackets unavailable; using chat fallback ({})", t.toString());
                canSendMethod = null;
                sendMethod = null;
            }
            resolved = true;
        }
    }
}
