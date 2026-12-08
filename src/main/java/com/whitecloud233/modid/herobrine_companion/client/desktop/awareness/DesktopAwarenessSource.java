package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;

import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

public interface DesktopAwarenessSource {
    int PROCESS_LIMIT = 512;
    int WINDOW_LIMIT = 256;

    record ProcessEntry(long pid, long createdAt, String executable) {
        public ProcessEntry { executable = DesktopAwarenessText.clean(executable, 80); }
    }
    record WindowEntry(DesktopScene.WindowId id, boolean visible, boolean minimized) { }
    record ProcessSample(DesktopAwarenessSnapshot.Status status, long observedNanos, boolean truncated,
                         List<ProcessEntry> processes, List<WindowEntry> windows, boolean windowsComplete) {
        public ProcessSample {
            if (processes.size() > PROCESS_LIMIT || windows.size() > WINDOW_LIMIT) {
                truncated = true;
                status = DesktopAwarenessSnapshot.Status.PARTIAL;
            }
            processes = List.copyOf(processes.subList(0, Math.min(processes.size(), PROCESS_LIMIT)));
            windows = List.copyOf(windows.subList(0, Math.min(windows.size(), WINDOW_LIMIT)));
        }
    }
    record FocusSample(DesktopAwarenessSnapshot.Status status, long observedNanos, long handle,
                       long pid, long createdAt, DesktopAwarenessSnapshot.FocusKind kind, boolean fullscreen) { }
    record SceneInput(DesktopScene geometry, Set<Long> companionWindows, long chatWindow) {
        public static final SceneInput EMPTY = new SceneInput(null, Set.of(), 0);
        public SceneInput { companionWindows = Set.copyOf(companionWindows); }
    }

    long ownPid();
    ProcessSample processes(SceneInput scene, BooleanSupplier allowed);
    FocusSample focus(SceneInput scene);
}
