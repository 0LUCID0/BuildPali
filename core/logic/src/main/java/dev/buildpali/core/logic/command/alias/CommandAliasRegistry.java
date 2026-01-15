package dev.buildpali.core.logic.command.alias;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Command alias system for BuildPali.
 * Allows users to create shortcuts for full command phrases.
 *
 * Examples:
 * - /bp alias add stone10 "sphere stone 10"
 * - /bp stone10  → executes "/bp sphere stone 10"
 *
 * - /bp alias add myshape "sphere {block} {radius}"
 * - /bp myshape glass 15  → executes "/bp sphere glass 15"
 *
 * Typed parameters:
 * - /bp alias add s "sphere {block:pattern} {r:int}"
 * - Supported types: int, double, string, pattern, player, boolean
 */
public class CommandAliasRegistry {

    // ownerId -> (aliasName -> commandPhrase)
    private final Map<String, Map<String, String>> aliasesByOwner = new ConcurrentHashMap<>();
    // ownerId -> last known player name (for display)
    private final Map<String, String> ownerNames = new ConcurrentHashMap<>();
    private static final String GLOBAL_OWNER = "__global__";

    // Pattern to match alias with parameters: {paramName} or {paramName:type} or {paramName:type=default}
    private static final Pattern PARAM_PATTERN = Pattern.compile("\\{([^}]+)\\}");
    // Pattern to extract name, type, and default from parameter: name:type=default or name:type or just name
    private static final Pattern TYPED_PARAM_PATTERN = Pattern.compile("^([^:=]+)(?::([^=]+))?(?:=(.+))?$");
    // Pattern for positional args: {0}, {1}, {2}, etc.
    private static final Pattern POSITIONAL_ARG_PATTERN = Pattern.compile("\\{(\\d+)\\}");

    /**
     * 파라미터 타입 열거형
     */
    public enum ParamType {
        STRING,     // 기본 문자열
        INT,        // 정수
        DOUBLE,     // 실수
        BOOLEAN,    // true/false
        PATTERN,    // 블록 패턴 (자동완성 지원)
        PLAYER,     // 플레이어 이름 (자동완성 지원)
        WORD        // 공백 없는 단어
    }

    /**
     * 파라미터 정보
     */
    public static class ParamInfo {
        public final String name;
        public final ParamType type;
        public final String rawTypeName;   // 원래 타입 문자열 (커스텀 arg 이름 포함)
        public final String defaultValue;  // null이면 필수 파라미터

        public ParamInfo(String name, ParamType type) {
            this(name, type, type.name().toLowerCase(), null);
        }

        public ParamInfo(String name, ParamType type, String defaultValue) {
            this(name, type, type.name().toLowerCase(), defaultValue);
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

        /**
         * 커스텀 arg인지 확인 (built-in 타입이 아닌 경우)
         */
        public boolean isCustomArg() {
            if (rawTypeName == null) return false;
            switch (rawTypeName.toLowerCase()) {
                case "int": case "integer": case "i":
                case "double": case "float": case "d": case "f":
                case "bool": case "boolean": case "b":
                case "pattern": case "block": case "p":
                case "player": case "pl":
                case "word": case "w":
                case "string": case "str": case "s":
                    return false;
                default:
                    return true;
            }
        }

        @Override
        public String toString() {
            if (defaultValue != null) {
                return name + ":" + rawTypeName + "=" + defaultValue;
            }
            return name + ":" + rawTypeName;
        }
    }

    /**
     * alias에서 파라미터 목록 추출
     * @param commandPhrase 명령어 문자열 (예: "sphere {block:pattern} {radius:int}")
     * @return 파라미터 정보 목록
     */
    public static List<ParamInfo> extractParameters(String commandPhrase) {
        List<ParamInfo> params = new ArrayList<>();
        Matcher matcher = PARAM_PATTERN.matcher(commandPhrase);

        while (matcher.find()) {
            String paramContent = matcher.group(1);
            Matcher typedMatcher = TYPED_PARAM_PATTERN.matcher(paramContent);

            if (typedMatcher.matches()) {
                String name = typedMatcher.group(1);
                String rawTypeStr = typedMatcher.group(2); // 원래 타입 문자열 (커스텀 arg 이름 포함)
                String defaultValue = typedMatcher.group(3);
                ParamType type = parseParamType(rawTypeStr);
                params.add(new ParamInfo(name, type, rawTypeStr != null ? rawTypeStr : "string", defaultValue));
            } else {
                params.add(new ParamInfo(paramContent, ParamType.STRING, "string", null));
            }
        }

        return params;
    }

