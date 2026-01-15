package dev.buildpali.core.logic.command;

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
    public dev.buildpali.core.logic.command.impl.CommandRegistryImpl createCommandRegistry(
            dev.buildpali.api.command.alias.CommandAliasStore aliasStore) {
        dev.buildpali.api.command.alias.CommandAliasService aliasService =
                new dev.buildpali.core.logic.command.alias.CommandAliasServiceImpl(aliasStore);
        return new dev.buildpali.core.logic.command.impl.CommandRegistryImpl(aliasService);
    }

    /**
     * Creates an argument parser for a given list of argument specifications.
     */
    public dev.buildpali.core.logic.command.parser.CommandArgumentParser createArgumentParser(
            java.util.List<dev.buildpali.api.command.model.ArgumentSpec> specs) {
        return new dev.buildpali.core.logic.command.parser.CommandArgumentParser(specs);
    }

    /**
     * Creates an argument type registry with default types registered.
     */
    public dev.buildpali.core.logic.command.syntax.ArgTypeRegistry createArgTypeRegistry() {
        return new dev.buildpali.core.logic.command.syntax.ArgTypeRegistry();
    }
}

