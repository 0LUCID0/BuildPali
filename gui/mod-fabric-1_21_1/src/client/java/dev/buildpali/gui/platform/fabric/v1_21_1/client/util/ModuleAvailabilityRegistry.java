package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import net.fabricmc.loader.api.FabricLoader;

/**
 * 런타임에 어떤 BuildPali 선택적 모듈이 로드되어 있는지 확인하는 레지스트리.
 *
 * <h3>모듈 분류</h3>
 * <ul>
 *   <li><b>필수 종속</b>: {@code buildpali-core} — gui가 core에 종속이므로 항상 로드됨</li>
 *   <li><b>선택적</b>: {@code buildpali-terrain}, {@code buildpali-3dio}, {@code buildpali-ai} (모듈 순서: core → gui → terrain → 3dio → ai)</li>
 * </ul>
 *
 * <h3>패널 타입별 필수 모듈</h3>
 * <pre>
 *   SHAPE / SELECTION / CLIPBOARD / HISTORY → core (항상 활성)
 *   TERRAIN                                 → buildpali-terrain (선택)
 *   IO                                      → buildpali-3dio (선택)
 *   AI                                      → buildpali-ai (선택)
 *   CREATIVE / INVENTORY / MONITORING / SETTINGS → 없음 (항상 활성)
 * </pre>
 */
public final class ModuleAvailabilityRegistry {

    // ── Mod ID 상수 ────────────────────────────────────
    /** GUI의 필수 종속 — 항상 로드됨 */
    public static final String MOD_CORE    = "buildpali-core";
    /** 선택적 모듈 */
    public static final String MOD_TERRAIN = "buildpali-terrain";
    public static final String MOD_3DIO    = "buildpali-3dio";
    public static final String MOD_AI      = "buildpali-ai";

    private ModuleAvailabilityRegistry() {}

    // ── 모듈 로드 여부 확인 ────────────────────────────

    /**
     * Core는 GUI의 필수 종속이므로 항상 true.
     * 별도 FabricLoader 체크 불필요.
     */
    public static boolean isCoreLoaded()    { return true; }
    public static boolean isTerrainLoaded() { return isLoaded(MOD_TERRAIN); }
    public static boolean is3dioLoaded()    { return isLoaded(MOD_3DIO); }
    public static boolean isAiLoaded()      { return isLoaded(MOD_AI); }

    /** 특정 모드가 로드되어 있는지 확인 */
    public static boolean isLoaded(String modId) {
        try {
            return FabricLoader.getInstance().isModLoaded(modId);
        } catch (Exception e) {
            return false;
        }
    }

    // ── 패널 타입별 가용성 ─────────────────────────────

    /**
     * 특정 패널 타입이 사용 가능한지 확인한다.
     * Core 의존 패널은 항상 true, 선택적 모듈 의존 패널만 체크.
     */
    public static boolean isPanelAvailable(DockablePanel.PanelType type) {
        return switch (type) {
            // Core 의존 → 항상 활성 (core는 필수 종속)
            case SHAPE, SELECTION, CLIPBOARD, HISTORY,
                 BLOCK_HISTORY, BLOCK_STATE_INSPECTOR, BLOCK_VIEWPORT_3D,
                 GRADIENT_BUILDER, PALETTE_MANAGER, COLOR_FILTER,
                 CUSTOM_COLLECTION, PROPERTY_FILTER -> true;
            // 선택적 모듈 의존
            case TERRAIN -> isTerrainLoaded();
            case IO -> is3dioLoaded();
            case AI -> isAiLoaded();
            // 항상 활성
            default -> true;
        };
    }

    /**
     * 패널 타입의 필수 모듈 이름 반환 (미로드 시 메시지 표시용).
     * Core 의존 패널은 null 반환 (항상 로드됨).
     */
    public static String getRequiredModuleName(DockablePanel.PanelType type) {
        return switch (type) {
            case TERRAIN -> "buildpali-terrain";
            case IO -> "buildpali-3dio";
            case AI -> "buildpali-ai";
            default -> null; // 항상 사용 가능
        };
    }

    // ── owo 패널 키별 가용성 ──────────────────────────

    /**
     * owo 패널 키에 대한 가용성 확인.
     * Core 의존 패널("sel","shape","ops","brush","pat","mask","hist")은 항상 true.
     * "inv","creative"도 항상 true (바닐라 MC 기반).
     */
    public static boolean isOwoPanelAvailable(String panelKey) {
        return switch (panelKey) {
            // Core 의존 → 항상 활성
            case "sel", "shape", "ops", "brush", "pat", "mask", "hist", "obj", "object" -> true;
            // 인벤토리/크리에이티브 → 항상 활성
            case "inv", "creative" -> true;
            // 선택적 모듈
            case "trn" -> isTerrainLoaded();
            case "io"  -> is3dioLoaded();
            case "ai"  -> isAiLoaded();
            default    -> true;
        };
    }

    /**
     * owo 패널 키에 해당하는 선택적 모듈 이름 반환.
     * Core 의존 패널은 null.
     */
    public static String getOwoPanelRequiredModule(String panelKey) {
        return switch (panelKey) {
            case "trn" -> "buildpali-terrain";
            case "io"  -> "buildpali-3dio";
            case "ai"  -> "buildpali-ai";
            default    -> null;
        };
    }

    /**
     * 선택적 모듈 로드 상태 요약 문자열 (설정 패널용).
     * Core는 항상 ✅이므로 표시 생략 가능하지만 현황 파악용으로 포함.
     */
    public static String getSummary() {
        return "Core✅(" + Text.translatable("gui.module.required").getString() + ")" +
               " Terrain" + (isTerrainLoaded() ? "✅" : "❌") +
               " 3DIO"    + (is3dioLoaded()    ? "✅" : "❌") +
               " AI"      + (isAiLoaded()      ? "✅" : "❌");
    }
}

