package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind;

import java.util.*;

public final class DesktopClickInteractionChecks {
    private static int checks;
    private static final DesktopMotion.Area AREA = new DesktopMotion.Area(-1600, -100, 0, 1000);
    private static final DesktopBehaviorContext CONTEXT = new DesktopBehaviorContext(true, null, false, false, true, false, false);
    private static final DesktopPose IDLE = DesktopPose.IDLE;

    public static void main(String[] args) {
        gestures(); hitZones(); eyesAndPose(); cadenceAndEcho(); routing(); props(); dragAndWheel();
        System.out.println("DesktopClickInteractionChecks: " + checks + " checks passed");
    }

    private static void gestures() {
        var r = new DesktopClickRecognizer();
        r.onPress(-640, -40, 60, 100, 200, 0);
        check(!r.onDragMove(-634, -34), "Six pixels of screen jitter stay provisional");
        var tap = r.onRelease(-634, -34, 200, 260);
        check(tap.kind() == DesktopClickRecognizer.Kind.CLICK_TAP && tap.originX() == -700 && tap.originY() == -140
                && close(tap.u(), .33) && close(tap.v(), .53), "260 ms retains the original visual origin and tap coordinates");
        r.onPress(-628, -34, 72, 106, 200, 570);
        check(r.onRelease(-628, -34, 200, 580).kind() == DesktopClickRecognizer.Kind.CLICK_DOUBLE_TAP,
                "Exactly 320 ms and six pixels between releases is a double-tap");
        check(simple(r, -628, 590) == DesktopClickRecognizer.Kind.CLICK_TAP, "The second tap is consumed, not shared with a triple click");
        check(simple(r, -628, 911) == DesktopClickRecognizer.Kind.CLICK_TAP, "321 ms is too late");
        check(simple(r, -621, 920) == DesktopClickRecognizer.Kind.CLICK_TAP, "A seven-pixel separation is too far");
        r.onPress(-621, 50, 50, 50, 200, 940);
        check(r.onDragMove(-614, 50) && r.onDragMove(-621, 50), "An excursion beyond the slop is latched on return");
        check(r.onRelease(-621, 50, 200, 960).kind() == DesktopClickRecognizer.Kind.DRAG_RELEASE, "A round-trip drag is not a tap");
        r.onPress(0, 0, 0, 0, 200, 1000);
        check(r.onRelease(0, 0, 200, 1261).kind() == DesktopClickRecognizer.Kind.DRAG_RELEASE, "261 ms is not a tap");
        r.onPress(0, 0, 0, 0, 200, 1300);
        check(r.onRelease(0, 7, 200, 1301).kind() == DesktopClickRecognizer.Kind.DRAG_RELEASE, "Release observes displacement even without a move message");
        r.onPress(0, 0, 0, 0, 200, 1400); r.cancel();
        check(!r.onRelease(0, 0, 200, 1401).tap() && simple(r, 0, 1420) == DesktopClickRecognizer.Kind.CLICK_TAP, "Capture loss drops both the gesture and the previous pair");
    }

    private static DesktopClickRecognizer.Kind simple(DesktopClickRecognizer r, int x, long end) {
        r.onPress(x, -34, 60, 100, 200, end - 1); return r.onRelease(x, -34, 200, end).kind();
    }

    private static void hitZones() {
        for (int size : new int[]{192, 384, 512}) for (float facing : new float[]{-35, 35}) {
            var pose = new DesktopPose(0, 0, false, facing, 0, 0, false).sitting(1);
            int visualY = -250 + DesktopSeating.windowOffset(size, pose.sitting());
            for (int s : new int[]{-1, 1}) {
                float u = .5F + s * .19F;
                check(DesktopHitZone.target(u, .4F, facing).handSide() == (facing > 15 ? -s : s), "Model side mirrors independently of screen side");
                for (var part : List.of(DesktopHitZone.EYES, DesktopHitZone.HEAD, DesktopHitZone.SHOULDER,
                        DesktopHitZone.HAND, DesktopHitZone.FOOT, DesktopHitZone.TORSO)) {
                    float v = switch (part) { case EYES -> .21F; case HEAD -> .12F; case SHOULDER -> .40F; case HAND -> .55F; case FOOT -> .85F; default -> .60F; };
                    float x = switch (part) { case HAND, SHOULDER, FOOT -> u; default -> .50F; };
                    int sx = -500 + Math.round(size * x), sy = visualY + Math.round(size * v);
                    var r = new DesktopClickRecognizer(); r.onPress(sx, sy, sx + 500, sy - visualY, size, 0);
                    var result = r.onRelease(sx, sy, size, 1);
                    check(DesktopHitZone.at(result.u(), result.v(), pose) == part, "Seated visual origin hits " + part + " at size " + size);
                }
            }
        }
        check(DesktopHitZone.at(.1F, .50F, IDLE) == DesktopHitZone.OUTSIDE && DesktopHitZone.at(Float.NaN, .4F, IDLE) == DesktopHitZone.OUTSIDE,
                "Off-body or invalid coordinates do not become a torso");
    }

