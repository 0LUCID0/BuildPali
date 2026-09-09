package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BrushCircleRenderer;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit.*;

/** TERRAIN 섹션: 브러시 종류/크기/강도/빠른 실행/메시 변형. */
public final class TerrainSectionRenderer implements WorldEditorSectionRenderer {

    public static final int CONTENT_H = 330;

    @Override
    public void render(DrawContext ctx, TextRenderer tr,
                       int px, int py, int pw, int ph,
                       int mouseX, int mouseY,
                       WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.terrain.section.brush_type").getString());
        String[] brushLabels = WorldEditorPanelState.getBrushLabels();
        int halfW = (cw - ROW_GAP) / 2;
        for (int i = 0; i < brushLabels.length; i++) {
            int col = i % 2, row = i / 2;
            int bx = cx + col * (halfW + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            boolean sel = s.terrainBrushIndex == i;
            boolean hov = !sel && isOver(mouseX, mouseY, bx, by, halfW, BTN_H);
            drawButton(ctx, tr, bx, by, halfW, BTN_H, brushLabels[i], sel, hov, false);
        }
        sy += 2 * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.terrain.section.size_intensity").getString());
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.terrain.stepper.size").getString(), s.terrainSize, 1, 50, 1);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.terrain.stepper.intensity").getString(), s.terrainStrength, 0.1, 5.0, 0.1);

        sy += SEC_PAD;
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.terrain.section.quick_exec").getString());
        int w3 = (cw - ROW_GAP * 2) / 3;
        boolean h0 = isOver(mouseX, mouseY, cx, sy, w3, BTN_H);
        boolean h1 = isOver(mouseX, mouseY, cx + w3 + ROW_GAP, sy, w3, BTN_H);
        boolean h2 = isOver(mouseX, mouseY, cx + (w3 + ROW_GAP)*2, sy, w3, BTN_H);
        drawButton(ctx, tr, cx, sy, w3, BTN_H, Text.translatable("gui.terrain.btn.smooth").getString(), false, h0, false);
        drawButton(ctx, tr, cx + w3 + ROW_GAP, sy, w3, BTN_H, Text.translatable("gui.terrain.btn.flatten").getString(), false, h1, false);
        drawButton(ctx, tr, cx + (w3 + ROW_GAP)*2, sy, w3, BTN_H, Text.translatable("gui.terrain.btn.apply_terrain").getString(), false, h2, false);
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // ── 메시 변형 섹션 ──────────────────────────────────────────────────────
        sy = drawSectionHeader(ctx, tr, cx, sy, cw, Text.translatable("gui.terrain.section.mesh_deform").getString());
        ctx.drawTextWithShadow(tr, Text.translatable("gui.terrain.mesh_hint").getString(), cx + 4, sy, colMuted());
        sy += LABEL_H + ROW_GAP;

