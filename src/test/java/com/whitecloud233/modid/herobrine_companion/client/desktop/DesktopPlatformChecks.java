package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.List;
import java.util.Random;

public final class DesktopPlatformChecks {
    private static int checks;
    private static final DesktopScene.WindowId WINDOW = new DesktopScene.WindowId(100, 7);
    private static final DesktopMotion.Area DISPLAY = new DesktopMotion.Area(0, 0, 1600, 1000);

    public static void main(String[] args) {
        occlusion();
        attachments();
        freeMovement();
        supportChanges();
        characterResize();
        System.out.println("DesktopPlatformChecks: " + checks + " checks passed");
    }

    private static void occlusion() {
        var behind = new DesktopScene.Window(WINDOW, 100, 400, 900, 800, true);
        var above = new DesktopScene.Window(new DesktopScene.WindowId(200, 8), 300, 350, 600, 600, true);
        var platforms = DesktopPlatforms.visible(new DesktopScene(List.of(above, behind), List.of(DISPLAY)), 40);
        var exposed = platforms.stream().filter(platform -> platform.window().equals(WINDOW)).toList();
        check(exposed.size() == 2 && exposed.get(0).left() == 100 && exposed.get(0).right() == 300
                && exposed.get(1).left() == 600 && exposed.get(1).right() == 900, "Higher windows occlude only the covered edge span");
        var hidden = new DesktopScene.Window(new DesktopScene.WindowId(300, 9), 0, 0, 1000, 900, false);
        check(DesktopPlatforms.visible(new DesktopScene(List.of(hidden, behind), List.of(DISPLAY)), 40).isEmpty(), "Non-standable windows still occlude lower windows");
        var belowEdge = new DesktopScene.Window(new DesktopScene.WindowId(400, 9), 0, 410, 1000, 900, false);
        check(DesktopPlatforms.visible(new DesktopScene(List.of(belowEdge, behind), List.of(DISPLAY)), 40).size() == 1, "Occluder below an edge does not remove it");
        var upper = new DesktopScene.Platform(WINDOW, 0, 800, 200, 0, 800);
        var lower = new DesktopScene.Platform(new DesktopScene.WindowId(200, 8), 0, 800, 400, 0, 800);
        check(DesktopSupport.landing(List.of(lower, upper), 300, 100, 300, 500, 20).equals(upper), "Swept downward motion lands on the first crossed platform");
        check(DesktopSupport.landing(List.of(upper), 300, 500, 300, 100, 20) == null, "Upward movement is not trapped under a window edge");
        check(DesktopSupport.landing(List.of(upper, lower), 300, 200, 300, 450, 20).equals(lower),
                "Leaving a platform does not immediately reattach to the same starting edge");
    }

    private static void attachments() {
        DesktopSupport support = new DesktopSupport();
        var first = new DesktopScene.Platform(WINDOW, 100, 900, 400, 100, 900);
        support.attach(first, 500);
        var moved = new DesktopScene.Platform(WINDOW, 200, 1000, 320, 200, 1000);
        var contact = support.follow(List.of(moved), 20);
        check(contact != null && contact.feetX() == 600 && contact.feetY() == 320, "Standing character follows window movement");
        var resized = new DesktopScene.Platform(WINDOW, 200, 600, 350, 200, 600);
        contact = support.follow(List.of(resized), 20);
        check(contact != null && contact.feetX() == 400, "Window resize preserves relative standing position");
        var reusedHandle = new DesktopScene.Platform(new DesktopScene.WindowId(100, 99), 200, 600, 350, 200, 600);
        check(support.follow(List.of(reusedHandle), 20) == null && !support.attached(), "A reused HWND in a different process is not the old platform");
        support.attach(first, 500);
        check(!support.walkTo(899, 20), "Character may walk off a window edge without being clamped");
        support.attach(first, 500);
        check(support.follow(List.of(new DesktopScene.Platform(WINDOW, 600, 900, 400, 100, 900)), 20) == null,
                "Occlusion under the feet detaches the character");
    }

