package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.*;
import java.util.regex.Pattern;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind.*;

/** Conservative, visit-local facts from explicit player statements. Assistant text is never evidence. */
public final class DesktopDialogueFacts {
    private static final Pattern SHARED = Pattern.compile("^(?:上次我们一起|还记得我们一起|last time we |remember when we ).{2,160}$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FINISHED = Pattern.compile("^(?:我刚(?:刚)?(?:完成了|做完了|做好了)|i (?:just )?(?:finished|completed) ).{1,120}$", Pattern.CASE_INSENSITIVE);
    private static final Pattern NAMED = Pattern.compile("^(?:这里就叫|这个位置就叫|这个角落就叫|let(?:'s| us) call this (?:place )?)[：: ]?[“\"]?([^”\"。.!?？]{1,24})[”\"]?[。.!]?$", Pattern.CASE_INSENSITIVE);
    private final Map<DesktopDialogueEvent.Kind, String> facts = new EnumMap<>(DesktopDialogueEvent.Kind.class);
    private DesktopDialogueLocation liked, named;
    private String placeName = "";
    private Boolean stories;
    private DesktopBuildPlan buildPlan;
    private long completedAt = Long.MIN_VALUE;

    public synchronized void user(String text, DesktopDialogueLocation here, List<DesktopActiveTopic.Entry> active, long now) {
        if (text == null || text.isBlank()) return;
        String value = text.strip();
        String exact = value.toLowerCase(Locale.ROOT).replaceAll("[。.!！]+$", "");
        if (buildPlan != null && buildPlan.endedBy(value)) buildPlan = null;
        var statedPlan = DesktopBuildPlan.stated(value);
        if (statedPlan != null) buildPlan = statedPlan;
        if (SHARED.matcher(value).matches() && !value.contains("？") && !value.contains("?")) facts.put(SHARED_MEMORY, clip(value));
        if (now != Long.MIN_VALUE && FINISHED.matcher(value).matches() && !value.contains("？") && !value.contains("?")) {
            facts.put(COMPLETED_TASK, clip(value));
            completedAt = now;
        }
        if (Set.of("我喜欢小故事", "我想听小故事", "我喜欢怪谈", "讲个小故事", "讲个短故事", "i like short stories", "tell me a short story").contains(exact)) {
            stories = true;
            facts.put(PREFERENCE, clip(value));
        }
        if (Set.of("不要讲故事", "不想听故事", "no stories", "stop telling stories").contains(exact)) {
            stories = false;
            facts.remove(PREFERENCE);
        }
        if (here != null && Set.of("我喜欢这个位置", "我喜欢这里", "这个位置我喜欢", "i like this spot", "i like this place").contains(exact)) liked = here;
        var name = NAMED.matcher(value);
        if (here != null && name.matches()) { named = here; placeName = name.group(1).strip(); }
        if (!active.isEmpty() && explicitlyContinues(exact)) {
            var last = active.get(active.size() - 1);
            if (!last.application() && last.source() != DesktopDialogueEvent.Source.FICTION)
                facts.put(TOPIC_REJOIN, clip(last.text()));
        }
    }

    public synchronized List<DesktopDialogueEvent> candidates(long now, DesktopDialogueLocation here, boolean storyPreference) {
        List<DesktopDialogueEvent> result = new ArrayList<>();
        if (buildPlan != null) result.add(new DesktopDialogueEvent(buildPlan.library() ? BUILD_PLAN : PROJECT_PLAN, now).withDetail(buildPlan.subject()));
        facts.forEach((kind, fact) -> {
            if (kind != COMPLETED_TASK || recentCompletion(now)) result.add(new DesktopDialogueEvent(kind, now).withDetail(fact));
        });
        if (here != null && here.equals(liked)) result.add(new DesktopDialogueEvent(PLACE_LIKED, now).withLocation(here));
        if (here != null && here.equals(named)) result.add(new DesktopDialogueEvent(PLACE_NAMED, now).withLocation(here).withDetail(placeName));
        if (stories(storyPreference)) result.add(new DesktopDialogueEvent(STORY, now));
        if (buildPlan != null || facts.containsKey(SHARED_MEMORY)) result.add(new DesktopDialogueEvent(NEXT_TRIP, now));
        return result;
    }

    public synchronized boolean relevant(DesktopDialogueEvent event, DesktopDialogueLocation here, boolean storyPreference, long now) {
        return switch (event.kind()) {
            case PLACE_LIKED -> here != null && here.equals(liked) && here.equals(event.location());
            case PLACE_NAMED -> here != null && here.equals(named) && here.equals(event.location()) && event.detail().equals(placeName);
            case STORY -> stories(storyPreference);
            case BUILD_PLAN, PROJECT_PLAN -> buildPlan != null && event.detail().equals(buildPlan.subject())
                    && (event.kind() == BUILD_PLAN) == buildPlan.library();
            case NEXT_TRIP -> buildPlan != null || facts.containsKey(SHARED_MEMORY);
            case COMPLETED_TASK -> recentCompletion(now) && Objects.equals(facts.get(COMPLETED_TASK), event.detail());
            default -> !event.kind().memory() || Objects.equals(facts.get(event.kind()), event.detail());
        };
    }
    public synchronized void invalidatePlaces(com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene scene) {
        if (liked != null && !liked.exists(scene)) liked = null;
        if (named != null && !named.exists(scene)) { named = null; placeName = ""; }
    }
    public synchronized void confirmName(DesktopDialogueLocation place, String name) { if (place != null && name != null && !name.isBlank()) { named = place; placeName = name; } }
    public synchronized void clearPlaces() { liked = named = null; placeName = ""; }
    public synchronized boolean stories(boolean configured) { return stories == null ? configured : stories; }
    public synchronized void storySettingChanged() { stories = null; facts.remove(PREFERENCE); }
    public synchronized String placeName() { return placeName; }
    private boolean recentCompletion(long now) { return completedAt != Long.MIN_VALUE && now >= completedAt && now - completedAt < 10 * 60_000_000_000L; }
    private static boolean explicitlyContinues(String text) {
        return Set.of("继续", "然后呢", "后来呢", "接着说", "我也这么觉得", "继续这个话题", "go on", "then what", "tell me more", "i agree").contains(text.replaceAll("[？?]+$", ""));
    }
    private static String clip(String value) {
        return value.codePointCount(0, value.length()) > 120 ? value.substring(0, value.offsetByCodePoints(0, 120)) : value;
    }
}
