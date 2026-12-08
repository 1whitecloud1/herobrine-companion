package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

public final class DesktopAwarenessPolicy {
    public enum Companionship {
        QUIET(0, 0, 0, 0), OCCASIONAL(10, 10, 3, 2), NATURAL(6, 10, 6, 4), ACTIVE(3, 6, 10, 6);

        public final int minMinutes, maxMinutes, hourlyLines, hourlyRequests;
        Companionship(int min, int max, int lines, int requests) {
            minMinutes = min; maxMinutes = max; hourlyLines = lines; hourlyRequests = requests;
        }
        public Companionship next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public record Options(boolean choiceMade, boolean enabled, Companionship companionship, Set<String> excludedApps) {
        public static final Options DEFAULT = new Options(false, false, Companionship.QUIET, Set.of());
        public Options {
            companionship = companionship == null ? Companionship.QUIET : companionship;
            LinkedHashSet<String> safe = new LinkedHashSet<>();
            if (excludedApps != null) excludedApps.stream().map(DesktopAwarenessText::identity)
                    .filter(value -> !value.isBlank()).forEach(safe::add);
            excludedApps = Set.copyOf(safe);
            enabled &= choiceMade;
        }
        public Options withEnabled(boolean value) { return new Options(true, value, companionship, excludedApps); }
        public Options withCompanionship(Companionship value) { return new Options(choiceMade, enabled, value, excludedApps); }
        public Options withExclusions(Set<String> value) { return new Options(choiceMade, enabled, companionship, value); }
    }

    public record State(long version, Options options) {
        public boolean enabled() { return options.enabled(); }
        public boolean excludes(DesktopAwarenessSnapshot.App app) {
            return app != null && (options.excludedApps().contains(DesktopAwarenessText.identity(app.id()))
                    || options.excludedApps().contains(DesktopAwarenessText.identity(app.executable()))
                    || options.excludedApps().contains(DesktopAwarenessText.identity(app.name())));
        }
    }

    private volatile State state = new State(0, Options.DEFAULT);
    private final CopyOnWriteArrayList<Runnable> listeners = new CopyOnWriteArrayList<>();

    public State snapshot() { return state; }

    public void update(Options options) {
        synchronized (this) {
            if (state.options().equals(options)) return;
            state = new State(state.version() + 1, options);
        }
        listeners.forEach(Runnable::run);
    }

    public AutoCloseable onChange(Runnable listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    public synchronized <T> T withVersion(long version, Supplier<T> action) {
        if (state.version() != version) throw new CancellationException("DESKTOP_AWARENESS_CHANGED");
        return action.get();
    }
}
