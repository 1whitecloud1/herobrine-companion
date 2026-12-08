package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopActionDirector;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopBehaviorContext;

import java.util.List;
import java.util.Random;

public final class DesktopOccupancyChecks {
    private static final DesktopMotion.Area DISPLAY = new DesktopMotion.Area(0, 0, 1600, 1000);
    private static final DesktopMotion.Area WORK = new DesktopMotion.Area(0, 0, 1600, 952);
    private static final DesktopScene.WindowId HOST = new DesktopScene.WindowId(10, 1);
    private static final int SIZE = 200;
    private static int checks;

    public static void main(String[] args) throws Exception {
        classification();
        destinations();
        openDesktop();
        maximizedDesktop();
        hiddenFullscreen();
        pinnedFullscreen();
        manualPlacement();
        multipleDisplays();
        riftPacing();
        recoveries();
        quietActionsAndEffects();
        System.out.println("DesktopOccupancyChecks: " + checks + " checks passed");
    }

    private static void classification() {
        check(scene().occupancies(SIZE).equals(List.of(DesktopScene.Occupancy.OPEN)), "An empty desktop is open");
        var tiny = window(11, 20, 20, 60, 44, true);
        check(scene(tiny).occupancies(SIZE).get(0) == DesktopScene.Occupancy.OPEN, "Tiny widgets are not usable foreground windows");
        var ordinary = window(12, 200, 350, 1000, 900, true);
        check(scene(ordinary).occupancies(SIZE).get(0) == DesktopScene.Occupancy.WINDOWED, "An exposed window top permits ordinary roaming");
        var sideOnly = window(13, 300, 0, 1100, 900, true);
        check(scene(sideOnly).occupancies(SIZE).get(0) == DesktopScene.Occupancy.WINDOWED, "A usable side border counts even without headroom above the title bar");
        check(scene(maximized(), ordinary).occupancies(SIZE).get(0) == DesktopScene.Occupancy.MAXIMIZED, "Work-area coverage hides old platforms without implying full screen");
        check(scene(fullscreen(), ordinary).occupancies(SIZE).get(0) == DesktopScene.Occupancy.FULLSCREEN, "Monitor coverage hides old ordinary windows");
        check(scene(tiny, fullscreen(), ordinary).occupancies(SIZE).get(0) == DesktopScene.Occupancy.FULLSCREEN, "A tiny overlay cannot disguise full-screen coverage");
        check(scene(ordinary, fullscreen()).occupancies(SIZE).get(0) == DesktopScene.Occupancy.WINDOWED, "A usable floating foreground window remains a platform over full screen");
        var nonStandable = window(15, 100, 200, 1200, 940, false);
        check(scene(nonStandable, ordinary).occupancies(SIZE).get(0) == DesktopScene.Occupancy.OPEN, "Fully occluded edges are not foreground platforms");
        var coveredOverlay = window(16, 250, 250, 950, 700, true);
        check(scene(window(17, 100, 100, 1200, 900, false), coveredOverlay, fullscreen()).occupancies(SIZE).get(0)
                == DesktopScene.Occupancy.FULLSCREEN, "Occluded overlays do not mask full-screen occupancy");
        var autoHide = new DesktopScene.Window(HOST, -4, -4, 1604, 1004, true, true);
        check(new DesktopScene(List.of(autoHide), List.of(DISPLAY)).occupancies(SIZE).get(0) == DesktopScene.Occupancy.MAXIMIZED,
                "Native maximization distinguishes auto-hidden taskbars from full screen");
        check(scene(autoHide).occupancies(SIZE).get(0) == DesktopScene.Occupancy.FULLSCREEN,
                "A window covering a reserved taskbar is full screen even when a stale maximize style remains");
        var negative = new DesktopMotion.Area(-1800, -200, -200, 800);
        var sideTaskbar = new DesktopMotion.Area(-1740, -200, -200, 800);
        var negativeMax = window(18, -1740, -200, -200, 800, true);
        var mixed = new DesktopScene(List.of(negativeMax, fullscreen()), List.of(negative, DISPLAY), List.of(sideTaskbar, WORK));
        check(mixed.occupancies(SIZE).equals(List.of(DesktopScene.Occupancy.MAXIMIZED, DesktopScene.Occupancy.FULLSCREEN)),
                "Each display uses its own work area, including negative coordinates and side taskbars");
        check(mixed.displayIndexAt(-1000, 500) == 0 && mixed.displayIndexAt(500, 500) == 1, "Display lookup respects negative origins");
    }

