package dev.buildpali.core.logic.command.alias;

import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.type.BasicTypes;
import dev.buildpali.api.type.TypeRegistry;
import dev.buildpali.api.type.ValueType;
import dev.buildpali.core.logic.type.BuiltinTypes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An alias as it is written and stored: the command with {@code $name} places, and the types declared beside it.
 *
 * <p>{@code bp edit set $b} alone, or in quotes with declarations after it:
 * {@code "bp generate sphere $b $r" b=pattern r=integer(default=5)}. A quote inside the quotes is written twice. An
 * undeclared place takes one word as it is; words go to the places in order of appearance, and among the declared ones
 * in order of declaration; {@code $name?} may be left out, {@code $...} is the words left over, and
 * {@code $pos}, {@code $hand} and the like come from the player. The types are the registry's, and those that take
 * WorldEdit's spelling and pass it on in ours ({@link Kind}).</p>
 */
public final class AliasTemplate {

    /** How the typed words become a place's text. */
    public enum Kind {
        /** One word, checked against its type. */
        VALUE,
        /** {@code wemask}: a mask written the WorldEdit way; it may be several words. */
        WE_MASK,
        /** {@code wepattern}: a pattern written the WorldEdit way. */
        WE_PATTERN,
        /** {@code weexpr}: a FAWE expression. */
        WE_EXPRESSION,
        /** {@code wepoint}: a position written the WorldEdit way ({@code 1,2,3}). */
        WE_POINT,
        /** {@code webrush}, {@code wecopy} and the others of {@link WorldEditLines}: what follows that command, to the end of the line. */
        WE_LINE,
        /** {@code $...}: the words no other place took. */
        REST
    }

    /** The values the player's situation gives, which no place may be called. */
    public static final List<String> SITUATION =
        Collections.unmodifiableList(Arrays.asList("pos", "pos1", "pos2", "facing", "hand", "player"));

    /** What {@code $dir.part} may ask of a direction. */
    static final List<String> DIRECTION_PARTS = Collections.unmodifiableList(Arrays.asList("opposite", "axis"));

    private static final Pattern DECLARATION = Pattern.compile("([^=\\s]+)=(.+)", Pattern.DOTALL);
    /** {@code {name}}, {@code {name:type=default}}, {@code {@pos}} and {@code {0}}, but not SNBT ({@code chest{Lock:key}}). */
    private static final Pattern BRACES = Pattern.compile(
        "(?<![A-Za-z0-9_\\]])\\{(?:(\\d+)|@([A-Za-z_]\\w*)|([A-Za-z_]\\w*)(?::([a-z]+))?(?:=[^{}]*)?)\\}");
    private static final Set<String> BRACE_TYPES = new HashSet<>(Arrays.asList(
        "int", "double", "bool", "block", "rest", "wemask", "wepattern", "weexpr", "wepoint"));
    static {
        BRACE_TYPES.addAll(WorldEditLines.TYPES);
    }

    /** One place a player fills. */
    public static final class Param {
        public final String name;
        /** The type as declared, without its default ({@code integer(1..64)}; {@code string} when not declared). */
        public final String typeName;
        public final ValueType type;
        public final Kind kind;
        /** Null when there is none. */
        public final String defaultValue;
        /** {@code $name?}: written as {@code name=value}, or not at all. */
        public final boolean optional;

        Param(String name, String typeName, ValueType type, Kind kind, String defaultValue, boolean optional) {
            this.name = name;
            this.typeName = typeName;
            this.type = type;
            this.kind = kind;
            this.defaultValue = defaultValue;
            this.optional = optional;
        }

        public boolean required() {
            return defaultValue == null && !optional && kind != Kind.REST;
        }

        /** The place of one item, for a place that takes several ({@code list(pattern)}); null for any other. */
        public Param element() {
            ValueType of = type.element();
            return of == null ? null : new Param(name, of.name(), of, Kind.VALUE, null, false);
        }

        /** Whether swapping its word with {@code other}'s would go unnoticed: both take the same kind of value. */
        boolean alike(Param other) {
            if (kind != Kind.VALUE || other.kind != Kind.VALUE) return false;
            ValueType a = declared(type), b = declared(other.type);
            if (a.name().equals(b.name())) return true;
            return !isText(a) && !isText(b) && (a.isA(b) || b.isA(a));
        }

