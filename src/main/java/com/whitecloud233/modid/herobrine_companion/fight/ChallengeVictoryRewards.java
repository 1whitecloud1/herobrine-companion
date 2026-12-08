package com.whitecloud233.modid.herobrine_companion.fight;

import com.whitecloud233.modid.herobrine_companion.init.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Delivers one reward for a settled victory, after the challenger returns from the arena. */
public final class ChallengeVictoryRewards {
    private ChallengeVictoryRewards() { }

    public static void grant(ServerPlayer player) {
        ItemStack reward = new ItemStack(ModItems.ECHO_BOW.get());
        if (!player.getInventory().add(reward)) {
            ItemEntity drop = new ItemEntity(player.level(), player.getX(), player.getY() + .5, player.getZ(), reward);
            drop.setTarget(player.getUUID());
            drop.setNoPickUpDelay();
            player.level().addFreshEntity(drop);
        }
        player.inventoryMenu.broadcastChanges();
        player.sendSystemMessage(Component.translatable("message.herobrine_companion.challenge.echo_bow_reward"));
    }
}
