package com.whitecloud233.herobrine_companion.item;

import com.whitecloud233.herobrine_companion.combat.echo.EchoBowServer;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A real BowItem: Forge and modded BOW enchantment categories see an ordinary enchantable bow. */
public final class EchoBowItem extends BowItem {
    public EchoBowItem(Properties properties) { super(properties.stacksTo(1)); }
    @Override public int getEnchantmentValue() { return 30; }
    @Override public boolean isEnchantable(ItemStack stack) { return stack.getCount() == 1; }
    @Override public boolean isBarVisible(ItemStack stack) { return false; }
    @Override public boolean isRepairable(ItemStack stack) { return false; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer serverPlayer) EchoBowServer.click(serverPlayer);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        for (int i = 1; i <= 6; i++) tooltip.add(Component.translatable("tooltip.herobrine_companion.echo_bow." + i).withStyle(ChatFormatting.GRAY));
    }

}