    private static void eyesAndPose() {
        var old15 = new DesktopVisualFx(0,0,0,0,0,0,1,0,0,0,0,0,0,0,5);
        var old17 = new DesktopVisualFx(0,0,0,0,0,0,1,0,0,0,0,0,0,0,5,.3F,.2F);
        var old18 = new DesktopVisualFx(0,0,0,0,0,0,1,0,0,0,0,0,0,0,5,11,.3F,.2F);
        check(old15.eyeDim() == 0 && old17.eyeDim() == 0 && old18.eyeDim() == 0 && old17.crackSeed() == 5 && old18.crackSeed() == 11,
                "All pre-blink constructors keep their original crack state");
        var fx = new DesktopFxDirector(new Random(1), () -> 12);
        for (boolean slow : new boolean[]{false, true}) {
            fx.blink(slow); float peak = 0, end = 0;
            for (int i = 0; i < 100; i++) {
                var frame = fx.apply(.01, IDLE, 0, 0, 0, false, false).fx();
                check(Math.abs(frame.eyeDim() - end) < .10 && frame.withRift(1, .3F, .5F, -1, 0, .3F, .2F, 0).eyeDim() == frame.eyeDim(),
                        "Blink fades smoothly and survives rift composition");
                end = frame.eyeDim(); peak = Math.max(end, peak);
            }
            check(close(peak, slow ? .92 : .65) && end == 0, "Blink peaks at its trust-specific strength and opens fully");
        }
        var sampler = new DesktopAnimationSampler(); float[] channels = new float[DesktopAnimationSampler.CHANNELS];
        for (int side : new int[]{-1, 1}) for (int frame = 0; frame <= 20; frame++) {
            sampler.sample(IDLE.sitting(1).pointingAt(.4F, .85F, side).action(new DesktopActionState(DesktopAction.FOOT_TUCK, frame / 20F)), channels);
            check(channels[18] == -90 && channels[21] == -90 && channels[DesktopAnimationSampler.OFFSET_Y] == 0, "Tucking either knee never shifts the seat");
            if (frame == 10) check(close(channels[side < 0 ? 24 : 27], 125) && close(channels[side < 0 ? 27 : 24], 88), "Only the tapped shin tucks");
        }
        var high = new Fixture(100); high.click(.5F, .21F, false, IDLE, 0);
        check(high.feedback().eyeDim() > 0 && high.lines.equals(List.of(Kind.EYE_POKE)), "Trusted eye poke blinks without a pat");
        var low = new Fixture(10); low.click(.5F, .21F, false, IDLE, 0);
        check(low.advance().action().action() == DesktopAction.EYE_FLINCH && low.feedback().glitchIntensity() > 0 && low.feedback().eyeDim() == 0,
                "Guarded eye contact produces a glitch and head turn instead of closing the eyes");
        high = new Fixture(100); high.click(.5F, .12F, false, IDLE, 0);
        check(high.advance().action().action() == DesktopAction.HEAD_PAT && high.feedback().eyeDim() > 0, "An accepted trusted head pat includes its gentler blink");
    }

    private static void cadenceAndEcho() {
        var c = new DesktopPokeCadence();
        for (int i = 1; i <= 5; i++) check(c.tap(i * 500) == (i < 3 ? DesktopPokeCadence.Beat.NORMAL : i < 5 ? DesktopPokeCadence.Beat.WARNING : DesktopPokeCadence.Beat.EVADE), "Cadence beat " + i);
        check(c.count() == 0 && c.tap(7499) == DesktopPokeCadence.Beat.NORMAL && c.count() == 0, "Evasion clears the streak and blocks it for five seconds");
        c.tap(7500); c.tap(7600); check(c.tap(11000) == DesktopPokeCadence.Beat.WARNING && c.count() == 3, "3500 ms window includes the boundary");
        check(c.tap(14600) == DesktopPokeCadence.Beat.NORMAL && c.count() == 1, "Older taps expire");
        var echo = new DesktopKnockEcho(); check(!echo.answer(true, 0), "Cannot answer before a knock");
        echo.arm(100); check(!echo.answer(false, 200) && echo.answer(true, 6100) && !echo.answer(true, 6101), "Only one double-tap consumes the six-second window");
        echo.arm(200); check(!echo.answer(true, 6201), "Response after 6000 ms is too late");
    }

