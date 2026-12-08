package com.whitecloud233.desktoptest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPetController;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPetEvents;
import com.whitecloud233.herobrine_companion.client.desktop.render.HeroScreenAnchors;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

final class DesktopProjectionSmoke {
    private static int checks;

    private DesktopProjectionSmoke() { }

    static void verify(Minecraft mc, HeroEntity hero) {
        try {
            check(!DesktopPetController.get().active(), "Projection is safe before the desktop pet is opened");
            Camera camera = camera(hero);
            for (float value : new float[]{Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
                reject(mc, hero, new PoseStack(), projection(), value, camera, "Invalid partial tick " + value);
                reject(mc, hero, new PoseStack(), projection().m00(value), 0, camera, "Invalid projection matrix " + value);
                PoseStack view = new PoseStack();
                view.last().pose().m11(value);
                reject(mc, hero, view, projection(), 0, camera, "Invalid view matrix " + value);
                reject(mc, hero, new PoseStack(), projection(), 0,
                        new TestCamera(value, camera.getPosition().y, camera.getPosition().z), "Invalid camera x " + value);
                reject(mc, hero, new PoseStack(), projection(), 0,
                        new TestCamera(camera.getPosition().x, value, camera.getPosition().z), "Invalid camera y " + value);
                reject(mc, hero, new PoseStack(), projection(), 0,
                        new TestCamera(camera.getPosition().x, camera.getPosition().y, value), "Invalid camera z " + value);
            }
            for (float w : new float[]{0, -1, Float.MIN_VALUE, 1.0E-6F}) {
                reject(mc, hero, new PoseStack(), projection().m33(w), 0, camera, "Degenerate perspective divisor " + w);
            }
            reject(mc, hero, new PoseStack(), projection().m30(4), 0, camera, "Hero moved offscreen");
            reject(mc, hero, new PoseStack(), projection().m11(0), 0, camera, "Projected body has no height");
            PoseStack overflowing = new PoseStack();
            overflowing.last().pose().m30(Float.MAX_VALUE);
            reject(mc, hero, overflowing, new Matrix4f().scaling(4), 0, camera, "Finite matrices overflow during multiplication");
            seed(mc, hero);
            DesktopPetEvents.worldFrame(new RenderLevelStageEvent(RenderLevelStageEvent.Stage.AFTER_SKY,
                    mc.levelRenderer, new PoseStack(), new Matrix4f(), projection().m00(Float.NaN), 0, delta(Float.NaN), camera, null));
            check(HeroScreenAnchors.find(hero.getUUID()) != null, "Unrelated render stages do not replace entity anchors");
            System.out.println("DesktopProjectionSmoke: " + checks + " checks passed");
        } finally {
            HeroScreenAnchors.clear();
        }
    }

    private static void reject(Minecraft mc, HeroEntity hero, PoseStack view, Matrix4f projection,
                               float partial, Camera camera, String message) {
        seed(mc, hero);
        capture(mc, view, projection, partial, camera);
        check(HeroScreenAnchors.find(hero.getUUID()) == null, message + " must invalidate the previous anchor without throwing");
        seed(mc, hero);
    }

    private static void seed(Minecraft mc, HeroEntity hero) {
        capture(mc, new PoseStack(), projection(), 0, camera(hero));
        check(HeroScreenAnchors.find(hero.getUUID()) != null, "Valid render frame immediately restores an anchor");
    }

    private static Matrix4f projection() { return new Matrix4f().scaling(.25F); }

    private static Camera camera(HeroEntity hero) {
        return new TestCamera(hero.xOld, hero.yOld + hero.getBbHeight() * .5, hero.zOld);
    }

    private static void capture(Minecraft mc, PoseStack view, Matrix4f projection, float partial, Camera camera) {
        DesktopPetEvents.worldFrame(new RenderLevelStageEvent(RenderLevelStageEvent.Stage.AFTER_ENTITIES,
                mc.levelRenderer, view, view.last().pose(), projection, 0, delta(partial), camera, null));
    }

    private static net.minecraft.client.DeltaTracker delta(float partial) {
        return new net.minecraft.client.DeltaTracker() {
            @Override public float getGameTimeDeltaTicks() { return partial; }
            @Override public float getGameTimeDeltaPartialTick(boolean runsNormally) { return partial; }
            @Override public float getRealtimeDeltaTicks() { return partial; }
        };
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        checks++;
    }

    private static final class TestCamera extends Camera {
        private TestCamera(double x, double y, double z) { setPosition(x, y, z); }
    }
}
