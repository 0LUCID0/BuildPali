package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color.BuildPaliMultiGradientModal;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.container.FlowLayout;

/**
 * Manages lifecycle and overlays for creative studio modals:
 * Action Studio, Multi-Gradient Mixer, Mesh Deform, Scatter Studio, and Entity Pose.
 */
public class CreativeStudioModalCoordinator {

    // ── ActionStudioModal ──
    private BuildPaliActionStudioModal actionStudioModal;
    private FlowLayout actionStudioOverlay;

    public void openActionStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeActionStudioModal();

        actionStudioModal = new BuildPaliActionStudioModal(mainScreen, this::closeActionStudioModal);
        actionStudioOverlay = actionStudioModal.buildModal();
        rootComponent.child(actionStudioOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeActionStudioModal() {
        actionStudioModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(actionStudioOverlay);
        actionStudioOverlay = null;
    }

    public boolean isActionStudioModalOpen() {
        return actionStudioModal != null;
    }

    public FlowLayout getActionStudioOverlay() {
        return actionStudioOverlay;
    }

    // ── MultiGradientModal ──
    private BuildPaliMultiGradientModal multiGradientModal;
    private FlowLayout multiGradientOverlay;

    public void openMultiGradientModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeMultiGradientModal();

        multiGradientModal = new BuildPaliMultiGradientModal(mainScreen, this::closeMultiGradientModal);
        multiGradientOverlay = multiGradientModal.buildModal();
        rootComponent.child(multiGradientOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeMultiGradientModal() {
        multiGradientModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(multiGradientOverlay);
        multiGradientOverlay = null;
    }

    public boolean isMultiGradientModalOpen() {
        return multiGradientModal != null;
    }

    public FlowLayout getMultiGradientOverlay() {
        return multiGradientOverlay;
    }

    // ── DeformStudioModal ──
    private BuildPaliDeformStudioModal deformStudioModal;
    private FlowLayout deformStudioOverlay;

    public void openDeformStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeDeformStudioModal();

        deformStudioModal = new BuildPaliDeformStudioModal(mainScreen, this::closeDeformStudioModal);
        deformStudioOverlay = deformStudioModal.buildModal();
        rootComponent.child(deformStudioOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeDeformStudioModal() {
        deformStudioModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(deformStudioOverlay);
        deformStudioOverlay = null;
    }

    public boolean isDeformStudioModalOpen() {
        return deformStudioModal != null;
    }

    public FlowLayout getDeformStudioOverlay() {
        return deformStudioOverlay;
    }

    // ── EntityPoseModal ──
    private BuildPaliEntityPoseModal entityPoseModal;
    private FlowLayout entityPoseOverlay;

    public void openEntityPoseModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeEntityPoseModal();

        entityPoseModal = new BuildPaliEntityPoseModal(mainScreen, this::closeEntityPoseModal);
        entityPoseOverlay = entityPoseModal.buildModal();
        rootComponent.child(entityPoseOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeEntityPoseModal() {
        entityPoseModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(entityPoseOverlay);
        entityPoseOverlay = null;
    }

    public boolean isEntityPoseModalOpen() {
        return entityPoseModal != null;
    }

    public FlowLayout getEntityPoseOverlay() {
        return entityPoseOverlay;
    }

    // ── ScatterStudioModal ──
    private BuildPaliScatterStudioModal scatterStudioModal;
    private FlowLayout scatterStudioOverlay;

    public void openScatterStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeScatterStudioModal();

        scatterStudioModal = new BuildPaliScatterStudioModal(mainScreen, this::closeScatterStudioModal);
        scatterStudioOverlay = scatterStudioModal.buildModal();
        rootComponent.child(scatterStudioOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeScatterStudioModal() {
        scatterStudioModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(scatterStudioOverlay);
        scatterStudioOverlay = null;
    }

    public boolean isScatterStudioModalOpen() {
        return scatterStudioModal != null;
    }

    public FlowLayout getScatterStudioOverlay() {
        return scatterStudioOverlay;
    }

    public FlowLayout getActiveOverlay() {
        if (actionStudioOverlay != null) return actionStudioOverlay;
        if (multiGradientOverlay != null) return multiGradientOverlay;
        if (deformStudioOverlay != null) return deformStudioOverlay;
        if (entityPoseOverlay != null) return entityPoseOverlay;
        if (scatterStudioOverlay != null) return scatterStudioOverlay;
        return null;
    }

    public void collectActiveOverlays(java.util.List<FlowLayout> out) {
        for (FlowLayout ov : new FlowLayout[]{actionStudioOverlay, multiGradientOverlay, deformStudioOverlay,
                entityPoseOverlay, scatterStudioOverlay}) {
            if (ov != null && ov.parent() != null) out.add(ov);
        }
    }

    public boolean isAnyOpen() {
        return isActionStudioModalOpen()
                || isMultiGradientModalOpen()
                || isDeformStudioModalOpen()
                || isEntityPoseModalOpen()
                || isScatterStudioModalOpen();
    }

    public boolean closeOverlay(FlowLayout target) {
        if (target == null) return false;
        if (target == actionStudioOverlay) { closeActionStudioModal(); return true; }
        if (target == multiGradientOverlay) { closeMultiGradientModal(); return true; }
        if (target == deformStudioOverlay) { closeDeformStudioModal(); return true; }
        if (target == entityPoseOverlay) { closeEntityPoseModal(); return true; }
        if (target == scatterStudioOverlay) { closeScatterStudioModal(); return true; }
        return false;
    }

    public boolean closeTransient() {
        if (actionStudioOverlay != null && actionStudioOverlay.parent() != null) {
            closeActionStudioModal();
            return true;
        }
        if (multiGradientOverlay != null && multiGradientOverlay.parent() != null) {
            closeMultiGradientModal();
            return true;
        }
        if (deformStudioOverlay != null && deformStudioOverlay.parent() != null) {
            closeDeformStudioModal();
            return true;
        }
        if (entityPoseOverlay != null && entityPoseOverlay.parent() != null) {
            closeEntityPoseModal();
            return true;
        }
        if (scatterStudioOverlay != null && scatterStudioOverlay.parent() != null) {
            closeScatterStudioModal();
            return true;
        }
        return false;
    }
}
