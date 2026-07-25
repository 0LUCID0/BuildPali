package dev.buildpali.core.platform.fabric.v1_21_1.service;

import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class LocalizationService {

    private LocalizationService() {}

    // Lightweight message helper used by many command sites
    public static MutableText msg(String key, Object... args) {
        return Text.literal(getLocalizedString(key, args));
    }

    // Localization helper (simplified)
    public static String getLocalizedString(String key, Object... args) {
        try {
            try {
                Text tt = Text.translatable(key);
                String translated = tt.getString();
                if (translated != null && !translated.isEmpty() && !translated.equals(key)) {
                    String res = translated;
                    Map<String, String> replacements = new HashMap<>();
                    if (args != null) {
                        for (int i = 0; i + 1 < args.length; i += 2) {
                            replacements.put(Objects.toString(args[i], ""), Objects.toString(args[i+1], ""));
                        }
                    }
                    if (res.contains("{prefix}") && !replacements.containsKey("prefix")) {
                        String prefix = Text.translatable("msg.prefix").getString();
                        if (prefix == null || prefix.isEmpty() || prefix.equals("msg.prefix")) prefix = "[BuildPali]";
                        replacements.put("prefix", prefix);
                    }
                    for (var e : replacements.entrySet()) {
                        res = res.replace("{" + e.getKey() + "}", e.getValue());
                    }
                    return res;
                }
            } catch (Throwable ignored) {}
            String res = key;
            Map<String, String> replacements = new HashMap<>();
            if (args != null) {
                for (int i = 0; i + 1 < args.length; i += 2) {
                    replacements.put(Objects.toString(args[i], ""), Objects.toString(args[i+1], ""));
                }
            }
            if (res.contains("{prefix}") && !replacements.containsKey("prefix")) {
                String prefix = Text.translatable("msg.prefix").getString();
                if (prefix == null || prefix.isEmpty() || prefix.equals("msg.prefix")) prefix = "[BuildPali]";
                replacements.put("prefix", prefix);
            }
            for (var e : replacements.entrySet()) {
                res = res.replace("{" + e.getKey() + "}", e.getValue());
            }
            return res;
        } catch (Throwable t) {
            return key;
        }
    }
}
