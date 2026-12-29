/**
 * Tracks changes for undo, redo and branching, and keeps them with the world over a restart.
 *
 * <p>Entry classes: HistoryServiceImpl (steps, undo, redo, limits) and SnapshotManager (named snapshots). A step read back
 * after a restart goes through CheckedSteps, never straight into the world.
 */
package dev.buildpali.core.logic.history;
