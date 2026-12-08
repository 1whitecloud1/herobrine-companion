package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.*;
import java.util.random.RandomGenerator;

/** Selects resource keys; the lifetime of this object is the game run, not a single crossing. */
public final class DesktopDialogueSelector {
    public record Selection(DesktopDialogueEvent event, String key) { }
    public enum Suppression { NONE, SKIPPED, MEMORY_USED, TOPIC_COOLDOWN, RUN_MILESTONE, REMINDER_COOLDOWN, APP_COOLDOWN }
    private final Set<String> used = new HashSet<>(), skipped = new HashSet<>(), visitedMemories = new HashSet<>();
    private final Set<DesktopDialogueEvent.Kind> onceRun = EnumSet.noneOf(DesktopDialogueEvent.Kind.class);
    private final Map<String, Long> topics = new HashMap<>(), apps = new HashMap<>();
    private final ArrayDeque<String> recent = new ArrayDeque<>();
    private final ArrayDeque<DesktopDialoguePreferences.Category> recentCategories = new ArrayDeque<>();
    private final DesktopDialogueBalance balance = new DesktopDialogueBalance();
    private long lastReminder = Long.MIN_VALUE;

    public Selection select(DesktopDialogueEvent event, long now, RandomGenerator random, boolean explicit) {
        return select(event, now, random, explicit, key -> true);
    }

    public Selection select(DesktopDialogueEvent event, long now, RandomGenerator random, boolean explicit,
                            java.util.function.Predicate<String> acceptable) {
        var kind = event.kind();
        if (suppression(event, now, explicit) != Suppression.NONE) return null;
        int start = random.nextInt(variants(kind));
        for (int i = 0; i < variants(kind); i++) {
            int variant = (i + start) % variants(kind);
            if (!fitsContact(event, variant)) continue;
            String key = "gui.herobrine_companion.desktop.dialogue.line." + kind.key() + "." + variant;
            if (!used.contains(key) && acceptable.test(key)) return new Selection(event, key);
        }
        return null;
    }

    private static boolean fitsContact(DesktopDialogueEvent event, int variant) {
        if (event.kind() == DesktopDialogueEvent.Kind.DRAG_HOLD_COMPLAINT)
            return event.detail().isEmpty() || (variant == 2) == event.detail().equals("drop");
        if (event.kind() == DesktopDialogueEvent.Kind.FOOT_POKE)
            return !(variant == 2 && event.detail().equals("standing") || variant == 1 && event.detail().equals("seated"));
        return true;
    }

    public Suppression suppression(DesktopDialogueEvent event, long now, boolean explicit) {
        var kind = event.kind();
        if (!explicit) {
            if (skipped(event)) return Suppression.SKIPPED;
            if (kind.memory() && visitedMemories.contains(event.topicId())) return Suppression.MEMORY_USED;
            if (kind.ordinary && cooling(topics.get(kind.topic), now, kind.topic.equals("time") ? 60 : 45)) return Suppression.TOPIC_COOLDOWN;
        }
        if (kind == DesktopDialogueEvent.Kind.NIGHT && onceRun.contains(kind)) return Suppression.RUN_MILESTONE;
        if (kind.reminder() && cooling(lastReminder == Long.MIN_VALUE ? null : lastReminder, now, 90)) return Suppression.REMINDER_COOLDOWN;
        if (kind.application() && cooling(apps.get(event.appId()), now, 60)) return Suppression.APP_COOLDOWN;
        return Suppression.NONE;
    }

    public List<DesktopDialogueEvent> rank(Collection<DesktopDialogueEvent> candidates, long now, RandomGenerator random) {
        return rank(candidates, now, random, event -> true);
    }

    public List<DesktopDialogueEvent> rank(Collection<DesktopDialogueEvent> candidates, long now, RandomGenerator random,
                                            java.util.function.Predicate<DesktopDialogueEvent> eligible) {
        var available = candidates.stream().filter(e -> e.fresh(now) && suppression(e, now, false) == Suppression.NONE)
                .filter(eligible).toList();
        var groups = new EnumMap<DesktopDialogueBalance.Group, List<DesktopDialogueEvent>>(DesktopDialogueBalance.Group.class);
        var result = new ArrayList<DesktopDialogueEvent>();
        for (var event : available) if (!event.kind().ordinary) result.add(event);
        result.sort(Comparator.comparingLong(DesktopDialogueEvent::createdNanos).reversed());
        var discoveries = available.stream().filter(e -> e.kind().ordinary && e.kind().priority() == 2
                && !e.kind().memory()).sorted(Comparator.comparingLong(DesktopDialogueEvent::createdNanos).reversed()).toList();
        result.addAll(discoveries);
        for (var event : available) {
            if (event.kind().ordinary && !discoveries.contains(event))
                groups.computeIfAbsent(DesktopDialogueBalance.group(event.kind()), key -> new ArrayList<>()).add(event);
        }
        // Pick categories before their candidates so a category with more event kinds gets no extra tickets.
        while (!groups.isEmpty()) {
            double ticket = random.nextDouble() * groups.keySet().stream().mapToDouble(balance::weight).sum();
            var chosen = groups.keySet().iterator().next();
            for (var group : groups.keySet()) {
                chosen = group;
                ticket -= balance.weight(group);
                if (ticket <= 0) break;
            }
            record Scored(DesktopDialogueEvent event, double score) { }
            groups.remove(chosen).stream().map(e -> {
                double novelty = recent.contains(e.kind().topic) ? -35 : 15;
                double categoryPenalty = e.kind().category() == recentCategories.peekLast() ? 110
                        : recentCategories.contains(e.kind().category()) ? 15 : 0;
                double freshness = Math.max(0, 10 - (now - e.createdNanos()) / 3_000_000_000.0);
                return new Scored(e, e.kind().priority() * 100 + novelty + freshness - categoryPenalty + random.nextDouble() * 10);
            }).sorted(Comparator.comparingDouble(Scored::score).reversed()).map(Scored::event).forEach(result::add);
        }
        return result;
    }

    public void delivered(Selection selection, long now) {
        used.add(selection.key());
        var event = selection.event();
        balance.delivered(event.kind());
        topics.put(event.kind().topic, now);
        onceRun.add(event.kind());
        if (event.kind().reminder()) lastReminder = now;
        if (event.kind().memory()) visitedMemories.add(event.topicId());
        if (event.kind().ordinary) {
            while (recent.size() >= 3) recent.removeFirst();
            recent.addLast(event.kind().topic);
            while (recentCategories.size() >= 3) recentCategories.removeFirst();
            recentCategories.addLast(event.kind().category());
        }
        if (!event.appId().isEmpty()) apps.put(event.appId(), now);
        apps.entrySet().removeIf(e -> now >= e.getValue() && now - e.getValue() >= 60 * 60_000_000_000L);
    }

    public List<String> recentTopics() { return List.copyOf(recent); }
    public void skip(String topic) { skipped.add(topic); }
    public boolean skipped(DesktopDialogueEvent event) { return skipped.contains(event.topicId()) || skipped.contains(event.kind().topic); }
    public void newVisit() { skipped.clear(); visitedMemories.clear(); }
    public static int variants(DesktopDialogueEvent.Kind kind) {
        return kind == DesktopDialogueEvent.Kind.MUSING ? 7 : kind == DesktopDialogueEvent.Kind.CURIOSITY ? 4 : 3;
    }
    private static boolean cooling(Long last, long now, int minutes) { return last != null && now >= last && now - last < minutes * 60_000_000_000L; }
}
