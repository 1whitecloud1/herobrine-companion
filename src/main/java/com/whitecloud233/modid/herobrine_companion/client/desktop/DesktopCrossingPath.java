package com.whitecloud233.modid.herobrine_companion.client.desktop;

public final class DesktopCrossingPath {
    public record Point(float x, float y) { }
    public record Layout(Point position, float size) { }
    private DesktopCrossingPath() { }

    public static Point position(float phase, float width, float height, float size, float endX, float endY) {
        return layout(phase, width, height, size, endX, endY, null).position();
    }

    public static Layout layout(float phase, float width, float height, float size, float endX, float endY, DesktopScreenAnchor anchor) {
        return layout(DesktopCrossingEdge.RIGHT, phase, width, height, size, endX, endY, anchor);
    }

    public static Layout layout(DesktopCrossingEdge edge, float phase, float width, float height, float size,
                                float endX, float endY, DesktopScreenAnchor anchor) {
        DesktopCrossingEdge safeEdge = edge == null ? DesktopCrossingEdge.RIGHT : edge;
        float p = Math.max(0, Math.min(1, phase));
        float initialSize = anchor == null ? size : Math.max(size * .3F, Math.min(size * 2, anchor.bodyHeight() * height / .81F));
        float startX = anchor == null ? width * .58F - size * .5F : width * anchor.centerX() - initialSize * .5F;
        float startY = anchor == null ? height * .65F - size * .5F : height * anchor.feetY() - initialSize * .93F;
        float edgeX = switch (safeEdge) {
            case RIGHT -> width - size * .55F;
            case LEFT -> -size * .45F;
            case TOP, BOTTOM -> Math.max(0.0F, Math.min(width - size, startX));
        };
        float edgeY = switch (safeEdge) {
            case RIGHT, LEFT -> startY;
            case TOP -> -size * .55F;
            case BOTTOM -> height - size * .45F;
        };
        if (p < .72F) {
            float t = DesktopCrossing.smooth(p / .72F);
            float hop = safeEdge.horizontal() ? (float) Math.sin(t * Math.PI) * size * .12F : 0.0F;
            return new Layout(new Point(startX + (edgeX - startX) * t, startY + (edgeY - startY) * t - hop),
                    initialSize + (size - initialSize) * t);
        }
        float t = DesktopCrossing.smooth((p - .72F) / .28F);
        return new Layout(new Point(edgeX + (endX - edgeX) * t, edgeY + (endY - edgeY) * t), size);
    }
}
