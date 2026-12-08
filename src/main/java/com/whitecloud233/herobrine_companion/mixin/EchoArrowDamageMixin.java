package com.whitecloud233.herobrine_companion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.whitecloud233.herobrine_companion.entity.projectile.EchoArrowEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Avoids applying the migrated Power bonus twice; every other enchantment uses vanilla's evaluator. */
@Mixin(AbstractArrow.class)
public abstract class EchoArrowDamageMixin {
    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;modifyDamage(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float echo$nativeDamage(ServerLevel level, ItemStack weapon, Entity target, DamageSource source, float damage, Operation<Float> original) {
        if ((Object) this instanceof EchoArrowEntity arrow) weapon = arrow.nativeDamageWeapon(weapon);
        return original.call(level, weapon, target, source, damage);
    }
}
