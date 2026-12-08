package com.whitecloud233.modid.herobrine_companion.desktop;

import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.entity.logic.HeroGestureController;
import com.whitecloud233.modid.herobrine_companion.fight.ChallengeSession;
import com.whitecloud233.modid.herobrine_companion.world.structure.ModStructures;
import net.minecraft.server.level.ServerPlayer;

public final class DesktopDepartureRules {
    private DesktopDepartureRules() { }

    public static boolean allowed(HeroEntity hero, ServerPlayer player) {
        return hero != null && hero.isAlive() && !hero.isRemoved() && player.isAlive() && hero.level() == player.level()
                && player.getUUID().equals(hero.getOwnerUUID())
                && (!hero.noPhysics || hero.isFloating()) && !hero.isInWaterOrBubble() && !hero.isOnFire() && hero.hurtTime == 0
                && !hero.isPassenger() && !hero.isVehicle() && !hero.isLeashed() && hero.getTradingPlayer() == null
                && hero.getTarget() == null && !hero.isTaskMovementActive() && !HeroGestureController.isBusy(hero)
                && !hero.isChallengeActiveState() && !ChallengeSession.isPlayerInChallenge(player)
                && player.containerMenu == player.inventoryMenu && hero.getHeroAgent().taskQueue().size() == 0
                && hero.level().dimension() != ModStructures.END_RING_DIMENSION_KEY;
    }
}
