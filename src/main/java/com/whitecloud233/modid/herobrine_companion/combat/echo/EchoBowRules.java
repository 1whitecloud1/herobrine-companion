package com.whitecloud233.modid.herobrine_companion.combat.echo;

/** Shared, engine-independent rules of the Bedrock echo bow. Times are game ticks. */
public final class EchoBowRules {
    public static final int ECHO_DELAY = 20;
    public static final int HOLD_LIMIT = 600;
    public static final int ARROW_LIFETIME = 1200;
    public static final double SPEED = 3;
    public static final double DAMAGE = 6;
    public static final double RADIUS = 6;
    public static final double LIFT = .5;
    public static final double GRAVITY = .05;
    private static final double[] FALLOFF = {1, 1, .6, .3};

    private EchoBowRules() { }

    public static double falloff(int generation) {
        if (generation < 0 || generation >= FALLOFF.length) throw new IllegalArgumentException("generation");
        return FALLOFF[generation];
    }

    public static double damage(double base, double bonus, int generation) {
        return falloff(generation) * (base + (generation + 1) * bonus);
    }

    public static double burstDamage(double damage, boolean block) {
        return Math.max(1, damage * .5 * (block ? .5 : 1));
    }

    public static boolean reaches(double dx, double dz, double centreY, double feetY, double height) {
        double nearest = Math.max(feetY, Math.min(centreY, feetY + Math.max(0, height)));
        double dy = nearest - centreY;
        return dx * dx + dz * dz + dy * dy <= RADIUS * RADIUS;
    }

    public static double pointerAllowance(double along, double radius) {
        return Math.max(1.5, along * .16) + Math.max(0, radius);
    }
}
