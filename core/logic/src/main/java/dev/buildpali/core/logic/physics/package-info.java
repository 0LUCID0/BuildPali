/**
 * Optional checks of how a build behaves in the game: can players walk on it, does it hold water, will its
 * gravity blocks fall.
 *
 * <p>The checks read a PhysicsGrid of per-block facts that the platform fills from block states, so they stay pure
 * and testable on fixed shapes. Entry classes: WalkCheck, WaterCheck, GravityCheck. They only report; nothing here
 * changes blocks.
 */
package dev.buildpali.core.logic.physics;
