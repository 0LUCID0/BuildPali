package dev.buildpali.core.logic.type;

import dev.buildpali.api.type.BasicTypes;
import dev.buildpali.api.type.ValueType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A closed keyword set as a registry type: the words of an enum of {@link Keyword}s (any case) plus extra words that
 * mean one of them, read as the enum constant; other words for them come from the alias packs' word aliases
 * ({@code n} = {@code north}), and suggestions offer canonical words only.
 */
public final class KeywordSet<E extends Enum<E> & Keyword> implements ValueType {

    private final String name;
    private final Class<E> keywords;
    private final Map<String, E> words = new LinkedHashMap<>();
    private final List<String> canonical = new ArrayList<>();

    /** The enabled alias packs' word aliases (word to the word it stands for), shared by every set. */
    private static volatile Map<String, String> wordAliases = Collections.emptyMap();

    /** Replaces the word aliases every set reads, lower-cased; called when the enabled alias packs change. */
    public static void setWordAliases(Map<String, String> aliases) {
        Map<String, String> m = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : aliases.entrySet())
            m.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue().toLowerCase(Locale.ROOT));
        wordAliases = Collections.unmodifiableMap(m);
    }

    /**
     * @param extra words outside the enum that mean one of its constants (the axis set reads {@code north} as
     *              {@code z}); refused when one repeats a word of the set
     */
    public KeywordSet(String name, Class<E> keywords, Map<String, E> extra) {
        this.name = name;
        this.keywords = keywords;
        for (E k : keywords.getEnumConstants()) {
            add(k.word(), k);
            canonical.add(k.word());
        }
        for (Map.Entry<String, E> e : extra.entrySet()) add(e.getKey(), e.getValue());
    }

    private void add(String word, E keyword) {
        if (words.put(word.toLowerCase(Locale.ROOT), keyword) != null)
            throw new IllegalArgumentException("Word '" + word + "' twice in keyword set " + name);
    }

    @Override public String name() { return name; }
    @Override public ValueType parent() { return BasicTypes.WORD; }

    /** The constant for {@code text}: one of this set's words, or a word alias of one; null when neither. */
    private E lookup(String text) {
        if (text == null) return null;
        String w = text.toLowerCase(Locale.ROOT);
        E k = words.get(w);
        if (k != null) return k;
        String target = wordAliases.get(w);
        return target == null ? null : words.get(target);
    }

    @Override public boolean accepts(String text) {
        return lookup(text) != null;
    }

    @Override public E parse(String text) {
        E k = lookup(text);
        if (k == null) throw new IllegalArgumentException("Not a " + name + ": " + text + " (one of " + canonical + ")");
        return k;
    }

    @Override public List<String> suggestions(String prefix) {
        return BasicTypes.startingWith(canonical, prefix);
    }

    /** Every word of the set itself, lower case: canonical words and extra words (word aliases not included). */
    public List<String> acceptedWords() {
        return Collections.unmodifiableList(new ArrayList<>(words.keySet()));
    }

    /** The canonical words in declaration order. */
    public List<String> canonicalWords() {
        return Collections.unmodifiableList(canonical);
    }

    /** The enum this set reads. */
    public Class<E> keywordClass() {
        return keywords;
    }

    @Override public String toString() { return name; }
}
