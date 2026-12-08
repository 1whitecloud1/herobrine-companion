package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.List;
import java.util.UUID;

public final class DesktopCrossingChecks {
    public static void main(String[] args) {
        DesktopTravelSession session = new DesktopTravelSession(UUID.randomUUID(), 0);
        check(session.phase() == DesktopTravelSession.Phase.PREPARING, "Prepare before animation");
        session.exiting(0);
        check(session.progress(3_500_000_000L) == 1, "Exit animation reaches endpoint");
        check(session.progress(-1) == 0, "Animation never runs backward before start");
        float[] pose = new float[32];
        new DesktopCrossing(.75F, false).apply(pose);
        check(pose[6] < -50 && pose[18] < -20 && pose[24] > 20, "Crossing includes bracing arms and a raised bent leg");
        session.away(10);
        check(session.dueHeartbeat(11) && !session.dueHeartbeat(12), "Heartbeat is bounded");
        session.entering(10);
        check(session.progress(2_800_000_010L) == 1, "Return animation has finite duration");
        check(new DesktopCrossing(.25F, true).phase() == .75F, "Return reverses matching exit poses");
        session.restoring(0);
        check(session.timedOut(21_000_000_000L), "Missing authority response cannot wait indefinitely");
        DesktopScreenAnchor anchor = new DesktopScreenAnchor(.2F, .8F, .3F);
        var start = DesktopCrossingPath.layout(0, 1000, 600, 256, 1020, 344, anchor);
        check(Math.abs(start.position().x() + start.size() * .5F - 200) < .01F, "Crossing starts at actual hero screen center");
        check(Math.abs(start.position().y() + start.size() * .93F - 480) < .01F, "Crossing starts at actual hero feet");
        var before = DesktopCrossingPath.layout(.72F - .00001F, 1000, 600, 256, 1020, 344, anchor);
        var after = DesktopCrossingPath.layout(.72F, 1000, 600, 256, 1020, 344, anchor);
        check(Math.abs(before.position().x() - after.position().x()) < .01F && Math.abs(before.position().y() - after.position().y()) < .01F,
                "Shared in-game and native crossing path is continuous at handoff");
        var end = DesktopCrossingPath.layout(1, 1000, 600, 256, 1020, 344, anchor);
        check(end.position().x() == 1020 && end.position().y() == 344 && end.size() == 256, "Desktop crossing lands at its target size and position");
        float[] landing = new float[32];
        new DesktopCrossing(1, false).apply(landing);
        check(landing[6] == 0 && landing[18] == 0, "Brace and lifted leg settle at the end");

        // Four-edge selection, continuity, and directional facing checks
        List<DesktopMotion.Area> displays = List.of(
                new DesktopMotion.Area(0, 0, 1920, 1080),
                new DesktopMotion.Area(1920, 0, 3840, 1080)
        );
        check(DesktopCrossingEdge.chooseExit(new DesktopScreenAnchor(.08F, .6F, .3F), 200, 100, 1000, 700, 256, displays) == DesktopCrossingEdge.LEFT,
                "Hero near left edge prefers left exit when display space is open");
        check(DesktopCrossingEdge.chooseExit(new DesktopScreenAnchor(.92F, .6F, .3F), 200, 100, 1000, 700, 256, displays) == DesktopCrossingEdge.RIGHT,
                "Hero near right edge prefers right exit when display space is open");
        check(DesktopCrossingEdge.chooseExit(new DesktopScreenAnchor(.5F, .18F, .12F), 200, 200, 1000, 700, 256, displays) == DesktopCrossingEdge.TOP,
                "Hero near top viewport boundary chooses top exit");
        check(DesktopCrossingEdge.chooseExit(new DesktopScreenAnchor(.5F, .94F, .16F), 200, 100, 1000, 700, 256, displays) == DesktopCrossingEdge.BOTTOM,
                "Hero near bottom viewport boundary chooses bottom exit");
        check(DesktopCrossingEdge.chooseExit(new DesktopScreenAnchor(.05F, .6F, .3F), 0, 0, 1000, 1080, 256,
                List.of(new DesktopMotion.Area(0, 0, 1920, 1080))) == DesktopCrossingEdge.RIGHT,
                "Blocked edge falls back to open desktop space");
        check(DesktopCrossingEdge.chooseExit(new DesktopScreenAnchor(.05F, .6F, .3F), 0, 100, 1000, 700, 256,
                List.of(new DesktopMotion.Area(0, 0, 1920, 1080))) == DesktopCrossingEdge.BOTTOM,
                "When left edge is blocked, nearer open bottom edge beats distant right edge");
        check(DesktopCrossingEdge.chooseReturn(120, 450, 200, 100, 1000, 700) == DesktopCrossingEdge.LEFT,
                "Return edge selects nearest window border to pet");
        for (DesktopCrossingEdge edge : DesktopCrossingEdge.values()) {
            var b = DesktopCrossingPath.layout(edge, .72F - .00001F, 1000, 700, 256, 500, 500, anchor);
            var a = DesktopCrossingPath.layout(edge, .72F, 1000, 700, 256, 500, 500, anchor);
            check(Math.abs(b.position().x() - a.position().x()) < .05F && Math.abs(b.position().y() - a.position().y()) < .05F,
                    "All crossing edges stay continuous at handoff: " + edge);
        }
        check(new DesktopCrossing(.5F, false, DesktopCrossingEdge.LEFT).facing() == -65F,
                "Left crossing turns Herobrine leftward");
        check(DesktopPose.IDLE.crossing(new DesktopCrossing(.5F, true, DesktopCrossingEdge.LEFT)).facing() == 65F,
                "Returning from left turns Herobrine rightward back toward window");
        System.out.println("DesktopCrossingChecks: 25 checks passed");
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
