/**
 * Helpers the ImGui settings window uses that are not drawing: finding the settings category that matches a typed
 * keyword, and the screen-pixel eyedropper of the colour picker.
 * <p>The settings window itself is drawn by the ImGui panels ({@code client.imgui.panels}); the values it edits live in
 * {@code client.state} and are saved by {@code client.config}.
 * <p>Entry points: {@link SettingsCategorySearchEngine}, {@link ScreenColorPick}.
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;
