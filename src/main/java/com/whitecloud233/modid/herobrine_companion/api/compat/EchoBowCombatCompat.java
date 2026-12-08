package com.whitecloud233.modid.herobrine_companion.api.compat;

import net.minecraft.world.entity.player.Player;

/** Optional combat restrictions; the bow's common code never loads Epic Fight API classes. */
public final class EchoBowCombatCompat {
    private static final String TARGET = "epicfight.EchoBowEpicFight";
    private EchoBowCombatCompat() { }
    public static boolean canShoot(Player player) {
        Object result = OptionalCompat.call(TARGET, "canShoot", new Class<?>[]{Player.class}, player);
        return !(result instanceof Boolean allowed) || allowed;
    }
    public static boolean battleMode(Player player) {
        return Boolean.TRUE.equals(OptionalCompat.call(TARGET, "battleMode", new Class<?>[]{Player.class}, player));
    }
}
