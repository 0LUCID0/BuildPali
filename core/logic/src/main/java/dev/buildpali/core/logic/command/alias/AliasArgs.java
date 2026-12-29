package dev.buildpali.core.logic.command.alias;

import dev.buildpali.api.command.syntax.QuotedLiteral;
import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.type.BasicTypes;
import dev.buildpali.api.type.TypeRegistry;
import dev.buildpali.core.logic.command.alias.AliasTemplate.Param;
import dev.buildpali.core.logic.edit.mask.WorldEditMasks;
import dev.buildpali.core.logic.edit.pattern.WorldEditPatterns;
import dev.buildpali.core.logic.expression.ExpressionParser;
import dev.buildpali.core.logic.expression.WorldEditExpressions;
import dev.buildpali.core.logic.type.BuiltinTypes;
import dev.buildpali.core.logic.type.Direction;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An alias filled with what the player typed: the one place both ways of running an alias go through ({@code /name ...}
 * as a root command and {@code /bp name ...}), so words, defaults and errors are the same.
 *
 * <p>The places are {@link AliasTemplate}'s, filled in its order or by name ({@code radius=20}); the
 * same name twice gets the same value. A template without places gets the typed words after it. A typed {@code $name}
 * is a variable: it goes on as written and is filled with the rest of the command, as is a {@code $$name} in the
 * template.
 *
 * <p>A place of a list type takes the words that fit it ({@code stone dirt} for {@code list(pattern)}), written as one
 * value joined by commas.
 *
 * <p>Words are split at spaces; {@code "a b"} or {@code 'a b'} is one word (a quote inside is written twice).
 */
public final class AliasArgs {

    private AliasArgs() {}

    private static final Pattern BY_NAME = Pattern.compile("^([A-Za-z_][A-Za-z0-9_]*)=(.*)$", Pattern.DOTALL);

    /** One coordinate: {@code 12}, {@code -3.5}, {@code ~}, {@code ~-1}, or a variable. */
    private static final Pattern COORDINATE = Pattern.compile("[~^]?-?\\d*(?:\\.\\d+)?|\\$.+");

    /** What the alias cannot supply itself: the player's situation, and the checks only the game can make. */
    public interface Context {
        /** The value of one of {@link AliasTemplate#SITUATION}, or null when there is none here (no selection, an empty hand). */
        String value(String name);

        /** null when {@code value} suits {@code param}'s type, else why not (shown to the player). */
        String check(Param param, String value);

        /** The block direction {@code relative} is for the player, or null when nobody looks anywhere. */
        default Direction resolve(Direction relative) {
            return null;
        }
    }

    /** The context-free checks: numbers and booleans; patterns and players pass (only the game knows them). */
    public static final Context PLAIN = new Context() {
        @Override public String value(String name) { return null; }
        @Override public String check(Param param, String value) { return basicCheck(param, value); }
    };

    /** Where a place's value came from. */
    public enum Source { NAME, ORDER, DEFAULT, SITUATION, NONE }

    /** One place as it was filled. */
    public static final class Filled {
        /** {@code <r:integer>}, or {@code $pos}. */
        public final String place;
        /** Empty when there is none. */
        public final String value;
        public final Source source;

        Filled(String place, String value, Source source) {
            this.place = place;
            this.value = value == null ? "" : value;
            this.source = source;
        }
    }

    /** The outcome: the command, or an error (a lang key and its name/value pairs) with the usage line. */
    public static final class Result {
        public final String command;
        /** Which word went to which place; empty for an error and for an alias without places. */
        public final List<Filled> filled = new ArrayList<Filled>();
        public final String errorKey;
        public final List<String> errorArgs;

        private final Object[] messageArgs;

        private Result(String command, String errorKey, Object[] messageArgs) {
            this.command = command;
            this.errorKey = errorKey;
            this.messageArgs = messageArgs;
            List<String> shown = new ArrayList<String>();
            for (Object arg : messageArgs) shown.add(String.valueOf(arg));
            this.errorArgs = shown;
        }

        public boolean ok() {
            return command != null;
        }

        static Result ok(String command) {
            return new Result(command, null, new Object[0]);
        }

        static Result error(String key, Object... nameValues) {
            return new Result(null, key, nameValues);
        }

        static Result refused(InputException e) {
            return new Result(null, e.getKey(), e.getArgs());
        }

        /** The error's name/value pairs, for a message call. */
        public Object[] errorArgArray() {
            return messageArgs;
        }
    }

