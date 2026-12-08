package com.whitecloud233.modid.herobrine_companion.client.model;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

// Oculus' bulk ModelPart path skips HeroSkinCube.compile; keep that capability off this wrapper.
final class HeroModelVertexConsumer implements VertexConsumer {
    private final VertexConsumer delegate;

    private HeroModelVertexConsumer(VertexConsumer delegate) {
        this.delegate = delegate;
    }

    static VertexConsumer wrap(VertexConsumer delegate) {
        return delegate instanceof HeroModelVertexConsumer ? delegate : new HeroModelVertexConsumer(delegate);
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
        delegate.vertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer vertex(Matrix4f pose, float x, float y, float z) {
        delegate.vertex(pose, x, y, z);
        return this;
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha) {
        delegate.color(red, green, blue, alpha);
        return this;
    }

    @Override
    public VertexConsumer color(float red, float green, float blue, float alpha) {
        delegate.color(red, green, blue, alpha);
        return this;
    }

    @Override
    public VertexConsumer uv(float u, float v) {
        delegate.uv(u, v);
        return this;
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v) {
        delegate.overlayCoords(u, v);
        return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
        delegate.uv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        delegate.normal(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer normal(Matrix3f pose, float x, float y, float z) {
        delegate.normal(pose, x, y, z);
        return this;
    }

    @Override
    public void endVertex() {
        delegate.endVertex();
    }

    @Override
    public void defaultColor(int red, int green, int blue, int alpha) {
        delegate.defaultColor(red, green, blue, alpha);
    }

    @Override
    public void unsetDefaultColor() {
        delegate.unsetDefaultColor();
    }
}
