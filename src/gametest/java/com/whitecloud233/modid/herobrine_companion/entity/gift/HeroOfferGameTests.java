package com.whitecloud233.modid.herobrine_companion.entity.gift;

import com.mojang.authlib.GameProfile;
import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.init.ModEntities;
import com.whitecloud233.modid.herobrine_companion.init.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(HerobrineCompanion.MODID)
@PrefixGameTestTemplate(false)
public final class HeroOfferGameTests {
    @GameTest(template = "echo_bow_empty")
    public static void ownerAndOffersAreAuthoritative(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "OfferOwner"));
        var other = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "OfferOther"));
        Vec3 position = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 5)));
        owner.setPos(position);
        other.setPos(position);
        owner.getFoodData().setFoodLevel(20);
        HeroEntity hero = ModEntities.HERO.get().create(level);
        hero.setPos(position.add(1, 0, 0));
        hero.setOwnerUUID(owner.getUUID());
        hero.setNoAi(true);
        level.addFreshEntity(hero);
        try {
            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 3));
            helper.assertTrue(!HeroOfferService.handleUIOfferAction(hero, other, "offer_carried_item_to_hero"), "Other players cannot give items to someone else's Hero");
            helper.assertTrue(other.getMainHandItem().getCount() == 3, "Rejected owner consumes nothing");
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 3));
            hero.getEntityData().set(HeroEntity.IS_CHALLENGE_ACTIVE, true);
            helper.assertTrue(!HeroOfferService.handleUIOfferAction(hero, owner, "offer_carried_item_to_hero"), "Challenges reject offers");
            helper.assertTrue(owner.getMainHandItem().getCount() == 3, "Challenge rejection consumes nothing");
            hero.getEntityData().set(HeroEntity.IS_CHALLENGE_ACTIVE, false);
            owner.setPos(position.add(30, 0, 0));
            helper.assertTrue(!HeroOfferService.handleUIOfferAction(hero, owner, "offer_carried_item_to_hero"), "Distance validated by server");
            owner.setPos(position);
            helper.assertTrue(HeroOfferService.handleUIOfferAction(hero, owner, "offer_carried_item_to_hero"), "Food is handled by the unified offer action");
            helper.assertTrue(owner.getMainHandItem().getCount() == 2, "Accepted food consumes exactly one server-side item");
            HeroGiftProfile profile = HeroOfferService.getHeroProfile(hero);
            helper.assertTrue(profile.totalFoodCount == 1 && profile.favoriteSignals.containsKey("minecraft:bread"), "Food offers preserve history and taste memory");
            var sharedMeal = HeroGiftRuntimeState.getSharedMeal(owner.getUUID());
            helper.assertTrue(sharedMeal != null && hero.getUUID().equals(sharedMeal.heroId()), "Food offers preserve the shared-meal window");
            HeroOfferService.handleUIOfferAction(hero, owner, "offer_carried_item_to_hero");
            helper.assertTrue(owner.getMainHandItem().getCount() == 2, "Cooldown prevents repeated consumption");
            helper.assertTrue(!HeroOfferService.handleUIOfferAction(hero, owner, "arbitrary_action"), "Unknown actions are rejected");
            helper.succeed();
        } finally { hero.discard(); }
    }

    @GameTest(template = "echo_bow_empty")
    public static void offerCatalogKeepsFoodAndGifts(GameTestHelper helper) {
        helper.assertTrue(HeroGiftCatalog.classify(new ItemStack(Items.BREAD)).isFood(), "Vanilla food remains recognized");
        helper.assertTrue("gift".equals(HeroGiftCatalog.classify(new ItemStack(Items.STONE)).kind()), "Non-food remains a regular gift");
        helper.assertTrue(HeroGiftCatalog.classify(new ItemStack(ModItems.BIRTHDAY_CAKE.get())).isFood(), "Mod food keeps the edible-item fallback");
        helper.succeed();
    }
}