        /** The registered type, without a range or a default. */
        private static ValueType declared(ValueType type) {
            return type.name().indexOf('(') > 0 && type.parent() != null ? type.parent() : type;
        }

        private static boolean isText(ValueType type) {
            return type == BasicTypes.STRING || type == BasicTypes.WORD;
        }

        /** As the usage line shows it: {@code <block:pattern>}, {@code [radius:integer=10]}, {@code [...]}. */
        public String label() {
            if (kind == Kind.REST) return "[...]";
            String body = name + ("string".equals(typeName) ? "" : ":" + typeName);
            if (required()) return "<" + body + ">";
            return "[" + body + (defaultValue == null ? "" : "=" + defaultValue) + "]";
        }
    }

    /** The command, with its places. */
    public final String body;
    /** The places a player fills, in the order the typed words go to them; {@code $...} last. */
    public final List<Param> params;
    /** The situation values it uses. */
    public final Set<String> situation;

    private AliasTemplate(String body, List<Param> params, Set<String> situation) {
        this.body = body;
        this.params = Collections.unmodifiableList(params);
        this.situation = Collections.unmodifiableSet(situation);
    }

    /** Whether anything in the command is filled; the typed words go after one without places. */
    public boolean hasPlaces() {
        return !params.isEmpty() || !situation.isEmpty();
    }

    /** Places that take the same kind of value ({@code $w $h}, both integers): nothing notices when their words are swapped. */
    public List<Param> alike() {
        List<Param> out = new ArrayList<>();
        for (Param p : params) {
            for (Param q : params) {
                if (p != q && p.alike(q)) {
                    out.add(p);
                    break;
                }
            }
        }
        return out;
    }

    /** Reads a definition; throws {@link InputException} saying what is wrong with it. */
    public static AliasTemplate parse(String definition) {
        String text = definition == null ? "" : definition.trim();
        String body = text;
        Map<String, String> declared = new LinkedHashMap<>();
        if (text.startsWith("\"") || text.startsWith("'")) {
            StringBuilder inside = new StringBuilder();
            int end = unquote(text, inside);
            if (end < 0) throw new InputException("alias.unclosed_quote", "The quoted command is not closed: " + text, "command", text);
            body = inside.toString().trim();
            for (String word : words(text.substring(end))) {
                Matcher m = DECLARATION.matcher(word);
                if (!m.matches()) {
                    throw new InputException("alias.bad_declaration", "Not a declaration name=type: " + word, "word", word);
                }
                ValueTemplate.requireFree(m.group(1));
                if (declared.put(m.group(1), m.group(2)) != null) {
                    throw new InputException("alias.declared_twice", m.group(1) + " is declared twice", "name", m.group(1));
                }
            }
        }
        refuseBraces(body);

        List<String> order = new ArrayList<>(declared.keySet());
        Places places = new Places(declared);
        ValueTemplate.fill(body, places, expression -> 1);
        List<Param> params = new ArrayList<>();
        Set<String> situation = new LinkedHashSet<>();
        for (String name : places.seen) {
            if (SITUATION.contains(name)) {
                situation.add(name);
                continue;
            }
            ValueTemplate.requireFree(name);
            params.add(param(name, declared.remove(name), body.contains("$" + name + "?")));
        }
        if (!declared.isEmpty()) {
            String name = declared.keySet().iterator().next();
            throw new InputException("alias.not_in_command", name + " is declared, but $" + name + " is not in the command", "name", name);
        }
        // the typed words go to the places in the order they appear, declared ones among them as they are declared:
        // an alias may take its words in another order than the command does (/forestgen <size> <type>)
        List<Param> unordered = new ArrayList<>(params);
        int next = 0;
        for (int i = 0; i < unordered.size(); i++) {
            if (!order.contains(unordered.get(i).name)) continue;
            String name = order.get(next++);
            for (Param p : unordered) if (p.name.equals(name)) params.set(i, p);
        }
        if (places.rests > 1) throw new InputException("alias.two_rests", "$... may stand once in a command");
        if (places.rests == 1) params.add(new Param("...", "string", BasicTypes.STRING, Kind.REST, null, false));
        return new AliasTemplate(body, params, situation);
    }

    /** The command of a definition without its quotes and declarations; the definition itself when it cannot be read. */
    public static String bodyOf(String definition) {
        try {
            return parse(definition).body;
        } catch (InputException refused) {
            return definition;
        }
    }

