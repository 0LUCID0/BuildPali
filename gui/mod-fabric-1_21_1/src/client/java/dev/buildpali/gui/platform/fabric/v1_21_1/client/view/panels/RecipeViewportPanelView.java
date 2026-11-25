package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * Single-responsibility panel builder for {@code RECIPE_VIEWER} (Right Library Sidebar):
 * Architectural Blueprint Catalog with interactive silhouette selector canvas.
 */
public class RecipeViewportPanelView {

    private static int recipePillarHeight = 8;
    private static int recipeArchSpan = 7;
    private static int recipeSpiralRadius = 3;
    private static int recipeSpiralHeight = 12;
    private static int recipeWallLength = 15;
    private static int selectedRecipeKind = 0; // 0: pillar, 1: arch, 2: spiral, 3: wall

    public static void buildRecipeViewerView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.recipes.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.recipes.desc").getString()));

        content.child(new ArchitecturalBlueprintCanvas(onRebuild));

        String[] titles = {
            Text.translatable("gui.panel.recipes.pillar_title").getString(),
            Text.translatable("gui.panel.recipes.arch_title").getString(),
            Text.translatable("gui.panel.recipes.spiral_title").getString(),
            Text.translatable("gui.panel.recipes.wall_title").getString()
        };
        String openTitle = titles[Math.clamp(selectedRecipeKind, 0, titles.length - 1)];

        FlowLayout built = Containers.verticalFlow(Sizing.fill(100), Sizing.content());

        built.child(sectionHeader(titles[0]));
        built.child(buildSliderRow(Text.translatable("gui.panel.recipes.height").getString(), 3, 24, recipePillarHeight, v -> recipePillarHeight = v));
        FlowLayout pillarRow = iconRow(3);
        pillarRow.child(w(squareIconBtn(GuiIconResources.PILLAR, 22, "panel.recipes.build_pillar",
            Text.translatable("gui.panel.recipes.build_pillar"), b -> build("pillar", recipePillarHeight, 0))));
        built.child(pillarRow);

        built.child(sectionHeader(titles[1]));
        built.child(buildSliderRow(Text.translatable("gui.panel.recipes.span").getString(), 3, 15, recipeArchSpan, v -> recipeArchSpan = v));
        FlowLayout archRow = iconRow(3);
        archRow.child(w(squareIconBtn(GuiIconResources.ARCH, 22, "panel.recipes.build_arch",
            Text.translatable("gui.panel.recipes.build_arch"), b -> build("arch", recipeArchSpan, 0))));
        built.child(archRow);

        built.child(sectionHeader(titles[2]));
        built.child(buildSliderRow(Text.translatable("gui.panel.recipes.radius").getString(), 2, 8, recipeSpiralRadius, v -> recipeSpiralRadius = v));
        built.child(buildSliderRow(Text.translatable("gui.panel.recipes.height").getString(), 4, 30, recipeSpiralHeight, v -> recipeSpiralHeight = v));
        FlowLayout spiralRow = iconRow(3);
        spiralRow.child(w(squareIconBtn(GuiIconResources.SPIRAL, 22, "panel.recipes.build_spiral",
            Text.translatable("gui.panel.recipes.build_spiral"), b -> build("spiral", recipeSpiralRadius, recipeSpiralHeight))));
        built.child(spiralRow);

        built.child(sectionHeader(titles[3]));
        built.child(buildSliderRow(Text.translatable("gui.panel.recipes.length").getString(), 5, 50, recipeWallLength, v -> recipeWallLength = v));
        FlowLayout wallRow = iconRow(3);
        wallRow.child(w(squareIconBtn(GuiIconResources.WALL, 22, "panel.recipes.build_wall",
            Text.translatable("gui.panel.recipes.build_wall"), b -> build("wall", recipeWallLength, 0))));
        built.child(wallRow);

