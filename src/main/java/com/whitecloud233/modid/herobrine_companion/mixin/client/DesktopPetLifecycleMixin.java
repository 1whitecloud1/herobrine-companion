package com.whitecloud233.modid.herobrine_companion.mixin.client;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController;
import com.whitecloud233.modid.herobrine_companion.client.service.AIService;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class DesktopPetLifecycleMixin {
    @Inject(method = "runTick", at = @At("RETURN"))
    private void desktop$render(boolean renderLevel, CallbackInfo ci) {
        DesktopPetController.get().frame();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void desktop$close(CallbackInfo ci) {
        com.whitecloud233.modid.herobrine_companion.client.companion.CompanionEvents.shutdown();
        DesktopPetController.get().stop();
        AIService.cancelConversationRequests();
    }
}
