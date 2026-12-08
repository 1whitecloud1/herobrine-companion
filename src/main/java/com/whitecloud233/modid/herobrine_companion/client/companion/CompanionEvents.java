package com.whitecloud233.modid.herobrine_companion.client.companion;

import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT)
public final class CompanionEvents {
    private static long nextTick;
    private CompanionEvents() { }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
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
