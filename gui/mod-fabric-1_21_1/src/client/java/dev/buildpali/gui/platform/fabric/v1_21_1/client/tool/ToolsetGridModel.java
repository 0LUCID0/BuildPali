package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure-logic model of the mobile-app-style customizable left toolset launcher.
 * <p>
 * Elevates mid-level modes and tools to a flat top-level grid of standalone tool tiles and
 * expandable 2x2-preview app folders (max depth &lt;= 2), supporting drag-reordering, promoting
 * items out of folders, packing tiles into folders, view-mode switching, and JSON round-trip
 * inside {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout}.
 */
public final class ToolsetGridModel {

    public enum ViewMode {
        GRID,
        LIST
    }

    public enum EntryKind {
        TOOL,
        FOLDER
    }

    public record Entry(
        String id,
        EntryKind kind,
        String labelKey,
        String customLabel,
        List<String> itemIds
    ) {
        public Entry {
            itemIds = itemIds == null ? List.of() : List.copyOf(itemIds);
        }

        public String primaryItemId() {
            if (kind == EntryKind.TOOL) return id;
            return itemIds.isEmpty() ? null : itemIds.get(0);
        }
    }

    private static final int MAX_RECENT_TOOLS = 4;

    public static final class ToolsetDto {
        public String viewMode = ViewMode.GRID.name();
        public int nextCustomFolderId = 1;
        public List<EntryDto> entries = new ArrayList<>();
        public Map<String, String> lastUsedInFolder = new HashMap<>();
        public List<String> recentToolIds = new ArrayList<>();
    }

    public static final class EntryDto {
        public String id;
        public String kind;
        public String labelKey;
        public String customLabel;
        public List<String> itemIds = new ArrayList<>();
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, String> lastUsedInFolder = new HashMap<>();
    private final List<String> recentToolIds = new ArrayList<>();
    private ViewMode viewMode = ViewMode.GRID;
    private int nextCustomFolderId = 1;

    private ToolsetGridModel() {
        resetDefaults();
    }

    public static ToolsetGridModel defaults() {
        return new ToolsetGridModel();
    }

    public void resetDefaults() {
        entries.clear();
        lastUsedInFolder.clear();
        recentToolIds.clear();
        recentToolIds.add("panel.sel.mode.box");
        recentToolIds.add("brush:paint");
        recentToolIds.add("brush:replace");
        viewMode = ViewMode.GRID;
        nextCustomFolderId = 1;

        addStandalone("panel.sel.mode.box");
        addStandalone("panel.sel.mode.magic");
        addFolder("folder:select", "gui.toolset.folder.select",
            List.of("panel.sel.mode.free", "panel.sel.mode.lasso", "panel.sel.mode.ruler"));
        addStandalone("brush:paint");
        addStandalone("brush:replace");
        addFolder("folder:sculpt", "gui.toolset.folder.sculpt",
            List.of("brush:smooth", "brush:raise", "brush:lower", "brush:flatten", "brush:erode"));
        addFolder("folder:terrain", "gui.toolset.folder.terrain",
            List.of("brush:noise", "brush:heightmap", "brush:surface", "picker:brush"));
        addFolder("folder:scatter", "gui.toolset.folder.scatter",
            List.of("brush:scatter", "brush:splatter"));
        addFolder("folder:shape", "gui.toolset.folder.shape",
            List.of("shape:sphere", "shape:dome", "shape:cylinder", "shape:cuboid", "shape:torus", "picker:shape"));
        addFolder("folder:line", "gui.toolset.folder.line",
            List.of("panel.line.mode.line", "panel.line.mode.path", "panel.line.mode.catenary", "panel.line.mode.gradient", "panel.line.mode.sweep"));
        addFolder("folder:biome", "gui.toolset.folder.biome",
            List.of("quick.tool.biome", "panel.world.mode.clent"));
        addStandalone("quick.tool.text");
        addStandalone("quick.tool.feature");
        addStandalone("quick.tool.structure");
        addStandalone("quick.tool.maze");
        addFolder("folder:edit_ops", "gui.toolset.folder.edit_ops",
            List.of("section.operations", "section.mask"));
    }

