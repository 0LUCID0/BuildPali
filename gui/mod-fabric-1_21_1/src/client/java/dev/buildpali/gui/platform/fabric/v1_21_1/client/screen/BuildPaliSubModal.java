package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Positioning;
import net.minecraft.client.MinecraftClient;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;

/**
 * Layer 2: 설정 모달 상단에 뜨는 서브 모달 팝업 레이어 (Nested Sub-Modal Overlay)
 * (컬러 스펙트럼 피커, 단축키 입력 리스너, 기본값 리셋 확인창 전담)
 */
public final class BuildPaliSubModal {

    private FlowLayout subModalOverlay;

    public FlowLayout createSubModal(String titleText, FlowLayout content, Runnable onClose) {
        int sw = 854, sh = 480;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) { sw = win.getScaledWidth(); sh = win.getScaledHeight(); }
        subModalOverlay = AdaptiveContainer.track(
                new FlowLayout(Sizing.fixed(sw), Sizing.fixed(sh), FlowLayout.Algorithm.VERTICAL) {
                    @Override
                    public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
                        context.draw();
                        RenderSystem.disableDepthTest();
                        context.getMatrices().push();
                        context.getMatrices().translate(0, 0, 200);
                        super.draw(context, mouseX, mouseY, partialTicks, delta);
                        context.draw();
                        context.getMatrices().pop();
                    }
                },
                () -> {
                    var w2 = MinecraftClient.getInstance().getWindow();
                    if (w2 != null) subModalOverlay.sizing(Sizing.fixed(w2.getScaledWidth()), Sizing.fixed(w2.getScaledHeight()));
                });
        subModalOverlay.positioning(Positioning.absolute(0, 0));
        subModalOverlay.surface(Surface.flat(0x99000000)); // 2차 서브 모달 75% 어두운 백드롭
        subModalOverlay.horizontalAlignment(HorizontalAlignment.CENTER);
        subModalOverlay.verticalAlignment(VerticalAlignment.CENTER);

        subModalOverlay.mouseDown().subscribe((x, y, btn) -> {
            closeSubModal();
            if (onClose != null) onClose.run();
            return true;
        });

        // 팝업 카드 (340px)
        FlowLayout card = Containers.verticalFlow(Sizing.fixed(340), Sizing.content());
        card.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));
        card.padding(Insets.of(10));
        card.gap(8);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 헤더 (타이틀 + 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);

        var titleLabel = Components.label(Text.literal(titleText));
        titleLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        header.child(titleLabel);

        header.child(Components.label(Text.literal(" ")).sizing(Sizing.expand(), Sizing.content()));

        var closeBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> {
            closeSubModal();
            if (onClose != null) onClose.run();
        }));
        size(closeBtn, Sizing.fixed(16), Sizing.fixed(16));
        header.child(w(closeBtn));

        card.child(header);

        FlowLayout sep = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        sep.surface(EditorStyle.surface(EditorStyle.Token.SEPARATOR));
        card.child(sep);

        // 2. 콘텐츠
        card.child(content);

        subModalOverlay.child(card);
        return subModalOverlay;
    }

    public void closeSubModal() {
        if (subModalOverlay != null && subModalOverlay.parent() != null) {
            subModalOverlay.parent().removeChild(subModalOverlay);
        }
    }
}
