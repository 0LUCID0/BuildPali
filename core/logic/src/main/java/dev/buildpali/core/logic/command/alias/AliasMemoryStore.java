package dev.buildpali.core.logic.command.alias;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Locale;

/**
 * Manages the in-memory storage, ownership namespaces, and permission sharing for command aliases.
 */
public class AliasMemoryStore {

    /**
     * Shown as the owner of published aliases in old saves and listings. A published alias is no longer copied under
     * this owner (each preset was then in the store twice: counts, lists and the root command mount saw it twice); it
     * stays its owner's, marked in {@link #published}.
     */
    public static final String GLOBAL_OWNER = "__global__";

    // aliasName -> the owner whose alias of that name everyone can run
    private final Map<String, String> published = new ConcurrentHashMap<>();

    // ownerId -> (aliasName -> commandPhrase)
    private final Map<String, Map<String, String>> aliasesByOwner = new ConcurrentHashMap<>();
    // ownerId -> last known player name (for display)
    private final Map<String, String> ownerNames = new ConcurrentHashMap<>();
    // shareKey (ownerId:aliasName) -> Set of player IDs
    private final Map<String, Set<String>> sharedWith = new ConcurrentHashMap<>();

    public String normalizeAlias(String aliasName) {
        return aliasName == null ? null : aliasName.toLowerCase(Locale.ROOT);
    }

    public boolean registerAlias(String ownerId, String aliasName, String commandPhrase) {
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(aliasName, "aliasName");
        Objects.requireNonNull(commandPhrase, "commandPhrase");

        aliasName = normalizeAlias(aliasName);

        Map<String, String> ownerMap = aliasesByOwner.computeIfAbsent(ownerId, k -> new ConcurrentHashMap<>());
        if (ownerMap.containsKey(aliasName)) {
            return false;
        }

        ownerMap.put(aliasName, commandPhrase);
        return true;
    }

    public boolean registerAlias(String ownerId, String ownerName, String aliasName, String commandPhrase) {
        if (ownerName != null && !ownerName.trim().isEmpty()) {
            ownerNames.put(ownerId, ownerName);
        }
        return registerAlias(ownerId, aliasName, commandPhrase);
    }

    public boolean removeAlias(String ownerId, String aliasName, boolean isAdmin) {
        aliasName = normalizeAlias(aliasName);

        Map<String, String> ownerMap = aliasesByOwner.get(ownerId);
        if (ownerMap != null && ownerMap.remove(aliasName) != null) {
            if (ownerMap.isEmpty()) aliasesByOwner.remove(ownerId);
            published.remove(aliasName, ownerId);
            sharedWith.remove(ownerId + ":" + aliasName);
            return true;
        }

        if (!isAdmin) return false;

        return removeAliasFromAllOwners(aliasName, true);
    }

    public int clearAliases(String ownerId) {
        published.values().removeIf(ownerId::equals);
        Map<String, String> m = aliasesByOwner.remove(ownerId);
        return m == null ? 0 : m.size();
    }

    public void clearAllAliases() {
        published.clear();
        aliasesByOwner.clear();
        ownerNames.clear();
        sharedWith.clear();
    }

    public boolean shareAliasWithPlayer(String ownerId, String aliasName, String targetPlayerId) {
        aliasName = normalizeAlias(aliasName);
        Map<String, String> ownerMap = aliasesByOwner.get(ownerId);
        if (ownerMap == null || !ownerMap.containsKey(aliasName)) {
            return false;
        }

        String shareKey = ownerId + ":" + aliasName;
        Set<String> sharedSet = sharedWith.computeIfAbsent(shareKey, k -> ConcurrentHashMap.newKeySet());
        sharedSet.add(targetPlayerId);
        return true;
    }

    public boolean unshareAliasFromPlayer(String ownerId, String aliasName, String targetPlayerId) {
        String shareKey = ownerId + ":" + normalizeAlias(aliasName);
        Set<String> sharedSet = sharedWith.get(shareKey);
        if (sharedSet == null) return false;
        boolean removed = sharedSet.remove(targetPlayerId);
        if (sharedSet.isEmpty()) sharedWith.remove(shareKey);
        return removed;
    }

