package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import dev.buildpali.core.logic.texture.SideKinds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorUpload;
import net.minecraft.block.Block;
import net.minecraft.block.BulbBlock;
import net.minecraft.block.CartographyTableBlock;
import net.minecraft.block.CrafterBlock;
import net.minecraft.block.CraftingTableBlock;
import net.minecraft.block.DispenserBlock;
import net.minecraft.block.FletchingTableBlock;
import net.minecraft.block.LoomBlock;
import net.minecraft.block.NoteBlock;
import net.minecraft.block.ObserverBlock;
import net.minecraft.block.PistonBlock;
import net.minecraft.block.RedstoneBlock;
import net.minecraft.block.RedstoneLampBlock;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.block.SmithingTableBlock;
import net.minecraft.block.TargetBlock;
import net.minecraft.block.TntBlock;
import net.minecraft.registry.Registries;

import java.util.EnumSet;

/**
 * Pure block-filtering logic shared across gradient ladders, gradient tools, and palette replace suggestions.
 */
public final class BlockCandidateFilter {

    public enum Flag {
        FUNCTIONAL("functional"),
        FRONT("front"),
        ORE("ore"),
        LIGHT("light"),
        TURNED("turned");

        public final String key;

        Flag(String key) {
            this.key = key;
        }
    }

    /** Flags currently excluded from block suggestions. */
    public static final EnumSet<Flag> EXCLUDED = EnumSet.of(Flag.FUNCTIONAL, Flag.FRONT, Flag.ORE);

    private BlockCandidateFilter() {}

    /** Whether {@code b} is excluded under {@code flags}. */
    public static boolean excluded(Block b, EnumSet<Flag> flags) {
        if (b == null) return true;
        if (flags.contains(Flag.FUNCTIONAL) && isFunctional(b)) return true;
        if (flags.contains(Flag.ORE) && isOre(b)) return true;
        if (flags.contains(Flag.LIGHT) && b.getDefaultState().getLuminance() > 0) return true;
        if (flags.contains(Flag.FRONT) || flags.contains(Flag.TURNED)) {
            SideKinds.Kind kind = SideKinds.classify(BlockColorUpload.sides(b.getDefaultState())).kind;
            if (flags.contains(Flag.FRONT) && (kind == SideKinds.Kind.FRONT || kind == SideKinds.Kind.MIXED)) return true;
            if (flags.contains(Flag.TURNED) && kind == SideKinds.Kind.TURNED) return true;
        }
        return false;
    }

    /** Whether {@code b} is a redstone device or workstation. */
    public static boolean isFunctional(Block b) {
        return isListedDevice(b) || byBehaviour(b);
    }

    /** Whether {@code b} emits redstone power or comparator output in its default state. */
    public static boolean byBehaviour(Block b) {
        try {
            var st = b.getDefaultState();
            return st.emitsRedstonePower() || st.hasComparatorOutput();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Vanilla functional blocks checked by class. */
    public static boolean isListedDevice(Block b) {
        return b instanceof NoteBlock || b instanceof ObserverBlock || b instanceof DispenserBlock || b instanceof PistonBlock
            || b instanceof BulbBlock || b instanceof CraftingTableBlock || b instanceof FletchingTableBlock
            || b instanceof SmithingTableBlock || b instanceof CartographyTableBlock || b instanceof LoomBlock
            || b instanceof TntBlock || b instanceof TargetBlock || b instanceof RespawnAnchorBlock
            || b instanceof RedstoneLampBlock || b instanceof RedstoneBlock || b instanceof CrafterBlock;
    }

    private static boolean isOre(Block b) {
        String path = Registries.BLOCK.getId(b).getPath();
        return path.endsWith("_ore") || path.equals("ancient_debris");
    }
}