    private static void destinations() {
        DesktopRoaming roaming = new DesktopRoaming(new Random(3));
        var open = scene();
        for (int i = 0; i < 500; i++) {
            var target = roaming.choose(open, List.of(), SIZE, new DesktopRoaming.Context(800, 600, open.occupancies(SIZE), false));
            require(target != null && Math.hypot(target.feetX() - 800, target.feetY() - 600) <= SIZE * 2.6 + .01,
                    "Open desktop targets remain local rather than opposite-screen jumps");
            require(target.feetX() >= SIZE * .5 && target.feetX() <= WORK.right() - SIZE * .5
                    && target.feetY() >= SIZE * DesktopMotion.FOOT_HEIGHT && target.feetY() < WORK.bottom(), "Local drift keeps the avatar inside the work area");
        }
        check(true, "Local destination bounds hold across randomized selections");
        check(roaming.choose(scene(fullscreen()), List.of(), SIZE,
                new DesktopRoaming.Context(800, 500, List.of(DesktopScene.Occupancy.FULLSCREEN), true)) == null,
                "A full-screen display never supplies autonomous destinations");
    }

    private static void openDesktop() {
        DesktopMotion motion = motion(scene(), 5);
        double minimumY = motion.feetY(), maximumY = motion.feetY();
        double stationary = 0, longestStay = 0;
        for (int i = 0; i < 6000; i++) {
            double x = motion.feetX(), y = motion.feetY();
            var pose = step(motion);
            double distance = Math.hypot(motion.feetX() - x, motion.feetY() - y);
            require(!motion.riftTeleporting() && distance <= SIZE * .55 * .1 + .001, "Same-screen local movement is smooth, never a Rift-Step");
            if (distance < .001) stationary += .1;
            else { longestStay = Math.max(longestStay, stationary); stationary = 0; }
            minimumY = Math.min(minimumY, motion.feetY()); maximumY = Math.max(maximumY, motion.feetY());
            require(Float.isFinite(pose.walkPhase()), "Local movement retains a finite walk phase");
        }
        check(longestStay >= 8 && maximumY - minimumY > SIZE, "Open roaming includes long dwell intervals and meaningful vertical travel");
        motion = motion(scene(), 7);
        DesktopActionDirector director = new DesktopActionDirector(fixed());
        boolean quietAction = false;
        for (int i = 0; i < 3000; i++) {
            var movement = motion.advance(.1, !director.holdingPosition(), false, false, -500, -500);
            var pose = director.advance(.1, movement, context(true, DesktopScene.Occupancy.OPEN));
            quietAction |= pose.action().action() == DesktopAction.THINK || pose.action().action() == DesktopAction.LOOK_AROUND;
        }
        check(quietAction, "Free drifting leaves room for natural quiet gestures");
    }

    private static void maximizedDesktop() {
        DesktopMotion motion = motion(scene(window(12, 200, 400, 1100, 900, true)), 8);
        check(motion.standNear(500, 400), "Maximization fixture begins supported by an ordinary window");
        double startX = motion.feetX(), startY = motion.feetY();
        motion.setScene(scene(maximized()));
        var first = step(motion);
        check(!motion.standingOnWindow() && first.action().action() != DesktopAction.VOID_CATCH
                        && Math.hypot(motion.feetX() - startX, motion.feetY() - startY) <= SIZE * .55 * .1 + .001,
                "Maximization releases support through smooth retreat, not falling or teleporting");
        for (int i = 0; i < 120; i++) step(motion);
        double bottom = DesktopRoaming.corner(WORK, SIZE, startX).feetY();
        check(close(motion.feetY(), bottom) && motion.feetX() < 400, "The nearest bottom corner is above the taskbar and outside the content center");
        double still = 0, longest = 0;
        for (int i = 0; i < 3000; i++) {
            if (i % 3 == 0) motion.setScene(scene(maximized()));
            double x = motion.feetX(), y = motion.feetY();
            var pose = step(motion);
            require(!motion.riftTeleporting() && close(motion.feetY(), bottom) && motion.feetX() < 400,
                    "Repeated native-style polls keep maximized movement in the same bottom corner");
            require(Math.hypot(motion.feetX() - x, motion.feetY() - y) <= SIZE * .10 * .1 + .001, "Bottom-edge steps stay slow");
            if (close(x, motion.feetX())) still += .1;
            else { longest = Math.max(longest, still); still = 0; }
            require(!pose.floating(), "A settled bottom-edge companion stands rather than hovering over content");
        }
        check(Math.max(longest, still) >= 15, "Maximized corner visits have long pauses");
    }

