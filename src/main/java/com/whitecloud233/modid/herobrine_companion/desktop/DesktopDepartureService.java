package com.whitecloud233.modid.herobrine_companion.desktop;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.entity.logic.data.HeroStateManager;
import com.whitecloud233.modid.herobrine_companion.entity.logic.data.HeroWorldData;
import com.whitecloud233.modid.herobrine_companion.network.desktop.DesktopTravelChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class DesktopDepartureService {
    private record Lease(long readyAt, long expiresAt) { }
    private static final Map<MinecraftServer, Map<UUID, Lease>> LEASES = new WeakHashMap<>();

    private DesktopDepartureService() { }

    public static boolean active(MinecraftServer server, UUID owner) {
        return owner != null && DesktopDepartureStore.get(server).find(owner) != null;
    }

    public static void handle(ServerPlayer player, DesktopTravelChannel.Request request) {
        MinecraftServer server = player.server;
        var store = DesktopDepartureStore.get(server);
        var departure = store.find(player.getUUID());
        if (departure == null && request.action() == DesktopTravelChannel.RETURN) {
            UUID completedHero = DesktopCompletedReturns.find(server, player.getUUID(), request.token());
            if (completedHero != null) DesktopTravelChannel.INSTANCE.sendToPlayer(player,
                    new DesktopTravelChannel.Status(DesktopTravelChannel.RETURNED, request.token(), completedHero, ""));
            return;
        }
        if (departure != null && !departure.token().equals(request.token())) {
            DesktopTravelChannel.INSTANCE.sendToPlayer(player, new DesktopTravelChannel.Status(DesktopTravelChannel.REJECTED,
                    request.token(), departure.hero(), "already_away"));
            return;
        }
        if (request.action() == DesktopTravelChannel.REQUEST) {
            if (departure != null) {
                reply(player, departure, departure.phase() == DesktopPresence.PREPARING ? DesktopTravelChannel.PREPARED : DesktopTravelChannel.DEPARTED, "");
                return;
            }
            Entity entity = player.serverLevel().getEntity(request.entityId());
            HeroEntity hero = entity instanceof HeroEntity candidate ? candidate : null;
            if (!DesktopDepartureRules.allowed(hero, player)) {
                DesktopTravelChannel.INSTANCE.sendToPlayer(player, new DesktopTravelChannel.Status(DesktopTravelChannel.REJECTED,
                        request.token(), hero == null ? new UUID(0, 0) : hero.getUUID(), "unsafe"));
                return;
            }
            prepare(player, hero, request.token());
            return;
        }
        if (departure == null || !departure.token().equals(request.token())) return;
        long now = server.getTickCount();
        if (request.action() == DesktopTravelChannel.COMMIT) commit(player, departure);
        else if (request.action() == DesktopTravelChannel.HEARTBEAT && departure.phase() == DesktopPresence.PARKED)
            leases(server).put(player.getUUID(), new Lease(0, now + DesktopPresence.LEASE_TICKS));
        else if (request.action() == DesktopTravelChannel.RETURN) recover(server, departure);
    }

    public static boolean prepare(ServerPlayer player, HeroEntity hero, UUID token) {
        if (!DesktopDepartureRules.allowed(hero, player) || active(player.server, player.getUUID())) return false;
        if (DesktopWaitingRoom.prepare(player.server) == null) return false;
        CompoundTag snapshot = DesktopEntitySnapshot.capture(hero);
        var departure = new DesktopDepartureStore.Departure(player.getUUID(), hero.getUUID(), token, snapshot,
                hero.level().dimension().location().toString(), hero.getX(), hero.getY(), hero.getZ(), hero.getYRot(), hero.getXRot(), DesktopPresence.PREPARING);
        var store = DesktopDepartureStore.get(player.server);
        store.put(departure);
        try { store.flush(player.server); }
        catch (java.io.UncheckedIOException error) { store.remove(player.getUUID()); DesktopWaitingRoom.release(player.server); throw error; }
        leases(player.server).put(player.getUUID(), new Lease(player.server.getTickCount() + DesktopPresence.ANIMATION_TICKS,
                player.server.getTickCount() + DesktopPresence.PREPARE_TIMEOUT));
        hero.getPersistentData().putInt(DesktopPresence.STATE, DesktopPresence.PREPARING);
        hero.getEntityData().set(HeroEntity.DESKTOP_PHASE, DesktopPresence.PREPARING);
        hero.getEntityData().set(HeroEntity.DESKTOP_START_TICK, hero.tickCount);
        hero.getNavigation().stop(); hero.setTarget(null); hero.setDeltaMovement(Vec3.ZERO); hero.setNoAi(true);
        reply(player, departure, DesktopTravelChannel.PREPARED, "");
        return true;
    }

    public static boolean commit(ServerPlayer player, DesktopDepartureStore.Departure departure) {
        MinecraftServer server = player.server;
        var current = DesktopDepartureStore.get(server).find(player.getUUID());
        if (current == null || !current.token().equals(departure.token())) return false;
        departure = current;
        Lease lease = leases(server).get(player.getUUID());
        if (departure.phase() == DesktopPresence.PARKED) { reply(player, departure, DesktopTravelChannel.DEPARTED, ""); return true; }
        if (lease == null || server.getTickCount() < lease.readyAt()) return false;
        ServerLevel origin = dimension(server, departure.dimension());
        HeroEntity hero = origin == null ? null : hero(origin, departure.hero());
        if (hero == null || !hero.isAlive() || hero.level() != player.level() || !hero.getOwnerUUID().equals(player.getUUID())
                || hero.hurtTime > 0 || hero.isOnFire() || !player.isAlive()) { recover(server, departure); return false; }
        ServerLevel waiting = DesktopWaitingRoom.prepare(server);
        if (waiting == null) { recover(server, departure); return false; }
        if (!DesktopWaitingRoom.ready(waiting)) return false;
        HeroStateManager.backupToGlobal(hero);
        departure = DesktopEntitySnapshot.refresh(hero, departure);
        DesktopDepartureStore.get(server).put(departure);
        DesktopDepartureStore.get(server).flush(server);
        HeroEntity parked = DesktopEntityTransfer.move(hero, waiting, departure.snapshot(), new Vec3(8.5, 80, 8.5), true);
        if (parked == null) {
            leases(server).remove(player.getUUID());
            recover(server, departure);
            reply(player, departure, DesktopTravelChannel.REJECTED, "transfer_failed");
            return false;
        }
        parked.getHeroBrain().load(departure.snapshot().getCompound("DesktopBrainBackup"));
        parked.getEntityData().set(HeroEntity.DESKTOP_PHASE, DesktopPresence.PARKED);
        HeroWorldData.get(waiting).setActiveHeroUUID(player.getUUID(), parked.getUUID());
        storeParked(server, departure);
        reply(player, departure, DesktopTravelChannel.DEPARTED, "");
        return true;
    }

    private static void storeParked(MinecraftServer server, DesktopDepartureStore.Departure departure) {
        var store = DesktopDepartureStore.get(server);
        store.put(departure.phase(DesktopPresence.PARKED)); store.flush(server);
        leases(server).put(departure.owner(), new Lease(0, server.getTickCount() + DesktopPresence.LEASE_TICKS));
    }

    public static boolean recover(MinecraftServer server, DesktopDepartureStore.Departure departure) {
        var current = DesktopDepartureStore.get(server).find(departure.owner());
        if (current == null || !current.token().equals(departure.token())) return false;
        departure = current;
        ServerLevel origin = dimension(server, departure.dimension());
        if (origin == null) return false;
        BlockPos anchor = BlockPos.containing(departure.x(), departure.y(), departure.z());
        var originChunk = new net.minecraft.world.level.ChunkPos(anchor);
        origin.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.PORTAL, originChunk, 3, anchor);
        origin.getChunkAt(anchor);
        if (!origin.areEntitiesLoaded(originChunk.toLong())) return false;
        if (departure.phase() == DesktopPresence.PARKED && !DesktopWaitingRoom.ready(DesktopWaitingRoom.prepare(server))) return false;
        HeroEntity existing = find(server, departure.hero());
        HeroEntity returned;
        if (existing != null && existing.level() != server.getLevel(DesktopPresence.DIMENSION)) {
            returned = existing;
            reset(returned, departure);
        } else {
            Vec3 position = DesktopReturnPosition.find(origin, anchor, departure.snapshot().getBoolean("NoGravity"));
            if (position == null) return false;
            returned = existing == null ? DesktopEntityTransfer.recreate(origin, departure, position)
                    : DesktopEntityTransfer.move(existing, origin, departure.snapshot(), position, false);
            if (returned == null) return false;
            reset(returned, departure);
        }
        for (ServerLevel loaded : server.getAllLevels()) {
            if (loaded == returned.level()) continue;
            if (loaded.getEntity(departure.hero()) instanceof HeroEntity duplicate
                    && departure.owner().equals(duplicate.getOwnerUUID())) duplicate.discard();
        }
        var profile = HeroWorldData.get((ServerLevel) returned.level());
        profile.setActiveHeroUUID(departure.owner(), returned.getUUID());
        profile.setLastKnownHeroPos(departure.owner(), GlobalPos.of(returned.level().dimension(), returned.blockPosition()));
        HeroStateManager.backupToGlobal(returned);
        // Persist the restored entity before consuming the recovery journal; a crash must not lose the original.
        if (!server.saveEverything(true, true, false)) return false;
        DesktopDepartureStore store = DesktopDepartureStore.get(server);
        store.remove(departure.owner());
        try { store.flush(server); }
        catch (java.io.UncheckedIOException error) { store.put(departure); throw error; }
        DesktopCompletedReturns.record(server, departure.owner(), departure.token(), departure.hero());
        leases(server).remove(departure.owner());
        ServerPlayer owner = server.getPlayerList().getPlayer(departure.owner());
        if (owner != null) reply(owner, departure, DesktopTravelChannel.RETURNED, "");
        if (DesktopDepartureStore.get(server).all().isEmpty()) DesktopWaitingRoom.release(server);
        return true;
    }

    public static void tick(MinecraftServer server) {
        var store = DesktopDepartureStore.get(server);
        if (!store.all().isEmpty()) DesktopWaitingRoom.prepare(server);
        for (var departure : store.all()) {
            Lease lease = leases(server).get(departure.owner());
            if (lease == null || server.getTickCount() > lease.expiresAt()) {
                try { recover(server, departure); }
                catch (RuntimeException error) { LogUtils.getLogger().error("Desktop return deferred; saved original retained", error); }
            }
        }
    }

    public static void recoverOwner(MinecraftServer server, UUID owner) {
        if (owner == null) return;
        var departure = DesktopDepartureStore.get(server).find(owner);
        if (departure != null) { leases(server).remove(owner); recover(server, departure); }
    }

    public static void stopping(MinecraftServer server) {
        for (var departure : DesktopDepartureStore.get(server).all()) recover(server, departure);
        DesktopDepartureStore.get(server).flush(server);
        LEASES.remove(server);
        DesktopCompletedReturns.clear(server);
    }

    public static boolean parked(HeroEntity hero) { return hero.level().dimension() == DesktopPresence.DIMENSION || hero.getPersistentData().getInt(DesktopPresence.STATE) == DesktopPresence.PARKED; }

    public static boolean interceptTick(HeroEntity hero) {
        if (parked(hero)) { hero.setDeltaMovement(Vec3.ZERO); return true; }
        if (hero.getPersistentData().getInt(DesktopPresence.STATE) == DesktopPresence.PREPARING) {
            if (hero.hurtTime > 0 || hero.isOnFire()) {
                recoverOwner(hero.getServer(), hero.getOwnerUUID());
                return false;
            }
            hero.setDeltaMovement(Vec3.ZERO); hero.getNavigation().stop(); return true;
        }
        return false;
    }

    private static void reset(HeroEntity hero, DesktopDepartureStore.Departure departure) {
        CompoundTag snapshot = departure.snapshot();
        hero.getPersistentData().remove(DesktopPresence.STATE);
        hero.getEntityData().set(HeroEntity.DESKTOP_PHASE, 0);
        hero.setNoAi(snapshot.getBoolean("NoAI")); hero.setFloating(snapshot.getBoolean("NoGravity")); hero.setNoGravity(snapshot.getBoolean("NoGravity"));
        hero.setInvulnerable(snapshot.getBoolean("Invulnerable")); hero.noPhysics = false;
        hero.setDeltaMovement(Vec3.ZERO); hero.setFallDistance(0);
        hero.getHeroBrain().load(snapshot.getCompound("DesktopBrainBackup"));
        hero.markTeleportFollowHold();
    }

    private static HeroEntity find(MinecraftServer server, UUID uuid) {
        ServerLevel waiting = server.getLevel(DesktopPresence.DIMENSION);
        if (waiting != null) waiting.getChunk(0, 0);
        for (ServerLevel level : server.getAllLevels()) { HeroEntity hero = hero(level, uuid); if (hero != null) return hero; }
        return null;
    }
    private static HeroEntity hero(ServerLevel level, UUID uuid) { return level.getEntity(uuid) instanceof HeroEntity hero && !hero.isRemoved() ? hero : null; }
    private static ServerLevel dimension(MinecraftServer server, String id) { var name = ResourceLocation.tryParse(id); return name == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, name)); }
    private static Map<UUID, Lease> leases(MinecraftServer server) { return LEASES.computeIfAbsent(server, ignored -> new HashMap<>()); }
    private static void reply(ServerPlayer player, DesktopDepartureStore.Departure departure, int state, String reason) {
        DesktopTravelChannel.INSTANCE.sendToPlayer(player, new DesktopTravelChannel.Status(state, departure.token(), departure.hero(), reason));
    }
}
