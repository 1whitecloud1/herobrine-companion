package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScreenAnchor;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

public final class DesktopScreenProjection {
    private static final float MIN_CLIP_W = 1.0E-6F;

    private DesktopScreenProjection() { }

    public static DesktopScreenAnchor project(double x, double y, double z, float height,
                                              Matrix4fc view, Matrix4fc projection) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(height) || height <= 0 || !view.isFinite() || !projection.isFinite()) return null;
        Vector4f feet = new Vector4f((float) x, (float) y, (float) z, 1);
        Vector4f head = new Vector4f((float) x, (float) y + height, (float) z, 1);
        if (!feet.isFinite() || !head.isFinite()) return null;
        feet.mul(view);
        head.mul(view);
        if (!feet.isFinite() || !head.isFinite()) return null;
        return fromClip(feet.mul(projection), head.mul(projection));
    }

    static DesktopScreenAnchor fromClip(Vector4fc feet, Vector4fc head) {
        // Perspective division at the camera plane cannot provide a stable crossing origin.
        if (!feet.isFinite() || !head.isFinite() || feet.w() <= MIN_CLIP_W || head.w() <= MIN_CLIP_W) return null;
        float center = (feet.x() / feet.w() + 1) * .5F;
        float bottom = (1 - feet.y() / feet.w()) * .5F;
        float top = (1 - head.y() / head.w()) * .5F;
        float bodyHeight = bottom - top;
        if (!Float.isFinite(center) || !Float.isFinite(bottom) || !Float.isFinite(top) || !Float.isFinite(bodyHeight)
                || center < 0 || center > 1 || bottom < 0 || bottom > 1 || top < 0 || bodyHeight <= 0) return null;
        return new DesktopScreenAnchor(center, bottom, bodyHeight);
    }
}
