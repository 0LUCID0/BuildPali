package dev.buildpali.core.logic.command.form;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.api.type.BasicTypes;
import dev.buildpali.api.type.TypeRegistry;
import dev.buildpali.api.type.ValueType;
import dev.buildpali.core.logic.type.KeywordSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Grammars for constrained decoding made from the typed command list (ROADMAP item 2 step 2): GBNF for llama.cpp and
 * a JSON schema for Ollama's {@code format}, so a local model can only write commands and argument kinds that exist.
 *
 * <p>Parts: {@link #gbnf} (one alternative per command line, one rule per argument type), {@link #jsonSchema} (one
 * object per command line with typed, ranged properties), the shared reading of a type expression.
 */
public final class CommandGrammar {

    private CommandGrammar() {}

    private static final Pattern RANGED = Pattern.compile("([a-z_]+)\\((-?[0-9.]*)\\.\\.(-?[0-9.]*)\\)");

    /** A GBNF grammar whose {@code root} is one command line ({@code bp edit replace stone dirt}). */
    public static String gbnf(List<String> typedLines, TypeRegistry registry) {
        StringBuilder cmds = new StringBuilder();
        Map<String, String> rules = new LinkedHashMap<>();
        int i = 0;
        StringBuilder alternatives = new StringBuilder();
        for (String line : typedLines) {
            CommandCatalog.Signature sig = CommandCatalog.parse(line);
            StringBuilder body = new StringBuilder(quote(sig.pathText()));
            for (CommandCatalog.Arg a : sig.args) {
                body.append(" \" \" ");
                if ("literal".equals(a.type)) body.append(quote(a.name));
                else body.append(rule(a.type, registry, rules));
            }
            String name = "c" + i++;
            cmds.append(name).append(" ::= ").append(body).append('\n');
            alternatives.append(alternatives.length() == 0 ? "" : " | ").append(name);
        }
        StringBuilder out = new StringBuilder("root ::= ").append(alternatives.length() == 0 ? "\"bp\"" : alternatives).append('\n');
        out.append(cmds);
        for (Map.Entry<String, String> r : rules.entrySet()) out.append(r.getKey()).append(" ::= ").append(r.getValue()).append('\n');
        out.append("tok ::= [^ \\n]+\n");
        out.append("num ::= \"-\"? [0-9]+ (\".\" [0-9]+)?\n");
        return out.toString();
    }

    /**
     * A JSON schema for one command call: an object with {@code command} (the words) and one property per argument,
     * typed and ranged ({@code {"command": "bp edit caves", "density": 50}}).
     */
    public static JsonObject jsonSchema(List<String> typedLines, TypeRegistry registry) {
        JsonArray any = new JsonArray();
        for (String line : typedLines) {
            CommandCatalog.Signature sig = CommandCatalog.parse(line);
            JsonObject props = new JsonObject();
            JsonArray required = new JsonArray();
            JsonObject cmd = new JsonObject();
            cmd.addProperty("const", sig.pathText());
            props.add("command", cmd);
            required.add("command");
            for (CommandCatalog.Arg a : sig.args) {
                JsonObject p = new JsonObject();
                if ("literal".equals(a.type)) {
                    p.addProperty("const", a.name);
                } else {
                    property(a.type, registry, p);
                }
                props.add(a.name, p);
                required.add(a.name);
            }
            JsonObject one = new JsonObject();
            one.addProperty("type", "object");
            one.add("properties", props);
            one.add("required", required);
            one.addProperty("additionalProperties", false);
            any.add(one);
        }
        JsonObject root = new JsonObject();
        root.add("anyOf", any);
        return root;
    }

    /** The rule name for a type expression, adding the rule the first time. */
    private static String rule(String typeExpr, TypeRegistry registry, Map<String, String> rules) {
        String base = base(typeExpr);
        String name = "t-" + base.replace('_', '-');
        if (rules.containsKey(name)) return name;
        ValueType type = registry.resolve(base);
        String body;
        if (type instanceof KeywordSet) {
            StringBuilder alt = new StringBuilder();
            for (String w : ((KeywordSet<?>) type).canonicalWords()) alt.append(alt.length() == 0 ? "" : " | ").append(quote(w));
            body = "(" + alt + ")";
        } else if (type.isA(BasicTypes.INTEGER)) {
            body = "\"-\"? [0-9]+";
        } else if (type.isA(BasicTypes.NUMBER)) {
            body = "num";
        } else if (type.isA(BasicTypes.BOOLEAN)) {
            body = "(\"true\" | \"false\")";
        } else if ("point".equals(base)) {
            body = "(\"me\" | \"aim\" | \"pos1\" | \"pos2\" | coord \" \" coord \" \" coord)";
            rules.put("coord", "[~^]? num?");
        } else if ("options".equals(base)) {
            body = "tok (\" \" tok)*";
        } else if (!type.isA(BasicTypes.WORD)) {
            body = "[^\\n]+";   // text with spaces: only ever the last argument (greedy)
        } else {
            body = "tok";
        }
        rules.put(name, body);
        return name;
    }