    private void addStandalone(String itemId) {
        entries.add(new Entry(itemId, EntryKind.TOOL, null, null, List.of(itemId)));
    }

    private void addFolder(String id, String labelKey, List<String> items) {
        entries.add(new Entry(id, EntryKind.FOLDER, labelKey, null, items));
    }

    public List<Entry> entries() {
        return Collections.unmodifiableList(entries);
    }

    public ViewMode viewMode() {
        return viewMode;
    }

    public void setViewMode(ViewMode mode) {
        if (mode != null) {
            this.viewMode = mode;
        }
    }

    public boolean renameFolder(String id, String name) {
        int index = indexOfEntry(id);
        if (index < 0 || name == null) return false;
        Entry folder = entries.get(index);
        if (folder.kind() != EntryKind.FOLDER) return false;
        String label = name.strip();
        if (label.isEmpty()) label = null;
        if (java.util.Objects.equals(folder.customLabel(), label)) return false;
        entries.set(index, new Entry(id, EntryKind.FOLDER, folder.labelKey(), label, folder.itemIds()));
        return true;
    }

    public Entry findEntry(String id) {
        if (id == null || id.isBlank()) return null;
        for (Entry e : entries) {
            if (e.id().equals(id)) return e;
        }
        return null;
    }

    public Entry findFolderContaining(String itemId) {
        if (itemId == null || itemId.isBlank()) return null;
        for (Entry e : entries) {
            if (e.kind() == EntryKind.FOLDER && e.itemIds().contains(itemId)) {
                return e;
            }
        }
        return null;
    }

