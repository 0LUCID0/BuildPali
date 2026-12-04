/**
 * Portable preset packs: one JSON bundle of patterns, masks, deform presets, poses, tool settings, aliases and macros.
 *
 * <p>Holds the pack model, its JSON codec (including legacy alias files) and the on-disk store with per-pack enable
 * state. It does not apply presets to the game or show them in the GUI; platform and GUI modules read packs from here.
 *
 * <p>Entry points: {@link PresetPackManager}, {@link PresetPack}, {@link PresetPackCodec}.
 */
package dev.buildpali.core.logic.preset;
