package dev.buildpali.gui.editor;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * 왼쪽 도킹 툴박스 — 아이콘 버튼 세로 배열 (베드락 에디터 스타일).
 * 각 도구를 마인크래프트 아이템으로 시각화.
 */
public class EditorSideToolbox {

    public static final int WIDTH = 52;
    private static final int ICON_SIZE = 36;
    private static final int ICON_PAD  = 6;

    private final int screenHeight;
    private final int startY;
    private EditorTool hoveredTool = null;

    public EditorSideToolbox(int screenHeight, int startY) {
        this.screenHeight = screenHeight;
        this.startY = startY;
    }

    public void render(DrawContext context, int mouseX, int mouseY, EditorTool activeTool) {
        int x = 0;
        // 툴박스 배경
        context.fill(x, startY, x + WIDTH, screenHeight, 0xEE1E1E1E);
        // 오른쪽 구분선
        context.fill(x + WIDTH - 1, startY, x + WIDTH, screenHeight, 0xFF444444);

        hoveredTool = null;
        EditorTool[] tools = EditorTool.values();
        for (int i = 0; i < tools.length; i++) {
            EditorTool tool = tools[i];
            int btnY = startY + ICON_PAD + i * (ICON_SIZE + ICON_PAD);
            boolean hovered = mouseX >= x + ICON_PAD && mouseX < x + WIDTH - ICON_PAD
                    && mouseY >= btnY && mouseY < btnY + ICON_SIZE;
            boolean active = tool == activeTool;

            if (hovered) hoveredTool = tool;

            // 버튼 배경
            int bg = active  ? 0xFF0D6EFD
                   : hovered ? 0xFF3A3A3A
                             : 0xFF2A2A2A;
            context.fill(x + ICON_PAD, btnY, x + WIDTH - ICON_PAD, btnY + ICON_SIZE, bg);

            // 활성 도구: 왼쪽 강조 바 + 테두리
            if (active) {
                context.fill(x, btnY, x + 3, btnY + ICON_SIZE, 0xFF5599FF);
            }

            // 아이템 아이콘 (중앙 배치, 2x 스케일)
            ItemStack stack = resolveItem(tool.iconItem);
            int iconX = x + ICON_PAD + (ICON_SIZE - 16) / 2 - 2;
            int iconY = btnY + (ICON_SIZE - 16) / 2 - 2;
            context.getMatrices().push();
            context.getMatrices().translate(iconX, iconY, 0);
            context.getMatrices().scale(1.5f, 1.5f, 1.0f);
            context.drawItem(stack, 0, 0);
            context.getMatrices().pop();
        }
    }

    public void renderTooltip(DrawContext context, int mouseX, int mouseY) {
        if (hoveredTool != null) {
            var tr = MinecraftClient.getInstance().textRenderer;
            String label = hoveredTool.getLabel();
            String tip = hoveredTool.getTooltip();
            int tipW = Math.max(tr.getWidth(label), tr.getWidth(tip)) + 12;
            int tipH = 28;
            int tipX = WIDTH + 4;
            int tipY = mouseY - 4;

            // 툴팁 배경 + 테두리
            context.fill(tipX + 1, tipY + 1, tipX + tipW + 1, tipY + tipH + 1, 0x55000000);
            context.fill(tipX, tipY, tipX + tipW, tipY + tipH, 0xFF1A1A1A);
            context.fill(tipX, tipY, tipX + tipW, tipY + 1, 0xFF5599FF);

            context.drawText(tr, label, tipX + 6, tipY + 5, 0xFFFFFF, true);
            context.drawText(tr, tip, tipX + 6, tipY + 16, 0xFFAAAAAA, false);
        }
    }

    public EditorTool getClickedTool(double mouseX, double mouseY) {
        int x = 0;
        EditorTool[] tools = EditorTool.values();
        for (int i = 0; i < tools.length; i++) {
            EditorTool tool = tools[i];
            int btnY = startY + ICON_PAD + i * (ICON_SIZE + ICON_PAD);
            if (mouseX >= x + ICON_PAD && mouseX < x + WIDTH - ICON_PAD
                    && mouseY >= btnY && mouseY < btnY + ICON_SIZE) {
                return tool;
            }
        }
        return null;
    }

    private static ItemStack resolveItem(String id) {
        try {
            var item = Registries.ITEM.get(Identifier.of(id));
            if (item != Items.AIR) return new ItemStack(item);
        } catch (Exception ignored) {}
        return new ItemStack(Items.BARRIER);
    }
}

