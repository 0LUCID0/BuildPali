package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette;

import net.minecraft.util.Identifier;

/**
 * One thing the command palette can find: an operation on the selection (opens its small window), selection work, a
 * tool (switches it on), a panel (opens it) or a /bp command (goes into the input, for its arguments).
 *
 * @param id          what the recent list remembers it by
 * @param label       its name as shown
 * @param alias       more words it is found by (its English id), lower case
 * @param description one line beside it
 * @param icon        its icon (16px), or null
 * @param command     for a command: the text it puts in the input ("/bp edit replace "); else null
 * @param run         what choosing it does (null for a command: it goes into the input)
 */
public record PaletteEntry(Kind kind, String id, String label, String alias, String description, Identifier icon,
                           String command, Runnable run) {

    /** The kinds, in the order the list shows them. */
    public enum Kind {
        OPERATION("gui.palette.kind.operation"),
        SELECTION("gui.palette.kind.selection"),
        TOOL("gui.palette.kind.tool"),
        PANEL("gui.palette.kind.panel"),
        COMMAND("gui.palette.kind.command");

        public final String labelKey;

        Kind(String labelKey) {
            this.labelKey = labelKey;
        }
    }
}
