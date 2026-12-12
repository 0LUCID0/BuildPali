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
 * A closed keyword set as a registry type: the words of an enum of {@link Keyword}s (canonical words and synonyms,
 * any case) plus extra words that mean one of them, read as the enum constant; suggestions offer canonical words only.
 */
public final class KeywordSet<E extends Enum<E> & Keyword> implements ValueType {

    private final String name;
    private final Class<E> keywords;
    private final Map<String, E> words = new LinkedHashMap<>();
    private final List<String> canonical = new ArrayList<>();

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
            for (String s : k.synonyms()) add(s, k);
        }
        for (Map.Entry<String, E> e : extra.entrySet()) add(e.getKey(), e.getValue());
    }

    private void add(String word, E keyword) {
        if (words.put(word.toLowerCase(Locale.ROOT), keyword) != null)
            throw new IllegalArgumentException("Word '" + word + "' twice in keyword set " + name);
    }

    @Override public String name() { return name; }
    @Override public ValueType parent() { return BasicTypes.WORD; }

    @Override public boolean accepts(String text) {
        return text != null && words.containsKey(text.toLowerCase(Locale.ROOT));
    }

    @Override public E parse(String text) {
        E k = text == null ? null : words.get(text.toLowerCase(Locale.ROOT));
        if (k == null) throw new IllegalArgumentException("Not a " + name + ": " + text + " (one of " + canonical + ")");
        return k;
    }

    @Override public List<String> suggestions(String prefix) {
        return BasicTypes.startingWith(canonical, prefix);
    }

    /** Every accepted word, lower case: canonical words, synonyms and extra words. */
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
