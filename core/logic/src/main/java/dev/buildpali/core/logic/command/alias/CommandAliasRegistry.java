package dev.buildpali.core.logic.command.alias;

import java.util.*;
import java.util.function.Function;

/**
 * Command alias system for BuildPali.
 * Allows users to create shortcuts for full command phrases.
 */
public class CommandAliasRegistry {

    private final AliasMemoryStore storage = new AliasMemoryStore();

    public CommandAliasRegistry() {
        this(true);
    }

    public CommandAliasRegistry(boolean loadDefaultPresets) {
        if (loadDefaultPresets) {
            loadDefaultPresets();
        }
    }

    public void loadDefaultPresets() {
        Map<String, String> presets = PresetAliasLoader.loadFromResource(
            CommandAliasRegistry.class.getClassLoader(), "presets/we_compat.json");
        PresetAliasLoader.registerIntoRegistry(presets, PresetAliasLoader.DEFAULT_PRESET_OWNER, "Presets", this);
    }

    public enum ParamType {
        STRING, INT, DOUBLE, BOOLEAN, PATTERN, PLAYER, WORD
    }

    public static class ParamInfo {
        public final String name;
        public final ParamType type;
        public final String rawTypeName;
        public final String defaultValue;

        public ParamInfo(String name, ParamType type) {
            this(name, type, type.name().toLowerCase(Locale.ROOT), null);
        }

        public ParamInfo(String name, ParamType type, String defaultValue) {
            this(name, type, type.name().toLowerCase(Locale.ROOT), defaultValue);
        }

        public ParamInfo(String name, ParamType type, String rawTypeName, String defaultValue) {
            this.name = name;
            this.type = type;
            this.rawTypeName = rawTypeName;
            this.defaultValue = defaultValue;
        }

        public boolean hasDefault() {
            return defaultValue != null;
        }

        public boolean isCustomArg() {
            if (rawTypeName == null) return false;
            return !AliasParameterParser.BUILT_IN_TYPES.contains(rawTypeName.toLowerCase(Locale.ROOT));
        }

        @Override
        public String toString() {
            if (defaultValue != null) {
                return name + ":" + rawTypeName + "=" + defaultValue;
            }
            return name + ":" + rawTypeName;
        }
    }

    public static class AliasWithOwner {
        public final String aliasName;
        public final String command;
        public final String ownerId;

        public AliasWithOwner(String aliasName, String command, String ownerId) {
            this.aliasName = aliasName;
            this.command = command;
            this.ownerId = ownerId;
        }
    }

    public static class AliasInfo {
        private final String name;
        private final String commandPhrase;
        private final String ownerId;
        private final boolean hasParameters;
        private final List<String> parameters;

        public AliasInfo(String name, String commandPhrase, String ownerId) {
            this.name = name;
            this.commandPhrase = commandPhrase;
            this.ownerId = ownerId;
            this.parameters = extractParameterNames(commandPhrase);
            this.hasParameters = !parameters.isEmpty();
        }

        private List<String> extractParameterNames(String phrase) {
            List<String> params = new ArrayList<>();
            java.util.regex.Matcher matcher = AliasParameterParser.PARAM_PATTERN.matcher(phrase);
            while (matcher.find()) {
                params.add(matcher.group(1));
            }
            return params;
        }

        public String getName() { return name; }
        public String getCommandPhrase() { return commandPhrase; }
        public String getOwnerId() { return ownerId; }
        public boolean hasParameters() { return hasParameters; }
        public List<String> getParameters() { return parameters; }

        @Override
        public String toString() {
            if (hasParameters) {
                return name + " → " + commandPhrase + " (params: " + parameters + ")";
            }
            return name + " → " + commandPhrase;
        }
    }

    public static List<ParamInfo> extractParameters(String commandPhrase) {
        return AliasParameterParser.extractParameters(commandPhrase);
    }

    public static String substitutePositionalArgs(String commandPhrase, String... args) {
        return AliasParameterParser.substitutePositionalArgs(commandPhrase, args);
    }

