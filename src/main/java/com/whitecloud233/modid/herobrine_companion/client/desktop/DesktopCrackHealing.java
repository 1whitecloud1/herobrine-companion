package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopActionState;

/** A single knock owns its crack pattern through impact, persistence and welding. */
final class DesktopCrackHealing {
    private boolean knocking;
    private float life, pulse, weldFrom, residualRate;
    private int seed;

    void advance(double dt, DesktopActionState action, int actionSeed) {
        boolean impact = action.action() == DesktopAction.KNOCK && action.seconds() >= .12F;
        if (impact && !knocking) {
            seed = actionSeed;
            life = .006F;
            pulse = 0;
        }
        if (!impact && knocking) residualRate = (1 - life) / 10;
        knocking = impact;
        if (pulse > 0) {
            pulse = Math.max(0, pulse - (float) (dt / .55));
            float t = 1 - pulse;
            life = weldFrom + (1 - weldFrom) * t * t * (3 - 2 * t);
            if (pulse == 0) life = 0;
        } else if (life > 0) {
            if (impact) life = Math.min(.26F, Math.max(life, (action.seconds() - .12F) / 2.65F));
            else life += residualRate * dt;
            if (life >= 1) life = 0;
        }
    }

    boolean wipe() {
        if (life <= .08F || life >= .88F || pulse > 0) return false;
        weldFrom = life;
        pulse = 1;
        return true;
    }

    void clear() { life = pulse = 0; knocking = false; }
    float life() { return life; }
    float pulse() { return pulse; }
    int seed() { return seed; }
}