    private static void routing() {
        var f = new Fixture(100);
        f.click(.5F, .6F, false, IDLE, 0); check(f.commands.isEmpty() && f.lines.isEmpty(), "Single torso tap produces no popup");
        f.click(.5F, .6F, true, IDLE, 100); check(f.commands.isEmpty() && f.lines.isEmpty() && f.advance().action().action() == DesktopAction.NOD, "Double-click nods without opening chat");
        f.interactions.knocked(120_000_000L); f.click(.5F, .6F, true, IDLE, 200);
        check(f.lines.equals(List.of(Kind.KNOCK_ECHO)) && f.sounds.equals(List.of(DesktopPetActions.SoundCue.KNOCK)) && f.commands.isEmpty(), "Answering a knock takes priority over cadence without opening chat");
        f = new Fixture(50);
        for (int i = 0; i < 5; i++) f.click(.31F, .4F, i >= 2, IDLE, 450L * i);
        check(f.lines.equals(List.of(Kind.SHOULDER_TAP, Kind.SHOULDER_TAP, Kind.POKE_ESCALATE, Kind.POKE_ESCALATE, Kind.POKE_EVADE))
                && f.commands.isEmpty() && f.feedback().electricArc() > .5F, "Third and fourth taps take over with arcs; the fifth chooses only the rift");
        int x = f.motion.x(); boolean traveled = false, arrived = false;
        for (int i = 0; i < 30; i++) {
            var frame = f.motion.advance(.05, false, false, true, 0, 0).fx();
            traveled |= frame.riftPhase() == DesktopVisualFx.RIFT_DEPART; arrived |= frame.riftPhase() == DesktopVisualFx.RIFT_ARRIVE;
        }
        check(traveled && arrived && !f.motion.riftTeleporting() && Math.abs(f.motion.x() - x) >= 100
                && AREA.clampX(f.motion.x(), 200) == f.motion.x() && AREA.clampY(f.motion.y(), 200) == f.motion.y(), "Explicit evasion finishes on-screen even with walking disabled");
        f = new Fixture(100); f.click(.7F, .52F, false, IDLE, 0); var hand = f.interactions.aim(f.advance(), .2F, .2F, -1);
        check(hand.action().action() == DesktopAction.HAND_TAP && hand.pointer().x() == .7F && hand.pointer().handSide() == 1, "Wrist and particles stay anchored after the cursor leaves");
        f.click(.38F, .86F, false, IDLE, 500);
        check(f.advance().action().action() == DesktopAction.FOOT_STEP, "Standing boot taps raise the selected foot");
    }

