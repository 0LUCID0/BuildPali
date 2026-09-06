/**
 * Validation and autocomplete support for the BuildPali command UI.
 *
 * <p>This package provides:
 * <ul>
 *   <li>Input validators for block IDs, biome IDs, and form-level checks.</li>
 *   <li>Autocomplete providers for commonly used block and biome inputs.</li>
 *   <li>UI-friendly validation feedback for command form text fields.</li>
 * </ul>
 *
 * <p>The package is integrated by `BuildPaliCommandPaletteModal` to provide
 * real-time feedback and normalization of shorthand inputs such as
 * {@code plains -> minecraft:plains}.
 *
 * @see dev.buildpali.gui.platform.fabric.v1_21_1.client.validation.BiomeValidator
 * @see dev.buildpali.gui.platform.fabric.v1_21_1.client.validation.BlockValidator
 * @see dev.buildpali.gui.platform.fabric.v1_21_1.client.validation.FormInputValidator
 * @see dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BiomeAutocomplete
 * @see dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BlockAutocomplete
 * @see dev.buildpali.gui.platform.fabric.v1_21_1.client.component.ValidatedTextBoxComponent
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.validation;

