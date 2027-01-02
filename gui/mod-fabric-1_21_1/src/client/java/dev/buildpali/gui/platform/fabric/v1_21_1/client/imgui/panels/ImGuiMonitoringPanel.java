package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import imgui.ImGui;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the Right Dock Monitoring panel displaying server TPS and active edit job progress with pause/resume and cancel controls.
 */
final class ImGuiMonitoringPanel {

    void draw(Set<String> visibleControlIds, Predicate<String> invokeAction) {
        JobListStore.requestIfStale(500);
        ImGui.textUnformatted(tr("gui.panel.monitoring.stats", JobListStore.tps(), JobListStore.waiting()));
        List<JobListStore.Job> jobs = JobListStore.jobs();
        if (jobs.isEmpty()) {
            ImGuiWidgets.note(tr("gui.panel.monitoring.empty"));
            return;
        }
        for (var job : jobs) {
            String btnId = "jobs.item.toggle." + job.number();
            visibleControlIds.add(btnId);
            String cancelId = "jobs.item.cancel." + job.number();
            visibleControlIds.add(cancelId);
            float frac = Math.max(0f, Math.min(1f, job.percent() / 100.0f));
            ImGui.textUnformatted(ImGuiWidgets.wrapped(txt("#" + job.number() + " " + job.name()), ImGui.getContentRegionAvailX()));
            float rowX = ImGui.getCursorPosX(), rowY = ImGui.getCursorPosY();
            float rowW = Math.max(110f, ImGui.getContentRegionAvailX());
            ImGui.setCursorPosY(rowY + 6f);
            ImGui.progressBar(frac, rowW - 84f, 8f, "");
            ImGui.sameLine(0, 0f);
            // the numbers of all jobs end at one line, before the buttons
            String percent = job.percent() + "%";
            ImGui.setCursorPosX(rowX + rowW - 48f - ImGui.calcTextSize(percent).x);
            ImGui.setCursorPosY(rowY + 3f);
            ImGui.textUnformatted(txt(percent));
            ImGui.sameLine(0, 0f);
            ImGui.setCursorPosX(rowX + rowW - 44f);
            ImGui.setCursorPosY(rowY);
            if (iconTile("##" + btnId,
                GuiIconResources.icon16(job.paused() ? "play" : "pause"), 20f,
                tr(job.paused() ? "gui.panel.monitoring.resume" : "gui.panel.monitoring.pause"), null, !job.paused())) {
                invokeAction.test(btnId);
            }
            ImGui.sameLine(0, 0f);
            ImGui.setCursorPosX(rowX + rowW - 20f);
            ImGui.setCursorPosY(rowY);
            if (iconTile("##" + cancelId, GuiIconResources.icon16("close"), 20f, tr("gui.panel.monitoring.cancel"), null, false)) {
                invokeAction.test(cancelId);
            }
        }
    }
}
