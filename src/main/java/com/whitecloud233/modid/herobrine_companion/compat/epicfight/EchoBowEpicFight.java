package com.whitecloud233.modid.herobrine_companion.compat.epicfight;

import net.minecraft.world.entity.player.Player;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Maps Epic Fight's authoritative action state to the bow's independent firing clock. */
public final class EchoBowEpicFight {
    private EchoBowEpicFight() { }
    private static PlayerPatch<?> patch(Player player) {
        return player == null ? null : EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
    }
    public static boolean battleMode(Player player) {
        PlayerPatch<?> patch = patch(player);
        return patch != null && patch.isEpicFightMode();
    }
    public static boolean canShoot(Player player) {
        PlayerPatch<?> patch = patch(player);
        if (patch == null || !patch.isEpicFightMode()) return true;
        var state = patch.getEntityState();
        return state.canUseItem() && !state.inaction() && !patch.isHoldingAny();
    }
}
