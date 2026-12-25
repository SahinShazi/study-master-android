package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.SyllabusData;

public class HeatmapView extends View {
    private final int[] levels = new int[28];
    private final Paint cellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int[] palette = new int[4];

    public HeatmapView(Context ctx) {
        super(ctx);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(UiHelper.dp(ctx, 1));
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(UiHelper.dp(ctx, 2f));
    }

    public void update(AppState state, ThemeManager tm) {
        palette = new int[] { tm.heat0, tm.heat1, tm.heat2, tm.heat3 };
        borderPaint.setColor(tm.line);
        ringPaint.setColor(tm.accent);
        String today = SyllabusData.todayStr();
        for (int i = 0; i < 28; i++) {
            String d = SyllabusData.dayShift(today, -(27 - i));
            long sec = state.studyLog.containsKey(d) ? state.studyLog.get(d) : 0L;
            int v = Math.round(sec / 900f);
            levels[i] = v >= 4 ? 3 : v >= 2 ? 2 : v > 0 ? 1 : 0;
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int cols = 14, rows = 2;
        float gap = UiHelper.dp(getContext(), 5);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float pad = UiHelper.dp(getContext(), 2);
        float cw = (w - pad * 2 - gap * (cols - 1)) / cols;
        float ch = Math.min(cw, (h - pad * 2 - gap * (rows - 1)) / rows);
        float r = UiHelper.dp(getContext(), 4);
        for (int i = 0; i < 28; i++) {
            int row = i / cols;
            int col = i % cols;
            float x = pad + col * (cw + gap);
            float y = pad + row * (ch + gap);
            rect.set(x, y, x + cw, y + ch);
            cellPaint.setColor(palette[levels[i]]);
            canvas.drawRoundRect(rect, r, r, cellPaint);
            canvas.drawRoundRect(rect, r, r, borderPaint);
            if (i == 27) {
                canvas.drawRoundRect(rect, r, r, ringPaint);
            }
        }
    }
}
