package com.whitecloud233.modid.herobrine_companion.client.gui.fakecrash;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.IOException;

/**
 * Registers core GLSL shaders used by {@code FakeCrashScreen}.
 * Shaders fail safely to {@code null} so software fallback rendering continues working.
 */
@Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class FakeCrashShaders {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static ShaderInstance backdropShader;
    private static ShaderInstance shardShader;

    private FakeCrashShaders() {
    }

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) {
        backdropShader = null;
        shardShader = null;
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), id("fake_crash_backdrop"), DefaultVertexFormat.POSITION_TEX),
                    shader -> backdropShader = shader
            );
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), id("fake_crash_shard"), DefaultVertexFormat.POSITION_COLOR_TEX),
                    shader -> shardShader = shader
            );
        } catch (IOException ex) {
            backdropShader = null;
            shardShader = null;
            LOGGER.error("Failed to register FakeCrashScreen GLSL shaders; falling back to software shatter rendering", ex);
        }
    }

    private static ResourceLocation id(String name) {
        return new ResourceLocation(HerobrineCompanion.MODID, name);
    }

    public static boolean isAvailable() {
        return backdropShader != null && shardShader != null;
    }

    @Nullable
    public static ShaderInstance backdrop() {
        return backdropShader;
    }

    @Nullable
    public static ShaderInstance shard() {
        return shardShader;
    }
}
