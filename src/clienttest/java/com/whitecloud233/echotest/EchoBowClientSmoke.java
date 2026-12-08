package com.whitecloud233.echotest;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.client.echo.EchoBowEffects;
import com.whitecloud233.modid.herobrine_companion.init.ModItems;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import static org.lwjgl.opengl.GL11.*;

/** Actual Minecraft resource loading, client Mixin application and offscreen item rendering. Never distributed. */
@Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT)
public final class EchoBowClientSmoke {
    private static int ticks;
    private static boolean done, resourcesChecked;
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done) return;
        Minecraft mc = Minecraft.getInstance();
        GLFW.glfwHideWindow(mc.getWindow().getWindow());
        try {
            if (++ticks > 6000) throw new AssertionError("Client loading timed out at " + mc.screen);
            if (resourcesChecked) {
                if (EchoBowEpicFightSmoke.tick(mc)) { done = true; report("passed"); mc.stop(); }
                return;
            }
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
            for (String name : new String[]{"net.minecraft.client.model.AgeableListModel", "net.minecraft.client.renderer.entity.LivingEntityRenderer", "net.minecraft.client.renderer.entity.layers.ItemInHandLayer"}) Class.forName(name);
            for (String name : new String[]{"trailShader", "waveShader"}) {
                var field = EchoBowEffects.class.getDeclaredField(name); field.setAccessible(true);
                if (field.get(null) == null) throw new AssertionError("Shader registration failed: " + name);
            }
            ItemStack bow = new ItemStack(ModItems.ECHO_BOW.get());
            if (!mc.getItemRenderer().getModel(bow, null, null, 0).isCustomRenderer()) throw new AssertionError("Custom bow model not loaded");
            render(mc, bow);
            if (Boolean.getBoolean("echo.bow.smoke.epicfight")) {
                resourcesChecked = true; EchoBowEpicFightSmoke.start(mc);
            } else { done = true; report("passed"); mc.stop(); }
        } catch (Throwable error) {
            done = true; error.printStackTrace(); report("FAILED: " + error); mc.stop();
        }
    }
    private static void render(Minecraft mc, ItemStack bow) throws Exception {
        int size = 256;
        TextureTarget target = new TextureTarget(size, size, true, Minecraft.ON_OSX);
        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        try {
            target.setClearColor(0, 0, 0, 0); target.clear(Minecraft.ON_OSX); target.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(-2, 2, -2, 2, -100, 100), VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.setShaderLights(new Vector3f(.2f, 1, .5f).normalize(), new Vector3f(-.2f, 1, -.5f).normalize());
            var buffers = mc.renderBuffers().bufferSource();
            for (int i = 0; i < 2; i++) {
                PoseStack pose = new PoseStack(); pose.translate(i == 0 ? -1 : 1, 0, 0);
                mc.getItemRenderer().renderStatic(bow, i == 0 ? ItemDisplayContext.GUI : ItemDisplayContext.FIXED,
                        15728880, OverlayTexture.NO_OVERLAY, pose, buffers, null, 0);
                buffers.endBatch();
            }
            var pixels = BufferUtils.createByteBuffer(size * size * 4); glReadPixels(0, 0, size, size, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            int left = 0, right = 0;
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                int i = (y * size + x) * 4, alpha = pixels.get(i + 3) & 255;
                image.setRGB(x, size - y - 1, alpha << 24 | (pixels.get(i) & 255) << 16 | (pixels.get(i + 1) & 255) << 8 | pixels.get(i + 2) & 255);
                if (alpha > 0) { if (x < size / 2) left++; else right++; }
            }
            Path out = Path.of(System.getProperty("echo.bow.smoke.output")); Files.createDirectories(out);
            ImageIO.write(image, "png", out.resolve("client-items.png").toFile());
            if (left < 40 || right < 40) throw new AssertionError("Item render is empty: icon=" + left + ", mesh=" + right);
        } finally {
            RenderSystem.setProjectionMatrix(projection, sorting);
            mc.getMainRenderTarget().bindWrite(true); target.destroyBuffers();
        }
    }
    private static void report(String status) {
        try {
            Path out = Path.of(System.getProperty("echo.bow.smoke.output")); Files.createDirectories(out);
            Files.writeString(out.resolve("client-smoke.txt"), status);
        } catch (Exception failure) { failure.printStackTrace(); }
    }
}
