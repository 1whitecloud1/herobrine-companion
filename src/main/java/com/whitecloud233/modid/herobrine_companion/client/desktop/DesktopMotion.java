package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopActionState;

import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;

public final class DesktopMotion {
    public record Area(int left, int top, int right, int bottom) {
        public Area {
            if (right <= left || bottom <= top) throw new IllegalArgumentException("Empty desktop area");
        }

        public int clampX(int x, int size) { return Math.max(left, Math.min(Math.max(left, right - size), x)); }
        public int clampY(int y, int size) { return Math.max(top, Math.min(Math.max(top, bottom - size), y)); }
    }

    public static final double FOOT_HEIGHT = .93;
    public static final double FOOT_HALF_WIDTH = .10;
    private int size;
    private final DesktopRoaming roaming;
    private final RandomGenerator random;
    private final DesktopFocusPolicy focus = new DesktopFocusPolicy();
    private final DesktopWindowTraversal traversal;
    private final DesktopSupport support = new DesktopSupport();
    private final DesktopRiftTeleport rift = new DesktopRiftTeleport();
    private DesktopScene scene;
    private List<DesktopScene.Platform> platforms = List.of();
    private DesktopRoaming.Destination destination;
    private double x;
    private double y;
    private double elapsed;
    private double distance;
    private double waitUntil;
    private double leavePlatformAt;
    private double fallUntil;
    private double dropFloor = Double.NaN, floorLandedAt = Double.NEGATIVE_INFINITY;
    private double verticalSpeed;
    private double dodgeStarted, dodgeUntil, dodgeFromX, dodgeToX;
    private int direction = -1;
    private float facing;
    private boolean wasDragging;
    private boolean landedPulse;
    private boolean alwaysOnTop;
    private boolean edgeSettled;
    private boolean recovering;
    private double nextRiftAt;
    private double nextDisplayAt;
    private DesktopFocusPolicy.Frame focusFrame;

    public DesktopMotion(Area area, int size) { this(area, size, new Random()); }

    public DesktopMotion(Area area, int size, RandomGenerator random) {
        if (size < 1 || size > 1024) throw new IllegalArgumentException("Invalid desktop character size");
        this.size = size;
        this.random = random;
        roaming = new DesktopRoaming(random);
        traversal = new DesktopWindowTraversal(random);
        scene = new DesktopScene(List.of(), List.of(area));
        focus.scene(scene, size);
        snapToCenter(area);
        waitUntil = 1.5;
        nextDisplayAt = between(45, 75);
    }

    public void setScene(DesktopScene next) {
        if (scene == next) return;
        scene = next;
        focus.scene(next, size);
        platforms = DesktopPlatforms.visible(next, Math.max(8, (int) Math.ceil(size * FOOT_HALF_WIDTH * 2)));
        DesktopRoaming.Destination tracked = destination != null ? destination : rift.pendingTarget();
        if (tracked != null && tracked.platform() != null) {
            var previous = tracked.platform();
            double ratio = (tracked.feetX() - previous.frameLeft()) / ((double) previous.frameRight() - previous.frameLeft());
            DesktopRoaming.Destination updated = null;
            for (var platform : platforms) {
                double feet = platform.frameLeft() + ratio * ((double) platform.frameRight() - platform.frameLeft());
                if (platform.window().equals(previous.window()) && platform.supports(feet, halfWidth())) {
                    updated = new DesktopRoaming.Destination(feet, platform.top(), platform);
                    break;
                }
            }
            if (destination != null) destination = updated;
            else rift.updateTarget(updated);
        }
        if (destination != null) {
            var targetOccupancy = focus.at(destination.feetX(), destination.feetY());
            if ((targetOccupancy == DesktopScene.Occupancy.FULLSCREEN || targetOccupancy == DesktopScene.Occupancy.MAXIMIZED)
                    && targetOccupancy != occupancy()) destination = null;
        }
        if (rift.pendingTarget() != null && !focus.allowsRift(feetX(), feetY(), rift.pendingTarget())) rift.cancel();
    }

    public void alwaysOnTop(boolean value) { alwaysOnTop = value; }
    public DesktopScene.Occupancy occupancy() { return focus.at(feetX(), feetY()); }
    public DesktopScene.Occupancy occupancyAt(double screenX, double screenY) { return focus.at(screenX, screenY); }
    public boolean fullscreen() { return occupancy() == DesktopScene.Occupancy.FULLSCREEN; }
    public boolean hiddenByFullscreen() { return fullscreen() && !alwaysOnTop; }

