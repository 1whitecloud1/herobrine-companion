package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopCrossingEdge;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopCrossingPath;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopMotion;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScreenAnchor;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopWindowPlacement;

final class DesktopCrossingPosition {
    private record Geometry(long handle, int x, int y, int width, int height, DesktopMotion.Area area) { }
    private Geometry lastGeometry;

    POINT position(DesktopWindowPlacement placement, int size, POINT returnOrigin) {
        Geometry geometry = geometry(placement.gameWindow());
        float p = placement.returning() ? 1 - placement.progress() : placement.progress();
        DesktopCrossingEdge edge = placement.edge();
        int margin = Math.max(24, size / 2);
        var area = switch (edge) {
            case RIGHT -> DesktopDpiContext.workAreaAt(geometry.x() + geometry.width() + margin, geometry.y() + geometry.height() / 2);
            case LEFT -> DesktopDpiContext.workAreaAt(geometry.x() - margin, geometry.y() + geometry.height() / 2);
            case TOP -> DesktopDpiContext.workAreaAt(geometry.x() + geometry.width() / 2, geometry.y() - margin);
            case BOTTOM -> DesktopDpiContext.workAreaAt(geometry.x() + geometry.width() / 2, geometry.y() + geometry.height() + margin);
        };
        float anchorX = placement.anchor() != null ? placement.anchor().centerX() : 0.5F;
        float endX;
        float endY;
        switch (edge) {
            case RIGHT -> {
                endX = area.clampX(Math.round(geometry.x() + geometry.width() + size * .05F), size) - geometry.x();
                endY = area.clampY(area.bottom() - size, size) - geometry.y();
            }
            case LEFT -> {
                endX = area.clampX(Math.round(geometry.x() - size * 1.05F), size) - geometry.x();
                endY = area.clampY(area.bottom() - size, size) - geometry.y();
            }
            case TOP -> {
                endX = area.clampX(Math.round(geometry.x() + geometry.width() * anchorX - size * .5F), size) - geometry.x();
                endY = area.clampY(Math.round(geometry.y() - size * 1.05F), size) - geometry.y();
            }
            case BOTTOM -> {
                endX = area.clampX(Math.round(geometry.x() + geometry.width() * anchorX - size * .5F), size) - geometry.x();
                endY = area.clampY(Math.round(geometry.y() + geometry.height() + size * .05F), size) - geometry.y();
            }
            default -> {
                endX = area.clampX(Math.round(geometry.x() + geometry.width() + size * .05F), size) - geometry.x();
                endY = area.clampY(area.bottom() - size, size) - geometry.y();
            }
        }
        if (placement.returning() && returnOrigin != null) {
            endX = returnOrigin.x - geometry.x();
            endY = returnOrigin.y - geometry.y();
        }
        var point = DesktopCrossingPath.layout(edge, p, geometry.width(), geometry.height(), size,
                endX, endY, placement.anchor()).position();
        return new POINT(geometry.x() + Math.round(point.x()), geometry.y() + Math.round(point.y()));
    }

    static DesktopCrossingEdge detectExitEdge(long handle, DesktopScreenAnchor anchor, int petSize) {
        Geometry g = queryGeometry(handle);
        if (g == null) return DesktopCrossingEdge.RIGHT;
        return DesktopCrossingEdge.chooseExit(anchor, g.x(), g.y(), g.width(), g.height(), petSize,
                DesktopDpiContext.displays());
    }

    DesktopCrossingEdge detectReturnEdge(long handle, int petCenterX, int petCenterY) {
        Geometry g = queryGeometry(handle);
        if (g == null && lastGeometry != null && lastGeometry.handle() == handle) {
            g = lastGeometry;
        }
        if (g == null) return DesktopCrossingEdge.RIGHT;
        return DesktopCrossingEdge.chooseReturn(petCenterX, petCenterY, g.x(), g.y(), g.width(), g.height());
    }

    private Geometry geometry(long handle) {
        Geometry current = queryGeometry(handle);
        if (current != null) lastGeometry = current;
        // DWM may minimize Minecraft between its departure acknowledgement and the native window's handoff.
        if (lastGeometry == null || lastGeometry.handle() != handle)
            throw new IllegalStateException("Game window is unavailable for crossing");
        return lastGeometry;
    }

    private static Geometry queryGeometry(long handle) {
        if (handle == 0) return null;
        HWND game = new HWND(Pointer.createConstant(handle));
        RECT rect = new RECT();
        POINT origin = new POINT();
        if (User32.INSTANCE.IsWindow(game) && !DesktopUser32.INSTANCE.IsIconic(game)
                && User32.INSTANCE.GetClientRect(game, rect) && DesktopUser32.INSTANCE.ClientToScreen(game, origin)
                && rect.right >= 100 && rect.bottom >= 100) {
            return new Geometry(handle, origin.x, origin.y, rect.right, rect.bottom, DesktopDpiContext.workArea(game));
        }
        return null;
    }
}
