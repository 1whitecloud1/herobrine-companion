package com.whitecloud233.modid.herobrine_companion.api.compat;

import net.minecraft.world.entity.Entity;

public final class HeroAWClientCompat {
    private static final String TARGET = "ArmourerWorkshop.HeroAWClientCompat";

    private HeroAWClientCompat() { }

    public static void tickPreview(Entity entity) {
        OptionalCompat.call(TARGET, "tickPreview", new Class<?>[]{Entity.class}, entity);
    }
}
