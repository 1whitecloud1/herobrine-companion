package com.whitecloud233.modid.herobrine_companion.client.companion;

import net.minecraftforge.fml.ModList;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class InstalledModAwareness {
    private record Entry(String id, String name, String version) { }
    private static List<Entry> entries;

    private InstalledModAwareness() { }

    public static synchronized String describe(String query) {
        if (entries == null) entries = ModList.get().getMods().stream()
                .map(mod -> new Entry(clean(mod.getModId()), clean(mod.getDisplayName()), clean(mod.getVersion().toString())))
                .sorted(Comparator.comparing(Entry::id)).toList();
        String needle = query == null ? "" : query.toLowerCase(Locale.ROOT);
        List<Entry> selected = entries.stream().sorted(Comparator.comparingInt((Entry entry) ->
                needle.contains(entry.id().toLowerCase(Locale.ROOT)) || needle.contains(entry.name().toLowerCase(Locale.ROOT)) ? 0 : 1)).toList();
        StringBuilder text = new StringBuilder("[LOCAL CLIENT MODS: " + entries.size() + "; not a server mod inventory]\n");
        int shown = 0;
        for (Entry entry : selected) {
            if (shown++ >= 40 || text.length() > 5000) break;
            text.append(entry.id()).append(" | ").append(entry.name()).append(" | ").append(entry.version()).append('\n');
        }
        if (entries.size() > 40) text.append("List truncated; do not claim unlisted mods are absent.\n");
        return text.toString();
    }

    private static String clean(String value) {
        String text = value.replaceAll("[\\p{Cntrl}]", " ");
        return text.length() > 100 ? text.substring(0, 100) : text;
    }
}
