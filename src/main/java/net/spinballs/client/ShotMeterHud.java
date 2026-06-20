package net.spinballs.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.spinballs.util.ChargeMeter;
import net.spinballs.util.ChargeMeter.State;

/**
 * Shot meter HUD.
 *
 *  ┌────────────────────────────────────────────────────────────┐
 *  │  ⚙ STEEL BALL          or        ⚫ WRECKING BALL          │
 *  │  [────── EARLY ──────][─PERFECT─][──────── LATE ──────]   │
 *  │                         ▲ shifts left/right each throw     │
 *  └────────────────────────────────────────────────────────────┘
 *
 *  A marker (▼) sweeps left→right.
 *  Glows gold when inside the PERFECT window.
 *  Flashes red if about to fizzle.
 */
public class ShotMeterHud {

    private static final int BAR_W = 160;
    private static final int BAR_H = 12;

    // Colours (ARGB)
    private static final int COL_BG         = 0xBB000000;
    private static final int COL_EARLY      = 0xFFDDAA00;
    private static final int COL_PERFECT    = 0xFF44FF88;
    private static final int COL_LATE       = 0xFFFF6622;
    private static final int COL_MARKER     = 0xFFFFFFFF;
    private static final int COL_MARKER_PFT = 0xFFFFD700;
    private static final int COL_LABEL_SB   = 0xFFCCCCCC;
    private static final int COL_LABEL_WB   = 0xFFFF9900;

    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;

        State state = ChargeMeter.getState(mc.player);
        if (state == null) return;

        long  tick     = mc.player.getWorld().getTime();
        float progress = Math.min(1f, state.getProgress(tick) + tickDelta / state.totalTicks);

        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();

        int x = (sw - BAR_W) / 2;
        int y = sh - 55;

        float half  = ChargeMeter.PERFECT_WINDOW / 2f;
        float pLo   = state.perfectCentre - half;
        float pHi   = state.perfectCentre + half;

        // ── Background panel ────────────────────────────────────────────────
        ctx.fill(x - 4, y - 16, x + BAR_W + 4, y + BAR_H + 4, COL_BG);

        // ── Label ───────────────────────────────────────────────────────────
        String label = state.isSteelBall ? "§f⚙ STEEL BALL" : "§6⚫ WRECKING BALL";
        int lw = mc.textRenderer.getWidth(label);
        ctx.drawText(mc.textRenderer, label, (sw - lw) / 2, y - 13, 0xFFFFFFFF, true);

        // ── Zone bars ───────────────────────────────────────────────────────
        int xEarlyEnd   = x + (int)(pLo * BAR_W);
        int xPerfectEnd = x + (int)(pHi * BAR_W);

        ctx.fill(x,           y, xEarlyEnd,      y + BAR_H, COL_EARLY);
        ctx.fill(xEarlyEnd,   y, xPerfectEnd,    y + BAR_H, COL_PERFECT);
        ctx.fill(xPerfectEnd, y, x + BAR_W,      y + BAR_H, COL_LATE);

        // ── Zone text ───────────────────────────────────────────────────────
        drawZoneText(ctx, mc, "EARLY",   x,           xEarlyEnd,   y);
        drawZoneText(ctx, mc, "PERFECT", xEarlyEnd,   xPerfectEnd, y);
        drawZoneText(ctx, mc, "LATE",    xPerfectEnd, x + BAR_W,   y);

        // ── Marker ──────────────────────────────────────────────────────────
        int   mx         = x + (int)(progress * BAR_W);
        boolean inPerfect = progress >= pLo && progress <= pHi;
        int   markerCol  = inPerfect ? COL_MARKER_PFT : COL_MARKER;

        // Vertical line
        ctx.fill(mx - 1, y - 1, mx + 1, y + BAR_H + 1, markerCol);
        // Triangle pointer above
        ctx.fill(mx,     y - 5, mx + 1, y - 4, markerCol);
        ctx.fill(mx - 1, y - 4, mx + 2, y - 3, markerCol);
        ctx.fill(mx - 2, y - 3, mx + 3, y - 2, markerCol);

        // ── Perfect pulse glow ──────────────────────────────────────────────
        if (inPerfect) {
            float pulse = (float)(0.35 + 0.25 * Math.sin(System.currentTimeMillis() * 0.015));
            int alpha   = (int)(pulse * 255) << 24;
            ctx.fill(xEarlyEnd, y, xPerfectEnd, y + BAR_H,
                (alpha & 0xFF000000) | (COL_PERFECT & 0x00FFFFFF));
        }

        // ── Almost-fizzle flash ─────────────────────────────────────────────
        if (progress > 0.88f) {
            if ((System.currentTimeMillis() / 70) % 2 == 0) {
                ctx.fill(x, y, x + BAR_W, y + BAR_H, 0x55FF2200);
            }
        }
    }

    private static void drawZoneText(DrawContext ctx, MinecraftClient mc,
                                      String text, int x1, int x2, int barY) {
        int w = x2 - x1;
        int tw = mc.textRenderer.getWidth(text);
        if (tw + 4 > w) return;
        ctx.drawText(mc.textRenderer, text,
            x1 + (w - tw) / 2, barY + (BAR_H - 8) / 2, 0xFF000000, false);
    }
}
