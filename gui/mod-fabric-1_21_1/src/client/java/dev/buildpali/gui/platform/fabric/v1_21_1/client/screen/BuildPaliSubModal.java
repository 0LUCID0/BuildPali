package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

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
        final FlowLayout overlay = new FlowLayout(Sizing.fixed(sw), Sizing.fixed(sh), FlowLayout.Algorithm.VERTICAL) {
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
        };
        subModalOverlay = AdaptiveContainer.track(
                overlay,
                () -> {
                    var w2 = MinecraftClient.getInstance().getWindow();
                    if (w2 != null) overlay.sizing(Sizing.fixed(w2.getScaledWidth()), Sizing.fixed(w2.getScaledHeight()));
                });
        subModalOverlay.positioning(Positioning.absolute(0, 0));
        subModalOverlay.surface(Surface.flat(0x88000000)); // 2차 서브 모달 ~53% 어두운 백드롭
        subModalOverlay.horizontalAlignment(HorizontalAlignment.CENTER);
        subModalOverlay.verticalAlignment(VerticalAlignment.CENTER);

        final long openedMs = System.currentTimeMillis();
        subModalOverlay.mouseDown().subscribe((x, y, btn) -> {
            if (System.currentTimeMillis() - openedMs < 80L) {
                return true;
            }
            if (btn == 0) {
                closeSubModal();
                if (onClose != null) onClose.run();
            }
            return true;
        });

        FlowLayout card = ModalChrome.styleCard(AdaptiveContainer.fluidCard(0.42, 260, 380));
        Runnable closeAction = () -> {
            closeSubModal();
            if (onClose != null) onClose.run();
        };
        card.child(ModalChrome.headerBlock(Text.literal(titleText), null, null, closeAction));

        // 2. 콘텐츠
        if (sh < 300) {
            card.child(Containers.verticalScroll(Sizing.fill(100), Sizing.fixed(Math.max(70, sh - 84)), content));
        } else {
            card.child(content);
        }

        subModalOverlay.child(card);
        return subModalOverlay;
    }

    public boolean isOpen() {
        return subModalOverlay != null && subModalOverlay.parent() != null;
    }

    public FlowLayout getOverlay() {
        return isOpen() ? subModalOverlay : null;
    }

    public void closeSubModal() {
        if (subModalOverlay != null && subModalOverlay.parent() != null) {
            subModalOverlay.parent().removeChild(subModalOverlay);
        }
    }
}
