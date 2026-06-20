package net.spinballs.util;

import net.minecraft.entity.player.PlayerEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Shot meter shared by both balls.
 *
 * Visual: [─── EARLY ───][─PERFECT─][─── LATE ───]
 *
 * The PERFECT zone shifts ±20% left/right every throw — not muscle memory.
 * Steel Ball  : 30 ticks (1.5s) — slow, readable
 * Wrecking Ball: 12 ticks (0.6s) — blink and miss it
 *
 * Accuracy returned on release:
 *   0.0  = dead centre of perfect  → max damage
 *   1.0  = edge of bar             → min damage
 *  -1.0  = held past bar end       → fizzle, no throw
 */
public class ChargeMeter {

    public static final int STEEL_BALL_TICKS    = 30; // 1.5s
    public static final int WRECKING_BALL_TICKS = 18; // 0.9s — still snappy, now actually hittable

    public static final float PERFECT_WINDOW = 0.20f; // 20% of bar width
    private static final float MAX_SHIFT       = 0.20f; // shifts up to ±20% each throw

    // ─── State ──────────────────────────────────────────────────────────────
    public static class State {
        public final long  startTick;
        public final int   totalTicks;
        public final float perfectCentre; // 0.0–1.0 fraction of bar
        public final boolean isSteelBall;

        public State(long startTick, int totalTicks, float perfectCentre, boolean isSteelBall) {
            this.startTick     = startTick;
            this.totalTicks    = totalTicks;
            this.perfectCentre = perfectCentre;
            this.isSteelBall   = isSteelBall;
        }

        public float getProgress(long currentTick) {
            return Math.min(1.0f, (currentTick - startTick) / (float) totalTicks);
        }

        public float getAccuracy(long currentTick) {
            float p    = getProgress(currentTick);
            if (p >= 1.0f) return -1f; // fizzle

            float half = PERFECT_WINDOW / 2f;
            float lo   = perfectCentre - half;
            float hi   = perfectCentre + half;

            if (p >= lo && p <= hi) {
                // Perfect zone: 0.0 at exact centre → ~0.49 at edge of window
                return Math.abs(p - perfectCentre) / half * 0.5f;
            } else if (p < lo) {
                // Early: 0.5 just outside perfect → 1.0 at bar start
                return 0.5f + (lo - p) / lo * 0.5f;
            } else {
                // Late: 0.5 just outside perfect → 1.0 at bar end
                return 0.5f + (p - hi) / (1.0f - hi) * 0.5f;
            }
        }

        public boolean isFizzled(long currentTick) {
            return (currentTick - startTick) >= totalTicks;
        }
    }

    // ─── Registry ───────────────────────────────────────────────────────────
    private static final Map<UUID, State> STATES = new HashMap<>();

    public static void startCharge(PlayerEntity player, boolean isSteelBall) {
        int   total = isSteelBall ? STEEL_BALL_TICKS : WRECKING_BALL_TICKS;
        long  tick  = player.getWorld().getTime();

        float shift  = (player.getRandom().nextFloat() * 2f - 1f) * MAX_SHIFT;
        float centre = 0.5f + shift;
        float half   = PERFECT_WINDOW / 2f;
        centre = Math.max(half + 0.06f, Math.min(1.0f - half - 0.06f, centre));

        STATES.put(player.getUuid(), new State(tick, total, centre, isSteelBall));
    }

    public static State    getState(PlayerEntity p)  { return STATES.get(p.getUuid()); }
    public static void     clearState(PlayerEntity p) { STATES.remove(p.getUuid()); }
    public static boolean  isCharging(PlayerEntity p) { return STATES.containsKey(p.getUuid()); }
}
