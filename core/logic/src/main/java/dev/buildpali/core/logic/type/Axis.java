package dev.buildpali.core.logic.type;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The axis set, used where the sign does not matter (rotation axis, flip, a circle's normal): {@code x y z}, and every
 * block direction word, which means its axis ({@code north} = {@code z}).
 */
public enum Axis implements Keyword {
    X("x"),
    Y("y"),
    Z("z"),
    /** The axis the player looks along; resolved with {@link Direction#fromLook}. */
    ME("me");

    private final String word;

    Axis(String word) {
        this.word = word;
    }

    @Override public String word() { return word; }
    @Override public String setName() { return "axis"; }

    /** The keyword type of this set: its own words plus each direction word, read as that axis. */
    public static final KeywordSet<Axis> SET = new KeywordSet<>("axis", Axis.class, directionWords());

    private static Map<String, Axis> directionWords() {
        Map<String, Axis> words = new LinkedHashMap<>();
        for (Direction d : Direction.values()) {
            if (d.relative()) continue;
            words.put(d.word(), d.axis());
        }
        return words;
    }
}
