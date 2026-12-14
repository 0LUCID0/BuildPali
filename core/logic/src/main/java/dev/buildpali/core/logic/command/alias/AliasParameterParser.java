package dev.buildpali.core.logic.command.alias;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Locale;

/**
 * Handles parsing, validation, and substitution of alias parameter templates.
 */
public final class AliasParameterParser {

    public static final Set<String> BUILT_IN_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "int", "integer", "i",
        "double", "float", "d", "f",
        "bool", "boolean", "b",
        "pattern", "block", "p",
        "player", "pl",
        "word", "w",
        "string", "str", "s",
        "wemask", "wepattern", "weexpr", "rest"
    )));

    public static final Pattern PARAM_PATTERN = Pattern.compile("\\{([^}]+)\\}");
    public static final Pattern TYPED_PARAM_PATTERN = Pattern.compile("^([^:=]+)(?::([^=]+))?(?:=(.+))?$");
    public static final Pattern POSITIONAL_ARG_PATTERN = Pattern.compile("\\{(\\d+)\\}");

    private AliasParameterParser() {}

    public static List<CommandAliasRegistry.ParamInfo> extractParameters(String commandPhrase) {
        List<CommandAliasRegistry.ParamInfo> params = new ArrayList<>();
        Matcher matcher = PARAM_PATTERN.matcher(commandPhrase);

        while (matcher.find()) {
            String paramContent = matcher.group(1);
            Matcher typedMatcher = TYPED_PARAM_PATTERN.matcher(paramContent);

            if (typedMatcher.matches()) {
                String name = typedMatcher.group(1);
                String rawTypeStr = typedMatcher.group(2);
                String defaultValue = typedMatcher.group(3);
                CommandAliasRegistry.ParamType type = parseParamType(rawTypeStr);
                params.add(new CommandAliasRegistry.ParamInfo(name, type, rawTypeStr != null ? rawTypeStr : "string", defaultValue));
            } else {
                params.add(new CommandAliasRegistry.ParamInfo(paramContent, CommandAliasRegistry.ParamType.STRING, "string", null));
            }
        }

        return params;
    }

    public static CommandAliasRegistry.ParamType parseParamType(String typeStr) {
        if (typeStr == null || typeStr.isEmpty()) {
            return CommandAliasRegistry.ParamType.STRING;
        }

        switch (typeStr.toLowerCase(Locale.ROOT)) {
            case "int":
            case "integer":
            case "i":
                return CommandAliasRegistry.ParamType.INT;
            case "double":
            case "float":
            case "d":
            case "f":
                return CommandAliasRegistry.ParamType.DOUBLE;
            case "bool":
            case "boolean":
            case "b":
                return CommandAliasRegistry.ParamType.BOOLEAN;
            case "pattern":
            case "block":
            case "p":
                return CommandAliasRegistry.ParamType.PATTERN;
            case "player":
            case "pl":
                return CommandAliasRegistry.ParamType.PLAYER;
            case "word":
            case "w":
                return CommandAliasRegistry.ParamType.WORD;
            case "wemask":
                return CommandAliasRegistry.ParamType.WEMASK;
            case "wepattern":
                return CommandAliasRegistry.ParamType.WEPATTERN;
            case "weexpr":
                return CommandAliasRegistry.ParamType.WEEXPR;
            case "rest":
                return CommandAliasRegistry.ParamType.REST;
            default:
                return CommandAliasRegistry.ParamType.STRING;
        }
    }

    private static boolean isDigits(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    public static String substituteParameters(String commandPhrase, String... args) {
        String result = substitutePositionalArgs(commandPhrase, args);

        Matcher matcher = PARAM_PATTERN.matcher(result);
        if (!matcher.find()) return result;

        matcher.reset();
        StringBuffer sb = new StringBuffer();
        int argIndex = 0;
        while (matcher.find()) {
            String paramContent = matcher.group(1);

            if (isDigits(paramContent)) {
                matcher.appendReplacement(sb, Matcher.quoteReplacement("{" + paramContent + "}"));
                continue;
            }

            Matcher typedMatcher = TYPED_PARAM_PATTERN.matcher(paramContent);
            String defaultValue = null;
            if (typedMatcher.matches()) {
                defaultValue = typedMatcher.group(3);
            }

            String replacement;
            if (argIndex < args.length) {
                replacement = args[argIndex++];
            } else if (defaultValue != null) {
                replacement = defaultValue;
            } else {
                replacement = "{" + paramContent + "}";
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    public static String substitutePositionalArgs(String commandPhrase, String... args) {
        if (args == null || args.length == 0) return commandPhrase;

        Matcher matcher = POSITIONAL_ARG_PATTERN.matcher(commandPhrase);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1));
            String replacement;
            if (index < args.length) {
                replacement = args[index];
            } else {
                replacement = "{" + index + "}";
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