    private static void props() {
        for (int facing : new int[]{-30, 30}) {
            var p = new DesktopPose(.7, 0, false, facing, 0, 0, false);
            float x = DesktopPropLayout.cubeX(facing);
            check(DesktopPropClick.at(at(p, DesktopAction.POCKET_CUBE, 2.94F), x, .37F) == DesktopPropClick.CUBE
                    && DesktopPropClick.at(at(p, DesktopAction.POCKET_CUBE, 2.95F), x, .37F) == DesktopPropClick.NONE, "Cube is clickable only before crushing");
            check(DesktopPropClick.at(at(p, DesktopAction.RIFT, 2), DesktopPropLayout.riftX(facing), .5F) == DesktopPropClick.RIFT, "Action seam follows the painted side");
            var holo = new DesktopVisualFx(0,0,0,0,0,0,1,0,0,0,0,0,.16F,0,0);
            float hx = DesktopPropLayout.hologramX(facing);
            check(DesktopPropClick.at(p.fx(holo), hx, .375F) == DesktopPropClick.HOLOGRAM && DesktopPropClick.at(p.fx(holo), 1-hx, .375F) == DesktopPropClick.NONE, "Hologram hit box mirrors the projection");
            check(DesktopPropClick.at(p.fx(new DesktopVisualFx(0,0,0,0,0,0,1,0,0,0,0,0,.15F,0,0)), hx, .375F) == DesktopPropClick.NONE, "Hologram below visibility threshold ignores taps");
        }
        for (var peek : List.of(DesktopAction.WINDOW_PEEK_LEFT, DesktopAction.WINDOW_PEEK_RIGHT)) {
            var p = at(IDLE, peek, 2); float exposed = peek.peekSide() < 0 ? .4F : .6F;
            check(DesktopPropClick.at(p, exposed, .6F) == DesktopPropClick.PEEK && !DesktopPropClick.exposed(p, 1-exposed), "Only the unmasked half can be caught or clicked");
        }
        var f = new Fixture(50); var cube = f.start(DesktopAction.POCKET_CUBE); f.interactions.knocked(0);
        f.click(.415F, .37F, true, cube, 100);
        check(f.lines.equals(List.of(Kind.CUBE_POKE_SHATTER)) && f.director.state().seconds() >= DesktopPropLayout.CUBE_BURST && f.sounds.isEmpty() && f.commands.isEmpty(), "Cube tap preempts knock/chat and seeks the particle burst");
        for (int i=0; i<18; i++) f.advance();
        check(f.director.consumeCompleted() == DesktopAction.NONE, "A shattered cube does not schedule the ordinary completed-cube bubble");
        var rift = f.start(DesktopAction.RIFT); f.click(.195F, .5F, true, rift, 300);
        var flash = f.feedback();
        check(f.lines.get(1) == Kind.RIFT_CLICK_CLOSE && f.sounds.equals(List.of(DesktopPetActions.SoundCue.RIFT)) && f.director.state().seconds() >= 4.75F
                && flash.crackPulse() > 0 && flash.silhouetteFlash() < 0, "Sealing the action rift shortens its tail with one sound and reversed flash");
        f = new Fixture(100); f.motion.evadeWithRift(); var step = f.motion.advance(.1, false, false, false, 0, 0); int origin = f.motion.x();
        f.click(DesktopPropLayout.stepX(step.fx().riftSide()), .5F, true, step, 200);
        for (int i=0; i<5; i++) f.motion.advance(.1, false, false, false, 0, 0);
        check(f.lines.equals(List.of(Kind.RIFT_CLICK_CLOSE)) && !f.motion.riftTeleporting() && f.motion.x() == origin, "Closing a visible departure seam does not relocate later");
        f = new Fixture(50); var holo = f.fx.apply(.1, at(IDLE, DesktopAction.WINDOW_PEEK_RIGHT, 2), 0, 0, 0, true, false);
        f.click(.68F, .375F, true, holo, 0);
        check(f.lines.equals(List.of(Kind.HOLOGRAM_POKE)) && f.advance().action().action() == DesktopAction.HOLOGRAM_DISMISS, "Foreground projection wins even over an exposed peek");
        for (int i=0; i<8; i++) holo = f.fx.apply(.05, IDLE, 0, 0, 0, true, false);
        check(holo.fx().hologramAlpha() == 0 && !f.fx.dismissHologram() && !f.fx.consumeDismissGesture(), "Clicked hologram disappears within 400 ms and stays gone during the same wait");
        f.click(.45F, .55F, true, at(IDLE, DesktopAction.GAME_WINDOW_PEEK, 2), 500);
        check(f.lines.equals(List.of(Kind.HOLOGRAM_POKE, Kind.PEEK_CAUGHT)) && f.commands.isEmpty(), "Clicking the game-window back interrupts the peek rather than opening chat");
    }

    private static DesktopPose at(DesktopPose pose, DesktopAction action, float sec) { return pose.action(new DesktopActionState(action, sec / action.duration())); }

