package dev.buildpali.core.platform.fabric.v1_21_1.io;

import it.unimi.dsi.fastutil.shorts.AbstractShortSet;
import it.unimi.dsi.fastutil.shorts.ShortIterator;

import java.util.NoSuchElementException;

/**
 * Allocation-free singleton {@code ShortSet} representing all 4,096 packed local positions {@code 0..4095} of one
 * 16x16x16 chunk section for {@code ChunkDeltaUpdateS2CPacket}.
 */
final class FullSectionShortSet extends AbstractShortSet {

    static final int SIZE = 4096;
    static final FullSectionShortSet INSTANCE = new FullSectionShortSet();

    private FullSectionShortSet() {}

    @Override
    public int size() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        return false;
    }

    @Override
    public boolean contains(short k) {
        return k >= 0 && k < SIZE;
    }

    @Override
    public boolean add(short k) {
        if (k >= 0 && k < SIZE) {
            // Subsequent single-block edits in the same section during this tick are already covered.
            return false;
        }
        throw new IllegalArgumentException("Local section position out of range [0..4095]: " + k);
    }

    @Override
    public ShortIterator iterator() {
        return new ShortIterator() {
            private int next;

            @Override
            public boolean hasNext() {
                return next < SIZE;
            }

            @Override
            public short nextShort() {
                if (next >= SIZE) {
                    throw new NoSuchElementException();
                }
                return (short) next++;
            }
        };
    }
}
