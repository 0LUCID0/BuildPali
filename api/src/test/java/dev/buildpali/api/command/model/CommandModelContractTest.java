package dev.buildpali.api.command.model;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.command.syntax.ArgType;
import dev.buildpali.api.spi.ClipboardAccess;
import dev.buildpali.api.spi.SelectionAccess;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Contract tests for :api command specification models and SPI default methods.
 */
public class CommandModelContractTest {

    @Test
    public void commandSpecMetaAndArgumentSpecContracts() {
        CommandMeta meta1 = new CommandMeta(
                "set",
                Arrays.asList("fill", "s"),
                "Fill selection with block",
                "buildpali.edit",
                "//set <pattern>");
        CommandMeta meta2 = new CommandMeta(
                "set",
                Arrays.asList("fill", "s"),
                "Fill selection with block",
                "buildpali.edit",
                "//set <pattern>");

        assertEquals("set", meta1.getName());
        assertEquals("set", meta1.name());
        assertEquals("buildpali.edit", meta1.permission());
        assertEquals("//set <pattern>", meta1.usage());
        assertEquals(meta1, meta2);
        assertEquals(meta1.hashCode(), meta2.hashCode());

        ArgumentSpec arg1 = new ArgumentSpec("pattern", ArgType.PATTERN, true, "stone");
        ArgumentSpec arg2 = new ArgumentSpec("pattern", ArgType.PATTERN, true, "stone");
        assertEquals("pattern", arg1.getName());
        assertEquals(ArgType.PATTERN, arg1.getType());
        assertTrue(arg1.isRequired());
        assertEquals("stone", arg1.getDefaultValue());
        assertEquals(arg1, arg2);
        assertEquals(arg1.hashCode(), arg2.hashCode());

        CommandSpec spec1 = new CommandSpec(meta1, Collections.singletonList(arg1), Collections.emptyList());
        CommandSpec spec2 = new CommandSpec(meta2, Collections.singletonList(arg2), Collections.emptyList());
        assertEquals(spec1, spec2);
        assertEquals(spec1.hashCode(), spec2.hashCode());
    }

    @Test
    public void selectionAccessVolumeAndClipboardIsEmptyDefaults() {
        SelectionAccess incomplete = new SelectionAccess() {
            @Override public BlockPos3i getPos1() { return BlockPos3i.of(0, 0, 0); }
            @Override public BlockPos3i getPos2() { return null; }
            @Override public void setPos1(BlockPos3i pos) {}
            @Override public void setPos2(BlockPos3i pos) {}
            @Override public boolean isComplete() { return false; }
            @Override public BlockPos3i getMin() { return null; }
            @Override public BlockPos3i getMax() { return null; }
            @Override public void clear() {}
        };
        assertEquals(0L, incomplete.getVolume());

        SelectionAccess complete = new SelectionAccess() {
            private final BlockPos3i min = BlockPos3i.of(0, 64, 0);
            private final BlockPos3i max = BlockPos3i.of(2, 65, 3);
            @Override public BlockPos3i getPos1() { return min; }
            @Override public BlockPos3i getPos2() { return max; }
            @Override public void setPos1(BlockPos3i pos) {}
            @Override public void setPos2(BlockPos3i pos) {}
            @Override public boolean isComplete() { return true; }
            @Override public BlockPos3i getMin() { return min; }
            @Override public BlockPos3i getMax() { return max; }
            @Override public void clear() {}
        };
        assertEquals(24L, complete.getVolume());

        ClipboardAccess emptyClipboard = new ClipboardAccess() {
            @Override public Map<BlockPos3i, String> getData() { return Collections.emptyMap(); }
            @Override public BlockPos3i getOrigin() { return BlockPos3i.ORIGIN; }
            @Override public int setData(Map<BlockPos3i, String> data, BlockPos3i origin) { return 0; }
            @Override public int getSize() { return 0; }
            @Override public void rotate(int angleDegrees) {}
            @Override public void flip(String axis) {}
            @Override public void clear() {}
            @Override public Clipboard toClipboard() { return null; }
            @Override public void fromClipboard(Clipboard clipboard) {}
        };
        assertTrue(emptyClipboard.isEmpty());
    }
}
