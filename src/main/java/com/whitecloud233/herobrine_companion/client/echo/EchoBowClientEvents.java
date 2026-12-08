package com.whitecloud233.herobrine_companion.client.echo;

import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.init.ModEntities;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import com.whitecloud233.herobrine_companion.init.ModItems;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Physical input and client lifecycle bindings, separated from gameplay and rendering code. */
@EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT)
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
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        EchoBowClientState.tick(); EchoBowClientInput.tick();
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        EchoBowClientState.clear(); EchoBowEffects.clear(); EchoArcherRenderer.clear(); EchoBowClientInput.clear();
    }
    @SubscribeEvent public static void hand(RenderHandEvent event) { EchoArcherRenderer.firstPerson(event); }
    @SubscribeEvent public static void world(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) EchoBowEffects.render(event);
    }
    @EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() { }
        @SubscribeEvent public static void extensions(RegisterClientExtensionsEvent event) {
            event.registerItem(new IClientItemExtensions() {
                private final net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer renderer = new EchoBowItemRenderer();
                @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() { return renderer; }
            }, ModItems.ECHO_BOW.get());
        }
        @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) { event.register(EchoBowItemRenderer.ICON); }
        @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) manager -> { EchoAnimationAssets.clear(); EchoBowEffects.clear(); });
        }
        @SubscribeEvent public static void shaders(RegisterShadersEvent event) throws java.io.IOException { EchoBowEffects.shaders(event); }
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.ECHO_ARROW.get(), context -> new ArrowRenderer<>(context) {
                @Override public ResourceLocation getTextureLocation(com.whitecloud233.herobrine_companion.entity.projectile.EchoArrowEntity arrow) {
                    return ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/projectiles/arrow.png");
                }
            });
        }
    }
}
