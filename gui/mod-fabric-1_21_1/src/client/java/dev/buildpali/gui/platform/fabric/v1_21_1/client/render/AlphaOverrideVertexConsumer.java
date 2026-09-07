package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import net.minecraft.client.render.VertexConsumer;

/**
 * : 알파 오버라이드 VertexConsumer 래퍼.
 * 블록 렌더링 시 알파 채널을 지정한 값으로 교체한다.
 */
public final class AlphaOverrideVertexConsumer implements VertexConsumer {

    private final VertexConsumer d; // delegate
    private final int ai;           // alpha (0~255)

    public AlphaOverrideVertexConsumer(VertexConsumer delegate, float alpha) {
        this.d  = delegate;
        this.ai = (int) Math.clamp(alpha * 255.0f, 0.0f, 255.0f);
    }

    @Override public VertexConsumer vertex(float x, float y, float z) { d.vertex(x,y,z); return this; }
    @Override public VertexConsumer color(int r, int g, int b, int a)  { d.color(r,g,b,ai); return this; }
    @Override public VertexConsumer texture(float u, float v)           { d.texture(u,v); return this; }

    // MC 1.21.x에서 두 오버로드 모두 구현 필요
    @Override public VertexConsumer overlay(int u, int v)               { d.overlay(u,v); return this; }
    @Override public VertexConsumer light(int u, int v)                 { d.light(u,v); return this; }
    @Override public VertexConsumer normal(float x, float y, float z)   { d.normal(x,y,z); return this; }
}