    public boolean registerAlias(String ownerId, String aliasName, String commandPhrase) {
        return storage.registerAlias(ownerId, aliasName, commandPhrase);
    }

    public boolean registerAlias(String ownerId, String ownerName, String aliasName, String commandPhrase) {
        return storage.registerAlias(ownerId, ownerName, aliasName, commandPhrase);
    }

    public boolean removeAlias(String ownerId, String aliasName, boolean isAdmin) {
        return storage.removeAlias(ownerId, aliasName, isAdmin);
    }

    @Deprecated
    public boolean removeAlias(String ownerId, String aliasName) {
        return storage.removeAlias(ownerId, aliasName, false);
    }

    public int clearAliases(String ownerId) {
        return storage.clearAliases(ownerId);
    }

    public void clearAllAliases() {
        storage.clearAllAliases();
    }

    public boolean shareAliasWithPlayer(String ownerId, String aliasName, String targetPlayerId) {
        return storage.shareAliasWithPlayer(ownerId, aliasName, targetPlayerId);
    }

    public boolean unshareAliasFromPlayer(String ownerId, String aliasName, String targetPlayerId) {
        return storage.unshareAliasFromPlayer(ownerId, aliasName, targetPlayerId);
    }

    public Set<String> getSharedWithPlayers(String ownerId, String aliasName) {
        return storage.getSharedWithPlayers(ownerId, aliasName);
    }

    public boolean canAccessSharedAlias(String ownerId, String aliasName, String accessorId) {
        return storage.canAccessSharedAlias(ownerId, aliasName, accessorId);
    }

    public boolean publishAliasGlobally(String aliasName) {
        return storage.publishAliasGlobally(aliasName);
    }

    public boolean publishAliasGlobally(String ownerId, String aliasName) {
        return storage.publishAliasGlobally(ownerId, aliasName);
    }

    public boolean unpublishAliasGlobally(String aliasName) {
        return storage.unpublishAliasGlobally(aliasName);
    }

    public boolean isPublishedGlobally(String aliasName) {
        return storage.isPublishedGlobally(aliasName);
    }

    public Map<String, String> getGlobalAliases() {
        return storage.getGlobalAliases();
    }

    public Set<String> getAllAliasNames() {
        return storage.getAllAliasNames();
    }

    public String getOwnerName(String ownerId) {
        return storage.getOwnerName(ownerId);
    }

    public Map<String, AliasWithOwner> getVisibleAliases(String playerId, boolean isAdmin) {
        return storage.getVisibleAliases(playerId, isAdmin);
    }

    public Map<String, String> getAliasesForOwner(String ownerId) {
        return storage.getAliasesForOwner(ownerId);
    }

    public Map<String, AliasWithOwner> getAllAliasesWithOwners() {
        return storage.getAllAliasesWithOwners();
    }

    public Map<String, String> getAllAliases() {
        return storage.getAllAliases();
    }

    public Map<String, String> getAllAliasesFlat() {
        return storage.getAllAliasesFlat();
    }

    public List<String> getAliasNames() {
        return storage.getAliasNames();
    }

    public String findAliasOwner(String aliasName) {
        return storage.findAliasOwner(aliasName);
    }

    public String getAliasOwner(String aliasName) {
        return storage.findAliasOwner(aliasName);
    }

    public boolean hasAlias(String aliasName) {
        return storage.findAliasOwner(aliasName) != null;
    }

    public String resolveAliasForOwner(String ownerId, String aliasName, String... args) {
        String normalized = storage.normalizeAlias(aliasName);
        String commandPhrase = null;

        Map<String, String> ownerMap = storage.getAliasesByOwner().get(ownerId);
        if (ownerMap != null) {
            commandPhrase = ownerMap.get(normalized);
        }

        if (commandPhrase == null) {
            for (Map.Entry<String, Map<String, String>> entry : storage.getAliasesByOwner().entrySet()) {
                String otherOwnerId = entry.getKey();
                if (otherOwnerId.equals(ownerId) || otherOwnerId.equals(AliasMemoryStore.GLOBAL_OWNER)) continue;

                Map<String, String> otherMap = entry.getValue();
                if (otherMap.containsKey(normalized) && storage.canAccessSharedAlias(otherOwnerId, normalized, ownerId)) {
                    commandPhrase = otherMap.get(normalized);
                    break;
                }
            }
        }

        if (commandPhrase == null) {
            commandPhrase = storage.getGlobalAlias(normalized);
        }

        if (commandPhrase == null) return null;
        return AliasParameterParser.substituteParameters(commandPhrase, args);
    }

