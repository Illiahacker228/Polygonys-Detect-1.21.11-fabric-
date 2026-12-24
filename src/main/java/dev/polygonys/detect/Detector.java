package dev.polygonys.detect;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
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
    private static final int WINDOW = 20;    // score = average over the last hits

    private record Sample(long tick, Vec3 eye, Vec3 look, float yaw, AABB box,
                          boolean usingItem, boolean swinging) {}
    private record Hit(UUID attacker, UUID victim, long tick) {}

    private static final class Data {
        final Sample[] history = new Sample[HISTORY];
        final double[] aura = new double[WINDOW];
        final double[] aim = new double[WINDOW];
        final double[] trigger = new double[WINDOW];
        final long[] intervals = new long[6];
        int intervalCount;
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
                    new Sample(tick, p.getEyePosition(), Vec3.directionFromRotation(p.getXRot(), yaw), yaw, p.getBoundingBox(),
                            p.isUsingItem(), p.swinging);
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
        if (lagging(hit.attacker()) || jumped(a, hit.tick()) || jumped(v, hit.tick())) return;

        double bestAngle = 180;
        int samples = 0, using = 0;
        boolean swung = false, visible = false;
        for (long t = hit.tick() - 4; t <= hit.tick() + 2; t++) {
            Sample s = a.at(t), target = v.at(t);
            if (s == null || target == null) continue;
            bestAngle = Math.min(bestAngle, angle(s, target));
            if (s.swinging()) swung = true;
            if (canSee(s, target)) visible = true;
            if (t <= hit.tick()) {
                samples++;
                if (s.usingItem()) using++;
            }
        }
        if (samples == 0) return;

        // ---- KillAura ----
        double aura = 0;
        if (bestAngle > 60) aura += 1.0;                      // hit while looking away
        if (!visible) aura += 1.0;                            // hit through a wall
        if (samples >= 4 && using == samples) aura += 1.0;    // hit while eating or blocking
        if (!swung) aura += 0.5;                              // hit without arm swing
        if (a.lastVictim != null && !a.lastVictim.equals(hit.victim()) && hit.tick() - a.lastHitTick <= 4) {
            Data other = PLAYERS.get(a.lastVictim);
            Sample me = a.at(hit.tick());
            Sample first = other == null ? null : other.at(hit.tick());
            Sample second = v.at(hit.tick());
            if (me != null && first != null && second != null) {
                Vec3 d1 = first.box().getCenter().subtract(me.eye()).normalize();
                Vec3 d2 = second.box().getCenter().subtract(me.eye()).normalize();
                if (degrees(d1, d2) > 60) aura += 0.8;        // fast switch between far targets
            }
        }

        // ---- AimAssist ----
        boolean snap = false, snapBack = false;
        int exact = 0, steady = 0, bestSteady = 0;
        double moved = 0;
        float lastTurn = 0;
        for (long t = hit.tick() - 9; t <= hit.tick(); t++) {
            Sample now = a.at(t), before = a.at(t - 1), target = v.at(t), old = v.at(t - 1);
            if (now == null || before == null || target == null || old == null) continue;
            float turn = wrap(now.yaw() - before.yaw());
            if (t >= hit.tick() - 3 && Math.abs(turn) > 35 && angle(now, target) < 6) {
                snap = true;
                Sample after = a.at(hit.tick() + 2);
                if (after != null && Math.abs(wrap(after.yaw() - before.yaw())) < 8) snapBack = true;
            }
            // several identical turns in a row look like a machine
            steady = Math.abs(turn) > 4 && Math.abs(turn - lastTurn) < 0.8 ? steady + 1 : 0;
            bestSteady = Math.max(bestSteady, steady);
            lastTurn = turn;
            Vec3 direction = target.box().getCenter().subtract(now.eye()).normalize();
            if (Math.abs(wrap(now.yaw() - yawOf(direction))) < 2.5 && degrees(now.look(), direction) < 8) exact++;
            moved += Math.abs(wrap(yawOf(direction) - yawOf(old.box().getCenter().subtract(before.eye()))));
        }
        double aim = 0;
        if (snap) aim += 0.8;
        if (snapBack) aim += 0.5;
        if (exact >= 8 && moved > 25) aim += 0.8;
        if (bestSteady >= 3) aim += 0.6;

        // ---- TriggerBot ----
        boolean firstTouch = false;
        for (long t = hit.tick() - 1; t <= hit.tick(); t++) {
            if (onTarget(a.at(t), v.at(t)) && !onTarget(a.at(t - 1), v.at(t - 1))
                    && !onTarget(a.at(t - 2), v.at(t - 2))) {
                firstTouch = true;
            }
        }
        long gap = hit.tick() - a.lastHitTick;
        if (gap <= 30) a.intervals[a.intervalCount++ % a.intervals.length] = gap;
        double trigger = firstTouch ? (regular(a) ? 1.0 : 0.7) : 0;

        int slot = a.hits % WINDOW;
        a.aura[slot] = Math.min(1, aura);
        a.aim[slot] = Math.min(1, aim);
        a.trigger[slot] = trigger;
        a.hits++;
        a.lastHitTick = hit.tick();
        a.lastVictim = hit.victim();
    }

    /** Lines shown above the name, from top to bottom. */
    public static List<Component> lines(UUID id) {
        Data d = PLAYERS.get(id);
        if (d == null || d.hits == 0) return List.of();
        if (d.hits < MIN_HITS) {
            return List.of(Component.literal("... " + d.hits + "/" + MIN_HITS).withStyle(ChatFormatting.GRAY));
        }
        return List.of(line("KillAura", d.aura, d.hits), line("AimAssist", d.aim, d.hits),
                line("TriggerBot", d.trigger, d.hits));
    }

    private static Component line(String name, double[] values, int hits) {
        int n = Math.min(hits, WINDOW);
        double sum = 0;
        for (int i = 0; i < n; i++) sum += values[i];
        long percent = Math.round(100 * sum / n);
        ChatFormatting color = percent <= 25 ? ChatFormatting.GREEN
                : percent <= 65 ? ChatFormatting.YELLOW : ChatFormatting.RED;
        return Component.literal(name + " " + percent + "%").withStyle(color);
    }

    private static boolean regular(Data d) {
        if (d.intervalCount < d.intervals.length) return false;
        long min = Long.MAX_VALUE, max = 0;
        for (long i : d.intervals) {
            min = Math.min(min, i);
            max = Math.max(max, i);
        }
        return max - min <= 1;
    }

    private static boolean lagging(UUID id) {
        var connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
        return info != null && info.getLatency() > 300;
    }

    private static boolean jumped(Data d, long hitTick) {
        for (long t = hitTick - 4; t <= hitTick; t++) {
            Sample now = d.at(t), before = d.at(t - 1);
            if (now != null && before != null && now.eye().distanceTo(before.eye()) > 2) return true;
        }
        return false;
    }

    private static boolean canSee(Sample s, Sample target) {
        Player viewer = Minecraft.getInstance().player;
        if (level == null || viewer == null) return true;
        AABB box = target.box();
        Vec3 c = box.getCenter();
        Vec3[] points = {c, new Vec3(c.x, box.maxY - 0.05, c.z), new Vec3(c.x, box.minY + 0.1, c.z),
                new Vec3(box.minX + 0.05, c.y, c.z), new Vec3(box.maxX - 0.05, c.y, c.z),
                new Vec3(c.x, c.y, box.minZ + 0.05), new Vec3(c.x, c.y, box.maxZ - 0.05)};
        for (Vec3 point : points) {
            if (level.clip(new ClipContext(s.eye(), point, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, viewer)).getType() == HitResult.Type.MISS) return true;
        }
        return false;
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
