package com.whitecloud233.modid.herobrine_companion.compat.ArmourerWorkshop;

import net.minecraft.world.entity.Entity;

import java.lang.reflect.Method;

public final class HeroAWClientCompat {
    private static Method tick;

    private HeroAWClientCompat() { }

    public static void tickPreview(Entity entity) throws ReflectiveOperationException {
        if (tick == null) {
            Class<?> handler = Class.forName("moe.plushie.armourers_workshop.init.client.ClientWardrobeHandler");
            tick = handler.getMethod("tick", Entity.class);
        }
        // Preview entities are not world-ticked; wardrobe meshes still need their normal client refresh.
        tick.invoke(null, entity);
    }
}
