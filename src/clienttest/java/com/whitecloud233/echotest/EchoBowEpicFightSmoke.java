package com.whitecloud233.echotest;

import com.mojang.blaze3d.platform.InputConstants;
import com.whitecloud233.herobrine_companion.client.echo.EchoBowClientState;
import com.whitecloud233.herobrine_companion.combat.echo.EchoBowServer;
import com.whitecloud233.herobrine_companion.combat.echo.EchoBowUse;
import com.whitecloud233.herobrine_companion.compat.safety.CompatPreflight;
import com.whitecloud233.herobrine_companion.entity.projectile.EchoArrowEntity;
import com.whitecloud233.herobrine_companion.init.ModItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;

/** Real integrated-server gameplay with EF installed: rebound input, all clips, dodge and both viewpoints. */
public final class EchoBowEpicFightSmoke {
    private static final AtomicInteger PRIMARIES = new AtomicInteger();
    private static final AtomicReference<Throwable> FAILURE = new AtomicReference<>();
    private static final AtomicBoolean PREPARED = new AtomicBoolean(), DODGE_CHECKED = new AtomicBoolean(), FINISHED = new AtomicBoolean();
    private static UUID owner;
    private static Cow target;
    private static int worldTicks, shots, sinceShot, dodgeTicks, warmup;
    private static boolean started, sawDodge, attacking;
    private EchoBowEpicFightSmoke() { }
    public static void start(Minecraft mc) {
        if (!CompatPreflight.available("epicfight")) throw new AssertionError("Epic Fight integration rejected its runtime contract");
        NeoForge.EVENT_BUS.addListener(EchoBowEpicFightSmoke::joined);
        NeoForge.EVENT_BUS.addListener(EchoBowEpicFightSmoke::serverTick);
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        mc.createWorldOpenFlows().createFreshLevel("echo_epic_smoke_" + System.currentTimeMillis(),
                new LevelSettings("Echo Epic Fight smoke", GameType.CREATIVE, false, Difficulty.NORMAL,
                        true, rules, WorldDataConfiguration.DEFAULT),
                new WorldOptions(0, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                        .getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
    }
    private static void joined(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof EchoArrowEntity arrow && arrow.generation() == 0
                && arrow.recordedShot() != null && arrow.recordedShot().owner().equals(owner)) {
            int count = PRIMARIES.incrementAndGet();
            System.out.println("ECHO_EP_PRIMARY " + count + " serverTime=" + event.getLevel().getGameTime());
        }
    }
    private static void serverTick(ServerTickEvent.Post event) {
        
        if (owner == null || DODGE_CHECKED.get() || !PREPARED.get()) return;
        try {
            if (++dodgeTicks != 4) return;
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(owner);
            PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
            require(patch.getEntityState().inaction(), "native dodge state became active on the server");
            require(!EchoBowUse.usable(player), "server rejects shooting during dodge");
            EchoBowServer.click(player);
            require(PRIMARIES.get() == 0, "rejected dodge input produces no primary arrow"); DODGE_CHECKED.set(true);
        } catch (Throwable error) { FAILURE.set(error); }
    }
    public static boolean tick(Minecraft mc) throws Exception {
        mc.setWindowActive(true);
        if (FAILURE.get() != null) throw new AssertionError("Integrated-server test failed", FAILURE.get());
        if (mc.player == null || mc.level == null || mc.getOverlay() != null) return false;
        if (++worldTicks < 80) return false;
        if (!started) {
            started = true; owner = mc.player.getUUID();
            mc.getSingleplayerServer().execute(() -> {
                try {
                    ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayer(owner);
                    player.getInventory().selected = 0; player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.ECHO_BOW.get()));
                    player.inventoryMenu.broadcastChanges();
                    player.setYRot(0); player.setXRot(0);
                    target = EntityType.COW.create(player.serverLevel()); target.setNoAi(true);
                    target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); target.setHealth(1000);
                    target.setPos(player.getX(), player.getY(), player.getZ() + 10); player.serverLevel().addFreshEntity(target);
                    PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
                    require(patch != null, "server player has an EF patch"); patch.toEpicFightMode(true);
                    patch.playAnimationSynchronized(Animations.BIPED_ROLL_FORWARD, 0); PREPARED.set(true);
                } catch (Throwable error) { FAILURE.set(error); }
            });
            return false;
        }
        mc.player.setYRot(0); mc.player.setXRot(0);
        PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(mc.player, PlayerPatch.class);
        if (patch == null || !patch.isEpicFightMode() || !EchoBowUse.holdsBow(mc.player)) return false;
        if (patch.getEntityState().inaction()) {
            sawDodge = true; require(EchoBowClientState.pose(mc.player, 0) == null, "EF owns the body while dodging"); return false;
        }
        if (!DODGE_CHECKED.get()) return false;
        if (!attacking) {
            if (++warmup < 8) return false;
            require(sawDodge, "native dodge synchronized to the client");
            require(EchoBowClientState.pose(mc.player, 0) != null, "authored rig resumes after dodge");
            CapabilityItem capability = EpicFightCapabilities.getItemStackCapability(mc.player.getMainHandItem());
            require(capability instanceof yesman.epicfight.world.capabilities.item.WeaponCapability weaponCapability && weaponCapability.hasMatchingTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("epicfight", "bow")), "Echo bow has EF's ranged bow capability: " + capability.getClass().getName() + "/" + capability.getWeaponCategory());
            EpicFightKeyMappings.ATTACK.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_V)); KeyMapping.resetMapping();
            require(!EpicFightKeyMappings.ATTACK.getKey().equals(mc.options.keyAttack.getKey()), "EF attack binding differs from vanilla");
            mc.options.setCameraType(CameraType.FIRST_PERSON); attacking = true; sinceShot = 30;
        }
        if (++sinceShot == 5 && (shots == 1 || shots == 5)) {
            Path output = Path.of(System.getProperty("echo.bow.smoke.output"));
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(output.resolve(shots == 1 ? "epic-first-person.png" : "epic-third-person.png")); }
        }
        if (shots < 8 && sinceShot >= 30) {
            require(patch.isEpicFightMode(), "battle mode stays enabled");
            if (shots == 4) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            System.out.println("ECHO_EP_PRESS " + (shots + 1) + " clientTime=" + mc.level.getGameTime() + " ready=" + EchoBowUse.usable(mc.player) + " focus=" + mc.isWindowActive());
            mc.getSingleplayerServer().execute(() -> {
                ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayer(owner);
                System.out.println("ECHO_EP_SERVER_READY " + EchoBowUse.usable(player) + " serverTime=" + player.level().getGameTime());
            });
            KeyMapping.click(EpicFightKeyMappings.ATTACK.getKey()); shots++; sinceShot = 0;
        }
        if (shots == 8 && sinceShot >= 30 && !FINISHED.get()) {
            mc.getSingleplayerServer().execute(() -> {
                try {
                    require(PRIMARIES.get() == 8, "eight EF attacks create exactly eight primary arrows, got " + PRIMARIES.get());
                    require(target.getHealth() < 1000, "arrows damage an entity through the live EF server pipeline");
                    PlayerPatch<?> serverPatch = EpicFightCapabilities.getEntityPatch(mc.getSingleplayerServer().getPlayerList().getPlayer(owner), PlayerPatch.class);
                    require(serverPatch.isEpicFightMode(), "server remains in battle mode"); FINISHED.set(true);
                } catch (Throwable error) { FAILURE.set(error); }
            });
        }
        if (FINISHED.get()) {
            Files.writeString(Path.of(System.getProperty("echo.bow.smoke.output"), "epicfight-smoke.txt"),
                    "passed: native bow capability; rebound EF attack; exactly eight primary arrows; live damage; dodge gate and animation handoff; first/third person; battle mode preserved");
            return true;
        }
        return false;
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