    public DesktopPose advance(double deltaSeconds, boolean walkingEnabled, boolean dragging,
                               boolean chatting, int cursorX, int cursorY) {
        return advance(deltaSeconds, walkingEnabled, dragging, chatting, cursorX, cursorY, 0);
    }

    public DesktopPose advance(double deltaSeconds, boolean walkingEnabled, boolean dragging,
                               boolean chatting, int cursorX, int cursorY, int seatedOffset) {
        double dt = Double.isFinite(deltaSeconds) ? Math.max(0, Math.min(.1, deltaSeconds)) : 0;
        if (wasDragging && !dragging) {
            waitUntil = elapsed + between(10, 16);
            focus.placed(feetX(), feetY(), waitUntil);
        }
        focusFrame = focus.observe(feetX(), feetY(), alwaysOnTop, elapsed);
        updateFocus();
        if (!support.attached() && !dragging && seatedOffset != 0) unseat(seatedOffset);
        if (focusFrame.hidden() && !dragging && !recovering) {
            wasDragging = false;
            return new DesktopPose(elapsed, 0, false, facing, 0, 0, false);
        }
        elapsed += dt;
        var previousWindow = support.window();
        if (dragging) {
            cancelMovement();
        } else if (!focusFrame.restricted()) {
            DesktopSupport.Contact contact = support.follow(platforms, halfWidth());
            if (contact != null) setFeet(contact.feetX(), contact.feetY());
            else if (previousWindow != null && !traversal.recoverOcclusion(scene, platforms, previousWindow,
                    feetX(), feetY(), seatedOffset, size, elapsed)) {
                unseat(seatedOffset);
                beginFall();
            }
            if (wasDragging) {
                var nearest = DesktopSupport.nearby(platforms, feetX(), feetY(), halfWidth(), Math.max(8, size * .12));
                if (nearest != null) attach(nearest, feetX());
            }
        }
        wasDragging = dragging;
        double beforeX = x;
        double beforeY = y;
        boolean canMove = walkingEnabled && !dragging && !chatting;
        if (support.attached() && !canMove) leavePlatformAt += dt;
        DesktopActionState motionAction = DesktopActionState.NONE;
        if (!dragging && dodgeUntil > 0) {
            double t = Math.max(0, Math.min(1, (elapsed - dodgeStarted) / (dodgeUntil - dodgeStarted)));
            x = dodgeFromX + (dodgeToX - dodgeFromX) * t * t * (3 - 2 * t);
            if (t >= 1) dodgeUntil = 0;
        } else if (!dragging && rift.active()) {
            advanceRift(canMove || recovering || rift.evading());
        } else if (!dragging && focusFrame.restricted()) {
            if (canMove) moveAlongEdge(dt);
        } else if (!dragging) {
            if (canMove && !dropping() && fallUntil <= elapsed && elapsed >= waitUntil && !traversal.active()
                    && (destination == null || destination.platform() == null)
                    && traversal.choose(scene, platforms, support.surface(), feetX(), feetY(), direction, size, elapsed)) {
                support.detach();
                destination = null;
            }
            var encounter = traversal.advance(scene, platforms, feetX(), feetY(), size, elapsed);
            if (encounter != null) {
                double fromX = feetX(), fromY = feetY();
                setFeet(encounter.feetX(), encounter.feetY());
                motionAction = encounter.action();
                var landed = encounter.landing();
                if (landed == null && motionAction.action() == DesktopAction.WINDOW_JUMP)
                    landed = DesktopSupport.landing(platforms, fromX, fromY, feetX(), feetY(), halfWidth());
                if (landed != null) {
                    double t = feetY() == fromY ? 1 : (landed.top() - fromY) / (feetY() - fromY);
                    attach(landed, fromX + (feetX() - fromX) * t);
                    motionAction = DesktopActionState.NONE;
                } else if (encounter.lostSupport()) beginFall();
                else {
                    fallUntil = 0;
                    waitUntil = elapsed + 1.5;
                }
            } else if (Double.isFinite(dropFloor) || fallUntil > elapsed) fall(dt);
            else if (canMove) {
                if (support.attached()) walkSurface(dt);
                else fly(dt);
            }
        }
        double traveled = Math.hypot(x - beforeX, y - beforeY);
        if (!rift.active()) {
            if (x - beforeX > .01) direction = 1;
            else if (x - beforeX < -.01) direction = -1;
        }
        boolean moving = traveled > .01;
        distance += traveled;
        float targetFacing = moving ? direction * 55F : 0;
        if (motionAction.action().peekSide() != 0) targetFacing = -motionAction.action().peekSide() * 22F;
        else if (motionAction.action() == DesktopAction.LOOK_DOWN) targetFacing = direction * 32F;
        if (rift.active()) targetFacing = rift.targetFacing(elapsed);
        facing += (targetFacing - facing) * (float) Math.min(1, dt * (rift.active() ? 14 : 6));
        float lookYaw = clamp((cursorX - (float) feetX()) / size * 35, -35, 35);
        float lookPitch = clamp((cursorY - (float) y - size * .28F) / size * 30, -25, 25);
        float phase = rift.active() && rift.stepping(elapsed)
                ? rift.walkPhase(elapsed)
                : Math.min(Math.nextDown(1F), (float) (distance / (size * .3) % 1.0));
        boolean onBottomEdge = focusFrame.restricted() && edgeSettled;
        boolean walkAnim = (moving && (support.attached() || onBottomEdge)) || (rift.active() && rift.stepping(elapsed));
        boolean floorLanding = isFloorLanding();
        if (floorLanding) motionAction = new DesktopActionState(DesktopAction.LAND, (float) ((elapsed - floorLandedAt) / DesktopAction.LAND.duration()));
        DesktopPose pose = new DesktopPose(elapsed, phase, walkAnim, facing, lookYaw, lookPitch, dragging)
                .floating(!floorLanding && !support.attached() && !onBottomEdge && !(fullscreen() && !moving)
                        && motionAction.action().peekSide() == 0 && !dragging && !rift.active()).action(motionAction);
        return pose.fx(rift.applyFx(pose.fx(), elapsed));
    }

