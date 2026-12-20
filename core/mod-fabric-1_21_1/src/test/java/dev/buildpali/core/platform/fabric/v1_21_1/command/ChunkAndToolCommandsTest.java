package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.ModCommandRegister;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilSearchItemHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilSearchItemHandler.SearchEntry;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilSearchItemHandler.SearchPage;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler.ClickType;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler.ToolType;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Command-tree coverage for selection info (SEL-04), chunk selection (SEL-05), chunk info (UT-09),
 * flood tool (TL-05), clipboard clear (CLIP-01) and the edit/history commands behind REG-03, UT-05, HIS-02, UT-07.
 */
class ChunkAndToolCommandsTest {

    private static CommandNode<ServerCommandSource> bp;

    @BeforeAll
    static void registerTree() {
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        ModCommandRegister.register(dispatcher);
        bp = dispatcher.getRoot().getChild("bp");
        assertNotNull(bp, "/bp root not registered");
    }

    private static CommandNode<ServerCommandSource> node(String... path) {
        CommandNode<ServerCommandSource> at = bp;
        StringBuilder seen = new StringBuilder("bp");
        for (String p : path) {
            seen.append(' ').append(p);
            at = at.getChild(p);
            assertNotNull(at, "missing command node: /" + seen);
        }
        return at;
    }

    @Test
    void shortCategoryNamesAreNotTreeNodes() {
        // short names are aliases from the built-in short_names pack, not tree nodes
        for (String shortName : new String[]{"sel", "gen", "clip", "schem", "sys", "nav"}) {
            assertNull(bp.getChild(shortName), "/bp " + shortName + " must not be a command node");
        }
    }

    @Test
    void selectionToolsHaveDistinctGiveBindAndSettingsPaths() {
        assertNull(node("tool").getChild("selwand"));
        assertNull(node("selection").getChild("mode"));
        assertNotNull(node("tool", "give", "selection").getCommand());
        assertNotNull(node("tool", "bind", "selection").getCommand());
        assertNotNull(node("tool", "bind", "command", "command").getCommand());
        assertNotNull(node("selection", "wand", "mode").getCommand());
        assertNotNull(node("selection", "wand", "on").getCommand());
    }

    @Test
    void selectionInfoAndChunkCommandsAreRegistered() {
        assertNotNull(node("selection", "info").getCommand(), "/bp selection info must execute");
        assertNull(node("selection").getChild("size"), "duplicate selection size must be removed");
        assertNotNull(node("selection", "chunk").getCommand(), "/bp selection chunk must execute");
        assertNotNull(node("selection", "chunk", "opts").getCommand(), "/bp selection chunk tochunks=true must execute");
        assertNull(node("selection").getChild("chunkinfo"));
        assertNull(node("edit").getChild("air"));
        assertNotNull(node("edit", "light").getCommand());
        assertNotNull(node("edit", "light", "relight").getCommand());
        assertNotNull(node("edit", "light", "block", "level").getCommand());
        assertNotNull(node("edit", "light", "sky", "level").getCommand());
        assertNotNull(node("edit", "light", "clear").getCommand());
        assertNull(node("edit").getChild("relight"));
        assertNull(node("world").getChild("fixlighting"));
        assertNotNull(node("world", "relight").getCommand());
        assertNotNull(node("world", "chunk", "info").getCommand(), "/bp world chunk info must execute");
        assertNull(node("world").getChild("chunkinfo"));
        assertNotNull(node("selection", "chunks").getCommand(), "/bp selection chunks must execute");
        assertNull(node("selection").getChild("listchunks"));
    }

