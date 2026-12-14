package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import dev.buildpali.core.logic.command.form.CommandGrammar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Separates human-readable LLM prose/summaries from executable commands and tool-call JSON
 * so the AI chat panel shows natural replies instead of raw command or JSON dumps.
 */
public final class AiReplySanitizer {

    private static final Pattern NEWLINE_PATTERN = Pattern.compile("\\r?\\n");
    private static final Pattern MULTI_BLANK_LINES = Pattern.compile("\\n{3,}");

    private static final Set<String> FALLBACK_BP_SUBCOMMANDS = Set.of(
        "shape", "edit", "sel", "selection", "clip", "clipboard",
        "gen", "generate", "terrain", "brush", "br", "util",
        "history", "mask", "gmask", "alias", "schem", "schematic", "sys", "system", "nav", "navigate", "near", "tool", "macro",
        "perf", "world", "pos1", "pos2", "undo", "redo", "noop"
    );

    private AiReplySanitizer() {}

    /**
     * Strips fenced tool-call JSON blocks, fenced command blocks, and standalone executable
     * command lines from a raw LLM response, preserving any natural-language prose/summary.
     */
    public static String extractProse(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String structuredSummary = CommandGrammar.parseStructuredSummary(raw);
        if (structuredSummary != null) {
            return structuredSummary;
        }

        String[] lines = NEWLINE_PATTERN.split(raw, -1);
        List<String> outLines = new ArrayList<>();

        boolean inFence = false;
        String fenceLang = "";
        List<String> fenceBody = new ArrayList<>();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) {
                if (!inFence) {
                    inFence = true;
                    fenceLang = trimmed.substring(3).trim().toLowerCase(Locale.ROOT);
                    fenceBody.clear();
                } else {
                    flushFence(fenceLang, fenceBody, outLines);
                    inFence = false;
                    fenceLang = "";
                    fenceBody.clear();
                }
                continue;
            }

            if (inFence) {
                fenceBody.add(line);
                continue;
            }

            if (isRawToolJsonLine(trimmed) || isCommandLine(trimmed)) {
                continue;
            }
            outLines.add(line);
        }

        if (inFence) {
            flushFence(fenceLang, fenceBody, outLines);
        }

        String joined = String.join("\n", outLines).trim();
        if (joined.isEmpty()) {
            return "";
        }
        return MULTI_BLANK_LINES.matcher(joined).replaceAll("\n\n").trim();
    }

    private static void flushFence(String fenceLang, List<String> fenceBody, List<String> outLines) {
        String joined = String.join("\n", fenceBody).trim();
        if (joined.isEmpty()) {
            return;
        }
        if (looksLikeToolJsonBlock(fenceLang, joined)) {
            return;
        }
        boolean anyNonBlank = false;
        boolean allCommands = true;
        for (String bodyLine : fenceBody) {
            String t = bodyLine.trim();
            if (t.isEmpty()) continue;
            anyNonBlank = true;
            if (!isCommandLine(t)) {
                allCommands = false;
                break;
            }
        }
        if (anyNonBlank && allCommands) {
            return;
        }
        if (!fenceLang.isEmpty()) {
            outLines.add("```" + fenceLang);
        } else {
            outLines.add("```");
        }
        outLines.addAll(fenceBody);
        outLines.add("```");
    }

    private static boolean looksLikeToolJsonBlock(String fenceLang, String body) {
        String lower = body.toLowerCase(Locale.ROOT);
        if ((lower.contains("\"tool\"") && lower.contains("\"parameters\""))
                || (lower.contains("\"function\"") && lower.contains("\"arguments\""))) {
            return true;
        }
        return "json".equals(fenceLang) && lower.startsWith("{") && lower.contains("\"tool\"");
    }

    private static boolean isRawToolJsonLine(String trimmed) {
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            return false;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return lower.contains("\"tool\"") && lower.contains("\"parameters\"");
    }

    static boolean isCommandLine(String line) {
        if (line == null) return false;
        String t = line.trim();
        if (t.isEmpty()) return false;

        if (t.startsWith("- ") || t.startsWith("* ")) {
            t = t.substring(2).trim();
        } else if (t.startsWith("-") || t.startsWith("*")) {
            // Only strip bullet marker if followed by an actual command prefix
            String rest = t.substring(1).trim();
            if (startsWithCommandPrefix(rest)) {
                t = rest;
            }
        }
        if (t.startsWith("`") && t.endsWith("`") && t.length() > 2) {
            t = t.substring(1, t.length() - 1).trim();
        }
        if (t.isEmpty()) return false;

        String lower = t.toLowerCase(Locale.ROOT);
        if (lower.startsWith("@offset ")) {
            return true;
        }
        if (lower.equals("noop") || lower.equals("bp noop") || lower.equals("/bp noop")) {
            return true;
        }
        if (lower.startsWith("/")) {
            String noSlash = lower.substring(1).trim();
            return startsWithExecutableVerb(noSlash);
        }
        return startsWithExecutableVerb(lower);
    }

    private static boolean startsWithCommandPrefix(String restLowerOrRaw) {
        String lower = restLowerOrRaw.toLowerCase(Locale.ROOT);
        if (lower.startsWith("@offset ") || lower.startsWith("/")) {
            return true;
        }
        return startsWithExecutableVerb(lower);
    }

    private static boolean startsWithExecutableVerb(String lower) {
        if (lower.startsWith("setblock ")
                || lower.startsWith("fill ")
                || lower.startsWith("clone ")
                || lower.startsWith("execute ")
                || lower.startsWith("summon ")
                || lower.startsWith("particle ")
                || lower.startsWith("playsound ")
                || lower.startsWith("tellraw ")) {
            return true;
        }
        if (lower.startsWith("bp ") || lower.equals("bp")) {
            if (lower.equals("bp")) return false;
            String sub = lower.substring(3).trim();
            int sp = sub.indexOf(' ');
            String head = sp >= 0 ? sub.substring(0, sp) : sub;
            Set<String> learned = BpCommandSet.snapshot();
            if (!learned.isEmpty()) {
                return learned.contains(head) || FALLBACK_BP_SUBCOMMANDS.contains(head);
            }
            return FALLBACK_BP_SUBCOMMANDS.contains(head);
        }
        return false;
    }
}
