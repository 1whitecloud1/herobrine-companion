package com.whitecloud233.herobrine_companion.client.desktop.render;

import com.whitecloud233.herobrine_companion.client.desktop.DesktopScreenAnchor;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class HeroScreenAnchors {
    private record Captured(DesktopScreenAnchor anchor, long time) { }
    private static final Map<UUID, Captured> ANCHORS = new HashMap<>();

    private HeroScreenAnchors() { }

    public static void capture(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        ANCHORS.clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        var view = event.getModelViewMatrix();
        var projection = event.getProjectionMatrix();
        if (!Float.isFinite(partial) || !Double.isFinite(camera.x) || !Double.isFinite(camera.y)
                || !Double.isFinite(camera.z) || !view.isFinite() || !projection.isFinite()) return;
        long now = System.nanoTime();
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof HeroEntity hero) || !hero.isAlive() || !mc.player.getUUID().equals(hero.getOwnerUUID())) continue;
            if (!Double.isFinite(hero.distanceToSqr(mc.player))) continue;
            double x = hero.xOld + (hero.getX() - hero.xOld) * partial - camera.x;
            double y = hero.yOld + (hero.getY() - hero.yOld) * partial - camera.y;
            double z = hero.zOld + (hero.getZ() - hero.zOld) * partial - camera.z;
            DesktopScreenAnchor anchor = DesktopScreenProjection.project(x, y, z, hero.getBbHeight(), view, projection);
            if (anchor != null) ANCHORS.put(hero.getUUID(), new Captured(anchor, now));
        }
    }

    public static DesktopScreenAnchor find(UUID hero) {
        Captured captured = ANCHORS.get(hero);
        return captured != null && System.nanoTime() - captured.time() < 5_000_000_000L ? captured.anchor() : null;
    }

    public static void clear() { ANCHORS.clear(); }
}
