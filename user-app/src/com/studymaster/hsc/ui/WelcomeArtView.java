package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Canvas illustrations for the welcome slides, matching the redesign mockups:
 * 0 = student at desk with lamp, 1 = checklist + stopwatch, 2 = mountain path.
 */
public class WelcomeArtView extends View {
    private final int slideIndex;
    private final ThemeManager tm;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Path path = new Path();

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
        float r = Math.min(w, h) * 0.49f;

        // Soft halo backdrop in brand indigo (like the mockup circle)
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
            ThemeManager.withAlpha(tm.heroStart, !tm.isDark ? 46 : 95),
            ThemeManager.withAlpha(tm.heroEnd, !tm.isDark ? 30 : 70), Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);

        if (slideIndex == 0) drawDeskSlide(c, cx, cy, r);
        else if (slideIndex == 1) drawChecklistSlide(c, cx, cy, r);
        else drawMountainSlide(c, cx, cy, r);
    }

    private float dp(float v) { return UiHelper.dp(getContext(), v); }

    private void fill(int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setShader(null);
    }

    private void roundRect(Canvas c, float l, float t, float rt, float b, float rad, int color) {
        fill(color);
        rf.set(l, t, rt, b);
        c.drawRoundRect(rf, rad, rad, p);
    }

    private void circle(Canvas c, float x, float y, float rad, int color) {
        fill(color);
        c.drawCircle(x, y, rad, p);
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2, float sw, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(sw);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(color);
        c.drawLine(x1, y1, x2, y2, p);
        p.setStrokeCap(Paint.Cap.BUTT);
    }

    private void checkMark(Canvas c, float cx, float cy, float s, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2.6f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        path.reset();
        path.moveTo(cx - s * 0.55f, cy + s * 0.05f);
        path.lineTo(cx - s * 0.08f, cy + s * 0.55f);
        path.lineTo(cx + s * 0.62f, cy - s * 0.45f);
        c.drawPath(path, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeJoin(Paint.Join.MITER);
    }

    private void text(Canvas c, String s, float x, float y, float sizeSp, int color, boolean center) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setTextSize(sp(sizeSp));
        p.setTypeface(Fonts.bold(getContext()));
        p.setTextAlign(center ? Paint.Align.CENTER : Paint.Align.LEFT);
        Paint.FontMetrics fm = p.getFontMetrics();
        c.drawText(s, x, y - (fm.ascent + fm.descent) / 2f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private float sp(float v) {
        return v * getContext().getResources().getDisplayMetrics().scaledDensity;
    }

    // ---------- slide 1: student at desk ----------
    private void drawDeskSlide(Canvas c, float cx, float cy, float r) {
        float deskY = cy + r * 0.42f;
        // sun
        circle(c, cx + r * 0.66f, cy - r * 0.58f, r * 0.17f, tm.btnAmber2);

        // student body (behind book)
        roundRect(c, cx - r * 0.34f, deskY - r * 0.62f, cx + r * 0.34f, deskY + dp(6), r * 0.22f, tm.heroStart);
        // head
        float headR = r * 0.21f, headX = cx, headY = cy - r * 0.24f;
        circle(c, headX, headY, headR, 0xFFE9B48C);
        // hair cap
        fill(0xFF2B2B3A);
        rf.set(headX - headR, headY - headR, headX + headR, headY + headR * 0.25f);
        c.drawArc(rf, 180, 180, true, p);
        // eyes + smile
        circle(c, headX - headR * 0.38f, headY + headR * 0.08f, dp(2.6f), 0xFF2B2B3A);
        circle(c, headX + headR * 0.38f, headY + headR * 0.08f, dp(2.6f), 0xFF2B2B3A);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2.2f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFF2B2B3A);
        rf.set(headX - headR * 0.34f, headY - headR * 0.05f, headX + headR * 0.34f, headY + headR * 0.55f);
        c.drawArc(rf, 25, 130, false, p);
        p.setStrokeCap(Paint.Cap.BUTT);

        // lamp (left): stand + shade + glow
        line(c, cx - r * 0.66f, deskY, cx - r * 0.66f, cy - r * 0.05f, dp(4), tm.txt3);
        line(c, cx - r * 0.66f, cy - r * 0.05f, cx - r * 0.50f, cy - r * 0.30f, dp(4), tm.txt3);
        fill(tm.btnAmber1);
        path.reset();
        path.moveTo(cx - r * 0.62f, cy - r * 0.38f);
        path.lineTo(cx - r * 0.40f, cy - r * 0.22f);
        path.lineTo(cx - r * 0.47f, cy - r * 0.14f);
        path.lineTo(cx - r * 0.57f, cy - r * 0.27f);
        path.close();
        c.drawPath(path, p);
        circle(c, cx - r * 0.49f, cy - r * 0.16f, dp(3.5f), 0xFFFFF3C4);

        // plant (left on desk)
        fill(0xFFF48FB1);
        path.reset();
        path.moveTo(cx - r * 0.78f, deskY - r * 0.10f);
        path.lineTo(cx - r * 0.60f, deskY - r * 0.10f);
        path.lineTo(cx - r * 0.63f, deskY);
        path.lineTo(cx - r * 0.75f, deskY);
        path.close();
        c.drawPath(path, p);
        fill(tm.green);
        rf.set(cx - r * 0.76f, deskY - r * 0.30f, cx - r * 0.66f, deskY - r * 0.12f);
        c.drawOval(rf, p);
        rf.set(cx - r * 0.70f, deskY - r * 0.36f, cx - r * 0.60f, deskY - r * 0.14f);
        c.drawOval(rf, p);

        // open book (center, on desk)
        float bw = r * 0.72f, bh = r * 0.30f, bx = cx - bw / 2f, by = deskY - bh;
        roundRect(c, bx - dp(3), by - dp(2), bx + bw + dp(3), by + bh + dp(4), dp(7), tm.heroEnd);
        roundRect(c, bx, by, bx + bw, by + bh, dp(6), Color.WHITE);
        line(c, cx, by + dp(5), cx, by + bh - dp(4), dp(1.6f), 0xFFD5D9E8);
        roundRect(c, bx + dp(10), by + dp(11), bx + bw * 0.36f, by + dp(16), dp(2.5f), 0xFFB9C0DA);
        roundRect(c, bx + dp(10), by + dp(22), bx + bw * 0.42f, by + dp(27), dp(2.5f), 0xFFD5D9E8);
        roundRect(c, cx + dp(9), by + dp(11), cx + bw * 0.36f, by + dp(16), dp(2.5f), 0xFFB9C0DA);
        roundRect(c, cx + dp(9), by + dp(22), cx + bw * 0.42f, by + dp(27), dp(2.5f), 0xFFD5D9E8);

        // book stack (right on desk)
        float sx = cx + r * 0.52f;
        roundRect(c, sx, deskY - dp(9), sx + r * 0.30f, deskY, dp(3), tm.green);
        roundRect(c, sx + dp(4), deskY - dp(18), sx + r * 0.27f, deskY - dp(9), dp(3), tm.btnAmber2);
        roundRect(c, sx + dp(8), deskY - dp(26), sx + r * 0.23f, deskY - dp(18), dp(3), tm.heroStart);

        // desk
        roundRect(c, cx - r * 0.88f, deskY, cx + r * 0.88f, deskY + dp(9), dp(4.5f), 0xFFB07A45);
        line(c, cx - r * 0.80f, deskY + dp(9), cx - r * 0.80f, deskY + r * 0.20f, dp(6), 0xFF96683A);
        line(c, cx + r * 0.80f, deskY + dp(9), cx + r * 0.80f, deskY + r * 0.20f, dp(6), 0xFF96683A);
    }

    // ---------- slide 2: checklist + stopwatch ----------
    private void drawChecklistSlide(Canvas c, float cx, float cy, float r) {
        float cardW = r * 1.30f, cardH = r * 1.28f;
        float l = cx - cardW / 2f, t = cy - cardH / 2f;
        // paper card
        roundRect(c, l, t, l + cardW, t + cardH, dp(16), tm.isDark ? Color.WHITE : tm.surface);
        // amber clip on top
        roundRect(c, cx - r * 0.20f, t - dp(7), cx + r * 0.20f, t + dp(12), dp(8), tm.btnAmber1);

        int[] dotCols = {tm.green, tm.heroStart, tm.btnAmber2};
        int[] barCols = {0xFFC6CBDE, 0xFFC6CBDE, 0xFFC6CBDE};
        for (int i = 0; i < 3; i++) {
            float y = t + cardH * (0.24f + i * 0.26f);
            circle(c, l + dp(30), y, dp(11), dotCols[i]);
            checkMark(c, l + dp(30), y, dp(11), Color.WHITE);
            roundRect(c, l + dp(56), y - dp(4), l + dp(56) + cardW * 0.52f, y + dp(4), dp(4), barCols[i]);
        }

        // green check badge overlapping top-right
        circle(c, l + cardW - dp(6), t + dp(16), dp(15), tm.green);
        checkMark(c, l + cardW - dp(6), t + dp(16), dp(13), Color.WHITE);

        // stopwatch overlapping bottom-right
        float swx = l + cardW - r * 0.06f, swy = t + cardH - r * 0.10f, swr = r * 0.34f;
        roundRect(c, swx - dp(9), swy - swr - dp(14), swx + dp(9), swy - swr + dp(2), dp(5), tm.btnAmber2);
        circle(c, swx, swy, swr, tm.heroStart);
        circle(c, swx, swy, swr * 0.78f, Color.WHITE);
        // ticks
        for (int i = 0; i < 12; i++) {
            double a = Math.toRadians(i * 30);
            float x1 = (float) (swx + Math.cos(a) * swr * 0.62f);
            float y1 = (float) (swy + Math.sin(a) * swr * 0.62f);
            float x2 = (float) (swx + Math.cos(a) * swr * 0.70f);
            float y2 = (float) (swy + Math.sin(a) * swr * 0.70f);
            line(c, x1, y1, x2, y2, dp(1.6f), 0xFFB9C0DA);
        }
        // hands (about 3 and 12-ish like mockup: up + right-down)
        line(c, swx, swy, swx - swr * 0.06f, swy - swr * 0.52f, dp(4), 0xFF2B2B3A);
        line(c, swx, swy, swx + swr * 0.42f, swy + swr * 0.34f, dp(4), 0xFF2B2B3A);
        circle(c, swx, swy, dp(4), tm.heroStart);
    }

    // ---------- slide 3: mountain path ----------
    private void drawMountainSlide(Canvas c, float cx, float cy, float r) {
        // sun + cloud
        circle(c, cx - r * 0.62f, cy - r * 0.52f, r * 0.14f, tm.btnAmber2);
        roundRect(c, cx - r * 0.86f, cy - r * 0.30f, cx - r * 0.44f, cy - r * 0.20f, dp(9), ThemeManager.withAlpha(tm.brand, 130));

        float baseY = cy + r * 0.52f;
        // back mountain (lighter)
        fill(ThemeManager.withAlpha(tm.heroStart, 150));
        path.reset();
        path.moveTo(cx - r * 0.92f, baseY);
        path.lineTo(cx - r * 0.28f, cy - r * 0.12f);
        path.lineTo(cx + r * 0.28f, baseY);
        path.close();
        c.drawPath(path, p);
        // front mountain (darker)
        fill(tm.heroStart);
        path.reset();
        path.moveTo(cx - r * 0.62f, baseY);
        path.lineTo(cx + r * 0.28f, cy - r * 0.34f);
        path.lineTo(cx + r * 0.95f, baseY);
        path.close();
        c.drawPath(path, p);
        // snow cap
        fill(Color.WHITE);
        float px = cx + r * 0.28f, py = cy - r * 0.34f;
        path.reset();
        path.moveTo(px - r * 0.13f, py + r * 0.15f);
        path.lineTo(px, py);
        path.lineTo(px + r * 0.13f, py + r * 0.15f);
        path.lineTo(px + r * 0.04f, py + r * 0.11f);
        path.lineTo(px - r * 0.03f, py + r * 0.16f);
        path.close();
        c.drawPath(path, p);

        // winding path
        float[][] pts = {
            {cx - r * 0.62f, baseY - r * 0.02f},
            {cx - r * 0.34f, baseY - r * 0.20f},
            {cx - r * 0.08f, baseY - r * 0.16f},
            {cx + r * 0.02f, baseY - r * 0.34f},
            {cx + r * 0.22f, py + r * 0.22f},
        };
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(6));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(tm.btnAmber2);
        path.reset();
        path.moveTo(pts[0][0], pts[0][1]);
        for (int i = 1; i < pts.length; i++) path.lineTo(pts[i][0], pts[i][1]);
        c.drawPath(path, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeJoin(Paint.Join.MITER);
        p.setStyle(Paint.Style.FILL);

        // numbered markers ১ ২ ৩
        String[][] marks = {{"১", "0"}, {"২", "2"}, {"৩", "4"}};
        for (String[] mk : marks) {
            int i = Integer.parseInt(mk[1]);
            float x = pts[i][0], y = pts[i][1];
            circle(c, x, y, r * 0.105f, tm.btnAmber1);
            circle(c, x, y, r * 0.105f, tm.btnAmber1);
            text(c, mk[0], x, y, 13, 0xFF4A3405, true);
        }

        // flag at peak
        float fx = px + r * 0.10f;
        line(c, fx, py + r * 0.05f, fx, py - r * 0.34f, dp(3.5f), Color.WHITE);
        fill(tm.rose);
        path.reset();
        path.moveTo(fx, py - r * 0.34f);
        path.lineTo(fx + r * 0.34f, py - r * 0.27f);
        path.lineTo(fx, py - r * 0.19f);
        path.close();
        c.drawPath(path, p);
    }
}
