package dev.buildpali.core.logic.command.alias;

import dev.buildpali.core.logic.edit.mask.BlockIdRegexMask;
import dev.buildpali.core.logic.expression.WorldEditExpressions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.buildpali.core.logic.edit.mask.WorldEditMasks;
import dev.buildpali.core.logic.edit.pattern.WorldEditPatterns;

/**
 * An alias template filled with what the player typed - the one place both ways of running an alias go through
 * ({@code /name ...} as a root command and {@code /bp name ...}). They differed: the root command added the words to a
 * template without placeholders and {@code /bp} dropped them; a placeholder with nothing for it stayed in the command as
 * {@code {radius}}, and the command it ran failed on that text.
 *
 * <p>Template placeholders:
 * <ul>
 *   <li>{@code {name}}, {@code {name:type}}, {@code {name:type=default}}, {@code {name=default}}: named, filled in order
 *       of first appearance, or by name ({@code radius=20}); the same name twice gets the same value. Types: int, double,
 *       bool, word, string, pattern, player, wemask (the rest of the words as a WorldEdit mask, given on in
 *       BuildPali's syntax) ({@link CommandAliasRegistry.ParamType}).</li>
 *   <li>{@code {0}}, {@code {1}}: the typed words by position (the named ones take the words after them).</li>
 *   <li>{@code {@pos}}, {@code {@hand}}, ...: values from the player's situation ({@link Context#value}).</li>
 * </ul>
 * A template without placeholders gets the typed words after it. A default may hold a {@code $variable}: it is
 * replaced later, with the rest of the command (alias first, then {@code $}).
 *
 * <p>Words are split at spaces; {@code "a b"} or {@code 'a b'} is one word ({@code \"} a quote inside).
 */
public final class AliasArgs {

