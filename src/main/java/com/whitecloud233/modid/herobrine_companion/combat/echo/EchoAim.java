package com.whitecloud233.modid.herobrine_companion.combat.echo;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Pointer cone selection and gravity compensation for the primary arrow only. */
public final class EchoAim {
    private EchoAim() { }
    public record Aim(Vec3 direction, int targetId) { }

    public static Aim select(ServerPlayer player, Vec3 origin, Vec3 direction) {
        LivingEntity best = null;
        double bestOffset = Double.MAX_VALUE, bestAlong = Double.MAX_VALUE;
        boolean bestHostile = false;
        for (LivingEntity target : player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(origin, origin).inflate(64),
                e -> e != player && !(e instanceof Player) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && e.isAlive() && !e.isSpectator() && e.isPickable())) {
            if (target.distanceToSqr(player) > 64 * 64 || !player.hasLineOfSight(target)) continue;
            Vec3 point = target.position().add(0, target.getBbHeight() * .55, 0);
            Vec3 delta = point.subtract(origin);
            double along = delta.dot(direction);
            if (along <= .001) continue;
            double allowed = EchoBowRules.pointerAllowance(along, Math.hypot(target.getBbWidth(), target.getBbHeight()) * .5);
            double offset = Math.sqrt(Math.max(0, delta.lengthSqr() - along * along)) / allowed;
            if (offset > 1 || player.level().clip(new ClipContext(origin, point, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
            boolean hostile = target instanceof Enemy;
            if (best == null || hostile && !bestHostile || hostile == bestHostile &&
                    (offset < bestOffset || offset == bestOffset && along < bestAlong)) {
                best = target; bestOffset = offset; bestAlong = along; bestHostile = hostile;
            }
        }
        if (best == null) return new Aim(direction, -1);
        Vec3 delta = best.position().add(0, best.getBbHeight() * .55, 0).subtract(origin);
        double ticks = delta.length() / EchoBowRules.SPEED;
        return new Aim(delta.add(0, .5 * EchoBowRules.GRAVITY * ticks * ticks, 0).normalize(), best.getId());
    }
}
