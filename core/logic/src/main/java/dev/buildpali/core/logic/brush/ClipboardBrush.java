package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;

/**
 * Clipboard brush - pastes the player's clipboard at the target location.
 */
public class ClipboardBrush extends AbstractBrush implements BrushTool {

    private final Object clipboardManager; // Generic reference to avoid circular dependency
    private final String playerId;

    public ClipboardBrush(Object clipboardManager, String playerId) {
        this.clipboardManager = clipboardManager;
        this.playerId = playerId;
    }

    @Override
    public String getBrushId() {
        return "clipboard";
    }

    @Override
    public String getDisplayName() {
        return "Clipboard Brush";
    }

    @Override
    public void apply(BrushContext context) {
        // The actual clipboard paste logic needs to be handled by the platform layer
        // since it needs access to the ClipboardManager and world
        context.sendKey("msg.brush.clipboard.applied", "pos", context.getTargetPos());
    }

    @Override
    public int getEstimatedBlockCount() {
        return 100; // Estimate, actual depends on clipboard size
    }

    @Override
    public Block getMaterial() {
        return null; // Clipboard brush doesn't use a single material
    }

    @Override
    public void setMaterial(Block block) {
        // Not applicable for clipboard brush
    }

    @Override
    public BrushTool copy() {
        ClipboardBrush copy = new ClipboardBrush(clipboardManager, playerId);
        copy.setSize(size);
        return copy;
    }

    public Object getClipboardManager() {
        return clipboardManager;
    }

    public String getPlayerId() {
        return playerId;
    }
}

