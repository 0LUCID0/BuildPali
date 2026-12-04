/**
 * Reads existing terrain and describes it in generator terms, so brushes and generators can reproduce its look.
 *
 * Analysis only: it never edits blocks. Works on plain block positions, no Minecraft classes.
 * Entry point: {@link dev.buildpali.terrain.logic.analysis.InverseNoiseEstimator}.
 */
package dev.buildpali.terrain.logic.analysis;
