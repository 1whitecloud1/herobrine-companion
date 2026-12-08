package com.whitecloud233.modid.herobrine_companion.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.whitecloud233.modid.herobrine_companion.client.echo.EchoArcherRenderer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class EchoBowLivingRendererMixin {
    @Shadow protected EntityModel<?> model;
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void echo$begin(LivingEntity entity, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        EchoArcherRenderer.push(entity, model, partial);
    }
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("RETURN"))
    private void echo$end(LivingEntity entity, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) { EchoArcherRenderer.pop(); }
}