        String[] opLabels = {
            Text.translatable("gui.terrain.mesh.raise").getString(),
            Text.translatable("gui.terrain.mesh.lower").getString(),
            Text.translatable("gui.terrain.mesh.smooth").getString(),
            Text.translatable("gui.terrain.mesh.spike").getString(),
            Text.translatable("gui.terrain.mesh.flatten").getString(),
            Text.translatable("gui.terrain.mesh.inflate").getString(),
            Text.translatable("gui.terrain.mesh.pinch").getString(),
            Text.translatable("gui.terrain.mesh.carve").getString(),
            Text.translatable("gui.terrain.mesh.slope_paint").getString(),
            Text.translatable("gui.terrain.mesh.rock").getString()
        };
        int cols = 5;
        int opW = (cw - ROW_GAP * (cols - 1)) / cols;
        for (int i = 0; i < opLabels.length; i++) {
            int col = i % cols;
            int row = i / cols;
            int bx = cx + col * (opW + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            boolean selOp = s.meshDeformOpIndex == i;
            boolean hovOp = !selOp && isOver(mouseX, mouseY, bx, by, opW, BTN_H);
            drawButton(ctx, tr, bx, by, opW, BTN_H, opLabels[i], selOp, hovOp, false);
        }
        sy += 2 * (BTN_H + ROW_GAP);

        String[] falloffLabels = {
            Text.translatable("gui.terrain.falloff.cosine").getString(),
            Text.translatable("gui.terrain.falloff.gaussian").getString(),
            Text.translatable("gui.terrain.falloff.linear").getString(),
            Text.translatable("gui.terrain.falloff.sharp").getString()
        };
        int fW = (cw - ROW_GAP * (falloffLabels.length - 1)) / falloffLabels.length;
        for (int i = 0; i < falloffLabels.length; i++) {
            int bx = cx + i * (fW + ROW_GAP);
            boolean selF = s.meshDeformFalloffIndex == i;
            boolean hovF = !selF && isOver(mouseX, mouseY, bx, sy, fW, BTN_H);
            drawButton(ctx, tr, bx, sy, fW, BTN_H, falloffLabels[i], selF, hovF, false);
        }
        sy += BTN_H + ROW_GAP;

        String[] shapeLabels = {
            Text.translatable("gui.terrain.shape.sphere").getString(),
            Text.translatable("gui.terrain.shape.cube").getString(),
            Text.translatable("gui.terrain.shape.cylinder").getString()
        };
        int sW = (cw - ROW_GAP * 2) / 3;
        for (int i = 0; i < shapeLabels.length; i++) {
            int bx = cx + i * (sW + ROW_GAP);
            boolean selS = s.meshDeformShapeIndex == i;
            boolean hovS = !selS && isOver(mouseX, mouseY, bx, sy, sW, BTN_H);
            drawButton(ctx, tr, bx, sy, sW, BTN_H, shapeLabels[i], selS, hovS, false);
        }
        sy += BTN_H + ROW_GAP;

        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.terrain.stepper.radius").getString(), s.meshDeformRadius, 1, 64, 1);
        sy = drawStepper(ctx, tr, mouseX, mouseY, cx, sy, cw, Text.translatable("gui.terrain.stepper.intensity").getString(), s.meshDeformStrength, 0.5, 30.0, 0.5);

        ctx.drawTextWithShadow(tr, Text.translatable("gui.terrain.label.material").getString(), cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 36, sy, cw - 36, BTN_H,
            s.meshDeformMaterial, s.meshDeformMatFocused, s.meshDeformMatCursor, -1, -1);
        SculptModeHandler.setSculptMaterial(s.meshDeformMaterial);
        sy += BTN_H + ROW_GAP;

        ctx.drawTextWithShadow(tr, Text.translatable("gui.terrain.label.mask").getString(), cx, sy + (BTN_H-8)/2, colText());
        drawInputField(ctx, tr, cx + 36, sy, cw - 36, BTN_H,
            s.meshDeformMask, s.meshDeformMaskFocused, s.meshDeformMaskCursor, -1, -1);
        sy += BTN_H + ROW_GAP;

        // Quick Mask Chips
        String[] chipLabels = {"#natural", "!#natural", "!air", "Clear"};
        String[] chipValues = {"#natural", "!#natural", "!minecraft:air", ""};
        int chipW = (cw - ROW_GAP * 3) / 4;
        for (int i = 0; i < 4; i++) {
            int bx = cx + i * (chipW + ROW_GAP);
            boolean selChip = chipValues[i].isEmpty() ? s.meshDeformMask.isEmpty() : s.meshDeformMask.equalsIgnoreCase(chipValues[i]);
            boolean hovChip = !selChip && isOver(mouseX, mouseY, bx, sy, chipW, BTN_H);
            drawButton(ctx, tr, bx, sy, chipW, BTN_H, chipLabels[i], selChip, hovChip, false);
        }
        sy += BTN_H + ROW_GAP;

        // AXIOM 스타일: 도구 활성 시 크로스헤어에 반경 원(BrushCircleRenderer) 이 그려지고
        // 월드 좌클릭(ClickInteractionHandler) 마다 gen deform 명령이 실행된다. 연속 사용 가능.
        boolean meshToolActive = EditorState.get().meshDeformToolActive;
        boolean hDeform = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        String deformLabel = meshToolActive
            ? Text.translatable("gui.terrain.mesh_tool_on").getString()
            : Text.translatable("gui.terrain.btn.mesh_tool").getString();
        drawButton(ctx, tr, cx, sy, cw, BTN_H, deformLabel, meshToolActive, hDeform, false);
        sy += BTN_H + ROW_GAP;

        boolean meshOn = SculptModeHandler.isUsingMeshDeform();
        boolean hMesh  = isOver(mouseX, mouseY, cx, sy, cw, BTN_H);
        drawButton(ctx, tr, cx, sy, cw, BTN_H,
            meshOn ? Text.translatable("gui.terrain.sculpt.mesh_mode").getString() : Text.translatable("gui.terrain.sculpt.sphere_mode").getString(),
            meshOn, hMesh, false);
    }

