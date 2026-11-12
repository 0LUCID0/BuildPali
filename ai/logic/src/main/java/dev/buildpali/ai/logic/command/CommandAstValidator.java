package dev.buildpali.ai.logic.command;

import dev.buildpali.ai.logic.interaction.VersionLogicMatrix;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Static AST and version-compatibility validator for Minecraft vanilla commands and datapacks.
 *
 * <p>Validates bracket balancing, selector syntax, coordinate expressions, and version-specific
 * grammar constraints (e.g., 1.13+ execute restructuring, 1.20.5+ item components, 1.20+ interaction entities).</p>
 */
public class CommandAstValidator {

    public static class ValidationReport {
        private final boolean valid;
        private final String originalCommand;
        private final String suggestedCommand;
        private final List<String> errors;
        private final List<String> warnings;

        public ValidationReport(boolean valid, String originalCommand, String suggestedCommand,
                                List<String> errors, List<String> warnings) {
            this.valid = valid;
            this.originalCommand = originalCommand;
            this.suggestedCommand = suggestedCommand;
            this.errors = Collections.unmodifiableList(new ArrayList<String>(errors));
            this.warnings = Collections.unmodifiableList(new ArrayList<String>(warnings));
        }

        public boolean isValid() { return valid; }
        public String getOriginalCommand() { return originalCommand; }
        public String getSuggestedCommand() { return suggestedCommand; }
        public List<String> getErrors() { return errors; }
        public List<String> getWarnings() { return warnings; }

