package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.api.command.model.ArgumentSpec;
import dev.buildpali.api.command.model.CommandMeta;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.syntax.ArgType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Schema contract test comparing generated MCP v1 schemas against the pinned resource file.
 */
public class McpSchemaContractTest {

    @Test
    public void generatedV1SchemaMatchesPinnedResourceFile() throws IOException {
        JsonObject generated = McpSchemaGenerator.generateV1ToolsSchema();
        assertEquals("v1", generated.get("schemaVersion").getAsString());

        String pinnedJson;
        try (InputStream is = McpSchemaContractTest.class.getResourceAsStream("/mcp/mcp-tools-v1.schema.json")) {
            assertNotNull(is, "Pinned schema resource /mcp/mcp-tools-v1.schema.json must exist");
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) >= 0) {
                baos.write(buf, 0, n);
            }
            pinnedJson = new String(baos.toByteArray(), StandardCharsets.UTF_8);
        }

        JsonObject pinned = JsonParser.parseString(pinnedJson).getAsJsonObject();
        assertEquals(pinned, generated, "Generated MCP v1 schema drifted from pinned /mcp/mcp-tools-v1.schema.json");

        Set<String> expectedTools = new LinkedHashSet<>(Arrays.asList(
                "selection.get", "selection.set",
                "region.read", "region.inspect",
                "edit.propose", "edit.apply", "edit.discard",
                "clipboard.copy", "clipboard.paste",
                "history.list", "history.undo",
                "command.list", "command.run", "command.validate"
        ));
        Set<String> actualTools = new LinkedHashSet<>();
        for (JsonElement elem : generated.getAsJsonArray("tools")) {
            actualTools.add(elem.getAsJsonObject().get("name").getAsString());
        }
        assertEquals(expectedTools, actualTools);
    }

    @Test
    public void generatesToolSchemaFromCommandSpec() {
        CommandMeta meta = new CommandMeta(
                "sphere",
                Collections.singletonList("sph"),
                "Generate a sphere",
                "buildpali.generate",
                "//sphere <pattern> <radius> [hollow]");
        CommandSpec spec = new CommandSpec(
                meta,
                Arrays.asList(
                        new ArgumentSpec("pattern", ArgType.PATTERN, true, null),
                        new ArgumentSpec("radius", ArgType.INT, true, null),
                        new ArgumentSpec("hollow", ArgType.BOOLEAN, false, false)),
                Collections.emptyList());

        JsonObject schema = McpSchemaGenerator.toCommandToolSchema(spec);
        assertEquals("sphere", schema.get("name").getAsString());
        assertEquals("buildpali.generate", schema.get("permission").getAsString());

        JsonObject inputSchema = schema.getAsJsonObject("inputSchema");
        JsonObject props = inputSchema.getAsJsonObject("properties");
        assertEquals("string", props.getAsJsonObject("pattern").get("type").getAsString());
        assertEquals("integer", props.getAsJsonObject("radius").get("type").getAsString());
        assertEquals("boolean", props.getAsJsonObject("hollow").get("type").getAsString());
        assertEquals("false", props.getAsJsonObject("hollow").get("default").getAsString());

        assertEquals(2, inputSchema.getAsJsonArray("required").size());
        assertEquals("pattern", inputSchema.getAsJsonArray("required").get(0).getAsString());
        assertEquals("radius", inputSchema.getAsJsonArray("required").get(1).getAsString());
    }
}
