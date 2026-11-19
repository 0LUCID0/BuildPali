package dev.buildpali.core.logic.command;

import dev.buildpali.api.command.alias.CommandAliasDefinition;
import dev.buildpali.api.command.alias.CommandAliasStore;
import dev.buildpali.api.command.model.ArgumentSpec;
import dev.buildpali.api.command.model.CommandMeta;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.syntax.ArgType;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.command.impl.CommandRegistryImpl;
import dev.buildpali.core.logic.command.parser.CommandArgumentParser;
import dev.buildpali.core.logic.command.syntax.ArgTypeRegistry;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for SC-03 CommandSpec argument validation, parsing, and type registry.
 */
public class CommandSpecValidationTest {

    @Test
    public void argumentParserParsesTypedValuesAndAppliesDefaults() {
        List<ArgumentSpec> specs = Arrays.asList(
                new ArgumentSpec("pattern", ArgType.STRING, true, null),
                new ArgumentSpec("radius", ArgType.INT, false, 5),
                new ArgumentSpec("density", ArgType.DOUBLE, false, 0.75),
                new ArgumentSpec("hollow", ArgType.BOOLEAN, false, false),
                new ArgumentSpec("note", ArgType.RAW_REST, false, null)
        );
        CommandArgumentParser parser = CoreCommandModule.getInstance().createArgumentParser(specs);

        Map<String, Object> withDefaults = parser.parse(new String[]{"minecraft:stone"});
        assertEquals("minecraft:stone", withDefaults.get("pattern"));
        assertEquals(Integer.valueOf(5), withDefaults.get("radius"));
        assertEquals(0.75, (Double) withDefaults.get("density"), 1e-9);
        assertEquals(Boolean.FALSE, withDefaults.get("hollow"));
        assertFalse(withDefaults.containsKey("note"));

        Map<String, Object> explicit = parser.parse(new String[]{"oak_planks", "12", "0.5", "yes", "wall"});
        assertEquals("oak_planks", explicit.get("pattern"));
        assertEquals(Integer.valueOf(12), explicit.get("radius"));
        assertEquals(0.5, (Double) explicit.get("density"), 1e-9);
        assertEquals(Boolean.TRUE, explicit.get("hollow"));
        assertEquals("wall", explicit.get("note"));
    }

    @Test
    public void argumentParserRejectsMissingRequiredAndInvalidValues() {
        List<ArgumentSpec> specs = Arrays.asList(
                new ArgumentSpec("target", ArgType.STRING, true, null),
                new ArgumentSpec("enabled", ArgType.BOOLEAN, false, true)
        );
        CommandArgumentParser parser = CoreCommandModule.getInstance().createArgumentParser(specs);

        InputException missing = assertThrows(InputException.class, () -> parser.parse(new String[0]));
        assertEquals("msg.parse.arg.missing_required_argument", missing.getKey());

        InputException badBool = assertThrows(InputException.class, () -> parser.parse(new String[]{"stone", "maybe"}));
        assertEquals("msg.parse.arg.invalid_boolean_value", badBool.getKey());
    }

    @Test
    public void argTypeRegistryAndCommandSpecIntegration() {
        ArgTypeRegistry typeRegistry = CoreCommandModule.getInstance().createArgTypeRegistry();
        for (ArgType type : ArgType.values()) {
            assertEquals(type, typeRegistry.get(type));
        }

        CommandAliasStore emptyStore = new CommandAliasStore() {
            @Override public Map<String, CommandAliasDefinition> loadAliases(String profileId) { return Collections.emptyMap(); }
            @Override public void saveAliases(String profileId, Map<String, CommandAliasDefinition> aliases) {}
        };
        CommandRegistryImpl registry = CoreCommandModule.getInstance().createCommandRegistry(emptyStore);

        CommandMeta meta = new CommandMeta("sphere", Arrays.asList("sph"), "Create a sphere", "buildpali.shape", "//sphere <pattern> <radius>");
        List<ArgumentSpec> args = Arrays.asList(
                new ArgumentSpec("pattern", ArgType.PATTERN, true, null),
                new ArgumentSpec("radius", ArgType.INT, true, 5)
        );
        CommandSpec spec = new CommandSpec(meta, args, Collections.emptyList());

        registry.register(spec, ctx -> 1);
        CommandSpec loaded = registry.getCommand("sphere");
        assertNotNull(loaded);
        assertEquals(2, loaded.getArguments().size());
        assertEquals("buildpali.shape", loaded.getMeta().permission());
    }
}
