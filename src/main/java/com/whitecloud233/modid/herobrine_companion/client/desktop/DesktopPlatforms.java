package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.ArrayList;
import java.util.List;

public final class DesktopPlatforms {
    private record Span(int left, int right) { }
    private DesktopPlatforms() { }

    public static List<DesktopScene.Platform> visible(DesktopScene scene, int minimumWidth) {
        List<DesktopScene.Platform> result = new ArrayList<>();
        List<DesktopScene.Window> above = new ArrayList<>();
        for (var window : scene.windows()) {
            if (window.standable()) {
                List<Span> spans = new ArrayList<>();
                spans.add(new Span(window.left(), window.right()));
                for (var occluder : above) {
                    if (occluder.top() <= window.top() && occluder.bottom() > window.top())
                        spans = subtract(spans, occluder.left(), occluder.right());
                    if (spans.isEmpty()) break;
                }
                for (Span span : spans) {
                    if ((long) span.right() - span.left() < minimumWidth) continue;
                    boolean visible = scene.displays().stream().anyMatch(display -> window.top() >= display.top()
                            && window.top() < display.bottom() && span.right() > display.left() && span.left() < display.right());
                    if (visible) result.add(new DesktopScene.Platform(window.id(), span.left(), span.right(), window.top(), window.left(), window.right()));
                    if (result.size() >= 512) return List.copyOf(result);
                }
            }
            above.add(window);
        }
        return List.copyOf(result);
    }

    private static List<Span> subtract(List<Span> input, int left, int right) {
        List<Span> result = new ArrayList<>();
        for (Span span : input) {
            if (right <= span.left() || left >= span.right()) result.add(span);
            else {
                if (left > span.left()) result.add(new Span(span.left(), left));
                if (right < span.right()) result.add(new Span(right, span.right()));
            }
        }
        return result;
    }
}
