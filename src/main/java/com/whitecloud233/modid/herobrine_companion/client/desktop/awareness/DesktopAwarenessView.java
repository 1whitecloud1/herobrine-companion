package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import java.util.List;

public record DesktopAwarenessView(String phase, String summary, String toggle, String detailsLabel,
                                   String backLabel, String appsLabel, String overviewLabel, String details,
                                   List<AppDetail> apps, long policyVersion) {
    public record AppDetail(String id, String label, String details) { }
    public DesktopAwarenessView { apps = List.copyOf(apps); }
}
