package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** WorldEdit's CraftScripts as scripts of /bp commands: what a script's lines become. */
class CommandScriptsTest {

    @Test
    void commentsAndBlanksGoPrefixesDropAndArgumentsFillIn() {
        List<String> out = CommandScripts.expand(Arrays.asList(
            "# a tower",
            "",
            "/bp selection pos1 $x $y $z",
            "bp selection pos2 $x $2 $z",
            "edit set $1",
            "gen blob $* $9"),
            new String[]{"stone", "80"}, 10, 64, -5);
        assertEquals(Arrays.asList(
            "selection pos1 10 64 -5",
            "selection pos2 10 80 -5",
            "edit set stone",
            "gen blob stone 80"), out);
    }
}
