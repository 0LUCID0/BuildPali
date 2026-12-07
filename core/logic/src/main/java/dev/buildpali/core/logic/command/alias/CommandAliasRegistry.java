package dev.buildpali.core.logic.command.alias;

import java.util.*;
import java.util.function.Function;
import java.util.Arrays;
import java.util.Collections;
import java.util.regex.Matcher;

/**
 * Command alias system for BuildPali.
 * Allows users to create shortcuts for full command phrases.
 */
public class CommandAliasRegistry {

    private final AliasMemoryStore storage = new AliasMemoryStore();
    /** Players' own one-letter flags, kept beside their aliases (both are short forms of longer commands). */
    private final dev.buildpali.core.logic.command.syntax.FlagDictionary flags =
        new dev.buildpali.core.logic.command.syntax.FlagDictionary();

    /** The flag dictionary every command's options are read with. */
    public dev.buildpali.core.logic.command.syntax.FlagDictionary flags() {
        return flags;
    }

    public CommandAliasRegistry() {
        this(false);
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
        STRING, INT, DOUBLE, BOOLEAN, PATTERN, PLAYER, WORD,
        /** The rest of the typed words: a mask written the WorldEdit way, given on in BuildPali's mask syntax. */
        WEMASK,
        /** A pattern written the WorldEdit/FAWE way, converted to BuildPali's native pattern syntax. */
        WEPATTERN,
        /** Any remaining optional words forwarded verbatim to the target command. */
        REST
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
            Matcher matcher = AliasParameterParser.PARAM_PATTERN.matcher(phrase);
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

    /** An alias found for a caller: its template and whose it is. */
    public static final class Found {
        public final String aliasName;
        public final String template;
        public final String ownerId;

        Found(String aliasName, String template, String ownerId) {
            this.aliasName = aliasName;
            this.template = template;
            this.ownerId = ownerId;
        }
    }

    /**
     * Which alias a name means for a caller - the one lookup order every way of running, completing or showing an alias
     * uses (they had their own: a player's went own, shared, published; an admin's own, published, anyone's):
     * <ol>
     *   <li>the caller's own alias of that name</li>
     *   <li>one another player shared with the caller</li>
     *   <li>the published (global) one - presets are published</li>
     *   <li>an admin only: any other player's</li>
     * </ol>
     * A null caller (the console) gets only the published one, or as an admin anyone's.
     */
    public Found lookup(String callerId, boolean isAdmin, String aliasName) {
        if (aliasName == null) return null;
        String normalized = storage.normalizeAlias(aliasName);

        if (callerId != null) {
            Map<String, String> own = storage.getAliasesByOwner().get(callerId);
            if (own != null && own.containsKey(normalized)) return new Found(normalized, own.get(normalized), callerId);

            for (Map.Entry<String, Map<String, String>> entry : storage.getAliasesByOwner().entrySet()) {
                String other = entry.getKey();
                if (other.equals(callerId)) continue;
                if (entry.getValue().containsKey(normalized) && storage.canAccessSharedAlias(other, normalized, callerId)) {
                    return new Found(normalized, entry.getValue().get(normalized), other);
                }
            }
        }

        String publishedOwner = storage.publishedOwner(normalized);
        if (publishedOwner != null) {
            return new Found(normalized, storage.getAliasesByOwner().get(publishedOwner).get(normalized), publishedOwner);
        }

        if (isAdmin) {
            for (Map.Entry<String, Map<String, String>> entry : storage.getAliasesByOwner().entrySet()) {
                if (entry.getValue().containsKey(normalized)) return new Found(normalized, entry.getValue().get(normalized), entry.getKey());
            }
        }
        return null;
    }

    /** One owner's own aliases (not the published ones), name -> template. */
    public Map<String, String> getAliasesByOwnerView(String ownerId) {
        Map<String, String> m = storage.getAliasesByOwner().get(ownerId);
        return m == null ? Collections.<String, String>emptyMap() : new HashMap<>(m);
    }

    /** The owner whose alias of that name is published, or null. */
    public String publishedOwner(String aliasName) {
        return storage.publishedOwner(aliasName);
    }

    public String resolveAliasForOwner(String ownerId, String aliasName, String... args) {
        return fill(lookup(ownerId, false, aliasName), args);
    }

    public String resolveAliasForAdmin(String aliasName, boolean isAdmin, String callerId, String... args) {
        return fill(lookup(callerId, isAdmin, aliasName), args);
    }

    /** Any alias of that name (published first): for callers with no player. */
    public String resolveAlias(String aliasName, String... args) {
        return fill(lookup(null, true, aliasName), args);
    }

    /** The template filled with plain checks (no game context); null when it is not found or the words do not fit. */
    private static String fill(Found f, String... args) {
        if (f == null) return null;
        AliasArgs.Result r = AliasArgs.apply("/" + f.aliasName, f.template,
            args == null ? Collections.<String>emptyList() : Arrays.asList(args), AliasArgs.PLAIN);
        return r.command;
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