    public Set<String> getSharedWithPlayers(String ownerId, String aliasName) {
        String shareKey = ownerId + ":" + normalizeAlias(aliasName);
        Set<String> sharedSet = sharedWith.get(shareKey);
        return sharedSet != null ? new HashSet<>(sharedSet) : Collections.emptySet();
    }

    public boolean canAccessSharedAlias(String ownerId, String aliasName, String accessorId) {
        if (ownerId.equals(accessorId)) return true;
        String shareKey = ownerId + ":" + normalizeAlias(aliasName);
        Set<String> sharedSet = sharedWith.get(shareKey);
        return sharedSet != null && sharedSet.contains(accessorId);
    }

    public boolean publishAliasGlobally(String aliasName) {
        aliasName = normalizeAlias(aliasName);
        String owner = findAliasOwnerInternal(aliasName);
        if (owner == null) return false;
        published.put(aliasName, owner);
        return true;
    }

    public boolean publishAliasGlobally(String ownerId, String aliasName) {
        aliasName = normalizeAlias(aliasName);
        Map<String, String> ownerMap = aliasesByOwner.get(ownerId);
        if (ownerMap == null || !ownerMap.containsKey(aliasName)) {
            return false;
        }
        published.put(aliasName, ownerId);
        return true;
    }

    public boolean unpublishAliasGlobally(String aliasName) {
        return published.remove(normalizeAlias(aliasName)) != null;
    }

    public boolean isPublishedGlobally(String aliasName) {
        return publishedOwner(aliasName) != null;
    }

    /** The owner whose alias of that name is published, or null (none, or its alias is gone). */
    public String publishedOwner(String aliasName) {
        aliasName = normalizeAlias(aliasName);
        String owner = published.get(aliasName);
        if (owner == null) return null;
        Map<String, String> m = aliasesByOwner.get(owner);
        return m != null && m.containsKey(aliasName) ? owner : null;
    }

    public Map<String, String> getGlobalAliases() {
        Map<String, String> out = new HashMap<>();
        for (Map.Entry<String, String> e : published.entrySet()) {
            Map<String, String> m = aliasesByOwner.get(e.getValue());
            String cmd = m == null ? null : m.get(e.getKey());
            if (cmd != null) out.put(e.getKey(), cmd);
        }
        return out;
    }

    public String getGlobalAlias(String aliasName) {
        String owner = publishedOwner(aliasName);
        return owner == null ? null : aliasesByOwner.get(owner).get(normalizeAlias(aliasName));
    }

    public Set<String> getAllAliasNames() {
        Set<String> allNames = new HashSet<>();
        for (Map<String, String> ownerAliases : aliasesByOwner.values()) {
            if (ownerAliases != null) {
                allNames.addAll(ownerAliases.keySet());
            }
        }
        return allNames;
    }

    public String getOwnerName(String ownerId) {
        return ownerNames.getOrDefault(ownerId, ownerId);
    }

    public Map<String, CommandAliasRegistry.AliasWithOwner> getVisibleAliases(String playerId, boolean isAdmin) {
        Map<String, CommandAliasRegistry.AliasWithOwner> result = new LinkedHashMap<>();

        if (isAdmin) {
            for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
                String ownerId = ownerEntry.getKey();
                for (Map.Entry<String, String> aliasEntry : ownerEntry.getValue().entrySet()) {
                    String aliasName = aliasEntry.getKey();
                    if (!result.containsKey(aliasName)) {
                        result.put(aliasName, new CommandAliasRegistry.AliasWithOwner(aliasName, aliasEntry.getValue(), ownerId));
                    }
                }
            }
        } else {
            Map<String, String> ownMap = aliasesByOwner.get(playerId);
            if (ownMap != null) {
                for (Map.Entry<String, String> e : ownMap.entrySet()) {
                    result.put(e.getKey(), new CommandAliasRegistry.AliasWithOwner(e.getKey(), e.getValue(), playerId));
                }
            }

            for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
                String ownerId = ownerEntry.getKey();
                if (ownerId.equals(playerId) || ownerId.equals(GLOBAL_OWNER)) continue;

                for (Map.Entry<String, String> aliasEntry : ownerEntry.getValue().entrySet()) {
                    String aliasName = aliasEntry.getKey();
                    if (!result.containsKey(aliasName) && canAccessSharedAlias(ownerId, aliasName, playerId)) {
                        result.put(aliasName, new CommandAliasRegistry.AliasWithOwner(aliasName, aliasEntry.getValue(), ownerId));
                    }
                }
            }

