/**
 * Terrain operations written once over an area (which columns, how strongly): a brush passes its circle, an edit
 * command passes the selection (COMMAND_STRUCTURE_DESIGN 2.9), so the brush and the command cannot drift apart.
 * Entry: {@link dev.buildpali.core.logic.edit.terrain.TerrainArea}; operations such as
 * {@link dev.buildpali.core.logic.edit.terrain.TerrainRaise}.
 */
package dev.buildpali.core.logic.edit.terrain;
