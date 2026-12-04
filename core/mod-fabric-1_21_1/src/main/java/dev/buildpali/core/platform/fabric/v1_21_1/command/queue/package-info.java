/**
 * Per-player job controls (pause, resume, cancel, stop) and job progress reporting, split out of the player work queue.
 *
 * <p>Deciding which job runs when is not here: that is {@code PlayerWorkQueue} in the parent package, which owns
 * these two helpers.
 *
 * <p>Entry points: {@link PlayerJobControlManager}, {@link PlayerJobProgressTracker}.
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command.queue;