    private static Param param(String name, String declared, boolean optional) {
        if (declared == null) return new Param(name, "string", BasicTypes.STRING, Kind.VALUE, null, optional);
        int open = declared.indexOf('(');
        String base = open < 0 ? declared : declared.substring(0, open);
        Kind kind = base.equals("wemask") ? Kind.WE_MASK : base.equals("wepattern") ? Kind.WE_PATTERN
            : base.equals("weexpr") ? Kind.WE_EXPRESSION : base.equals("wepoint") ? Kind.WE_POINT
            : WorldEditLines.TYPES.contains(base) ? Kind.WE_LINE : Kind.VALUE;
        ValueType type;
        try {
            type = BuiltinTypes.registry().resolve(kind == Kind.VALUE ? declared : "string" + declared.substring(base.length()));
        } catch (IllegalArgumentException wrong) {
            throw new InputException("alias.bad_type", name + "=" + declared + ": " + wrong.getMessage(),
                "name", name, "type", declared);
        }
        String shown = base;
        if (open >= 0 && declared.endsWith(")")) {
            List<String> narrowing = new ArrayList<>();
            for (String arg : TypeRegistry.splitTop(declared.substring(open + 1, declared.length() - 1))) {
                if (!arg.startsWith("default=")) narrowing.add(arg);
            }
            if (!narrowing.isEmpty()) shown = base + "(" + String.join(",", narrowing) + ")";
        }
        return new Param(name, shown, type, kind, type.defaultText(), optional);
    }

    /** Refuses a place in braces and shows it with a {@code $}. */
    private static void refuseBraces(String body) {
        Matcher m = BRACES.matcher(body);
        while (m.find()) {
            String type = m.group(4);
            if (type != null && !BRACE_TYPES.contains(type) && BuiltinTypes.registry().get(type) == null) continue;   // SNBT
            String fixed = "rest".equals(type) ? "$..."
                : m.group(1) != null ? "$name" : "$" + (m.group(2) != null ? m.group(2) : m.group(3)).toLowerCase(java.util.Locale.ROOT);
            throw new InputException("alias.braces", "A place is written " + fixed + ", not " + m.group(),
                "place", m.group(), "fixed", fixed);
        }
    }

    /** Reads the quoted start of {@code text} into {@code inside}; returns where the text goes on, or -1 when it is open. */
    private static int unquote(String text, StringBuilder inside) {
        char quote = text.charAt(0);
        for (int i = 1; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != quote) {
                inside.append(c);
            } else if (i + 1 < text.length() && text.charAt(i + 1) == quote) {
                inside.append(c);
                i++;
            } else {
                return i + 1;
            }
        }
        return -1;
    }

    /** The words of {@code text}, split at spaces outside quotes and brackets. */
    private static List<String> words(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        int depth = 0;
        boolean quoted = false;
        for (char c : text.toCharArray()) {
            if (c == '\'') quoted = !quoted;
            else if (!quoted && c == '(') depth++;
            else if (!quoted && c == ')') depth--;
            if (Character.isWhitespace(c) && !quoted && depth <= 0) {
                if (word.length() > 0) out.add(word.toString());
                word.setLength(0);
            } else {
                word.append(c);
            }
        }
        if (word.length() > 0) out.add(word.toString());
        return out;
    }

    /** Notes the places while the template layer reads the command, so both read it by the same rules. */
    private static final class Places implements ValueTemplate.Scope {
        final Set<String> seen = new LinkedHashSet<>();
        private final Map<String, String> types;
        int rests;

        Places(Map<String, String> declared) {
            this.types = new LinkedHashMap<>(declared);
        }

        @Override public String value(String name) {
            seen.add(name);
            return "1";
        }

        /** Only a direction has parts; any other is refused here, when the alias is saved. */
        @Override public String part(String name, String part) {
            return parts(name).contains(part) ? "1" : null;
        }

        @Override public Collection<String> parts(String name) {
            String type = name.equals("facing") ? "direction" : types.getOrDefault(name, "");
            return type.replaceFirst("\\(.*", "").equals("direction") ? DIRECTION_PARTS : Collections.<String>emptyList();
        }

        @Override public Collection<String> names() {
            return seen;
        }

        @Override public boolean optionalPlaces() {
            return true;
        }

        @Override public String rest() {
            rests++;
            return "";
        }
    }
}
