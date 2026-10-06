package dev.buildpali.api.clipboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The blueprint file formats this game knows, by file extension. Core registers its own format (vanilla structure
 * {@code .nbt}, written by default) and the old {@code .bpschem} reader; the 3D I/O module adds WorldEdit's
 * {@code .schem}, MCEdit's {@code .schematic} and Litematica's {@code .litematic}. Without that module only core's
 * formats are offered.
 *
 * <p>A format registered again under the same extension replaces the earlier one.</p>
 */
public final class ClipboardFormats {

    private static final List<ClipboardIO> FORMATS = new CopyOnWriteArrayList<ClipboardIO>();

    private ClipboardFormats() {}

    public static synchronized void register(ClipboardIO io) {
        String ext = ext(io.getFileExtension());
        for (ClipboardIO old : FORMATS) {
            if (ext(old.getFileExtension()).equals(ext)) FORMATS.remove(old);
        }
        FORMATS.add(io);
    }

    /** The format for a file extension ("schem" or ".schem"), or null. */
    public static ClipboardIO byExtension(String extension) {
        if (extension == null) return null;
        String ext = ext(extension);
        for (ClipboardIO io : FORMATS) {
            if (ext(io.getFileExtension()).equals(ext)) return io;
        }
        return null;
    }

    /** The format for a file name by its extension, or null. */
    public static ClipboardIO forFile(String fileName) {
        if (fileName == null) return null;
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? null : byExtension(fileName.substring(dot + 1));
    }

    public static ClipboardIO byId(String formatId) {
        for (ClipboardIO io : FORMATS) {
            if (io.getFormatId().equalsIgnoreCase(formatId)) return io;
        }
        return null;
    }

    /** Every format, in the order registered. */
    public static List<ClipboardIO> all() {
        return Collections.unmodifiableList(new ArrayList<ClipboardIO>(FORMATS));
    }

    /** Extensions without the dot, in the order registered. */
    public static List<String> extensions() {
        List<String> out = new ArrayList<String>();
        for (ClipboardIO io : FORMATS) out.add(ext(io.getFileExtension()));
        return out;
    }

    private static String ext(String e) {
        String s = e == null ? "" : e.trim().toLowerCase(Locale.ROOT);
        return s.startsWith(".") ? s.substring(1) : s;
    }
}
