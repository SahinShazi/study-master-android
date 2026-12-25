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
 * Crisp DPI-independent custom Canvas illustrations for the 4 Welcome slides.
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
        float r = Math.min(w, h) * 0.44f;

        // Soft glowing circle backdrop
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
            ThemeManager.withAlpha(tm.brand, 60), ThemeManager.withAlpha(tm.blue, 30), Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);

        // Orbit ring
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1.5f));
        p.setColor(ThemeManager.withAlpha(tm.brand, 100));
        c.drawCircle(cx, cy, r * 0.86f, p);

        if (slideIndex == 0) {
            drawHeroSlide(c, cx, cy, r);
        } else if (slideIndex == 1) {
            drawFeaturesSlide(c, cx, cy, r);
        } else if (slideIndex == 2) {
            drawGuideSlide(c, cx, cy, r);
        } else {
            drawAuthorSlide(c, cx, cy, r);
        }
    }

    private void drawHeroSlide(Canvas c, float cx, float cy, float r) {
        // Stylized floating progress card + book emblem
        p.setStyle(Paint.Style.FILL);
        p.setColor(tm.surface);
        rf.set(cx - r * 0.68f, cy - r * 0.50f, cx + r * 0.68f, cy + r * 0.50f);
        c.drawRoundRect(rf, dp(16), dp(16), p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1.5f));
        p.setColor(tm.line);
        c.drawRoundRect(rf, dp(16), dp(16), p);

        // Mini progress ring inside card
        float rcX = cx - r * 0.28f;
        p.setStrokeWidth(dp(6));
        p.setColor(tm.surface2);
        c.drawCircle(rcX, cy, r * 0.24f, p);

        p.setColor(tm.brand);
        p.setStrokeCap(Paint.Cap.ROUND);
        rf.set(rcX - r * 0.24f, cy - r * 0.24f, rcX + r * 0.24f, cy + r * 0.24f);
        c.drawArc(rf, -90, 260, false, p);

        // Mock bars right side
        p.setStyle(Paint.Style.FILL);
        float bx = cx + r * 0.08f;
        float bw = r * 0.46f;
        int[] cols = { tm.brand, tm.blue, tm.amber };
        float[] ratios = { 0.85f, 0.62f, 0.45f };
        for (int i = 0; i < 3; i++) {
            float by = cy - r * 0.22f + i * r * 0.20f;
            p.setColor(tm.surface2);
            rf.set(bx, by, bx + bw, by + dp(7));
            c.drawRoundRect(rf, dp(4), dp(4), p);
            p.setColor(cols[i]);
            rf.set(bx, by, bx + bw * ratios[i], by + dp(7));
            c.drawRoundRect(rf, dp(4), dp(4), p);
        }

        // Floating accent sparkles
        p.setColor(tm.amber);
        c.drawCircle(cx + r * 0.62f, cy - r * 0.62f, dp(5), p);
        p.setColor(tm.brand);
        c.drawCircle(cx - r * 0.66f, cy + r * 0.56f, dp(4), p);
        p.setColor(tm.violet);
        c.drawCircle(cx - r * 0.58f, cy - r * 0.56f, dp(3.5f), p);
    }

    private void drawFeaturesSlide(Canvas c, float cx, float cy, float r) {
        // 3 stacked mini feature bars + weekly chart
        p.setStyle(Paint.Style.FILL);
        float[] barH = { 0.35f, 0.58f, 0.44f, 0.82f, 0.66f, 0.92f, 0.52f };
        float cardW = r * 1.24f, cardH = r * 0.92f;
        rf.set(cx - cardW / 2, cy - cardH / 2, cx + cardW / 2, cy + cardH / 2);
        p.setColor(tm.surface);
        c.drawRoundRect(rf, dp(16), dp(16), p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1.5f));
        p.setColor(tm.line);
        c.drawRoundRect(rf, dp(16), dp(16), p);

        p.setStyle(Paint.Style.FILL);
        float innerW = cardW - dp(28);
        float step = innerW / 7f;
        float baseY = cy + cardH * 0.32f;
        float maxH = cardH * 0.56f;
        for (int i = 0; i < 7; i++) {
            float x = cx - innerW / 2 + i * step + step * 0.2f;
            float bw = step * 0.6f;
            float bh = maxH * barH[i];
            p.setShader(new LinearGradient(0, baseY - bh, 0, baseY, tm.brand, tm.blue, Shader.TileMode.CLAMP));
            rf.set(x, baseY - bh, x + bw, baseY);
            c.drawRoundRect(rf, dp(5), dp(5), p);
        }
        p.setShader(null);
    }

    private void drawGuideSlide(Canvas c, float cx, float cy, float r) {
        // Stylized checklist steps card
        float cardW = r * 1.18f, cardH = r * 1.06f;
        p.setStyle(Paint.Style.FILL);
        rf.set(cx - cardW / 2, cy - cardH / 2, cx + cardW / 2, cy + cardH / 2);
        p.setColor(tm.surface);
        c.drawRoundRect(rf, dp(16), dp(16), p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1.5f));
        p.setColor(tm.line);
        c.drawRoundRect(rf, dp(16), dp(16), p);

        boolean[] checked = { true, true, true, false };
        for (int i = 0; i < 4; i++) {
            float y = cy - cardH * 0.30f + i * cardH * 0.21f;
            float bx = cx - cardW * 0.36f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(checked[i] ? tm.brand : tm.surface2);
            rf.set(bx, y - dp(8), bx + dp(16), y + dp(8));
            c.drawRoundRect(rf, dp(5), dp(5), p);
            if (!checked[i]) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(1.2f));
                p.setColor(tm.line);
                c.drawRoundRect(rf, dp(5), dp(5), p);
            } else {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2f));
                p.setColor(Color.WHITE);
                c.drawLine(bx + dp(4), y, bx + dp(7), y + dp(3), p);
                c.drawLine(bx + dp(7), y + dp(3), bx + dp(12), y - dp(3), p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(checked[i] ? tm.txt2 : tm.surface2);
            rf.set(bx + dp(24), y - dp(4), cx + cardW * (checked[i] ? 0.34f : 0.20f), y + dp(4));
            c.drawRoundRect(rf, dp(4), dp(4), p);
        }
    }

    private void drawAuthorSlide(Canvas c, float cx, float cy, float r) {
        // Author medal / creator crown emblem
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(cx - r * 0.55f, cy - r * 0.55f, cx + r * 0.55f, cy + r * 0.55f,
            Color.parseColor("#12664f"), Color.parseColor("#287986"), Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 0.52f, p);
        p.setShader(null);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(3));
        p.setColor(tm.amber);
        c.drawCircle(cx, cy, r * 0.56f, p);

        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(dp(30));
        p.setTypeface(Fonts.numExtra(getContext()));
        Paint.FontMetrics fm = p.getFontMetrics();
        c.drawText("SS", cx, cy - (fm.ascent + fm.descent) / 2f, p);

        // Decorative corner dots
        p.setColor(tm.amber);
        c.drawCircle(cx + r * 0.60f, cy - r * 0.42f, dp(5), p);
        p.setColor(tm.brand);
        c.drawCircle(cx - r * 0.62f, cy + r * 0.40f, dp(4.5f), p);
    }

    private float dp(float v) {
        return UiHelper.dp(getContext(), v);
    }
}
