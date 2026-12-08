package com.whitecloud233.modid.herobrine_companion.client.gui.heroscreen;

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
 * Core shader registry for the Constructivist HeroScreen.
 * Shaders fail safely to {@code null} so the UI falls back cleanly if unavailable.
 */
@Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HeroScreenShaders {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static ShaderInstance bgShader;
    private static ShaderInstance orbitShader;
    private static ShaderInstance decalShader;
    private static ShaderInstance dollShader;

    private HeroScreenShaders() {
    }

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) {
        bgShader = null;
        orbitShader = null;
        decalShader = null;
        dollShader = null;
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), id("hero_construct_bg"), DefaultVertexFormat.POSITION_TEX),
                    shader -> bgShader = shader
            );
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), id("hero_construct_orbit"), DefaultVertexFormat.POSITION_TEX),
                    shader -> orbitShader = shader
            );
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), id("hero_construct_decal"), DefaultVertexFormat.POSITION_COLOR_TEX),
                    shader -> decalShader = shader
            );
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), id("hero_construct_doll"), DefaultVertexFormat.POSITION_COLOR_TEX),
                    shader -> dollShader = shader
            );
        } catch (IOException ex) {
            LOGGER.error("Failed to register HeroScreen Constructivist shaders; falling back to software GUI passes", ex);
        }
    }

    private static ResourceLocation id(String name) {
        return new ResourceLocation(HerobrineCompanion.MODID, name);
    }

    @Nullable
    public static ShaderInstance bg() {
        return bgShader;
    }

    @Nullable
    public static ShaderInstance orbit() {
        return orbitShader;
    }

    @Nullable
    public static ShaderInstance decal() {
        return decalShader;
    }

    @Nullable
    public static ShaderInstance doll() {
        return dollShader;
    }
}

