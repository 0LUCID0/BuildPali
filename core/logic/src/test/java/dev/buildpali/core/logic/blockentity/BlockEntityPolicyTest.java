package dev.buildpali.core.logic.blockentity;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins the block-entity policy: the type and key allow list, the value checks inside allowed keys, and the actors.
 */
class BlockEntityPolicyTest {

    private static final String RUN = "{\"text\":\"hi\",\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/op me\"}}";
    private static final String SUGGEST = "{\"text\":\"hi\",\"clickEvent\":{\"action\":\"suggest_command\",\"value\":\"/help\"}}";

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    private static Map<String, Object> sign(String line) {
        return map("id", "minecraft:sign", "front_text", map("messages", Arrays.asList(line, "\"\"", "\"\"", "\"\"")),
            "is_waxed", (byte) 0);
    }

    @SuppressWarnings("unchecked")
    private static String firstLine(Map<String, Object> sign) {
        return ((List<Object>) ((Map<String, Object>) sign.get("front_text")).get("messages")).get(0).toString();
    }

    @Test
    void signRunCommandIsTakenOutForPlayerAndAiButKeepsTheText() {
        for (BlockEntityActor actor : Arrays.asList(BlockEntityActor.PLAYER, BlockEntityActor.AI)) {
            BlockEntityPolicy.Result r = BlockEntityPolicy.filter("minecraft:sign", sign(RUN), actor);
            assertTrue(r.changed(), actor + " must be blocked");
            assertFalse(firstLine(r.data()).contains("clickEvent"), actor + ": " + firstLine(r.data()));
            assertTrue(firstLine(r.data()).contains("\"hi\""), "the text stays");
            assertTrue(r.blocked().get(0).contains("run_command"), r.blocked().toString());
        }
    }

    @Test
    void operatorAndRestoreWriteAsGiven() {
        for (BlockEntityActor actor : Arrays.asList(BlockEntityActor.OPERATOR, BlockEntityActor.RESTORE)) {
            Map<String, Object> data = map("id", "minecraft:command_block", "Command", "say hi", "auto", (byte) 1);
            BlockEntityPolicy.Result r = BlockEntityPolicy.filter("minecraft:command_block", data, actor);
            assertFalse(r.changed());
            assertEquals("say hi", r.data().get("Command"));
            assertEquals(RUN, firstLine(BlockEntityPolicy.filter("sign", sign(RUN), actor).data()));
        }
    }

    @Test
    void aFilesEntitiesComeWithoutWhatMakesThemDangerous() {
        Map<String, Object> creeper = map("id", "minecraft:creeper", "NoAI", (byte) 1, "ExplosionRadius", (byte) 127, "ignited", (byte) 1);
        Map<String, Object> kept = BlockEntityPolicy.filterEntity(creeper, BlockEntityActor.PLAYER, true).data();
        assertEquals(map("id", "minecraft:creeper", "NoAI", (byte) 1), kept);
        assertSame(creeper, BlockEntityPolicy.filterEntity(creeper, BlockEntityActor.PLAYER, false).data(), "copied in this world: as it was");
        assertSame(creeper, BlockEntityPolicy.filterEntity(creeper, BlockEntityActor.OPERATOR, true).data());
        for (String type : new String[]{"tnt", "end_crystal", "ender_dragon", "falling_block", "spawner_minecart", "some_mod:thing"}) {
            assertNull(BlockEntityPolicy.filterEntity(map("id", type), BlockEntityActor.PLAYER, true).data(), type);
        }
    }

    @Test
    void aCommandMinecartNeedsTheNodeWhereverItComesFrom() {
        Map<String, Object> cart = map("id", "minecraft:command_block_minecart", "Command", "op me");
        for (boolean fromFile : new boolean[]{true, false}) {
            assertNull(BlockEntityPolicy.filterEntity(cart, BlockEntityActor.PLAYER, fromFile).data());
            assertNull(BlockEntityPolicy.filterEntity(cart, BlockEntityActor.AI, fromFile).data());
            Map<String, Object> ridden = map("id", "minecraft:minecart", "Passengers", Arrays.asList(cart, map("id", "minecraft:pig")));
            assertEquals(map("id", "minecraft:minecart", "Passengers", Arrays.asList(map("id", "minecraft:pig"))),
                BlockEntityPolicy.filterEntity(ridden, BlockEntityActor.PLAYER, fromFile).data());
        }
        assertSame(cart, BlockEntityPolicy.filterEntity(cart, BlockEntityActor.OPERATOR, true).data());
    }

    @Test
    void suggestCommandIsNotBlocked() {
        BlockEntityPolicy.Result r = BlockEntityPolicy.filter("sign", sign(SUGGEST), BlockEntityActor.PLAYER);
        assertFalse(r.changed(), r.blocked().toString());
        assertEquals(SUGGEST, firstLine(r.data()));
    }

    @Test
    void nestedAndCompoundTextComponentsAreChecked() {
        String nested = "{\"text\":\"\",\"extra\":[{\"text\":\"x\",\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/kill @a\"}}]}";
        assertTrue(BlockEntityPolicy.filter("sign", sign(nested), BlockEntityActor.PLAYER).changed());
        // 1.21.5+ stores text as compounds: the same click in a compound
        Map<String, Object> compoundText = map("text", "x", "click_event", map("action", "run_command", "command", "/op me"));
        Map<String, Object> data = map("front_text", map("messages", Arrays.asList(compoundText)));
        assertTrue(BlockEntityPolicy.filter("sign", data, BlockEntityActor.PLAYER).changed());
    }

