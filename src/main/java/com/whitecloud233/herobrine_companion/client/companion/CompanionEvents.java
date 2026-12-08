package com.whitecloud233.herobrine_companion.client.companion;

import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT)
public final class CompanionEvents {
    private static long nextTick;
    private CompanionEvents() { }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        long now = System.nanoTime();
        if (now < nextTick) return;
        nextTick = now + 1_000_000_000L;
        PlaytimeTracker.get().tick();
        CompanionNoticeService.get().tick();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { end(); }

    public static void end() {
        CompanionNoticeService.get().logout();
        PlaytimeTracker.get().end();
    }

    public static void shutdown() { end(); CompanionIo.flush(); }
}
