package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopActionDirector;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind;

import java.util.function.Consumer;

/** Routes an observed contact to one reaction; the window owns capture, not interaction policy. */
public final class DesktopClickInteractions {
    private final DesktopActionDirector animations;
    private final DesktopFxDirector fx;
    private final DesktopPetActions actions;
    private final DesktopPokeCadence cadence = new DesktopPokeCadence();
    private final DesktopKnockEcho echo = new DesktopKnockEcho();
    private final Consumer<DesktopPetActions.SoundCue> sound;
    private final int trust;
    private DesktopPointerTarget target = DesktopPointerTarget.DEFAULT;
    private DesktopAction targetedAction = DesktopAction.NONE;

    public DesktopClickInteractions(DesktopActionDirector animations, DesktopFxDirector fx, DesktopPetActions actions,
                                    Consumer<DesktopPetActions.SoundCue> sound, int trust) {
        this.sound = sound;
        this.animations = animations;
        this.fx = fx;
        this.actions = actions;
        this.trust = trust;
    }

    public void headPat() {
        if (animations.headPat(trust) == DesktopAction.HEAD_PAT) fx.blink(false);
    }

    public DesktopPose aim(DesktopPose pose, float u, float v, int hand) {
        if (targetedAction != DesktopAction.NONE && pose.action().action() == targetedAction)
            return pose.pointingAt(target.x(), target.y(), target.handSide()).withLook((target.x() - .5F) * 35, (target.y() - .28F) * 30);
        return pose.pointingAt(u, v, hand);
    }

    /** Only unclaimed body taps may seed the next double-click. */
    public boolean tap(DesktopClickRecognizer.Release tap, DesktopPose pose, DesktopMotion motion, long now) {
        if (pose.eating() || pose.crossing() != null || !DesktopPropClick.exposed(pose, tap.u())) return false;
        target = DesktopHitZone.target(tap.u(), tap.v(), pose.facing());
        var prop = DesktopPropClick.at(pose, tap.u(), tap.v());
        if (prop != DesktopPropClick.NONE) {
            cadence.reset();
            touchProp(prop, pose, motion, now);
            return false;
        }
        var zone = DesktopHitZone.at(tap.u(), tap.v(), pose);
        if (zone == DesktopHitZone.OUTSIDE || motion.riftTeleporting()) return false;
        long nowMs = now / 1_000_000;
        boolean pair = tap.kind() == DesktopClickRecognizer.Kind.CLICK_DOUBLE_TAP;
        if (echo.answer(pair, nowMs)) {
            cadence.reset();
            target = new DesktopPointerTarget(.5F, .28F);
            gesture(DesktopAction.KNOCK_REPLY);
            sound.accept(DesktopPetActions.SoundCue.KNOCK);
            say(Kind.KNOCK_ECHO, now);
            return false;
        }
        var beat = cadence.tap(nowMs);
        fx.notifyPoke(cadence.count());
        if (beat == DesktopPokeCadence.Beat.EVADE && motion.evadeWithRift()) {
            say(Kind.POKE_EVADE, now);
            return false;
        }
        if (beat != DesktopPokeCadence.Beat.NORMAL) {
            stepAside(motion, tap.u() < .5F ? 1 : -1);
            say(Kind.POKE_ESCALATE, now);
            return false;
        }
        if (pair) {
            gesture(DesktopAction.NOD);
            return false;
        }
        switch (zone) {
            case EYES -> {
                if (trust >= 100) fx.blink(true);
                else { gesture(DesktopAction.EYE_FLINCH); fx.flinch(); }
                say(Kind.EYE_POKE, now);
            }
            case HEAD -> headPat();
            case SHOULDER -> { gesture(DesktopAction.SHOULDER_TURN); say(Kind.SHOULDER_TAP, now); }
            case HAND -> { gesture(DesktopAction.HAND_TAP); say(Kind.HAND_TAP, now); }
            case FOOT -> {
                boolean seated = pose.sitting() > 0;
                gesture(seated ? DesktopAction.FOOT_TUCK : DesktopAction.FOOT_STEP);
                actions.dialogueEvent(new DesktopDialogueEvent(Kind.FOOT_POKE, now).withDetail(seated ? "seated" : "standing"));
            }
        }
        return true;
    }

    private void touchProp(DesktopPropClick prop, DesktopPose pose, DesktopMotion motion, long now) {
        switch (prop) {
            case CUBE -> {
                if (animations.interruptProp(DesktopAction.POCKET_CUBE)) { fx.flinch(); say(Kind.CUBE_POKE_SHATTER, now); }
            }
            case RIFT, RIFT_STEP -> {
                if (prop == DesktopPropClick.RIFT ? animations.interruptProp(DesktopAction.RIFT) : motion.closeRift()) {
                    fx.riftClosed();
                    sound.accept(DesktopPetActions.SoundCue.RIFT);
                    say(Kind.RIFT_CLICK_CLOSE, now);
                }
            }
            case HOLOGRAM -> {
                if (fx.dismissHologram()) { gesture(DesktopAction.HOLOGRAM_DISMISS); say(Kind.HOLOGRAM_POKE, now); }
            }
            case PEEK -> {
                int side = pose.action().action().peekSide();
                stepAside(motion, side == 0 ? (target.x() < .5F ? 1 : -1) : side);
                say(Kind.PEEK_CAUGHT, now);
            }
        }
    }

    private long nextCall = Long.MIN_VALUE;

    public boolean middleCall(DesktopPose pose, float u, float v, long now) {
        if (!visibleBody(pose, u, v)) return false;
        if (now >= nextCall) {
            nextCall = now + 8_000_000_000L;
            target = DesktopHitZone.target(u, v, pose.facing());
            gesture(DesktopAction.NOD);
            say(Kind.MIDDLE_CLICK_CALL, now);
        }
        return true;
    }

    public static boolean visibleBody(DesktopPose pose, float u, float v) {
        return !pose.dragging() && !pose.eating() && pose.crossing() == null && pose.fx().riftPhase() == DesktopVisualFx.RIFT_NONE
                && DesktopPropClick.exposed(pose, u) && DesktopHitZone.at(u, v, pose) != DesktopHitZone.OUTSIDE;
    }

    public void knocked(long now) { echo.arm(now / 1_000_000); }
    public void interrupt() { echo.cancel(); cadence.reset(); targetedAction = DesktopAction.NONE; }

    private void stepAside(DesktopMotion motion, int side) {
        gesture(side < 0 ? DesktopAction.DODGE_LEFT : DesktopAction.DODGE_RIGHT);
        motion.dodge(side);
    }

    private void gesture(DesktopAction action) { if (animations.reactToClick(action)) targetedAction = action; }
    private void say(Kind kind, long now) { actions.dialogueEvent(new DesktopDialogueEvent(kind, now)); }
}