    public int indexOfEntry(String entryId) {
        if (entryId == null) return -1;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id().equals(entryId)) return i;
        }
        return -1;
    }

    public boolean reorderTopLevel(String entryId, int targetIndex) {
        int cur = indexOfEntry(entryId);
        if (cur < 0) return false;
        int clamped = Math.max(0, Math.min(entries.size() - 1, targetIndex));
        if (clamped == cur) return false;
        Entry moved = entries.remove(cur);
        entries.add(clamped, moved);
        return true;
    }

    public boolean reorderInFolder(String folderId, String itemId, int targetIndex) {
        int fIdx = indexOfEntry(folderId);
        if (fIdx < 0) return false;
        Entry folder = entries.get(fIdx);
        if (folder.kind() != EntryKind.FOLDER) return false;
        List<String> items = new ArrayList<>(folder.itemIds());
        int cur = items.indexOf(itemId);
        if (cur < 0) return false;
        int clamped = Math.max(0, Math.min(items.size() - 1, targetIndex));
        if (clamped == cur) return false;
        items.remove(cur);
        items.add(clamped, itemId);
        entries.set(fIdx, new Entry(folder.id(), EntryKind.FOLDER, folder.labelKey(), folder.customLabel(), items));
        return true;
    }

    /**
     * Promotes an item from inside {@code folderId} onto the top-level grid at {@code targetTopIndex}.
     * Unwraps {@code folderId} automatically if 0 or 1 children remain.
     */
    public boolean promoteFromFolder(String folderId, String itemId, int targetTopIndex) {
        if (itemId == null || LeftToolCatalog.find(itemId) == null) return false;
        int fIdx = indexOfEntry(folderId);
        if (fIdx < 0) return false;
        Entry folder = entries.get(fIdx);
        if (folder.kind() != EntryKind.FOLDER) return false;
        List<String> items = new ArrayList<>(folder.itemIds());
        if (!items.remove(itemId)) return false;

        int adjustedTarget = targetTopIndex;
        if (items.isEmpty()) {
            entries.remove(fIdx);
            lastUsedInFolder.remove(folderId);
            if (fIdx < adjustedTarget) adjustedTarget--;
        } else if (items.size() == 1) {
            String sole = items.get(0);
            entries.set(fIdx, new Entry(sole, EntryKind.TOOL, null, null, List.of(sole)));
            lastUsedInFolder.remove(folderId);
        } else {
            if (itemId.equals(lastUsedInFolder.get(folderId))) {
                lastUsedInFolder.put(folderId, items.get(0));
            }
            entries.set(fIdx, new Entry(folder.id(), EntryKind.FOLDER, folder.labelKey(), folder.customLabel(), items));
        }

        int insertIdx = Math.max(0, Math.min(entries.size(), adjustedTarget));
        entries.add(insertIdx, new Entry(itemId, EntryKind.TOOL, null, null, List.of(itemId)));
        return true;
    }

    /**
     * Moves a standalone tool or an item from {@code sourceFolderIdOrNull} into {@code targetFolderId}.
     * Rejects nesting a folder inside another folder.
     */
    public boolean dockIntoFolder(String sourceItemId, String sourceFolderIdOrNull, String targetFolderId) {
        if (sourceItemId == null || targetFolderId == null) return false;
        if (LeftToolCatalog.find(sourceItemId) == null) return false;
        int targetIdx = indexOfEntry(targetFolderId);
        if (targetIdx < 0 || entries.get(targetIdx).kind() != EntryKind.FOLDER) return false;
        if (Objects.equals(sourceFolderIdOrNull, targetFolderId)) return false;

        if (!removeSourceItem(sourceItemId, sourceFolderIdOrNull)) {
            return false;
        }
        targetIdx = indexOfEntry(targetFolderId);
        if (targetIdx < 0) {
            // Re-add standalone if target somehow vanished (defensive)
            entries.add(new Entry(sourceItemId, EntryKind.TOOL, null, null, List.of(sourceItemId)));
            return false;
        }
        Entry target = entries.get(targetIdx);
        List<String> updated = new ArrayList<>(target.itemIds());
        if (!updated.contains(sourceItemId)) {
            updated.add(sourceItemId);
        }
        entries.set(targetIdx, new Entry(target.id(), EntryKind.FOLDER, target.labelKey(), target.customLabel(), updated));
        return true;
    }

    /**
     * Merges {@code draggedItemId} (either standalone or from {@code draggedFromFolderIdOrNull})
     * with standalone {@code targetToolId} into a newly created folder at {@code targetToolId}'s slot.
     *
     * @return the new folder ID, or {@code null} if the merge is invalid
     */
    public String mergeIntoFolder(String draggedItemId, String draggedFromFolderIdOrNull, String targetToolId) {
        if (draggedItemId == null || targetToolId == null || Objects.equals(draggedItemId, targetToolId)) {
            return null;
        }
        if (LeftToolCatalog.find(draggedItemId) == null || LeftToolCatalog.find(targetToolId) == null) {
            return null;
        }
        int targetIdx = indexOfEntry(targetToolId);
        if (targetIdx < 0 || entries.get(targetIdx).kind() != EntryKind.TOOL) {
            return null;
        }
        if (!removeSourceItem(draggedItemId, draggedFromFolderIdOrNull)) {
            return null;
        }
        targetIdx = indexOfEntry(targetToolId);
        if (targetIdx < 0) {
            entries.add(new Entry(draggedItemId, EntryKind.TOOL, null, null, List.of(draggedItemId)));
            return null;
        }
        String newFolderId = allocateCustomFolderId();
        entries.set(targetIdx, new Entry(
            newFolderId, EntryKind.FOLDER, "gui.toolset.folder.custom", null, List.of(targetToolId, draggedItemId)
        ));
        lastUsedInFolder.put(newFolderId, targetToolId);
        return newFolderId;
    }

    /**
     * Expands all children of {@code folderId} directly onto the top-level grid in place.
     */
    public boolean ungroupFolder(String folderId) {
        int idx = indexOfEntry(folderId);
        if (idx < 0) return false;
        Entry folder = entries.get(idx);
        if (folder.kind() != EntryKind.FOLDER) return false;
        entries.remove(idx);
        lastUsedInFolder.remove(folderId);
        int insertAt = idx;
        for (String itemId : folder.itemIds()) {
            if (LeftToolCatalog.find(itemId) != null) {
                entries.add(insertAt++, new Entry(itemId, EntryKind.TOOL, null, null, List.of(itemId)));
            }
        }
        return true;
    }

    public void rememberLastUsed(String folderId, String itemId) {
        if (folderId == null || itemId == null) return;
        Entry f = findEntry(folderId);
        if (f != null && f.kind() == EntryKind.FOLDER && f.itemIds().contains(itemId)) {
            lastUsedInFolder.put(folderId, itemId);
        }
    }

    public String preferredItemForFolder(String folderId) {
        Entry f = findEntry(folderId);
        if (f == null || f.kind() != EntryKind.FOLDER || f.itemIds().isEmpty()) return null;
        String last = lastUsedInFolder.get(folderId);
        if (last != null && f.itemIds().contains(last)) {
            return last;
        }
        return f.itemIds().get(0);
    }

    public List<String> recentToolIds() {
        return Collections.unmodifiableList(recentToolIds);
    }

    public void recordRecentTool(String itemId) {
        if (itemId == null || itemId.isBlank() || LeftToolCatalog.find(itemId) == null) return;
        recentToolIds.remove(itemId);
        recentToolIds.add(0, itemId);
        while (recentToolIds.size() > MAX_RECENT_TOOLS) {
            recentToolIds.remove(recentToolIds.size() - 1);
        }
    }

    public ToolsetDto toDto() {
        ToolsetDto dto = new ToolsetDto();
        dto.viewMode = viewMode.name();
        dto.nextCustomFolderId = nextCustomFolderId;
        dto.lastUsedInFolder = new HashMap<>(lastUsedInFolder);
        dto.recentToolIds = new ArrayList<>(recentToolIds);
        for (Entry e : entries) {
            EntryDto ed = new EntryDto();
            ed.id = e.id();
            ed.kind = e.kind().name();
            ed.labelKey = e.labelKey();
            ed.customLabel = e.customLabel();
            ed.itemIds = new ArrayList<>(e.itemIds());
            dto.entries.add(ed);
        }
        return dto;
    }

    public void loadFromDto(ToolsetDto dto) {
        if (dto == null || dto.entries == null || dto.entries.isEmpty()) {
            resetDefaults();
            return;
        }
        viewMode = parseViewMode(dto.viewMode);
        nextCustomFolderId = Math.max(1, dto.nextCustomFolderId);
        entries.clear();
        lastUsedInFolder.clear();
        recentToolIds.clear();
        if (dto.lastUsedInFolder != null) {
            lastUsedInFolder.putAll(dto.lastUsedInFolder);
        }
        if (dto.recentToolIds != null) {
            for (String rid : dto.recentToolIds) {
                if (rid != null && !rid.isBlank() && LeftToolCatalog.find(rid) != null && !recentToolIds.contains(rid)) {
                    recentToolIds.add(rid);
                    if (recentToolIds.size() >= MAX_RECENT_TOOLS) break;
                }
            }
        }
        if (recentToolIds.isEmpty()) {
            recentToolIds.add("panel.sel.mode.box");
            recentToolIds.add("brush:paint");
            recentToolIds.add("brush:replace");
        }
        for (EntryDto ed : dto.entries) {
            if (ed == null || ed.id == null || ed.id.isBlank()) continue;
            EntryKind kind = parseEntryKind(ed.kind);
            if (kind == EntryKind.TOOL) {
                entries.add(new Entry(ed.id, EntryKind.TOOL, ed.labelKey, ed.customLabel, List.of(ed.id)));
            } else {
                List<String> children = ed.itemIds == null ? List.of() : ed.itemIds;
                entries.add(new Entry(ed.id, EntryKind.FOLDER, ed.labelKey, ed.customLabel, children));
            }
        }
        ensureAllCatalogItemsPresent();
    }

    /**
     * Reconciles current layout against {@link LeftToolCatalog#ITEMS}: drops unknown tool IDs,
     * deduplicates repeated entries, unwraps folders with &lt;= 1 child, and appends any newly added
     * catalog items so no tool can ever disappear.
     */
    public void ensureAllCatalogItemsPresent() {
        Set<String> seenTools = new LinkedHashSet<>();
        Set<String> seenEntryIds = new LinkedHashSet<>();
        List<Entry> cleaned = new ArrayList<>();

        for (Entry e : entries) {
            if (e.kind() == EntryKind.TOOL) {
                if (LeftToolCatalog.find(e.id()) != null && seenTools.add(e.id()) && seenEntryIds.add(e.id())) {
                    cleaned.add(new Entry(e.id(), EntryKind.TOOL, null, null, List.of(e.id())));
                }
            } else {
                List<String> validChildren = new ArrayList<>();
                for (String child : e.itemIds()) {
                    if (LeftToolCatalog.find(child) != null && seenTools.add(child)) {
                        validChildren.add(child);
                    }
                }
                if (validChildren.size() == 1) {
                    String sole = validChildren.get(0);
                    if (seenEntryIds.add(sole)) {
                        cleaned.add(new Entry(sole, EntryKind.TOOL, null, null, List.of(sole)));
                    }
                    lastUsedInFolder.remove(e.id());
                } else if (validChildren.size() > 1) {
                    String fId = seenEntryIds.add(e.id()) ? e.id() : allocateCustomFolderId();
                    seenEntryIds.add(fId);
                    String lblKey = (e.labelKey() == null || e.labelKey().isBlank()) ? "gui.toolset.folder.custom" : e.labelKey();
                    cleaned.add(new Entry(fId, EntryKind.FOLDER, lblKey, e.customLabel(), validChildren));
                    String prev = lastUsedInFolder.get(fId);
                    if (prev != null && !validChildren.contains(prev)) {
                        lastUsedInFolder.remove(fId);
                    }
                } else {
                    lastUsedInFolder.remove(e.id());
                }
            }
        }

        for (LeftToolCatalog.ToolItem item : LeftToolCatalog.ITEMS) {
            if (seenTools.add(item.id()) && seenEntryIds.add(item.id())) {
                cleaned.add(new Entry(item.id(), EntryKind.TOOL, null, null, List.of(item.id())));
            }
        }

        entries.clear();
        entries.addAll(cleaned);
    }

    private boolean removeSourceItem(String itemId, String sourceFolderIdOrNull) {
        if (sourceFolderIdOrNull == null) {
            int srcIdx = indexOfEntry(itemId);
            if (srcIdx < 0 || entries.get(srcIdx).kind() != EntryKind.TOOL) return false;
            entries.remove(srcIdx);
            return true;
        }
        int fIdx = indexOfEntry(sourceFolderIdOrNull);
        if (fIdx < 0 || entries.get(fIdx).kind() != EntryKind.FOLDER) return false;
        Entry folder = entries.get(fIdx);
        List<String> remaining = new ArrayList<>(folder.itemIds());
        if (!remaining.remove(itemId)) return false;

        if (remaining.isEmpty()) {
            entries.remove(fIdx);
            lastUsedInFolder.remove(sourceFolderIdOrNull);
        } else if (remaining.size() == 1) {
            String sole = remaining.get(0);
            entries.set(fIdx, new Entry(sole, EntryKind.TOOL, null, null, List.of(sole)));
            lastUsedInFolder.remove(sourceFolderIdOrNull);
        } else {
            if (itemId.equals(lastUsedInFolder.get(sourceFolderIdOrNull))) {
                lastUsedInFolder.put(sourceFolderIdOrNull, remaining.get(0));
            }
            entries.set(fIdx, new Entry(folder.id(), EntryKind.FOLDER, folder.labelKey(), folder.customLabel(), remaining));
        }
        return true;
    }

    private String allocateCustomFolderId() {
        String id;
        do {
            id = "folder:custom_" + (nextCustomFolderId++);
        } while (findEntry(id) != null);
        return id;
    }

    private static ViewMode parseViewMode(String raw) {
        if (raw == null) return ViewMode.GRID;
        try {
            return ViewMode.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return ViewMode.GRID;
        }
    }

    private static EntryKind parseEntryKind(String raw) {
        if (raw == null) return EntryKind.TOOL;
        try {
            return EntryKind.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return EntryKind.TOOL;
        }
    }
}
