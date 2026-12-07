package dev.buildpali.core.platform.fabric.v1_21_1.config;

/**
 * Per-player configuration for BuildPali.
 * Each player can customize these settings independently.
 * Saved to: config/buildpali/players/{uuid}.json
 */
public class PlayerConfig {

    // Wand settings
    private String wandItemId = "minecraft:wooden_axe";
    private String navWandItemId = "minecraft:compass";
    private double wandRayDistance = 128.0;   // Normal click (8 chunks)
    private double hposRayDistance = 512.0;   // Shift+click (32 chunks, max render)

    // Localization
    private boolean enableLocalization = true;
    private String preferredLocale = "auto";  // "auto" = use client locale

    // UI preferences
    private boolean showProgressBar = true;
    private boolean showActionBarProgress = true;
    private boolean playSoundOnComplete = true;

    // Personal limits (capped by server config)
    // Switch from personalBlocksPerTick to personalTickBudgetMs (-1 = use server default)
    private int personalTickBudgetMs = -1;

    // Getters and Setters

    public String getWandItemId() {
        return wandItemId;
    }

    public void setWandItemId(String wandItemId) {
        if (wandItemId != null && !wandItemId.isBlank()) {
            this.wandItemId = wandItemId;
        }
    }

    public String getNavWandItemId() {
        return navWandItemId;
    }

    public void setNavWandItemId(String navWandItemId) {
        if (navWandItemId != null && !navWandItemId.isBlank()) {
            this.navWandItemId = navWandItemId;
        }
    }

    public double getWandRayDistance() {
        return wandRayDistance;
    }

    public void setWandRayDistance(double wandRayDistance) {
        this.wandRayDistance = Math.clamp(wandRayDistance, 1.0, 512.0);
    }

    public double getHposRayDistance() {
        return hposRayDistance;
    }

    public void setHposRayDistance(double hposRayDistance) {
        this.hposRayDistance = Math.clamp(hposRayDistance, 1.0, 1024.0);
    }

    public boolean isEnableLocalization() {
        return enableLocalization;
    }

    public void setEnableLocalization(boolean enableLocalization) {
        this.enableLocalization = enableLocalization;
    }

    public String getPreferredLocale() {
        return preferredLocale;
    }

    public void setPreferredLocale(String preferredLocale) {
        this.preferredLocale = preferredLocale != null ? preferredLocale : "auto";
    }

    public boolean isShowProgressBar() {
        return showProgressBar;
    }

    public void setShowProgressBar(boolean showProgressBar) {
        this.showProgressBar = showProgressBar;
    }

    public boolean isShowActionBarProgress() {
        return showActionBarProgress;
    }

    public void setShowActionBarProgress(boolean showActionBarProgress) {
        this.showActionBarProgress = showActionBarProgress;
    }

    public boolean isPlaySoundOnComplete() {
        return playSoundOnComplete;
    }

    public void setPlaySoundOnComplete(boolean playSoundOnComplete) {
        this.playSoundOnComplete = playSoundOnComplete;
    }

    public int getPersonalTickBudgetMs() {
        return personalTickBudgetMs;
    }

    public void setPersonalTickBudgetMs(int personalTickBudgetMs) {
        this.personalTickBudgetMs = personalTickBudgetMs;
    }

    /**
     * Get effective tick time budget in ms, considering server limits.
     * If personalTickBudgetMs <= 0, use server default.
     */
    public int getEffectiveTickBudgetMs(int serverDefaultMs, int serverMaxMs) {
        if (personalTickBudgetMs <= 0) {
            return serverDefaultMs;
        }
        // Convert serverMaxMs (which may be expressed in BPT in legacy data) - here we assume callers pass ms
        return Math.min(personalTickBudgetMs, serverMaxMs);
    }
}

