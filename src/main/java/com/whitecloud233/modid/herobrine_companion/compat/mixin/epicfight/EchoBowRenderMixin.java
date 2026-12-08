package com.whitecloud233.modid.herobrine_companion.compat.mixin.epicfight;

import com.whitecloud233.modid.herobrine_companion.client.echo.EchoBowClientState;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoBowUse;
import com.whitecloud233.modid.herobrine_companion.compat.safety.CompatSafety;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** EF retains stunned/dodging body poses; holding the bow always suppresses EF's first-person arms. */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.events.engine.RenderEngine$Events", remap = false)
public abstract class EchoBowRenderMixin {
    @Inject(method = "renderLivingEvent", at = @At("HEAD"), cancellable = true)
    private static void echo$body(RenderLivingEvent.Pre<?, ?> event, CallbackInfo ci) {
        if (CompatSafety.allowed("epicfight") && event.getEntity() instanceof Player player && EchoBowClientState.usable(player)) ci.cancel();
    }
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private static void echo$hand(RenderHandEvent event, CallbackInfo ci) {
        if (CompatSafety.allowed("epicfight") && EchoBowUse.holdsBow(Minecraft.getInstance().player)) ci.cancel();
    }
}