        foldSections(built, content, "library.recipes", Set.of(openTitle), onRebuild);
    }

    /** The editor's block (the palette's pick), stone when none is picked. */
    private static String material() {
        String block = EditorState.get().brushBlock;
        return block == null || block.isBlank() ? "minecraft:stone" : block;
    }

    /** Builds {@code kind} on the block aimed at when clicked. */
    private static void build(String kind, int a, int b) {
        BlockPos at = CommandContextHelper.getCrosshairTarget();
        if (at == null) {
            EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            return;
        }
        GenCommandHelper.sendRecipeCommand(kind, a, b, material(), at);
        EditorState.get().showToast(Text.translatable("gui.toast.recipe_built",
            Text.translatable("gui.panel.recipes." + kind + "_title")).getString(), false);
    }

    static final class ArchitecturalBlueprintCanvas extends BaseComponent {
        private static final int H = 58;
        private final Runnable onRebuild;

        ArchitecturalBlueprintCanvas(Runnable onRebuild) {
            this.onRebuild = onRebuild;
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
            this.cursorStyle(CursorStyle.HAND);
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            super.onMouseDown(mouseX, mouseY, button);
            if (button == 0 && width > 0) {
                int idx = Math.clamp((int) (mouseX * 4 / width), 0, 3);
                selectedRecipeKind = idx;
                String[] titles = {
                    Text.translatable("gui.panel.recipes.pillar_title").getString(),
                    Text.translatable("gui.panel.recipes.arch_title").getString(),
                    Text.translatable("gui.panel.recipes.spiral_title").getString(),
                    Text.translatable("gui.panel.recipes.wall_title").getString()
                };
                openFold("library.recipes", titles[idx]);
                if (onRebuild != null) onRebuild.run();
                return true;
            }
            return false;
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            int bx = this.x, by = this.y, bw = this.width;

            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
            int gridLine = EditorStyle.withAlpha(accent, 0x1A);
            ctx.fill(bx, by, bx + bw, by + H, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
            ctx.drawBorder(bx, by, bw, H, EditorStyle.get(EditorStyle.Token.BORDER));
            for (int gx = 8; gx < bw; gx += 12) {
                ctx.fill(bx + gx, by, bx + gx + 1, by + H - 14, gridLine);
            }
            for (int gy = 8; gy < H - 14; gy += 12) {
                ctx.fill(bx, by + gy, bx + bw, by + gy + 1, gridLine);
            }

            int colW = Math.max(16, bw / 4);
            int pillarFill = EditorStyle.get(EditorStyle.Token.SECTION_BG);
            int poleCol = EditorStyle.get(EditorStyle.Token.TEXT);
            int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            for (int i = 0; i < 4; i++) {
                int cx = bx + i * colW;
                boolean sel = (i == selectedRecipeKind);
                if (sel) {
                    ctx.fill(cx + 1, by + 1, cx + colW - 1, by + H - 1, EditorStyle.withAlpha(accent, 0x26));
                    ctx.fill(cx + 1, by + H - 2, cx + colW - 1, by + H, accent);
                }
                int midX = cx + colW / 2;
                int baseY = by + H - 16;
                int color = sel ? accent : mutedCol;

                if (i == 0) {
                    int ph = Math.clamp(recipePillarHeight, 6, 26);
                    ctx.fill(midX - 6, baseY - ph, midX + 6, baseY, pillarFill);
                    ctx.fill(midX - 4, baseY - ph + 2, midX + 4, baseY - 2, color);
                    ctx.fill(midX - 7, baseY - ph, midX + 7, baseY - ph + 2, color);
                    ctx.fill(midX - 7, baseY - 2, midX + 7, baseY, color);
                } else if (i == 1) {
                    int span = Math.clamp(recipeArchSpan + 4, 10, Math.max(12, colW - 8));
                    int left = midX - span / 2, right = midX + span / 2;
                    ctx.fill(left, baseY - 18, left + 3, baseY, color);
                    ctx.fill(right - 3, baseY - 18, right, baseY, color);
                    ctx.fill(left + 2, baseY - 22, right - 2, baseY - 18, color);
                } else if (i == 2) {
                    for (int s = 0; s < 5; s++) {
                        int sx = midX - 8 + s * 3;
                        int sy = baseY - 4 - s * 4;
                        ctx.fill(sx, sy, sx + 6, sy + 2, color);
                    }
                    ctx.fill(midX - 1, baseY - 24, midX + 1, baseY, poleCol);
                } else {
                    int wLen = Math.min(colW - 8, Math.max(12, recipeWallLength / 2 + 8));
                    int left = midX - wLen / 2;
                    ctx.fill(left, baseY - 14, left + wLen, baseY, color);
                    for (int c = 0; c < wLen; c += 5) {
                        ctx.fill(left + c, baseY - 17, left + Math.min(wLen, c + 3), baseY - 14, color);
                    }
                }
            }

            BlockPos target = CommandContextHelper.getCrosshairTarget();
            String mat = material().replace("minecraft:", "");
            String status = target != null
                ? (mat + " @ " + target.getX() + "," + target.getY() + "," + target.getZ())
                : GuiText.tr("gui.panel.recipes.material", mat).getString();
            if (target == null && font.getWidth(status) > bw - 8) {
                status = mat;
            }
            ctx.fill(bx + 1, by + H - 13, bx + bw - 1, by + H - 1, EditorStyle.withAlpha(EditorStyle.get(EditorStyle.Token.PANEL_HEADER_BG), 0xE0));
            ctx.drawText(font, font.trimToWidth(status, bw - 8), bx + 4, by + H - 11, poleCol, false);
        }
    }
}
