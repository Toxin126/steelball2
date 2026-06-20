package net.spinballs.util;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CooldownTracker {

    public static final int STEEL_BALL_CD_TICKS    = 60;  // 3s
    public static final int WRECKING_BALL_CD_TICKS = 160; // 8s

    private static final Map<UUID, Long> STEEL_CD    = new HashMap<>();
    private static final Map<UUID, Long> WRECKING_CD = new HashMap<>();

    public static boolean isOnCooldown(UUID id, boolean isSteelBall, long tick) {
        Map<UUID, Long> map = isSteelBall ? STEEL_CD : WRECKING_CD;
        Long last = map.get(id);
        if (last == null) return false;
        int cd = isSteelBall ? STEEL_BALL_CD_TICKS : WRECKING_BALL_CD_TICKS;
        return tick - last < cd;
    }

    public static int getRemainingTicks(UUID id, boolean isSteelBall, long tick) {
        Map<UUID, Long> map = isSteelBall ? STEEL_CD : WRECKING_CD;
        Long last = map.get(id);
        if (last == null) return 0;
        int cd = isSteelBall ? STEEL_BALL_CD_TICKS : WRECKING_BALL_CD_TICKS;
        return (int) Math.max(0, cd - (tick - last));
    }

    public static void setCooldown(UUID id, boolean isSteelBall, long tick) {
        (isSteelBall ? STEEL_CD : WRECKING_CD).put(id, tick);
    }
}
