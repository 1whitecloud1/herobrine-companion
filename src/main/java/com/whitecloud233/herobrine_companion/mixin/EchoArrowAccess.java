package com.whitecloud233.herobrine_companion.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Minecraft 1.21 keeps the piercing setter private, including for custom Arrow subclasses. */
@Mixin(AbstractArrow.class)
public interface EchoArrowAccess {
    @Invoker("setPierceLevel") void echo$setPierceLevel(byte level);
}
