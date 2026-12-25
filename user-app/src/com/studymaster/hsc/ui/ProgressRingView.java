package com.studymaster.hsc.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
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

    public ProgressRingView(Context ctx) {
        super(ctx);
        float stroke = UiHelper.dp(ctx, 8);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(Color.argb(46, 255, 255, 255));

        fillPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStrokeWidth(stroke);
        fillPaint.setStrokeCap(Paint.Cap.ROUND);
        fillPaint.setColor(Color.parseColor("#b99aff"));

        textPaint.setColor(Color.WHITE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(UiHelper.dp(ctx, 19));
        textPaint.setTypeface(Fonts.numBold(ctx));
    }

    public void setPercent(int pct, boolean animate) {
        int clamped = Math.max(0, Math.min(100, pct));
        label = SyllabusData.bn(clamped) + "%";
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
