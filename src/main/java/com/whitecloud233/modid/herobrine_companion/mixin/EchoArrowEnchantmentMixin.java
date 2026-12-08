package com.whitecloud233.modid.herobrine_companion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoEnchantmentContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep the native EnchantmentHelper call and other mods' wrappers; substitute only its bow input. */
@Mixin(EnchantmentHelper.class)
public abstract class EchoArrowEnchantmentMixin {
    @WrapOperation(method = "doPostDamageEffects", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getAllSlots()Ljava/lang/Iterable;"))
    private static Iterable<ItemStack> echo$recordedWeapon(LivingEntity owner, Operation<Iterable<ItemStack>> original) {
        return EchoEnchantmentContext.equipment(owner, original.call(owner));
    }
}
