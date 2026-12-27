package dev.buildpali.core.logic.edit.mask;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.api.msg.InputException;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Refused input carries a lang key the player's language can show, and keeps its English message for logs.
 */
class InputExceptionKeysTest {

    @Test
    void maskParserRefusalHasItsKeyAndEnglishText() {
        InputException e = assertThrows(InputException.class, () -> MaskParser.parse("#"));
        assertEquals("msg.parse.mask.tag_mask_needs_tag_wool", e.getKey());
        assertEquals("Tag mask needs a tag: #wool", e.getMessage());
    }

    @Test
    void expressionMaskCarriesTheParserRefusalAsAValue() {
        InputException e = assertThrows(InputException.class, () -> new ExpressionMask("nosuchfn(1)"));
        assertEquals("msg.parse.mask.bad_expression", e.getKey());
        Object[] args = e.getArgs();
        Object error = null;
        for (int i = 0; i + 1 < args.length; i += 2) if ("error".equals(args[i])) error = args[i + 1];
        assertTrue(error instanceof InputException, "the inner refusal is passed whole, to be translated too: " + error);
        assertEquals("msg.parse.expr.unknown_function", ((InputException) error).getKey());
        assertTrue(e.getMessage().contains("Unknown function: nosuchfn"), e.getMessage());
    }

    /** Every key thrown in the logic code and the api's command syntax is in both lang files, and every name it passes is a placeholder there. */
    @Test
    void everyThrownKeyIsInBothLangFilesWithItsPlaceholders() throws IOException {
        Path lang = Paths.get("../mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang");
        JsonObject en = JsonParser.parseString(new String(Files.readAllBytes(lang.resolve("en_us.json")), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject ko = JsonParser.parseString(new String(Files.readAllBytes(lang.resolve("ko_kr.json")), StandardCharsets.UTF_8)).getAsJsonObject();
        Pattern thrown = Pattern.compile("new (?:Input|Template)Exception\\((?:at,|i,)?\\s*(?:[^\"]*\\?\\s*)?\"(msg\\.parse\\.[a-z0-9_.]+)\"(?:\\s*:\\s*\"(msg\\.parse\\.[a-z0-9_.]+)\")?([^;]*);", Pattern.DOTALL);
        Pattern named = Pattern.compile(",\\s*\"([a-zA-Z]\\w*)\"\\s*,");
        List<String> problems = new ArrayList<>();
        int keys = 0;
        try (Stream<Path> files = Stream.concat(Files.walk(Paths.get("src/main/java")),
                Files.walk(Paths.get("../../api/src/main/java/dev/buildpali/api/command/syntax")))) {
            for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                String src = new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
                Matcher m = thrown.matcher(src);
                while (m.find()) {
                    for (String key : new String[]{m.group(1), m.group(2)}) {
                        if (key == null) continue;
                        keys++;
                        if (!en.has(key) || !ko.has(key)) { problems.add(f.getFileName() + ": " + key + " missing"); continue; }
                        Matcher n = named.matcher(m.group(3) + ",");
                        while (n.find()) {
                            String ph = "{" + n.group(1) + "}";
                            if (!en.get(key).getAsString().contains(ph) || !ko.get(key).getAsString().contains(ph)) {
                                problems.add(f.getFileName() + ": " + key + " has no " + ph);
                            }
                        }
                    }
                }
            }
        }
        assertTrue(keys > 80, "found " + keys + " thrown keys");
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }
}
