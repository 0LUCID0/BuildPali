package dev.buildpali.core.logic.command.impl;

import dev.buildpali.api.command.alias.CommandAliasService;
import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.spi.CommandHandler;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Implementation of CommandRegistry.
 * Manages command registration and retrieval.
 */
public class CommandRegistryImpl implements CommandRegistry {

    private final Map<String, CommandSpec> specsByName = new HashMap<>();
    private final Map<String, CommandHandler> handlersByName = new HashMap<>();
    public CommandRegistryImpl(CommandAliasService aliasService) {
        Objects.requireNonNull(aliasService, "aliasService cannot be null");
    }

    @Override
    public synchronized void register(CommandSpec spec, CommandHandler handler) {
        Objects.requireNonNull(spec, "spec cannot be null");
        Objects.requireNonNull(handler, "handler cannot be null");

        String name = spec.getMeta().getName();
        specsByName.put(name, spec);
        handlersByName.put(name, handler);
    }

    @Override
    public synchronized void unregister(String name) {
        Objects.requireNonNull(name, "name cannot be null");

        specsByName.remove(name);
        handlersByName.remove(name);
        // Note: alias removal should be done separately through CommandAliasService if needed
    }

    private synchronized CommandSpec getSpec(String name) {
        Objects.requireNonNull(name, "name cannot be null");
        return specsByName.get(name);
    }

    @Override
    public synchronized CommandSpec getCommand(String name) {
        return getSpec(name);
    }

    @Override
    public synchronized CommandHandler getHandler(String name) {
        Objects.requireNonNull(name, "name cannot be null");
        return handlersByName.get(name);
    }

    @Override
    public synchronized boolean hasCommand(String name) {
        Objects.requireNonNull(name, "name cannot be null");
        return specsByName.containsKey(name);
    }

    public synchronized java.util.Collection<CommandSpec> getAllSpecs() {
        return new java.util.ArrayList<>(specsByName.values());
    }
}