    private static void hiddenFullscreen() {
        DesktopMotion motion = motion(scene(), 11);
        for (int i = 0; i < 80; i++) step(motion);
        motion.setScene(scene(fullscreen()));
        DesktopPose frozen = step(motion);
        double x = motion.feetX(), y = motion.feetY();
        for (int i = 0; i < 4000; i++) {
            if (i % 3 == 0) motion.setScene(scene(fullscreen()));
            var pose = step(motion);
            require(close(x, motion.feetX()) && close(y, motion.feetY()) && pose.seconds() == frozen.seconds()
                    && !pose.walking() && !pose.action().active() && !motion.riftTeleporting(), "Hidden full screen freezes simulation time, motion and spatial actions");
        }
        check(true, "Full-screen background suspension remains stable for several simulated minutes");
        motion.setScene(scene());
        for (int i = 0; i < 79; i++) {
            step(motion);
            require(close(x, motion.feetX()) && close(y, motion.feetY()) && !motion.riftTeleporting(), "Exiting full screen does not consume accumulated timers");
        }
        boolean resumed = false;
        for (int i = 0; i < 200; i++) { step(motion); resumed |= !close(x, motion.feetX()) || !close(y, motion.feetY()); }
        check(resumed, "Normal roaming resumes after a fresh observation interval");
    }

    private static void pinnedFullscreen() {
        for (int start : new int[]{300, 1100}) {
            DesktopMotion motion = motion(scene(fullscreen()), 15);
            motion.alwaysOnTop(true);
            motion.moveTo(start, 200);
            var corner = DesktopRoaming.corner(WORK, SIZE, motion.feetX());
            for (int i = 0; i < 150; i++) {
                double x = motion.feetX(), y = motion.feetY();
                step(motion);
                require(Math.hypot(motion.feetX() - x, motion.feetY() - y) <= SIZE * .55 * .1 + .001
                        && !motion.riftTeleporting(), "Pinned full-screen retreat is smooth and silent");
            }
            check(close(motion.feetX(), corner.feetX()) && close(motion.feetY(), corner.feetY()), "Pinned mode chooses the nearest bottom corner on either side");
            DesktopPose pose = null;
            for (int i = 0; i < 3000; i++) { motion.setScene(scene(fullscreen())); pose = step(motion); }
            check(close(motion.feetX(), corner.feetX()) && close(motion.feetY(), corner.feetY())
                    && !pose.floating() && !pose.walking() && pose.seconds() > 200, "Pinned mode remains standing after one retreat while breathing time continues");
        }
    }

