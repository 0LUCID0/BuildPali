package dev.buildpali.core.logic.command.alias;

import dev.buildpali.api.command.alias.CommandAliasDefinition;
import dev.buildpali.api.command.alias.CommandAliasService;
import dev.buildpali.api.command.alias.CommandAliasStore;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Default implementation of CommandAliasService.
 * Manages command aliases with in-memory storage.
 */
public class CommandAliasServiceImpl implements CommandAliasService {

    private final CommandAliasStore store;
    private final Map<String, CommandAliasDefinition> globalAliases = new HashMap<>();

    public CommandAliasServiceImpl(CommandAliasStore store) {
        this.store = Objects.requireNonNull(store, "store");
        reload();
    }

    @Override
    public String expand(String rawLine, String playerId) {
        Objects.requireNonNull(rawLine, "rawLine");
        String trimmed = rawLine.trim();
        if (trimmed.isEmpty()) {
            return rawLine;
        }
        int ws = -1;
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))) {
                ws = i;
                break;
            }
        }
        String alias = ws >= 0 ? trimmed.substring(0, ws) : trimmed;
        CommandAliasDefinition def = getVisibleAliases(playerId).get(alias);
        if (def == null) {
            return rawLine;
        }
        String expanded = def.getExpansion();
        if (ws >= 0) {
            String remainder = trimmed.substring(ws + 1).trim();
            if (!remainder.isEmpty()) {
                expanded = expanded + " " + remainder;
            }
        }
        return expanded;
    }

    @Override
    public void reload() {
        synchronized (globalAliases) {
            globalAliases.clear();
            store.loadAliases("global").forEach(globalAliases::put);
        }
    }

    @Override
    public Map<String, CommandAliasDefinition> getAliases(String playerId) {
        return Collections.unmodifiableMap(getVisibleAliases(playerId));
    }

    private Map<String, CommandAliasDefinition> getVisibleAliases(String playerId) {
        if (playerId == null || playerId.isEmpty()) {
            return globalAliases;
        }
        Map<String, CommandAliasDefinition> combined = new HashMap<>(globalAliases);
        store.loadAliases("player:" + playerId).forEach(combined::put);
        return combined;
    }
}
