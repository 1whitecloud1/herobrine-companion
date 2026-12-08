package com.whitecloud233.herobrine_companion.desktop;

import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = HerobrineCompanion.MODID)
public final class DesktopDepartureEvents {
    private DesktopDepartureEvents() { }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 == 0) DesktopDepartureService.tick(event.getServer());
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) DesktopDepartureService.recoverOwner(player.server, player.getUUID());
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) DesktopDepartureService.recoverOwner(player.server, player.getUUID());
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent event) { DesktopDepartureService.stopping(event.getServer()); }
    @SubscribeEvent public static void hurt(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof HeroEntity hero && DesktopDepartureService.parked(hero)) event.setCanceled(true);
    }
    @SubscribeEvent public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof HeroEntity hero) || hero.getOwnerUUID() == null) return;
        var departure = DesktopDepartureStore.get(event.getLevel().getServer()).find(hero.getOwnerUUID());
        if (departure != null && !departure.hero().equals(hero.getUUID())) event.setCanceled(true);
    }
}
