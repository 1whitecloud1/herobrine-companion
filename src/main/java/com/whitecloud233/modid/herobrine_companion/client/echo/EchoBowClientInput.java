package com.whitecloud233.modid.herobrine_companion.client.echo;

import com.mojang.blaze3d.platform.InputConstants;
import com.whitecloud233.modid.herobrine_companion.api.compat.ClientCompat;
import com.whitecloud233.modid.herobrine_companion.api.compat.EchoBowCombatCompat;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoBowUse;
import com.whitecloud233.modid.herobrine_companion.network.echo.EchoBowNetwork;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Owns one physical press and EF action forwarding, including a separately rebound attack key. */
public final class EchoBowClientInput {
    private static final Set<InputConstants.Key> PRESSED = new HashSet<>();
    private EchoBowClientInput() { }
    public static boolean captures() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.screen == null && mc.isWindowActive() && !mc.isPaused()
                && EchoBowUse.holdsBow(mc.player) && mc.player.isAlive() && !mc.player.isSpectator();
    }
    public static KeyMapping attackKey() {
        Minecraft mc = Minecraft.getInstance();
        return EchoBowCombatCompat.battleMode(mc.player) ? ClientCompat.epicFightKey("attack") : mc.options.keyAttack;
    }
    public static boolean physical(InputConstants.Key key, int action) {
        if (action == GLFW.GLFW_RELEASE) PRESSED.remove(key);
        if (!captures() || !(key.equals(attackKey().getKey()) || key.equals(Minecraft.getInstance().options.keyUse.getKey()))) return false;
        if (action == GLFW.GLFW_PRESS && PRESSED.add(key)) request();
        return true;
    }
    /** EF's own discrete input API also forwards controller actions through this path. */
    public static void epicAttack() {
        if (captures() && !PRESSED.contains(attackKey().getKey())) request();
    }
    private static void request() {
        if (EchoBowUse.usable(Minecraft.getInstance().player)) EchoBowNetwork.click();
    }
    public static boolean ownsEpicInput() {
        return captures() && EchoBowCombatCompat.battleMode(Minecraft.getInstance().player);
    }
    public static void tick() { if (!captures()) clear(); }
    public static void clear() { PRESSED.clear(); }
}
