package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiModelMissingException;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiServerException;
import dev.buildpali.api.command.syntax.CommandValidation;
import net.minecraft.text.Text;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/** Says in the player's language why an AI request or command failed, instead of the exception's own English text. */
public final class AiErrorText {

    private static final int MAX_DETAIL = 200;

    private AiErrorText() {}

    /** Why {@code failure} happened; an unknown kind keeps its own message, or its type's name when it has none. */
    public static Text of(Throwable failure) {
        Throwable cause = failure;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException) && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof AiServerException server) return ofStatus(server);
        if (cause instanceof AiModelMissingException missing) return ofMissing(missing);
        for (Throwable t = cause; t != null; t = t.getCause()) {
            if (t instanceof HttpTimeoutException) return LocalizationService.translated("ai.error.timeout");
            if (t instanceof ConnectException || t instanceof UnknownHostException || t instanceof UnresolvedAddressException) {
                return LocalizationService.translated("ai.error.unreachable");
            }
        }
        if (cause == null) return LocalizationService.translated("ai.error.unknown", "?");
        String message = cause.getMessage();
        return message == null || message.isBlank()
            ? LocalizationService.translated("ai.error.unknown", cause.getClass().getSimpleName()) : Text.literal(message);
    }

    /** Why {@code refused} cannot run: where, what may stand there and an example, each only when known. */
    public static Text of(CommandValidation.Result refused) {
        var text = refused.message.isEmpty() ? LocalizationService.translated("ai.error.command") : Text.literal(refused.message);
        if (refused.position >= 0) text.append(LocalizationService.translated("ai.error.command.at", refused.position + 1));
        if (!refused.expected.isEmpty()) {
            text.append(LocalizationService.translated("ai.error.command.expected",
                String.join(", ", refused.expected.subList(0, Math.min(8, refused.expected.size())))));
        }
        if (!refused.example.isEmpty()) text.append(LocalizationService.translated("ai.error.command.example", refused.example));
        return text;
    }

    private static Text ofMissing(AiModelMissingException missing) {
        if (!missing.local()) return LocalizationService.translated("ai.error.no_model.cloud");
        return missing.installed().isEmpty() ? LocalizationService.translated("ai.error.no_model.local_none")
            : LocalizationService.translated("ai.error.no_model.local", String.join(", ", missing.installed()));
    }

    private static Text ofStatus(AiServerException server) {
        String said = server.said().strip();
        if (said.length() > MAX_DETAIL) said = said.substring(0, MAX_DETAIL) + "...";
        String key = switch (server.status()) {
            case 401, 403 -> "ai.error.denied";
            case 404 -> "ai.error.not_found";
            case 429 -> "ai.error.limit";
            default -> server.status() >= 500 ? "ai.error.server" : "ai.error.request";
        };
        return LocalizationService.translated(key, server.status(), said);
    }
}
