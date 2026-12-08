package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.ArrayList;
import java.util.List;

/** Classifies usable foreground geometry without retaining any native window metadata. */
final class DesktopDisplayOccupancy {
    private static final int BORDER_TOLERANCE = 4;

    private DesktopDisplayOccupancy() { }

    static List<DesktopScene.Occupancy> classify(DesktopScene scene, int size) {
        var platforms = DesktopPlatforms.visible(scene, Math.max(8, (int) Math.ceil(size * .25)));
        var edges = DesktopWindowEdges.visible(scene, size);
        var result = new ArrayList<DesktopScene.Occupancy>();
        for (int i = 0; i < scene.displays().size(); i++) {
            result.add(classify(scene.windows(), scene.displays().get(i), scene.workAreas().get(i), platforms, edges, size));
        }
        return List.copyOf(result);
    }

    private static DesktopScene.Occupancy classify(List<DesktopScene.Window> windows, DesktopMotion.Area display,
                                                    DesktopMotion.Area workArea, List<DesktopScene.Platform> platforms,
                                                    List<DesktopWindowEdges.Edge> edges, int size) {
        for (var window : windows) {
            if (window.right() <= display.left() || window.left() >= display.right()
                    || window.bottom() <= display.top() || window.top() >= display.bottom()) continue;
            if (covers(window, display)) {
                boolean autoHideMaximized = window.maximized() && window.standable()
                        && workArea.left() <= display.left() + BORDER_TOLERANCE && workArea.top() <= display.top() + BORDER_TOLERANCE
                        && workArea.right() >= display.right() - BORDER_TOLERANCE && workArea.bottom() >= display.bottom() - BORDER_TOLERANCE;
                return autoHideMaximized ? DesktopScene.Occupancy.MAXIMIZED : DesktopScene.Occupancy.FULLSCREEN;
            }
            if (covers(window, workArea)) return DesktopScene.Occupancy.MAXIMIZED;
            boolean top = platforms.stream().anyMatch(platform -> platform.window().equals(window.id())
                    && platform.top() >= display.top() + size * .75 && platform.top() < display.bottom()
                    && Math.min(platform.right(), display.right()) - Math.max(platform.left(), display.left()) > size * .25);
            boolean side = edges.stream().anyMatch(edge -> edge.window().equals(window.id())
                    && Math.min(edge.x(), edge.x() + edge.side() * size * .36) >= display.left()
                    && Math.max(edge.x(), edge.x() + edge.side() * size * .36) <= display.right()
                    && Math.min(edge.bottom(), display.bottom()) - Math.max(edge.top(), display.top()) >= size * .83);
            if (top || side) return DesktopScene.Occupancy.WINDOWED;
        }
        return DesktopScene.Occupancy.OPEN;
    }

    private static boolean covers(DesktopScene.Window window, DesktopMotion.Area area) {
        return window.left() <= area.left() + BORDER_TOLERANCE && window.top() <= area.top() + BORDER_TOLERANCE
                && window.right() >= area.right() - BORDER_TOLERANCE && window.bottom() >= area.bottom() - BORDER_TOLERANCE;
    }
}