    /**
     * 타입 문자열을 ParamType으로 변환
     */
    private static ParamType parseParamType(String typeStr) {
        if (typeStr == null || typeStr.isEmpty()) {
            return ParamType.STRING;
        }

        switch (typeStr.toLowerCase()) {
            case "int":
            case "integer":
            case "i":
                return ParamType.INT;
            case "double":
            case "float":
            case "d":
            case "f":
                return ParamType.DOUBLE;
            case "bool":
            case "boolean":
            case "b":
                return ParamType.BOOLEAN;
            case "pattern":
            case "block":
            case "p":
                return ParamType.PATTERN;
            case "player":
            case "pl":
                return ParamType.PLAYER;
            case "word":
            case "w":
                return ParamType.WORD;
            default:
                return ParamType.STRING;
        }
    }

    /**
     * Registers a command alias for a user.
     *
     * @param ownerId user/player ID who owns this alias
     * @param aliasName alias name (e.g., "stone10", "tower")
     * @param commandPhrase full command phrase (e.g., "sphere stone 10")
     * @return true if registered successfully, false if alias already exists
     */
    public boolean registerAlias(String ownerId, String aliasName, String commandPhrase) {
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(aliasName, "aliasName");
        Objects.requireNonNull(commandPhrase, "commandPhrase");

        aliasName = aliasName.toLowerCase();

        Map<String, String> ownerMap = aliasesByOwner.computeIfAbsent(ownerId, k -> new ConcurrentHashMap<>());
        // Check if alias already exists for this owner
        if (ownerMap.containsKey(aliasName)) {
            return false;
        }

        ownerMap.put(aliasName, commandPhrase);
        return true;
    }

    /**
     * Registers an alias and captures the owner's display name.
     */
    public boolean registerAlias(String ownerId, String ownerName, String aliasName, String commandPhrase) {
        if (ownerName != null && !ownerName.trim().isEmpty()) {
            ownerNames.put(ownerId, ownerName);
        }
        return registerAlias(ownerId, aliasName, commandPhrase);
    }

    /**
     * Removes an alias. Owner or admin can remove the alias.
     *
     * @param ownerId user/player ID
     * @param aliasName alias name to remove
     * @param isAdmin whether the user has admin privileges
     * @return true if removed, false if not found or not authorized
     */
    public boolean removeAlias(String ownerId, String aliasName, boolean isAdmin) {
        aliasName = aliasName.toLowerCase();

        // Try remove from caller's namespace first
        Map<String, String> ownerMap = aliasesByOwner.get(ownerId);
        if (ownerMap != null && ownerMap.remove(aliasName) != null) {
            // If owner's map becomes empty, remove it
            if (ownerMap.isEmpty()) aliasesByOwner.remove(ownerId);
            return true;
        }

        if (!isAdmin) return false;

        // Admin: search and remove across all owners
        for (Map.Entry<String, Map<String, String>> e : aliasesByOwner.entrySet()) {
            Map<String, String> m = e.getValue();
            if (m.remove(aliasName) != null) {
                if (m.isEmpty()) aliasesByOwner.remove(e.getKey());
                return true;
            }
        }
        return false;
    }

    /**
     * Removes an alias. Only the owner can remove their alias.
     * (Backward compatibility method)
     *
     * @param ownerId user/player ID
     * @param aliasName alias name to remove
     * @return true if removed, false if not found or not owner
     */
    @Deprecated
    public boolean removeAlias(String ownerId, String aliasName) {
        return removeAlias(ownerId, aliasName, false);
    }

    /**
     * Clears all aliases for a specific owner.
     *
     * @param ownerId user/player ID
     * @return number of aliases removed
     */
    public int clearAliases(String ownerId) {
        Map<String, String> m = aliasesByOwner.remove(ownerId);
        return m == null ? 0 : m.size();
    }

    /**
     * Clears ALL aliases (for reload).
     */
    public void clearAllAliases() {
        aliasesByOwner.clear();
        ownerNames.clear();
    }

