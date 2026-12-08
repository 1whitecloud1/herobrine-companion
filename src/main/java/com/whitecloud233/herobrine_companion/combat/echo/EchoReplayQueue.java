package com.whitecloud233.herobrine_companion.combat.echo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

/** Recorded launches, one held echo per owner, and the delayed hit-triggered generations. */
public final class EchoReplayQueue {
    private record Pending(double due, EchoShot shot, UUID arrow) { }
    private record Held(double since, EchoShot shot) { }
    private final List<Pending> pending = new ArrayList<>();
    private final Map<UUID, Held> held = new HashMap<>();
    private final Map<UUID, Vec3> stuck = new HashMap<>();

    public EchoShot primary(EchoShot shot, UUID arrow, boolean sneaking, double now) {
        Held previous = held.remove(shot.owner());
        if (sneaking) held.put(shot.owner(), new Held(now, shot));
        else pending.add(new Pending(now + EchoBowRules.ECHO_DELAY, shot, arrow));
        return previous == null ? null : previous.shot.echo();
    }
    /** Extra arrows from a native multishot effect keep their own recording and leave the held slot alone. */
    public void additionalPrimary(EchoShot shot, UUID arrow, double now) {
        pending.add(new Pending(now + EchoBowRules.ECHO_DELAY, shot, arrow));
    }
    public void impact(EchoShot shot, UUID arrow, Vec3 point, boolean block, double now) {
        if (shot.generation() == 0 && block && pending.stream().anyMatch(p -> arrow.equals(p.arrow))) stuck.put(arrow, point);
        else if (shot.generation() > 0 && !block && shot.echo() != null)
            pending.add(new Pending(now + EchoBowRules.ECHO_DELAY, shot.echo(), null));
    }
    public List<EchoShot> due(double now) {
        List<EchoShot> ready = new ArrayList<>();
        pending.removeIf(p -> {
            if (p.due > now) return false;
            Vec3 point = p.arrow == null ? null : stuck.remove(p.arrow);
            ready.add(p.shot.generation() > 0 ? p.shot : point == null ? p.shot.echo() : p.shot.returning(point));
            return true;
        });
        held.entrySet().removeIf(entry -> {
            if (now - entry.getValue().since < EchoBowRules.HOLD_LIMIT) return false;
            ready.add(entry.getValue().shot.echo()); return true;
        });
        return ready;
    }
    public void forget(UUID owner) {
        held.remove(owner);
        pending.removeIf(p -> {
            if (!p.shot.owner().equals(owner)) return false;
            if (p.arrow != null) stuck.remove(p.arrow);
            return true;
        });
    }
}
