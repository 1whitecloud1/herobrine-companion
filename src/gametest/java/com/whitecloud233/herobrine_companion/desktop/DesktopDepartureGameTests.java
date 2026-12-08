package com.whitecloud233.herobrine_companion.desktop;

import com.mojang.authlib.GameProfile;
import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.herobrine_companion.entity.logic.data.HeroWorldData;
import com.whitecloud233.herobrine_companion.init.ModEntities;
import com.whitecloud233.herobrine_companion.init.ModItems;
import com.whitecloud233.herobrine_companion.item.HeroSummonItem;
import com.whitecloud233.herobrine_companion.item.SourceFlowItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(HerobrineCompanion.MODID)
@PrefixGameTestTemplate(false)
public final class DesktopDepartureGameTests {
    @GameTest(template = "echo_bow_empty", timeoutTicks = 200)
    public static void originalLeavesAndReturnsWithSameIdentity(GameTestHelper helper) {
        leavesAndReturnsWithSameIdentity(helper, false);
    }

    @GameTest(template = "echo_bow_empty", timeoutTicks = 200)
    public static void flyingOriginalLeavesAndReturnsWithSameIdentity(GameTestHelper helper) {
        leavesAndReturnsWithSameIdentity(helper, true);
    }

    private static void leavesAndReturnsWithSameIdentity(GameTestHelper helper, boolean flying) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "DesktopDeparture"));
        BlockPos feet = helper.absolutePos(new BlockPos(5, 2, 5));
        level.setBlockAndUpdate(feet.below(), Blocks.STONE.defaultBlockState());
        Vec3 position = Vec3.atBottomCenterOf(feet);
        Vec3 departurePosition = flying ? position.add(0, 12, 0) : position;
        player.setPos(flying ? position.add(24, 0, 0) : position); player.setOnGround(true);
        HeroEntity hero = ModEntities.HERO.get().create(level);
        hero.moveTo(departurePosition);
        hero.setOwnerUUID(player.getUUID()); hero.setOnGround(!flying); hero.setNoAi(true);
        hero.setFloating(flying); hero.setNoGravity(flying); hero.noPhysics = flying;
        ItemStack weapon = new ItemStack(Items.DIAMOND_SWORD);
        CompoundTag itemData = new CompoundTag(); itemData.putString("DesktopPreserve", "exact-original");
        weapon.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(itemData));
        hero.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        hero.getPersistentData().putString("ThirdPartyState", "keep");
        level.addFreshEntity(hero);
        UUID uuid = hero.getUUID();
        HeroWorldData.get(level).setActiveHeroUUID(player.getUUID(), uuid);
        UUID token = UUID.randomUUID();
        helper.assertTrue(DesktopDepartureService.prepare(player, hero, token), "Safe owner can request departure");
        var saved = DesktopDepartureStore.get(player.server).find(player.getUUID());
        helper.assertTrue(saved.hero().equals(uuid), "Departure records the original UUID");
        helper.assertTrue(!DesktopDepartureService.prepare(player, hero, UUID.randomUUID()), "Second departure cannot overwrite original");
        helper.assertTrue(!HeroSummonItem.performSummonOrTeleport(level, player, ItemStack.EMPTY, position), "Summon cannot make another body while leaving");
        assertSourceFlowBlocked(helper, player);
        helper.startSequence().thenIdle(71)
                .thenWaitUntil(() -> helper.assertTrue(DesktopWaitingRoom.ready(player.server.getLevel(DesktopPresence.DIMENSION)), "Waiting chunk is ready"))
                .thenExecute(() -> {
                    if (flying) helper.assertTrue(!hero.onGround() && hero.position().distanceToSqr(departurePosition) < .0001,
                            "Flying original stays airborne throughout preparation");
                    helper.assertTrue(DesktopDepartureService.commit(player, saved), "Server commits prepared departure");
                    helper.assertTrue(level.getEntity(uuid) == null || level.getEntity(uuid).isRemoved(), "Original is absent from playable world");
                })
                .thenWaitUntil(() -> helper.assertTrue(player.server.getLevel(DesktopPresence.DIMENSION).getEntity(uuid) instanceof HeroEntity,
                        "One server-owned original remains in isolated storage"))
                .thenExecute(() -> {
                    var waiting = player.server.getLevel(DesktopPresence.DIMENSION);
                    HeroEntity parked = (HeroEntity) waiting.getEntity(uuid);
                    helper.assertTrue(parked.getMainHandItem().getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getString("DesktopPreserve").equals("exact-original"), "Inventory preserved during departure");
                    helper.assertTrue(parked.isNoAi() && parked.isInvulnerable(), "Parked body is inactive");
                    helper.assertTrue(!HeroSummonItem.performSummonOrTeleport(level, player, ItemStack.EMPTY, position), "Summon cannot duplicate parked original");
                    assertSourceFlowBlocked(helper, player);
                    var departure = DesktopDepartureStore.get(player.server).find(player.getUUID());
                    var persisted = DesktopDepartureStore.load(DesktopDepartureStore.get(player.server).save(new CompoundTag(), level.registryAccess()));
                    helper.assertTrue(persisted.find(player.getUUID()).hero().equals(uuid), "Persistent recovery keeps original identity");
                    helper.assertTrue(DesktopDepartureService.recover(player.server, departure), "Original returns safely");
                })
                .thenWaitUntil(() -> helper.assertTrue(level.getEntity(uuid) instanceof HeroEntity, "Same UUID restored in original world"))
                .thenExecute(() -> {
                    HeroEntity returned = (HeroEntity) level.getEntity(uuid);
                    var waiting = player.server.getLevel(DesktopPresence.DIMENSION);
                    helper.assertTrue(waiting.getEntity(uuid) == null || waiting.getEntity(uuid).isRemoved(), "No second body left in storage");
                    helper.assertTrue(returned.getMainHandItem().getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getString("DesktopPreserve").equals("exact-original"), "Item NBT preserved after return");
                    helper.assertTrue(returned.getPersistentData().getString("ThirdPartyState").equals("keep"), "Custom state preserved after return");
                    helper.assertTrue(returned.isFloating() == flying && returned.isNoGravity() == flying,
                            "Return restores the original ground or flight mode");
                    if (flying) helper.assertTrue(returned.position().distanceToSqr(departurePosition) < .0001,
                            "Flying original returns to its airborne origin without a nearby floor");
                    CompoundTag restored = returned.saveWithoutId(new CompoundTag());
                    helper.assertTrue(restored.getBoolean("Invulnerable") == saved.snapshot().getBoolean("Invulnerable")
                            && restored.getBoolean("NoAI") == saved.snapshot().getBoolean("NoAI")
                            && returned.getPersistentData().getInt(DesktopPresence.STATE) == 0,
                            "Departure flags restore the original protection and AI policy");
                    helper.assertTrue(!DesktopDepartureService.active(player.server, player.getUUID()), "Completed return consumes only its own departure record");
                    helper.assertTrue(SourceFlowItem.performTeleportToHero(player), "Source Flow becomes available after the original returns");
                    returned.discard();
                }).thenSucceed();
    }

    @GameTest(template = "echo_bow_empty")
    public static void sourceFlowRejectsLockedTargetsAndWaitingRoomCoordinates(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "SourceFlowDesktop"));
        Vec3 position = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 5)));
        player.setPos(position);
        HeroEntity hero = ModEntities.HERO.get().create(level);
        hero.moveTo(position); hero.setOwnerUUID(player.getUUID()); hero.setNoAi(true);
        level.addFreshEntity(hero);
        var data = HeroWorldData.get(level);
        data.setActiveHeroUUID(player.getUUID(), hero.getUUID());
        try {
            helper.assertTrue(!DesktopDepartureService.active(player.server, player.getUUID()), "Fixture has no departure journal");
            hero.getEntityData().set(HeroEntity.DESKTOP_PHASE, DesktopPresence.PREPARING);
            assertSourceFlowBlocked(helper, player);
            hero.getEntityData().set(HeroEntity.DESKTOP_PHASE, 0);
            hero.getPersistentData().putInt(DesktopPresence.STATE, DesktopPresence.PARKED);
            assertSourceFlowBlocked(helper, player);
            hero.getPersistentData().remove(DesktopPresence.STATE);
            data.setActiveHeroUUID(player.getUUID(), UUID.randomUUID());
            data.setLastKnownHeroPos(player.getUUID(), GlobalPos.of(DesktopPresence.DIMENSION, new BlockPos(8, 80, 8)));
            assertSourceFlowBlocked(helper, player);
            data.setLastKnownHeroPos(player.getUUID(), GlobalPos.of(level.dimension(), BlockPos.containing(position)));
            helper.assertTrue(SourceFlowItem.performTeleportToHero(player), "Normal last-known-position fallback remains usable");
        } finally { hero.discard(); }
        helper.succeed();
    }

    private static void assertSourceFlowBlocked(GameTestHelper helper, ServerPlayer player) {
        var level = player.serverLevel();
        Vec3 position = player.position();
        var departure = DesktopDepartureStore.get(player.server).find(player.getUUID());
        ItemStack previous = player.getMainHandItem();
        ItemStack sourceFlow = new ItemStack(ModItems.SOURCE_FLOW.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, sourceFlow);
        try {
            helper.assertTrue(!SourceFlowItem.performTeleportToHero(player), "Shared teleport entry rejects desktop departure");
            helper.assertTrue(sourceFlow.getItem().use(level, player, InteractionHand.MAIN_HAND).getResult() == InteractionResult.FAIL,
                    "Repeated Source Flow item use remains blocked");
            helper.assertTrue(player.serverLevel() == level && player.position().distanceToSqr(position) < .0001,
                    "Blocked Source Flow never moves the player into the holding dimension");
            helper.assertTrue(sourceFlow.getCount() == 1 && player.getMainHandItem() == sourceFlow, "Blocked use preserves the item");
            helper.assertTrue(java.util.Objects.equals(departure, DesktopDepartureStore.get(player.server).find(player.getUUID())),
                    "Blocked use does not return the desktop hero or change the departure journal");
        } finally { player.setItemInHand(InteractionHand.MAIN_HAND, previous); }
    }

    @GameTest(template = "echo_bow_empty")
    public static void airborneDeparturePreservesSafetyChecks(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "AirborneOwner"));
        var stranger = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "AirborneOther"));
        Vec3 position = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 5, 5)));
        owner.setPos(position); owner.setOnGround(false); stranger.setPos(position);
        HeroEntity hero = ModEntities.HERO.get().create(level);
        hero.moveTo(position); hero.setOwnerUUID(owner.getUUID()); hero.setOnGround(false); hero.setNoAi(true);
        level.addFreshEntity(hero);
        try {
            helper.assertTrue(DesktopDepartureRules.allowed(hero, owner), "Airborne departure does not require either entity to land");
            hero.noPhysics = true;
            helper.assertTrue(!DesktopDepartureRules.allowed(hero, owner), "Non-flight no-physics states remain blocked");
            hero.setFloating(true); hero.setNoGravity(true);
            helper.assertTrue(DesktopDepartureRules.allowed(hero, owner), "Normal companion flight can depart with no-physics enabled");
            helper.assertTrue(!DesktopDepartureRules.allowed(hero, stranger), "Flying departure still requires ownership");
            for (double distance : new double[]{9, 32, 128, 512}) {
                owner.setPos(position.add(distance, 0, 0));
                helper.assertTrue(DesktopDepartureRules.allowed(hero, owner), "Flying departure has no distance limit at " + distance + " blocks");
            }
            owner.setPos(position);
            hero.hurtTime = 1;
            helper.assertTrue(!DesktopDepartureRules.allowed(hero, owner), "Flying departure still rejects recent damage");
            hero.hurtTime = 0;
            var enemy = EntityType.ZOMBIE.create(level);
            helper.assertTrue(enemy != null, "Combat fixture creates an enemy");
            hero.setBattleModeActive(false);
            try {
                hero.setTarget(enemy);
                helper.assertTrue(hero.getTarget() == enemy, "Combat fixture assigns a valid non-player target");
                helper.assertTrue(!DesktopDepartureRules.allowed(hero, owner), "Flying departure still rejects combat");
            } finally {
                hero.setTarget(null);
                enemy.discard();
            }
            hero.setTradingPlayer(owner);
            helper.assertTrue(!DesktopDepartureRules.allowed(hero, owner), "Flying departure still rejects trading");
            hero.setTradingPlayer(null);
            helper.assertTrue(DesktopDepartureRules.allowed(hero, owner), "Idle flight is eligible again when unsafe states clear");
        } finally {
            hero.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "echo_bow_empty")
    public static void flyingReturnStillRequiresClearSpace(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos feet = helper.absolutePos(new BlockPos(5, 32, 5));
        Vec3 position = Vec3.atBottomCenterOf(feet);
        var original = level.getBlockState(feet);
        try {
            helper.assertTrue(DesktopReturnPosition.find(level, feet, false) == null,
                    "Ground departure still requires a floor on return");
            helper.assertTrue(position.equals(DesktopReturnPosition.find(level, feet, true)),
                    "Flying departure can return to clear air without a floor");
            level.setBlockAndUpdate(feet, Blocks.STONE.defaultBlockState());
            helper.assertTrue(!position.equals(DesktopReturnPosition.find(level, feet, true)),
                    "Flying return never places the hero inside a solid block");
            level.setBlockAndUpdate(feet, Blocks.WATER.defaultBlockState());
            helper.assertTrue(!position.equals(DesktopReturnPosition.find(level, feet, true)),
                    "Flying return never places the hero in water");
        } finally {
            level.setBlockAndUpdate(feet, original);
        }
        helper.succeed();
    }

    @GameTest(template = "echo_bow_empty")
    public static void abortedPreparationDoesNotDuplicate(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "DepartureAbort"));
        var stranger = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "DepartureOther"));
        Vec3 position = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(6, 2, 6)));
        owner.setPos(position); stranger.setPos(position);
        HeroEntity hero = ModEntities.HERO.get().create(level);
        hero.moveTo(position); hero.setOwnerUUID(owner.getUUID()); hero.setOnGround(false); hero.setNoAi(true);
        hero.setFloating(true); hero.setNoGravity(true); hero.noPhysics = true;
        level.addFreshEntity(hero);
        helper.assertTrue(!DesktopDepartureService.prepare(stranger, hero, UUID.randomUUID()), "Non-owner is rejected");
        helper.assertTrue(DesktopDepartureService.prepare(owner, hero, UUID.randomUUID()), "Owner prepares");
        var departure = DesktopDepartureStore.get(owner.server).find(owner.getUUID());
        helper.assertTrue(DesktopPresence.locked(hero), "Preparing entity is interaction-locked");
        helper.assertTrue(!com.whitecloud233.herobrine_companion.util.HeroMenuValidity.isHeroInPlayerLoadedArea(hero, owner), "Preparation closes inventory and trade menus");
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 3));
        helper.assertTrue(!com.whitecloud233.herobrine_companion.entity.gift.HeroOfferService.handleOffer(hero, owner)
                && owner.getMainHandItem().getCount() == 3, "Offers cannot mutate a frozen departure snapshot");
        helper.assertTrue(DesktopDepartureService.recover(owner.server, departure), "Preparation can be cancelled");
        helper.assertTrue(level.getEntity(hero.getUUID()) == hero && !hero.isRemoved(), "Cancellation keeps the existing body, not a new entity");
        helper.assertTrue(hero.getPersistentData().getInt(DesktopPresence.STATE) == 0 && hero.getEntityData().get(HeroEntity.DESKTOP_PHASE) == 0, "Animation and lock state cleared");
        helper.assertTrue(hero.isFloating() && hero.isNoGravity(), "Cancelling a flying departure keeps the original flight mode");
        hero.discard(); helper.succeed();
    }
}
