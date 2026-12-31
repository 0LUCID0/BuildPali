package dev.buildpali.core.logic.object;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hierarchical user-authored object group tree (nested folders + assigned object IDs), persisted per world as JSON.
 */
public final class ObjectHierarchyTree {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** One folder/group node in the hierarchy. */
    public static final class Group {
        public String id;
        public String name;
        public String parentId;
        public boolean visible = true;
        public boolean locked = false;
        public List<String> children = new ArrayList<>();
        public List<String> members = new ArrayList<>();

        public Group() {}

        public Group(String id, String name, String parentId) {
            this.id = id;
            this.name = name;
            this.parentId = parentId;
        }
    }

    private static final class Snapshot {
        int version = 1;
        int nextId = 1;
        List<Group> groups = new ArrayList<>();
    }

    private final Map<String, Group> groups = new LinkedHashMap<>();
    private final Map<String, String> objectToGroup = new LinkedHashMap<>();
    private int nextId = 1;

    public ObjectHierarchyTree() {}

    /** Creates a new group under {@code parentId} (or at root when null/unknown). */
    public Group createGroup(String name, String parentId) {
        String cleanName = (name == null || name.trim().isEmpty()) ? "Group" : name.trim();
        String id = "grp-" + (nextId++);
        while (groups.containsKey(id)) {
            id = "grp-" + (nextId++);
        }
        String parent = (parentId != null && groups.containsKey(parentId)) ? parentId : null;
        Group g = new Group(id, cleanName, parent);
        groups.put(id, g);
        if (parent != null) {
            groups.get(parent).children.add(id);
        }
        return g;
    }

    public Group getGroup(String groupId) {
        return groupId == null ? null : groups.get(groupId);
    }

    public boolean renameGroup(String groupId, String newName) {
        Group g = getGroup(groupId);
        if (g == null || newName == null || newName.trim().isEmpty()) return false;
        g.name = newName.trim();
        return true;
    }

    /** Moves {@code groupId} under {@code newParentId} (null = root), rejecting cycles. */
    public boolean moveGroup(String groupId, String newParentId) {
        Group g = getGroup(groupId);
        if (g == null) return false;
        String targetParent = (newParentId != null && !newParentId.trim().isEmpty()) ? newParentId.trim() : null;
        if (targetParent != null && !groups.containsKey(targetParent)) return false;
        if (targetParent != null && isSelfOrDescendant(groupId, targetParent)) return false;

        if (g.parentId != null) {
            Group oldParent = groups.get(g.parentId);
            if (oldParent != null) oldParent.children.remove(groupId);
        }
        g.parentId = targetParent;
        if (targetParent != null) {
            List<String> targetChildren = groups.get(targetParent).children;
            if (!targetChildren.contains(groupId)) targetChildren.add(groupId);
        }
        return true;
    }

    /** Deletes {@code groupId} and promotes its direct child groups and members to its parent. */
    public boolean deleteGroup(String groupId) {
        Group g = groups.remove(groupId);
        if (g == null) return false;
        String parentId = g.parentId;
        Group parent = parentId == null ? null : groups.get(parentId);
        if (parent != null) {
            parent.children.remove(groupId);
        }
        for (String childId : new ArrayList<>(g.children)) {
            Group child = groups.get(childId);
            if (child != null) {
                child.parentId = parentId;
                if (parent != null && !parent.children.contains(childId)) {
                    parent.children.add(childId);
                }
            }
        }
        for (String objId : new ArrayList<>(g.members)) {
            if (parent != null) {
                if (!parent.members.contains(objId)) parent.members.add(objId);
                objectToGroup.put(objId, parent.id);
            } else {
                objectToGroup.remove(objId);
            }
        }
        return true;
    }

    /** Assigns {@code objectId} to {@code groupId}, removing it from any previous group. */
    public boolean assignObject(String objectId, String groupId) {
        if (objectId == null || objectId.trim().isEmpty()) return false;
        Group target = getGroup(groupId);
        if (target == null) return false;
        unassignObject(objectId);
        target.members.add(objectId);
        objectToGroup.put(objectId, target.id);
        return true;
    }