    @Test
    void countDistrCalcAndSearchAreRegistered() {
        assertNotNull(node("selection", "count", "pattern").getCommand(), "/bp selection count <pattern> must execute");
        assertNotNull(node("selection", "distribution").getCommand(), "/bp selection distribution must execute");
        assertNotNull(node("selection", "distribution", "opts").getCommand(), "/bp selection distribution states=true must execute");
        for (String check : new String[]{"walk", "water", "gravity"}) {
            assertNotNull(node("selection", "check", check).getCommand(), "/bp selection check " + check + " must execute");
        }
        assertNotNull(node("selection", "check").getCommand(), "/bp selection check must execute");
        assertNotNull(node("selection", "check", "water", "opts").getCommand(), "/bp selection check water level=64 must execute");
        assertNotNull(node("system", "calculate", "expression").getCommand(), "/bp system calculate <expression> must execute");
        assertNotNull(node("system", "searchitem", "query").getCommand(), "/bp system searchitem <query> must execute");
        assertNotNull(node("system", "searchitem", "query", "page").getCommand(), "/bp system searchitem <query> <page> must execute");
    }

    @Test
    void searchItemRanksExactMatchesFiltersByKindAndPaginates() {
        List<SearchEntry> catalog = List.of(
            new SearchEntry("minecraft:cobblestone", true, true),
            new SearchEntry("minecraft:stone", true, true),
            new SearchEntry("minecraft:stone_bricks", true, true),
            new SearchEntry("minecraft:stone_sword", false, true),
            new SearchEntry("minecraft:water", true, false)
        );

        List<SearchEntry> allStone = UtilSearchItemHandler.search(catalog, "stone");
        assertEquals(4, allStone.size());
        assertEquals("minecraft:stone", allStone.get(0).id(), "exact match ranks first");
        assertEquals("minecraft:stone_bricks", allStone.get(1).id(), "prefix match ranks before substring");

        List<SearchEntry> blocksOnly = UtilSearchItemHandler.search(catalog, "-b stone");
        assertEquals(3, blocksOnly.size());
        assertTrue(blocksOnly.stream().allMatch(SearchEntry::block));

        List<SearchEntry> itemsOnly = UtilSearchItemHandler.search(catalog, "-i water");
        assertTrue(itemsOnly.isEmpty());

        SearchPage page2 = UtilSearchItemHandler.paginate(allStone, "stone", 2, 2);
        assertEquals(2, page2.page());
        assertEquals(2, page2.totalPages());
        assertEquals(2, page2.entries().size());
        assertEquals("minecraft:stone_sword", page2.entries().get(0).id());
    }

    @Test
    void editRegionEnvironmentAndHistoryCommandsAreRegistered() {
        node("edit", "overlay");
        node("edit", "center");
        assertNotNull(node("edit", "snow").getCommand());
        assertNotNull(node("edit", "thaw").getCommand());
        assertNotNull(node("edit", "green").getCommand());
        assertNotNull(node("history", "clear").getCommand(), "/bp history clear must execute");
    }

    @Test
    void floodToolAndClipboardClearAreRegistered() {
        assertNotNull(node("tool", "bind", "flood", "pattern").getCommand(), "/bp tool bind flood <pattern> must execute");
        assertNotNull(node("tool", "bind", "flood", "pattern", "radius").getCommand(), "/bp tool bind flood <pattern> <radius> must execute");
        assertNotNull(node("clipboard", "clear").getCommand(), "/bp clipboard clear must execute");
    }

    @Test
    void floodToolBindsToRightClickWithPatternAndRange() {
        assertEquals(ClickType.RIGHT, ToolEventHandler.getDefaultClickType(ToolType.FLOOD));

        String player = "test-player-flood";
        String item = "minecraft:wooden_shovel";
        ToolEventHandler.bindTool(player, item, ToolType.FLOOD, ClickType.RIGHT, "stone 7");
        ToolEventHandler.ToolBinding binding = ToolEventHandler.getToolBinding(player, item);
        assertNotNull(binding);
        assertEquals(ToolType.FLOOD, binding.rightClick);
        assertEquals("stone 7", binding.rightArg);

        ToolEventHandler.unbindTool(player, item);
        assertNull(ToolEventHandler.getToolBinding(player, item));
    }
}
