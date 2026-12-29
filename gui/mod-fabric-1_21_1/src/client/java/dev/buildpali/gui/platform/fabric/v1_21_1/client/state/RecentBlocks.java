package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockStateText;

import java.util.ArrayList;
import java.util.List;

/** The blocks used last (up to 24, newest first), kept with the settings: the first row of every block list. */
public final class RecentBlocks {

    private static final int MOST = 24;

    private RecentBlocks() {}

    public static List<String> get() {
        return List.copyOf(EditorState.get().recentBlocks);
    }

    /** Puts these blocks first; anything that is not a block (a function, a preset) is left out. */
    public static void note(List<String> blocks) {
        List<String> next = with(EditorState.get().recentBlocks, blocks);
        if (next.equals(EditorState.get().recentBlocks)) return;
        EditorState.get().recentBlocks = next;
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    /** {@code before} with {@code blocks} in front, each once; those already in front stay in their order. */
    static List<String> with(List<String> before, List<String> blocks) {
        List<String> ids = new ArrayList<>();
        for (String b : blocks) {
            String id = BlockStateText.id(b);
            if (BlockStateText.isBlock(b) && !ids.contains(id)) ids.add(id);
        }
        if (before.size() >= ids.size() && before.subList(0, ids.size()).containsAll(ids)) return before;
        for (String b : before) if (!ids.contains(b)) ids.add(b);
        return new ArrayList<>(ids.subList(0, Math.min(MOST, ids.size())));
    }
}
