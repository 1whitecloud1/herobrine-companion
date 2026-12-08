package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSnapshot.*;

public final class DesktopAppResolver {
    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("chrome.exe", "Chrome"), Map.entry("msedge.exe", "Microsoft Edge"),
            Map.entry("firefox.exe", "Firefox"), Map.entry("idea64.exe", "IntelliJ IDEA"),
            Map.entry("code.exe", "Visual Studio Code"), Map.entry("discord.exe", "Discord"),
            Map.entry("spotify.exe", "Spotify"), Map.entry("explorer.exe", "Windows Explorer"),
            Map.entry("java.exe", "Java"), Map.entry("javaw.exe", "Java"),
            Map.entry("devenv.exe", "Visual Studio"), Map.entry("pycharm64.exe", "PyCharm"),
            Map.entry("rider64.exe", "Rider"), Map.entry("brave.exe", "Brave"),
            Map.entry("krita.exe", "Krita"), Map.entry("photoshop.exe", "Photoshop"),
            Map.entry("mspaint.exe", "Paint"), Map.entry("gimp-2.10.exe", "GIMP"),
            Map.entry("gimp-3.exe", "GIMP"), Map.entry("inkscape.exe", "Inkscape"));

    public App resolve(long pid, String executable, long ownPid) {
        String exe = DesktopAwarenessText.identity(executable);
        if (pid == ownPid) return new App("minecraft", "Minecraft", exe, true);
        if (exe.isBlank()) return new App("unknown:" + pid, "Unknown program", "", false);
        return new App(exe, NAMES.getOrDefault(exe, exe), exe, NAMES.containsKey(exe));
    }

    public Processes group(DesktopAwarenessSource.ProcessSample sample, long ownPid, DesktopAwarenessPolicy.State policy) {
        if (!policy.enabled()) return Processes.empty(Status.DISABLED);
        Map<String, List<DesktopAwarenessSource.ProcessEntry>> grouped = new LinkedHashMap<>();
        Map<String, App> apps = new LinkedHashMap<>();
        for (var process : sample.processes()) {
            App app = resolve(process.pid(), process.executable(), ownPid);
            if (policy.excludes(app)) continue;
            apps.put(app.id(), app);
            grouped.computeIfAbsent(app.id(), ignored -> new ArrayList<>()).add(process);
        }
        List<Group> result = new ArrayList<>();
        for (var entry : grouped.entrySet()) {
            var pids = entry.getValue().stream().map(DesktopAwarenessSource.ProcessEntry::pid).toList();
            List<DesktopScene.WindowId> windows = new ArrayList<>();
            boolean visible = false, minimized = false;
            for (var window : sample.windows()) if (pids.contains(Integer.toUnsignedLong(window.id().process()))) {
                windows.add(window.id());
                visible |= window.visible() && !window.minimized();
                minimized |= window.minimized();
            }
            WindowState state = visible ? WindowState.VISIBLE : minimized ? WindowState.MINIMIZED
                    : sample.windowsComplete() ? WindowState.NO_VISIBLE_WINDOW : WindowState.UNKNOWN;
            result.add(new Group(apps.get(entry.getKey()), entry.getValue().stream()
                    .map(p -> new DesktopAwarenessSnapshot.Process(p.pid(), p.createdAt())).toList(), state, windows));
        }
        return new Processes(sample.status(), sample.observedNanos(), sample.truncated(), result);
    }
}