    @Override
    public boolean handleClick(double mx, double my,
                                int px, int py, int pw,
                                WorldEditorPanelState s) {
        int cx = px + PAD;
        int cw = pw - PAD * 2;
        int sy = py - s.scrollY;
        int halfW = (cw - ROW_GAP) / 2;

        sy = skipSectionHeader(sy);
        String[] brushLabels = WorldEditorPanelState.BRUSH_LABELS;
        for (int i = 0; i < brushLabels.length; i++) {
            int col = i % 2, row = i / 2;
            int bx = cx + col * (halfW + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, halfW, BTN_H)) { s.terrainBrushIndex = i; return true; }
        }
        sy += 2 * (BTN_H + ROW_GAP) + SEC_PAD;

        sy = skipSectionHeader(sy);
        boolean[] sizeHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, sizeHit);
        if (sizeHit[0]) { s.terrainSize = Math.max(1, s.terrainSize - 1); return true; }
        if (sizeHit[1]) { s.terrainSize = Math.min(50, s.terrainSize + 1); return true; }

        boolean[] strHit = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, strHit);
        if (strHit[0]) { s.terrainStrength = Math.max(0.1, Math.round((s.terrainStrength - 0.1)*10)/10.0); return true; }
        if (strHit[1]) { s.terrainStrength = Math.min(5.0, Math.round((s.terrainStrength + 0.1)*10)/10.0); return true; }

        sy += SEC_PAD;
        sy = skipSectionHeader(sy);
        int w3 = (cw - ROW_GAP * 2) / 3;
        if (isOver(mx, my, cx, sy, w3, BTN_H)) {
            CommandBuilder.sendTerrainBrushCommand("smooth", (int)s.terrainSize, s.terrainStrength);
            CommandBuilder.sendTerrainApplyCommand(); return true;
        }
        if (isOver(mx, my, cx + w3 + ROW_GAP, sy, w3, BTN_H)) {
            CommandBuilder.sendTerrainGenerateCommand("flat", (int)s.terrainSize); return true;
        }
        if (isOver(mx, my, cx + (w3+ROW_GAP)*2, sy, w3, BTN_H)) {
            CommandBuilder.sendTerrainBrushCommand(
                WorldEditorPanelState.BRUSH_IDS[s.terrainBrushIndex],
                (int)s.terrainSize, s.terrainStrength);
            CommandBuilder.sendTerrainApplyCommand(); return true;
        }
        sy += BTN_H + ROW_GAP + SEC_PAD;

        // ── 메시 변형 클릭 처리 ──────────────────────────────────────────────
        sy = skipSectionHeader(sy);
        sy += LABEL_H + ROW_GAP; // 설명 줄

        String[] opIds = WorldEditorPanelState.MESH_OP_IDS;
        int cols = 5;
        int opW = (cw - ROW_GAP * (cols - 1)) / cols;
        for (int i = 0; i < opIds.length; i++) {
            int col = i % cols;
            int row = i / cols;
            int bx = cx + col * (opW + ROW_GAP);
            int by = sy + row * (BTN_H + ROW_GAP);
            if (isOver(mx, my, bx, by, opW, BTN_H)) {
                s.meshDeformOpIndex = i;
                SculptModeHandler.setBrushMode(opIds[i]);
                return true;
            }
        }
        sy += 2 * (BTN_H + ROW_GAP);

        String[] falloffIds = WorldEditorPanelState.MESH_FALLOFF_IDS;
        int fW = (cw - ROW_GAP * (falloffIds.length - 1)) / falloffIds.length;
        for (int i = 0; i < falloffIds.length; i++) {
            if (isOver(mx, my, cx + i * (fW + ROW_GAP), sy, fW, BTN_H)) {
                s.meshDeformFalloffIndex = i;
                SculptModeHandler.setBrushFalloff(falloffIds[i]);
                return true;
            }
        }
        sy += BTN_H + ROW_GAP;

        String[] shapeIds = WorldEditorPanelState.MESH_SHAPE_IDS;
        int sW = (cw - ROW_GAP * 2) / 3;
        for (int i = 0; i < shapeIds.length; i++) {
            if (isOver(mx, my, cx + i * (sW + ROW_GAP), sy, sW, BTN_H)) {
                s.meshDeformShapeIndex = i;
                SculptModeHandler.setBrushShape(shapeIds[i]);
                return true;
            }
        }
        sy += BTN_H + ROW_GAP;

        boolean[] rh = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, rh);
        if (rh[0]) { s.meshDeformRadius = Math.max(1, s.meshDeformRadius - 1); return true; }
        if (rh[1]) { s.meshDeformRadius = Math.min(64, s.meshDeformRadius + 1); return true; }
        boolean[] sh = new boolean[2];
        sy = handleStepperClick(mx, my, cx, sy, cw, sh);
        if (sh[0]) { s.meshDeformStrength = Math.max(0.5, Math.round((s.meshDeformStrength - 0.5)*2)/2.0); return true; }
        if (sh[1]) { s.meshDeformStrength = Math.min(30.0, Math.round((s.meshDeformStrength + 0.5)*2)/2.0); return true; }

        if (isOver(mx, my, cx + 36, sy, cw - 36, BTN_H)) {
            s.meshDeformMatFocused = true; return true;
        }
        s.meshDeformMatFocused = false;
        sy += BTN_H + ROW_GAP;

        if (isOver(mx, my, cx + 36, sy, cw - 36, BTN_H)) {
            s.meshDeformMaskFocused = true; return true;
        }
        s.meshDeformMaskFocused = false;
        sy += BTN_H + ROW_GAP;

        // Quick Mask Chips Click
        String[] chipValues = {"#natural", "!#natural", "!minecraft:air", ""};
        int chipW = (cw - ROW_GAP * 3) / 4;
        for (int i = 0; i < 4; i++) {
            int bx = cx + i * (chipW + ROW_GAP);
            if (isOver(mx, my, bx, sy, chipW, BTN_H)) {
                s.meshDeformMask = chipValues[i];
                s.meshDeformMaskCursor = s.meshDeformMask.length();
                SculptModeHandler.setBrushMask(s.meshDeformMask);
                return true;
            }
        }
        sy += BTN_H + ROW_GAP;

        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            // AXIOM 스타일 토글: 활성이면 비활성, 비활성이면 현재 파라미터로 도구 활성화.
            // 실제 명령 실행은 ClickInteractionHandler 가 월드 좌클릭 시 담당한다.
            EditorState ed = EditorState.get();
            if (ed.meshDeformToolActive) {
                ed.deactivateMeshDeformTool();
            } else {
                String op      = opIds[s.meshDeformOpIndex];
                String falloff = falloffIds[s.meshDeformFalloffIndex];
                int r = (int) s.meshDeformRadius;
                double str = s.meshDeformStrength;
                ed.activateMeshDeformTool(op, r, str, falloff, s.meshDeformMaterial);
            }
            return true;
        }
        sy += BTN_H + ROW_GAP;

        if (isOver(mx, my, cx, sy, cw, BTN_H)) {
            SculptModeHandler.toggleMeshDeform();
            return true;
        }
        return false;
    }
}