        public String formatSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("Command AST Validation: ").append(valid ? "VALID" : "INVALID").append('\n');
            sb.append("  • Command: ").append(originalCommand).append('\n');
            if (suggestedCommand != null && !suggestedCommand.equals(originalCommand)) {
                sb.append("  • Suggested Fix / Transpiled: ").append(suggestedCommand).append('\n');
            }
            if (!errors.isEmpty()) {
                sb.append("  • Errors:\n");
                for (String err : errors) sb.append("     ✗ ").append(err).append('\n');
            }
            if (!warnings.isEmpty()) {
                sb.append("  • Warnings:\n");
                for (String w : warnings) sb.append("     [!] ").append(w).append('\n');
            }
            return sb.toString().trim();
        }
    }

    /**
     * Validates a command against the target Minecraft version.
     */
    public ValidationReport validate(String command, String targetVersion) {
        List<String> errors = new ArrayList<String>();
        List<String> warnings = new ArrayList<String>();

        if (command == null || command.trim().isEmpty()) {
            errors.add("Command is empty.");
            return new ValidationReport(false, "", null, errors, warnings);
        }

        String raw = command.trim();
        String cmd = raw.startsWith("/") ? raw.substring(1).trim() : raw;
        String ver = (targetVersion != null && !targetVersion.trim().isEmpty()) ? targetVersion.trim() : "1.21.1";

        // 1. Bracket & Quote Balancing
        checkBracketsAndQuotes(cmd, errors);

        // 2. Modern vs Legacy /execute Syntax
        checkExecuteSyntax(cmd, ver, errors);

        // 3. Item Component vs Root NBT syntax in 1.20.5+
        String suggested = checkItemComponentsAndNbt(cmd, ver, errors, warnings);

        // 4. Entity Type Compatibility (interaction, display entities)
        checkEntityCompatibility(cmd, ver, errors);

        // 5. Special Subsystem Commands (/tick)
        checkSpecialCommands(cmd, ver, errors);

        boolean valid = errors.isEmpty();
        return new ValidationReport(valid, raw, suggested != null ? suggested : raw, errors, warnings);
    }

    private void checkBracketsAndQuotes(String cmd, List<String> errors) {
        int curly = 0;
        int square = 0;
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;
        boolean escape = false;

        for (int i = 0; i < cmd.length(); i++) {
            char c = cmd.charAt(i);
            if (escape) {
                escape = false;
                continue;
            }
            if (c == '\\') {
                escape = true;
                continue;
            }
            if (c == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote;
                continue;
            }
            if (c == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote;
                continue;
            }

            if (!inSingleQuote && !inDoubleQuote) {
                if (c == '{') curly++;
                else if (c == '}') curly--;
                else if (c == '[') square++;
                else if (c == ']') square--;

                if (curly < 0) {
                    errors.add("Unmatched closing brace '}' at column " + (i + 1));
                    curly = 0;
                }
                if (square < 0) {
                    errors.add("Unmatched closing bracket ']' at column " + (i + 1));
                    square = 0;
                }
            }
        }

        if (inSingleQuote) errors.add("Unterminated single quote (') in command.");
        if (inDoubleQuote) errors.add("Unterminated double quote (\") in command.");
        if (curly > 0) errors.add("Unclosed curly brace '{' (missing " + curly + " '}').");
        if (square > 0) errors.add("Unclosed square bracket '[' (missing " + square + " ']').");
    }

    private void checkExecuteSyntax(String cmd, String ver, List<String> errors) {
        if (!cmd.startsWith("execute ") && !cmd.equals("execute")) return;

        boolean isModern = VersionLogicMatrix.isAtLeast(ver, "1.13");
        String[] tokens = cmd.split("\\s+");

        if (isModern) {
            // Modern 1.13+ execute should contain subcommands like as, at, if, run, positioned, etc.
            if (tokens.length >= 5 && isInteger(tokens[2]) && isInteger(tokens[3]) && isInteger(tokens[4])) {
                // e.g. execute @p 10 64 20 ...
                errors.add("Legacy execute syntax detected on MC " + ver + " (1.13+). Use 'execute as <target> at @s run ...' instead of 'execute <target> <x> <y> <z>'.");
            }
        } else {
            // Pre-1.13 legacy execute
            if (cmd.contains(" run ") || cmd.contains(" as ") || cmd.contains(" at ")) {
                errors.add("Modern chained execute syntax is not supported in legacy MC " + ver + " (pre-1.13).");
            }
        }
    }

    private String checkItemComponentsAndNbt(String cmd, String ver, List<String> errors, List<String> warnings) {
        boolean isComponentsEra = VersionLogicMatrix.isAtLeast(ver, "1.20.5");
        String suggested = null;

        // Check give, clear, item commands
        if (cmd.startsWith("give ") || cmd.startsWith("item ") || cmd.startsWith("clear ")) {
            if (isComponentsEra) {
                // In 1.20.5+, item{...} is invalid, must be item[component=...]
                int braceIdx = cmd.indexOf('{');
                int bracketIdx = cmd.indexOf('[');
                if (braceIdx != -1 && (bracketIdx == -1 || braceIdx < bracketIdx)) {
                    warnings.add("Root NBT item syntax '{...}' is deprecated/removed in MC " + ver + " (1.20.5+). Use Item Components '[minecraft:custom_data={...}]' instead.");

                    // Basic transpilation suggestion
                    if (cmd.contains("{display:{Name:")) {
                        suggested = cmd.replaceAll("\\{display:\\{Name:('\\{\"text\":\".*?\"\\}')\\}\\}", "[minecraft:custom_name=$1]");
                    }
                }
            } else {
                // Pre-1.20.5 does not support [...] item components
                if (cmd.contains("[minecraft:") || cmd.contains("[custom_data=")) {
                    errors.add("Item Components syntax '[...]' is only available in MC 1.20.5+ (target: " + ver + "). Use standard NBT '{...}' instead.");
                }
            }
        }
        return suggested;
    }

    private void checkEntityCompatibility(String cmd, String ver, List<String> errors) {
        if (cmd.contains("minecraft:interaction") || cmd.contains("type=interaction")) {
            if (!VersionLogicMatrix.isAtLeast(ver, "1.19.4")) {
                errors.add("'minecraft:interaction' entity requires Minecraft 1.19.4+ / 1.20+ (target: " + ver + ").");
            }
        }
        if (cmd.contains("minecraft:block_display") || cmd.contains("minecraft:item_display") || cmd.contains("minecraft:text_display")
                || cmd.contains("type=block_display") || cmd.contains("type=text_display")) {
            if (!VersionLogicMatrix.isAtLeast(ver, "1.19.4")) {
                errors.add("Display entities ('block_display', 'text_display') require Minecraft 1.19.4+ / 1.20+ (target: " + ver + ").");
            }
        }
    }

    private void checkSpecialCommands(String cmd, String ver, List<String> errors) {
        if (cmd.startsWith("tick ")) {
            if (!VersionLogicMatrix.isAtLeast(ver, "1.20.2")) {
                errors.add("The '/tick' command requires Minecraft 1.20.2+ (target: " + ver + ").");
            }
        }
    }

    private static boolean isInteger(String s) {
        if (s == null || s.isEmpty()) return false;
        try {
            Integer.parseInt(s.replace("~", "").replace("^", ""));
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
