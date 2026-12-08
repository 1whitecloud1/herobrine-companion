package com.whitecloud233.herobrine_companion.desktop;

import com.mojang.authlib.GameProfile;
import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.herobrine_companion.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@GameTestHolder(HerobrineCompanion.MODID)
@PrefixGameTestTemplate(false)
public final class DesktopDepartureRecoveryGameTests {
    @GameTest(template = "echo_bow_empty", timeoutTicks = 240)
    public static void lostRuntimeLeaseRestoresStoredOriginal(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "DesktopCrashRecovery"));
        BlockPos feet = helper.absolutePos(new BlockPos(5, 2, 5));
        level.setBlockAndUpdate(feet.below(), Blocks.STONE.defaultBlockState());
        Vec3 position = Vec3.atBottomCenterOf(feet);
        owner.setPos(position);
        HeroEntity hero = ModEntities.HERO.get().create(level);
        hero.moveTo(position); hero.setOwnerUUID(owner.getUUID()); hero.setNoAi(true); hero.setOnGround(true);
        hero.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD, 7));
        level.addFreshEntity(hero);
        helper.assertTrue(DesktopDepartureService.prepare(owner, hero, UUID.randomUUID()), "Preparation accepted");
        var departure = DesktopDepartureStore.get(owner.server).find(owner.getUUID());
        helper.startSequence().thenIdle(71)
                .thenWaitUntil(() -> helper.assertTrue(DesktopWaitingRoom.ready(owner.server.getLevel(DesktopPresence.DIMENSION)), "Waiting chunk is ready"))
                .thenExecute(() -> helper.assertTrue(DesktopDepartureService.commit(owner, departure), "Original moved to waiting room"))
                .thenExecute(() -> {
                    var store = DesktopDepartureStore.get(owner.server);
                    var serialized = store.save(new CompoundTag(), level.registryAccess());
                    var reloaded = DesktopDepartureStore.load(serialized);
                    helper.assertTrue(reloaded.find(owner.getUUID()).snapshot().getList("HandItems", 10).size() == 2,
                            "Crash recovery record keeps equipment");
                    DesktopDepartureService.recoverOwner(owner.server, owner.getUUID());
                })
                .thenWaitUntil(() -> helper.assertTrue(level.getEntity(hero.getUUID()) instanceof HeroEntity, "Original returned after lease loss"))
                .thenExecute(() -> {
                    HeroEntity restored = (HeroEntity) level.getEntity(hero.getUUID());
                    helper.assertTrue(restored.getMainHandItem().is(Items.EMERALD) && restored.getMainHandItem().getCount() == 7,
                            "Recovery preserves the original stack");
                    helper.assertTrue(!DesktopDepartureService.recover(owner.server, departure), "Stale recovery does not duplicate the body");
                    helper.assertTrue(DesktopCompletedReturns.find(owner.server, owner.getUUID(), departure.token()).equals(hero.getUUID()),
                            "Lost acknowledgement can be answered idempotently");
                    restored.discard();
                }).thenSucceed();
    }

    @GameTest(template = "echo_bow_empty")
    public static void atomicJournalKeepsStateOnWriteFailure(GameTestHelper helper) throws Exception {
        Path directory = Files.createTempDirectory("hc-departure-journal-");
        try {
            UUID owner = UUID.randomUUID(), hero = UUID.randomUUID(), token = UUID.randomUUID();
            CompoundTag snapshot = new CompoundTag(); snapshot.putUUID("UUID", hero); snapshot.putString("Kept", "original");
            DesktopDepartureStore store = new DesktopDepartureStore();
            store.put(new DesktopDepartureStore.Departure(owner, hero, token, snapshot, "minecraft:overworld", 1, 70, 1, 0, 0, DesktopPresence.PARKED));
            Path file = directory.resolve("journal.dat");
            store.save(file.toFile(), helper.getLevel().registryAccess());
            var loaded = DesktopDepartureStore.load(NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap()).getCompound("data"));
            helper.assertTrue(loaded.find(owner).snapshot().getString("Kept").equals("original"), "Compressed recovery journal reloads");
            CompoundTag external = loaded.find(owner).snapshot(); external.putString("Kept", "changed");
            helper.assertTrue(loaded.find(owner).snapshot().getString("Kept").equals("original"), "Snapshot is not aliased");
            Path blocked = Files.createDirectory(directory.resolve("blocked.dat"));
            Path marker = Files.writeString(blocked.resolve("keep"), "keep");
            store.setDirty();
            boolean rejected = false;
            try { store.save(blocked.toFile(), helper.getLevel().registryAccess()); } catch (java.io.UncheckedIOException expected) { rejected = true; }
            helper.assertTrue(rejected && store.isDirty() && Files.readString(marker).equals("keep"), "Failed save keeps pending recovery and existing target");
            helper.succeed();
        } finally {
            try (var files = Files.walk(directory)) { for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(file); }
        }
    }
}
