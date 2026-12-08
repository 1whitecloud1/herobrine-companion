package com.whitecloud233.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

public final class DesktopShaders {
    private static ShaderInstance avatar;
    private static ShaderInstance composite;
    private static ShaderInstance eyeTrail;
    private static ShaderInstance vfx;
    private static long generation;

    private DesktopShaders() { }

    public static void register(RegisterShadersEvent event) throws IOException {
        avatar = null;
        composite = null;
        eyeTrail = null;
        vfx = null;
        generation++;
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, "desktop_hero"), DefaultVertexFormat.NEW_ENTITY),
                shader -> avatar = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, "desktop_composite"), DefaultVertexFormat.POSITION_TEX),
                shader -> composite = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, "desktop_eye_trail"), DefaultVertexFormat.POSITION_TEX),
                shader -> eyeTrail = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, "desktop_vfx"), DefaultVertexFormat.POSITION_TEX_COLOR),
                shader -> vfx = shader);
    }

    static ShaderInstance avatar() { return avatar; }
    static ShaderInstance composite() { return composite; }
    static ShaderInstance eyeTrail() { return eyeTrail; }
    static ShaderInstance vfx() { return vfx; }
    static long generation() { return generation; }
}