    // ownerId -> Set of player IDs who can use this owner's aliases
    private final Map<String, Set<String>> sharedWith = new ConcurrentHashMap<>();

    /**
     * Shares an alias with another player (personal sharing).
     *
     * @param ownerId original owner
     * @param aliasName alias to share
     * @param targetPlayerId player to share with
     * @return true if shared successfully
     */
    public boolean shareAliasWithPlayer(String ownerId, String aliasName, String targetPlayerId) {
        aliasName = aliasName.toLowerCase();
        Map<String, String> ownerMap = aliasesByOwner.get(ownerId);
        if (ownerMap == null || !ownerMap.containsKey(aliasName)) {
            return false;
        }

        String shareKey = ownerId + ":" + aliasName;
        Set<String> sharedSet = sharedWith.computeIfAbsent(shareKey, k -> ConcurrentHashMap.newKeySet());
        sharedSet.add(targetPlayerId);
        return true;
    }

    /**
     * Unshares an alias from a specific player.
     */
    public boolean unshareAliasFromPlayer(String ownerId, String aliasName, String targetPlayerId) {
        String shareKey = ownerId + ":" + aliasName.toLowerCase();
        Set<String> sharedSet = sharedWith.get(shareKey);
        if (sharedSet == null) return false;
        boolean removed = sharedSet.remove(targetPlayerId);
        if (sharedSet.isEmpty()) sharedWith.remove(shareKey);
        return removed;
    }

    /**
     * Gets the list of players an alias is shared with.
     */
    public Set<String> getSharedWithPlayers(String ownerId, String aliasName) {
        String shareKey = ownerId + ":" + aliasName.toLowerCase();
        Set<String> sharedSet = sharedWith.get(shareKey);
        return sharedSet != null ? new HashSet<>(sharedSet) : Collections.emptySet();
    }

    /**
     * Checks if a player can access another player's alias (through personal sharing).
     */
    public boolean canAccessSharedAlias(String ownerId, String aliasName, String accessorId) {
        if (ownerId.equals(accessorId)) return true; // Owner can always access
        String shareKey = ownerId + ":" + aliasName.toLowerCase();
        Set<String> sharedSet = sharedWith.get(shareKey);
        return sharedSet != null && sharedSet.contains(accessorId);
    }

    /**
     * Publishes an alias to global namespace (admin only).
     * Different from personal sharing - makes alias available to ALL players.
     *
     * @param aliasName alias to publish globally
     * @return true if published successfully
     */
    public boolean publishAliasGlobally(String aliasName) {
        aliasName = aliasName.toLowerCase();
        // Find the alias from any owner
        String command = null;
        for (Map<String, String> ownerMap : aliasesByOwner.values()) {
            if (ownerMap.containsKey(aliasName)) {
                command = ownerMap.get(aliasName);
                break;
            }
        }
        if (command == null) return false;

        Map<String, String> globalMap = aliasesByOwner.computeIfAbsent(GLOBAL_OWNER, k -> new ConcurrentHashMap<>());
        globalMap.put(aliasName, command);
        return true;
    }

    /**
     * Publishes an alias to global namespace from specific owner (admin only).
     */
    public boolean publishAliasGlobally(String ownerId, String aliasName) {
        aliasName = aliasName.toLowerCase();
        Map<String, String> ownerMap = aliasesByOwner.get(ownerId);
        if (ownerMap == null || !ownerMap.containsKey(aliasName)) {
            return false;
        }
        String command = ownerMap.get(aliasName);
        Map<String, String> globalMap = aliasesByOwner.computeIfAbsent(GLOBAL_OWNER, k -> new ConcurrentHashMap<>());
        globalMap.put(aliasName, command);
        return true;
    }

    /**
     * Unpublishes an alias from global namespace (admin only).
     */
    public boolean unpublishAliasGlobally(String aliasName) {
        aliasName = aliasName.toLowerCase();
        Map<String, String> globalMap = aliasesByOwner.get(GLOBAL_OWNER);
        if (globalMap == null) return false;
        return globalMap.remove(aliasName) != null;
    }

