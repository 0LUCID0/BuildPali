package dev.buildpali.core.logic.clipboard;

import java.util.Objects;

/**
 * An entity held in a clipboard beside its blocks: where it stands, and its data as the platform keeps it.
 */
public final class ClipboardEntity {

    /** From the corner of the clipboard's cell 0, 0, 0, in blocks. */
    public final double x, y, z;
    /** The platform's own form of the entity's type and data; the logic never looks into it. */
    public final Object data;
    /** Read from a file or a share code, not from this world: a paste checks more of it. */
    public final boolean fromFile;

    public ClipboardEntity(double x, double y, double z, Object data) {
        this(x, y, z, data, false);
    }

    public ClipboardEntity(double x, double y, double z, Object data, boolean fromFile) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.data = Objects.requireNonNull(data, "data");
        this.fromFile = fromFile;
    }

    /** The same entity elsewhere, or with changed data. */
    public ClipboardEntity with(double nx, double ny, double nz, Object nowData) {
        return new ClipboardEntity(nx, ny, nz, nowData, fromFile);
    }
}