    private static void manualPlacement() {
        DesktopMotion motion = motion(scene(), 19);
        motion.beginDrag();
        motion.moveTo(620, 140);
        motion.advance(.1, true, false, false, 0, 0);
        double x = motion.feetX(), y = motion.feetY();
        for (int i = 0; i < 98; i++) {
            step(motion);
            require(close(x, motion.feetX()) && close(y, motion.feetY()), "An unsnapped drag release has at least ten seconds of protection");
        }
        check(true, "Free placement receives a meaningful observation period");
        DesktopMotion released = motion(scene(fullscreen()), 22);
        released.alwaysOnTop(true);
        step(released);
        released.beginDrag();
        released.moveTo(620, 140);
        released.setScene(scene());
        x = released.feetX(); y = released.feetY();
        for (int i = 0; i < 99; i++) {
            step(released);
            require(close(x, released.feetX()) && close(y, released.feetY()), "Exiting full screen on drag release preserves the full manual-placement observation period");
        }
        check(true, "Display-mode changes cannot shorten drag-release protection");
        for (boolean startFullscreen : new boolean[]{false, true}) {
            motion = motion(startFullscreen ? scene(fullscreen()) : scene(), 21);
            motion.alwaysOnTop(true);
            step(motion);
            motion.beginDrag();
            motion.moveTo(620, 140);
            motion.advance(.1, true, false, false, 0, 0);
            if (!startFullscreen) motion.setScene(scene(fullscreen()));
            x = motion.feetX(); y = motion.feetY();
            for (int i = 0; i < 3000; i++) {
                step(motion);
                require(close(x, motion.feetX()) && close(y, motion.feetY()) && !motion.riftTeleporting(), "Manual placement remains pinned for the full-screen session");
            }
            motion.alwaysOnTop(false); step(motion);
            motion.alwaysOnTop(true); step(motion);
            check(close(x, motion.feetX()) && close(y, motion.feetY()), "Placement survives toggling topmost and a recent placement survives entering full screen");
        }
    }

    private static void multipleDisplays() {
        var left = new DesktopMotion.Area(-1600, 0, 0, 1000);
        var leftWork = new DesktopMotion.Area(-1600, 0, 0, 952);
        var occupied = window(30, -1600, 0, 0, 1000, false);
        var mixed = new DesktopScene(List.of(occupied), List.of(left, DISPLAY), List.of(leftWork, WORK));
        DesktopMotion motion = motion(mixed, 23);
        for (int i = 0; i < 8000; i++) {
            step(motion);
            require(motion.feetX() > 0 && !motion.riftTeleporting(), "Open-screen roaming never alternates onto a full-screen monitor");
        }
        check(true, "Mixed-monitor sessions remain on the open display");
        var right = new DesktopMotion.Area(1600, 0, 3200, 1000);
        var barrier = new DesktopScene(List.of(fullscreen()), List.of(left, DISPLAY, right), List.of(leftWork, WORK, right));
        DesktopFocusPolicy policy = new DesktopFocusPolicy();
        policy.scene(barrier, SIZE);
        check(!policy.allowsPath(-800, 500, 2400, 500), "Smooth fallback cannot cross a full-screen monitor between two open monitors");
        check(policy.allowsPath(-800, 500, -300, 700), "Local paths remain available beside a full-screen barrier");
    }

    private static void riftPacing() throws Exception {
        DesktopMotion motion = new DesktopMotion(DISPLAY, SIZE, new Random(31));
        var destination = DesktopMotion.class.getDeclaredField("destination"); destination.setAccessible(true);
        var elapsed = DesktopMotion.class.getDeclaredField("elapsed"); elapsed.setAccessible(true);
        var waitUntil = DesktopMotion.class.getDeclaredField("waitUntil"); waitUntil.setAccessible(true);
        var nextRift = DesktopMotion.class.getDeclaredField("nextRiftAt"); nextRift.setAccessible(true);
        motion.moveTo(0, 100);
        waitUntil.setDouble(motion, 0);
        destination.set(motion, new DesktopRoaming.Destination(1450, 750, null));
        step(motion);
        check(motion.riftTeleporting(), "A genuinely distant same-screen trip still permits Rift-Step");
        double started = elapsed.getDouble(motion), ready = nextRift.getDouble(motion);
        check(ready - started >= 20 && ready - started <= 35, "Rift-Step receives a twenty-to-thirty-five-second cooldown");
        for (int i = 0; i < 12; i++) step(motion);
        check(!motion.riftTeleporting(), "Long-distance Rift-Step completes normally");
        double x = motion.feetX(), y = motion.feetY();
        for (int i = 0; i < 90; i++) { step(motion); require(close(x, motion.feetX()) && close(y, motion.feetY()), "Rift arrival leaves at least ten seconds of actual rest"); }
        destination.set(motion, new DesktopRoaming.Destination(100, 350, null));
        waitUntil.setDouble(motion, 0);
        step(motion);
        check(!motion.riftTeleporting() && Math.hypot(motion.feetX() - x, motion.feetY() - y) <= SIZE * .55 * .1 + .001
                        && (!close(x, motion.feetX()) || !close(y, motion.feetY())), "Cooldown falls back to smooth flight rather than a hard relocation");
        var right = new DesktopMotion.Area(1600, 0, 3200, 1000);
        var two = new DesktopScene(List.of(), List.of(DISPLAY, right));
        motion = motion(two, 33);
        waitUntil.setDouble(motion, 0);
        destination.set(motion, new DesktopRoaming.Destination(2300, 750, null));
        step(motion);
        check(motion.riftTeleporting(), "A permitted cross-display destination can begin a rift");
        x = motion.feetX(); y = motion.feetY();
        motion.setScene(new DesktopScene(List.of(window(40, 1600, 0, 3200, 1000, false)), List.of(DISPLAY, right)));
        for (int i = 0; i < 8; i++) step(motion);
        check(!motion.riftTeleporting() && motion.feetX() < 1600 && Math.hypot(motion.feetX() - x, motion.feetY() - y) < SIZE,
                "A destination entering full screen cancels the pending relocation");
    }

