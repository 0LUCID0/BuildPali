/**
 * Surface painting: recolours a surface's ground by its shape through opt-in presets, deterministic and physical
 * (SURFACE_PAINT_DESIGN). It reads the distance field the smoothing tools use and never changes which cells are filled.
 * Entry: {@link dev.buildpali.core.logic.edit.paint.SurfacePaint}, styled by
 * {@link dev.buildpali.core.logic.edit.paint.PaintPreset}; reached through the {@code surfacepaint()} pattern.
 */
package dev.buildpali.core.logic.edit.paint;
