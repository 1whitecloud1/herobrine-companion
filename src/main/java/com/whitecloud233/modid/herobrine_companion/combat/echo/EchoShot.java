package com.whitecloud233.modid.herobrine_companion.combat.echo;

import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A recorded launch. Echoes never read the shooter's later position, aim or equipment. */
public record EchoShot(UUID owner, ResourceKey<Level> dimension, Vec3 origin, Vec3 direction,
                       double speed, int generation, EchoEnchantmentProfile enchantments) {
    public EchoShot { direction = direction.normalize(); }
    public double damage() { return enchantments.damage(generation); }
    public EchoShot echo() {
        return generation >= 3 ? null : new EchoShot(owner, dimension, origin, direction, speed, generation + 1, enchantments);
    }
    public EchoShot returning(Vec3 hit) {
        Vec3 start = hit.subtract(direction.scale(.3));
        Vec3 offset = origin.subtract(start);
        double ticks = Math.max(1, offset.length() / Math.max(.1, speed));
        Vec3 velocity = offset.scale(1 / ticks).add(0, .5 * EchoBowRules.GRAVITY * ticks, 0);
        return new EchoShot(owner, dimension, start, velocity.normalize(), velocity.length(), 1, enchantments);
    }
}
