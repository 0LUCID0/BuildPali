package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure turn-state reducer for AI chat cards.
 * Keeps structured S2C events bound to a single turn card in-place and deduplicates
 * legacy fallback chat lines when connected to older servers.
 */
public final class AiChatTurnReducer {

    private static final Pattern COLOR_CODE = Pattern.compile("§[0-9a-fklmnorA-FK-NOR]");
    private static final Pattern LEADING_AI_BADGE = Pattern.compile("^(?:\\[(?:AI|BP)\\]\\s*)+", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEGACY_STEP_PREFIX = Pattern.compile("^\\(\\d+/\\d+\\)\\s+.*");

    public record ReductionResult(
            List<AiChatMessage> messages,
            boolean stillProcessing,
            boolean shouldPersist,
            List<String> previewCommands
    ) {}

    private AiChatTurnReducer() {}

    public static ReductionResult applyStructuredEvent(List<AiChatMessage> existing,
                                                       String turnId,
                                                       String kind,
                                                       String text,
                                                       List<String> commands,
                                                       int current,
                                                       int total,
                                                       boolean pendingApproval,
                                                       String jobId) {
        List<AiChatMessage> list = existing != null ? new ArrayList<>(existing) : new ArrayList<>();
        String normalizedKind = kind == null ? "status" : kind.trim().toLowerCase(Locale.ROOT);
        int targetIdx = findTargetAssistantIndex(list, turnId);
        AiChatMessage prev = targetIdx >= 0 ? list.get(targetIdx) : null;

        String resolvedTurnId = nonBlank(turnId) ? turnId : (prev != null ? prev.turnId : null);
        String resolvedStyle = prev != null ? prev.styleTag : null;
        String resolvedTimestamp = prev != null ? prev.timestamp : null;
        String resolvedJobId = nonBlank(jobId) ? jobId : (prev != null ? prev.jobId : null);
        List<String> prevCmds = prev != null && prev.commands != null ? prev.commands : Collections.emptyList();

        boolean stillProcessing = false;
        boolean shouldPersist = false;
        List<String> previewCommands = Collections.emptyList();
        AiChatMessage next;

        switch (normalizedKind) {
            case "status" -> {
                String cleanStatus = cleanUiText(text);
                boolean keepThinking = prev == null || prev.isThinking;
                String content = prev != null && prev.content != null ? prev.content : "";
                next = AiChatMessage.assistantTurn(
                        resolvedTurnId, content, resolvedStyle, prevCmds, keepThinking,
                        resolvedJobId, resolvedTimestamp, cleanStatus,
                        prev != null ? prev.progressCurrent : 0,
                        prev != null ? prev.progressTotal : 0,
                        false,
                        prev != null && prev.pendingApproval
                );
                stillProcessing = true;
            }
            case "reply" -> {
                String replyText = cleanReplyText(text);
                List<String> nextCmds = commands != null && !commands.isEmpty() ? List.copyOf(commands) : Collections.emptyList();
                int nextTotal = !nextCmds.isEmpty() ? nextCmds.size() : (total > 0 ? total : 0);
                next = AiChatMessage.assistantTurn(
                        resolvedTurnId, replyText, resolvedStyle, nextCmds, false,
                        resolvedJobId, resolvedTimestamp, null,
                        0, nextTotal, false, pendingApproval
                );
                stillProcessing = !nextCmds.isEmpty() && !pendingApproval;
                shouldPersist = true;
                previewCommands = nextCmds;
            }
            case "progress" -> {
                String stepStatus = cleanUiText(text);
                String content = prev != null && prev.content != null ? prev.content : "";
                int safeTotal = Math.max(0, total > 0 ? total : (prev != null ? prev.progressTotal : 0));
                int safeCurrent = Math.max(0, safeTotal > 0 ? Math.min(current, safeTotal) : current);
                next = AiChatMessage.assistantTurn(
                        resolvedTurnId, content, resolvedStyle, prevCmds, false,
                        resolvedJobId, resolvedTimestamp, stepStatus,
                        safeCurrent, safeTotal, false, false
                );
                stillProcessing = safeTotal <= 0 || safeCurrent < safeTotal;
            }
            case "done" -> {
                String summary = cleanUiText(text);
                String content = prev != null && prev.content != null ? prev.content : "";
                int safeTotal = Math.max(0, total);
                int safeCurrent = safeTotal > 0 ? Math.max(0, Math.min(current, safeTotal)) : Math.max(0, current);
                next = AiChatMessage.assistantTurn(
                        resolvedTurnId, content, resolvedStyle, prevCmds, false,
                        resolvedJobId, resolvedTimestamp, summary,
                        safeCurrent, safeTotal, false, false
                );
                stillProcessing = false;
                shouldPersist = true;
            }
            case "error" -> {
                String errMsg = cleanUiText(text);
                boolean hasBuiltContent = prev != null && !prev.isThinking
                        && prev.content != null && !prev.content.isBlank() && !prevCmds.isEmpty();
                if (hasBuiltContent) {
                    next = AiChatMessage.assistantTurn(
                            resolvedTurnId, prev.content, resolvedStyle, prevCmds, false,
                            resolvedJobId, resolvedTimestamp, errMsg,
                            prev.progressCurrent, prev.progressTotal, true, false
                    );
                } else {
                    next = AiChatMessage.assistantTurn(
                            resolvedTurnId, errMsg, resolvedStyle, Collections.emptyList(), false,
                            resolvedJobId, resolvedTimestamp, null,
                            0, 0, true, false
                    );
                }
                stillProcessing = false;
                shouldPersist = true;
            }
            default -> {
                return new ReductionResult(list, false, false, Collections.emptyList());
            }
        }

        if (targetIdx >= 0) {
            list.set(targetIdx, next);
        } else {
            list.add(next);
        }
        return new ReductionResult(list, stillProcessing, shouldPersist, previewCommands);
    }

    public static ReductionResult applyLegacyServerLine(List<AiChatMessage> existing, String rawLine) {
        List<AiChatMessage> list = existing != null ? new ArrayList<>(existing) : new ArrayList<>();
        if (rawLine == null || rawLine.isBlank()) {
            return new ReductionResult(list, false, false, Collections.emptyList());
        }
        String noColor = COLOR_CODE.matcher(rawLine).replaceAll("").trim();
        if (noColor.isEmpty() || containsOverlayBarGlyph(noColor)) {
            return new ReductionResult(list, false, false, Collections.emptyList());
        }

        String body = LEADING_AI_BADGE.matcher(noColor).replaceFirst("").trim();
        if (body.isEmpty()) {
            return new ReductionResult(list, false, false, Collections.emptyList());
        }

        int lastIdx = list.size() - 1;
        AiChatMessage last = lastIdx >= 0 ? list.get(lastIdx) : null;

        if (last != null && last.role == AiChatMessage.Role.ASSISTANT) {
            if (body.equals(last.content) || noColor.equals(last.content) || body.equals(last.statusText)) {
                return new ReductionResult(list, last.isThinking, false, Collections.emptyList());
            }
        }

        String extractedCmd = extractCommandCandidate(body);
        if (extractedCmd != null) {
            if (last != null && last.role == AiChatMessage.Role.ASSISTANT) {
                List<String> baseCmds = last.commands != null ? last.commands : Collections.emptyList();
                if (!baseCmds.contains(extractedCmd)) {
                    List<String> merged = new ArrayList<>(baseCmds);
                    merged.add(extractedCmd);
                    AiChatMessage updated = AiChatMessage.assistantTurn(
                            last.turnId,
                            last.isThinking ? "" : last.content,
                            last.styleTag,
                            merged,
                            false,
                            last.jobId,
                            last.timestamp,
                            last.statusText,
                            last.progressCurrent,
                            merged.size(),
                            last.isError,
                            last.pendingApproval
                    );
                    list.set(lastIdx, updated);
                    return new ReductionResult(list, false, true, merged);
                }
                return new ReductionResult(list, false, false, Collections.emptyList());
            }
            List<String> singleCmd = Collections.singletonList(extractedCmd);
            list.add(AiChatMessage.assistant("", singleCmd));
            return new ReductionResult(list, false, true, singleCmd);
        }

        if (isLegacyStatusLine(body)) {
            if (last != null && last.role == AiChatMessage.Role.ASSISTANT) {
                AiChatMessage updated = AiChatMessage.assistantTurn(
                        last.turnId, last.content, last.styleTag,
                        last.commands, last.isThinking, last.jobId, last.timestamp,
                        body, last.progressCurrent, last.progressTotal, false, last.pendingApproval
                );
                list.set(lastIdx, updated);
                return new ReductionResult(list, last.isThinking, false, Collections.emptyList());
            }
            return new ReductionResult(list, false, false, Collections.emptyList());
        }

        if (last != null && last.role == AiChatMessage.Role.ASSISTANT) {
            if (last.isThinking) {
                AiChatMessage replaced = AiChatMessage.assistantTurn(
                        last.turnId, body, last.styleTag, last.commands, false,
                        last.jobId, last.timestamp, null, 0, 0, false, false
                );
                list.set(lastIdx, replaced);
                return new ReductionResult(list, false, true, Collections.emptyList());
            }
            if (!last.hasCommands() && last.content != null && !last.content.isBlank()) {
                AiChatMessage appended = AiChatMessage.assistantTurn(
                        last.turnId, last.content + "\n" + body, last.styleTag, last.commands, false,
                        last.jobId, last.timestamp, last.statusText,
                        last.progressCurrent, last.progressTotal, last.isError, last.pendingApproval
                );
                list.set(lastIdx, appended);
                return new ReductionResult(list, false, true, Collections.emptyList());
            }
        }

        list.add(AiChatMessage.assistant(body));
        return new ReductionResult(list, false, true, Collections.emptyList());
    }

    public static List<AiChatMessage> clearStaleThinking(List<AiChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return Collections.emptyList();
        }
        boolean changed = false;
        List<AiChatMessage> out = new ArrayList<>(messages.size());
        for (AiChatMessage m : messages) {
            if (m != null && m.isThinking) {
                changed = true;
                out.add(AiChatMessage.assistantTurn(
                        m.turnId, m.content, m.styleTag, m.commands, false,
                        m.jobId, m.timestamp, m.statusText,
                        m.progressCurrent, m.progressTotal, m.isError, m.pendingApproval
                ));
            } else if (m != null) {
                out.add(m);
            }
        }
        return changed ? out : messages;
    }