    private static void property(String typeExpr, TypeRegistry registry, JsonObject p) {
        String base = base(typeExpr);
        ValueType type = registry.resolve(base);
        if (type instanceof KeywordSet) {
            p.addProperty("type", "string");
            JsonArray e = new JsonArray();
            for (String w : ((KeywordSet<?>) type).canonicalWords()) e.add(w);
            p.add("enum", e);
            return;
        }
        boolean integer = type.isA(BasicTypes.INTEGER), number = type.isA(BasicTypes.NUMBER);
        if (integer || number) {
            p.addProperty("type", integer ? "integer" : "number");
            Matcher m = RANGED.matcher(typeExpr);
            if (m.matches()) {
                if (!m.group(2).isEmpty()) p.addProperty("minimum", Double.parseDouble(m.group(2)));
                if (!m.group(3).isEmpty()) p.addProperty("maximum", Double.parseDouble(m.group(3)));
            }
        } else if (type.isA(BasicTypes.BOOLEAN)) {
            p.addProperty("type", "boolean");
        } else {
            p.addProperty("type", "string");
            p.addProperty("description", base);
        }
    }

    /** {@code integer(1..64)} gives {@code integer}. */
    private static String base(String typeExpr) {
        int open = typeExpr.indexOf('(');
        return open < 0 ? typeExpr : typeExpr.substring(0, open);
    }

    /**
     * An Ollama-compatible JSON schema for structured chat responses containing {@code summary} and a list of
     * {@code {"command", "args"}} entries constrained to {@code commandPaths}.
     */
    public static JsonObject commandListJsonSchema(List<String> commandPaths) {
        Set<String> uniquePaths = new LinkedHashSet<>();
        if (commandPaths != null) {
            for (String path : commandPaths) {
                if (path != null && !path.trim().isEmpty()) {
                    uniquePaths.add(path.trim());
                }
            }
        }
        JsonObject commandProp = new JsonObject();
        commandProp.addProperty("type", "string");
        if (!uniquePaths.isEmpty()) {
            JsonArray pathEnum = new JsonArray();
            for (String path : uniquePaths) pathEnum.add(path);
            commandProp.add("enum", pathEnum);
        }
        JsonObject argsProp = new JsonObject();
        argsProp.addProperty("type", "string");

        JsonObject itemProps = new JsonObject();
        itemProps.add("command", commandProp);
        itemProps.add("args", argsProp);
        JsonArray itemRequired = new JsonArray();
        itemRequired.add("command");
        itemRequired.add("args");

        JsonObject itemSchema = new JsonObject();
        itemSchema.addProperty("type", "object");
        itemSchema.add("properties", itemProps);
        itemSchema.add("required", itemRequired);
        itemSchema.addProperty("additionalProperties", false);

        JsonObject commandsProp = new JsonObject();
        commandsProp.addProperty("type", "array");
        commandsProp.add("items", itemSchema);

        JsonObject summaryProp = new JsonObject();
        summaryProp.addProperty("type", "string");

        JsonObject rootProps = new JsonObject();
        rootProps.add("summary", summaryProp);
        rootProps.add("commands", commandsProp);
        JsonArray rootRequired = new JsonArray();
        rootRequired.add("summary");
        rootRequired.add("commands");

        JsonObject root = new JsonObject();
        root.addProperty("type", "object");
        root.add("properties", rootProps);
        root.add("required", rootRequired);
        root.addProperty("additionalProperties", false);
        return root;
    }

    /**
     * Extracts command lines from a structured JSON response matching {@link #commandListJsonSchema(List)}, or returns
     * {@code null} when {@code raw} is not a structured commands JSON object.
     */
    public static List<String> parseStructuredCommands(String raw) {
        JsonObject root = parseStructuredRoot(raw);
        if (root == null) return null;
        List<String> out = new ArrayList<>();
        for (JsonElement elem : root.getAsJsonArray("commands")) {
            if (!elem.isJsonObject()) continue;
            JsonObject item = elem.getAsJsonObject();
            if (!item.has("command") || !item.get("command").isJsonPrimitive()) continue;
            String cmd = item.get("command").getAsString().trim();
            if (cmd.startsWith("/")) cmd = cmd.substring(1).trim();
            if (cmd.isEmpty()) continue;
            String args = "";
            if (item.has("args") && item.get("args").isJsonPrimitive()) {
                args = item.get("args").getAsString().trim();
                if (args.startsWith("/")) args = args.substring(1).trim();
                String lowerCmd = cmd.toLowerCase(Locale.ROOT);
                String lowerArgs = args.toLowerCase(Locale.ROOT);
                if (lowerArgs.equals(lowerCmd)) {
                    args = "";
                } else if (lowerArgs.startsWith(lowerCmd + " ")) {
                    args = args.substring(cmd.length()).trim();
                }
            }
            out.add(args.isEmpty() ? cmd : cmd + " " + args);
        }
        return out;
    }

    /**
     * Extracts the natural-language {@code summary} from a structured JSON response matching
     * {@link #commandListJsonSchema(List)}, or returns {@code null} when {@code raw} is not one.
     */
    public static String parseStructuredSummary(String raw) {
        JsonObject root = parseStructuredRoot(raw);
        if (root == null || !root.has("summary") || !root.get("summary").isJsonPrimitive()) return null;
        return root.get("summary").getAsString().trim();
    }

    private static JsonObject parseStructuredRoot(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (!trimmed.startsWith("{")) return null;
        try {
            JsonElement parsed = JsonParser.parseString(trimmed);
            if (!parsed.isJsonObject()) return null;
            JsonObject root = parsed.getAsJsonObject();
            if (!root.has("commands") || !root.get("commands").isJsonArray()) return null;
            return root;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
