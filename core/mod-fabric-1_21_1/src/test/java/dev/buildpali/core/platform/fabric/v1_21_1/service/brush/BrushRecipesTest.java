package dev.buildpali.core.platform.fabric.v1_21_1.service.brush;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests saved brush recipe line migration for legacy mask syntax.
 */
class BrushRecipesTest {

    @Test
    void migratesLegacyMaskAndSourceLinesOnly() {
        assertEquals("brush mask solid()&above(stone)", BrushRecipes.migrateBrushLine("brush mask #solid >stone"));
        assertEquals("brush source stone|dirt", BrushRecipes.migrateBrushLine("brush smask stone,dirt"));
        assertEquals("brush source stone|dirt", BrushRecipes.migrateBrushLine("brush source stone,dirt"));
        assertEquals("brush source none", BrushRecipes.migrateBrushLine("brush smask none"));
        assertEquals("brush mask none", BrushRecipes.migrateBrushLine("brush mask none"));
        assertEquals("brush mask clear", BrushRecipes.migrateBrushLine("brush mask clear"));
        assertEquals("brush sphere stone 5", BrushRecipes.migrateBrushLine("brush sphere stone 5"));
        assertEquals("brush mask stone ^ dirt", BrushRecipes.migrateBrushLine("brush mask stone ^ dirt"));
    }
}
