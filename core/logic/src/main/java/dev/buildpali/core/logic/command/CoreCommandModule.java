package dev.buildpali.core.logic.command;
import dev.buildpali.api.command.alias.CommandAliasService;
import dev.buildpali.api.command.alias.CommandAliasStore;
import dev.buildpali.api.command.model.ArgumentSpec;
import dev.buildpali.core.logic.command.alias.CommandAliasServiceImpl;
import dev.buildpali.core.logic.command.impl.CommandRegistryImpl;
import dev.buildpali.core.logic.command.parser.CommandArgumentParser;
import dev.buildpali.core.logic.command.syntax.ArgTypeRegistry;
import java.util.List;


/**
 * Main facade for the command system in core:logic.
 * Provides unified access to CommandRegistry, parsing, and execution.
 */
public final class CoreCommandModule {

    private static final CoreCommandModule INSTANCE = new CoreCommandModule();

    private CoreCommandModule() {
        // private constructor for singleton
    }

    public static CoreCommandModule getInstance() {
        return INSTANCE;
    }

    /**
     * Creates a new CommandRegistry with an in-memory alias store.
     * This can be called per-context or globally depending on your design.
     */
    public CommandRegistryImpl createCommandRegistry(
            CommandAliasStore aliasStore) {
        CommandAliasService aliasService =
                new CommandAliasServiceImpl(aliasStore);
        return new CommandRegistryImpl(aliasService);
    }

    /**
     * Creates an argument parser for a given list of argument specifications.
     */
    public CommandArgumentParser createArgumentParser(
            List<ArgumentSpec> specs) {
        return new CommandArgumentParser(specs);
    }

    /**
     * Creates an argument type registry with default types registered.
     */
    public ArgTypeRegistry createArgTypeRegistry() {
        return new ArgTypeRegistry();
    }
}