    private static void dragAndWheel() {
        var drag = new DesktopDragMood(); drag.begin(10);
        check(!drag.hold(4009) && drag.hold(4010) && !drag.hold(4400) && drag.wriggle(4200).active(), "A held drag wriggles and complains once at four seconds");
        check(!drag.release(4500, 600) && !drag.wriggle(4501).active(), "Dropping after a complaint does not speak again");
        drag.begin(5000); check(!drag.release(5100, 500), "A new drag respects the cooldown");
        drag.begin(13000); check(!drag.release(13050, 119.9), "A short low drag is silent");
        drag.begin(14000); check(drag.release(14100, 120) && !drag.release(14101, 120), "A high release produces a single complaint at the inclusive threshold");
        var motion = new DesktopMotion(AREA, 200, new Random(1)); motion.beginDrag(); motion.moveTo(-800, 0);
        check(motion.releaseHeight() > 120, "Drop height measured from the feet to this display's work area");
        boolean landed = false; for (int i=0; i<55; i++) landed |= motion.advance(.1, false, false, false, 0, 0).action().action() == DesktopAction.LAND;
        check(landed && motion.y() == AREA.bottom() - 200 && !motion.dropping(), "A high drop stops at the floor and plays LAND");
        motion.setScene(new DesktopScene(List.of(new DesktopScene.Window(new DesktopScene.WindowId(1, 1), -900, 300, -400, 700, true)), List.of(AREA)));
        motion.beginDrag(); motion.moveTo(-800, 0); check(close(motion.releaseHeight(), 114) && !motion.dropping(), "A nearer window edge, not the distant taskbar, sets release height");
        int up = 120 << 16 | 8, down = -120 << 16 | 8;
        check(DesktopPetOptions.scrollSize(384, up & ~8, true) == 0 && DesktopPetOptions.scrollSize(384, up, false) == 0 && DesktopPetOptions.scrollSize(384, 8, true) == 0, "Plain, off-body and zero-delta wheels are not intercepted");
        check(DesktopPetOptions.scrollSize(384, up, true) == 448 && DesktopPetOptions.scrollSize(384, down, true) == 320 && DesktopPetOptions.scrollSize(512, up, true) == 512
                && DesktopPetOptions.scrollSize(192, down, true) == 192 && DesktopPetOptions.scrollSize(350, up, true) == 384, "Signed wheel steps and clamps to preset slots");
        var f = new Fixture(50);
        check(!f.interactions.middleCall(IDLE,.05F,.2F,0) && f.interactions.middleCall(IDLE,.5F,.5F,1) && f.interactions.middleCall(IDLE,.5F,.5F,2)
                && f.lines.equals(List.of(Kind.MIDDLE_CLICK_CALL)) && f.advance().action().action() == DesktopAction.NOD, "Only visible middle calls nod, with an eight-second cooldown");
    }

    private static final class Fixture implements DesktopPetActions {
        final List<Kind> lines = new ArrayList<>();
        final List<String> commands = new ArrayList<>();
        final List<SoundCue> sounds = new ArrayList<>();
        final DesktopMotion motion = new DesktopMotion(AREA, 200, new Random(1));
        final DesktopActionDirector director = new DesktopActionDirector(new Random(1) { @Override public double nextDouble() { return 0; } });
        final DesktopFxDirector fx = new DesktopFxDirector(new Random(1), () -> 12);
        final DesktopClickInteractions interactions;
        Fixture(int trust) { interactions = new DesktopClickInteractions(director, fx, this, sounds::add, trust); advance(); }
        DesktopPose advance() { return director.advance(.1, IDLE, CONTEXT); }
        DesktopVisualFx feedback() { return fx.apply(.08, IDLE, 0, 0, 0, false, false).fx(); }
        DesktopPose start(DesktopAction action) {
            var quiet = new DesktopBehaviorContext(true, null, false, false, false, false, false);
            for (int i = 0; i < 40_000; i++) {
                var pose = director.advance(.1, IDLE, quiet);
                if (pose.action().action() == action && pose.action().seconds() >= .2F) {
                    director.consumeCompleted();
                    return pose;
                }
            }
            throw new AssertionError("Director never selected " + action);
        }
        void click(float u, float v, boolean pair, DesktopPose pose, long ms) {
            interactions.tap(new DesktopClickRecognizer.Release(pair ? DesktopClickRecognizer.Kind.CLICK_DOUBLE_TAP : DesktopClickRecognizer.Kind.CLICK_TAP, 0, 0, u, v), pose, motion, ms * 1_000_000);
        }
        public void dialogueEvent(DesktopDialogueEvent event) { lines.add(event.kind()); }
        public void dialogueControl(String command) { commands.add(command); }
        public void chat(UUID id, String text) { throw new AssertionError("Unexpected chat submission"); }
        public void cancelChat() { }
        public void closePet() { }
        public void failed(Throwable error) { throw new AssertionError(error); }
    }
    private static boolean close(double a, double b) { return Math.abs(a-b) < .0001; }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }
}
