package com.whitecloud233.desktoptest;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopAvatar;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopAvatarRenderContext;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopRenderPass;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;
import com.whitecloud233.modid.herobrine_companion.client.render.HeroClientSkinCache;
import com.whitecloud233.modid.herobrine_companion.client.render.HeroRenderer;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

final class DesktopAppearanceSmoke {
    private static HeroEntity expected;
    private static int renderedLayers;
    private static boolean installed;

    private DesktopAppearanceSmoke() { }

    static void verify(Minecraft mc, HeroEntity source) throws Exception {
        HeroRenderer renderer = (HeroRenderer) mc.getEntityRenderDispatcher().getRenderer(source);
        if (!installed) {
            renderer.addHeroRenderLayer(new RenderLayer<HeroEntity, PlayerModel<HeroEntity>>(renderer) {
                @Override public void render(PoseStack poses, MultiBufferSource buffers, int light, HeroEntity entity,
                                             float swing, float amount, float partial, float age, float yaw, float pitch) {
                    if (entity == expected) renderedLayers++;
                }
            });
            installed = true;
        }
        ItemStack helmet = source.getItemBySlot(EquipmentSlot.HEAD).copy();
        int variant = source.getSkinVariant();
        byte[] custom = HeroClientSkinCache.get(source.getUUID());
        try (DesktopRenderPass pass = new DesktopRenderPass(); LatestFrameMailbox frames = new LatestFrameMailbox(384)) {
            source.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            int[] bare;
            try (DesktopAvatar avatar = DesktopAvatar.capture(source)) {
                require(avatar.entity() != source && avatar.entity().getUUID().equals(source.getUUID()), "Preview must be detached but preserve visual identity");
                require(mc.level.getEntity(avatar.entity().getId()) == null, "Preview must not enter the client world");
                require(ItemStack.isSameItemSameTags(avatar.entity().getMainHandItem(), source.getMainHandItem()), "Hand equipment is inherited");
                expected = avatar.entity();
                bare = render(pass, avatar, frames, "appearance-bare.png");
            }
            source.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            try (DesktopAvatar avatar = DesktopAvatar.capture(source)) {
                source.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                require(avatar.entity().getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET), "Snapshot inventory is independent of source mutations");
                expected = avatar.entity();
                float headX = renderer.getModel().head.xRot;
                boolean visible = renderer.getModel().head.visible;
                int[] armored = render(pass, avatar, frames, "appearance-armored.png");
                require(!Arrays.equals(bare, armored), "Inherited armor must change rendered pixels");
                require(renderer.getModel().head.xRot == headX && renderer.getModel().head.visible == visible
                        && !DesktopAvatarRenderContext.isRendering(avatar.entity()), "Shared model and preview context must be restored");
                for (int size : new int[]{192, 512, 256}) {
                    frames.resize(size);
                    render(pass, avatar, frames, "appearance-" + size + ".png");
                }
                require(renderedLayers >= 5, "All desktop frames must run registered cosmetic layers");
            }
            try (NativeImage image = new NativeImage(64, 64, true)) {
                for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) image.setPixelRGBA(x, y, 0xFFEE33DD);
                HeroClientSkinCache.put(source.getUUID(), image.asByteArray());
            }
            source.getEntityData().set(HeroEntity.SKIN_VARIANT, HeroEntity.SKIN_CUSTOM);
            frames.resize(384);
            try (DesktopAvatar avatar = DesktopAvatar.capture(source)) {
                expected = avatar.entity();
                require(avatar.skin().equals(HeroRenderer.resolveSkinTexture(source)) && avatar.eyes() == null,
                        "Custom skin and its matching no-eyes overlay must be inherited");
                require(!Arrays.equals(bare, render(pass, avatar, frames, "appearance-custom.png")), "Custom skin must affect desktop pixels");
            }
        } finally {
            expected = null;
            source.setItemSlot(EquipmentSlot.HEAD, helmet);
            source.getEntityData().set(HeroEntity.SKIN_VARIANT, variant);
            HeroClientSkinCache.put(source.getUUID(), custom);
        }
    }

    static int[] render(DesktopRenderPass pass, DesktopAvatar avatar, LatestFrameMailbox frames, String name) throws Exception {
        return render(pass, avatar, frames, DesktopPose.IDLE, name);
    }

    static int[] render(DesktopRenderPass pass, DesktopAvatar avatar, LatestFrameMailbox frames, DesktopPose pose, String name) throws Exception {
        while (GL11.glGetError() != GL11.GL_NO_ERROR) { }
        int framebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        var lights = com.whitecloud233.modid.herobrine_companion.mixin.client.DesktopLightingAccessor.desktop$getLightDirections().clone();
        float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
        require(pass.render(pose, avatar, frames), "Appearance frame was not rendered");
        require(GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) == framebuffer
                        && RenderSystem.getShaderFogStart() == fogStart && RenderSystem.getShaderFogEnd() == fogEnd,
                "Appearance rendering must restore framebuffer and fog");
        require(Arrays.equals(lights, com.whitecloud233.modid.herobrine_companion.mixin.client.DesktopLightingAccessor.desktop$getLightDirections()),
                "Appearance lighting must not leak into the game renderer");
        require(GL11.glGetError() == GL11.GL_NO_ERROR, "Appearance rendering produced an OpenGL error");
        var frame = frames.takeLatest();
        require(frame != null && frame.size() == frames.size(), "Appearance frame dimensions mismatch");
        try (NativeImage image = new NativeImage(frame.size(), frame.size(), false)) {
            int visible = 0;
            for (int y = 0; y < frame.size(); y++) for (int x = 0; x < frame.size(); x++) {
                int argb = frame.pixels()[y * frame.size() + x];
                if ((argb >>> 24) > 0) visible++;
                image.setPixelRGBA(x, y, (argb & 0xFF00FF00) | (argb >>> 16 & 255) | (argb & 255) << 16);
            }
            require(visible > frame.size() * frame.size() / 50 && visible < frame.size() * frame.size() * .7,
                    "Unexpected appearance coverage: " + visible);
            require(frame.pixels()[0] == 0, "Appearance background must remain transparent");
            Path output = Path.of(System.getProperty("desktop.pet.smoke.output"));
            Files.createDirectories(output);
            image.writeToFile(output.resolve(name));
            return frame.pixels().clone();
        } finally { frames.release(frame); }
    }

    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
