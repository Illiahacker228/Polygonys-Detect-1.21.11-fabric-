package dev.polygonys.detect;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Rough client-side heuristics. The result is a suspicion score, not proof. */
public final class Detector {
    private static final int HISTORY = 40;
    private static final int DELAY = 3;      // wait for rotation updates after a hit
    private static final int MIN_HITS = 5;   // no percentages before this many hits

    private record Sample(long tick, Vec3 eye, Vec3 look, float yaw, AABB box) {}
    private record Hit(UUID attacker, UUID victim, long tick) {}

    private static final class Data {
        final Sample[] history = new Sample[HISTORY];
        double aura, aim, trigger;
        int hits;
        long lastHitTick = -100;
        UUID lastVictim;

        Sample at(long tick) {
            Sample s = history[(int) Math.floorMod(tick, (long) HISTORY)];
            return s != null && s.tick() == tick ? s : null;
        }
    }

    private static final Map<UUID, Data> PLAYERS = new HashMap<>();
    private static final List<Hit> PENDING = new ArrayList<>();
    private static ClientLevel level;
    private static long tick;

    private Detector() {}

    public static void tick(Minecraft mc) {
        if (mc.level != level) {
            level = mc.level;
            PLAYERS.clear();
            PENDING.clear();
        }
        if (level == null || mc.isPaused()) return;
        tick++;
        for (Player p : level.players()) {
            float yaw = p.getYHeadRot();
            PLAYERS.computeIfAbsent(p.getUUID(), id -> new Data()).history[(int) (tick % HISTORY)] =
                    new Sample(tick, p.getEyePosition(), Vec3.directionFromRotation(p.getXRot(), yaw), yaw, p.getBoundingBox());
        }
        PENDING.removeIf(hit -> {
            if (tick - hit.tick() < DELAY) return false;
            evaluate(hit);
            return true;
        });
    }

    public static void onMeleeHit(int attackerId, int victimId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity a = mc.level.getEntity(attackerId);
        Entity v = mc.level.getEntity(victimId);
        if (a instanceof Player && v instanceof Player && a != mc.player) {
            PENDING.add(new Hit(a.getUUID(), v.getUUID(), tick));
        }
    }

    private static void evaluate(Hit hit) {
        Data a = PLAYERS.get(hit.attacker());
        Data v = PLAYERS.get(hit.victim());
        if (a == null || v == null || hit.tick() == a.lastHitTick) return; // same tick = sweep attack

        double bestAngle = 180;
        for (long t = hit.tick() - 4; t <= hit.tick() + 2; t++) {
            Sample s = a.at(t), target = v.at(t);
            if (s != null && target != null) bestAngle = Math.min(bestAngle, angle(s, target));
        }
        if (bestAngle == 180) return;

        // KillAura: hit while looking away, or switching between far-apart targets very fast
        boolean aura = bestAngle > 60;
        if (a.lastVictim != null && !a.lastVictim.equals(hit.victim()) && hit.tick() - a.lastHitTick <= 4) {
            Data other = PLAYERS.get(a.lastVictim);
            Sample me = a.at(hit.tick());
            Sample first = other == null ? null : other.at(hit.tick());
            Sample second = v.at(hit.tick());
            if (me != null && first != null && second != null) {
                Vec3 d1 = first.box().getCenter().subtract(me.eye()).normalize();
                Vec3 d2 = second.box().getCenter().subtract(me.eye()).normalize();
                if (degrees(d1, d2) > 60) aura = true;
            }
        }

        // Aim assist: a sharp snap onto the target, or unnaturally exact tracking of a moving target
        boolean snap = false;
        int exact = 0;
        double moved = 0;
        for (long t = hit.tick() - 9; t <= hit.tick(); t++) {
            Sample now = a.at(t), before = a.at(t - 1), target = v.at(t), old = v.at(t - 1);
            if (now == null || before == null || target == null || old == null) continue;
            float turn = Math.abs(wrap(now.yaw() - before.yaw()));
            if (t >= hit.tick() - 3 && turn > 35 && angle(now, target) < 6) snap = true;
            Vec3 direction = target.box().getCenter().subtract(now.eye()).normalize();
            double horizontalError = Math.abs(wrap(now.yaw() - yawOf(direction)));
            if (horizontalError < 2.5) exact++;
            moved += Math.abs(wrap(yawOf(direction) - yawOf(old.box().getCenter().subtract(before.eye()))));
        }
        boolean aim = snap || (exact >= 8 && moved > 25);

        // TriggerBot: attack in the same instant the crosshair first touches the hitbox
        boolean trigger = false;
        for (long t = hit.tick() - 1; t <= hit.tick(); t++) {
            if (onTarget(a.at(t), v.at(t)) && !onTarget(a.at(t - 1), v.at(t - 1))
                    && !onTarget(a.at(t - 2), v.at(t - 2))) {
                trigger = true;
            }
        }

        a.aura = mix(a.aura, aura);
        a.aim = mix(a.aim, aim);
        a.trigger = mix(a.trigger, trigger);
        a.hits++;
        a.lastHitTick = hit.tick();
        a.lastVictim = hit.victim();
    }

    public static String label(UUID id) {
        Data d = PLAYERS.get(id);
        if (d == null || d.hits == 0) return null;
        if (d.hits < MIN_HITS) return "[" + d.hits + "/" + MIN_HITS + "]";
        return "[KA " + Math.round(d.aura) + "% | AIM " + Math.round(d.aim) + "% | TB " + Math.round(d.trigger) + "%]";
    }

    private static double mix(double score, boolean flagged) {
        return score * 0.85 + (flagged ? 15 : 0);
    }

    private static boolean onTarget(Sample s, Sample target) {
        if (s == null || target == null) return false;
        AABB box = target.box().inflate(0.1);
        return box.clip(s.eye(), s.eye().add(s.look().scale(4.5))).isPresent();
    }

    private static double angle(Sample s, Sample target) {
        AABB box = target.box().inflate(0.25);
        if (box.contains(s.eye()) || box.clip(s.eye(), s.eye().add(s.look().scale(7))).isPresent()) return 0;
        return degrees(s.look(), box.getCenter().subtract(s.eye()).normalize());
    }

    private static double degrees(Vec3 a, Vec3 b) {
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, a.dot(b)))));
    }

    private static float yawOf(Vec3 v) {
        return (float) Math.toDegrees(Math.atan2(-v.x, v.z));
    }

    private static float wrap(float degrees) {
        degrees %= 360;
        if (degrees >= 180) degrees -= 360;
        if (degrees < -180) degrees += 360;
        return degrees;
    }
}
