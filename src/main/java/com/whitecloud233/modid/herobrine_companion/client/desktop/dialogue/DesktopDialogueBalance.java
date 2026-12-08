package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.ArrayDeque;
import java.util.EnumMap;

/** Tracks content balance only; unavailable categories never create a reason to speak. */
public final class DesktopDialogueBalance {
    public enum Group {
        DISCOVERY(30), CHARACTER(25), MEMORIES(20), APPLICATION(15), TIME(10);
        private final int weight;
        Group(int weight) { this.weight = weight; }
    }

    private final ArrayDeque<Group> recent = new ArrayDeque<>();
    private final EnumMap<Group, Integer> counts = new EnumMap<>(Group.class);

    public static Group group(DesktopDialogueEvent.Kind kind) {
        if (kind.application()) return Group.APPLICATION;
        return switch (kind.category()) {
            case DISCOVERY -> Group.DISCOVERY;
            case CHARACTER, STORIES -> Group.CHARACTER;
            case MEMORIES -> Group.MEMORIES;
            case TIME -> Group.TIME;
        };
    }

    public double weight(Group group) {
        if (recent.isEmpty()) return group.weight;
        double share = counts.getOrDefault(group, 0) / (double) recent.size();
        double deficit = group.weight / 100.0 - share;
        double recency = recent.peekLast() == group ? .25 : 1;
        return group.weight * Math.exp(4 * deficit) * recency;
    }

    public void delivered(DesktopDialogueEvent.Kind kind) {
        if (!kind.ordinary) return;
        if (recent.size() == 20) counts.computeIfPresent(recent.removeFirst(), (group, count) -> count - 1);
        var group = group(kind);
        recent.addLast(group);
        counts.merge(group, 1, Integer::sum);
    }
}
