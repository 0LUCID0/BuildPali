package dev.buildpali.ai.logic.golden;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Loads and validates the golden set file, so a broken case fails at load time instead of silently scoring zero.
 *
 * <p>File shape: {@code {"version", "defaultContext", "categories": [...], "cases": [{"id", "category", "intent",
 * "context"?, "accept": ["bp edit set : stone", ...]}]}}. In an accept string the words before {@code " : "} are the
 * command path and the words after it the argument specs ({@link GoldenCase.Form}).</p>
 */
public final class GoldenSet {

    /** Classpath location of the shipped set. */
    public static final String DEFAULT_RESOURCE = "/ai/golden/intent-commands.json";

    private final int version;
    private final List<String> categories;
    private final List<GoldenCase> cases;

    private GoldenSet(int version, List<String> categories, List<GoldenCase> cases) {
        this.version = version;
        this.categories = Collections.unmodifiableList(categories);
        this.cases = Collections.unmodifiableList(cases);
    }

    /** @return the set version; raise it when cases change meaning so old scores are not compared with new ones. */
    public int version() { return version; }

    /** @return the declared categories in file order. */
    public List<String> categories() { return categories; }

    /** @return the cases in file order. */
    public List<GoldenCase> cases() { return cases; }

    /** Loads the set shipped in this module. */
    public static GoldenSet loadDefault() throws IOException {
        InputStream in = GoldenSet.class.getResourceAsStream(DEFAULT_RESOURCE);
        if (in == null) throw new IOException("golden set resource missing: " + DEFAULT_RESOURCE);
        try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return load(r);
        }
    }

    /**
     * Parses and validates a set.
     *
     * @throws IllegalArgumentException when a case has no id, a duplicate id, an undeclared category, no intent, or
     *                                  no accept form, or a form without a path
     */
    public static GoldenSet load(Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        int version = root.has("version") ? root.get("version").getAsInt() : 1;
        String defaultContext = root.has("defaultContext") ? root.get("defaultContext").getAsString() : "";
        List<String> categories = new ArrayList<>();
        for (JsonElement e : root.getAsJsonArray("categories")) categories.add(e.getAsString());
        Set<String> declared = new LinkedHashSet<>(categories);

        List<GoldenCase> cases = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JsonElement e : root.getAsJsonArray("cases")) {
            JsonObject c = e.getAsJsonObject();
            String id = string(c, "id", "?");
            if (!ids.add(id)) throw new IllegalArgumentException("duplicate golden case id: " + id);
            String category = string(c, "category", id);
            if (!declared.contains(category)) {
                throw new IllegalArgumentException(id + ": category not declared: " + category);
            }
            String intent = string(c, "intent", id);
            String context = c.has("context") ? c.get("context").getAsString() : defaultContext;
            JsonArray accept = c.getAsJsonArray("accept");
            if (accept == null || accept.size() == 0) throw new IllegalArgumentException(id + ": no accept form");
            List<GoldenCase.Form> forms = new ArrayList<>();
            for (JsonElement a : accept) forms.add(parseForm(id, a.getAsString()));
            cases.add(new GoldenCase(id, category, intent, context, forms));
        }
        return new GoldenSet(version, categories, cases);
    }

    /** Parses {@code "bp edit set : stone"} into a form; without {@code " : "} the whole string is the path. */
    static GoldenCase.Form parseForm(String id, String spec) {
        int colon = spec.indexOf(" : ");
        String pathPart = colon < 0 ? spec : spec.substring(0, colon);
        String argPart = colon < 0 ? "" : spec.substring(colon + 3);
        List<String> path = GoldenScorer.normalize(pathPart);
        if (path.isEmpty()) throw new IllegalArgumentException(id + ": accept form without a path: " + spec);
        List<String> args = new ArrayList<>();
        for (String a : argPart.trim().split("\\s+")) {
            if (!a.isEmpty()) args.add(a.toLowerCase(java.util.Locale.ROOT).replace("minecraft:", ""));
        }
        return new GoldenCase.Form(path, args);
    }

    private static String string(JsonObject o, String key, String where) {
        JsonElement e = o.get(key);
        if (e == null || e.getAsString().trim().isEmpty()) {
            throw new IllegalArgumentException(where + ": missing " + key + " (fields: " + Arrays.toString(o.keySet().toArray()) + ")");
        }
        return e.getAsString();
    }
}