    private void updateFocus() {
        if (!focusFrame.changed()) return;
        if (focusFrame.restricted()) {
            clearDrop();
            boolean preserveArrival = recovering && rift.active();
            support.detach();
            traversal.cancel();
            dodgeUntil = fallUntil = verticalSpeed = 0;
            destination = null;
            landedPulse = false;
            edgeSettled = false;
            if (!preserveArrival) { rift.cancel(); recovering = false; }
            if (!focusFrame.manuallyPlaced() && !preserveArrival) waitUntil = elapsed;
        } else if (focusFrame.resuming()) {
            if (recovering && rift.active()) return;
            cancelMovement();
            edgeSettled = false;
            if (!focusFrame.manuallyPlaced()) waitUntil = elapsed + between(8, 16);
            nextRiftAt = Math.max(nextRiftAt, elapsed + between(20, 35));
            nextDisplayAt = elapsed + between(45, 75);
        }
    }

    private void moveAlongEdge(double dt) {
        if (focusFrame.manuallyPlaced() || focusFrame.hidden() || elapsed < waitUntil) return;
        if (focusFrame.occupancy() == DesktopScene.Occupancy.FULLSCREEN && edgeSettled) return;
        if (destination == null) destination = edgeSettled
                ? chooseDestination(false) : DesktopRoaming.corner(focusFrame.workArea(), size, feetX());
        if (destination == null) return;
        double dx = destination.feetX() - feetX(), dy = destination.feetY() - feetY();
        double remaining = Math.hypot(dx, dy);
        double amount = Math.min(remaining, size * (edgeSettled ? .10 : .55) * dt);
        if (remaining > .01) setFeet(feetX() + dx / remaining * amount, feetY() + dy / remaining * amount);
        if (remaining <= amount + .01) {
            setFeet(destination.feetX(), destination.feetY());
            destination = null;
            edgeSettled = true;
            waitUntil = elapsed + between(15, 35);
        }
    }

