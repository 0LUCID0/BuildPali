package dev.buildpali.core.logic.type;

import java.util.List;

/**
 * One word of a closed keyword set (a direction, an axis): its canonical word, the shorter words typed for it, and
 * the language key and icon id every surface shows, so commands, GUI, aliases and AI read one definition.
 */
public interface Keyword {

    /** The canonical English word written in commands and canonical text. */
    String word();

    /** Other words accepted as input for it ({@code n} for {@code north}); never shown as suggestions. */
    List<String> synonyms();

    /** The set this word belongs to, as a type name ({@code direction}). */
    String setName();

    /** The language key of its label: {@code keyword.<set>.<word>}. */
    default String langKey() {
        return "keyword." + setName() + "." + word();
    }

    /** The icon id: {@code <set>_<word>}. */
    default String iconId() {
        return setName() + "_" + word();
    }
}
