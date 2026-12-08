package com.whitecloud233.desktoptest;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.client.desktop.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopRenderPass;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.nio.file.Files;
import java.nio.file.Path;

@Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT)
public final class DesktopClientSmoke {
    private static boolean done;
    private static boolean worldStarted;
    private static int ticks;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (++ticks > 6000) throw new AssertionError("Client load timeout");
            if (Boolean.getBoolean("desktop.pet.smoke.fullscreen")) {
                if (!worldStarted) {
                    if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
                    worldStarted = true;
                    DesktopFullscreenSmoke.start(mc);
                } else if (DesktopFullscreenSmoke.tick(mc)) { done = true; report("passed"); mc.stop(); }
                return;
            }
            if (worldStarted) {
                if (DesktopWorldSmoke.tick(mc)) { done = true; report("passed"); mc.stop(); }
                return;
            }
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
            if (Boolean.getBoolean("desktop.pet.smoke.uiOnly")) {
                CompanionUiSmoke.render();
                done = true;
                report("passed");
                mc.stop();
                return;
            }
            render();
            CompanionUiSmoke.render();
            worldStarted = true;
            DesktopWorldSmoke.start(mc);
        } catch (Throwable error) {
            done = true;
            if (Boolean.getBoolean("desktop.pet.smoke.fullscreen")) DesktopFullscreenSmoke.close(mc);
            else DesktopWorldSmoke.close();
            error.printStackTrace();
            report("FAILED: " + error);
            mc.stop();
        }
    }

    private static void render() throws Exception {
        Path output = Path.of(System.getProperty("desktop.pet.smoke.output"));
        Files.createDirectories(output);
        try (DesktopRenderPass pass = new DesktopRenderPass(); LatestFrameMailbox frames = new LatestFrameMailbox(384)) {
            ResourceLocation skin = new ResourceLocation(HerobrineCompanion.MODID, "textures/entity/herobrine.png");
            ResourceLocation eyes = new ResourceLocation(HerobrineCompanion.MODID, "textures/entity/hero_eyes.png");
            for (int index = 0; index < 3; index++) {
                while (GL11.glGetError() != GL11.GL_NO_ERROR) { }
                int beforeDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
                int beforeRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
                int[] beforeViewport = new int[4]; GL11.glGetIntegerv(GL11.GL_VIEWPORT, beforeViewport);
                org.joml.Matrix4f projection = new org.joml.Matrix4f(RenderSystem.getProjectionMatrix());
                DesktopPose pose = new DesktopPose(index, index * 0.33F, index > 0, index * 40, 0, 0, false);
                if (!pass.render(pose, skin, eyes, frames)) throw new AssertionError("Desktop shader/render path unavailable");
                if (GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != beforeDraw
                        || GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) != beforeRead)
                    throw new AssertionError("Desktop pass did not restore framebuffers");
                int[] after = new int[4]; GL11.glGetIntegerv(GL11.GL_VIEWPORT, after);
                if (!java.util.Arrays.equals(beforeViewport, after) || !projection.equals(RenderSystem.getProjectionMatrix()))
                    throw new AssertionError("Desktop pass did not restore viewport/projection");
                int error = GL11.glGetError();
                if (error != GL11.GL_NO_ERROR) throw new AssertionError("Desktop GL error: " + error);
                var frame = frames.takeLatest();
                if (frame == null) throw new AssertionError("No published frame");
                try (NativeImage image = new NativeImage(384, 384, false)) {
                    int visible = 0;
                    for (int y = 0; y < 384; y++) for (int x = 0; x < 384; x++) {
                        int argb = frame.pixels()[y * 384 + x];
                        if ((argb >>> 24) != 0) visible++;
                        int abgr = (argb & 0xFF00FF00) | (argb >>> 16 & 255) | (argb & 255) << 16;
                        image.setPixelRGBA(x, y, abgr);
                    }
                    if (visible < 1000 || visible > 384 * 384 * 0.6) throw new AssertionError("Invalid model/transparent coverage: " + visible);
                    if (frame.pixels()[0] != 0) throw new AssertionError("Canvas background is not transparent");
                    image.writeToFile(output.resolve("hero-" + index + ".png"));
                } finally { frames.release(frame); }
            }
        }
    }

    private static void report(String value) {
        try {
            Path out = Path.of(System.getProperty("desktop.pet.smoke.output"));
            Files.createDirectories(out);
            Files.writeString(out.resolve("client-smoke.txt"), value);
        } catch (Exception error) { error.printStackTrace(); }
    }
}
