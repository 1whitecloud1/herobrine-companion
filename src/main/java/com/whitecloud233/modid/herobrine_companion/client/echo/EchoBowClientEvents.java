package com.whitecloud233.modid.herobrine_companion.client.echo;

import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.init.ModEntities;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Physical input and client lifecycle bindings, separated from gameplay and rendering code. */
@Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT)
public final class EchoBowClientEvents {
    private EchoBowClientEvents() { }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre event) {
        if (EchoBowClientInput.physical(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(event.getButton()), event.getAction())) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void key(InputEvent.Key event) {
        var key = com.mojang.blaze3d.platform.InputConstants.getKey(event.getKey(), event.getScanCode());
        EchoBowClientInput.physical(key, event.getAction());
        if (key.getType() != com.mojang.blaze3d.platform.InputConstants.Type.SCANCODE)
            EchoBowClientInput.physical(com.mojang.blaze3d.platform.InputConstants.Type.SCANCODE.getOrCreate(event.getScanCode()), event.getAction());
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interaction(InputEvent.InteractionKeyMappingTriggered event) {
        if (EchoBowClientInput.captures() && (event.isAttack() || event.isUseItem() || event.getKeyMapping() == EchoBowClientInput.attackKey())) { event.setCanceled(true); event.setSwingHand(false); }
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) { EchoBowClientState.tick(); EchoBowClientInput.tick(); }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        EchoBowClientState.clear(); EchoBowEffects.clear(); EchoArcherRenderer.clear(); EchoBowClientInput.clear();
    }
    @SubscribeEvent public static void hand(RenderHandEvent event) { EchoArcherRenderer.firstPerson(event); }
    @SubscribeEvent public static void world(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) EchoBowEffects.render(event);
    }
    @Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() { }
        @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) { event.register(EchoBowItemRenderer.ICON); }
        @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) manager -> { EchoAnimationAssets.clear(); EchoBowEffects.clear(); });
        }
        @SubscribeEvent public static void shaders(RegisterShadersEvent event) throws java.io.IOException { EchoBowEffects.shaders(event); }
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.ECHO_ARROW.get(), context -> new ArrowRenderer<>(context) {
                @Override public ResourceLocation getTextureLocation(com.whitecloud233.modid.herobrine_companion.entity.projectile.EchoArrowEntity arrow) {
                    return new ResourceLocation("minecraft", "textures/entity/projectiles/arrow.png");
                }
            });
        }
    }
}
