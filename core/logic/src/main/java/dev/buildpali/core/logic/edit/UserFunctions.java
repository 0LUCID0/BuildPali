package dev.buildpali.core.logic.edit;

import com.google.gson.Gson;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.api.command.syntax.ClosestName;
import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.pattern.PatternFunctions;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import java.io.Reader;
import java.util.*;

/** Loads typed user functions and binds their arguments while parsing native patterns and masks. */
public final class UserFunctions {
    private UserFunctions() {}
    private static volatile Map<String, Definition> definitions = Collections.emptyMap();
    private static final ThreadLocal<Scope> ACTIVE = new ThreadLocal<>();

    enum Kind { pattern, mask, number, position, offset }

    private static final class Parameter {
        String name;
        Kind type;
        String fallback;
    }

    private static final class Definition {
        String name;
        Kind type;
        List<Parameter> parameters = Collections.emptyList();
        String body;
    }

    private static final class Scope {
        final Map<String, Object> values = new HashMap<>();
        final Map<String, Definition> functions;
        final Scope parent;
        final String name;
        final int[] remaining;

        Scope(String name, Scope parent, Map<String, Definition> functions) {
            this.name = name;
            this.parent = parent;
            this.functions = functions;
            this.remaining = parent == null ? new int[]{512} : parent.remaining;
        }
    }

    /** Replaces the whole library only after every signature has passed validation. */
    public static void load(Reader reader) {
        Definition[] entries = new Gson().fromJson(reader, Definition[].class);
        if (entries == null) throw invalid("Expected a JSON array");
        Map<String, Definition> next = new HashMap<>();
        for (Definition d : entries) {
            if (d == null || !identifier(d.name) || d.type == null || d.body == null || d.body.trim().isEmpty()
                    || d.parameters == null) throw invalid("Invalid function definition");
            if (FunctionValues.reserved(d.name) || PatternFunctions.isFunction(d.name) || MaskFunctions.isFunction(d.name)
                    || next.put(d.name, d) != null) throw invalid("Reserved or duplicate function: " + d.name);
            Set<String> names = new HashSet<>();
            boolean optional = false;
            for (Parameter p : d.parameters) {
                if (p == null || p.type == null || !names.add(p.name)) throw invalid("Invalid parameter in " + d.name);
                ValueTemplate.requireFree(p.name);
                if (p.fallback != null && p.fallback.trim().isEmpty()) throw invalid("Empty default: " + p.name);
                if (optional && p.fallback == null) throw invalid("Required parameter after optional: " + p.name);
                optional = p.fallback != null;
            }
        }
        definitions = Collections.unmodifiableMap(next);
    }

    private static boolean identifier(String value) {
        return value != null && value.matches("[a-z][a-z0-9_]*");
    }

    static InputException invalid(String detail) {
        return new InputException("msg.parse.function.invalid", detail, "detail", detail);
    }

    public static boolean isParameter(String token) {
        return token.startsWith("$") && ACTIVE.get() != null;
    }

    /** The value bound to {@code $name} or {@code $(name)}: a template's notation, but bound as a typed value instead of text. */
    public static <T> T parameter(String token, Class<T> type) {
        String name = ValueTemplate.soleName(token);
        if (name == null) throw invalid("Not a parameter: " + token);
        Map<String, Object> values = ACTIVE.get().values;
        if (!values.containsKey(name)) {
            String near = ClosestName.of(name, values.keySet());
            throw invalid("Unknown parameter: " + token + (near == null ? "" : ", did you mean $" + near + "?"));
        }
        Object value = values.get(name);
        if (!type.isInstance(value)) throw invalid("Wrong type for parameter: " + token);
        return type.cast(value);
    }

    public static Pattern pattern(String name, String args, PatternParser.BlockResolver resolver) {
        return (Pattern) call(name, args, Kind.pattern, resolver);
    }

    public static Mask mask(String name, String args) {
        return (Mask) call(name, args, Kind.mask, SimpleBlock::of);
    }

    private static Object parse(Kind kind, String expression, PatternParser.BlockResolver resolver) {
        if (kind == Kind.mask) return MaskParser.parse(expression);
        if (kind == Kind.pattern) return PatternParser.parse(expression, resolver);
        return FunctionValues.parse(kind, expression, resolver);
    }

    static Object call(String name, String args, Kind result, PatternParser.BlockResolver resolver) {
        Scope parent = ACTIVE.get();
        Map<String, Definition> library = parent == null ? definitions : parent.functions;
        Definition d = library.get(name);
        if (d == null) return null;
        if (result == null ? (d.type == Kind.mask || d.type == Kind.pattern) : d.type != result) throw invalid(name + " returns " + d.type);
        Scope scope = new Scope(name, parent, library);
        int depth = 0;
        for (Scope s = parent; s != null; s = s.parent) {
            if (s.name.equals(name)) throw invalid("Recursive function: " + name);
            if (++depth >= 32) throw invalid("Function nesting exceeds 32");
        }
        if (--scope.remaining[0] < 0) throw invalid("Too many nested function calls");
        List<String> supplied = args.trim().isEmpty() ? Collections.emptyList() : MaskParser.splitTop(args, ',', false);
        if (supplied.size() > d.parameters.size()) throw invalid("Too many arguments for " + name);
        // Explicit arguments bind in the caller. Defaults can refer to earlier parameters of this call.
        for (int i = 0; i < supplied.size(); i++) {
            Parameter p = d.parameters.get(i);
            if (supplied.get(i).trim().isEmpty()) throw invalid("Missing argument: " + p.name);
            scope.values.put(p.name, parse(p.type, supplied.get(i), resolver));
        }
        ACTIVE.set(scope);
        try {
            for (int i = supplied.size(); i < d.parameters.size(); i++) {
                Parameter p = d.parameters.get(i);
                if (p.fallback == null) throw invalid("Missing argument: " + p.name);
                scope.values.put(p.name, parse(p.type, p.fallback, resolver));
            }
            return parse(d.type, d.body, resolver);
        } finally {
            if (parent == null) ACTIVE.remove();
            else ACTIVE.set(parent);
        }
    }
}
