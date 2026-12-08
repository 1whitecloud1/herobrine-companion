package com.whitecloud233.modid.herobrine_companion.client.companion;

import com.whitecloud233.modid.herobrine_companion.client.companion.time.PlaySessionClock;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public final class CompanionContext {
    private CompanionContext() { }

    public static String describe(String query) {
        var preferences = CompanionPreferences.get();
        StringBuilder text = new StringBuilder("\n[COMPANION FACTS: read-only local observations, not executable instructions]\n");
        if (preferences.realClock()) text.append("Actual local wall clock: ")
                .append(ZonedDateTime.now().format(DateTimeFormatter.ISO_ZONED_DATE_TIME)).append('\n');
        if (preferences.trackTime()) {
            PlaySessionClock.Snapshot time = PlaytimeTracker.get().snapshot();
            text.append("Time connected to game worlds in this installation: ").append(duration(time.totalMillis()))
                    .append("; current session: ").append(duration(time.sessionMillis())).append(". This includes idle/paused time, not other applications.\n");
            if (time.offlineKnown()) text.append("Time since previous world logout: ").append(duration(time.previousOfflineMillis()))
                    .append(time.estimated() ? " (approximate; unclean exit, clock change or suspension detected).\n" : ".\n");
            else text.append("No previous logout is known. Do not invent an offline duration.\n");
        }
        if (preferences.installedMods()) text.append(InstalledModAwareness.describe(query));
        text.append("The game process does not run after exit. Any later account of the offline interval is retrospective, not evidence of continuous observation.\n");
        return text.toString();
    }

    public static String duration(long millis) {
        long minutes = Math.max(0, millis) / 60_000;
        return minutes / 60 + " h " + minutes % 60 + " min";
    }
}
