package dev.buildpali.core.logic.command.worldedit.selection;

/**
 * Outline command - the selection's six faces (the same as faces).
 * Usage: /bp outline <block>
 *
 * <p>"edit outline" sent this word, and nothing answered it ("Unknown command").</p>
 */
public class OutlineSelectionCommand extends FacesSelectionCommand {

    @Override
    public String getId() {
        return "outline";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?outline\\s+(\\S+)$";
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp outline <block>\n" +
                "The selection's six faces (as faces does).\n" +
                "Example: /bp outline glass";
    }
}
