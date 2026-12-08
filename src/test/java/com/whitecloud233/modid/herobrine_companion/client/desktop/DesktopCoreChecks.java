package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopGlassCracks;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopPixels;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;
import com.whitecloud233.modid.herobrine_companion.client.desktop.window.DesktopBubbleGlitch;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.random.RandomGenerator;

public final class DesktopCoreChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        pixels();
        ownership();
        resizingFrames();
        concurrentFrames();
        motion();
        resizingMotion();
        soundOptionsAndGlitch();
        worldMonitorAlerts();
        riftTeleportFx();
        fxDirectorTriggers();
        glassCrackGeneration();
        System.out.println("DesktopCoreChecks: " + checks + " checks passed");
    }

    private static void pixels() {
        ByteBuffer rgba = ByteBuffer.wrap(new byte[]{(byte) 255, 0, 0, (byte) 128, 0, 0, (byte) 255, 0});
        int[] result = new int[2];
        DesktopPixels.fromRgba(rgba, 1, 2, result, false);
        check(result[0] == 0 && result[1] == 0x80800000, "Flip rows and premultiply RGBA to native BGRA");
        check(rgba.position() == 0, "Pixel conversion preserves input position");
        rgba = ByteBuffer.wrap(new byte[]{64, 32, 16, (byte) 128});
        result = new int[1];
        DesktopPixels.fromRgba(rgba, 1, 1, result, true);
        check(result[0] == 0x80402010, "Do not premultiply a premultiplied frame twice");
        expect(IllegalArgumentException.class, () -> DesktopPixels.fromRgba(ByteBuffer.allocate(4), 2, 2, new int[4], true));
    }

    private static void ownership() {
        LatestFrameMailbox mailbox = new LatestFrameMailbox(2);
        var first = mailbox.beginWrite();
        var second = mailbox.beginWrite();
        var third = mailbox.beginWrite();
        check(mailbox.beginWrite() == null, "Frame pool is bounded");
        first.pixels()[0] = 1;
        mailbox.publish(first);
        second.pixels()[0] = 2;
        mailbox.publish(second);
        var reading = mailbox.takeLatest();
        check(reading == second && reading.pixels()[0] == 2, "Only newest complete frame is consumed");
        check(mailbox.beginWrite() == first, "Superseded ready frame is recycled");
        expect(IllegalStateException.class, () -> mailbox.publish(reading));
        mailbox.release(reading);
        mailbox.discardWrite(first);
        mailbox.close();
        mailbox.publish(third);
        check(mailbox.takeLatest() == null && mailbox.beginWrite() == null, "Closing prevents stale frame publication");
        expect(IllegalStateException.class, () -> mailbox.release(reading));
    }

    private static void resizingFrames() {
        try (LatestFrameMailbox mailbox = new LatestFrameMailbox(2)) {
            var oldWrite = mailbox.beginWrite();
            var oldReady = mailbox.beginWrite();
            mailbox.publish(oldReady);
            var oldRead = mailbox.takeLatest();
            mailbox.resize(4);
            check(mailbox.size() == 4 && oldRead.size() == 2, "Held frames keep their dimensions while the mailbox resizes");
            var next = mailbox.beginWrite();
            check(next.size() == 4 && next.pixels().length == 16, "New generation uses the new allocation size");
            mailbox.publish(next);
            mailbox.publish(oldWrite);
            check(mailbox.takeLatest() == next, "A late old-generation frame cannot replace a resized frame");
            mailbox.release(next);
            mailbox.release(oldRead);
            mailbox.resize(2);
            var resizedBack = mailbox.beginWrite();
            check(resizedBack.size() == 2 && resizedBack != oldRead, "Returning to the same size still creates a new generation");
            mailbox.discardWrite(resizedBack);
            expect(IllegalArgumentException.class, () -> mailbox.resize(0));
            mailbox.close();
            mailbox.resize(8);
            check(mailbox.beginWrite() == null, "Resize cannot reopen a closed mailbox");
        }
    }

    private static void concurrentFrames() throws Exception {
        LatestFrameMailbox mailbox = new LatestFrameMailbox(32);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread producer = new Thread(() -> {
            try {
                for (int sequence = 1; sequence <= 3000; sequence++) {
                    if (sequence % 50 == 0) mailbox.resize(sequence % 100 == 0 ? 32 : 64);
                    LatestFrameMailbox.Frame frame;
                    while ((frame = mailbox.beginWrite()) == null) Thread.yield();
                    Arrays.fill(frame.pixels(), sequence);
                    mailbox.publish(frame);
                }
            } catch (Throwable failure) { error.set(failure); }
        });
        producer.start();
        int observed = 0;
        while (producer.isAlive() || observed == 0) {
            var frame = mailbox.takeLatest();
            if (frame == null) { Thread.yield(); continue; }
            int sequence = frame.pixels()[0];
            for (int pixel : frame.pixels()) if (pixel != sequence) throw new AssertionError("Torn frame");
            mailbox.release(frame);
            observed++;
        }
        producer.join();
        mailbox.close();
        check(error.get() == null && observed > 0, "Concurrent producer and presenter never share writable frame");
    }

    private static void motion() {
        DesktopMotion.Area negative = new DesktopMotion.Area(-1920, -200, 0, 880);
        DesktopMotion motion = new DesktopMotion(negative, 384, new java.util.Random(4));
        for (int i = 0; i < 5000; i++) {
            DesktopPose pose = motion.advance(0.03, true, false, false, -500, 100);
            if (!Float.isFinite(pose.walkPhase()) || pose.walkPhase() < 0 || pose.walkPhase() >= 1) throw new AssertionError("Invalid animation phase");
        }
        motion.moveTo(1700, -700);
        check(motion.x() == 1700 && motion.y() == -700, "Explicit placement is not restricted to the current display or work area");
        int before = motion.x();
        check(!motion.advance(1, true, true, false, 0, 0).walking() && before == motion.x(), "Dragging pauses walking");
        check(!motion.advance(0.1, true, false, true, 0, 0).walking(), "Chatting pauses walking");
        motion.setArea(new DesktopMotion.Area(0, 0, 1280, 720));
        check(motion.x() == 1700 && motion.y() == -700, "Updating displays does not silently clamp the character");
        motion.recover(new DesktopMotion.Area(0, 0, 1280, 720));
        check(motion.x() >= 0 && motion.x() < 1280 && motion.y() >= 0, "Explicit recovery brings the character back into view");
        DesktopPetOptions limits = new DesktopPetOptions(Integer.MAX_VALUE, -1, false, true);
        check(limits.size() == 512 && limits.framesPerSecond() == 5, "Configuration allocation and refresh limits");
    }

    private static void resizingMotion() {
        DesktopMotion motion = new DesktopMotion(new DesktopMotion.Area(-1920, -200, 0, 880), 384, new java.util.Random(4));
        motion.moveTo(-1200, 200);
        double feetX = motion.feetX(), feetY = motion.feetY();
        for (int size : new int[]{192, 256, 320, 384, 448, 512, 192}) {
            motion.resize(size);
            check(motion.size() == size && Math.abs(motion.feetX() - feetX) < .001
                    && Math.abs(motion.feetY() - feetY) < .001, "Resizing keeps the feet anchored across negative desktop coordinates");
        }
        expect(IllegalArgumentException.class, () -> motion.resize(0));
        check(motion.size() == 192, "Invalid dimensions cannot corrupt the motion state");
        DesktopPetOptions options = new DesktopPetOptions(192, 30, true, false);
        for (int i = 0; i < 6; i++) options = options.nextSize();
        check(options.size() == 192 && options.framesPerSecond() == 30 && options.alwaysOnTop() && !options.walking(),
                "Cycling through sizes preserves unrelated options");
        check(options.withSize(Integer.MAX_VALUE).size() == 512 && options.withSize(Integer.MIN_VALUE).size() == 192,
                "Live size requests share the settings allocation bounds");
    }

    private static void soundOptionsAndGlitch() {
        DesktopPetOptions muted = DesktopPetOptions.DEFAULT.withSoundEnabled(false);
        check(!muted.soundEnabled(), "Sound toggle updates options cleanly");
        String json = DesktopPetSettings.serialize(muted);
        DesktopPetOptions restored = DesktopPetSettings.deserialize(json);
        check(!restored.soundEnabled() && restored.size() == DesktopPetOptions.DEFAULT.size(),
                "Sound toggle survives settings serialization roundtrip");
        DesktopPetOptions legacy = DesktopPetSettings.deserialize("{\"size\":256,\"framesPerSecond\":20,\"alwaysOnTop\":true,\"walking\":false}");
        check(legacy.soundEnabled() && legacy.size() == 256,
                "Legacy config files default soundEnabled to true");

        check(!legacy.allowCursorNudge() && !new DesktopPetOptions(256, 20, true, false, false).allowCursorNudge(),
                "Old configuration and both legacy option constructors keep nudging opt-in");
        var optIn = legacy.withAllowCursorNudge(true).withSoundEnabled(false).withFramesPerSecond(30).nextSize();
        check(optIn.allowCursorNudge() && DesktopPetSettings.deserialize(DesktopPetSettings.serialize(optIn)).equals(optIn),
                "Nudge preference survives other controls and saving");

        check(!legacy.clickThrough() && !DesktopPetOptions.DEFAULT.clickThrough()
                && !new DesktopPetOptions(256, 20, true, false).clickThrough(), "Legacy settings remain clickable");
        var through = optIn.withClickThrough(true).withSize(320).withFramesPerSecond(15).withSoundEnabled(true);
        check(through.allowCursorNudge() && through.clickThrough()
                && through.equals(DesktopPetSettings.deserialize(DesktopPetSettings.serialize(through))),
                "Both opt-ins survive independent controls and a settings round trip");

        String msg = "Boundary thinning near window";
        check(DesktopBubbleGlitch.isActive(100_000_000L), "Bubble glitch is active during initial window");
        String glitched = DesktopBubbleGlitch.apply(msg, 100_000_000L);
        check(glitched.length() == msg.length() && !glitched.equals(msg),
                "Bubble glitch temporarily flickers characters while preserving length");
        check(!DesktopBubbleGlitch.isActive(DesktopBubbleGlitch.DURATION_NANOS),
                "Bubble glitch stops after its configured duration");
        check(DesktopBubbleGlitch.apply(msg, DesktopBubbleGlitch.DURATION_NANOS).equals(msg),
                "Bubble text locks to exact readable message once glitch completes");
    }

    private static void worldMonitorAlerts() {
        DesktopWorldMonitor monitor = new DesktopWorldMonitor();
        check(monitor.sample(1.0, 20F, 20F, 0, false, 6000L, Enum::name) == null,
                "Initial sample sets baseline without spurious alert");
        var hurt = monitor.sample(2.0, 17F, 20F, 9, false, 6050L, Enum::name);
        check(hurt != null && hurt.kind() == DesktopWorldAlert.Kind.PLAYER_HURT,
                "Taking noticeable damage triggers PLAYER_HURT alert");
        check(monitor.sample(5.0, 14F, 20F, 9, false, 6100L, Enum::name) == null,
                "Cooldown prevents alert spam on consecutive hits");
        var low = monitor.sample(6.0, 5F, 20F, 9, false, 6120L, Enum::name);
        check(low != null && low.kind() == DesktopWorldAlert.Kind.LOW_HEALTH,
                "Dropping into critical health prioritizes LOW_HEALTH alert");
        var thunder = monitor.sample(10.0, 20F, 20F, 0, true, 6200L, Enum::name);
        check(thunder != null && thunder.kind() == DesktopWorldAlert.Kind.THUNDER,
                "Storm onset triggers THUNDER alert");
        check(monitor.sample(11.0, 20F, 20F, 0, true, 6220L, Enum::name) == null,
                "Steady thunder does not re-trigger alert");
        var dusk = monitor.sample(15.0, 20F, 20F, 0, true, 12600L, Enum::name);
        check(dusk != null && dusk.kind() == DesktopWorldAlert.Kind.NIGHTFALL,
                "Entering dusk window triggers NIGHTFALL alert");
    }

    private static void riftTeleportFx() {
        DesktopMotion.Area area = new DesktopMotion.Area(0, 0, 1920, 1080);
        DesktopMotion motion = new DesktopMotion(area, 320, new java.util.Random(7));
        motion.moveTo(4000, -1000);
        motion.recover(area);
        check(motion.x() >= 0 && motion.x() < 1920 && motion.y() >= 0 && motion.riftTeleporting(),
                "Recover brings companion onto target screen inside active Rift-Step arrival");
        DesktopPose portalOpening = motion.advance(0.10, true, false, false, 960, 540);
        check(portalOpening.fx().riftPhase() == DesktopVisualFx.RIFT_ARRIVE
                        && portalOpening.fx().riftOpen() > 0.2F
                        && portalOpening.fx().riftShimmer() > 0F
                        && portalOpening.fx().riftClip() == 1F,
                "Rift recovery opens destination fissure before Herobrine emerges");
        DesktopPose emerging = motion.advance(0.10, true, false, false, 960, 540);
        check(emerging.fx().riftPhase() == DesktopVisualFx.RIFT_ARRIVE
                        && emerging.fx().riftClip() < 0.9F
                        && emerging.fx().riftShimmer() > 0.5F,
                "Rift recovery emerges smoothly out of the open fissure with landing shimmer");
        for (int i = 0; i < 16; i++) motion.advance(0.05, true, false, false, 960, 540);
        check(!motion.riftTeleporting(), "Rift recovery finishes back into normal locomotion");
        check(motion.consumeLandedPulse() && !motion.consumeLandedPulse(),
                "Landing pulse fires once after rift arrival settles");

        DesktopRiftTeleport teleport = new DesktopRiftTeleport();
        DesktopRoaming.Destination dest = new DesktopRoaming.Destination(1600, 720, null);
        teleport.start(10.0, dest, 120.0, 1);
        check(teleport.active() && !teleport.shouldRelocate(10.20),
                "Rift-Step departs before the 0.40s relocation threshold");
        DesktopVisualFx depart = teleport.applyFx(DesktopVisualFx.NONE, 10.18);
        check(depart.riftPhase() == DesktopVisualFx.RIFT_DEPART
                        && depart.riftOpen() > 0.2F
                        && depart.riftClip() > 0.1F
                        && depart.eyeTrail() > 0.5F,
                "Depart phase clips body into fissure while leaving luminous eye trail");
        DesktopVisualFx gap = teleport.applyFx(DesktopVisualFx.NONE, 10.39);
        check(gap.riftPhase() == DesktopVisualFx.RIFT_GAP && gap.riftClip() == 1F,
                "Gap phase holds full clip immediately prior to spatial jump");
        check(teleport.shouldRelocate(10.41) && teleport.consumeTarget() == dest && !teleport.shouldRelocate(10.45),
                "Target relocates once at 0.40s threshold");
        DesktopVisualFx arrive = teleport.applyFx(DesktopVisualFx.NONE, 10.58);
        check(arrive.riftPhase() == DesktopVisualFx.RIFT_ARRIVE
                        && arrive.riftOpen() > 0.2F
                        && arrive.riftShimmer() > 0.2F
                        && arrive.eyeTrail() > 0.3F,
                "Arrival phase opens destination fissure with landing shimmer and eye trail");
        check(teleport.advanceCheckFinished(11.05) && !teleport.active(),
                "Rift-Step concludes cleanly after total duration");
    }

    private static void fxDirectorTriggers() {
        check(DesktopFxDirector.isBoundaryTopic("什么是第四面墙")
                        && DesktopFxDirector.isBoundaryTopic("系统边界出现glitch")
                        && DesktopFxDirector.isBoundaryTopic("Dimension simulation reality"),
                "Boundary topic matcher recognizes both CN and EN keywords");
        check(!DesktopFxDirector.isBoundaryTopic("今天天气不错") && !DesktopFxDirector.isBoundaryTopic("   "),
                "Non-boundary and blank chat messages do not false-trigger");

        DesktopMotion.Area area = new DesktopMotion.Area(0, 0, 1920, 1080);
        DesktopMotion motion = new DesktopMotion(area, 320, new java.util.Random(3));
        DesktopPose base = motion.advance(0.02, false, false, false, (int) motion.feetX() + 300, (int) motion.feetY());

        RandomGenerator deterministicLow = new RandomGenerator() {
            private final java.util.Random delegate = new java.util.Random(11);
            @Override public long nextLong() { return delegate.nextLong(); }
            @Override public double nextDouble() { return 0.01; }
            @Override public float nextFloat() { return 0.2F; }
            @Override public boolean nextBoolean() { return true; }
        };
        DesktopFxDirector fx = new DesktopFxDirector(deterministicLow, () -> 2);

        fx.notifyChatTopic("这里就是系统世界的边界吗");
        DesktopPose chatGlitch = fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false);
        check(chatGlitch.fx().glitchIntensity() > 0.2F, "Boundary chat triggers phase glitch");
        int seed0 = chatGlitch.fx().vfxSeed();

        for (int i = 0; i < 8; i++) fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false);
        check(fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false).fx().glitchIntensity() == 0F,
                "Phase glitch decays completely after short burst");

        fx.notifyCrossingFinished();
        DesktopPose crossed = fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false);
        check(crossed.fx().glitchIntensity() > 0.2F && crossed.fx().vfxSeed() > seed0,
                "Window crossing triggers reality rejection glitch and bumps VFX seed");

        fx.notifyPoke();
        fx.notifyPoke();
        fx.notifyPoke();
        DesktopPose poked = fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false);
        check(poked.fx().electricArc() > 0.7F, "Three consecutive pokes surge pale electric arcs");
        for (int i = 0; i < 32; i++) fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false);
        check(fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false).fx().electricArc() == 0F,
                "Poke electric arc decays to zero after cooldown");

        DesktopPose dragPose = motion.advance(0.02, false, true, false, 500, 500);
        fx.apply(0.02, dragPose, 100, 100, 0, false, false);
        DesktopPose whipped = dragPose;
        for (int i = 1; i <= 12; i++) {
            whipped = fx.apply(0.02, dragPose, 100 + i * 35.0, 100, 0, false, false);
        }
        check(whipped.fx().electricArc() > 0.2F && whipped.fx().glitchIntensity() > 0.2F,
                "Rapid drag whipping sparks both electric arc and phase glitch");

        DesktopPose holoStart = base;
        for (int i = 0; i < 8; i++) {
            holoStart = fx.apply(0.05, base, motion.x(), motion.y(), 0, true, false);
        }
        check(holoStart.fx().hologramAlpha() > 0.85F && !fx.consumeDismissGesture(),
                "Thinking state raises holographic projection without premature dismiss");
        DesktopPose holoEnd = fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false);
        check(fx.consumeDismissGesture(), "Reply readiness queues hologram hand-sweep dismiss gesture once");
        check(!fx.consumeDismissGesture(), "Dismiss gesture flag is single-shot consumed");
        DesktopPose holoWipe = holoEnd;
        for (int i = 0; i < 4; i++) holoWipe = fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false);
        check(holoWipe.fx().hologramDismiss() > 0.1F, "Dismiss animation advances hologram wipe progress");
        for (int i = 0; i < 12; i++) holoWipe = fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false);
        check(holoWipe.fx().hologramAlpha() == 0F && holoWipe.fx().hologramDismiss() == 0F,
                "Hologram clears cleanly after dismiss animation");

        fx.notifyExternalObservation();
        DesktopPose observed = fx.apply(0.05, base, motion.x(), motion.y(), 0, false, false);
        check(observed.fx().hologramAlpha() > 0F, "External desktop observation opens holographic projection");

        // Advance well past stillness/nightfall cooldown (~24s) to trigger late-night Gaze Blink deterministically
        DesktopPose blinkPeak = base;
        boolean sawGazeBlink = false;
        for (int i = 0; i < 550; i++) {
            DesktopPose step = fx.apply(0.05, base, motion.x(), motion.y(), 25.0, false, false);
            if (step.fx().bodyDissolve() > 0.80F && step.fx().eyeBoost() > 0.70F && step.fx().eyeTrail() > 0.35F) {
                sawGazeBlink = true;
                blinkPeak = step;
                break;
            }
        }
        check(sawGazeBlink && blinkPeak.fx().bodyDissolve() <= 1F,
                "Late-night stillness triggers Gaze Blink spectral body dissolve while amplifying luminous eyes");
    }

    private static void glassCrackGeneration() {
        List<DesktopGlassCracks.Segment> first = DesktopGlassCracks.generate(42, 0.62F, 0.34F, 0.155F);
        List<DesktopGlassCracks.Segment> repeat = DesktopGlassCracks.generate(42, 0.62F, 0.34F, 0.155F);
        List<DesktopGlassCracks.Segment> other = DesktopGlassCracks.generate(43, 0.62F, 0.34F, 0.155F);
        check(!first.isEmpty() && first.size() <= 96, "Glass cracks produce bounded localized web segments");
        check(first.equals(repeat) && !first.equals(other), "Glass crack generation is deterministic per seed");
        for (DesktopGlassCracks.Segment seg : first) {
            check(Float.isFinite(seg.x1()) && Float.isFinite(seg.y1())
                            && seg.x1() >= 0.03F && seg.x1() <= 0.97F
                            && seg.y1() >= 0.03F && seg.y1() <= 0.97F
                            && seg.x2() >= 0.03F && seg.x2() <= 0.97F
                            && seg.y2() >= 0.03F && seg.y2() <= 0.97F
                            && seg.order() >= 0F && seg.order() <= 1F
                            && seg.thickness() > 0F && seg.thickness() <= 1F
                            && seg.seed() >= 0F && seg.seed() <= 1F,
                    "Crack segment geometry stays strictly inside safe normalized canvas margin");
        }
    }

    private static void expect(Class<? extends Throwable> type, Runnable action) {
        try { action.run(); } catch (Throwable error) { check(type.isInstance(error), "Expected " + type); return; }
        throw new AssertionError("Expected failure: " + type);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        checks++;
    }
}