    /**
     * Checks if an alias is published globally.
     */
    public boolean isPublishedGlobally(String aliasName) {
        aliasName = aliasName.toLowerCase();
        Map<String, String> globalMap = aliasesByOwner.get(GLOBAL_OWNER);
        return globalMap != null && globalMap.containsKey(aliasName);
    }

    /**
     * Gets all global aliases.
     *
     * @return Map of alias name to command phrase for global aliases
     */
    public Map<String, String> getGlobalAliases() {
        Map<String, String> globalMap = aliasesByOwner.get(GLOBAL_OWNER);
        return globalMap != null ? new HashMap<>(globalMap) : Collections.emptyMap();
    }

    /**
     * Gets all alias names across all owners (for tab completion).
     *
     * @return Set of all unique alias names
     */
    public Set<String> getAllAliasNames() {
        Set<String> allNames = new HashSet<>();
        for (Map<String, String> ownerAliases : aliasesByOwner.values()) {
            if (ownerAliases != null) {
                allNames.addAll(ownerAliases.keySet());
            }
        }
        return allNames;
    }

    /**
     * @deprecated Use publishAliasGlobally instead
     */
    @Deprecated
    public boolean shareAlias(String ownerId, String aliasName) {
        return publishAliasGlobally(ownerId, aliasName);
    }

    /**
     * @deprecated Use unpublishAliasGlobally instead
     */
    @Deprecated
    public boolean unshareAlias(String aliasName) {
        return unpublishAliasGlobally(aliasName);
    }

    /**
     * @deprecated Use isPublishedGlobally instead
     */
    @Deprecated
    public boolean isShared(String aliasName) {
        return isPublishedGlobally(aliasName);
    }

    /**
     * Resolves an alias to the actual command.
     * Supports parameter substitution: {block}, {radius}, etc.
     *
     * Priority:
     * 1. Own aliases
     * 2. Aliases shared with this player (personal sharing)
     * 3. Global aliases
     *
     * @param ownerId the player trying to resolve the alias
     * @param aliasName alias name
     * @param args additional arguments for parameter substitution
     * @return resolved command phrase, or null if alias not found
     */
    public String resolveAliasForOwner(String ownerId, String aliasName, String... args) {
        aliasName = aliasName.toLowerCase();
        String commandPhrase = null;

        // 1. Try owner's own namespace
        Map<String, String> ownerMap = aliasesByOwner.get(ownerId);
        if (ownerMap != null) {
            commandPhrase = ownerMap.get(aliasName);
        }

        // 2. Try aliases shared with this player (personal sharing)
        if (commandPhrase == null) {
            for (Map.Entry<String, Map<String, String>> entry : aliasesByOwner.entrySet()) {
                String otherOwnerId = entry.getKey();
                if (otherOwnerId.equals(ownerId) || otherOwnerId.equals(GLOBAL_OWNER)) continue;

                Map<String, String> otherMap = entry.getValue();
                if (otherMap.containsKey(aliasName)) {
                    // Check if shared with this player
                    if (canAccessSharedAlias(otherOwnerId, aliasName, ownerId)) {
                        commandPhrase = otherMap.get(aliasName);
                        break;
                    }
                }
            }
        }

        // 3. Fallback to global
        if (commandPhrase == null) {
            Map<String, String> global = aliasesByOwner.get(GLOBAL_OWNER);
            if (global != null) commandPhrase = global.get(aliasName);
        }

        if (commandPhrase == null) return null;

        // Parameter substitution
        return substituteParameters(commandPhrase, args);
    }

