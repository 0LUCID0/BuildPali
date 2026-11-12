package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;

/**
 *  BE(베드락 에디터) 스타일 시각적 블록 가중치 비율 분포 바 (Segmented Distribution Bar)
 *
 * <p>전체 패턴에서 각 블록이 차지하는 비율(%)을 비례 색상 세그먼트 막대 그래프로 렌더링하고,
 * 호버 시 해당 블록의 이름과 비율을 툴팁으로 안내한다.</p>
 */
public class PatternDistributionBarComponent {

    public static FlowLayout create(BlockPatternModel model, int barHeight) {
        FlowLayout bar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(barHeight));
        bar.padding(Insets.of(0));

        // 커스텀 서피스 렌더러
        bar.surface((context, component) -> {
            int x = component.x();
            int y = component.y();
            int w = component.width();
            int h = component.height();

            // 1. 베이스 다크 배경
            context.fill(x, y, x + w, y + h, 0xFF141418);

            List<BlockPatternModel.PatternEntry> entries = model.getEntries();
            double total = model.getTotalWeight();
            if (entries.isEmpty() || total <= 0.0001) {
                // 비어있을 때 회색 스트라이프
                context.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF2A2A2E);
                drawBorder(context, x, y, w, h, 0xFF3E3E46);
                return;
            }

            int currentX = x + 1;
            int innerW = Math.max(1, w - 2);
            int innerH = Math.max(1, h - 2);

            for (int i = 0; i < entries.size(); i++) {
                BlockPatternModel.PatternEntry entry = entries.get(i);
                if (entry.getWeight() <= 0) continue;

                double pct = entry.getWeight() / total;
                int segW;
                if (i == entries.size() - 1) {
                    segW = (x + w - 1) - currentX;
                } else {
                    segW = (int) Math.round(innerW * pct);
                }
                if (segW <= 0) continue;

                int color = BlockColorHelper.getColor(entry.getBlockId());
                // 약간의 명암을 줘서 입체감 형성
                context.fill(currentX, y + 1, currentX + segW, y + 1 + innerH, color);

                // 세그먼트 경계선
                if (currentX + segW < x + w - 1) {
                    context.fill(currentX + segW - 1, y + 1, currentX + segW, y + 1 + innerH, 0x55000000);
                }

                currentX += segW;
            }

            // 테두리
            drawBorder(context, x, y, w, h, 0xFF45454E);
        });

        Runnable updateTooltip = () -> {
            net.minecraft.text.MutableText tip = Text.translatable("gui.pattern.distribution_title").copy();
            double total = model.getTotalWeight();
            int textCol = dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.TEXT);
            int mutedCol = dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.TEXT_MUTED);
            int accentCol = dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.ACCENT);
            for (BlockPatternModel.PatternEntry entry : model.getEntries()) {
                double pct = total > 0 ? (entry.getWeight() / total) * 100.0 : 0;
                tip.append("\n• ")
                   .append(Text.literal(entry.getBlockId()).styled(s -> s.withColor(textCol)))
                   .append(Text.literal(": ").styled(s -> s.withColor(mutedCol)))
                   .append(Text.literal(String.format("%.1f%%", pct)).styled(s -> s.withColor(accentCol)));
            }
            tooltip(bar, tip);
        };

        model.addListener(updateTooltip);
        updateTooltip.run();

        return bar;
    }

    private static void drawBorder(OwoUIDrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + 1, color);             // 상
        context.fill(x, y + h - 1, x + w, y + h, color);     // 하
        context.fill(x, y, x + 1, y + h, color);             // 좌
        context.fill(x + w - 1, y, x + w, y + h, color);     // 우
    }
}
