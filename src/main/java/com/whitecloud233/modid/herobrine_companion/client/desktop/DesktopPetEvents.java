package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopShaders;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT)
public final class DesktopPetEvents {
    private DesktopPetEvents() { }

    @SubscribeEvent
    public static void commands(net.minecraftforge.client.event.RegisterClientCommandsEvent event) {
        DesktopPetCommands.register(event);
    }

    @SubscribeEvent
    public static void worldFrame(net.minecraftforge.client.event.RenderLevelStageEvent event) {
        com.whitecloud233.modid.herobrine_companion.client.desktop.render.HeroScreenAnchors.capture(event);
        com.whitecloud233.modid.herobrine_companion.client.desktop.render.HeroDepartureAnchorRenderer.render(event);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        DesktopPetController.get().disconnected();
        com.whitecloud233.modid.herobrine_companion.client.desktop.render.HeroScreenAnchors.clear();
    }

    @Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Resources {
        private Resources() { }

        @SubscribeEvent
        public static void shaders(RegisterShadersEvent event) {
            if (!DesktopPetController.supported()) return;
            try { DesktopShaders.register(event); }
            catch (Exception error) { LogUtils.getLogger().warn("Desktop pet shader unavailable", error); }
        }
    }
}
