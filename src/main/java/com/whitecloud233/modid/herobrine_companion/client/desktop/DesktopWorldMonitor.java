package com.whitecloud233.modid.herobrine_companion.client.desktop;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

import java.util.function.Function;

/**
 * Observes client-side world and player state while Herobrine visits the desktop,
 * emitting rate-limited alert triggers on urgent events without spamming.
 */
public final class DesktopWorldMonitor {
    private static final double COOLDOWN_HURT_S = 10.0D;
    private static final double COOLDOWN_LOW_HEALTH_S = 18.0D;
    private static final double COOLDOWN_THUNDER_S = 45.0D;
    private static final double COOLDOWN_NIGHTFALL_S = 120.0D;

    private boolean initialized;
    private float lastHealth;
    private boolean lastThundering;
    private boolean lastDuskWindow;
    private double nextHurtAt = Double.NEGATIVE_INFINITY;
    private double nextLowHealthAt = Double.NEGATIVE_INFINITY;
    private double nextThunderAt = Double.NEGATIVE_INFINITY;
    private double nextNightfallAt = Double.NEGATIVE_INFINITY;

    public void reset() {
        initialized = false;
        lastHealth = 0F;
        lastThundering = false;
        lastDuskWindow = false;
        nextHurtAt = Double.NEGATIVE_INFINITY;
        nextLowHealthAt = Double.NEGATIVE_INFINITY;
        nextThunderAt = Double.NEGATIVE_INFINITY;
        nextNightfallAt = Double.NEGATIVE_INFINITY;
    }

    public DesktopWorldAlert poll(ClientLevel level, LocalPlayer player, boolean away,
                                  Function<DesktopWorldAlert.Kind, String> labeler) {
        if (!away || level == null || player == null) {
            reset();
            return null;
        }
        return sample(System.nanoTime() / 1_000_000_000.0D,
                player.getHealth(),
                player.getMaxHealth(),
                player.hurtTime,
                level.isThundering(),
                level.getDayTime(),
                labeler);
    }

    public DesktopWorldAlert sample(double nowSeconds, float health, float maxHealth, int hurtTime,
                                    boolean thundering, long dayTime,
                                    Function<DesktopWorldAlert.Kind, String> labeler) {
        long dayPhase = Math.floorMod(dayTime, 24_000L);
        boolean duskWindow = dayPhase >= 12_500L && dayPhase < 13_400L;
        if (!initialized) {
            initialized = true;
            lastHealth = health;
            lastThundering = thundering;
            lastDuskWindow = duskWindow;
            return null;
        }

        boolean tookDamage = hurtTime >= 8 || health < lastHealth - 0.5F;
        boolean lowHealth = maxHealth > 0F && health > 0F && health <= maxHealth * 0.30F;
        boolean droppedLow = lowHealth && (lastHealth > maxHealth * 0.30F || tookDamage);

        DesktopWorldAlert.Kind triggered = null;
        if ((droppedLow || (lowHealth && nowSeconds >= nextLowHealthAt)) && nowSeconds >= nextLowHealthAt) {
            triggered = DesktopWorldAlert.Kind.LOW_HEALTH;
            nextLowHealthAt = nowSeconds + COOLDOWN_LOW_HEALTH_S;
            nextHurtAt = Math.max(nextHurtAt, nowSeconds + COOLDOWN_HURT_S);
        } else if (tookDamage && nowSeconds >= nextHurtAt) {
            triggered = DesktopWorldAlert.Kind.PLAYER_HURT;
            nextHurtAt = nowSeconds + COOLDOWN_HURT_S;
        } else if (!lastThundering && thundering && nowSeconds >= nextThunderAt) {
            triggered = DesktopWorldAlert.Kind.THUNDER;
            nextThunderAt = nowSeconds + COOLDOWN_THUNDER_S;
        } else if (!lastDuskWindow && duskWindow && nowSeconds >= nextNightfallAt) {
            triggered = DesktopWorldAlert.Kind.NIGHTFALL;
            nextNightfallAt = nowSeconds + COOLDOWN_NIGHTFALL_S;
        }

        lastHealth = health;
        lastThundering = thundering;
        lastDuskWindow = duskWindow;
        if (triggered == null) return null;
        String text = labeler != null ? labeler.apply(triggered) : triggered.name();
        return new DesktopWorldAlert(triggered, text, System.nanoTime());
    }
}
