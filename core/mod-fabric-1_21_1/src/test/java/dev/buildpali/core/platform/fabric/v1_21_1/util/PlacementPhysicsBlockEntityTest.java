package dev.buildpali.core.platform.fabric.v1_21_1.util;

import net.minecraft.inventory.LootableInventory;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Clearable;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that clearing a container removes its loot table before its items, and that non-containers and null are ignored.
 */
class PlacementPhysicsBlockEntityTest {

    @Test
    void clearContainerDataClearsLootTableBeforeClearingInventory() {
        RegistryKey<LootTable> initialLoot = RegistryKey.of(
                RegistryKey.ofRegistry(Identifier.ofVanilla("loot_table")),
                Identifier.ofVanilla("chests/simple_dungeon")
        );
        AtomicReference<Object> lootTable = new AtomicReference<>(initialLoot);
        AtomicLong seed = new AtomicLong(42L);
        List<String> calls = new ArrayList<>();

        LootableInventory lootable = (LootableInventory) Proxy.newProxyInstance(
                LootableInventory.class.getClassLoader(),
                new Class<?>[]{LootableInventory.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "setLootTable" -> {
                        lootTable.set(args[0]);
                        calls.add("setLootTable:" + args[0]);
                        yield null;
                    }
                    case "getLootTable" -> lootTable.get();
                    case "setLootTableSeed" -> {
                        seed.set((Long) args[0]);
                        calls.add("setLootTableSeed:" + args[0]);
                        yield null;
                    }
                    case "getLootTableSeed" -> seed.get();
                    case "clear" -> {
                        calls.add("clear");
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        PlacementPhysics.clearContainerData(lootable);

        assertNull(lootable.getLootTable());
        assertEquals(0L, lootable.getLootTableSeed());
        assertEquals(List.of("setLootTable:null", "setLootTableSeed:0", "clear"), calls);
    }

    @Test
    void clearContainerDataClearsPlainClearable() {
        AtomicBoolean cleared = new AtomicBoolean(false);
        Clearable clearable = () -> cleared.set(true);

        PlacementPhysics.clearContainerData(clearable);

        assertTrue(cleared.get());
    }

    @Test
    void clearContainerDataIgnoresNonClearableAndNull() {
        assertDoesNotThrow(() -> PlacementPhysics.clearContainerData(new Object()));
        assertDoesNotThrow(() -> PlacementPhysics.clearContainerData(null));
        assertDoesNotThrow(() -> PlacementPhysics.clearBlockEntity(null));
        assertDoesNotThrow(() -> PlacementPhysics.clearBlockEntityForReplace(null, BlockPos.ORIGIN, null));
    }
}
