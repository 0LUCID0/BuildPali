package dev.buildpali.core.logic.blockentity;

/**
 * Who writes block-entity data, which decides how much of it the policy lets through.
 */
public enum BlockEntityActor {
    /** A player with the privileged block-entity permission node: everything passes. */
    OPERATOR,
    /** A player without that node: the allow list and the value checks apply. */
    PLAYER,
    /** Edits an AI run makes for a player: the player rules, whatever the player's own permission. */
    AI,
    /** History putting back data the world held before (undo): read from the world, so it passes as it was. */
    RESTORE;

    /** True when this actor's data is written as given. */
    public boolean trusted() {
        return this == OPERATOR || this == RESTORE;
    }
}
