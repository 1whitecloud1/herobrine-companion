package com.whitecloud233.modid.herobrine_companion.desktop;

import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.init.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class DesktopEntityTransfer {
    private DesktopEntityTransfer() { }

    public static HeroEntity move(HeroEntity source, ServerLevel destination, CompoundTag snapshot, Vec3 position, boolean parked) {
        HeroEntity target = ModEntities.HERO.get().create(destination);
        if (target == null) return null;
        target.load(snapshot.copy());
        target.setUUID(source.getUUID());
        target.getPersistentData().putInt(DesktopPresence.STATE, parked ? DesktopPresence.PARKED : 0);
        target.getNavigation().stop(); target.setTarget(null); target.setDeltaMovement(Vec3.ZERO);
        target.setFallDistance(0); target.moveTo(position.x, position.y, position.z, source.getYRot(), source.getXRot());
        if (parked) { target.setNoAi(true); target.setNoGravity(true); target.setInvulnerable(true); target.noPhysics = true; }
        target.addTag(DesktopPresence.STAGED);
        if (destination.addFreshEntity(target) && !target.isRemoved()) {
            source.remove(Entity.RemovalReason.CHANGED_DIMENSION);
            target.removeTag(DesktopPresence.STAGED);
            return target;
        }
        target.discard();
        return null;
    }

    public static HeroEntity recreate(ServerLevel destination, DesktopDepartureStore.Departure departure, Vec3 position) {
        HeroEntity restored = ModEntities.HERO.get().create(destination);
        if (restored == null) return null;
        restored.load(departure.snapshot()); restored.setUUID(departure.hero());
        restored.getPersistentData().remove(DesktopPresence.STATE);
        restored.moveTo(position.x, position.y, position.z, departure.yaw(), departure.pitch());
        restored.setDeltaMovement(Vec3.ZERO); restored.setFallDistance(0);
        restored.addTag(DesktopPresence.STAGED);
        if (!destination.addFreshEntity(restored)) { restored.discard(); return null; }
        restored.removeTag(DesktopPresence.STAGED);
        return restored;
    }
}
