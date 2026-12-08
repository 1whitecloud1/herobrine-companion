package com.whitecloud233.modid.herobrine_companion.client.companion;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.client.companion.time.PlayHistoryStore;
import com.whitecloud233.modid.herobrine_companion.client.companion.time.PlaySessionClock;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.loading.FMLPaths;

import java.util.UUID;

public final class PlaytimeTracker {
    private static final PlaySessionClock.Snapshot EMPTY = new PlaySessionClock.Snapshot(0, 0, 0, false, false, false);
    private static final PlaytimeTracker INSTANCE = new PlaytimeTracker();
    private UUID player;
    private PlaySessionClock clock;
    private volatile PlaySessionClock.Snapshot published = EMPTY;
    private long generation;
    private long nextSave;
    private boolean writable;
    private String error = "";

    private PlaytimeTracker() { }
    public static PlaytimeTracker get() { return INSTANCE; }

    public void begin(UUID id) {
        if (id.equals(player)) return;
        end();
        player = id;
        long token = ++generation;
        long startMillis = System.currentTimeMillis();
        long startNanos = System.nanoTime();
        CompanionIo.submit(() -> store().load(id)).whenComplete((saved, failure) -> Minecraft.getInstance().execute(() -> {
            if (token != generation || !id.equals(player)) return;
            writable = failure == null;
            error = failure == null ? "" : "Cannot read playtime record; existing file preserved";
            clock = new PlaySessionClock(saved == null ? PlaySessionClock.Saved.EMPTY : saved, startMillis, startNanos);
            published = clock.snapshot();
            nextSave = 0;
            if (failure != null) LogUtils.getLogger().warn(error, failure);
        }));
    }

    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !CompanionPreferences.get().trackTime()) {
            if (player != null) end();
            return;
        }
        if (!mc.player.getUUID().equals(player)) begin(mc.player.getUUID());
        if (clock == null) return;
        long now = System.nanoTime();
        clock.update(System.currentTimeMillis(), now);
        published = clock.snapshot();
        if (now >= nextSave) { nextSave = now + 30_000_000_000L; persist(clock.checkpoint()); }
    }

    public void end() {
        if (clock != null) persist(clock.stop(System.currentTimeMillis(), System.nanoTime()));
        generation++;
        clock = null;
        published = EMPTY;
        player = null;
        writable = false;
    }

    public PlaySessionClock.Snapshot snapshot() { return published; }
    public String error() { return error; }

    private void persist(PlaySessionClock.Saved saved) {
        if (!writable || player == null) return;
        UUID id = player;
        CompanionIo.submit(() -> { store().save(id, saved); return null; })
                .exceptionally(failure -> { LogUtils.getLogger().warn("Cannot save companion playtime", failure); return null; });
    }

    private static PlayHistoryStore store() {
        return new PlayHistoryStore(FMLPaths.CONFIGDIR.get().resolve("herobrine_companion/playtime"));
    }
}
