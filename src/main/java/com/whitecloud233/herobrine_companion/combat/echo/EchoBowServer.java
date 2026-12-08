package com.whitecloud233.herobrine_companion.combat.echo;

import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.api.echo.EchoBowEnchantmentEvent;
import com.whitecloud233.herobrine_companion.entity.projectile.EchoArrowEntity;
import com.whitecloud233.herobrine_companion.init.ModEntities;
import com.whitecloud233.herobrine_companion.network.echo.EchoBowNetwork;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Server composition root: input validation and coordination of the independent bow systems. */
@EventBusSubscriber(modid = HerobrineCompanion.MODID)
public final class EchoBowServer {
    private record Pending(EchoEnchantmentProfile enchantments, boolean sneaking) { }
    private static final class Action {
        final EchoActionClock<Pending> clock = new EchoActionClock<>();
        final ServerLevel level;
        final int slot;
        float facing;
        int target = -1;
        long wireSerial, clockSerial = -1;
        Action(ServerPlayer owner) { level = owner.serverLevel(); slot = owner.getInventory().selected; facing = owner.getYRot(); }
    }
    private static final class Session {
        final Map<UUID, Action> actions = new HashMap<>();
        final EchoReplayQueue replays = new EchoReplayQueue();
        final EchoLandingBursts bursts = new EchoLandingBursts();
        long serial;
    }
    private static final Map<MinecraftServer, Session> SESSIONS = new WeakHashMap<>();
    private EchoBowServer() { }
    private static Session session(MinecraftServer server) { return SESSIONS.computeIfAbsent(server, key -> new Session()); }
    private static long now(MinecraftServer server) { return server.overworld().getGameTime(); }
    public static boolean usable(ServerPlayer player) {
        return EchoBowUse.usable(player);
    }
    public static void click(ServerPlayer player) {
        if (!usable(player)) return;
        Session session = session(player.server);
        Action action = session.actions.get(player.getUUID());
        if (action != null && (action.level != player.level() || action.slot != player.getInventory().selected)) {
            cancel(player, action); session.actions.remove(player.getUUID()); action = null;
        }
        if (action == null) { action = new Action(player); session.actions.put(player.getUUID(), action); }
        long tick = now(player.server);
        if (!action.clock.canRequest(tick)) return;
        ItemStack weapon = player.getMainHandItem();
        var result = EventHooks.onArrowNock(weapon, player.level(), player, InteractionHand.MAIN_HAND, true);
        if (result != null) return;
        Pending pending = new Pending(EchoEnchantmentProfile.capture(weapon), player.isShiftKeyDown());
        if (action.clock.request(pending, tick)) notify(player, action, tick, false);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Session session = SESSIONS.get(server);
        if (session == null) return;
        long tick = now(server);
        session.actions.entrySet().removeIf(entry -> {
            ServerPlayer owner = server.getPlayerList().getPlayer(entry.getKey());
            Action action = entry.getValue();
            if (owner == null || !usable(owner) || action.level != owner.level() || action.slot != owner.getInventory().selected) {
                if (owner != null) cancel(owner, action);
                return true;
            }
            Pending pending = action.clock.take(tick);
            if (pending != null) fire(owner, action, pending, session, tick);
            var target = action.level.getEntity(action.target);
            if (target != null && target.isAlive()) action.facing = (float) Math.toDegrees(Math.atan2(owner.getX() - target.getX(), target.getZ() - owner.getZ()));
            else action.facing = owner.getYRot();
            if (action.clock.advance(tick)) notify(owner, action, tick, false);
            else if (action.clock.finished(tick)) { cancel(owner, action); }
            else if (action.clock.active() && tick % 7 == 0) notify(owner, action, tick, false);
            // Retain only a tiny clock while the bow remains equipped, preserving the eight-clip order.
            return false;
        });
        session.bursts.tick(server, tick);
        for (EchoShot shot : session.replays.due(tick)) launch(server, shot);
    }