    /** {@code /name <block:pattern> [radius:integer=10]}: shown by /bp custom alias info and with every argument error. */
    public static String usage(String invocation, String definition) {
        try {
            return usage(invocation, AliasTemplate.parse(definition));
        } catch (InputException unreadable) {
            return invocation;
        }
    }

    private static String usage(String invocation, AliasTemplate template) {
        if (!template.hasPlaces()) return invocation + " [words...]";
        StringBuilder sb = new StringBuilder(invocation);
        for (Param p : template.params) sb.append(' ').append(p.label());
        return sb.toString();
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
                int end = QuotedLiteral.end(raw, i);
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
                if (c == quote && i + 1 < raw.length() && raw.charAt(i + 1) == quote) {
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
     * The template filled. Errors: a required place without a word, more words than places, a value of the wrong type,
     * a name given twice, a situation value there is none of here.
     *
     * @param invocation how the alias was called ("/myshape", "/bp myshape"), for the usage line
     */
    public static Result apply(String invocation, String definition, List<String> words, Context ctx) {
        if (definition == null) return Result.error("alias.not_found", "alias", invocation);
        if (ctx == null) ctx = PLAIN;
        AliasTemplate template;
        try {
            template = AliasTemplate.parse(definition);
        } catch (InputException refused) {
            return Result.refused(refused);
        }
        if (!template.hasPlaces()) {
            StringBuilder sb = new StringBuilder();
            try {
                sb.append(ValueTemplate.fill(template.body, new Values(ctx, template.params), ExpressionParser.VALUES));
            } catch (InputException refused) {
                return Result.refused(refused);
            }
            for (String w : words) sb.append(' ').append(requote(w));
            return Result.ok(sb.toString());
        }

        String usage = usage(invocation, template);
        List<Param> params = template.params;
        List<Filled> filled = new ArrayList<Filled>();
        Map<Param, String> given = new LinkedHashMap<Param, String>();
        List<String> loose = new ArrayList<String>();
        for (String w : words) {   // name=value first, only for a name the template has: "stone[facing=north]" is a value
            Param p = byName(params, w);
            if (p == null) {
                loose.add(w);
            } else if (given.put(p, w.substring(w.indexOf('=') + 1)) != null) {
                return Result.error("alias.arg_twice", "name", p.name, "usage", usage);
            }
        }
        List<Param> named = new ArrayList<Param>(given.keySet());
        int used = giveInOrder(params, loose, given, ctx);
        if (used < loose.size()) {
            return Result.error("alias.arg_extra", "extra", String.join(" ", loose.subList(used, loose.size())), "usage", usage);
        }

        Values values = new Values(ctx, params);
        for (Param p : params) {
            String v = given.get(p);
            if (v == null) {
                if (p.required()) return Result.error("alias.arg_missing", "name", p.label(), "usage", usage);
                values.put(p, p.defaultValue);
                filled.add(new Filled(p.label(), p.defaultValue, p.defaultValue == null ? Source.NONE : Source.DEFAULT));
                continue;
            }
            v = calculated(p, v);
            String why = check(ctx, p, v);
            if (why != null) {
                return Result.error("alias.arg_type", "name", p.name, "type", p.typeName, "value", v, "why", why, "usage", usage);
            }
            v = converted(p, v, p == params.get(params.size() - 1));
            values.put(p, v);
            filled.add(new Filled(p.label(), v, named.contains(p) ? Source.NAME : Source.ORDER));
        }
        for (String name : template.situation) {
            String v = ctx.value(name);
            if (v == null) return Result.error("alias.context_missing", "name", "$" + name);
            values.byName.put(name, v);
            filled.add(new Filled("$" + name, v, Source.SITUATION));
        }
        try {
            Result result = Result.ok(ValueTemplate.fill(template.body, values, ExpressionParser.VALUES).trim());
            result.filled.addAll(filled);
            return result;
        } catch (InputException refused) {
            return Result.refused(refused);
        }
    }

    /** The place {@code word} names ({@code radius=20}), or null. */
    public static Param byName(List<Param> params, String word) {
        Matcher m = BY_NAME.matcher(word);
        if (!m.matches()) return null;
        for (Param p : params) if (p.kind != AliasTemplate.Kind.REST && p.name.equals(m.group(1))) return p;
        return null;
    }

    /** Stand-ins for the word being typed and for words after it; no typed word holds them. */
    private static final String TYPING = "\uE000", LATER = "\uE001";

    /**
     * The places the word after {@code words} may go to: the next one, and those behind it when it can be left out.
     * Found by giving a stand-in out by the same rule as {@link #apply}, with each number of words that may still follow.
     */
    public static List<Param> next(AliasTemplate template, List<String> words, Context ctx) {
        Set<Param> found = new HashSet<Param>();
        // what is being typed may fit every place, none (which skips a place that $... can stand in for), or one alone
        List<String> fits = new ArrayList<String>(Arrays.asList("*", ""));
        for (Param p : template.params) fits.add(p.name);
        for (final String only : fits) {
            Context typing = new Context() {
                @Override public String value(String name) { return null; }
                @Override public String check(Param param, String value) {
                    if (value.equals(TYPING)) return only.equals("*") || only.equals(param.name) ? null : "";
                    return value.equals(LATER) ? null : ctx.check(param, value);
                }
            };
            for (int later = 0; later <= template.params.size(); later++) {
                Map<Param, String> given = new LinkedHashMap<Param, String>();
                List<String> loose = named(template.params, words, given);
                loose.add(TYPING);
                for (int i = 0; i < later; i++) loose.add(LATER);
                giveInOrder(template.params, loose, given, typing);
                for (Map.Entry<Param, String> e : given.entrySet()) if (e.getValue().contains(TYPING)) found.add(e.getKey());
            }
        }
        List<Param> out = new ArrayList<Param>();
        for (Param p : template.params) if (found.contains(p)) out.add(p);
        return out;
    }

    /** The places {@code words} fill, by name and in order. */
    public static List<Param> filled(AliasTemplate template, List<String> words, Context ctx) {
        Map<Param, String> given = new LinkedHashMap<Param, String>();
        giveInOrder(template.params, named(template.params, words, given), given, ctx);
        return new ArrayList<Param>(given.keySet());
    }

    /** Puts the words that name a place into {@code given}; returns the others. */
    private static List<String> named(List<Param> params, List<String> words, Map<Param, String> given) {
        List<String> loose = new ArrayList<String>();
        for (String w : words) {
            Param p = byName(params, w);
            if (p == null) loose.add(w);
            else given.put(p, w.substring(w.indexOf('=') + 1));
        }
        return loose;
    }

    /** {@link Context#check}, item by item for a list. */
    private static String check(Context ctx, Param p, String value) {
        Param item = p.element();
        if (item == null) return ctx.check(p, value);
        List<String> items = TypeRegistry.splitTop(value);
        if (items.isEmpty()) return "not a " + p.typeName;
        for (String one : items) {
            String why = one.isEmpty() ? "not a " + p.typeName : ctx.check(item, one);
            if (why != null) return why;
        }
        return null;
    }

    /** Whether {@code word} is one more item of the list {@code p}, and not the value of an optional place after it. */
    private static boolean belongs(Param p, Param after, String word, Context ctx) {
        if (check(ctx, p, word) != null) return false;
        if (after == null || after.required() || after.type.isA(BasicTypes.STRING) && after.type.depth() <= p.element().type.depth()) return true;
        return check(ctx, after, word) != null;
    }

    /** Gives the words to the places not given by name, in order; returns how many words found a place. */
    private static int giveInOrder(List<Param> params, List<String> loose, Map<Param, String> given, Context ctx) {
        int next = 0;
        for (int i = 0; i < params.size() && next < loose.size(); i++) {
            Param p = params.get(i);
            if (given.containsKey(p)) continue;
            int later = 0, laterRequired = 0;
            boolean restLater = false;
            Param after = null;
            for (Param q : params.subList(i + 1, params.size())) {
                if (given.containsKey(q)) continue;
                if (q.kind == AliasTemplate.Kind.REST) restLater = true;
                else {
                    later++;
                    if (after == null) after = q;
                }
                if (q.required()) laterRequired++;
            }
            if (!p.required() && loose.size() - next <= laterRequired) continue;
            // "/stack up": a word that is no count leaves the count at its default when $... can take the word
            if (!p.required() && restLater && check(ctx, p, calculated(p, loose.get(next))) != null) continue;
            int end = next + 1;
            switch (p.kind) {
                case REST:
                    end = loose.size();
                    break;
                case WE_MASK:   // the words up to the ones the later places need
                    end = Math.max(end, loose.size() - later);
                    break;
                case WE_POINT:   // "1,2,3" is one word, "1 2 3" three
                    while (end < loose.size() && end < next + 3 && COORDINATE.matcher(loose.get(next)).matches()
                        && COORDINATE.matcher(loose.get(end)).matches()) end++;
                    break;
                case WE_EXPRESSION:
                    if (restLater) while (end < loose.size() && !startsExpressionOption(loose.get(end))) end++;
                    else if (later == 0) end = loose.size();
                    break;
                default:
                    if (p.element() == null) break;
                    if (later == 0 && !restLater) end = loose.size();   // a word that does not fit is named as such
                    while (end < loose.size() - laterRequired && belongs(p, after, loose.get(end), ctx)) end++;
                    break;
            }
            List<String> taken = new ArrayList<String>(loose.subList(next, end));
            if (p.kind == AliasTemplate.Kind.REST) for (int k = 0; k < taken.size(); k++) taken.set(k, requote(taken.get(k)));
            given.put(p, String.join(p.element() == null ? " " : ",", taken));
            next = end;
        }
        return next;
    }

    /** A typed value as our commands write it. */
    private static String converted(Param p, String value, boolean last) {
        switch (p.kind) {
            case WE_MASK: return WorldEditMasks.convert(value);
            case WE_PATTERN: return WorldEditPatterns.convert(value);
            case WE_POINT: return value.replace(',', ' ');
            case WE_EXPRESSION: {
                String ours = WorldEditExpressions.convert(value);
                return last ? ours : requote(ours);
            }
            default: return value;
        }
    }

    /** The values of one call, as the template layer asks for them. */
    private static final class Values implements ValueTemplate.Scope {
        final Map<String, String> byName = new LinkedHashMap<String, String>();
        private final Context ctx;
        private final Set<String> directions = new HashSet<String>();
        String rest = "";

        Values(Context ctx, List<Param> params) {
            this.ctx = ctx;
            directions.add("facing");
            for (Param p : params) if (p.type.isA(Direction.SET)) directions.add(p.name);
        }

        void put(Param p, String value) {
            if (p.kind != AliasTemplate.Kind.REST) byName.put(p.name, value);
            else if (value != null) rest = value;
        }

        @Override public String value(String name) {
            return byName.get(name);
        }

        /** {@code $dir.opposite} and {@code $dir.axis}; a relative direction is read from the player's look when it has to be. */
        @Override public String part(String name, String part) {
            if (!directions.contains(name)) return null;
            String word = value(name);
            if (word.indexOf('$') >= 0) {
                throw new InputException("alias.part_of_variable", "$" + name + "." + part + " needs a direction, not the variable " + word,
                    "name", "$" + name + "." + part, "value", word);
            }
            Direction direction = Direction.SET.parse(word);
            boolean axis = part.equals("axis");
            if (direction == Direction.ME || axis) direction = direction.relative() ? ctx.resolve(direction) : direction;
            if (direction == null) {
                throw new InputException("alias.context_missing", "There is no " + word + " here", "name", word);
            }
            return axis ? direction.axis().word() : direction.opposite().word();
        }

        @Override public Collection<String> names() {
            return byName.keySet();
        }

        @Override public boolean optionalPlaces() {
            return true;
        }

        @Override public String rest() {
            return rest;
        }

        @Override public boolean passesNames() {
            return true;
        }
    }

    /** A calculation typed for a place of a number type as its number; any other word, and one with variables, as it is. */
    private static String calculated(Param p, String v) {
        if (v.indexOf('$') >= 0 || p.kind != AliasTemplate.Kind.VALUE || p.type.accepts(v) || !ValueTemplate.hasCalculation(v)) return v;
        try {
            String number = ValueTemplate.numbers(v, new Values(PLAIN, Collections.<Param>emptyList()), ExpressionParser.VALUES);
            return p.type.accepts(number) ? number : v;
        } catch (RuntimeException noCalculation) {
            return v;
        }
    }

    /** Whether the word has the shape of the place's type; a pattern's blocks and WorldEdit's spelling are read later. */
    public static String basicCheck(Param p, String v) {
        if (v.indexOf('$') >= 0) return null;   // a variable: its value is checked by the command it ends up in
        if (p.kind != AliasTemplate.Kind.VALUE || p.type.isA(BuiltinTypes.PATTERN) || p.type.accepts(v)) return null;
        return "not a " + p.typeName;
    }

    /** A word as typed again: quoted when it holds a space outside SNBT {@code {...}} (it was one word). */
    static String requote(String w) {
        int braces = 0;
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (c == '{') braces++;
            else if (c == '}' && braces > 0) braces--;
            else if (braces == 0 && Character.isWhitespace(c)) {
                // the game's reader takes either quote and a backslash before the same one inside
                char quote = w.indexOf('"') >= 0 && w.indexOf('\'') < 0 ? '\'' : '"';
                return quote + w.replace("\\", "\\\\").replace(String.valueOf(quote), "\\" + quote) + quote;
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
}
