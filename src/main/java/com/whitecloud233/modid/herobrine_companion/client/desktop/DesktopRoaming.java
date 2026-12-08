package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.List;
import java.util.random.RandomGenerator;

public final class DesktopRoaming {
    public record Destination(double feetX, double feetY, DesktopScene.Platform platform) { }
    public record Context(double feetX, double feetY, List<DesktopScene.Occupancy> occupancies, boolean allowCrossDisplay) {
        public Context { occupancies = List.copyOf(occupancies); }
    }
    private final RandomGenerator random;
    private int displayIndex;

    public DesktopRoaming(RandomGenerator random) { this.random = random; }

    public Destination choose(DesktopScene scene, List<DesktopScene.Platform> platforms, int size) {
        var display = scene.displays().get(Math.floorMod(displayIndex++, scene.displays().size()));
        List<DesktopScene.Platform> candidates = platforms.stream()
                .filter(surface -> surface.top() >= display.top() + size * .75 && surface.top() < display.bottom()
                        && Math.min(surface.right(), display.right()) - Math.max(surface.left(), display.left()) > size * .25)
                .toList();
        if (!candidates.isEmpty() && random.nextDouble() < .65) {
            var platform = candidates.get(random.nextInt(candidates.size()));
            double left = Math.max(platform.left(), display.left()) + size * .12;
            double right = Math.min(platform.right(), display.right()) - size * .12;
            return new Destination(left + random.nextDouble() * Math.max(0, right - left), platform.top(), platform);
        }
        double x = display.left() + (display.right() - (double) display.left()) * (.1 + random.nextDouble() * .8);
        double top = display.top() + Math.min(size * .85, (display.bottom() - (double) display.top()) * .65);
        double y = top + random.nextDouble() * Math.max(0, display.bottom() - top);
        return new Destination(x, y, null);
    }

    public Destination choose(DesktopScene scene, List<DesktopScene.Platform> platforms, int size, Context context) {
        if (context.occupancies().size() != scene.displays().size()) throw new IllegalArgumentException("Missing display occupancy");
        int current = scene.displayIndexAt(context.feetX(), context.feetY());
        if (context.occupancies().get(current) == DesktopScene.Occupancy.FULLSCREEN) return null;
        int target = current;
        if (context.allowCrossDisplay() && context.occupancies().get(current) != DesktopScene.Occupancy.MAXIMIZED) {
            for (int i = 1; i < scene.displays().size(); i++) {
                int candidate = (current + i) % scene.displays().size();
                var occupancy = context.occupancies().get(candidate);
                if (occupancy == DesktopScene.Occupancy.OPEN || occupancy == DesktopScene.Occupancy.WINDOWED) {
                    target = candidate;
                    break;
                }
            }
        }
        var display = scene.displays().get(target);
        var workArea = scene.workAreas().get(target);
        if (context.occupancies().get(target) == DesktopScene.Occupancy.MAXIMIZED) {
            Destination corner = corner(workArea, size, context.feetX());
            double middle = (workArea.left() + (double) workArea.right()) * .5;
            double inward = corner.feetX() < middle ? 1 : -1;
            double range = Math.min(size * .45, Math.abs(middle - corner.feetX()) * .4);
            return new Destination(corner.feetX() + inward * random.nextDouble() * range, corner.feetY(), null);
        }
        List<DesktopScene.Platform> candidates = platforms.stream()
                .filter(surface -> surface.top() >= display.top() + size * .75 && surface.top() < display.bottom()
                        && Math.min(surface.right(), display.right()) - Math.max(surface.left(), display.left()) > size * .25)
                .toList();
        if (!candidates.isEmpty() && random.nextDouble() < .65) {
            var platform = candidates.get(random.nextInt(candidates.size()));
            double left = Math.max(platform.left(), display.left()) + size * .12;
            double right = Math.min(platform.right(), display.right()) - size * .12;
            return new Destination(left + random.nextDouble() * Math.max(0, right - left), platform.top(), platform);
        }
        double margin = Math.max(8, size * .08);
        double left = workArea.left() + size * .5 + margin;
        double right = Math.max(left, workArea.right() - size * .5 - margin);
        double top = workArea.top() + size * DesktopMotion.FOOT_HEIGHT + margin;
        double bottom = Math.max(top, workArea.bottom() - size * (1 - DesktopMotion.FOOT_HEIGHT) - margin);
        double originX = clamp(context.feetX(), left, right);
        double originY = clamp(context.feetY(), top, bottom);
        double angle = random.nextDouble() * Math.PI * 2;
        double radius = size * (1 + random.nextDouble() * 1.6);
        double dx = Math.cos(angle) * radius, dy = Math.sin(angle) * radius;
        if (originX + dx < left || originX + dx > right) dx = -dx;
        if (originY + dy < top || originY + dy > bottom) dy = -dy;
        return new Destination(clamp(originX + dx, left, right), clamp(originY + dy, top, bottom), null);
    }

    static Destination corner(DesktopMotion.Area area, int size, double feetX) {
        int margin = Math.max(12, (int) (size * .08));
        int left = area.clampX(area.left() + margin, size);
        int right = area.clampX(area.right() - size - margin, size);
        int x = Math.abs(feetX - (left + size * .5)) <= Math.abs(feetX - (right + size * .5)) ? left : right;
        int y = area.clampY(area.bottom() - size - margin, size);
        return new Destination(x + size * .5, y + size * DesktopMotion.FOOT_HEIGHT, null);
    }

    private static double clamp(double value, double minimum, double maximum) { return Math.max(minimum, Math.min(maximum, value)); }
}