    public static String extractCommandCandidate(String line) {
        if (line == null || line.isBlank()) return null;
        String t = line.trim();
        if (t.startsWith("Next command:") || t.startsWith("다음 명령:") || t.startsWith("다음 명령어:")) {
            int colon = t.indexOf(':');
            if (colon >= 0) t = t.substring(colon + 1).trim();
        }
        String lower = t.toLowerCase(Locale.ROOT);
        if (lower.startsWith("@offset ") || lower.startsWith("/bp ") || lower.startsWith("bp generate ")
                || lower.startsWith("bp edit ") || lower.startsWith("bp generate ") || lower.startsWith("/setblock ")
                || lower.startsWith("/fill ") || lower.startsWith("setblock ") || lower.startsWith("fill ")) {
            return t.startsWith("/") ? t.substring(1).trim() : t;
        }
        return null;
    }

    private static int findTargetAssistantIndex(List<AiChatMessage> list, String turnId) {
        if (nonBlank(turnId)) {
            for (int i = list.size() - 1; i >= 0; i--) {
                AiChatMessage m = list.get(i);
                if (m.role == AiChatMessage.Role.ASSISTANT && turnId.equals(m.turnId)) {
                    return i;
                }
            }
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            AiChatMessage m = list.get(i);
            if (m.role == AiChatMessage.Role.USER) {
                break;
            }
            if (m.role == AiChatMessage.Role.ASSISTANT && m.isThinking
                    && (!nonBlank(m.turnId) || m.turnId.startsWith("pending_"))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean containsOverlayBarGlyph(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == 0x2588) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLegacyStatusLine(String body) {
        if (LEGACY_STEP_PREFIX.matcher(body).matches()) {
            return true;
        }
        return body.startsWith("기준 좌표 설정:")
                || body.startsWith("Anchor set:")
                || body.startsWith("에이전트가 건축 계획을")
                || body.startsWith("Agent is planning")
                || body.startsWith("대화 중")
                || body.startsWith("Chatting")
                || body.startsWith("기준점 좌표 적용:")
                || body.startsWith("Anchor coordinates applied:")
                || body.startsWith("조명과 중력을 업데이트")
                || body.startsWith("Updating lighting")
                || body.startsWith("업데이트 완료")
                || body.startsWith("Update complete")
                || body.startsWith("이 명령어를 실행할까요")
                || body.startsWith("Do you want to run this command")
                || body.startsWith("승인: /bp ai approve")
                || body.startsWith("Approve: /bp ai approve")
                || body.startsWith("건축 완료:")
                || body.startsWith("Build finished:");
    }

    private static String cleanUiText(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String noColor = COLOR_CODE.matcher(raw).replaceAll("").trim();
        return LEADING_AI_BADGE.matcher(noColor).replaceFirst("").trim();
    }

    private static String cleanReplyText(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String noColor = COLOR_CODE.matcher(raw).replaceAll("").trim();
        return LEADING_AI_BADGE.matcher(noColor).replaceFirst("").trim();
    }

    private static boolean nonBlank(String s) {
        return s != null && !s.isBlank();
    }
}