    /** Removes {@code objectId} from whichever group owns it (back to ungrouped/scanned candidates). */
    public boolean unassignObject(String objectId) {
        if (objectId == null) return false;
        String prevId = objectToGroup.remove(objectId);
        if (prevId == null) return false;
        Group prev = groups.get(prevId);
        if (prev != null) prev.members.remove(objectId);
        return true;
    }

    public String groupOfObject(String objectId) {
        return objectId == null ? null : objectToGroup.get(objectId);
    }

    public boolean setVisible(String groupId, boolean visible) {
        Group g = getGroup(groupId);
        if (g == null) return false;
        g.visible = visible;
        return true;
    }

    public boolean setLocked(String groupId, boolean locked) {
        Group g = getGroup(groupId);
        if (g == null) return false;
        g.locked = locked;
        return true;
    }

    public List<Group> rootGroups() {
        List<Group> out = new ArrayList<>();
        for (Group g : groups.values()) {
            if (g.parentId == null) out.add(g);
        }
        return out;
    }

    public List<Group> childrenOf(String groupId) {
        Group g = getGroup(groupId);
        if (g == null) return Collections.emptyList();
        List<Group> out = new ArrayList<>(g.children.size());
        for (String cid : g.children) {
            Group child = groups.get(cid);
            if (child != null) out.add(child);
        }
        return out;
    }

    public List<String> membersOf(String groupId) {
        Group g = getGroup(groupId);
        return g == null ? Collections.emptyList() : Collections.unmodifiableList(g.members);
    }

    public int groupCount() {
        return groups.size();
    }

    public String toJson() {
        Snapshot snap = new Snapshot();
        snap.nextId = nextId;
        snap.groups.addAll(groups.values());
        return GSON.toJson(snap);
    }

    public static ObjectHierarchyTree fromJson(String json) {
        ObjectHierarchyTree tree = new ObjectHierarchyTree();
        if (json == null || json.trim().isEmpty()) return tree;
        try {
            Snapshot snap = GSON.fromJson(json, Snapshot.class);
            if (snap == null || snap.groups == null) return tree;
            tree.nextId = Math.max(1, snap.nextId);
            for (Group g : snap.groups) {
                if (g == null || g.id == null || g.id.trim().isEmpty()) continue;
                Group copy = new Group(g.id.trim(), (g.name == null || g.name.trim().isEmpty()) ? g.id : g.name.trim(), g.parentId);
                copy.visible = g.visible;
                copy.locked = g.locked;
                if (g.members != null) {
                    for (String m : g.members) {
                        if (m != null && !m.trim().isEmpty() && !copy.members.contains(m)) {
                            copy.members.add(m);
                        }
                    }
                }
                tree.groups.put(copy.id, copy);
            }
            // Rebuild parent/child links and object ownership index cleanly, dropping broken references.
            for (Group g : tree.groups.values()) {
                if (g.parentId != null && (!tree.groups.containsKey(g.parentId) || tree.isSelfOrDescendant(g.id, g.parentId))) {
                    g.parentId = null;
                }
            }
            for (Group g : tree.groups.values()) {
                if (g.parentId != null) {
                    Group parent = tree.groups.get(g.parentId);
                    if (!parent.children.contains(g.id)) parent.children.add(g.id);
                }
                List<String> validMembers = new ArrayList<>();
                for (String m : g.members) {
                    if (!tree.objectToGroup.containsKey(m)) {
                        tree.objectToGroup.put(m, g.id);
                        validMembers.add(m);
                    }
                }
                g.members = validMembers;
            }
        } catch (RuntimeException ignored) {
            return new ObjectHierarchyTree();
        }
        return tree;
    }

    private boolean isSelfOrDescendant(String ancestorId, String candidateId) {
        String cur = candidateId;
        int guard = groups.size() + 1;
        while (cur != null && guard-- > 0) {
            if (cur.equals(ancestorId)) return true;
            Group g = groups.get(cur);
            cur = g == null ? null : g.parentId;
        }
        return false;
    }
}
