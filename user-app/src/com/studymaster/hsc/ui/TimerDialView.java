package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.view.View;

public class TimerDialView extends View {
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float ratio = 1f;
    private boolean running = false;
    private int trackColor = Color.parseColor("#27302c");
    private int brandColor = Color.parseColor("#5fc5a4");
    private int blueColor = Color.parseColor("#72a5ff");
    private int lastSize = 0;

    public TimerDialView(Context ctx) {
        super(ctx);
        float stroke = UiHelper.dp(ctx, 8.5f);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(stroke);
        fillPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStrokeWidth(stroke);
        fillPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void applyTheme(ThemeManager tm) {
        trackColor = tm.surface2;
        brandColor = tm.brand;
        blueColor = tm.blue;
        trackPaint.setColor(trackColor);
        lastSize = 0;
        invalidate();
    }

    public void setProgress(float r, boolean isRunning) {
        this.ratio = Math.max(0f, Math.min(1f, r));
        this.running = isRunning;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        int size = Math.min(w, h);
        if (size <= 0) return;

        float cx = w / 2f, cy = h / 2f;
        if (size != lastSize) {
            lastSize = size;
            SweepGradient sg = new SweepGradient(cx, cy,
                new int[] { brandColor, blueColor, brandColor },
                new float[] { 0f, 0.55f, 1f });
            fillPaint.setShader(sg);
            RadialGradient rg = new RadialGradient(cx, cy, size * 0.48f,
                new int[] { ThemeManager.withAlpha(brandColor, 72), Color.TRANSPARENT },
                new float[] { 0.4f, 1f }, Shader.TileMode.CLAMP);
            glowPaint.setShader(rg);
        }

        if (running) {
            canvas.drawCircle(cx, cy, size * 0.48f, glowPaint);
        }

        float pad = UiHelper.dp(getContext(), 16);
        oval.set(cx - size / 2f + pad, cy - size / 2f + pad, cx + size / 2f - pad, cy + size / 2f - pad);
        trackPaint.setColor(trackColor);
        canvas.drawOval(oval, trackPaint);

        canvas.save();
        canvas.rotate(-90f, cx, cy);
        canvas.drawArc(oval, 0f, 360f * ratio, false, fillPaint);
        canvas.restore();
    }
}
