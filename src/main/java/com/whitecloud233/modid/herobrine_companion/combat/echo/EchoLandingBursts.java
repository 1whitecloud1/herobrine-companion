package com.whitecloud233.modid.herobrine_companion.combat.echo;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One delayed spherical area hit per arrow impact; never reapplies the arrow's enchantments. */
public final class EchoLandingBursts {
    private record Burst(double due, EchoShot shot, Vec3 point, boolean block) { }
    private final List<Burst> pending = new ArrayList<>();
    public void record(EchoShot shot, Vec3 point, boolean block, double now) {
        pending.add(new Burst(now + EchoBowRules.ECHO_DELAY, shot, point, block));
    }
    public void tick(MinecraftServer server, double now) {
        pending.removeIf(b -> {
            if (now < b.due) return false;
            ServerPlayer owner = server.getPlayerList().getPlayer(b.shot.owner());
            var level = server.getLevel(b.shot.dimension());
            if (owner == null || !owner.isAlive() || level == null || owner.level() != level) return true;
            sound(level, owner, b.shot, b.point, b.block);
            return true;
        });
    }

    static void sound(ServerLevel level, ServerPlayer owner, EchoShot shot, Vec3 point, boolean block) {
        Vec3 centre = point.add(0, EchoBowRules.LIFT, 0);
        float damage = (float) EchoBowRules.burstDamage(shot.damage(), block);
        EchoBowServer.effect(level, centre, new Vec3(0, 1, 0), 0, 2, EchoBowRules.RADIUS);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(EchoBowRules.RADIUS),
                e -> e != owner && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && e.isAlive() && !e.isSpectator())) {
            if (target instanceof Player player && !owner.canHarmPlayer(player)) continue;
            if (EchoBowRules.reaches(target.getX() - centre.x, target.getZ() - centre.z,
                    centre.y, target.getY(), target.getBbHeight())) {
                // Forge's normal LivingAttack/Hurt/Damage events and armor still apply.
                target.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(DamageTypes.ARROW), owner, owner), damage);
            }
        }
    }
    public void forget(UUID owner) { pending.removeIf(b -> b.shot.owner().equals(owner)); }
}
