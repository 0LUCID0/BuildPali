package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.core.logic.command.alias.AliasTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Checks the /bp command paths against the structure rules (one command, one path), so a path that breaks them
 * fails a test instead of reaching players.
 *
 * <p>Parts:
 * <ul>
 *   <li>rules over the path list: catch-all category, literal naming, retired literals, option words,
 *       free-text options, mirrored subtrees, synonyms, mirror commands</li>
 *   <li>alias targets that no path answers</li>
 * </ul>
 *
 * <p>Paths are the lines of the harness tree dump ("bp edit set &lt;pattern&gt;"): literals as words, arguments as
 * {@code <name>}.
 */
public final class CommandTreeLint {

    private CommandTreeLint() {}

    /** A category whose name says nothing about what it holds. */
    static final String CATCH_ALL = "util";
    /** Arguments that take options as free text, each command reading them its own way. */
    static final Set<String> FREE_TEXT = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("<flags>", "<options>")));
    /** Commands that only repeat another path (the old sys limit passed its words on to util limit). */
    static final List<String> MIRRORS = Collections.unmodifiableList(Arrays.asList("bp system limit <args>", "bp system help"));
    /** Short name to the full name the tree keeps; both under one parent is a synonym. */
    static final Map<String, String> SYNONYMS;
    static {
        Map<String, String> m = new TreeMap<>();
        m.put("cyl", "cylinder");
        m.put("s", "sphere");
        m.put("ex", "extinguish");
        m.put("j", "jumpto");
        m.put("sp", "superpickaxe");
        m.put("outline", "faces");
        m.put("fixblocks", "update");
        m.put("gtransform", "transform");
        m.put("gtexture", "texture");
        m.put("smask", "source");
        m.put("branch", "branches");
        SYNONYMS = Collections.unmodifiableMap(m);
    }
    /** Two subtrees with this many identical paths are the same commands registered twice. */
    static final int MIRROR_MIN_PATHS = 20;
    private static final Pattern LOWERCASE_ALNUM = Pattern.compile("^[a-z0-9]+$");
    /** Retired legacy literals that must never re-enter the /bp command tree. */
    static final Set<String> RETIRED_LITERALS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "delarchive", "archiveinfo", "delregion", "clearregions", "delsnap",
        "listall", "listglobal", "listroot", "unglobal", "unroot",
        "gtransform", "gtexture", "smask", "deltree", "repl", "slots", "archives")));

    /** Every rule break, grouped by rule ("option: bp clipboard paste -a"); empty when the tree keeps the rules. */
    public static List<String> check(Collection<String> paths, Map<String, String> aliases) {
        List<List<String>> split = new ArrayList<>();
        for (String p : paths) {
            if (p == null || p.trim().isEmpty() || p.contains("->")) continue;
            split.add(Arrays.asList(p.trim().split("\\s+")));
        }
        List<String> out = new ArrayList<>();
        catchAll(split, out);
        naming(split, out);
        retired(split, out);
        optionWords(split, out);
        mirroredSubtrees(split, out);
        synonyms(split, out);
        mirrors(split, out);
        aliasTargets(split, aliases, out);
        return out;
    }

    private static void naming(List<List<String>> paths, List<String> out) {
        TreeSet<String> bad = new TreeSet<>();
        for (List<String> t : paths) {
            for (int i = 1; i < t.size(); i++) {
                String tok = t.get(i);
                if (!isArg(tok) && !LOWERCASE_ALNUM.matcher(tok).matches()) {
                    bad.add(String.join(" ", t.subList(0, i + 1)));
                }
            }
        }
        for (String b : bad) out.add("naming: " + b);
    }

    private static void retired(List<List<String>> paths, List<String> out) {
        TreeSet<String> found = new TreeSet<>();
        for (List<String> t : paths) {
            for (int i = 1; i < t.size(); i++) {
                String tok = t.get(i);
                if (!isArg(tok) && RETIRED_LITERALS.contains(tok)) {
                    found.add(String.join(" ", t.subList(0, i + 1)));
                }
            }
        }
        for (String f : found) out.add("retired: " + f);
    }

    private static boolean isArg(String token) {
        return token.startsWith("<");
    }

    private static void catchAll(List<List<String>> paths, List<String> out) {
        for (List<String> t : paths) {
            if (t.size() > 1 && t.get(1).equals(CATCH_ALL)) {
                out.add("catch-all: bp " + CATCH_ALL);
                return;
            }
        }
    }

    private static void optionWords(List<List<String>> paths, List<String> out) {
        TreeSet<String> words = new TreeSet<>();
        TreeSet<String> freeText = new TreeSet<>();
        for (List<String> t : paths) {
            boolean seenArg = false;
            for (int i = 2; i < t.size(); i++) {
                String tok = t.get(i);
                if (isArg(tok)) {
                    seenArg = true;
                    if (FREE_TEXT.contains(tok)) freeText.add(String.join(" ", t.subList(0, i + 1)));
                } else if (tok.startsWith("-") || seenArg) {
                    words.add(String.join(" ", t.subList(0, i + 1)));
                }
            }
        }
        for (String w : words) out.add("option: " + w);
        for (String f : freeText) out.add("free-text: " + f);
    }

    private static void mirroredSubtrees(List<List<String>> paths, List<String> out) {
        Map<String, TreeSet<String>> suffixes = new HashMap<>();
        for (List<String> t : paths) {
            for (int k = 2; k <= t.size(); k++) {
                if (isArg(t.get(k - 1))) break;
                String prefix = String.join(" ", t.subList(0, k));
                suffixes.computeIfAbsent(prefix, x -> new TreeSet<>()).add(String.join(" ", t.subList(k, t.size())));
            }
        }
        Map<TreeSet<String>, TreeSet<String>> bySuffixes = new HashMap<>();
        for (Map.Entry<String, TreeSet<String>> e : suffixes.entrySet()) {
            if (e.getValue().size() < MIRROR_MIN_PATHS) continue;
            bySuffixes.computeIfAbsent(e.getValue(), x -> new TreeSet<>()).add(e.getKey());
        }
        TreeSet<String> found = new TreeSet<>();
        for (TreeSet<String> prefixes : bySuffixes.values()) {
            if (prefixes.size() > 1) found.add(String.join(" = ", prefixes));
        }
        for (String f : found) out.add("mirror-subtree: " + f);
    }

    private static void synonyms(List<List<String>> paths, List<String> out) {
        Map<String, Set<String>> children = new TreeMap<>();
        for (List<String> t : paths) {
            for (int i = 1; i < t.size(); i++) {
                if (isArg(t.get(i))) break;
                children.computeIfAbsent(String.join(" ", t.subList(0, i)), x -> new TreeSet<>()).add(t.get(i));
            }
        }
        for (Map.Entry<String, Set<String>> e : children.entrySet()) {
            for (Map.Entry<String, String> s : SYNONYMS.entrySet()) {
                if (e.getValue().contains(s.getKey()) && e.getValue().contains(s.getValue())) {
                    out.add("synonym: " + e.getKey() + " " + s.getKey() + " = " + s.getValue());
                }
            }
        }
    }

    private static void mirrors(List<List<String>> paths, List<String> out) {
        for (String m : MIRRORS) {
            List<String> mt = Arrays.asList(m.split(" "));
            for (List<String> t : paths) {
                if (t.size() >= mt.size() && t.subList(0, mt.size()).equals(mt)) {
                    out.add("mirror: " + m);
                    break;
                }
            }
        }
    }

    /** Literal children by word, plus one child standing for any argument. */
    private static final class Node {
        final Map<String, Node> literals = new LinkedHashMap<>();
        Node arg;
    }

    private static void aliasTargets(List<List<String>> paths, Map<String, String> aliases, List<String> out) {
        if (aliases == null || aliases.isEmpty()) return;
        Node root = new Node();
        for (List<String> t : paths) {
            Node n = root;
            for (String tok : t) {
                if (isArg(tok)) {
                    if (n.arg == null) n.arg = new Node();
                    n = n.arg;
                } else {
                    n = n.literals.computeIfAbsent(tok, x -> new Node());
                }
            }
        }
        for (Map.Entry<String, String> e : new TreeMap<>(aliases).entrySet()) {
            String target = AliasTemplate.bodyOf(e.getValue() == null ? "" : e.getValue().trim());
            if (target.startsWith("/")) target = target.substring(1);
            if (!target.startsWith("bp ") && !target.equals("bp")) continue;
            if (!resolves(root, target.split("\\s+"))) out.add("alias: " + e.getKey() + " -> " + e.getValue());
        }
    }

    private static boolean resolves(Node root, String[] tokens) {
        Node n = root;
        for (String tok : tokens) {
            if (tok.startsWith("$")) return true;
            Node next = n.literals.get(tok);
            if (next != null) {
                n = next;
            } else if (n.arg != null) {
                return true;
            } else {
                return false;
            }
        }
        return true;
    }
}
