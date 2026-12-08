package com.whitecloud233.modid.herobrine_companion.api.echo;

import com.whitecloud233.modid.herobrine_companion.entity.projectile.EchoArrowEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.Event;

/** Forge-bus extension points. All events run on the logical server thread. */
public abstract class EchoBowEnchantmentEvent extends Event {
    /** Add bonuses once; the resulting profile is frozen for all recorded echoes. */
    public static final class Snapshot extends EchoBowEnchantmentEvent {
        private final ItemStack bow;
        private final double baseDamage;
        private double damageBonus, knockbackBonus, fireSeconds;

        public Snapshot(ItemStack bow, double baseDamage) {
            this.bow = bow.copy(); this.baseDamage = baseDamage;
        }
        public ItemStack bow() { return bow.copy(); }
        public double baseDamage() { return baseDamage; }
        public double damageBonus() { return damageBonus; }
        public double knockbackBonus() { return knockbackBonus; }
        public double fireSeconds() { return fireSeconds; }
        public void add(double damage, double knockback, double fire) {
            finite(damage); finite(knockback); finite(fire);
            finite(damageBonus + damage); finite(knockbackBonus + knockback); finite(fireSeconds + fire);
            damageBonus += damage; knockbackBonus += knockback; fireSeconds += fire;
        }
        private static void finite(double value) {
            if (!Double.isFinite(value) || value < 0 || value > 1_000_000)
                throw new IllegalArgumentException("Echo enchant bonuses must be finite, nonnegative and bounded");
        }
    }

    /** Standard EntityJoinLevelEvent also runs, with this arrow's full weapon NBT already installed. */
    public static final class Launch extends EchoBowEnchantmentEvent {
        private final EchoArrowEntity arrow;
        public Launch(EchoArrowEntity arrow) { this.arrow = arrow; }
        public EchoArrowEntity arrow() { return arrow; }
    }

    /** A direct arrow impact, after vanilla/Forge damage handling; never posted for the area burst. */
    public static final class Impact extends EchoBowEnchantmentEvent {
        private final EchoArrowEntity arrow;
        private final Entity target;
        public Impact(EchoArrowEntity arrow, Entity target) { this.arrow = arrow; this.target = target; }
        public EchoArrowEntity arrow() { return arrow; }
        public Entity target() { return target; }
    }
}
