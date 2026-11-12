package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import dev.buildpali.core.logic.texture.SideKinds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorUpload;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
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
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.EnumSet;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.iconRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareToggleBtn;

/**
 * Which blocks the block-picking tools leave out of their candidates (the gradient ladder, the gradient tool, the
 * palette replace's suggestions), as flags the player turns on and off; one set shared by all of them.
 */
public final class CandidateFilter {

    public enum Flag {
        /** Blocks that do something: redstone parts, workstations, TNT... (they read as a device, not a surface). */
        FUNCTIONAL("functional"),
        /** A front apart from the other sides, or mixed sides ({@link SideKinds}): a furnace, a crafting table. */
        FRONT("front"),
        /** Ores. */
        ORE("ore"),
        /** Blocks that give light. */
        LIGHT("light"),
        /** One picture turned from side to side (glazed terracotta): its edges depend on which way it faces. */
        TURNED("turned");

        public final String key;

        Flag(String key) {
            this.key = key;
        }
    }

    /** The flags on: what is left out. */
    public static final EnumSet<Flag> EXCLUDED = EnumSet.of(Flag.FUNCTIONAL, Flag.FRONT, Flag.ORE);

    private CandidateFilter() {}

    /** Whether {@code b} is left out under {@code flags}. */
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

    /**
     * Redstone parts, workstations and the other blocks that do something when used or powered: the vanilla ones by
     * class, and any block (another mod's too) that gives a redstone signal or a comparator reading.
     */
    public static boolean isFunctional(Block b) {
        return isListedDevice(b) || byBehaviour(b);
    }

    /** Whether the block gives a redstone signal or a comparator reading (in its default state). */
    public static boolean byBehaviour(Block b) {
        try {
            var st = b.getDefaultState();
            return st.emitsRedstonePower() || st.hasComparatorOutput();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** The vanilla devices by class. */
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

    /** The flags as a row of toggles, under a label; {@code onChange} after each toggle. */
    public static FlowLayout chips(Runnable onChange) {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.child(infoLabel(Text.translatable("gui.candidate.exclude").getString()));
        FlowLayout row = iconRow(3);
        row.padding(Insets.of(1, 1, 0, 0));
        for (Flag f : Flag.values()) {
            row.child(w(squareToggleBtn(iconForFlag(f), 20, "candidate.filter." + f.key,
                Text.translatable("gui.candidate." + f.key), () -> EXCLUDED.contains(f), b -> {
                    if (!EXCLUDED.remove(f)) EXCLUDED.add(f);
                    if (onChange != null) onChange.run();
                })));
        }
        col.child(row);
        return col;
    }

    private static Identifier iconForFlag(Flag f) {
        return switch (f) {
            case FUNCTIONAL -> GuiIconResources.COMMAND;
            case FRONT -> GuiIconResources.FACING_DIR;
            case ORE -> GuiIconResources.ORE;
            case LIGHT -> GuiIconResources.LIGHT_BULB;
            case TURNED -> GuiIconResources.ROTATE;
        };
    }
}
