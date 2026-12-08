package com.whitecloud233.modid.herobrine_companion.client.echo;

import com.whitecloud233.modid.herobrine_companion.client.echo.EchoAnimationAssets.Channels;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoArcherClips;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoBowUse;
import com.whitecloud233.modid.herobrine_companion.network.echo.EchoBowNetwork;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;

/** Client playback only; arrow creation, targets and damage stay on the server. */
public final class EchoBowClientState {
    public record Pose(Map<String, Channels> channels, float draw, float facing) { }
    private static final class Playback {
        int clip;
        long serial;
        double start;
        float facing;
        Pose from;
        double transition;
    }
    private static final Map<UUID, Playback> PLAYERS = new HashMap<>();
    private static ClientLevel level;
    private EchoBowClientState() { }
    public static void clear() { PLAYERS.clear(); level = null; }
    public static void tick() {
        var current = Minecraft.getInstance().level;
        if (level != current) { clear(); level = current; }
        if (current != null) PLAYERS.keySet().removeIf(id -> !usable(current.getPlayerByUUID(id)));
    }
    public static boolean usable(Player player) {
        return EchoBowUse.usable(player) && !player.isFallFlying() && !player.isPassenger();
    }
    public static void receive(EchoBowNetwork.Action packet) {
        tick();
        if (level == null || !level.dimension().location().equals(packet.dimension()) || packet.clip() < 0 || packet.clip() > 8) return;
        var player = level.getPlayerByUUID(packet.playerId());
        if (!usable(player) || player.getId() != packet.entityId() || !Float.isFinite(packet.facing())) return;
        Playback state = PLAYERS.computeIfAbsent(packet.playerId(), id -> new Playback());
        if (packet.serial() < state.serial) return;
        if (packet.serial() != state.serial || packet.clip() != state.clip) {
            state.from = pose(player, 0); state.transition = level.getGameTime();
            state.start = level.getGameTime() - Math.max(0, packet.serverTick() - packet.startTick());
            state.clip = packet.clip(); state.serial = packet.serial();
        }
        state.facing = packet.facing();
    }
    public static Pose pose(Player player, float partial) {
        if (!usable(player) || player.level() != Minecraft.getInstance().level) return null;
        double now = player.level().getGameTime() + partial;
        Playback state = PLAYERS.get(player.getUUID());
        int clip = state == null ? 0 : state.clip;
        double age = state == null ? 0 : Math.max(0, (now - state.start) / 20);
        if (clip > 0) {
            var info = EchoArcherClips.get(clip);
            if (age > info.end() - info.start() + .3) clip = 0;
        }
        if (clip == 0) clip = player.isCrouching() ? 14 : player.walkAnimation.speed(partial) > .1 ? player.isSprinting() ? 13 : 12 : 10;
        var info = EchoArcherClips.get(clip);
        double time = clip <= 8 ? Math.min(info.end(), info.start() + age) : now / 20 % info.length();
        Map<String, Channels> channels = EchoAnimationAssets.sample(clip, time);
        float draw = draw(info.draw(), time);
        float facing = clip <= 8 && state != null ? state.facing : player.getYRot();
        if (state != null && state.from != null) {
            float weight = (float) Math.min(1, (now - state.transition) / 2.8);
            if (weight < 1) {
                state.from.channels.forEach((name, old) -> channels.computeIfPresent(name, (key, value) -> old.blend(value, weight)));
                draw = state.from.draw + (draw - state.from.draw) * weight;
            }
        }
        return new Pose(channels, draw, facing);
    }
    private static float draw(double[][] points, double time) {
        if (time <= points[0][0]) return (float) points[0][1];
        for (int i = 1; i < points.length; i++) if (time <= points[i][0]) {
            double a = (time - points[i - 1][0]) / (points[i][0] - points[i - 1][0]);
            return (float) (points[i - 1][1] + a * (points[i][1] - points[i - 1][1]));
        }
        return (float) points[points.length - 1][1];
    }
}
