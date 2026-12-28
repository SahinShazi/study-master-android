package com.studymaster.hsc.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.studymaster.hsc.data.SyllabusData;

public class ProgressRingView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float progress = 0f; // 0..100
    private String label = "০%";
    private ValueAnimator anim;
    private final Context ctx;

    public ProgressRingView(Context ctx) {
        super(ctx);
        this.ctx = ctx;
        float stroke = UiHelper.dp(ctx, 10);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(android.graphics.Color.parseColor("#E7E9F2"));

        fillPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStrokeWidth(stroke);
        fillPaint.setStrokeCap(Paint.Cap.ROUND);
        fillPaint.setColor(android.graphics.Color.parseColor("#159947"));

        textPaint.setColor(android.graphics.Color.parseColor("#14213D"));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(UiHelper.dp(ctx, 21));
        textPaint.setTypeface(Fonts.numBold(ctx));
    }

    public void applyTheme(ThemeManager tm) {
        trackPaint.setColor(tm.progressTrack);
        fillPaint.setColor(tm.green);
        textPaint.setColor(tm.txt);
        invalidate();
    }

    public void setPercent(int pct, boolean animate) {
        setGoal(pct, SyllabusData.bn(Math.max(0, Math.min(100, pct))) + "%", animate);
    }

    /** Ring value 0..100 with a free center label (e.g. today's minutes). */
    public void setGoal(int pct, String centerLabel, boolean animate) {
        int clamped = Math.max(0, Math.min(100, pct));
        label = centerLabel;
        if (anim != null) anim.cancel();
        if (animate) {
            anim = ValueAnimator.ofFloat(progress, clamped);
            anim.setDuration(600);
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        } else {
            progress = clamped;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = trackPaint.getStrokeWidth() / 2f + 2f;
        oval.set(pad, pad, getWidth() - pad, getHeight() - pad);
        canvas.drawOval(oval, trackPaint);
        canvas.drawArc(oval, -90f, 360f * (progress / 100f), false, fillPaint);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float cy = getHeight() / 2f - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(label, getWidth() / 2f, cy, textPaint);
    }
}
