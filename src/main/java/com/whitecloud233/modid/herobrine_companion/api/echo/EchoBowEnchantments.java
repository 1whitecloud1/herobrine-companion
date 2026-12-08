package com.whitecloud233.modid.herobrine_companion.api.echo;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoEnchantmentProfile;
import com.whitecloud233.modid.herobrine_companion.entity.projectile.EchoArrowEntity;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;

/** Optional adapter API for modded enchantments whose effects need to stack on each echo. */
public final class EchoBowEnchantments {
    public static final int API_VERSION = 1;
    private static final Map<ResourceLocation, Adapter> ADAPTERS = new ConcurrentHashMap<>();
    private EchoBowEnchantments() { }

    public interface Adapter {
        Bonus snapshot(ItemStack weapon, int level, double baseDamage);
        default void onHit(EchoArrowEntity arrow, Entity target, int level, CompoundTag state) { }
    }
    public record Bonus(double damage, double knockback, double fireSeconds, CompoundTag state) {
        public Bonus(double damage, double knockback, double fireSeconds) {
            this(damage, knockback, fireSeconds, new CompoundTag());
        }
    }

    public static boolean register(ResourceLocation enchantment, Adapter adapter) {
        return enchantment != null && adapter != null && ADAPTERS.putIfAbsent(enchantment, adapter) == null;
    }
    public static boolean unregister(ResourceLocation enchantment) { return ADAPTERS.remove(enchantment) != null; }

    public static CompoundTag snapshot(ItemStack weapon, EchoBowEnchantmentEvent.Snapshot event) {
        CompoundTag captured = new CompoundTag();
        EnchantmentHelper.getEnchantments(weapon).forEach((enchantment, level) -> {
            ResourceLocation id = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
            Adapter adapter = id == null ? null : ADAPTERS.get(id);
            if (adapter == null || level <= 0) return;
            try {
                Bonus bonus = adapter.snapshot(weapon.copy(), level, event.baseDamage());
                CompoundTag row = new CompoundTag();
                row.putInt("Level", level);
                row.put("State", bonus.state() == null ? new CompoundTag() : bonus.state().copy());
                event.add(bonus.damage(), bonus.knockback(), bonus.fireSeconds());
                captured.put(id.toString(), row);
            } catch (RuntimeException error) {
                LogUtils.getLogger().warn("Echo bow enchant snapshot failed: {}", id, error);
            }
        });
        return captured;
    }

    public static void hit(EchoArrowEntity arrow, Entity target) {
        EchoEnchantmentProfile profile = arrow.enchantmentProfile();
        if (profile == null) return;
        CompoundTag captured = profile.adapterState();
        for (String key : captured.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            Adapter adapter = id == null ? null : ADAPTERS.get(id);
            if (adapter == null) continue;
            CompoundTag row = captured.getCompound(key);
            try { adapter.onHit(arrow, target, row.getInt("Level"), row.getCompound("State").copy()); }
            catch (RuntimeException error) { LogUtils.getLogger().warn("Echo bow enchant hit failed: {}", id, error); }
        }
    }
}
