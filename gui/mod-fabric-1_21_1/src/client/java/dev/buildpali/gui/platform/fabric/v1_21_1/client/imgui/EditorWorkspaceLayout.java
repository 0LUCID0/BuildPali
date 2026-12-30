package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import com.google.gson.Gson;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolsetGridModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure-logic model of customizable workspace blocks, slot assignments, vertical dock splits (up to 3),
 * tab groups, ordering, visibility, and user-pinned dynamic shortcuts (persisted as JSON).
 */
public final class EditorWorkspaceLayout {

    /** Maximum number of vertical split panes inside a single side dock (Roadmap 3). */
    public static final int MAX_DOCK_SPLITS = 3;

    public enum Slot {
        LEFT_DOCK("gui.layout.slot.left"),
        TOP_CONTEXT_BAR("gui.layout.slot.top"),
        RIGHT_DOCK("gui.layout.slot.right"),
        FLOATING("gui.layout.slot.floating");

        public final String langKey;

        Slot(String langKey) {
            this.langKey = langKey;
        }

        public Slot next() {
            Slot[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    public enum BlockId {
        CATEGORIES("gui.layout.block.categories"),
        SHORTCUTS("gui.layout.block.shortcuts"),
        MATERIAL_BAR("gui.layout.block.material"),
        TOOL_OPTIONS("gui.layout.block.tool_options"),
        SELECTION_ACTIONS("gui.layout.block.selection"),
        GLOBAL_ACTIONS("gui.layout.block.global"),
        ACTIVITY_PANEL("gui.layout.block.activity"),
        FILL("gui.panel.actions.fill", "fill", SELECTION_ACTIONS),
        REPLACE("gui.panel.edit.btn_replace", "replace", SELECTION_ACTIONS),
        HOLLOW("gui.panel.edit.btn_hollow", "hollow", SELECTION_ACTIONS),
        WALLS("gui.panel.edit.btn_walls", "wall", SELECTION_ACTIONS),
        EXPAND("gui.sel.expand", "expand", SELECTION_ACTIONS),
        CLEAR_SELECTION("gui.panel.actions.clear", "deselect", SELECTION_ACTIONS),
        COPY("gui.panel.actions.copy", "copy", GLOBAL_ACTIONS),
        CUT("gui.panel.actions.cut", "cut", GLOBAL_ACTIONS),
        PASTE("gui.panel.actions.paste", "paste", GLOBAL_ACTIONS),
        ROTATE("gui.panel.clip.rotate", "rotate", GLOBAL_ACTIONS),
        FLIP("gui.panel.clip.flip", "flip", GLOBAL_ACTIONS),
        GLOBAL_MASK("gui.panel.mask.btn_set", "mask", GLOBAL_ACTIONS),
        PANEL_TARGET(EditorScreenId.TARGET, ACTIVITY_PANEL),
        PANEL_REGION_INFO(EditorScreenId.REGION_INFO, ACTIVITY_PANEL),
        PANEL_ENTITY_MANAGER(EditorScreenId.ENTITY_MANAGER, ACTIVITY_PANEL),
        PANEL_IO(EditorScreenId.IO, ACTIVITY_PANEL),
        PANEL_CLIPBOARD(EditorScreenId.CLIPBOARD, ACTIVITY_PANEL),
        PANEL_HISTORY(EditorScreenId.HISTORY, ACTIVITY_PANEL),
        PANEL_WORLD(EditorScreenId.WORLD, ACTIVITY_PANEL),
        PANEL_MONITORING(EditorScreenId.MONITORING, ACTIVITY_PANEL),
        PANEL_AI(EditorScreenId.AI, ACTIVITY_PANEL);

        public final String langKey;
        public final String icon;
        public final BlockId parent;
        public final EditorScreenId panel;
        BlockId(EditorScreenId panel, BlockId parent) {
            this.langKey = panel.langKey;
            this.panel = panel;
            this.icon = null;
            this.parent = parent;
        }

        public static BlockId forPanel(EditorScreenId panel) {
            for (BlockId id : values()) if (id.panel != null && id.panel == panel) return id;
            return null;
        }

        BlockId(String langKey) { this(langKey, null, null); }

        BlockId(String langKey, String icon, BlockId parent) {
            this.langKey = langKey;
            this.icon = icon;
            this.parent = parent;
            this.panel = null;
        }
    }

    public enum ShortcutKind {
        TOOL,
        COMMAND,
        SCREEN
    }

    public record BlockPlacement(BlockId id, Slot slot, int order, boolean visible) {}

    public record ShortcutItem(String id, String label, ShortcutKind kind, String target) {}

    private static final class LayoutDto {
        int version = 1;
        Float floatingX, floatingY;
        List<BlockDto> blocks = new ArrayList<>();
        List<ShortcutDto> shortcuts = new ArrayList<>();
        Map<String, String> activeTabs;
        ToolsetGridModel.ToolsetDto toolset;
    }

    private static final class BlockDto {
        String id;
        String slot;
        int order;
        boolean visible;
        int split;
        String tabGroup;
        FloatingPlacement floating;
    }

    private static final class ShortcutDto {
        String id;
        String label;
        String kind;
        String target;
    }



    private final Map<BlockId, BlockPlacement> placements = new LinkedHashMap<>();
    private final Map<BlockId, Integer> dockSplits = new LinkedHashMap<>();
    private final Map<BlockId, String> tabGroups = new LinkedHashMap<>();
    private final Map<String, BlockId> activeTabs = new LinkedHashMap<>();
    private final List<ShortcutItem> shortcuts = new ArrayList<>();
    private final ToolsetGridModel toolset = ToolsetGridModel.defaults();

    public record FloatingPlacement(float x, float y, float width, float height) {
        public FloatingPlacement {
            x = Float.isFinite(x) ? Math.clamp(x, 0f, 1f) : 0.1f;
            y = Float.isFinite(y) ? Math.clamp(y, 0f, 1f) : 0.1f;
            width = Float.isFinite(width) && width > 0 ? width : 200f;
            height = Float.isFinite(height) && height > 0 ? height : 120f;
        }

        public ImGuiLayoutState.Rect bounds(int screenW, int screenH) {
            int w = Math.max(1, Math.min(screenW, Math.round(width)));
            int h = Math.max(1, Math.min(screenH, Math.round(height)));
            return new ImGuiLayoutState.Rect(Math.round(x * (screenW-w)), Math.round(y * (screenH-h)), w, h);
        }
    }

    private Map<BlockId, FloatingPlacement> floatingPlacements = new LinkedHashMap<>();

    public FloatingPlacement floatingPlacement(BlockId id) {
        if (floatingPlacements == null) floatingPlacements = new LinkedHashMap<>();
        return floatingPlacements.computeIfAbsent(id, key -> {
            float offset = (key.ordinal() % 9) * 0.055f;
            if (key.parent != null && key.panel == null) return new FloatingPlacement(0.12f + offset, 0.1f + offset, 80f, 60f);
            return new FloatingPlacement(0.12f + offset, 0.1f + offset, 200f, 120f);
        });
    }

    public void setFloatingBounds(BlockId id, float x, float y, float w, float h, int screenW, int screenH) {
        if (floatingPlacements == null) floatingPlacements = new LinkedHashMap<>();
        floatingPlacements.put(id, new FloatingPlacement(x / Math.max(1f, screenW-w),
            y / Math.max(1f, screenH-h), w, h));
    }

    private EditorWorkspaceLayout() {
        resetDefaults();
    }

    public static EditorWorkspaceLayout defaults() {
        return new EditorWorkspaceLayout();
    }

    public static EditorWorkspaceLayout fromJson(String json) {
        EditorWorkspaceLayout layout = new EditorWorkspaceLayout();
        if (json == null || json.isBlank()) {
            return layout;
        }
        try {
            LayoutDto dto = new Gson().fromJson(json, LayoutDto.class);
            if (dto == null) {
                return layout;
            }

            if (dto.blocks != null && !dto.blocks.isEmpty()) {
                for (BlockDto b : dto.blocks) {
                    if (b == null || b.id == null) continue;
                    BlockId blockId = parseBlockId(b.id);
                    Slot slot = parseSlot(b.slot);
                    if (blockId != null && slot != null) {
                        layout.placements.put(blockId, new BlockPlacement(blockId, slot, b.order, b.visible));
                        if (b.split != 0) layout.dockSplits.put(blockId, clampSplit(b.split));
                        if (b.tabGroup != null && !b.tabGroup.isBlank()) {
                            layout.tabGroups.put(blockId, b.tabGroup.trim());
                        }
                        if (b.floating != null) layout.floatingPlacements.put(blockId, b.floating);
                        else if (slot == Slot.FLOATING && dto.floatingX != null && dto.floatingY != null) {
                            float offset = layout.floatingPlacements.size() * 0.045f;
                            layout.floatingPlacements.put(blockId, new FloatingPlacement(dto.floatingX + offset,
                                dto.floatingY + offset, 200f, 120f));
                        }
                    }
                }
                normalizeOrders(layout.placements);
            }
            layout.shortcuts.clear();
            if (dto.shortcuts != null) {
                Set<String> seenTargets = new LinkedHashSet<>();
                for (ShortcutDto s : dto.shortcuts) {
                    if (s == null || s.target == null || s.target.isBlank()) continue;
                    if (!seenTargets.add(s.target)) continue;
                    ShortcutKind kind = parseShortcutKind(s.kind);
                    String label = (s.label == null || s.label.isBlank()) ? s.target : s.label;
                    String id = (s.id == null || s.id.isBlank()) ? ("sc:" + s.target) : s.id;
                    layout.shortcuts.add(new ShortcutItem(id, label, kind, s.target));
                }
            }
            if (dto.activeTabs != null) {
                for (Map.Entry<String, String> e : dto.activeTabs.entrySet()) {
                    if (e.getKey() == null || e.getKey().isBlank() || e.getValue() == null) continue;
                    BlockId active = parseBlockId(e.getValue());
                    if (active != null) layout.activeTabs.put(e.getKey().trim(), active);
                }
            }
            if (dto.toolset != null) {
                layout.toolset.loadFromDto(dto.toolset);
            }
        } catch (RuntimeException ignored) {
            return defaults();
        }
        return layout;
    }

    public void resetDefaults() {
        if (floatingPlacements != null) floatingPlacements.clear();
        placements.clear();
        dockSplits.clear();
        tabGroups.clear();
        activeTabs.clear();
        placements.put(BlockId.CATEGORIES, new BlockPlacement(BlockId.CATEGORIES, Slot.LEFT_DOCK, 0, true));
        placements.put(BlockId.MATERIAL_BAR, new BlockPlacement(BlockId.MATERIAL_BAR, Slot.LEFT_DOCK, 1, true));
        placements.put(BlockId.TOOL_OPTIONS, new BlockPlacement(BlockId.TOOL_OPTIONS, Slot.LEFT_DOCK, 2, true));
        placements.put(BlockId.SHORTCUTS, new BlockPlacement(BlockId.SHORTCUTS, Slot.LEFT_DOCK, 3, false));
        placements.put(BlockId.SELECTION_ACTIONS, new BlockPlacement(BlockId.SELECTION_ACTIONS, Slot.LEFT_DOCK, 4, false));
        placements.put(BlockId.ACTIVITY_PANEL, new BlockPlacement(BlockId.ACTIVITY_PANEL, Slot.RIGHT_DOCK, 0, true));
        placements.put(BlockId.GLOBAL_ACTIONS, new BlockPlacement(BlockId.GLOBAL_ACTIONS, Slot.LEFT_DOCK, 5, false));
        shortcuts.clear();
        if (toolset != null) {
            toolset.resetDefaults();
        }
    }

    public ToolsetGridModel toolset() {
        return toolset;
    }

    public BlockPlacement placementOf(BlockId id) {
        return placements.get(id);
    }

    public List<BlockPlacement> allPlacements() {
        List<BlockPlacement> list = new ArrayList<>(placements.values());
        list.sort(Comparator.comparingInt(BlockPlacement::order).thenComparingInt(p -> p.id().ordinal()));
        return list;
    }

    public List<BlockPlacement> blocksIn(Slot slot) {
        List<BlockPlacement> out = new ArrayList<>();
        for (BlockPlacement p : placements.values()) {
            if (p.visible() && p.slot() == slot) {
                out.add(p);
            }
        }
        out.sort(Comparator.comparingInt(BlockPlacement::order).thenComparingInt(p -> p.id().ordinal()));
        return out;
    }

    public void restoreToParent(BlockId id) {
        if (id.parent != null) {
            placements.remove(id);
            dockSplits.remove(id);
            tabGroups.remove(id);
        }
    }

    /** Vertical split pane index ({@code 0..MAX_DOCK_SPLITS-1}) assigned to {@code id}. */
    public int splitOf(BlockId id) {
        if (id == null) return 0;
        return clampSplit(dockSplits.getOrDefault(id, 0));
    }

    /** Assigns {@code id} to vertical split pane {@code split}, clamped to {@code 0..MAX_DOCK_SPLITS-1}. */
    public void setSplit(BlockId id, int split) {
        if (id == null || !placements.containsKey(id)) return;
        int clamped = clampSplit(split);
        if (clamped == 0) dockSplits.remove(id);
        else dockSplits.put(id, clamped);
    }

    /** Number of vertical split panes used by visible blocks in {@code slot} (0 when empty, max 3). */
    public int splitCount(Slot slot) {
        List<BlockPlacement> inSlot = blocksIn(slot);
        if (inSlot.isEmpty()) return 0;
        int max = 0;
        for (BlockPlacement p : inSlot) {
            int s = splitOf(p.id());
            if (s > max) max = s;
        }
        return max + 1;
    }

    /** Visible blocks placed in {@code slot} inside vertical split pane {@code split}, ordered. */
    public List<BlockPlacement> blocksIn(Slot slot, int split) {
        int target = clampSplit(split);
        List<BlockPlacement> out = new ArrayList<>();
        for (BlockPlacement p : blocksIn(slot)) {
            if (splitOf(p.id()) == target) out.add(p);
        }
        return out;
    }

    /** Tab group name for {@code id}, or empty string when not stacked in a tab group. */
    public String tabGroupOf(BlockId id) {
        if (id == null) return "";
        return tabGroups.getOrDefault(id, "");
    }

    /** Sets or clears (when null/blank) the tab group name for {@code id}. */
    public void setTabGroup(BlockId id, String group) {
        if (id == null || !placements.containsKey(id)) return;
        String clean = group == null ? "" : group.trim();
        if (clean.isEmpty()) tabGroups.remove(id);
        else tabGroups.put(id, clean);
    }

    /** Groups visible blocks in {@code slot}/{@code split} into ordered tab stacks (ungrouped = size-1 list). */
    public List<List<BlockPlacement>> tabStacksIn(Slot slot, int split) {
        List<BlockPlacement> blocks = blocksIn(slot, split);
        List<List<BlockPlacement>> stacks = new ArrayList<>();
        Map<String, List<BlockPlacement>> byGroup = new LinkedHashMap<>();
        for (BlockPlacement p : blocks) {
            String g = tabGroupOf(p.id());
            if (g.isEmpty()) {
                stacks.add(List.of(p));
            } else {
                List<BlockPlacement> stack = byGroup.get(g);
                if (stack == null) {
                    stack = new ArrayList<>();
                    byGroup.put(g, stack);
                    stacks.add(stack);
                }
                stack.add(p);
            }
        }
        return stacks;
    }

    /** Returns the active tab block for {@code group}, or null if none is recorded. */
    public BlockId activeTab(String group) {
        if (group == null || group.isBlank()) return null;
        return activeTabs.get(group.trim());
    }

    /** Records the active tab block for {@code group} (clears when {@code id} is null). */
    public void setActiveTab(String group, BlockId id) {
        if (group == null || group.isBlank()) return;
        String clean = group.trim();
        if (id == null) activeTabs.remove(clean);
        else activeTabs.put(clean, id);
    }

    private static int clampSplit(int split) {
        return Math.max(0, Math.min(MAX_DOCK_SPLITS - 1, split));
    }

    public void setSlot(BlockId id, Slot slot) {
        if (id == null || slot == null) return;
        BlockPlacement cur = placements.get(id);
        if (cur == null) { placeAt(id, slot, blocksIn(slot).size()); return; }
        int maxOrder = 0;
        for (BlockPlacement p : placements.values()) {
            if (p.slot() == slot && p.id() != id) {
                maxOrder = Math.max(maxOrder, p.order() + 1);
            }
        }
        placements.put(id, new BlockPlacement(id, slot, cur.slot() == slot ? cur.order() : maxOrder, cur.visible()));
        normalizeOrders(placements);
    }

    /** Moves {@code id} to {@code targetSlot} at {@code targetIndexInSlot} and makes it visible, packing orders. */
    public void placeAt(BlockId id, Slot targetSlot, int targetIndexInSlot) {
        if (id == null || targetSlot == null) return;
        placements.put(id, new BlockPlacement(id, targetSlot, 0, true));

        List<BlockId> slotVisible = new ArrayList<>();
        for (BlockPlacement p : allPlacements()) {
            if (p.id() != id && p.visible() && p.slot() == targetSlot) {
                slotVisible.add(p.id());
            }
        }
        int clampedIdx = Math.max(0, Math.min(slotVisible.size(), targetIndexInSlot));
        slotVisible.add(clampedIdx, id);

        int order = 0;
        for (Slot s : Slot.values()) {
            if (s == targetSlot) {
                for (BlockId bid : slotVisible) {
                    placements.put(bid, new BlockPlacement(bid, s, order++, true));
                }
            } else {
                for (BlockPlacement p : allPlacements()) {
                    if (p.id() != id && p.visible() && p.slot() == s) {
                        placements.put(p.id(), new BlockPlacement(p.id(), s, order++, true));
                    }
                }
            }
        }
        for (BlockPlacement p : allPlacements()) {
            if (!p.visible()) {
                placements.put(p.id(), new BlockPlacement(p.id(), p.slot(), order++, false));
            }
        }
    }

    public void setVisible(BlockId id, boolean visible) {
        if (id == null) return;
        BlockPlacement cur = placements.get(id);
        if (cur == null) cur = new BlockPlacement(id, Slot.FLOATING, placements.size(), visible);
        placements.put(id, new BlockPlacement(id, cur.slot(), cur.order(), visible));
    }

    public void moveOrder(BlockId id, int delta) {
        if (id == null || delta == 0) return;
        List<BlockPlacement> ordered = allPlacements();
        int idx = -1;
        for (int i = 0; i < ordered.size(); i++) {
            if (ordered.get(i).id() == id) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return;
        int target = Math.max(0, Math.min(ordered.size() - 1, idx + (delta > 0 ? 1 : -1)));
        if (target == idx) return;
        Collections.swap(ordered, idx, target);
        for (int i = 0; i < ordered.size(); i++) {
            BlockPlacement p = ordered.get(i);
            placements.put(p.id(), new BlockPlacement(p.id(), p.slot(), i, p.visible()));
        }
    }

    public List<ShortcutItem> shortcuts() {
        return Collections.unmodifiableList(shortcuts);
    }

    public boolean hasShortcut(String target) {
        if (target == null) return false;
        for (ShortcutItem s : shortcuts) {
            if (Objects.equals(s.target(), target)) return true;
        }
        return false;
    }

    public boolean addShortcut(ShortcutItem item) {
        if (item == null || item.target() == null || item.target().isBlank()) return false;
        if (hasShortcut(item.target())) return false;
        shortcuts.add(new ShortcutItem(
            item.id() == null || item.id().isBlank() ? ("sc:" + item.target()) : item.id(),
            item.label() == null || item.label().isBlank() ? item.target() : item.label(),
            item.kind() == null ? ShortcutKind.TOOL : item.kind(),
            item.target()
        ));
        setVisible(BlockId.SHORTCUTS, true);   // hidden while there is nothing in it
        return true;
    }

    public boolean removeShortcutByTarget(String target) {
        return shortcuts.removeIf(s -> Objects.equals(s.target(), target));
    }

    public boolean toggleShortcut(ShortcutItem item) {
        if (item == null || item.target() == null || item.target().isBlank()) return false;
        if (hasShortcut(item.target())) {
            removeShortcutByTarget(item.target());
            return false;
        }
        return addShortcut(item);
    }

    public void moveShortcut(int index, int delta) {
        if (index < 0 || index >= shortcuts.size() || delta == 0) return;
        int target = Math.max(0, Math.min(shortcuts.size() - 1, index + (delta > 0 ? 1 : -1)));
        if (target != index) {
            Collections.swap(shortcuts, index, target);
        }
    }

    public String toJson() {
        LayoutDto dto = new LayoutDto();
        for (BlockPlacement p : allPlacements()) {
            BlockDto b = new BlockDto();
            b.id = p.id().name();
            b.slot = p.slot().name();
            b.order = p.order();
            b.visible = p.visible();
            int split = splitOf(p.id());
            if (split > 0) b.split = split;
            String group = tabGroupOf(p.id());
            if (!group.isEmpty()) b.tabGroup = group;
            if (floatingPlacements != null) b.floating = floatingPlacements.get(p.id());
            dto.blocks.add(b);
        }
        for (ShortcutItem s : shortcuts) {
            ShortcutDto sd = new ShortcutDto();
            sd.id = s.id();
            sd.label = s.label();
            sd.kind = s.kind().name();
            sd.target = s.target();
            dto.shortcuts.add(sd);
        }
        if (!activeTabs.isEmpty()) {
            dto.activeTabs = new LinkedHashMap<>();
            activeTabs.forEach((k, v) -> dto.activeTabs.put(k, v.name()));
        }
        if (toolset != null) {
            dto.toolset = toolset.toDto();
        }
        return new Gson().toJson(dto);
    }

    private static void normalizeOrders(Map<BlockId, BlockPlacement> map) {
        List<BlockPlacement> all = new ArrayList<>(map.values());
        all.sort(Comparator.comparingInt(BlockPlacement::order).thenComparingInt(p -> p.id().ordinal()));
        for (int i = 0; i < all.size(); i++) {
            BlockPlacement p = all.get(i);
            map.put(p.id(), new BlockPlacement(p.id(), p.slot(), i, p.visible()));
        }
    }

    private static BlockId parseBlockId(String raw) {
        try {
            return BlockId.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Slot parseSlot(String raw) {
        try {
            return Slot.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static ShortcutKind parseShortcutKind(String raw) {
        try {
            return ShortcutKind.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return ShortcutKind.TOOL;
        }
    }
}
