package dev.buildpali.core.logic.command.syntax;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The one place a one-letter flag gets its meaning: built-in letters fixed for every command, plus each player's own
 * letters, each expanding to {@code name=value} options.
 */
public final class FlagDictionary {

    private static final Map<Character, String> BUILT_IN;
    static {
        Map<Character, String> m = new TreeMap<>();
        m.put('s', "moveselection=true");
        m.put('a', "skipair=true");
        m.put('o', "origin=true");
        m.put('e', "entities=true");
        m.put('b', "biomes=true");
        m.put('h', "hollow=true");
        m.put('f', "filled=true");
        m.put('c', "copy=true");
        m.put('d', "states=true");
        m.put('r', "armorstands=true");
        BUILT_IN = Collections.unmodifiableMap(m);
    }

    private final Map<String, Map<Character, String>> user = new ConcurrentHashMap<>();

    /** The built-in letters and what each expands to. */
    public static Map<Character, String> builtIn() {
        return BUILT_IN;
    }

    /**
     * Gives {@code owner} the flag {@code -letter}, expanding to {@code expansion} ("algo=prim shape=circle").
     *
     * @throws OptionException when the letter is not a-z, is a built-in letter, or the expansion is not name=value words
     */
    public void define(String owner, char letter, String expansion) throws OptionException {
        if (letter < 'a' || letter > 'z') throw new OptionException("bad_letter", String.valueOf(letter));
        if (BUILT_IN.containsKey(letter)) throw new OptionException("built_in", String.valueOf(letter));
        if (CommandOptions.pairs(expansion).isEmpty()) throw new OptionException("not_an_option", String.valueOf(expansion));
        user.computeIfAbsent(owner, k -> new ConcurrentHashMap<>()).put(letter, expansion.trim());
    }

    /** Removes {@code owner}'s flag; true when there was one. */
    public boolean remove(String owner, char letter) {
        Map<Character, String> mine = user.get(owner);
        return mine != null && mine.remove(letter) != null;
    }

    /** {@code owner}'s own flags, letter order. */
    public Map<Character, String> userFlags(String owner) {
        if (owner == null) return Collections.emptyMap();
        Map<Character, String> mine = user.get(owner);
        return mine == null ? Collections.<Character, String>emptyMap() : new TreeMap<>(mine);
    }

    /** Every owner's flags, for saving. */
    public Map<String, Map<Character, String>> allUserFlags() {
        Map<String, Map<Character, String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, Map<Character, String>> e : user.entrySet()) out.put(e.getKey(), new TreeMap<>(e.getValue()));
        return out;
    }

    /** What {@code -letter} means for {@code owner}: built-in first, then their own; null when nothing. */
    public String expansion(String owner, char letter) {
        String b = BUILT_IN.get(letter);
        if (b != null) return b;
        Map<Character, String> mine = owner == null ? null : user.get(owner);
        return mine == null ? null : mine.get(letter);
    }
}
