package com.whitecloud233.modid.herobrine_companion.desktop;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public final class DesktopPresence {
    public static final String STATE = "hc_desktop_presence";
    public static final String STAGED = "hc_desktop_transfer_staged";
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
            new ResourceLocation("herobrine_companion", "desktop_waiting_room"));
    public static final int PREPARING = 1;
    public static final int PARKED = 2;
    public static final int ANIMATION_TICKS = 70;
    public static final int PREPARE_TIMEOUT = 240;
    public static final int LEASE_TICKS = 600;

    public static boolean locked(com.whitecloud233.modid.herobrine_companion.entity.HeroEntity hero) {
        return hero != null && (hero.getEntityData().get(com.whitecloud233.modid.herobrine_companion.entity.HeroEntity.DESKTOP_PHASE) != 0
                || hero.getPersistentData().getInt(STATE) != 0 || hero.level().dimension() == DIMENSION);
    }

    private DesktopPresence() { }
}
