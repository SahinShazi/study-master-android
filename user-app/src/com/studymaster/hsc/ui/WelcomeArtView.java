package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Canvas illustrations for the redesigned welcome slides, drawn in the
 * app's indigo / amber / green palette (light + dark aware via ThemeManager).
 */
public class WelcomeArtView extends View {
    private final int slideIndex;
    private final ThemeManager tm;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();

    public WelcomeArtView(Context ctx, int slideIndex, ThemeManager tm) {
        super(ctx);
        this.slideIndex = slideIndex;
        this.tm = tm;
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f, cy = h / 2f;
        float r = Math.min(w, h) * 0.46f;

        // Soft halo backdrop in brand indigo
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
            ThemeManager.withAlpha(tm.heroStart, 70), ThemeManager.withAlpha(tm.heroEnd, 26), Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1.5f));
        p.setColor(ThemeManager.withAlpha(tm.brand, 110));
        c.drawCircle(cx, cy, r * 0.88f, p);

        if (slideIndex == 0) drawHeroSlide(c, cx, cy, r);
        else if (slideIndex == 1) drawFeaturesSlide(c, cx, cy, r);
        else if (slideIndex == 2) drawGuideSlide(c, cx, cy, r);
        else drawAuthorSlide(c, cx, cy, r);
    }

    private void purpleCard(Canvas c, float cx, float cy, float wdt, float hgt) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(cx - wdt / 2, cy - hgt / 2, cx + wdt / 2, cy + hgt / 2,
            tm.heroStart, tm.heroEnd, Shader.TileMode.CLAMP));
        rf.set(cx - wdt / 2, cy - hgt / 2, cx + wdt / 2, cy + hgt / 2);
        c.drawRoundRect(rf, dp(18), dp(18), p);
        p.setShader(null);
    }

    private void roundBar(Canvas c, float x, float y, float wdt, float hgt, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        rf.set(x, y, x + wdt, y + hgt);
        c.drawRoundRect(rf, hgt / 2f, hgt / 2f, p);
    }

    private void drawHeroSlide(Canvas c, float cx, float cy, float r) {
        // Purple hero card with green ring + amber button (app home, mini)
        purpleCard(c, cx, cy, r * 1.5f, r * 1.12f);

        // White text lines
        roundBar(c, cx - r * 0.58f, cy - r * 0.38f, r * 0.52f, dp(7), Color.argb(190, 255, 255, 255));
        roundBar(c, cx - r * 0.58f, cy - r * 0.20f, r * 0.78f, dp(9), Color.WHITE);

        // Green progress ring (left) + bars (right)
        float rcX = cx - r * 0.34f, rcY = cy + r * 0.05f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(6));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(Color.argb(90, 255, 255, 255));
        c.drawCircle(rcX, rcY, r * 0.20f, p);
        p.setColor(tm.green);
        rf.set(rcX - r * 0.20f, rcY - r * 0.20f, rcX + r * 0.20f, rcY + r * 0.20f);
        c.drawArc(rf, -90, 280, false, p);
        p.setStrokeCap(Paint.Cap.BUTT);

        roundBar(c, cx + r * 0.02f, cy - r * 0.08f, r * 0.52f, dp(7), Color.argb(120, 255, 255, 255));
        roundBar(c, cx + r * 0.02f, cy + r * 0.05f, r * 0.40f, dp(7), tm.green);
        roundBar(c, cx + r * 0.02f, cy + r * 0.18f, r * 0.46f, dp(7), Color.argb(120, 255, 255, 255));

        // Amber CTA pill
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, cy + r * 0.30f, 0, cy + r * 0.52f,
            tm.btnAmber1, tm.btnAmber2, Shader.TileMode.CLAMP));
        rf.set(cx - r * 0.58f, cy + r * 0.30f, cx + r * 0.58f, cy + r * 0.52f);
        c.drawRoundRect(rf, dp(10), dp(10), p);
        p.setShader(null);

        // Sparkles
        p.setColor(tm.btnAmber2);
        c.drawCircle(cx + r * 0.78f, cy - r * 0.52f, dp(5), p);
        p.setColor(tm.tileGreenIcon);
        c.drawCircle(cx - r * 0.82f, cy + r * 0.44f, dp(4), p);
        p.setColor(Color.WHITE);
        c.drawCircle(cx + r * 0.66f, cy + r * 0.58f, dp(3.5f), p);
    }

    private void drawFeaturesSlide(Canvas c, float cx, float cy, float r) {
        // Three stacked feature rows inside a white card
        float cardW = r * 1.42f, cardH = r * 1.08f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(tm.surface);
        rf.set(cx - cardW / 2, cy - cardH / 2, cx + cardW / 2, cy + cardH / 2);
        c.drawRoundRect(rf, dp(18), dp(18), p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1.5f));
        p.setColor(tm.line);
        c.drawRoundRect(rf, dp(18), dp(18), p);

        int[] tiles = {tm.tileGreenBg, tm.tileIndigoBg, tm.tileAmberBg};
        int[] icons = {tm.tileGreenIcon, tm.tileIndigoIcon, tm.tileAmberIcon};
        for (int i = 0; i < 3; i++) {
            float y = cy - cardH * 0.34f + i * cardH * 0.34f;
            float x = cx - cardW / 2 + dp(14);
            p.setStyle(Paint.Style.FILL);
            p.setColor(tiles[i]);
            rf.set(x, y - dp(15), x + dp(30), y + dp(15));
            c.drawRoundRect(rf, dp(9), dp(9), p);
            p.setColor(icons[i]);
            c.drawCircle(x + dp(15), y, dp(5.5f), p);
            // Text bars
            roundBar(c, x + dp(42), y - dp(9), cardW * (i == 0 ? 0.42f : 0.34f), dp(8), tm.txt);
            roundBar(c, x + dp(42), y + dp(4), cardW * 0.52f, dp(6), tm.txt3);
        }
    }

    private void drawGuideSlide(Canvas c, float cx, float cy, float r) {
        // Today's-plan checklist card with green checks + amber button bar
        float cardW = r * 1.32f, cardH = r * 1.10f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(tm.surface);
        rf.set(cx - cardW / 2, cy - cardH / 2, cx + cardW / 2, cy + cardH / 2);
        c.drawRoundRect(rf, dp(18), dp(18), p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1.5f));
        p.setColor(tm.line);
        c.drawRoundRect(rf, dp(18), dp(18), p);

        boolean[] checked = {true, true, false};
        int[] tileCols = {tm.tileGreenBg, tm.tileGreenBg, tm.tileAmberBg};
        for (int i = 0; i < 3; i++) {
            float y = cy - cardH * 0.32f + i * cardH * 0.24f;
            float x = cx - cardW / 2 + dp(14);
            p.setStyle(Paint.Style.FILL);
            p.setColor(tileCols[i]);
            rf.set(x, y - dp(13), x + dp(26), y + dp(13));
            c.drawRoundRect(rf, dp(8), dp(8), p);
            if (checked[i]) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2.2f));
                p.setColor(tm.tileGreenIcon);
                p.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(x + dp(7), y + dp(1), x + dp(11), y + dp(5), p);
                c.drawLine(x + dp(11), y + dp(5), x + dp(19), y - dp(4), p);
                p.setStrokeCap(Paint.Cap.BUTT);
            }
            roundBar(c, x + dp(36), y - dp(4), cardW * (checked[i] ? 0.44f : 0.34f), dp(8), checked[i] ? tm.txt : tm.txt2);
        }
        // Amber button bar
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, cy + cardH * 0.22f, 0, cy + cardH * 0.40f,
            tm.btnAmber1, tm.btnAmber2, Shader.TileMode.CLAMP));
        rf.set(cx - cardW / 2 + dp(14), cy + cardH * 0.22f, cx + cardW / 2 - dp(14), cy + cardH * 0.40f);
        c.drawRoundRect(rf, dp(10), dp(10), p);
        p.setShader(null);
    }

    private void drawAuthorSlide(Canvas c, float cx, float cy, float r) {
        // Purple emblem with amber ring
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(cx - r * 0.55f, cy - r * 0.55f, cx + r * 0.55f, cy + r * 0.55f,
            tm.heroStart, tm.heroEnd, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 0.52f, p);
        p.setShader(null);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(3));
        p.setColor(tm.btnAmber2);
        c.drawCircle(cx, cy, r * 0.56f, p);

        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(dp(28));
        p.setTypeface(Fonts.numExtra(getContext()));
        Paint.FontMetrics fm = p.getFontMetrics();
        c.drawText("SM", cx, cy - (fm.ascent + fm.descent) / 2f, p);

        p.setColor(tm.btnAmber2);
        c.drawCircle(cx + r * 0.62f, cy - r * 0.40f, dp(5), p);
        p.setColor(tm.green);
        c.drawCircle(cx - r * 0.64f, cy + r * 0.38f, dp(4.5f), p);
    }

    private float dp(float v) {
        return UiHelper.dp(getContext(), v);
    }
}
