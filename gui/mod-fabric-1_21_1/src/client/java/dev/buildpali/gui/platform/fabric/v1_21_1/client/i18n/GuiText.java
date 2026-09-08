package dev.buildpali.gui.platform.fabric.v1_21_1.client.i18n;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;


/**
 * GUI 텍스트 국제화 시스템
 * 하드코딩된 텍스트를 키로 관리하여 다국어 지원 및 유지보수 용이성 향상
 */
@Environment(EnvType.CLIENT)
public class GuiText {
    private GuiText() {}

    /**
     * 번역 키를 통해 텍스트 가져오기
     */
    public static String get(String key) {
        return net.minecraft.text.Text.translatable(key).getString();
    }

    public static String format(String key, Object... args) {
        return net.minecraft.text.Text.translatable(key, args).getString();
    }
}