    private DesktopRoaming.Destination chooseDestination(boolean allowCrossDisplay) {
        boolean cross = allowCrossDisplay && elapsed >= nextDisplayAt;
        var target = roaming.choose(scene, platforms, size, new DesktopRoaming.Context(feetX(), feetY(), focus.occupancies(), cross));
        if (cross) nextDisplayAt = elapsed + between(45, 75);
        if (target != null && !focus.allowsPath(feetX(), feetY(), target.feetX(), target.feetY())
                && (elapsed < nextRiftAt || !focus.allowsRift(feetX(), feetY(), target))) {
            target = roaming.choose(scene, platforms, size, new DesktopRoaming.Context(feetX(), feetY(), focus.occupancies(), false));
            if (target != null && !focus.allowsPath(feetX(), feetY(), target.feetX(), target.feetY())) return null;
        }
        return target;
    }

    private void walkSurface(double dt) {
        if (elapsed >= leavePlatformAt) {
            support.detach();
            destination = chooseDestination(true);
            fly(dt);
            return;
        }
        if (elapsed < waitUntil || elapsed % 12 >= 7) return;
        double nextFeet = feetX() + direction * size * .15 * dt;
        x += direction * size * .15 * dt;
        if (!support.walkTo(nextFeet, halfWidth())) beginFall(false);
    }

    private void fly(double dt) {
        if (elapsed < waitUntil) return;
        if (destination == null) destination = chooseDestination(true);
        if (destination == null) { waitUntil = elapsed + between(8, 16); return; }
        double fromX = feetX(), fromY = feetY();
        double dx = destination.feetX() - fromX, dy = destination.feetY() - fromY;
        double remaining = Math.hypot(dx, dy);
        Area display = scene.displays().get(scene.displayIndexAt(fromX, fromY));
        double riftDistance = Math.max(size * 3.5, (display.right() - (double) display.left()) * .55);
        if (elapsed >= nextRiftAt && focus.allowsRift(fromX, fromY, destination)
                && (remaining > riftDistance || crossDisplay(fromX, fromY, destination.feetX(), destination.feetY()))) {
            rift.start(elapsed, destination, fromX, direction);
            nextRiftAt = elapsed + between(20, 35);
            direction = rift.side() >= 0 ? 1 : -1;
            destination = null;
            return;
        }
        if (!focus.allowsPath(fromX, fromY, destination.feetX(), destination.feetY())) {
            destination = null;
            waitUntil = elapsed + between(8, 16);
            return;
        }
        double amount = Math.min(remaining, size * .55 * dt);
        double nextX = remaining < .01 ? destination.feetX() : fromX + dx / remaining * amount;
        double nextY = remaining < .01 ? destination.feetY() : fromY + dy / remaining * amount;
        var landed = DesktopSupport.landing(platforms, fromX, fromY, nextX, nextY, halfWidth());
        if (landed != null) {
            double t = (landed.top() - fromY) / (nextY - fromY);
            attach(landed, fromX + (nextX - fromX) * t);
            return;
        }
        setFeet(nextX, nextY);
        if (remaining <= amount + .01) {
            var target = destination.platform();
            destination = null;
            if (target != null && target.supports(nextX, halfWidth())) attach(target, nextX);
            else waitUntil = elapsed + between(8, 16);
        }
    }

    private void advanceRift(boolean canMove) {
        if (!canMove && !rift.inArrivalPhase(elapsed)) {
            rift.cancel();
            waitUntil = elapsed + between(8, 16);
            return;
        }
        if (rift.shouldRelocate(elapsed)) {
            DesktopRoaming.Destination dest = rift.consumeTarget();
            if (dest == null || !focus.allowsRift(feetX(), feetY(), dest)) {
                rift.cancel();
                waitUntil = elapsed + between(8, 16);
                return;
            }
            double destFeetX = dest.feetX();
            var target = dest.platform();
            if (target != null && target.supports(destFeetX, halfWidth())) {
                attach(target, destFeetX);
            } else {
                setFeet(destFeetX, dest.feetY());
                support.detach();
                landedPulse = true;
            }
            direction = rift.side() >= 0 ? 1 : -1;
        }
        if (rift.advanceCheckFinished(elapsed)) {
            recovering = false;
            waitUntil = elapsed + between(10, 18);
            leavePlatformAt = Math.max(leavePlatformAt, waitUntil + 10);
            nextDisplayAt = Math.max(nextDisplayAt, elapsed + between(45, 75));
        }
    }

    private boolean crossDisplay(double fromX, double fromY, double toX, double toY) {
        return scene.displayIndexAt(fromX, fromY) != scene.displayIndexAt(toX, toY);
    }

