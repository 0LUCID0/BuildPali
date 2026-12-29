package dev.buildpali.core.platform.fabric.v1_21_1.util;

import com.mojang.datafixers.DataFixer;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.datafixer.Schemas;
import net.minecraft.datafixer.TypeReferences;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtOps;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bridges legacy NBT (pre-1.13, 1.13-1.20.4) into modern 1.21.1 schemas
 * using Mojang's native DataFixerUpper (DFU).
 */
public final class LegacyNbtFixer {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-nbt");

    /** DataVersion for MC 1.12.2 (pre-flattening). */
    public static final int VERSION_1_12_2 = 1343;
    /** DataVersion for MC 1.19.4 (pre double-sided signs). */
    public static final int VERSION_1_19_4 = 3337;
    /** DataVersion for MC 1.20.4 (pre-component flattening). */
    public static final int VERSION_1_20_4 = 3837;

    private static final int CURRENT_DATA_VERSION = resolveCurrentDataVersion();

    private LegacyNbtFixer() {}

    private static int resolveCurrentDataVersion() {
        try {
            return SharedConstants.getGameVersion().getSaveVersion().getId();
        } catch (Throwable ignored) {
            return 3955; // Default for 1.21.1
        }
    }

    public static int getCurrentDataVersion() {
        return CURRENT_DATA_VERSION;
    }

    /**
     * Upgrades a block entity NBT compound to the current 1.21.1 schema.
     * Handles legacy item structures (Count/tag -> count/components),
     * legacy sign texts (Text1..4 -> front_text), banners, spawners, etc.
     *
     * @param nbt the raw NBT compound (may be legacy or modern)
     * @param defaultBlockId fallback block ID if nbt is missing "id"
     * @return updated NBT compound
     */
    public static NbtCompound fixBlockEntity(NbtCompound nbt, String defaultBlockId) {
        if (nbt == null || nbt.isEmpty()) return nbt;

        boolean hasId = nbt.contains("id", NbtElement.STRING_TYPE);
        int currentVersion = getCurrentDataVersion();
        int fromVersion = sourceVersion(nbt);
        if (hasId && fromVersion >= currentVersion) {
            return nbt;
        }

        NbtCompound working = nbt.copy();
        // Ensure "id" is present so DFU can resolve the correct schema
        if (!hasId) {
            String id = defaultBlockId;
            if (id != null && !id.isEmpty()) {
                int open = id.indexOf('[');
                if (open > 0) id = id.substring(0, open);
                int brace = id.indexOf('{');
                if (brace > 0) id = id.substring(0, brace);
                if (!id.contains(":")) id = "minecraft:" + id;
                working.putString("id", id);
            }
        }

        if (fromVersion >= currentVersion) {
            return working;
        }

        try {
            DataFixer fixer = Schemas.getFixer();
            Dynamic<NbtElement> dynamic = new Dynamic<>(NbtOps.INSTANCE, working);
            Dynamic<NbtElement> fixed = fixer.update(TypeReferences.BLOCK_ENTITY, dynamic, fromVersion, currentVersion);
            NbtElement value = fixed.getValue();
            if (value instanceof NbtCompound fixedComp) {
                return fixedComp;
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed to migrate legacy BlockEntity NBT with DFU", t);
        }

        return working;
    }

    /**
     * Upgrades an ItemStack NBT compound to the current 1.21.1 schema.
     */
    public static NbtCompound fixItemStack(NbtCompound nbt) {
        if (nbt == null || nbt.isEmpty()) return nbt;

        NbtCompound working = nbt.copy();
        int currentVersion = getCurrentDataVersion();
        int fromVersion = working.contains(SharedConstants.DATA_VERSION_KEY, NbtElement.NUMBER_TYPE)
                ? working.getInt(SharedConstants.DATA_VERSION_KEY)
                : VERSION_1_20_4;

        if (fromVersion >= currentVersion) {
            return working;
        }

        try {
            DataFixer fixer = Schemas.getFixer();
            Dynamic<NbtElement> dynamic = new Dynamic<>(NbtOps.INSTANCE, working);
            Dynamic<NbtElement> fixed = fixer.update(TypeReferences.ITEM_STACK, dynamic, fromVersion, currentVersion);
            NbtElement value = fixed.getValue();
            if (value instanceof NbtCompound fixedComp) {
                return fixedComp;
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed to migrate legacy ItemStack NBT with DFU", t);
        }

        return working;
    }

    /** An entity's data (riders included) from a file of {@code fileDataVersion} (none recorded: 1.20.4), as this game keeps it. */
    public static NbtCompound fixEntity(NbtCompound nbt, int fileDataVersion) {
        int from = fileDataVersion > 0 ? fileDataVersion : VERSION_1_20_4, now = getCurrentDataVersion();
        if (from >= now) return nbt;
        try {
            NbtElement fixed = Schemas.getFixer()
                .update(TypeReferences.ENTITY_TREE, new Dynamic<>(NbtOps.INSTANCE, (NbtElement) nbt), from, now).getValue();
            if (fixed instanceof NbtCompound c) return c;
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to migrate legacy entity NBT with DFU", e);
        }
        return nbt;
    }

    /** The data version the block-entity data was written by: its stamp, else read from its keys. */
    static int sourceVersion(NbtCompound nbt) {
        return nbt.contains(SharedConstants.DATA_VERSION_KEY, NbtElement.NUMBER_TYPE)
                ? nbt.getInt(SharedConstants.DATA_VERSION_KEY)
                : detectOldVersion(nbt);
    }

    /**
     * The originating DataVersion of unstamped data: old only when it carries keys an older version wrote.
     */
    private static int detectOldVersion(NbtCompound nbt) {
        // If it has Text1, Text2, Text3, Text4, it's 1.19.4 or older (before 1.20 double-sided signs)
        if (nbt.contains("Text1") || nbt.contains("Text2") || nbt.contains("Text3") || nbt.contains("Text4")) {
            return VERSION_1_19_4;
        }
        // If Items list contains elements with capitalized "Count" or "tag", it's 1.20.4 or older
        if (nbt.contains("Items", NbtElement.LIST_TYPE)) {
            var items = nbt.getList("Items", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < items.size(); i++) {
                NbtCompound item = items.getCompound(i);
                if (item.contains("Count") || item.contains("tag")) {
                    return VERSION_1_20_4;
                }
            }
        }
        // Unstamped data without old keys came from this game: the world, history, a clipboard or a typed pattern.
        // Files from older versions are stamped by their reader (see stampFileVersion).
        return getCurrentDataVersion();
    }

    /**
     * Stamps block-entity data read from a file with the file's data version, so the fixer upgrades it from there;
     * a file that records none counts as 1.20.4. Data already at the current version is left unstamped.
     */
    public static NbtCompound stampFileVersion(NbtCompound nbt, int fileDataVersion) {
        if (nbt == null || nbt.contains(SharedConstants.DATA_VERSION_KEY, NbtElement.NUMBER_TYPE)) return nbt;
        int version = fileDataVersion > 0 ? fileDataVersion : VERSION_1_20_4;
        if (version < getCurrentDataVersion()) nbt.putInt(SharedConstants.DATA_VERSION_KEY, version);
        return nbt;
    }
}
