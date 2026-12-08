package com.whitecloud233.desktoptest;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopAvatar;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopRenderPass;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import moe.plushie.armourers_workshop.core.capability.SkinWardrobe;
import moe.plushie.armourers_workshop.core.client.bake.SkinBakery;
import moe.plushie.armourers_workshop.core.data.DataDomain;
import moe.plushie.armourers_workshop.core.data.ticket.Ticket;
import moe.plushie.armourers_workshop.core.math.OpenRectangle3f;
import moe.plushie.armourers_workshop.core.menu.SkinSlotType;
import moe.plushie.armourers_workshop.core.skin.Skin;
import moe.plushie.armourers_workshop.core.skin.SkinDescriptor;
import moe.plushie.armourers_workshop.core.skin.SkinLoader;
import moe.plushie.armourers_workshop.core.skin.SkinTypes;
import moe.plushie.armourers_workshop.core.skin.geometry.SkinGeometryTypes;
import moe.plushie.armourers_workshop.core.skin.geometry.collection.SkinGeometrySetV1;
import moe.plushie.armourers_workshop.core.skin.part.SkinPart;
import moe.plushie.armourers_workshop.core.skin.part.SkinPartTypes;
import moe.plushie.armourers_workshop.core.skin.texture.SkinPaintColor;
import moe.plushie.armourers_workshop.core.skin.texture.SkinPaintTypes;
import moe.plushie.armourers_workshop.core.utils.OpenDirection;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.List;

final class DesktopWardrobeSmoke {
    private static String skinId;
    private static DesktopAvatar dressed;
    private static DesktopRenderPass pass;
    private static LatestFrameMailbox frames;
    private static int[] bare;
    private static int ticks;

    private DesktopWardrobeSmoke() { }

    static boolean tick(HeroEntity source) throws Exception {
        if (dressed == null) start(source);
        ticks++;
        if (ticks > 300) throw new AssertionError("Offline wardrobe mesh did not become visible");
        pass.render(new DesktopPose(ticks / 20.0, 0, false, 0, 0, 0, false), dressed, frames);
        var frame = frames.takeLatest();
        if (frame != null) frames.release(frame);
        if (SkinBakery.getInstance().getSkin(skinId) == null) return false;
        int[] pixels = DesktopAppearanceSmoke.render(pass, dressed, frames, "appearance-workshop.png");
        if (Arrays.equals(bare, pixels)) return false;
        close();
        return true;
    }

    private static void start(HeroEntity source) throws Exception {
        SkinGeometrySetV1 cubes = new SkinGeometrySetV1(144);
        var color = SkinPaintColor.of(255, 120, 20, SkinPaintTypes.NORMAL);
        int index = 0;
        for (int x = -6; x < 6; x++) for (int z = -6; z < 6; z++) {
            var cube = cubes.get(index++);
            cube.setType(SkinGeometryTypes.BLOCK_SOLID);
            cube.setBoundingBox(new OpenRectangle3f(x, -9, z, 1, 1, 1));
            for (var face : OpenDirection.values()) cube.setPaintColor(face, color);
        }
        Skin skin = new Skin.Builder(SkinTypes.ARMOR_HEAD)
                .parts(List.of(new SkinPart.Builder(SkinPartTypes.BIPPED_HEAD).geometries(cubes).build())).build();
        skinId = DataDomain.LOCAL.normalize("desktop_appearance_fixture");
        SkinLoader.getInstance().addSkin(skinId, skin);
        SkinBakery.getInstance().loadSkin(new Ticket<String>() {
            @Override public String get() { return skinId; }
            @Override public float priority() { return 100; }
            @Override public boolean invalid() { return false; }
        });
        var wardrobe = SkinWardrobe.of(source);
        if (wardrobe == null) throw new AssertionError("Hero workshop wardrobe is missing");
        ItemStack previous = wardrobe.getItem(SkinSlotType.HEAD, 0).copy();
        pass = new DesktopRenderPass();
        frames = new LatestFrameMailbox(384);
        try {
            wardrobe.setItem(SkinSlotType.HEAD, 0, ItemStack.EMPTY);
            try (DesktopAvatar avatar = DesktopAvatar.capture(source)) {
                bare = DesktopAppearanceSmoke.render(pass, avatar, frames, "workshop-bare.png");
            }
            wardrobe.setItem(SkinSlotType.HEAD, 0, new SkinDescriptor(skinId, SkinTypes.ARMOR_HEAD).asItemStack());
            dressed = DesktopAvatar.capture(source);
            var copied = SkinWardrobe.of(dressed.entity());
            if (copied == null || !SkinDescriptor.of(copied.getItem(SkinSlotType.HEAD, 0)).identifier().equals(skinId))
                throw new AssertionError("Workshop capability must survive desktop appearance capture");
        } finally { wardrobe.setItem(SkinSlotType.HEAD, 0, previous); }
    }

    static void close() {
        if (dressed != null) dressed.close(); dressed = null;
        if (pass != null) pass.close(); pass = null;
        if (frames != null) frames.close(); frames = null;
        if (skinId != null) SkinLoader.getInstance().removeSkin(skinId);
        skinId = null;
    }
}
