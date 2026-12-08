package com.whitecloud233.herobrine_companion.combat.echo;

import com.whitecloud233.herobrine_companion.api.echo.EchoBowEnchantmentEvent;
import com.whitecloud233.herobrine_companion.api.echo.EchoBowEnchantments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.NeoForge;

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
        ItemStack frozen = stack.copy();
        var captured = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        EnchantmentHelper.runIterationOnItem(stack, captured::set);
        frozen.set(DataComponents.ENCHANTMENTS, captured.toImmutable());
        var event = new EchoBowEnchantmentEvent.Snapshot(frozen, EchoBowRules.DAMAGE);
        int[] vanilla = new int[3];
        EnchantmentHelper.runIterationOnItem(frozen, (enchantment, level) -> {
            if (enchantment.is(Enchantments.POWER)) vanilla[0] = level;
            if (enchantment.is(Enchantments.PUNCH)) vanilla[1] = level;
            if (enchantment.is(Enchantments.FLAME)) vanilla[2] = level;
        });
        int power = vanilla[0], punch = vanilla[1], flame = vanilla[2];
        event.add(power > 0 ? EchoBowRules.DAMAGE * .25 * (power + 1) : 0, .35 * punch, flame > 0 ? 5 : 0);
        CompoundTag adapters = EchoBowEnchantments.snapshot(frozen, event);
        NeoForge.EVENT_BUS.post(event);
        return new EchoEnchantmentProfile(frozen, event.baseDamage(), event.damageBonus(),
                event.knockbackBonus(), event.fireSeconds(), adapters);
    }

    public ItemStack weapon() { return weapon.copy(); }
    public CompoundTag adapterState() { return adapters.copy(); }
    public double damage(int generation) { return EchoBowRules.damage(base, bonus, generation); }
    public double knockback(int generation) { return knockback * (generation + 1); }
    public int fireSeconds(int generation) { return (int) Math.min(20, Math.ceil(fire * (generation + 1))); }

    public CompoundTag save(HolderLookup.Provider registry) {
        CompoundTag tag = new CompoundTag();
        tag.put("Weapon", weapon.save(registry, new CompoundTag())); tag.putDouble("Base", base);
        tag.putDouble("Bonus", bonus); tag.putDouble("Knockback", knockback); tag.putDouble("Fire", fire);
        tag.put("Adapters", adapters.copy());
        return tag;
    }

    public static EchoEnchantmentProfile load(HolderLookup.Provider registry, CompoundTag tag) {
        return new EchoEnchantmentProfile(ItemStack.parseOptional(registry, tag.getCompound("Weapon")), value(tag, "Base"),
                value(tag, "Bonus"), value(tag, "Knockback"), value(tag, "Fire"), tag.getCompound("Adapters"));
    }
    private static double value(CompoundTag tag, String name) {
        double value = tag.getDouble(name);
        return Double.isFinite(value) ? Math.max(0, Math.min(value, 1_000_000)) : 0;
    }
}
