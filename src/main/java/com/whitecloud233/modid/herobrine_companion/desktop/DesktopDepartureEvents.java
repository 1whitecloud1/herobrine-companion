package com.whitecloud233.modid.herobrine_companion.desktop;

import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID)
public final class DesktopDepartureEvents {
    private DesktopDepartureEvents() { }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.getServer().getTickCount() % 20 == 0) DesktopDepartureService.tick(event.getServer());
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) DesktopDepartureService.recoverOwner(player.server, player.getUUID());
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) DesktopDepartureService.recoverOwner(player.server, player.getUUID());
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent event) { DesktopDepartureService.stopping(event.getServer()); }
    @SubscribeEvent public static void hurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof HeroEntity hero && DesktopDepartureService.parked(hero)) event.setCanceled(true);
    }
    @SubscribeEvent public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof HeroEntity hero) || hero.getOwnerUUID() == null) return;
        var departure = DesktopDepartureStore.get(event.getLevel().getServer()).find(hero.getOwnerUUID());
        if (departure != null && !departure.hero().equals(hero.getUUID())) event.setCanceled(true);
    }
}
