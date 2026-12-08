package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.Locale;
import java.util.Objects;

/** A completed observation or an explicit user statement, never a request to perform an action. */
public record DesktopDialogueEvent(Kind kind, long createdNanos, String appId, String appName,
                                   String detail, DesktopDialogueLocation location, long policyVersion) {
    public enum Source { DESKTOP_FACT, COMPLETED_ACTION, USER_STATEMENT, FICTION, MEASURED_TIME }
    public enum Kind {
        ARRIVAL(false, "crossing"), REVISIT(false, "crossing"), RETURN(false, "crossing"),
        EDGE(true, "space"), DISPLAY(true, "space"), SEATED(true, "seat"),
        SUPPORT_LOST(false, "support"), RECOVERED(false, "recover"),
        GAME_PEEK(true, "game_window"), CLOCK_GAZE(true, "clock_gaze"),
        DRAG(false, "touch"), DRAG_AGAIN(false, "touch"),
        PAT(false, "touch"), PAT_SHY(false, "touch"), PAT_GUARDED(false, "touch"),
        EYE_POKE(false, "touch"), SHOULDER_TAP(false, "touch"), HAND_TAP(false, "touch"), FOOT_POKE(false, "touch"),
        POKE_ESCALATE(false, "touch"), POKE_EVADE(false, "touch"), KNOCK_ECHO(false, "touch"),
        CUBE_POKE_SHATTER(false, "touch"), RIFT_CLICK_CLOSE(false, "touch"), HOLOGRAM_POKE(false, "touch"), PEEK_CAUGHT(false, "touch"),
        MIDDLE_CLICK_CALL(false, "touch"), DRAG_HOLD_COMPLAINT(false, "touch"),
        CRACK_WIPED(false, "touch"), CURSOR_NUDGED(false, "touch"),
        POINTER(false, "touch"), KNOCK(true, "anomaly"), CHAIR(true, "anomaly"),
        CUBE(true, "cube"), RIFT(true, "anomaly"), CATCH(false, "support"),
        QUARTER_HOUR(true, "time"), BREAK(true, "time"), NIGHT(true, "time"), PERIODIC(true, "time"),
        REENGAGE(false, "reengage"), FOCUS_ENDED(true, "focus"),
        MUSING(true, "musing"), CURIOSITY(true, "curiosity"), CHALLENGE(true, "challenge"),
        PERSPECTIVE(true, "perspective"), POSSIBILITIES(true, "possibilities"), WORDPLAY(true, "wordplay"),
        STORY(true, "story"), NEXT_TRIP(true, "next_trip"), WINDOWS(true, "space"), NAME_PLACE(true, "place_name"),
        APP(true, "app"), APP_EDITOR(true, "app"), APP_BROWSER(true, "app"), APP_ART(true, "app"),
        APP_DWELL(true, "app"), APP_SEAT(true, "app"), APP_EXIT(true, "app"), CHAT_OPEN(false, "greeting"),
        BUILD_PLAN(true, "build"), PROJECT_PLAN(true, "build"), PLACE_LIKED(true, "place"), PLACE_NAMED(true, "place"),
        SHARED_MEMORY(true, "memory"), TOPIC_REJOIN(true, "rejoin"), PREFERENCE(true, "preference"),
        COMPLETED_TASK(true, "accomplishment");

        public final boolean ordinary;
        public final String topic;
        Kind(boolean ordinary, String topic) { this.ordinary = ordinary; this.topic = topic; }
        public String key() { return name().toLowerCase(Locale.ROOT); }
        public boolean question() { return this == CURIOSITY || this == CHALLENGE || this == NEXT_TRIP; }
        public boolean application() { return topic.equals("app") || this == CHAT_OPEN; }
        public boolean reminder() { return this == BREAK || this == NIGHT; }
        public boolean scripted() { return this == NAME_PLACE || this == CUBE || this == STORY || this == BUILD_PLAN; }
        public boolean memory() { return category() == DesktopDialoguePreferences.Category.MEMORIES; }
        public DesktopDialoguePreferences.Category category() {
            return switch (this) {
                case BUILD_PLAN, PROJECT_PLAN, PLACE_LIKED, PLACE_NAMED, SHARED_MEMORY, TOPIC_REJOIN, PREFERENCE, COMPLETED_TASK -> DesktopDialoguePreferences.Category.MEMORIES;
                case STORY -> DesktopDialoguePreferences.Category.STORIES;
                case CLOCK_GAZE, QUARTER_HOUR, BREAK, NIGHT, PERIODIC, FOCUS_ENDED -> DesktopDialoguePreferences.Category.TIME;
                case MUSING, CURIOSITY, CHALLENGE, NEXT_TRIP, PERSPECTIVE, POSSIBILITIES, WORDPLAY -> DesktopDialoguePreferences.Category.CHARACTER;
                default -> DesktopDialoguePreferences.Category.DISCOVERY;
            };
        }
        public Source source() {
            if (memory() || this == NEXT_TRIP) return Source.USER_STATEMENT;
            if (this == STORY) return Source.FICTION;
            if (category() == DesktopDialoguePreferences.Category.TIME) return Source.MEASURED_TIME;
            return switch (this) {
                case EYE_POKE, SHOULDER_TAP, HAND_TAP, FOOT_POKE, POKE_ESCALATE, POKE_EVADE, KNOCK_ECHO,
                        CUBE_POKE_SHATTER, RIFT_CLICK_CLOSE, HOLOGRAM_POKE, PEEK_CAUGHT, MIDDLE_CLICK_CALL, DRAG_HOLD_COMPLAINT,
                        GAME_PEEK, CRACK_WIPED, CURSOR_NUDGED, DRAG, DRAG_AGAIN, PAT, PAT_SHY, PAT_GUARDED, POINTER, KNOCK, CHAIR, CUBE, RIFT, CATCH, RECOVERED -> Source.COMPLETED_ACTION;
                default -> Source.DESKTOP_FACT;
            };
        }
        public int priority() { return !ordinary ? 3 : memory() || this == EDGE || this == DISPLAY || this == SEATED || this == GAME_PEEK ? 2 : 1; }
    }

    public DesktopDialogueEvent {
        Objects.requireNonNull(kind);
        appId = appId == null ? "" : appId;
        appName = appName == null ? "" : appName;
        detail = detail == null ? "" : detail;
    }
    public DesktopDialogueEvent(Kind kind, long now) { this(kind, now, "", "", "", null, -1); }
    public DesktopDialogueEvent(Kind kind, long now, String appId, String appName) { this(kind, now, appId, appName, "", null, -1); }
    public DesktopDialogueEvent withLocation(DesktopDialogueLocation value) {
        return new DesktopDialogueEvent(kind, createdNanos, appId, appName, detail, value, policyVersion);
    }
    public DesktopDialogueEvent withDetail(String value) {
        return new DesktopDialogueEvent(kind, createdNanos, appId, appName, value, location, policyVersion);
    }
    public String topicId() { return kind.topic + (kind.memory() && !detail.isBlank() ? ":" + Integer.toHexString(detail.hashCode()) : ""); }
    public boolean fresh(long now) { return now >= createdNanos && now - createdNanos <= (kind.ordinary ? 30L : 3L) * 1_000_000_000L; }
}
