package com.whitecloud233.modid.herobrine_companion.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.whitecloud233.modid.herobrine_companion.client.echo.EchoArcherRenderer;
import net.minecraft.client.model.AgeableListModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AgeableListModel.class)
public abstract class EchoBowHumanoidMixin {
    @Inject(method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V", at = @At("HEAD"), cancellable = true)
    private void echo$model(PoseStack stack, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a, CallbackInfo ci) {
        if (EchoArcherRenderer.model(this, stack, buffer, light, overlay, r, g, b, a)) ci.cancel();
    }
}
