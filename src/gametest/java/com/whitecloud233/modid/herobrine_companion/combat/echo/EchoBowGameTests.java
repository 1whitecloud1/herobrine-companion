package com.whitecloud233.modid.herobrine_companion.combat.echo;

import com.mojang.authlib.GameProfile;
import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.api.echo.EchoBowEnchantments;
import com.whitecloud233.modid.herobrine_companion.entity.projectile.EchoArrowEntity;
import com.whitecloud233.modid.herobrine_companion.init.ModEntities;
import com.whitecloud233.modid.herobrine_companion.init.ModItems;
import com.whitecloud233.modid.herobrine_companion.fight.ChallengeVictoryRewards;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

/** Real Forge server integration; this source set is excluded from distribution jars. */
@GameTestHolder(HerobrineCompanion.MODID)
@PrefixGameTestTemplate(false)
public final class EchoBowGameTests {
    private static final ResourceLocation CUSTOM = new ResourceLocation(HerobrineCompanion.MODID, "echo_test_enchantment");
    private static Enchantment custom() { return ForgeRegistries.ENCHANTMENTS.getValue(CUSTOM); }
    private static ItemStack bow() {
        ItemStack bow = new ItemStack(ModItems.ECHO_BOW.get());
        bow.enchant(custom(), 2); bow.getOrCreateTag().putString("ThirdPartyData", "retained"); return bow;
    }
    private static void close(GameTestHelper h, double actual, double expected, String what) { h.assertTrue(Math.abs(actual - expected) < .001, what + ": " + actual); }

