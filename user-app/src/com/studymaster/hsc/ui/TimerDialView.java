package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Thick solid ring dial (mockup): blue in light theme, violet in dark. */
public class TimerDialView extends View {
    private final Paint discPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float ratio = 1f;
    private boolean running = false;
    private ValueAnimator anim;
    private int discColor = Color.WHITE;
    private int trackColor = Color.parseColor("#E7E9F2");
    private int ringColor = Color.parseColor("#2B3FE0");
    private boolean dark = false;

    public TimerDialView(Context ctx) {
        super(ctx);
        float stroke = UiHelper.dp(ctx, 17);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(trackColor);
        fillPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStrokeWidth(stroke);
        fillPaint.setStrokeCap(Paint.Cap.ROUND);
        fillPaint.setColor(ringColor);
        discPaint.setStyle(Paint.Style.FILL);
        discPaint.setColor(discColor);
    }

    public void applyTheme(ThemeManager tm) {
        dark = tm.isDark;
        trackColor = tm.dialTrack;
        ringColor = tm.dialRing;
        discColor = tm.dialBg;
        trackPaint.setColor(trackColor);
        fillPaint.setColor(ringColor);
        discPaint.setColor(discColor);
        invalidate();
    }

    public void setProgress(float r, boolean isRunning) {
        float target = Math.max(0f, Math.min(1f, r));
        this.running = isRunning;
        if (anim != null) anim.cancel();
        if (Math.abs(target - ratio) < 0.0005f) {
            ratio = target;
            invalidate();
            return;
        }
        anim = ValueAnimator.ofFloat(ratio, target);
        anim.setDuration(320);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> {
            ratio = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        int size = Math.min(w, h);
        if (size <= 0) return;

        float cx = w / 2f, cy = h / 2f;
        float stroke = fillPaint.getStrokeWidth();
        float pad = UiHelper.dp(getContext(), 10);
        float radius = size / 2f - pad;

        // Disc inside the ring (white in light theme, transparent in dark)
        if (!dark) {
            discPaint.setColor(discColor);
            canvas.drawCircle(cx, cy, radius - stroke / 2f + 1f, discPaint);
        }

        oval.set(cx - radius, cy - radius, cx + radius, cy + radius);
        trackPaint.setColor(trackColor);
        canvas.drawOval(oval, trackPaint);

        canvas.save();
        canvas.rotate(-90f, cx, cy);
        canvas.drawArc(oval, 0f, 360f * ratio, false, fillPaint);
        canvas.restore();
    }
}
