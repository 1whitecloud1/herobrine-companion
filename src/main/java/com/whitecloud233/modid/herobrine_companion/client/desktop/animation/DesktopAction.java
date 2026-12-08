package com.whitecloud233.modid.herobrine_companion.client.desktop.animation;

import java.util.List;
import java.util.Locale;

public enum DesktopAction {
    NONE(0),
    WAVE(3.2F),
    NOD(2.1F), KNOCK_REPLY(1.05F),
    SHAKE_HEAD(2.4F),
    STRETCH(5.2F),
    THINK(5.8F),
    LOOK_AROUND(4.4F),
    CLAP(3.6F),
    DANCE(5.6F),
    HEAD_PAT(3.0F),
    PAT_SHY(3.0F),
    PAT_GUARDED(2.4F),
    EYE_FLINCH(.75F), SHOULDER_TURN(1.1F), HAND_TAP(.75F), FOOT_STEP(.85F), FOOT_TUCK(.9F),
    CONJURE_CHAIR(8.0F),
    RIFT(5.0F),
    KNOCK(3.8F),
    JOURNAL_WRITE(4.2F),
    WORLD_ALERT(3.8F),
    WINDOW_PEEK_LEFT(5.8F),
    WINDOW_PEEK_RIGHT(5.8F),
    GAME_WINDOW_PEEK(5.6F),
    CLOCK_GAZE(4.4F),
    LOOK_DOWN(.75F),
    WINDOW_JUMP(1.05F),
    WINDOW_CLIMB(1.15F),
    VOID_CATCH(2.4F),
    DODGE_LEFT(1.1F),
    DODGE_RIGHT(1.1F),
    FINGERTIP_MOTE(4.2F),
    CURSOR_NUDGE(1.6F),
    POCKET_CUBE(4.6F),
    HOLOGRAM_DISMISS(.85F),
    DRAG_WRIGGLE(.72F),
    LAND(.95F);

    public static final List<DesktopAction> ANIMATED = java.util.Arrays.stream(values())
            .filter(action -> action != NONE && action != LAND).toList();
    private final float duration;

    DesktopAction(float duration) { this.duration = duration; }
    public float duration() { return duration; }
    public String key() { return name().toLowerCase(Locale.ROOT); }
    public int peekSide() { return this == WINDOW_PEEK_LEFT ? -1 : this == WINDOW_PEEK_RIGHT ? 1 : 0; }
    public int dodgeSide() { return this == DODGE_LEFT ? -1 : this == DODGE_RIGHT ? 1 : 0; }
}