    @GameTest(template = "echo_bow_empty")
    public static void enchantmentSnapshot(GameTestHelper h) {
        ItemStack bow = bow(); bow.enchant(Enchantments.POWER_ARROWS, 2); bow.enchant(Enchantments.PUNCH_ARROWS, 1); bow.enchant(Enchantments.FLAMING_ARROWS, 1);
        h.assertTrue(custom().canEnchant(bow), "a modded BOW enchantment accepts the item");
        h.assertTrue(custom().canApplyAtEnchantingTable(bow), "modded bow enchantment works at the table");
        EchoEnchantmentProfile profile = EchoEnchantmentProfile.capture(bow);
        bow.getOrCreateTag().putString("ThirdPartyData", "changed");
        h.assertTrue(profile.weapon().getTag().getString("ThirdPartyData").equals("retained"), "full custom NBT is frozen");
        h.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(custom(), profile.weapon()) == 2, "custom enchantment survives capture");
        close(h, profile.damage(0), 14.5, "vanilla power plus custom adapter");
        close(h, profile.damage(1), 23, "first echo stacks twice");
        close(h, profile.damage(2), 18.9, "second echo stacks then falls off");
        close(h, profile.damage(3), 12, "third echo stacks then falls off");
        close(h, profile.knockback(3), 1.4, "punch stacks");
        h.assertTrue(profile.fireSeconds(3) == 20, "flame capped at 20 seconds");
        EchoEnchantmentProfile loaded = EchoEnchantmentProfile.load(profile.save());
        h.assertTrue(ItemStack.matches(profile.weapon(), loaded.weapon()), "save/load preserves arbitrary weapon NBT");
        close(h, loaded.damage(3), profile.damage(3), "save/load preserves bonuses"); h.succeed();
    }

    @GameTest(template = "echo_bow_empty", timeoutTicks = 40)
    public static void moddedArrowDamagePipeline(GameTestHelper h) {
        var level = h.getLevel();
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "EchoArrowTest"));
        var target = h.spawn(EntityType.COW, 8, 2, 8); target.setNoAi(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80); target.setHealth(80);
        Vec3 origin = target.position().add(0, .8, -4);
        EchoShot shot = new EchoShot(owner.getUUID(), level.dimension(), origin, new Vec3(0, 0, 1), 3, 2, EchoEnchantmentProfile.capture(bow()));
        EchoArrowEntity arrow = new EchoArrowEntity(ModEntities.ECHO_ARROW.get(), level); arrow.configure(shot, owner);
        level.addFreshEntity(arrow);
        h.runAfterDelay(8, () -> {
            close(h, target.getHealth(), 66, "vanilla arrow rounding plus another mod's LivingHurt hook");
            h.assertTrue(arrow.getPersistentData().getInt("FixtureAdapterHits") == 1, "custom per-echo callback ran once");
            h.assertTrue(arrow.getPersistentData().getInt("FixtureForgeHits") == 1, "normal Forge projectile damage event ran");
            h.assertTrue(target.getPersistentData().getInt("FixtureNativeEnchantmentHits") == 1, "native modded enchant callback runs once even after switching away from the bow");
            h.assertTrue(target.getPersistentData().getInt("FixtureNativeEnchantmentLevel") == 2, "native callback reads the frozen enchantment level");
            h.assertTrue(arrow.isRemoved(), "conjured nonpiercing arrows disappear"); h.succeed();
        });
    }

    @GameTest(template = "echo_bow_empty", timeoutTicks = 40)
    public static void vanillaPowerAndStackedFlame(GameTestHelper h) {
        var level = h.getLevel();
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "EchoFlameTest"));
        var target = h.spawn(EntityType.COW, 8, 2, 8); target.setNoAi(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80); target.setHealth(80);
        ItemStack weapon = new ItemStack(ModItems.ECHO_BOW.get());
        weapon.enchant(Enchantments.POWER_ARROWS, 2); weapon.enchant(Enchantments.FLAMING_ARROWS, 1);
        EchoShot shot = new EchoShot(owner.getUUID(), level.dimension(), target.position().add(0, .8, -4),
                new Vec3(0, 0, 1), 3, 3, EchoEnchantmentProfile.capture(weapon));
        var arrow = new EchoArrowEntity(ModEntities.ECHO_ARROW.get(), level); arrow.configure(shot, owner); level.addFreshEntity(arrow);
        h.runAfterDelay(8, () -> {
            close(h, target.getHealth(), 72, "third echo stacks Power once before its damage falloff");
            h.assertTrue(target.getRemainingFireTicks() > 300, "third echo ignites the victim for twenty seconds");
            h.succeed();
        });
    }

    @GameTest(template = "echo_bow_empty")
    public static void replayChainAndWallReturn(GameTestHelper h) {
        EchoEnchantmentProfile profile = EchoEnchantmentProfile.capture(bow());
        UUID owner = UUID.randomUUID(), arrow = UUID.randomUUID();
        EchoShot shot = new EchoShot(owner, Level.OVERWORLD, new Vec3(1, 2, 3), new Vec3(0, 0, 1), 3, 0, profile);
        EchoReplayQueue queue = new EchoReplayQueue();
        queue.primary(shot, arrow, false, 0);
        queue.impact(shot, arrow, new Vec3(1, 2, 12), true, 5);
        h.assertTrue(queue.due(19).isEmpty(), "echo does not leave early");
        EchoShot first = queue.due(20).get(0);
        close(h, first.origin().z, 11.7, "wall return starts outside the hit block");
        h.assertTrue(first.direction().z < 0, "wall return aims at recorded firing origin");
        UUID echoArrow = UUID.randomUUID(); queue.impact(first, echoArrow, new Vec3(1, 2, 8), false, 21);
        EchoShot second = queue.due(41).get(0);
        h.assertTrue(second.generation() == 2 && second.origin().equals(first.origin()), "second echo preserves recorded location");
        h.assertTrue(second.enchantments() == profile, "all generations share the original snapshot");
        queue.impact(second, UUID.randomUUID(), new Vec3(1,2,8), false, 42);
        EchoShot third = queue.due(62).get(0);
        h.assertTrue(third.generation() == 3 && third.echo() == null, "exactly three generations"); h.succeed();
    }

    @GameTest(template = "echo_bow_empty")
    public static void heldEchoTimeoutAndCleanup(GameTestHelper h) {
        EchoShot shot = new EchoShot(UUID.randomUUID(), Level.OVERWORLD, Vec3.ZERO, new Vec3(0,0,1), 3, 0, EchoEnchantmentProfile.capture(bow()));
        EchoReplayQueue queue = new EchoReplayQueue(); queue.primary(shot, UUID.randomUUID(), true, 0);
        h.assertTrue(queue.due(599).isEmpty(), "sneak holds the echo for thirty seconds");
        h.assertTrue(queue.due(600).get(0).generation() == 1, "held echo releases at the timeout");
        queue.primary(shot, UUID.randomUUID(), true, 700);
        EchoShot released = queue.primary(shot, UUID.randomUUID(), true, 720);
        h.assertTrue(released != null && released.origin().equals(shot.origin()), "next shot releases the previous held echo");
        queue.forget(shot.owner()); h.assertTrue(queue.due(10000).isEmpty(), "logout/death cleanup cancels held and pending echoes"); h.succeed();
    }

    @GameTest(template = "echo_bow_empty")
    public static void sphericalLandingDamage(GameTestHelper h) {
        var level = h.getLevel(); var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "EchoBurstTest"));
        Vec3 point = Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(8, 2, 8)));
        var low = h.spawn(EntityType.COW, 8, 2, 8); low.setNoAi(true);
        var high = h.spawn(EntityType.COW, 8, 7, 8); high.setNoAi(true);
        var outside = h.spawn(EntityType.COW, 13, 2, 13); outside.setNoAi(true);
        EchoShot shot = new EchoShot(owner.getUUID(), level.dimension(), point, new Vec3(0,0,1), 3, 0, EchoEnchantmentProfile.capture(new ItemStack(ModItems.ECHO_BOW.get())));
        EchoLandingBursts.sound(level, owner, shot, point, false);
        close(h, low.getHealth(), 7, "direct body receives half arrow damage");
        close(h, high.getHealth(), 7, "upper floor receives the spherical burst");
        close(h, outside.getHealth(), 10, "diagonal body beyond six blocks is excluded"); h.succeed();
    }

    @GameTest(template = "echo_bow_empty")
    public static void victoryRewardDelivery(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "EchoRewardTest"));
        Vec3 returned = Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(8, 2, 8)));
        player.setPos(returned);
        ChallengeVictoryRewards.grant(player);
        h.assertTrue(player.getInventory().countItem(ModItems.ECHO_BOW.get()) == 1, "one victory gives exactly one bow");
        h.assertTrue(EchoBowUse.usable(player), "new bow remains usable without an optional combat integration");
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(net.minecraft.world.item.Items.STONE, 64));
        ChallengeVictoryRewards.grant(player);
        var drops = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(returned, returned).inflate(2), e -> e.getItem().is(ModItems.ECHO_BOW.get()));
        h.assertTrue(drops.size() == 1 && drops.get(0).getItem().getCount() == 1, "full inventory receives one bow at the return position");
        h.succeed();
    }

    @Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent public static void register(RegisterEvent event) {
            event.register(ForgeRegistries.Keys.ENCHANTMENTS, registry -> registry.register(CUSTOM, new Enchantment(
                    Enchantment.Rarity.RARE, EnchantmentCategory.BOW, new EquipmentSlot[]{EquipmentSlot.MAINHAND}) {
                @Override public int getMaxLevel() { return 3; }
                @Override public void doPostAttack(net.minecraft.world.entity.LivingEntity owner, net.minecraft.world.entity.Entity target, int level) {
                    target.getPersistentData().putInt("FixtureNativeEnchantmentHits", target.getPersistentData().getInt("FixtureNativeEnchantmentHits") + 1);
                    target.getPersistentData().putInt("FixtureNativeEnchantmentLevel", level);
                }
            }));
        }
        @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
            event.enqueueWork(() -> EchoBowEnchantments.register(CUSTOM, new EchoBowEnchantments.Adapter() {
                @Override public EchoBowEnchantments.Bonus snapshot(ItemStack weapon, int level, double baseDamage) {
                    CompoundTag state = new CompoundTag(); state.putString("Frozen", "fixture");
                    return new EchoBowEnchantments.Bonus(level * 2, 0, 0, state);
                }
                @Override public void onHit(EchoArrowEntity arrow, net.minecraft.world.entity.Entity target, int level, CompoundTag state) {
                    if (!state.getString("Frozen").equals("fixture")) throw new AssertionError("adapter state lost");
                    arrow.getPersistentData().putInt("FixtureAdapterHits", arrow.getPersistentData().getInt("FixtureAdapterHits") + 1);
                }
            }));
        }
    }
    @Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID)
    public static final class ForgeFixture {
        @SubscribeEvent public static void hurt(LivingHurtEvent event) {
            if (!(event.getSource().getDirectEntity() instanceof EchoArrowEntity arrow)
                    || EnchantmentHelper.getItemEnchantmentLevel(custom(), arrow.sourceWeapon()) == 0) return;
            event.setAmount(event.getAmount() + 3);
            arrow.getPersistentData().putInt("FixtureForgeHits", arrow.getPersistentData().getInt("FixtureForgeHits") + 1);
        }
    }
}
