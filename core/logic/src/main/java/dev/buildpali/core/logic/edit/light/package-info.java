/**
 * Light placement: choosing where light sources go so a target minimum block light is met with as few as possible.
 *
 * <p>Works on a {@link dev.buildpali.core.logic.edit.light.LightGrid} the platform fills from the world, so it runs
 * without Minecraft. Entry: {@link dev.buildpali.core.logic.edit.light.LightCover#solve}; the platform places the
 * result through a normal edit session and checks the game's own light afterwards.</p>
 */
package dev.buildpali.core.logic.edit.light;
