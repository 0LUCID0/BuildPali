package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BrushCircleRenderer;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

/**
 * Handles click-based interactions for eyedropper and click-replace modes.
 *
 * <ul>
 *   <li>Eyedropper active + left click  → sample block → set as material</li>
 *   <li>Click-replace active + left click → replace clicked block</li>
 *   <li>Click-replace active + right click → sample into replace material</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.9.0
 */
@Environment(EnvType.CLIENT)
public final class ClickInteractionHandler {

    private static int attackCooldown = 0;
    private static int useCooldown    = 0;
    private static final int COOLDOWN = 5;

    private static boolean wasAttack = false;
    private static boolean wasUse    = false;

    private ClickInteractionHandler() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClickInteractionHandler::onTick);
    }

    private static void onTick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;
        if (attackCooldown > 0) attackCooldown--;
        if (useCooldown    > 0) useCooldown--;

        EditorState f = EditorState.get();
        if (!f.eyedropperActive && !f.clickReplaceActive
                && !f.selectionPosToolActive && !f.meshDeformToolActive
                && !f.biomeToolActive && !f.treePlantToolActive) {
            wasAttack = wasUse = false;
            return;
        }

        boolean attack = mc.options.attackKey.isPressed();
        boolean use    = mc.options.useKey.isPressed();

        boolean attackJust = attack && !wasAttack && attackCooldown == 0;
        boolean useJust    = use    && !wasUse    && useCooldown    == 0;

        wasAttack = attack;
        wasUse    = use;

        if (!attackJust && !useJust) return;

        BlockPos target = crosshairBlock(mc);
        if (target == null) return;

        // ── Selection Pos 지정 (AXIOM 스타일) ─────────────────────────────────
        // 좌클릭: 현재 크로스헤어 블록을 Pos1 또는 Pos2 로 확정하고 도구를 비활성화한다.
        // sel hpos1/2 명령이 이미 크로스헤어 기반이므로 그대로 재사용.
        if (f.selectionPosToolActive && attackJust) {
            attackCooldown = COOLDOWN;
            if (f.selectionPosToolIndex == 2) {
                SelectionCommandHelper.sendSelHPos2Command();
            } else {
                SelectionCommandHelper.sendSelHPos1Command();
            }
            f.deactivateSelectionPosTool();
            return;
        }

        // ── Terrain Mesh Deform (AXIOM 스타일) ────────────────────────────────
        // 좌클릭: gen deform 명령 실행. 도구는 활성 유지 → 연속 사용 가능.
        // BrushCircleRenderer 가 이미 크로스헤어 원 프리뷰를 담당한다.
        if (f.meshDeformToolActive && attackJust) {
            attackCooldown = COOLDOWN;
            CommandContextHelper.sendCommand(String.format(java.util.Locale.ROOT,
                "gen deform %s %d %.1f %s %s",
                f.meshDeformOp, f.meshDeformRadius, f.meshDeformStrength,
                f.meshDeformFalloff, f.meshDeformMaterial));
            return;
        }

        // ── Biome 페인트 (AXIOM 스타일) ───────────────────────────────────────
        // 좌클릭: biome set/fill 명령 실행. 도구는 활성 유지 → 연속 페인팅 가능.
        if (f.biomeToolActive && attackJust) {
            attackCooldown = COOLDOWN;
            if (f.biomeToolFill) GenCommandHelper.sendBiomeFillCommand(f.biomeToolId);
            else                 GenCommandHelper.sendBiomeSetCommand(f.biomeToolId);
            return;
        }

        // ── Generate 트리 배치 (AXIOM 스타일) ─────────────────────────────────
        // 좌클릭: gen tree 명령 실행 (CommandBuilder 가 크로스헤어 좌표 자동 첨부).
        // 도구는 활성 유지 → 연속 심기.
        if (f.treePlantToolActive && attackJust) {
            attackCooldown = COOLDOWN;
            GenCommandHelper.sendGenTreeCommand(f.treePlantType, f.treePlantSalt);
            return;
        }

        String blockId = Registries.BLOCK
            .getId(mc.world.getBlockState(target).getBlock()).toString();

        // ── Eyedropper ───────────────────────────────────────────────────────
        if (f.eyedropperActive && attackJust) {
            attackCooldown        = COOLDOWN;
            f.eyedropBlock        = blockId;
            f.clickReplaceMaterial = blockId;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.set(blockId.replace("minecraft:", ""));
            f.eyedropperActive    = false;
            f.showToast(Text.translatable("gui.click.eyedropper_picked", f.brushBlock).getString(), false);
            return;
        }

        // ── Click-Replace ────────────────────────────────────────────────────
        if (f.clickReplaceActive) {
            if (attackJust) {
                attackCooldown = COOLDOWN;
                String mat = (f.clickReplaceMaterial != null && !f.clickReplaceMaterial.isBlank())
                    ? f.clickReplaceMaterial : "stone";
                String from = blockId.replace("minecraft:", "");
                String to   = mat.replace("minecraft:", "");
                CommandContextHelper.sendCommand("edit replace " + from + " " + to);
                f.showToast("§c" + from + " §7→ §f" + to, false);
            } else if (useJust) {
                useCooldown            = COOLDOWN;
                f.clickReplaceMaterial = blockId;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.set(blockId.replace("minecraft:", ""));
                f.showToast(Text.translatable("gui.click.replace_material", f.brushBlock).getString(), false);
            }
        }
    }

    private static BlockPos crosshairBlock(MinecraftClient mc) {
        HitResult hit = mc.crosshairTarget;
        if (hit instanceof BlockHitResult bhr && bhr.getType() != HitResult.Type.MISS)
            return bhr.getBlockPos();
        return null;
    }
}