    public String resolveAliasForAdmin(String aliasName, boolean isAdmin, String callerId, String... args) {
        if (!isAdmin) {
            return resolveAliasForOwner(callerId, aliasName, args);
        }

        String normalized = storage.normalizeAlias(aliasName);
        String commandPhrase = null;

        if (callerId != null) {
            Map<String, String> ownerMap = storage.getAliasesByOwner().get(callerId);
            if (ownerMap != null) {
                commandPhrase = ownerMap.get(normalized);
            }
        }

        if (commandPhrase == null) {
            commandPhrase = storage.getGlobalAlias(normalized);
        }

        if (commandPhrase == null) {
            commandPhrase = storage.findAliasCommandExcluding(normalized, callerId, AliasMemoryStore.GLOBAL_OWNER);
        }

        if (commandPhrase == null) return null;
        return AliasParameterParser.substituteParameters(commandPhrase, args);
    }

    public String resolveAlias(String aliasName, String... args) {
        if (aliasName == null) return null;
        String key = storage.normalizeAlias(aliasName);
        String cmd = storage.findAliasCommand(key);
        if (cmd != null) {
            return AliasParameterParser.substituteParameters(cmd, args);
        }
        return null;
    }

    public String resolveAliasWithOwnerName(String aliasSpec, Function<String, String> playerNameResolver, String... args) {
        if (aliasSpec == null) return null;
        int colonIdx = aliasSpec.indexOf(':');
        if (colonIdx > 0 && colonIdx < aliasSpec.length() - 1) {
            String aliasName = storage.normalizeAlias(aliasSpec.substring(0, colonIdx));
            String playerName = aliasSpec.substring(colonIdx + 1);
            String ownerId = playerNameResolver.apply(playerName);
            if (ownerId == null) return null;
            return resolveAliasForOwner(ownerId, aliasName, args);
        }
        return resolveAlias(aliasSpec, args);
    }

    public Map<String, String> getAliasesForOwnerName(String playerName, Function<String, String> playerNameResolver) {
        String ownerId = playerNameResolver.apply(playerName);
        if (ownerId == null) return Collections.emptyMap();
        return getAliasesForOwner(ownerId);
    }

    public AliasInfo getAliasInfo(String aliasName) {
        String normalized = storage.normalizeAlias(aliasName);
        for (Map.Entry<String, Map<String, String>> ownerEntry : storage.getAliasesByOwner().entrySet()) {
            Map<String, String> ownerMap = ownerEntry.getValue();
            if (ownerMap.containsKey(normalized)) {
                return new AliasInfo(normalized, ownerMap.get(normalized), ownerEntry.getKey());
            }
        }
        return null;
    }

    private static final Set<String> VALID_COMMANDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "sphere", "hsphere",
        "cylinder", "cyl", "hcylinder",
        "pyramid", "hpyramid",
        "cone", "hcone",
        "torus",
        "set", "fill",
        "pos1", "pos2",
        "wand",
        "undo", "redo",
        "copy", "paste", "cut",
        "rotate", "flip",
        "stack", "move"
    )));

    public boolean isValidCommand(String commandPhrase) {
        if (commandPhrase == null) {
            return false;
        }
        String trimmed = commandPhrase.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        int sp = trimmed.indexOf(' ');
        String commandName = (sp >= 0 ? trimmed.substring(0, sp) : trimmed).toLowerCase(Locale.ROOT);
        return VALID_COMMANDS.contains(commandName);
    }
}