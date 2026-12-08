package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.ArrayList;
import java.util.List;

/** Exposed vertical borders, derived solely from rectangles and front-to-back order. */
public final class DesktopWindowEdges {
    public record Edge(DesktopScene.WindowId window, int side, int x, int top, int bottom,
                       int frameTop, int frameBottom) {
        public boolean supports(double gripY, int size) {
            return gripY - size * .28 >= top && gripY + size * .55 <= bottom;
        }
        public double grip(double fraction) { return frameTop + fraction * ((double) frameBottom - frameTop); }
        public double fraction(double gripY) { return (gripY - frameTop) / ((double) frameBottom - frameTop); }
    }

    private record Span(int top, int bottom) { }
    private DesktopWindowEdges() { }

    /** The border passes beside the gripping hand and through roughly half of the avatar. */
    public static float borderFraction(int side) { return .5F - side * .06F; }

    public static float peekCut(int side, float weight) {
        float border = borderFraction(side);
        return side < 0 ? 1 + (border - 1) * weight : border * weight;
    }

    public static List<Edge> visible(DesktopScene scene, int size) {
        List<Edge> result = new ArrayList<>();
        List<DesktopScene.Window> above = new ArrayList<>();
        for (var window : scene.windows()) {
            if (window.standable()) for (int side : new int[]{-1, 1}) {
                int x = side < 0 ? window.left() : window.right();
                double outside = x + side * size * .36;
                for (var display : scene.displays()) {
                    if (Math.min(x, outside) < display.left() || Math.max(x, outside) > display.right()) continue;
                    List<Span> spans = List.of(new Span(Math.max(window.top(), display.top()),
                            Math.min(window.bottom(), display.bottom())));
                    for (var occluder : above) {
                        if (occluder.left() <= Math.max(x, outside) && occluder.right() >= Math.min(x, outside))
                            spans = subtract(spans, occluder.top(), occluder.bottom());
                        if (spans.isEmpty()) break;
                    }
                    for (var span : spans) if ((long) span.bottom() - span.top() >= Math.ceil(size * .83)) {
                        result.add(new Edge(window.id(), side, x, span.top(), span.bottom(), window.top(), window.bottom()));
                        if (result.size() >= 512) return List.copyOf(result);
                    }
                }
            }
            above.add(window);
        }
        return List.copyOf(result);
    }

    private static List<Span> subtract(List<Span> input, int top, int bottom) {
        List<Span> result = new ArrayList<>();
        for (var span : input) {
            if (bottom <= span.top() || top >= span.bottom()) result.add(span);
            else {
                if (top > span.top()) result.add(new Span(span.top(), top));
                if (bottom < span.bottom()) result.add(new Span(bottom, span.bottom()));
            }
        }
        return result;
    }
}