    /** Explicit drops fall to the first exposed support, never through the current work area floor. */
    public double releaseHeight() {
        var area = scene.workAreas().get(scene.displayIndexAt(feetX(), feetY()));
        if (fullscreen() || occupancy() == DesktopScene.Occupancy.MAXIMIZED || feetX() < area.left() || feetX() >= area.right()) return 0;
        double floor = area.bottom() - size * (1 - FOOT_HEIGHT);
        var platform = DesktopSupport.landing(platforms, feetX(), feetY(), feetX(), floor, halfWidth());
        double height = (platform == null ? floor : platform.top()) - feetY();
        if (height >= DesktopDragMood.HIGH_DROP) { dropFloor = floor; verticalSpeed = 0; }
        return Math.max(0, height);
    }

    private void fall(double dt) {
        double fromX = feetX(), fromY = feetY();
        verticalSpeed = Math.min(size * 1.5, verticalSpeed + size * 3 * dt);
        double nextY = fromY + verticalSpeed * dt;
        var landed = DesktopSupport.landing(platforms, fromX, fromY, fromX, nextY, halfWidth());
        if (landed != null) { attach(landed, fromX); return; }
        if (Double.isFinite(dropFloor) && nextY >= dropFloor) {
            setFeet(fromX, dropFloor);
            dropFloor = Double.NaN;
            verticalSpeed = fallUntil = 0;
            landedPulse = true;
            floorLandedAt = elapsed;
            waitUntil = elapsed + 10;
        } else setFeet(fromX, nextY);
    }

    private void beginFall() {
        beginFall(true);
    }

    private void beginFall(boolean lostWindow) {
        if (lostWindow) traversal.supportLost(elapsed);
        else traversal.cancel();
        fallUntil = elapsed + .65;
        verticalSpeed = 0;
        destination = null;
        waitUntil = elapsed + .65;
    }

    private void attach(DesktopScene.Platform platform, double feetX) {
        traversal.cancel();
        clearDrop();
        support.attach(platform, feetX);
        setFeet(feetX, platform.top());
        destination = null;
        fallUntil = 0;
        verticalSpeed = 0;
        waitUntil = elapsed + 1;
        leavePlatformAt = elapsed + 10;
        landedPulse = true;
    }

    public boolean standNear(int cursorX, int cursorY) {
        DesktopScene.Platform nearest = null;
        double best = Double.POSITIVE_INFINITY;
        double landingX = 0;
        for (var platform : platforms) {
            double feet = Math.max(platform.left() + halfWidth(), Math.min(platform.right() - halfWidth(), cursorX));
            double score = Math.hypot(feet - cursorX, platform.top() - (double) cursorY);
            if (platform.supports(feet, halfWidth()) && score < best) { nearest = platform; best = score; landingX = feet; }
        }
        if (nearest == null) return false;
        attach(nearest, landingX);
        return true;
    }

    public boolean evadeWithRift() {
        if (rift.active()) return false;
        var area = scene.workAreas().get(scene.displayIndexAt(feetX(), feetY()));
        int margin = Math.max(8, size / 10);
        int left = area.clampX(area.left() + margin, size), right = area.clampX(area.right() - size - margin, size);
        int toX = Math.abs(x - left) > Math.abs(x - right) ? left : right;
        if (Math.abs(toX - x) < size * .5 || area.bottom() - area.top() < size) return false;
        double toFeetX = toX + size * .5;
        double toFeetY = area.clampY(y(), size) + size * FOOT_HEIGHT;
        var perch = support.surface();
        if (perch == null || !perch.supports(toFeetX, halfWidth()) || Math.abs(perch.top() - toFeetY) > 1) perch = null;
        var target = new DesktopRoaming.Destination(toFeetX, toFeetY, perch);
        if (!focus.allowsRift(feetX(), feetY(), target)) return false;
        cancelMovement();
        rift.evade(elapsed, target, feetX(), direction);
        nextRiftAt = elapsed + between(20, 35);
        return true;
    }

    public void beginDrag() {
        wasDragging = true;
        focus.clearPlacement();
        cancelMovement();
    }

    /** Explicit placement is never clipped to a monitor, work area or window. */
    public void moveTo(int x, int y) {
        this.x = x;
        this.y = y;
        cancelMovement();
        edgeSettled = false;
        waitUntil = elapsed + between(10, 16);
    }