    private static void recoveries() {
        for (var scene : List.of(scene(), scene(maximized()), scene(fullscreen()))) {
            DesktopMotion motion = motion(scene, 37);
            motion.alwaysOnTop(true);
            step(motion);
            motion.recover(WORK);
            check(motion.riftTeleporting(), "Explicit recovery retains its rift entrance in every scene");
            for (int i = 0; i < 8; i++) step(motion);
            double x = motion.feetX(), y = motion.feetY();
            for (int i = 0; i < 90; i++) {
                step(motion);
                require(!motion.riftTeleporting() && close(x, motion.feetX()) && close(y, motion.feetY()), "Recovery rests before applying destination scene rules");
            }
            if (motion.occupancy() != DesktopScene.Occupancy.OPEN) {
                for (int i = 0; i < 400; i++) step(motion);
                check(close(motion.feetY(), DesktopRoaming.corner(WORK, SIZE, x).feetY()), "Recovery subsequently respects maximized or pinned full-screen edges");
            }
        }
        DesktopMotion hidden = motion(scene(fullscreen()), 39);
        hidden.recover(WORK);
        for (int i = 0; i < 8; i++) step(hidden);
        double x = hidden.feetX(), y = hidden.feetY();
        for (int i = 0; i < 1000; i++) step(hidden);
        check(!hidden.riftTeleporting() && close(x, hidden.feetX()) && close(y, hidden.feetY()), "Explicit recovery returns to background suspension when not pinned");
        var right = new DesktopMotion.Area(1600, 0, 3200, 1000);
        var mixed = new DesktopScene(List.of(fullscreen()), List.of(DISPLAY, right));
        hidden = motion(mixed, 41);
        step(hidden);
        hidden.beginDrag();
        hidden.moveTo(600, 140);
        hidden.recover(right);
        var arrival = step(hidden);
        check(hidden.riftTeleporting() && arrival.fx().riftPhase() == DesktopVisualFx.RIFT_ARRIVE,
                "Recovery from a hidden or captured position to an open screen preserves its entrance");
        x = hidden.feetX(); y = hidden.feetY();
        for (int i = 0; i < 90; i++) step(hidden);
        check(close(x, hidden.feetX()) && close(y, hidden.feetY()), "Cross-screen recovery keeps its landing dwell instead of replaying drag release");
    }