    /**
     * Helper method to substitute parameters in command phrase.
     * Supports both named params ({block}, {radius:int}) and positional params ({0}, {1}, {2}).
     * 인자가 없으면 기본값 사용, 기본값도 없으면 {paramName} 유지
     */
    private String substituteParameters(String commandPhrase, String... args) {
        // First, handle positional arguments {0}, {1}, {2}, etc.
        String result = substitutePositionalArgs(commandPhrase, args);

        // Then handle named parameters
        Matcher matcher = PARAM_PATTERN.matcher(result);
        if (!matcher.find()) return result;

        matcher.reset();
        StringBuffer sb = new StringBuffer();
        int argIndex = 0;
        while (matcher.find()) {
            String paramContent = matcher.group(1);

            // Skip if this is a positional arg (already handled)
            if (paramContent.matches("\\d+")) {
                matcher.appendReplacement(sb, Matcher.quoteReplacement("{" + paramContent + "}"));
                continue;
            }

            // 파라미터 정보 파싱: name:type=default
            Matcher typedMatcher = TYPED_PARAM_PATTERN.matcher(paramContent);
            String defaultValue = null;
            if (typedMatcher.matches()) {
                defaultValue = typedMatcher.group(3); // 기본값 (있으면)
            }

            String replacement;
            if (argIndex < args.length) {
                // 인자 있으면 사용
                replacement = args[argIndex++];
            } else if (defaultValue != null) {
                // 기본값 사용
                replacement = defaultValue;
            } else {
                // 둘 다 없으면 원래 형태 유지
                replacement = "{" + paramContent + "}";
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * Substitutes positional arguments: {0}, {1}, {2}, etc.
     * Example: "cylinder {0} 5 {1}" with args ["stone", "10"] -> "cylinder stone 5 10"
     */
    public static String substitutePositionalArgs(String commandPhrase, String... args) {
        if (args == null || args.length == 0) return commandPhrase;

        Matcher matcher = POSITIONAL_ARG_PATTERN.matcher(commandPhrase);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1));
            String replacement;
            if (index < args.length) {
                replacement = args[index];
            } else {
                // Keep original if no arg at this index
                replacement = "{" + index + "}";
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Resolves an alias with admin privileges.
     * Admins can access ALL aliases regardless of ownership or sharing.
     *
     * @param aliasName alias name to resolve
     * @param isAdmin whether the caller has admin privileges
     * @param callerId the player ID calling this (used for priority resolution)
     * @param args arguments for parameter substitution
     * @return resolved command phrase, or null if alias not found
     */
    public String resolveAliasForAdmin(String aliasName, boolean isAdmin, String callerId, String... args) {
        if (!isAdmin) {
            // Non-admin: use normal resolution with owner context
            return resolveAliasForOwner(callerId, aliasName, args);
        }

        aliasName = aliasName.toLowerCase();
        String commandPhrase = null;

        // 1. Try caller's own namespace first (even for admin)
        if (callerId != null) {
            Map<String, String> ownerMap = aliasesByOwner.get(callerId);
            if (ownerMap != null) {
                commandPhrase = ownerMap.get(aliasName);
            }
        }

        // 2. Try global namespace
        if (commandPhrase == null) {
            Map<String, String> globalMap = aliasesByOwner.get(GLOBAL_OWNER);
            if (globalMap != null) {
                commandPhrase = globalMap.get(aliasName);
            }
        }

        // 3. Admin: search ALL other owners' aliases
        if (commandPhrase == null) {
            for (Map.Entry<String, Map<String, String>> entry : aliasesByOwner.entrySet()) {
                String ownerId = entry.getKey();
                if (ownerId.equals(callerId) || ownerId.equals(GLOBAL_OWNER)) continue;

                Map<String, String> ownerMap = entry.getValue();
                if (ownerMap.containsKey(aliasName)) {
                    commandPhrase = ownerMap.get(aliasName);
                    break;
                }
            }
        }

        if (commandPhrase == null) return null;

        // Parameter substitution
        return substituteParameters(commandPhrase, args);
    }

    /**
     * Finds the owner of a specific alias (for admin info).
     * Returns the first owner found that has this alias.
     */
    public String findAliasOwner(String aliasName) {
        aliasName = aliasName.toLowerCase();
        for (Map.Entry<String, Map<String, String>> entry : aliasesByOwner.entrySet()) {
            if (entry.getValue().containsKey(aliasName)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public String getOwnerName(String ownerId) {
        return ownerNames.getOrDefault(ownerId, ownerId);
    }

    /**
     * Gets all aliases visible to a player, including admin access.
     * Admin can see all aliases from all owners.
     *
     * @param playerId player ID
     * @param isAdmin whether the player has admin privileges
     * @return map of aliasName -> AliasWithOwner
     */
    public Map<String, AliasWithOwner> getVisibleAliases(String playerId, boolean isAdmin) {
        Map<String, AliasWithOwner> result = new LinkedHashMap<>();

        if (isAdmin) {
            // Admin sees everything
            for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
                String ownerId = ownerEntry.getKey();
                for (Map.Entry<String, String> aliasEntry : ownerEntry.getValue().entrySet()) {
                    String aliasName = aliasEntry.getKey();
                    if (!result.containsKey(aliasName)) {
                        result.put(aliasName, new AliasWithOwner(aliasName, aliasEntry.getValue(), ownerId));
                    }
                }
            }
        } else {
            // 1. Own aliases
            Map<String, String> ownMap = aliasesByOwner.get(playerId);
            if (ownMap != null) {
                for (Map.Entry<String, String> e : ownMap.entrySet()) {
                    result.put(e.getKey(), new AliasWithOwner(e.getKey(), e.getValue(), playerId));
                }
            }

            // 2. Aliases shared with this player
            for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
                String ownerId = ownerEntry.getKey();
                if (ownerId.equals(playerId) || ownerId.equals(GLOBAL_OWNER)) continue;

                for (Map.Entry<String, String> aliasEntry : ownerEntry.getValue().entrySet()) {
                    String aliasName = aliasEntry.getKey();
                    if (!result.containsKey(aliasName) && canAccessSharedAlias(ownerId, aliasName, playerId)) {
                        result.put(aliasName, new AliasWithOwner(aliasName, aliasEntry.getValue(), ownerId));
                    }
                }
            }

            // 3. Global aliases
            Map<String, String> globalMap = aliasesByOwner.get(GLOBAL_OWNER);
            if (globalMap != null) {
                for (Map.Entry<String, String> e : globalMap.entrySet()) {
                    if (!result.containsKey(e.getKey())) {
                        result.put(e.getKey(), new AliasWithOwner(e.getKey(), e.getValue(), GLOBAL_OWNER));
                    }
                }
            }
        }

        return result;
    }

    /**
     * Convenience: resolve alias by searching all owners (no owner specified).
     * Returns the first match found (iteration order) with parameter substitution.
     */
    public String resolveAlias(String aliasName, String... args) {
        if (aliasName == null) return null;
        String key = aliasName.toLowerCase();

        // Search each owner's map (including global) and return first match
        for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
            Map<String, String> ownerMap = ownerEntry.getValue();
            if (ownerMap != null && ownerMap.containsKey(key)) {
                String cmd = ownerMap.get(key);
                // Use substituteParameters which handles defaults
                return substituteParameters(cmd, args);
            }
        }
        return null;
    }


    /**
     * Checks if an alias exists.
     */
    public boolean hasAlias(String aliasName) {
        String key = aliasName.toLowerCase();
        for (Map<String, String> m : aliasesByOwner.values()) {
            if (m.containsKey(key)) return true;
        }
        return false;
    }

    /**
     * Gets all aliases for a specific owner.
     */
    public Map<String, String> getAliasesForOwner(String ownerId) {
        Map<String, String> result = new HashMap<>();
        Map<String, String> ownerMap = aliasesByOwner.get(ownerId);
        if (ownerMap != null) result.putAll(ownerMap);
        // also include global aliases as fallback
        Map<String, String> global = aliasesByOwner.get(GLOBAL_OWNER);
        if (global != null) {
            for (Map.Entry<String, String> e : global.entrySet()) {
                result.putIfAbsent(e.getKey(), e.getValue());
            }
        }
        return result;
    }

    /**
     * Gets all aliases regardless of owner (for admins).
     */
    public Map<String, AliasWithOwner> getAllAliasesWithOwners() {
        Map<String, AliasWithOwner> result = new HashMap<>();
        for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
            String owner = ownerEntry.getKey();
            for (Map.Entry<String, String> aliasEntry : ownerEntry.getValue().entrySet()) {
                String aliasName = aliasEntry.getKey();
                String command = aliasEntry.getValue();
                result.put(owner + ":" + aliasName, new AliasWithOwner(aliasName, command, owner));
            }
        }
        return result;
    }

    /**
     * Gets all aliases (name -> command mapping).
     */
    public Map<String, String> getAllAliases() {
        Map<String, String> out = new HashMap<>();
        for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
            String owner = ownerEntry.getKey();
            for (Map.Entry<String, String> aliasEntry : ownerEntry.getValue().entrySet()) {
                out.put(owner + ":" + aliasEntry.getKey(), aliasEntry.getValue());
            }
        }
        return out;
    }

    /**
     * Gets all aliases as flat map (aliasName -> command).
     * 중복된 이름이 있으면 첫 번째 것만 사용.
     * 루트 명령어 등록용.
     */
    public Map<String, String> getAllAliasesFlat() {
        Map<String, String> result = new HashMap<>();
        for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
            for (Map.Entry<String, String> aliasEntry : ownerEntry.getValue().entrySet()) {
                // 이미 있으면 건너뜀 (첫 번째 것 유지)
                result.putIfAbsent(aliasEntry.getKey(), aliasEntry.getValue());
            }
        }
        return result;
    }

