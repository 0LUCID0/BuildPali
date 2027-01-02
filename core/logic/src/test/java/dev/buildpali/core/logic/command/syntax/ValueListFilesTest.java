package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.StoredBlock;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.expression.ExpressionParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** list(name): a file's lines in order where a range goes, its columns, and nothing outside the one folder. */
class ValueListFilesTest {

    private static final ValueTemplate.Scope NONE = new ValueTemplate.Scope() {
        @Override public String value(String name) { return null; }
        @Override public Collection<String> names() { return Collections.emptyList(); }
    };

    @TempDir
    Path config;
    private Path folder;

    @BeforeEach
    void write() throws IOException {
        folder = Files.createDirectory(config.resolve("lists"));
        file("names", "\uFEFFKim,101\r\n\r\n  Lee, 102 \nPark's $1,103\n");
        file("blocks", "stone\ndirt\ngold_block\n");
        ValueTemplate.setLists(new ValueListFiles(folder));
    }

    @AfterEach
    void forget() {
        ValueTemplate.setLists(new ValueListFiles(config.resolve("none")));
    }

    private void file(String name, String text) throws IOException {
        Files.write(folder.resolve(name + ".txt"), text.getBytes(StandardCharsets.UTF_8));
    }

    private static List<String> lines(String line) {
        return CommandVariables.lines(line, "edit"::equals, NONE, ExpressionParser.VALUES,
            (text, from) -> text.startsWith("at=", from) ? CommandOptions.Kind.WHOLE : CommandOptions.Kind.VALUE);
    }

    private static String refusal(String line) {
        return assertThrows(InputException.class, () -> lines(line), line).getKey();
    }

    @Test
    void aLineOfTheFileIsAValue() {
        assertEquals(Arrays.asList("bp edit set stone", "bp edit set dirt", "bp edit set gold_block"), lines("bp edit set $b for=(b=list(blocks))"));
        assertEquals(Arrays.asList("bp edit set dirt", "bp edit set gold_block"), lines("bp edit set $b for=(b=list(blocks,1..9))"));
        assertEquals(Arrays.asList("bp edit set sign(oak_sign,'Kim','101')", "bp edit set sign(oak_sign,'Lee','102')",
            "bp edit set sign(oak_sign,'Park''s $$1','103')"), lines("bp edit set sign(oak_sign,'$n[0]','$n[1]') for=(n=list(names))"));
    }

    @Test
    void aNumberPicksTheLineAndTheEndOfTheListEndsTheRange() {
        assertEquals(Arrays.asList("bp edit set stone at=11,64,0", "bp edit set dirt at=12,64,0", "bp edit set gold_block at=13,64,0"),
            lines("bp edit set $b at=11+$i,64,0 for=(i=0..50,b=list(blocks,$i))"));
    }

    @Test
    void aSignForEachLine() {
        Pattern signs = PatternParser.parse("cycle(sign(oak_sign,'$n[0]',n=list(names)))", ValueListFilesTest::block);
        String[] texts = {"Kim", "Lee", "$1"};   // a line is a text, not a template
        for (int x = 0; x < 3; x++) {
            String data = signs.apply(null, BlockPos3i.of(x, 0, 0), null).getDataKey();
            assertTrue(data.contains(texts[x]), data);
        }
    }

    private static Block block(String text) {
        int brace = text.indexOf('{');
        return StoredBlock.parse("minecraft:" + (brace < 0 ? text : text.substring(0, brace)), brace < 0 ? null : text.substring(brace));
    }

    @Test
    void onlyFilesOfTheFolder() throws IOException {
        Files.write(config.resolve("secret.txt"), Collections.singletonList("secret"));
        for (String name : new String[]{"../secret", "..\\secret", "lists/names", "names.txt", "", "/etc/passwd", "C:secret"}) {
            assertEquals("msg.parse.template.no_list", refusal("bp edit set $b for=(b=list(" + name + "))"), name);
        }
        assertEquals("msg.parse.template.no_list_near", refusal("bp edit set $b for=(b=list(block))"));
        assertEquals(Arrays.asList("blocks", "names"), new ValueListFiles(folder).names());
    }

    @Test
    void whatCannotBeUsedIsRefused() throws IOException {
        assertEquals("msg.parse.template.first_line", refusal("bp edit set $b for=(b=list(blocks,-1))"));
        assertEquals("msg.parse.template.nothing_left", refusal("bp edit set $b for=(b=list(blocks,3))"));
        assertEquals("msg.parse.template.bad_range", refusal("bp edit set $b for=(b=list(blocks,x))"));
        file("words", "stone mask=air\n");
        assertEquals("msg.parse.template.several_words", refusal("bp edit set $b for=(b=list(words))"));
        file("long", String.join("\n", Collections.nCopies(ValueTemplate.MAX_EXPANSIONS + 1, "stone")));
        assertEquals("msg.parse.template.range_too_long", refusal("bp edit set $b for=(b=list(long))"));
        Files.write(folder.resolve("big.txt"), new byte[(int) ValueListFiles.MAX_BYTES + 1]);
        assertEquals("msg.parse.template.list_too_large", refusal("bp edit set $b for=(b=list(big))"));
        Files.write(folder.resolve("korean.txt"), new byte[]{(byte) 0xB0, (byte) 0xA1});
        assertEquals("msg.parse.template.list_not_text", refusal("bp edit set $b for=(b=list(korean))"));
    }
}
