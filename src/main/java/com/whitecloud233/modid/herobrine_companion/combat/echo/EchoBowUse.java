package com.whitecloud233.modid.herobrine_companion.combat.echo;

import com.whitecloud233.modid.herobrine_companion.item.EchoBowItem;
import net.minecraft.world.entity.player.Player;

/** Shared gameplay eligibility; client animation restrictions do not prevent shooting. */
public final class EchoBowUse {
    private EchoBowUse() { }
    public static boolean holdsBow(Player player) {
        return player != null && player.getMainHandItem().getItem() instanceof EchoBowItem;
    }
    public static boolean usable(Player player) {
        return player != null && player.isAlive() && !player.isSpectator() && !player.isSleeping()
                && holdsBow(player)
                && com.whitecloud233.modid.herobrine_companion.api.compat.EchoBowCombatCompat.canShoot(player)
                && !player.getCooldowns().isOnCooldown(player.getMainHandItem().getItem());
    }
}