    /**
     * Data class for alias with owner information.
     */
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

    /**
     * Gets the owner of an alias.
     */
    public String getAliasOwner(String aliasName) {
        String key = aliasName.toLowerCase();
        for (Map.Entry<String, Map<String, String>> e : aliasesByOwner.entrySet()) {
            if (e.getValue().containsKey(key)) return e.getKey();
        }
        return null;
    }

    /**
     * Validates if a command phrase is a valid BuildPali command.
     *
     * @param commandPhrase the command to validate (without /bp prefix)
     * @return true if valid, false otherwise
     */
    public boolean isValidCommand(String commandPhrase) {
        if (commandPhrase == null || commandPhrase.trim().isEmpty()) {
            return false;
        }

        // Extract the first word (the command name)
        String[] parts = commandPhrase.trim().split("\\s+");
        String commandName = parts[0].toLowerCase();

        // List of valid BuildPali commands
        Set<String> validCommands = new HashSet<>(Arrays.asList(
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
        ));

        return validCommands.contains(commandName);
    }

    /**
     * Gets a list of all alias names (for autocomplete).
     */
    public List<String> getAliasNames() {
        List<String> out = new ArrayList<>();
        for (Map<String, String> m : aliasesByOwner.values()) {
            out.addAll(m.keySet());
        }
        return out;
    }

