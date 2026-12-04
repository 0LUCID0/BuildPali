/**
 * Schematic file formats read and written with Minecraft's own NBT classes, registered as clipboard formats at mod start.
 *
 * Each format turns a file into clipboard data and back; choosing a format and touching the world happen elsewhere.
 * Entry points: {@link dev.buildpali.io.platform.fabric.v1_21_1.format.SpongeSchemIO} (.schem),
 * {@link dev.buildpali.io.platform.fabric.v1_21_1.format.LitematicIO} (.litematic),
 * {@link dev.buildpali.io.platform.fabric.v1_21_1.format.LegacySchematicIO} (.schematic).
 */
package dev.buildpali.io.platform.fabric.v1_21_1.format;
