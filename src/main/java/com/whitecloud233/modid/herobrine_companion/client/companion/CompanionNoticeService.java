package com.whitecloud233.modid.herobrine_companion.client.companion;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.client.companion.access.CompanionJournalWriter;
import com.whitecloud233.modid.herobrine_companion.client.companion.access.ExternalAccessSettings;
import com.whitecloud233.modid.herobrine_companion.client.companion.time.CompanionSchedule;
import com.whitecloud233.modid.herobrine_companion.client.event.ClientHooks;
import com.whitecloud233.modid.herobrine_companion.client.service.AIService;
import com.whitecloud233.modid.herobrine_companion.client.service.LLMConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class CompanionNoticeService {
    private static final CompanionNoticeService INSTANCE = new CompanionNoticeService();
    private CompanionSchedule schedule;
    private UUID player;
    private long generation;
    private CompletableFuture<String> pending;
    private String lastLine = "";

    private CompanionNoticeService() { }
    public static CompanionNoticeService get() { return INSTANCE; }
    public String lastLine() { return lastLine; }

    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (!mc.player.getUUID().equals(player)) {
            player = mc.player.getUUID();
            generation++;
            schedule = new CompanionSchedule(System.nanoTime());
        }
        var options = CompanionPreferences.get();
        if (!options.aiNotices() && pending != null && !pending.isDone()) {
            generation++;
            pending.cancel(false);
            pending = null;
        }
        if (com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().active()) {
            // Consume scheduled ticks even during desktop quiet periods. The unified dispatcher
            // decides whether to speak now; there is no overdue timer to replay on focus return.
            String kind = schedule.poll(System.nanoTime(), options.noticeMinutes(), options.greeting(), true);
            if (kind != null) deliver(kind);
            return;
        }
        var hero = CompanionPresentation.hero();
        boolean desktop = com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().away();
        boolean ready = (pending == null || pending.isDone()) && (desktop || hero != null && !hero.isChallengeActiveState())
                && (!desktop || com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().ordinaryNoticeAllowed())
                && mc.screen == null && (!options.trackTime() || PlaytimeTracker.get().snapshot().online());
        String kind = schedule.poll(System.nanoTime(), options.noticeMinutes(), options.greeting(), ready);
        if (kind != null) deliver(kind);
    }

    public void deliver(String kind) {
        Minecraft mc = Minecraft.getInstance();
        var desktopController = com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get();
        if (desktopController.active()) {
            if (!kind.equals("welcome")) desktopController.periodicDialogue();
            return;
        }
        if (mc.player == null || mc.level == null || pending != null && !pending.isDone()) return;
        var time = PlaytimeTracker.get().snapshot();
        String fallback = kind.equals("welcome")
                ? Component.translatable(time.offlineKnown() ? "message.herobrine_companion.companion.welcome_back" : "message.herobrine_companion.companion.welcome_first",
                        CompanionContext.duration(time.previousOfflineMillis())).getString()
                : Component.translatable("message.herobrine_companion.companion.periodic", CompanionContext.duration(time.sessionMillis())).getString();
        boolean local = !ClientHooks.isApiEnabled();
        boolean configured = local ? LLMConfig.isLocalModelConnected() : !LLMConfig.isSetupIncompleteOrInvalid();
        long token = generation;
        boolean desktop = com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().active();
        long presence = com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().presenceGeneration();
        if (CompanionPreferences.get().aiNotices() && configured) {
            String prompt = (kind.equals("welcome") ? "The player returned to the world. Greet them using only the measured offline duration. "
                    : "Offer one brief companionship comment after the configured playtime interval. ")
                    + "Do not use tools, guilt the player, invent offline activity, or ask them to keep playing.\n" + CompanionContext.describe("");
            pending = AIService.companionLine(prompt, mc.player.getUUID(), local);
            pending.whenComplete((reply, error) -> mc.execute(() -> {
                if (token != generation || mc.player == null || !mc.player.getUUID().equals(player)
                        || presence != com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().presenceGeneration()) return;
                if (desktop && !com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().ordinaryNoticeAllowed()) return;
                if (error != null) return;
                publish(reply != null && !reply.isBlank() ? reply : fallback, kind);
            }));
        } else publish(fallback, kind);
    }

    private void publish(String text, String kind) {
        lastLine = text;
        CompanionPresentation.say(text);
        if (!com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().active())
            journal(kind.equals("welcome") ? Component.translatable("message.herobrine_companion.companion.return_heading").getString() + "\n" + text : text);
    }

    public void logout() {
        if (player == null) return;
        var time = PlaytimeTracker.get().snapshot();
        journal(Component.translatable("message.herobrine_companion.companion.logout_note", CompanionContext.duration(time.sessionMillis())).getString());
        generation++;
        if (pending != null) pending.cancel(false);
        pending = null;
        player = null;
        lastLine = "";
        schedule = null;
    }

    private static void journal(String text) {
        var policy = ExternalAccessSettings.policy();
        if (!policy.snapshot().diary()) return;
        long revision = policy.snapshot().revision();
        CompanionIo.submit(() -> policy.withPermission(revision, snapshot ->
                new CompanionJournalWriter(policy).write("diary", text, Instant.now(), true)))
                .thenAccept(path -> {
                    if (path != null) {
                        Minecraft.getInstance().execute(() ->
                                com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().notifyJournalWritten("diary"));
                    }
                })
                .exceptionally(error -> { LogUtils.getLogger().warn("Companion diary write skipped or failed", error); return null; });
    }
}
