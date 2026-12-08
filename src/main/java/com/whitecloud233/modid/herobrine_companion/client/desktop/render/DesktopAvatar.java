package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.whitecloud233.modid.herobrine_companion.api.compat.HeroAWClientCompat;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.render.HeroRenderer;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

public final class DesktopAvatar implements AutoCloseable {
    private final HeroEntity entity;
    private final ResourceLocation skin;
    private final ResourceLocation eyes;
    private int lastAppearanceTick = -1;

    private DesktopAvatar(HeroEntity entity, ResourceLocation skin, ResourceLocation eyes) {
        this.entity = entity;
        this.skin = skin;
        this.eyes = eyes;
    }

    public static DesktopAvatar capture(HeroEntity source) {
        if (!source.level().isClientSide) throw new IllegalArgumentException("Desktop appearance requires a client entity");
        HeroEntity preview = (HeroEntity) source.getType().create(source.level());
        if (preview == null) throw new IllegalStateException("Cannot create desktop appearance preview");
        try {
            // The unregistered preview keeps serialized cosmetic capabilities alive after the world entity leaves.
            preview.load(source.saveWithoutId(new CompoundTag()).copy());
            preview.setNoAi(true);
            preview.setSilent(true);
            preview.setDeltaMovement(0, 0, 0);
            return new DesktopAvatar(preview, HeroRenderer.resolveSkinTexture(source), HeroRenderer.getEyesTexture(source));
        } catch (RuntimeException | LinkageError error) {
            preview.invalidateCaps();
            throw error;
        }
    }

    public HeroEntity entity() { return entity; }
    public ResourceLocation skin() { return skin; }
    public ResourceLocation eyes() { return eyes; }

    void prepare(DesktopPose pose) {
        entity.tickCount = (int) (pose.seconds() * 20);
        entity.yBodyRot = entity.yBodyRotO = -pose.facing();
        entity.setYRot(entity.yBodyRot);
        entity.yRotO = entity.getYRot();
        entity.yHeadRot = entity.yHeadRotO = entity.yBodyRot + pose.lookYaw();
        entity.setXRot(pose.lookPitch());
        entity.xRotO = entity.getXRot();
        entity.xo = entity.xOld = entity.getX();
        entity.yo = entity.yOld = entity.getY();
        entity.zo = entity.zOld = entity.getZ();
        if (lastAppearanceTick != entity.tickCount) {
            HeroAWClientCompat.tickPreview(entity);
            lastAppearanceTick = entity.tickCount;
        }
    }

    @Override public void close() { entity.invalidateCaps(); }
}