    /**
     * Information about an alias.
     */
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
            this.parameters = extractParameters(commandPhrase);
            this.hasParameters = !parameters.isEmpty();
        }

        private List<String> extractParameters(String phrase) {
            List<String> params = new ArrayList<>();
            Matcher matcher = PARAM_PATTERN.matcher(phrase);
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

    /**
     * Gets detailed information about an alias.
     */
    public AliasInfo getAliasInfo(String aliasName) {
        aliasName = aliasName.toLowerCase();

        // find owner that has this alias
        for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
            Map<String, String> ownerMap = ownerEntry.getValue();
            if (ownerMap.containsKey(aliasName)) {
                return new AliasInfo(aliasName, ownerMap.get(aliasName), ownerEntry.getKey());
            }
        }
        return null;
    }

    /**
     * Gets an alias for a specific owner by their name (not UUID).
     * Format: aliasName:ownerName
     * 
     * @param aliasSpec alias specification (e.g., "myalias:Steve" or just "myalias")
     * @param playerNameResolver function to resolve player name to UUID
     * @return resolved command, or null if not found
     */
    public String resolveAliasWithOwnerName(String aliasSpec, java.util.function.Function<String, String> playerNameResolver, String... args) {
        if (aliasSpec == null) return null;
        
        // Check if format is "alias:playername"
        int colonIdx = aliasSpec.indexOf(':');
        if (colonIdx > 0 && colonIdx < aliasSpec.length() - 1) {
            String aliasName = aliasSpec.substring(0, colonIdx).toLowerCase();
            String playerName = aliasSpec.substring(colonIdx + 1);
            
            // Resolve player name to UUID
            String ownerId = playerNameResolver.apply(playerName);
            if (ownerId == null) return null;
            
            return resolveAliasForOwner(ownerId, aliasName, args);
        }
        
        // No colon, use normal resolution
        return resolveAlias(aliasSpec, args);
    }

    /**
     * Gets aliases for a specific owner by their name.
     */
    public Map<String, String> getAliasesForOwnerName(String playerName, java.util.function.Function<String, String> playerNameResolver) {
        String ownerId = playerNameResolver.apply(playerName);
        if (ownerId == null) return Collections.emptyMap();
        return getAliasesForOwner(ownerId);
    }
}