    private AliasArgs() {}

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}]+)\\}");
    private static final Pattern NAMED = Pattern.compile("^([A-Za-z_][A-Za-z0-9_]*)(?::([A-Za-z_][A-Za-z0-9_]*))?(?:=(.*))?$");
    private static final Pattern POSITIONAL = Pattern.compile("^(\\d+)$");
    private static final Pattern CONTEXT = Pattern.compile("^@([A-Za-z_][A-Za-z0-9_]*)$");
    private static final Pattern BY_NAME = Pattern.compile("^([A-Za-z_][A-Za-z0-9_]*)=(.*)$", Pattern.DOTALL);

    /** One placeholder of a template. */
    public static final class Param {
        public final String name;
        /** The type as written ("int", "pattern"; "string" when none). */
        public final String rawType;
        public final CommandAliasRegistry.ParamType type;
        /** null: required. */
        public final String defaultValue;
        /** {@code {0}}: its index; -1 for a named one. */
        public final int position;

        Param(String name, String rawType, String defaultValue, int position) {
            this.name = name;
            this.rawType = rawType == null ? "string" : rawType.toLowerCase(Locale.ROOT);
            this.type = AliasParameterParser.parseParamType(rawType);
            this.defaultValue = defaultValue;
            this.position = position;
        }

        public boolean required() {
            return defaultValue == null;
        }

        /** As the usage line shows it: {@code <block:pattern>}, {@code [radius:int=10]}, {@code <1>}. */
        public String label() {
            if (position >= 0) return "<" + (position + 1) + ">";
            String body = name + ("string".equals(rawType) ? "" : ":" + rawType);
            return defaultValue == null ? "<" + body + ">" : "[" + body + "=" + defaultValue + "]";
        }
    }

    /** What the alias cannot supply itself: the player's situation, and the checks only the game can make. */
    public interface Context {
        /**
         * {@code {@name}}'s value (pos, pos1, pos2, facing, hand, player), or null when there is none here (no
         * selection, an empty hand); {@link #UNKNOWN} for a name not known at all.
         */
        String value(String name);

        /** null when {@code value} suits {@code param}'s type, else why not (shown to the player). */
        String check(Param param, String value);
    }

    /** {@link Context#value} for a name that means nothing. */
    public static final String UNKNOWN = "\u0000unknown";

    /** The context-free checks: numbers and booleans; patterns and players pass (only the game knows them). */
    public static final Context PLAIN = new Context() {
        @Override public String value(String name) { return UNKNOWN; }
        @Override public String check(Param param, String value) { return basicCheck(param, value); }
    };

    /** The outcome: the command, or an error (a lang key and its name/value pairs) with the usage line. */
    public static final class Result {
        public final String command;
        public final String errorKey;
        public final List<String> errorArgs;

        private Result(String command, String errorKey, List<String> errorArgs) {
            this.command = command;
            this.errorKey = errorKey;
            this.errorArgs = errorArgs;
        }

        public boolean ok() {
            return command != null;
        }

        static Result ok(String command) {
            return new Result(command, null, Collections.<String>emptyList());
        }

        static Result error(String key, String... nameValues) {
            List<String> a = new ArrayList<String>();
            Collections.addAll(a, nameValues);
            return new Result(null, key, a);
        }

        /** The error's name/value pairs, for a message call. */
        public Object[] errorArgArray() {
            return errorArgs.toArray();
        }
    }

    /** The template's placeholders a player fills (positional and named; each name once), in order. */
    public static List<Param> params(String template) {
        List<Param> out = new ArrayList<Param>();
        if (template == null) return out;
        Map<String, Boolean> seen = new LinkedHashMap<String, Boolean>();
        Matcher m = PLACEHOLDER.matcher(template);
        while (m.find()) {
            String body = m.group(1).trim();
            if (!isPlaceholder(template, m.start(), body)) continue;
            Matcher pos = POSITIONAL.matcher(body);
            if (pos.matches()) {
                String key = "#" + pos.group(1);
                if (seen.put(key, Boolean.TRUE) == null) out.add(new Param(body, null, null, Integer.parseInt(pos.group(1))));
                continue;
            }
            if (CONTEXT.matcher(body).matches()) continue;
            Matcher named = NAMED.matcher(body);
            if (!named.matches()) continue;
            String key = named.group(1).toLowerCase(Locale.ROOT);
            if (seen.put(key, Boolean.TRUE) == null) out.add(new Param(named.group(1), named.group(2), named.group(3), -1));
        }
        // positional ones first, by index, then the named in order (how the typed words are given out)
        List<Param> sorted = new ArrayList<Param>();
        for (Param p : out) if (p.position >= 0) sorted.add(p);
        Collections.sort(sorted, (a, b) -> Integer.compare(a.position, b.position));
        for (Param p : out) if (p.position < 0) sorted.add(p);
        return sorted;
    }

    /** {@code /name <block:pattern> [radius:int=10]} - shown by /bp alias info and with every argument error. */
    public static String usage(String invocation, String template) {
        StringBuilder sb = new StringBuilder(invocation);
        List<Param> ps = params(template);
        if (ps.isEmpty() && !hasPlaceholders(template)) return sb.append(" [words...]").toString();
        for (Param p : ps) sb.append(' ').append(p.label());
        return sb.toString();
    }

    /** Whether the template has any placeholder (a context one counts: the typed words are not added then either). */
    public static boolean hasPlaceholders(String template) {
        if (template == null) return false;
        Matcher m = PLACEHOLDER.matcher(template);
        while (m.find()) {
            if (isPlaceholder(template, m.start(), m.group(1).trim())) return true;
        }
        return false;
    }

    /**
     * Whether {@code {body}} at {@code openBraceIndex} is an alias placeholder rather than Minecraft SNBT
     * ({@code chest{Lock:key}}, {@code oak_sign[facing=north]{Open:true}}, {@code {Silent:true}}).
     */
    private static boolean isPlaceholder(String template, int openBraceIndex, String body) {
        if (openBraceIndex > 0) {
            char prev = template.charAt(openBraceIndex - 1);
            if (Character.isLetterOrDigit(prev) || prev == '_' || prev == ']') return false;
        }
        if (POSITIONAL.matcher(body).matches() || CONTEXT.matcher(body).matches()) return true;
        Matcher named = NAMED.matcher(body);
        if (!named.matches()) return false;
        String rawType = named.group(2);
        if (rawType != null && named.group(3) == null
                && ("true".equalsIgnoreCase(rawType) || "false".equalsIgnoreCase(rawType))) {
            return false;
        }
        return true;
    }

    /**
     * The typed words: split at spaces, a quoted part one word (its quotes gone). Block-entity SNBT ({@code {...}},
     * nested) stays as typed, quotes and spaces included, so {@code chest{CustomName:'"A B"'}} is one word.
     */
    public static List<String> split(String raw) {
        List<String> out = new ArrayList<String>();
        if (raw == null) return out;
        StringBuilder cur = new StringBuilder();
        boolean inWord = false;
        char quote = 0;
        int braces = 0;
        char snbtQuote = 0;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (quote == 0 && braces == 0 && c == '\'') {
                int end = BlockIdRegexMask.literalEnd(raw, i);
                if (end > i) {
                    cur.append(raw, i, end);
                    i = end - 1;
                    continue;
                }
            }
            if (braces > 0) {
                cur.append(c);
                if (snbtQuote != 0) {
                    if (c == '\\' && i + 1 < raw.length()) cur.append(raw.charAt(++i));
                    else if (c == snbtQuote) snbtQuote = 0;
                } else if (c == '"' || c == '\'') {
                    snbtQuote = c;
                } else if (c == '{') {
                    braces++;
                } else if (c == '}') {
                    braces--;
                }
            } else if (quote == 0 && c == '{') {
                braces = 1;
                cur.append(c);
                inWord = true;
            } else if (quote != 0) {
                if (c == '\\' && i + 1 < raw.length() && (raw.charAt(i + 1) == quote || raw.charAt(i + 1) == '\\')) {
                    cur.append(raw.charAt(++i));
                } else if (c == quote) {
                    quote = 0;
                } else {
                    cur.append(c);
                }
            } else if (c == '"' || c == '\'') {
                quote = c;
                inWord = true;
            } else if (Character.isWhitespace(c)) {
                if (inWord) {
                    out.add(cur.toString());
                    cur.setLength(0);
                    inWord = false;
                }
            } else {
                cur.append(c);
                inWord = true;
            }
        }
        if (inWord) out.add(cur.toString());
        return out;
    }

    /** {@link #apply(String, String, List, Context)} with the words split from {@code raw}. */
    public static Result apply(String invocation, String template, String raw, Context ctx) {
        return apply(invocation, template, split(raw), ctx);
    }

    /**
     * The template filled. Errors: a required argument missing, more words than places, an unknown {@code name=}, a
     * value of the wrong type, a {@code {@name}} with no value here.
     *
     * @param invocation how the alias was called ("/myshape", "/bp myshape"), for the usage line
     */
    public static Result apply(String invocation, String template, List<String> words, Context ctx) {
        if (template == null) return Result.error("alias.not_found", "alias", invocation);
        if (ctx == null) ctx = PLAIN;
        String usage = usage(invocation, template);
        if (!hasPlaceholders(template)) {
            if (words.isEmpty()) return Result.ok(template);
            StringBuilder sb = new StringBuilder(template);
            for (String w : words) sb.append(' ').append(requote(w));
            return Result.ok(sb.toString());
        }

        List<Param> params = params(template);
        Map<String, Param> byName = new LinkedHashMap<String, Param>();
        for (Param p : params) if (p.position < 0) byName.put(p.name.toLowerCase(Locale.ROOT), p);

        // name=value first (only for a name the template has: "stone[facing=north]" is a value)
        Map<Param, String> given = new LinkedHashMap<Param, String>();
        List<String> loose = new ArrayList<String>();
        for (String w : words) {
            Matcher bn = BY_NAME.matcher(w);
            if (bn.matches() && byName.containsKey(bn.group(1).toLowerCase(Locale.ROOT))) {
                Param p = byName.get(bn.group(1).toLowerCase(Locale.ROOT));
                if (given.containsKey(p)) return Result.error("alias.arg_twice", "name", p.name, "usage", usage);
                given.put(p, bn.group(2));
            } else {
                loose.add(w);
            }
        }
        // the rest in order: the positional, then the named not given by name
        int next = 0;
        for (int i = 0; i < params.size(); i++) {
            Param p = params.get(i);
            if (given.containsKey(p)) continue;
            if (!p.required()) {
                int laterRequired = 0;
                for (int j = i + 1; j < params.size(); j++) {
                    Param q = params.get(j);
                    if (!given.containsKey(q) && q.required()) laterRequired++;
                }
                if (loose.size() - next <= laterRequired) continue;
            }
            if (next < loose.size() && p.type == CommandAliasRegistry.ParamType.WEEXPR
                    && i + 1 < params.size() && params.get(i + 1).type == CommandAliasRegistry.ParamType.REST) {
                int end = next + 1;
                while (end < loose.size() && !startsExpressionOption(loose.get(end))) end++;
                given.put(p, join(loose.subList(next, end)));
                next = end;
            } else if (next < loose.size() && (p.type == CommandAliasRegistry.ParamType.WEMASK
                    || (p.type == CommandAliasRegistry.ParamType.WEEXPR && i == params.size() - 1)
                    || p.type == CommandAliasRegistry.ParamType.REST)) {
                // a WorldEdit mask (or trailing REST args) takes the words up to the ones the later places need
                int later = 0;
                for (int j = i + 1; j < params.size(); j++) if (!given.containsKey(params.get(j))) later++;
                int end = Math.max(next + 1, loose.size() - later);
                given.put(p, join(loose.subList(next, end)));
                next = end;
            } else if (next < loose.size()) {
                given.put(p, loose.get(next++));
            }
        }
        if (next < loose.size()) {
            List<String> extra = loose.subList(next, loose.size());
            return Result.error("alias.arg_extra", "extra", join(extra), "usage", usage);
        }
        Set<Param> defaulted = new HashSet<Param>();
        for (Param p : params) {
            String v = given.get(p);
            if (v == null) {
                if (p.required()) return Result.error("alias.arg_missing", "name", p.label(), "usage", usage);
                given.put(p, p.defaultValue);
                defaulted.add(p);
                continue;
            }
            String why = ctx.check(p, v);
            if (why != null) return Result.error("alias.arg_type", "name", p.name, "type", p.rawType, "value", v, "why", why, "usage", usage);
        }

        StringBuffer sb = new StringBuffer();
        Matcher m = PLACEHOLDER.matcher(template);
        while (m.find()) {
            String body = m.group(1).trim();
            String value = null;
            if (!isPlaceholder(template, m.start(), body)) {
                value = m.group(0);   // not a placeholder (e.g. SNBT compound): keep literal text
            } else {
                Matcher pos = POSITIONAL.matcher(body);
                Matcher cx = CONTEXT.matcher(body);
                Matcher named = NAMED.matcher(body);
                if (pos.matches()) {
                    for (Param p : params) if (p.position == Integer.parseInt(pos.group(1))) value = given.get(p);
                } else if (cx.matches()) {
                    value = ctx.value(cx.group(1).toLowerCase(Locale.ROOT));
                    if (UNKNOWN.equals(value)) return Result.error("alias.context_unknown", "name", "@" + cx.group(1), "usage", usage);
                    if (value == null) return Result.error("alias.context_missing", "name", "@" + cx.group(1));
                } else if (named.matches()) {
                    Param p = byName.get(named.group(1).toLowerCase(Locale.ROOT));
                    value = given.get(p);
                    if (p != null && !defaulted.contains(p)) {
                        if (p.type == CommandAliasRegistry.ParamType.WEMASK) {
                            value = WorldEditMasks.convert(value);
                        } else if (p.type == CommandAliasRegistry.ParamType.WEPATTERN) {
                            value = WorldEditPatterns.convert(value);
                        } else if (p.type == CommandAliasRegistry.ParamType.WEEXPR) {
                            value = WorldEditExpressions.convert(value);
                            if (p != params.get(params.size() - 1)) value = requote(value);
                        }
                    }
                }
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        m.appendTail(sb);
        return Result.ok(sb.toString().replaceAll("\\s+$", ""));
    }

    /** int / double / bool / word as written; anything else passes. */
    public static String basicCheck(Param p, String v) {
        if (v.indexOf('$') >= 0) return null;   // a variable: its value is checked by the command it ends up in
        switch (p.type) {
            case INT:
                try { Integer.parseInt(v.trim()); return null; } catch (NumberFormatException e) { return "not a whole number"; }
            case DOUBLE:
                try { Double.parseDouble(v.trim()); return null; } catch (NumberFormatException e) { return "not a number"; }
            case BOOLEAN: {
                String b = v.trim().toLowerCase(Locale.ROOT);
                return b.equals("true") || b.equals("false") ? null : "not true or false";
            }
            case WORD:
                for (int i = 0; i < v.length(); i++) if (Character.isWhitespace(v.charAt(i))) return "not one word";
                return null;
            default:
                return null;
        }
    }

    /** A word as typed again: quoted when it holds a space outside SNBT {@code {...}} (it was one word). */
    static String requote(String w) {
        int braces = 0;
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (c == '{') braces++;
            else if (c == '}' && braces > 0) braces--;
            else if (braces == 0 && Character.isWhitespace(c)) {
                return '"' + w.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
            }
        }
        return w;
    }

    private static boolean startsExpressionOption(String word) {
        Matcher named = BY_NAME.matcher(word);
        if (named.matches()) {
            String name = named.group(1);
            return !named.group(2).startsWith("=") && !name.equals("x") && !name.equals("y") && !name.equals("z");
        }
        return word.equals("-o") || word.equals("-r");
    }

    private static String join(List<String> ws) {
        StringBuilder sb = new StringBuilder();
        for (String w : ws) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(w);
        }
        return sb.toString();
    }
}