    private static void freeMovement() {
        var left = new DesktopMotion.Area(-1600, -200, 0, 800);
        var right = new DesktopMotion.Area(0, 0, 1920, 1080);
        var scene = new DesktopScene(List.of(), List.of(left, right));
        DesktopRoaming roaming = new DesktopRoaming(new Random(3));
        var a = roaming.choose(scene, List.of(), 200);
        var b = roaming.choose(scene, List.of(), 200);
        check(a.feetX() < 0 && b.feetX() > 0, "Roaming destinations visit all displays, not only the current monitor");
        DesktopMotion motion = new DesktopMotion(left, 200, new Random(3));
        motion.setScene(scene);
        motion.moveTo(2600, -500);
        check(motion.x() == 2600 && motion.y() == -500, "Dragging can place the character outside work areas without clipping");
        motion.advance(.1, false, false, false, 0, 0);
        check(motion.x() == 2600 && motion.y() == -500, "Disabled roaming does not pull explicit placement back");
        motion.recover(right);
        int startY = motion.y();
        boolean leftVisited = false, rightVisited = false, verticalMovement = false;
        for (int tick = 0; tick < 10_000; tick++) {
            var pose = motion.advance(.1, true, false, false, 300, 200);
            leftVisited |= motion.feetX() < 0;
            rightVisited |= motion.feetX() > 200;
            verticalMovement |= Math.abs(motion.y() - startY) > 100;
            if (!Float.isFinite(pose.walkPhase())) throw new AssertionError("Non-finite walk phase");
        }
        check(leftVisited && rightVisited && verticalMovement, "Autonomous motion traverses both displays and vertical desktop space");
        motion.moveTo(-900, -80);
        motion.setScene(new DesktopScene(List.of(), List.of(right)));
        check(motion.x() == -900 && motion.y() == -80, "Display changes do not silently clip position");
        motion.recover(right);
        check(motion.x() >= 0 && motion.y() >= 0, "Explicit recovery remains available after display removal");
    }

    private static void supportChanges() {
        DesktopMotion motion = new DesktopMotion(DISPLAY, 200, new Random(8));
        var window = new DesktopScene.Window(WINDOW, 200, 450, 1000, 900, true);
        motion.setScene(new DesktopScene(List.of(window), List.of(DISPLAY)));
        check(motion.standNear(500, 450), "Manual stand command finds an exposed window edge");
        check(motion.standingOnWindow() && Math.abs(motion.feetY() - 450) < .01, "Feet align with the window top rather than canvas bottom");
        var moved = new DesktopScene.Window(WINDOW, 300, 350, 1100, 850, true);
        motion.setScene(new DesktopScene(List.of(moved), List.of(DISPLAY)));
        motion.advance(.05, false, false, true, 0, 0);
        check(Math.abs(motion.feetX() - 600) < .01 && Math.abs(motion.feetY() - 350) < .01,
                "Window following remains active while chatting and roaming is disabled");
        motion.setScene(new DesktopScene(List.of(), List.of(DISPLAY)));
        var falling = motion.advance(.1, true, false, false, 0, 0);
        check(!motion.standingOnWindow() && falling.floating(), "Closed/minimized window releases support and enters floating motion");
        motion.setScene(new DesktopScene(List.of(window), List.of(DISPLAY)));
        motion.moveTo(500 - 100, 450 - 186 - 5);
        motion.advance(.01, false, true, false, 500, 450);
        motion.advance(.01, false, false, false, 500, 450);
        check(motion.standingOnWindow(), "Dropping the character near a window edge attaches it");
        motion.beginDrag();
        motion.moveTo(600 - 100, 450 - 186 - 3);
        motion.advance(.01, false, false, false, 600, 450);
        check(motion.standingOnWindow(), "A drag and release within one native pump iteration still attaches");
        check(!new DesktopMotion(DISPLAY, 200).standNear(1, 1), "No-window command fails without inventing a platform");
    }

    private static void characterResize() {
        DesktopMotion motion = new DesktopMotion(DISPLAY, 192, new Random(8));
        var window = new DesktopScene.Window(WINDOW, 200, 450, 1000, 900, true);
        motion.setScene(new DesktopScene(List.of(window), List.of(DISPLAY)));
        check(motion.standNear(500, 450), "Resize fixture stands on a window");
        motion.resize(512);
        check(motion.standingOnWindow() && Math.abs(motion.feetX() - 500) < .01 && Math.abs(motion.feetY() - 450) < .01,
                "Enlarging preserves support and the exact standing position");
        var narrow = new DesktopScene.Window(WINDOW, 460, 450, 540, 900, true);
        motion.resize(192);
        motion.setScene(new DesktopScene(List.of(narrow), List.of(DISPLAY)));
        check(motion.standNear(500, 450), "Small character fits a narrow window edge");
        motion.resize(512);
        check(!motion.standingOnWindow(), "Enlarging detaches when the edge no longer fits the feet");
        motion.resize(192);
        check(motion.standNear(500, 450), "Shrinking recalculates platforms even when window geometry is unchanged");
    }

    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
