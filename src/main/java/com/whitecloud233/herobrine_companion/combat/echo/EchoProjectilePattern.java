package com.whitecloud233.herobrine_companion.combat.echo;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/** Evaluates Minecraft 1.21 projectile-count/spread components once for a primary shot. */
public final class EchoProjectilePattern {
    private EchoProjectilePattern() { }

    public static List<Vec3> directions(ServerPlayer player, ItemStack weapon, Vec3 forward) {
        int count = Math.max(1, Math.min(64, EnchantmentHelper.processProjectileCount(player.serverLevel(), weapon, player, 1)));
        float spread = EnchantmentHelper.processProjectileSpread(player.serverLevel(), weapon, player, 0);
        if (!Float.isFinite(spread)) spread = 0;
        spread = Math.max(0, Math.min(180, spread));
        float step = count == 1 ? 0 : 2 * spread / (count - 1);
        float centre = (count - 1) % 2 * step / 2;
        List<Vec3> directions = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            float angle = centre + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * step;
            directions.add(forward.yRot((float) Math.toRadians(angle)).normalize());
        }
        return directions;
    }
}
