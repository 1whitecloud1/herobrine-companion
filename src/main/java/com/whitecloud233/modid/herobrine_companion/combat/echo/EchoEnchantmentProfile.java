package com.whitecloud233.modid.herobrine_companion.combat.echo;

import com.whitecloud233.modid.herobrine_companion.api.echo.EchoBowEnchantmentEvent;
import com.whitecloud233.modid.herobrine_companion.api.echo.EchoBowEnchantments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.common.MinecraftForge;

/** Complete weapon NBT plus immutable per-chain bonuses, independent of the owner's current hand. */
public final class EchoEnchantmentProfile {
    private final ItemStack weapon;
    private final double base, bonus, knockback, fire;
    private final CompoundTag adapters;

    private EchoEnchantmentProfile(ItemStack weapon, double base, double bonus, double knockback,
                                   double fire, CompoundTag adapters) {
        this.weapon = weapon.copy(); this.base = base; this.bonus = bonus;
        this.knockback = knockback; this.fire = fire; this.adapters = adapters.copy();
    }

    public static EchoEnchantmentProfile capture(ItemStack stack) {
        var event = new EchoBowEnchantmentEvent.Snapshot(stack, EchoBowRules.DAMAGE);
        int power = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.POWER_ARROWS, stack);
        int punch = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.PUNCH_ARROWS, stack);
        int flame = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FLAMING_ARROWS, stack);
        event.add(power > 0 ? EchoBowRules.DAMAGE * .25 * (power + 1) : 0, .35 * punch, flame > 0 ? 5 : 0);
        CompoundTag adapters = EchoBowEnchantments.snapshot(stack, event);
        MinecraftForge.EVENT_BUS.post(event);
        return new EchoEnchantmentProfile(stack, event.baseDamage(), event.damageBonus(),
                event.knockbackBonus(), event.fireSeconds(), adapters);
    }

    public ItemStack weapon() { return weapon.copy(); }
    public CompoundTag adapterState() { return adapters.copy(); }
    public double damage(int generation) { return EchoBowRules.damage(base, bonus, generation); }
    public double knockback(int generation) { return knockback * (generation + 1); }
    public int fireSeconds(int generation) { return (int) Math.min(20, Math.ceil(fire * (generation + 1))); }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Weapon", weapon.save(new CompoundTag())); tag.putDouble("Base", base);
        tag.putDouble("Bonus", bonus); tag.putDouble("Knockback", knockback); tag.putDouble("Fire", fire);
        tag.put("Adapters", adapters.copy());
        return tag;
    }

    public static EchoEnchantmentProfile load(CompoundTag tag) {
        return new EchoEnchantmentProfile(ItemStack.of(tag.getCompound("Weapon")), value(tag, "Base"),
                value(tag, "Bonus"), value(tag, "Knockback"), value(tag, "Fire"), tag.getCompound("Adapters"));
    }
    private static double value(CompoundTag tag, String name) {
        double value = tag.getDouble(name);
        return Double.isFinite(value) ? Math.max(0, Math.min(value, 1_000_000)) : 0;
    }
}