    private static void quietActionsAndEffects() {
        check(!DesktopWorldAlertPolicy.shouldNotify(true, false, 100, true, 100), "Minecraft's own foreground full screen suppresses duplicate alerts");
        check(DesktopWorldAlertPolicy.shouldNotify(true, false, 100, true, 200), "An unrelated full-screen foreground app permits a background world alert");
        check(DesktopWorldAlertPolicy.shouldNotify(true, false, 100, false, 100), "Windowed Minecraft retains desktop world alerts");
        check(!DesktopWorldAlertPolicy.shouldNotify(false, false, 100, false, 200)
                        && !DesktopWorldAlertPolicy.shouldNotify(true, true, 100, false, 200), "Hidden sessions and crossing transitions do not reveal alerts");
        DesktopActionDirector director = new DesktopActionDirector(fixed());
        var fullscreen = context(true, DesktopScene.Occupancy.FULLSCREEN);
        for (int i = 0; i < 6000; i++) {
            var pose = director.advance(.1, DesktopPose.IDLE, fullscreen);
            require(!pose.action().active(), "Full screen never schedules idle performances, seating or anomalies");
        }
        check(director.headPat(200) == DesktopAction.HEAD_PAT, "Gentle touch remains available in pinned full screen");
        check(director.advance(.1, DesktopPose.IDLE, fullscreen).action().action() == DesktopAction.HEAD_PAT, "Full-screen touch is animated");
        director.reactToWorldAlert();
        check(director.advance(.1, DesktopPose.IDLE, fullscreen).action().action() == DesktopAction.WORLD_ALERT, "A permitted emergency alert can still react without roaming");
        var disabled = context(false, DesktopScene.Occupancy.FULLSCREEN);
        check(!director.advance(.1, DesktopPose.IDLE, disabled).action().active(), "Occlusion discards unfinished alert and contact actions");
        for (int i = 0; i < 60; i++) require(!director.advance(.1, DesktopPose.IDLE, context(true, DesktopScene.Occupancy.OPEN)).action().active(), "Resuming does not replay hidden actions");
        director = new DesktopActionDirector(fixed());
        for (int i = 0; i < 6000; i++) {
            DesktopAction action = director.advance(.1, DesktopPose.IDLE, context(true, DesktopScene.Occupancy.MAXIMIZED)).action().action();
            require(action == DesktopAction.NONE || action == DesktopAction.THINK || action == DesktopAction.LOOK_AROUND, "Maximized work permits only unobtrusive idle actions");
        }
        DesktopFxDirector fx = new DesktopFxDirector(fixed(), () -> 2);
        fx.notifyChatTopic("boundary"); fx.notifyPoke(); fx.notifyPoke(); fx.notifyPoke(); fx.notifyExternalObservation();
        check(fx.quiet(DesktopPose.IDLE).fx().equals(DesktopVisualFx.NONE) && !fx.consumeDismissGesture(), "Quiet mode clears queued flashes, arcs and holograms");
        var resumed = fx.apply(.1, DesktopPose.IDLE, 0, 0, 0, false, false);
        check(resumed.fx().glitchIntensity() == 0 && resumed.fx().electricArc() == 0 && resumed.fx().hologramAlpha() == 0,
                "Leaving quiet mode does not replay queued effects");
    }

    private static DesktopScene scene(DesktopScene.Window... windows) { return new DesktopScene(List.of(windows), List.of(DISPLAY), List.of(WORK)); }
    private static DesktopScene.Window maximized() { return new DesktopScene.Window(HOST, 0, 0, 1600, 952, true, true); }
    private static DesktopScene.Window fullscreen() { return new DesktopScene.Window(HOST, 0, 0, 1600, 1000, false); }
    private static DesktopScene.Window window(long handle, int left, int top, int right, int bottom, boolean standable) {
        return new DesktopScene.Window(new DesktopScene.WindowId(handle, 1), left, top, right, bottom, standable);
    }
    private static DesktopMotion motion(DesktopScene scene, int seed) {
        DesktopMotion motion = new DesktopMotion(DISPLAY, SIZE, new Random(seed));
        motion.setScene(scene);
        return motion;
    }
    private static DesktopPose step(DesktopMotion motion) { return motion.advance(.1, true, false, false, -500, -500); }
    private static DesktopBehaviorContext context(boolean enabled, DesktopScene.Occupancy occupancy) {
        return new DesktopBehaviorContext(enabled, null, false, false, false, false, false, occupancy);
    }
    private static Random fixed() { return new Random(0) {
        @Override public double nextDouble() { return 0; }
        @Override public int nextInt(int bound) { return 0; }
    }; }
    private static boolean close(double a, double b) { return Math.abs(a - b) < 1e-6; }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void check(boolean condition, String message) { require(condition, message); checks++; }
}