    private static void fire(ServerPlayer owner, Action action, Pending pending, Session session, long tick) {
        int charge = EventHooks.onArrowLoose(pending.enchantments.weapon(), owner.level(), owner, 20, true);
        if (charge < 0) { cancel(owner, action); return; }
        float power = BowItem.getPowerForTime(charge);
        if (power < .1f) return;
        Vec3 direction = owner.getLookAngle();
        Vec3 origin = owner.getEyePosition().add(direction.scale(.5));
        EchoAim.Aim aim = EchoAim.select(owner, origin, direction);
        action.target = aim.targetId();
        boolean primary = true;
        for (Vec3 launchDirection : EchoProjectilePattern.directions(owner, pending.enchantments.weapon(), aim.direction())) {
            EchoShot shot = new EchoShot(owner.getUUID(), owner.level().dimension(), owner.getEyePosition().add(launchDirection.scale(.5)),
                    launchDirection, EchoBowRules.SPEED * power, 0, pending.enchantments);
            EchoArrowEntity arrow = launch(owner.server, shot);
            if (arrow == null) continue;
            if (primary) {
                EchoShot held = session.replays.primary(shot, arrow.getUUID(), pending.sneaking, tick);
                if (held != null) launch(owner.server, held);
                primary = false;
            } else session.replays.additionalPrimary(shot, arrow.getUUID(), tick);
        }
        if (primary) cancel(owner, action);
    }

    private static EchoArrowEntity launch(MinecraftServer server, EchoShot shot) {
        if (shot == null) return null;
        ServerPlayer owner = server.getPlayerList().getPlayer(shot.owner());
        ServerLevel level = server.getLevel(shot.dimension());
        if (owner == null || !owner.isAlive() || level == null || owner.level() != level
                || !level.hasChunkAt(BlockPos.containing(shot.origin()))) return null;
        EchoArrowEntity arrow = new EchoArrowEntity(ModEntities.ECHO_ARROW.get(), level);
        arrow.configure(shot, owner);
        if (!level.noCollision(arrow, arrow.getBoundingBox())) return null;
        NeoForge.EVENT_BUS.post(new EchoBowEnchantmentEvent.Launch(arrow));
        if (!level.addFreshEntity(arrow)) return null;
        effect(level, shot.origin(), shot.direction(), shot.generation(), 0, .8);
        level.playSound(null, shot.origin().x, shot.origin().y, shot.origin().z,
                SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, .7f, 1.05f + shot.generation() * .15f);
        return arrow;
    }

    public static void impact(EchoArrowEntity arrow, EchoShot shot, Vec3 point, boolean block) {
        if (!(arrow.level() instanceof ServerLevel level) || !shot.dimension().equals(level.dimension())) return;
        Session session = session(level.getServer());
        long tick = now(level.getServer());
        session.replays.impact(shot, arrow.getUUID(), point, block, tick);
        session.bursts.record(shot, point, block, tick);
        effect(level, point, shot.direction(), shot.generation(), 1, 1.4);
    }

    public static void effect(ServerLevel level, Vec3 point, Vec3 direction, int generation, int kind, double radius) {
        var packet = new EchoBowNetwork.Effect(level.dimension().location(), point, direction, generation, kind, (float) radius);
        for (ServerPlayer viewer : level.players()) if (viewer.distanceToSqr(point) <= 96 * 96) EchoBowNetwork.send(viewer, packet);
        if (kind == 2) level.playSound(null, point.x, point.y, point.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, .7f, .65f);
    }
    private static void notify(ServerPlayer owner, Action action, long tick, boolean stop) {
        if (action.clockSerial != action.clock.serial()) {
            action.clockSerial = action.clock.serial(); action.wireSerial = ++session(owner.server).serial;
        }
        var packet = new EchoBowNetwork.Action(action.level.dimension().location(), owner.getUUID(), owner.getId(),
                stop ? 0 : action.clock.clip(), action.wireSerial, (long) action.clock.started(), tick, action.facing, action.target);
        for (ServerPlayer viewer : action.level.players()) if (viewer == owner || viewer.distanceToSqr(owner) <= 96 * 96) EchoBowNetwork.send(viewer, packet);
    }
    private static void cancel(ServerPlayer owner, Action action) {
        if (action.clock.active()) notify(owner, action, now(owner.server), true);
        action.clock.cancel();
    }
    private static void forget(ServerPlayer owner) {
        Session session = SESSIONS.get(owner.server);
        if (session == null) return;
        Action action = session.actions.remove(owner.getUUID());
        if (action != null) cancel(owner, action);
        session.replays.forget(owner.getUUID()); session.bursts.forget(owner.getUUID());
        for (ServerLevel level : owner.server.getAllLevels())
            for (var entity : level.getAllEntities())
                if (entity instanceof EchoArrowEntity arrow && arrow.recordedShot() != null && arrow.recordedShot().owner().equals(owner.getUUID())) arrow.discard();
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void death(LivingDeathEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { SESSIONS.remove(event.getServer()); }
}
