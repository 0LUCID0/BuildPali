package dev.buildpali.core.logic.command.impl;
import java.util.Collection;


import dev.buildpali.api.command.alias.CommandAliasService;
import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.spi.CommandHandler;
import dev.buildpali.core.logic.registry.SimpleStringRegistry;
import java.util.Objects;

/**
 * Thread-safe store of command specs and their handlers by name, used to register, remove and find commands.
 * Manages command registration and retrieval.
 */
public class CommandRegistryImpl implements CommandRegistry {

    private final SimpleStringRegistry<CommandSpec> specsByName = new SimpleStringRegistry<>();
    private final SimpleStringRegistry<CommandHandler> handlersByName = new SimpleStringRegistry<>();
    public CommandRegistryImpl(CommandAliasService aliasService) {
        Objects.requireNonNull(aliasService, "aliasService cannot be null");
    }

    @Override
    public synchronized void register(CommandSpec spec, CommandHandler handler) {
        Objects.requireNonNull(spec, "spec cannot be null");
        Objects.requireNonNull(handler, "handler cannot be null");

        String name = spec.getMeta().getName();
        specsByName.register(name, spec);
        handlersByName.register(name, handler);
    }

    @Override
    public synchronized void unregister(String name) {
        String normalized = requireName(name);

        specsByName.unregister(normalized);
        handlersByName.unregister(normalized);
        // Note: alias removal should be done separately through CommandAliasService if needed
    }

    private synchronized CommandSpec getSpec(String name) {
        return specsByName.get(requireName(name));
    }

    @Override
    public synchronized CommandSpec getCommand(String name) {
        return getSpec(name);
    }

    @Override
    public synchronized CommandHandler getHandler(String name) {
        return handlersByName.get(requireName(name));
    }

    @Override
    public synchronized boolean hasCommand(String name) {
        return specsByName.contains(requireName(name));
    }

    public synchronized Collection<CommandSpec> getAllSpecs() {
        return specsByName.values();
    }

    private String requireName(String name) {
        return Objects.requireNonNull(name, "name cannot be null");
    }
}
