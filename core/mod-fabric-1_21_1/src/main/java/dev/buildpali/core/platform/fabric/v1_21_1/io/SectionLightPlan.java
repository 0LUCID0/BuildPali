package dev.buildpali.core.platform.fabric.v1_21_1.io;

/**
 * Determines the minimal exact set of cells needing lighting recalculation when a whole 16x16x16 chunk section is
 * replaced.
 */
final class SectionLightPlan {

    private SectionLightPlan() {}

    enum LightKind {
        OPAQUE_DARK,
        CLEAR_DARK,
        OTHER
    }

    enum Mode {
        NONE,
        SHELL_ONLY,
        ALL_DIRTY
    }

    static LightKind classify(int opacity, int luminance, boolean sidedTransparency) {
        if (sidedTransparency || luminance > 0) {
            return LightKind.OTHER;
        }
        if (opacity >= 15) {
            return LightKind.OPAQUE_DARK;
        }
        if (opacity == 0) {
            return LightKind.CLEAR_DARK;
        }
        return LightKind.OTHER;
    }

    static LightKind combine(LightKind acc, LightKind next) {
        return acc == next ? acc : LightKind.OTHER;
    }

    static boolean isShellCell(int lx, int ly, int lz) {
        return lx == 0 || lx == 15 || ly == 0 || ly == 15 || lz == 0 || lz == 15;
    }

    static Mode planSection(LightKind targetCommonKind, LightKind oldCommonKind,
                            boolean anyLightDiff, boolean sectionHasInternalLight) {
        if (!anyLightDiff) {
            return Mode.NONE;
        }
        if (sectionHasInternalLight) {
            return Mode.ALL_DIRTY;
        }
        if (targetCommonKind == LightKind.OPAQUE_DARK) {
            return oldCommonKind == LightKind.OPAQUE_DARK ? Mode.NONE : Mode.SHELL_ONLY;
        }
        if (targetCommonKind == LightKind.CLEAR_DARK && oldCommonKind == LightKind.OPAQUE_DARK) {
            return Mode.SHELL_ONLY;
        }
        return Mode.ALL_DIRTY;
    }

    static Mode planUniformTarget(LightKind targetKind, boolean uniformOld, LightKind uniformOldKind,
                                boolean anyOldLightDiff, boolean sectionHasInternalLight) {
        return planSection(targetKind, uniformOld ? uniformOldKind : LightKind.OTHER,
            anyOldLightDiff, sectionHasInternalLight);
    }

    static boolean shouldCheckCell(Mode mode, int lx, int ly, int lz, boolean cellLightDirty) {
        return switch (mode) {
            case NONE -> false;
            case SHELL_ONLY -> cellLightDirty && isShellCell(lx, ly, lz);
            case ALL_DIRTY -> cellLightDirty;
        };
    }
}