    public boolean dropping() { return Double.isFinite(dropFloor); }
    private boolean isFloorLanding() { return elapsed - floorLandedAt < DesktopAction.LAND.duration(); }
    private void clearDrop() { dropFloor = Double.NaN; floorLandedAt = Double.NEGATIVE_INFINITY; }

    private void cancelMovement() {
        clearDrop();
        support.detach();
        traversal.cancel();
        dodgeUntil = 0;
        destination = null;
        fallUntil = verticalSpeed = 0;
        rift.cancel();
        recovering = false;
    }

    /** A short eased displacement; pointer recognition and animation scheduling live elsewhere. */
    public void dodge(int side) {
        if (side != -1 && side != 1) throw new IllegalArgumentException("Invalid dodge direction");
        if (fullscreen()) return;
        clearDrop();
        support.detach();
        traversal.cancel();
        rift.cancel();
        destination = null;
        fallUntil = 0;
        verticalSpeed = 0;
        dodgeFromX = x;
        dodgeToX = x + side * size * .28;
        var area = scene.workAreas().get(scene.displayIndexAt(feetX(), feetY()));
        if (x >= area.left() && x + size <= area.right())
            dodgeToX = Math.max(area.left(), Math.min(area.right() - size, dodgeToX));
        dodgeStarted = elapsed;
        dodgeUntil = elapsed + .18;
        waitUntil = elapsed + 1.5;
    }

    /** Keeps a seated torso in place without cancelling an already scheduled support-loss reaction. */
    public void unseat(int offsetY) { y += offsetY; }

    public void suspendSpatialInteractions() {
        clearDrop();
        traversal.cancel();
        dodgeUntil = 0;
        destination = null;
        fallUntil = verticalSpeed = 0;
        rift.cancel();
        recovering = false;
    }

    public void setArea(Area area) { setScene(new DesktopScene(scene.windows(), List.of(area))); }

    public void recover(Area display) {
        snapToCenter(display);
        wasDragging = false;
        focus.clearPlacement();
        recovering = true;
        edgeSettled = false;
        nextRiftAt = elapsed + between(20, 35);
        nextDisplayAt = elapsed + between(45, 75);
        rift.startArrival(elapsed, direction);
        landedPulse = true;
    }

    private void snapToCenter(Area display) {
        moveTo(display.clampX(display.left() + (int) (((long) display.right() - display.left() - size) / 2), size),
                display.clampY(display.top() + (int) (((long) display.bottom() - display.top() - size) / 2), size));
    }

    public boolean closeRift() { return rift.closeSeam(elapsed); }
    public boolean riftTeleporting() { return rift.active(); }
    public boolean consumeLandedPulse() {
        boolean result = landedPulse;
        landedPulse = false;
        return result;
    }

    public void resize(int nextSize) {
        if (nextSize < 1 || nextSize > 1024) throw new IllegalArgumentException("Invalid desktop character size");
        if (nextSize == size) return;
        double feetX = feetX(), feetY = feetY();
        distance *= (double) nextSize / size;
        verticalSpeed *= (double) nextSize / size;
        size = nextSize;
        focus.scene(scene, size);
        edgeSettled = false;
        setFeet(feetX, feetY);
        platforms = DesktopPlatforms.visible(scene, Math.max(8, (int) Math.ceil(size * FOOT_HALF_WIDTH * 2)));
        destination = null;
        if (support.attached()) {
            DesktopSupport.Contact contact = support.follow(platforms, halfWidth());
            if (contact != null) setFeet(contact.feetX(), contact.feetY());
            else beginFall();
        }
    }

    public int size() { return size; }
    public int x() { return (int) Math.round(x); }
    public int y() { return (int) Math.round(y); }
    public Area area() { return scene.bounds(); }
    public double feetX() { return x + size * .5; }
    public double feetY() { return y + size * FOOT_HEIGHT; }
    public boolean standingOnWindow() { return support.attached(); }
    public DesktopScene.WindowId supportingWindow() { return support.attached() ? support.window() : traversal.anchor(); }
    private double halfWidth() { return size * FOOT_HALF_WIDTH; }
    private void setFeet(double px, double py) { x = px - size * .5; y = py - size * FOOT_HEIGHT; }
    private double between(double minimum, double maximum) { return minimum + random.nextDouble() * (maximum - minimum); }
    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
}
