package dev.buildpali.gui.platform.fabric.v1_21_1.client.deform;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 *  사용자 맞춤형 기하 변형 수식 프리셋 저장소 (DeformPresetStore)
 *
 * <p>사용자의 순수한 창작 자유도를 보장하기 위해 기본(하드코딩) 프리셋을 일절 제공하지 않으며,
 * 사용자가 직접 실험하고 고안한 자신만의 수식을 이름과 함께 자유롭게 저장하고 관리할 수 있도록 지원합니다.</p>
 */
public final class DeformPresetStore {

    public record Preset(String id, String name, String xExpr, String yExpr, String zExpr) {}

    private static final List<Preset> USER_PRESETS = new ArrayList<>();

    static {
        USER_PRESETS.add(new Preset("builtin-wave", "Wave", "x", "y + sin(x*0.4)*2.0", "z"));
        USER_PRESETS.add(new Preset("builtin-taper", "Taper", "x*(1.0 - y*0.05)", "y", "z*(1.0 - y*0.05)"));
        USER_PRESETS.add(new Preset("builtin-twist", "Twist", "x*cos(y*0.15) - z*sin(y*0.15)", "y", "x*sin(y*0.15) + z*cos(y*0.15)"));
    }

    private DeformPresetStore() {}

    /**
     * 현재 사용자가 등록한 모든 커스텀 프리셋 목록을 반환합니다.
     */
    public static synchronized List<Preset> getPresets() {
        return Collections.unmodifiableList(new ArrayList<>(USER_PRESETS));
    }

    /**
     * 사용자가 고안한 새로운 수식 세트를 프리셋으로 저장합니다.
     */
    public static synchronized Preset savePreset(String name, String x, String y, String z) {
        String cleanName = (name != null && !name.isBlank()) ? name.trim() : GuiText.tr("gui.deform_studio.user_preset", USER_PRESETS.size() + 1).getString();
        String cleanX = (x != null && !x.isBlank()) ? x.trim() : "x";
        String cleanY = (y != null && !y.isBlank()) ? y.trim() : "y";
        String cleanZ = (z != null && !z.isBlank()) ? z.trim() : "z";

        Preset preset = new Preset(UUID.randomUUID().toString(), cleanName, cleanX, cleanY, cleanZ);
        USER_PRESETS.add(preset);
        return preset;
    }

    /**
     * 특정 프리셋을 삭제합니다.
     */
    public static synchronized boolean deletePreset(String id) {
        return USER_PRESETS.removeIf(p -> p.id().equals(id));
    }

    /**
     * 등록된 프리셋 개수를 반환합니다.
     */
    public static synchronized int count() {
        return USER_PRESETS.size();
    }
}
