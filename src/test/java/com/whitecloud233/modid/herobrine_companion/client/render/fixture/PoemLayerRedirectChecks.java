package com.whitecloud233.modid.herobrine_companion.client.render.fixture;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Same target and priority as Apoli's preventFeatureRendering redirect. */
@Mixin(LivingEntityRenderer.class)
public abstract class PoemLayerRedirectChecks {
    @Redirect(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V"))
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void preventFeatureRendering(RenderLayer layer, PoseStack stack, MultiBufferSource buffers, int light,
                                         Entity entity, float walk, float amount, float partial, float age, float yaw, float pitch) {
        if (!entity.isInvisible()) layer.render(stack, buffers, light, entity, walk, amount, partial, age, yaw, pitch);
    }
}