            for (Map.Entry<String, String> e : getGlobalAliases().entrySet()) {
                if (!result.containsKey(e.getKey())) {
                    result.put(e.getKey(), new CommandAliasRegistry.AliasWithOwner(e.getKey(), e.getValue(), published.get(e.getKey())));
                }
            }
        }

        return result;
    }

    public Map<String, String> getAliasesForOwner(String ownerId) {
        Map<String, String> result = new HashMap<>();
        Map<String, String> ownerMap = aliasesByOwner.get(ownerId);
        if (ownerMap != null) result.putAll(ownerMap);
        for (Map.Entry<String, String> e : getGlobalAliases().entrySet()) {
            result.putIfAbsent(e.getKey(), e.getValue());
        }
        return result;
    }

    public Map<String, CommandAliasRegistry.AliasWithOwner> getAllAliasesWithOwners() {
        Map<String, CommandAliasRegistry.AliasWithOwner> result = new HashMap<>();
        for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
            String owner = ownerEntry.getKey();
            for (Map.Entry<String, String> aliasEntry : ownerEntry.getValue().entrySet()) {
                String aliasName = aliasEntry.getKey();
                String command = aliasEntry.getValue();
                result.put(owner + ":" + aliasName, new CommandAliasRegistry.AliasWithOwner(aliasName, command, owner));
            }
        }
        return result;
    }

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

    public Map<String, String> getAllAliasesFlat() {
        Map<String, String> result = new HashMap<>();
        for (Map.Entry<String, Map<String, String>> ownerEntry : aliasesByOwner.entrySet()) {
            for (Map.Entry<String, String> aliasEntry : ownerEntry.getValue().entrySet()) {
                result.putIfAbsent(aliasEntry.getKey(), aliasEntry.getValue());
            }
        }
        return result;
    }

    public List<String> getAliasNames() {
        List<String> out = new ArrayList<>();
        for (Map<String, String> m : aliasesByOwner.values()) {
            out.addAll(m.keySet());
        }
        return out;
    }

    public String findAliasOwner(String aliasName) {
        return findAliasOwnerInternal(normalizeAlias(aliasName));
    }

    public String findAliasOwnerInternal(String aliasName) {
        for (Map.Entry<String, Map<String, String>> entry : aliasesByOwner.entrySet()) {
            if (entry.getValue().containsKey(aliasName)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public String findAliasCommand(String aliasName) {
        for (Map<String, String> ownerMap : aliasesByOwner.values()) {
            if (ownerMap != null && ownerMap.containsKey(aliasName)) {
                return ownerMap.get(aliasName);
            }
        }
        return null;
    }

    public String findAliasCommandExcluding(String aliasName, String... excludedOwners) {
        Set<String> excluded = new HashSet<>(Arrays.asList(excludedOwners));
        for (Map.Entry<String, Map<String, String>> entry : aliasesByOwner.entrySet()) {
            if (excluded.contains(entry.getKey())) continue;
            Map<String, String> ownerMap = entry.getValue();
            if (ownerMap != null && ownerMap.containsKey(aliasName)) {
                return ownerMap.get(aliasName);
            }
        }
        return null;
    }

    public boolean removeAliasFromAllOwners(String aliasName, boolean removeEmptyOwners) {
        for (Map.Entry<String, Map<String, String>> e : aliasesByOwner.entrySet()) {
            Map<String, String> m = e.getValue();
            if (m.remove(aliasName) != null) {
                published.remove(aliasName, e.getKey());
                sharedWith.remove(e.getKey() + ":" + aliasName);
                if (removeEmptyOwners && m.isEmpty()) aliasesByOwner.remove(e.getKey());
                return true;
            }
        }
        return false;
    }

    public Map<String, Map<String, String>> getAliasesByOwner() {
        return aliasesByOwner;
    }
}