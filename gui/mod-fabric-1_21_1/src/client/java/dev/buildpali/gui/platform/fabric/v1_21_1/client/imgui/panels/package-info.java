/**
 * The editor's Dear ImGui panels: toolset launcher, tool options, right dock, overlay windows and their shared widgets.
 * <p>Drawing and input only; editor state lives in the state packages, and actions reach the server through
 * {@link dev.buildpali.gui.integration.GuiEditorPackets}.
 * <p>Entry points: {@link ImGuiToolsetLauncher}, {@link ImGuiRightPanels}, {@link ImGuiOverlayPanels}.
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;
