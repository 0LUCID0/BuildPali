package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockStateText;

import java.util.ArrayList;
import java.util.List;

/** The blocks marked in the block list (up to 32, newest first), kept with the settings: its favourites category. */
public final class FavoriteBlocks {

    private static final int MOST = 32;

    private FavoriteBlocks() {}

    public static List<String> get() {
        return List.copyOf(EditorState.get().favoriteBlocks);
    }

    public static boolean contains(String block) {
        return EditorState.get().favoriteBlocks.contains(BlockStateText.id(block));
    }

    /** Marks the block, or takes the mark off. */
    public static void toggle(String block) {
        String id = BlockStateText.id(block);
        if (id.isEmpty()) return;
        List<String> next = new ArrayList<>(EditorState.get().favoriteBlocks);
        if (!next.remove(id)) {
            next.add(0, id);
            if (next.size() > MOST) next.remove(MOST);
        }
        EditorState.get().favoriteBlocks = next;
        EditorConfigPersistenceManager.autoSaveSettings();
    }
}