    @Test
    void commandBlockCommandNeedsThePermission() {
        Map<String, Object> data = map("id", "minecraft:command_block", "Command", "op me", "auto", (byte) 1);
        BlockEntityPolicy.Result r = BlockEntityPolicy.filter("command_block", data, BlockEntityActor.PLAYER);
        assertFalse(r.data().containsKey("Command"));
        assertEquals((byte) 1, r.data().get("auto"), "harmless command block keys stay");
        assertTrue(r.blocked().get(0).contains(BlockEntityPolicy.PRIVILEGED_NODE));
    }

    @Test
    void keysOffTheListAndUnknownTypesAreDropped() {
        Map<String, Object> chest = map("id", "minecraft:chest", "Items", Arrays.asList(), "SomethingElse", 1);
        BlockEntityPolicy.Result r = BlockEntityPolicy.filter("chest", chest, BlockEntityActor.PLAYER);
        assertTrue(r.data().containsKey("Items"));
        assertFalse(r.data().containsKey("SomethingElse"));
        BlockEntityPolicy.Result modded = BlockEntityPolicy.filter("othermod:machine", map("id", "othermod:machine",
            "Energy", 5), BlockEntityActor.PLAYER);
        assertEquals(map("id", "othermod:machine"), modded.data());
        assertTrue(BlockEntityPolicy.filter("structure_block", map("mode", "LOAD", "name", "x"),
            BlockEntityActor.PLAYER).data().isEmpty());
    }

    @Test
    void containerItemsAreCheckedInsideAllowedKeys() {
        Map<String, Object> book = map("Slot", (byte) 0, "id", "minecraft:written_book", "count", 1,
            "components", map("minecraft:written_book_content", map("title", map("raw", "t"),
                "pages", Arrays.asList(map("raw", RUN)))));
        Map<String, Object> egg = map("Slot", (byte) 1, "id", "minecraft:zombie_spawn_egg", "count", 1,
            "components", map("minecraft:entity_data", map("id", "minecraft:command_block_minecart", "Command", "op me")));
        Map<String, Object> cb = map("Slot", (byte) 2, "id", "minecraft:command_block", "count", 1);
        Map<String, Object> stone = map("Slot", (byte) 3, "id", "minecraft:stone", "count", 64);
        Map<String, Object> chest = map("id", "minecraft:chest", "Items", Arrays.asList(book, egg, cb, stone));

        BlockEntityPolicy.Result r = BlockEntityPolicy.filter("chest", chest, BlockEntityActor.AI);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) r.data().get("Items");
        assertEquals(3, items.size(), "the command block item is taken out: " + r.blocked());
        assertFalse(items.get(0).toString().contains("clickEvent"), "the book page click is taken out");
        assertFalse(items.get(1).toString().contains("entity_data"), "the egg's entity data is taken out");
        assertEquals(stone, items.get(2));
        assertEquals(3, r.blocked().size(), r.blocked().toString());
    }

    @Test
    void spawnerEntitiesAreAllowedTypesWithNoExtraData() {
        Map<String, Object> ok = map("SpawnData", map("entity", map("id", "minecraft:zombie")), "Delay", (short) 20);
        assertFalse(BlockEntityPolicy.filter("mob_spawner", ok, BlockEntityActor.PLAYER).changed());

        Map<String, Object> bad = map("SpawnData", map("entity", map("id", "minecraft:command_block_minecart",
            "Command", "op me")), "SpawnPotentials", Arrays.asList(map("weight", 1, "data",
            map("entity", map("id", "minecraft:zombie", "Passengers", Arrays.asList(map("id", "minecraft:tnt")))))));
        BlockEntityPolicy.Result r = BlockEntityPolicy.filter("mob_spawner", bad, BlockEntityActor.PLAYER);
        assertFalse(r.data().get("SpawnData").toString().contains("command_block_minecart"));
        assertFalse(r.data().get("SpawnPotentials").toString().contains("Passengers"));
        assertTrue(r.data().get("SpawnPotentials").toString().contains("minecraft:zombie"), "the allowed type stays");
        assertEquals(2, r.blocked().size(), r.blocked().toString());
        assertFalse(BlockEntityPolicy.filter("mob_spawner", bad, BlockEntityActor.OPERATOR).changed());
    }

    @Test
    void writeScopeTurnsAPlayerIntoTheAiAndAnUndoIntoARestore() {
        String p = "player-1";
        assertEquals(BlockEntityActor.OPERATOR, BlockEntityWriteScope.actorFor(p, BlockEntityActor.OPERATOR));
        BlockEntityWriteScope.enterAi(p);
        try {
            assertEquals(BlockEntityActor.AI, BlockEntityWriteScope.actorFor(p, BlockEntityActor.OPERATOR),
                "an operator's AI run is the AI, not the operator");
            assertEquals(BlockEntityActor.PLAYER, BlockEntityWriteScope.actorFor("other", BlockEntityActor.PLAYER));
            assertEquals(BlockEntityActor.RESTORE, BlockEntityWriteScope.restoring(
                () -> BlockEntityWriteScope.actorFor(p, BlockEntityActor.OPERATOR)));
        } finally {
            BlockEntityWriteScope.exitAi(p);
        }
        assertFalse(BlockEntityWriteScope.aiRunning(p));
    }
}
