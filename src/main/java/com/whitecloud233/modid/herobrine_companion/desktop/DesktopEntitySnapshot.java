package com.whitecloud233.modid.herobrine_companion.desktop;

import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import net.minecraft.nbt.CompoundTag;

final class DesktopEntitySnapshot {
    static final String BRAIN = "DesktopBrainBackup";

    private DesktopEntitySnapshot() { }

    static CompoundTag capture(HeroEntity hero) {
        CompoundTag snapshot = hero.saveWithoutId(new CompoundTag());
        CompoundTag brain = new CompoundTag();
        hero.getHeroBrain().save(brain);
        snapshot.put(BRAIN, brain);
        return snapshot;
    }

    static DesktopDepartureStore.Departure refresh(HeroEntity hero, DesktopDepartureStore.Departure departure) {
        CompoundTag snapshot = capture(hero);
        CompoundTag original = departure.snapshot();
        snapshot.putBoolean("NoAI", original.getBoolean("NoAI"));
        snapshot.putBoolean("NoGravity", original.getBoolean("NoGravity"));
        snapshot.putBoolean("Invulnerable", original.getBoolean("Invulnerable"));
        snapshot.getCompound("ForgeData").remove(DesktopPresence.STATE);
        return new DesktopDepartureStore.Departure(departure.owner(), departure.hero(), departure.token(), snapshot,
                departure.dimension(), departure.x(), departure.y(), departure.z(), departure.yaw(), departure.pitch(), departure.phase());
    }
}
