package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.SyllabusData;

public class WeeklyChartView extends View {
    private final long[] secs = new long[7];
    private final String[] labels = new String[7];
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint zeroPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lblPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int brand = 0xFF5FC5A4;
    private int blue = 0xFF72A5FF;

    public WeeklyChartView(Context ctx) {
        super(ctx);
        valPaint.setTextAlign(Paint.Align.CENTER);
        valPaint.setTextSize(UiHelper.dp(ctx, 10.5f));
        valPaint.setTypeface(Fonts.numMed(ctx));

        lblPaint.setTextAlign(Paint.Align.CENTER);
        lblPaint.setTextSize(UiHelper.dp(ctx, 11f));
        lblPaint.setTypeface(Fonts.med(ctx));
    }

    public void update(AppState state, ThemeManager tm) {
        brand = tm.brand;
        blue = tm.blue;
        zeroPaint.setColor(tm.surface2);
        valPaint.setColor(tm.txt2);
        lblPaint.setColor(tm.txt3);

        String today = SyllabusData.todayStr();
        for (int i = 0; i < 7; i++) {
            String d = SyllabusData.dayShift(today, -(6 - i));
            Long v = state.studyLog.get(d);
            secs[i] = v != null ? v : 0L;
            labels[i] = SyllabusData.WD[SyllabusData.jsDayOfWeek(d)];
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long maxSec = 3600;
        for (long s : secs) if (s > maxSec) maxSec = s;

        float topPad = UiHelper.dp(getContext(), 20);
        float bottomPad = UiHelper.dp(getContext(), 22);
        float chartH = Math.max(10f, h - topPad - bottomPad);
        float colW = w / 7f;
        float barW = Math.min(colW * 0.54f, UiHelper.dp(getContext(), 28));
        float r = UiHelper.dp(getContext(), 6);
        float minBarH = UiHelper.dp(getContext(), 4);

        for (int i = 0; i < 7; i++) {
            float cx = colW * i + colW / 2f;
            float bh = secs[i] > 0 ? Math.max(minBarH, (float) secs[i] / maxSec * chartH) : minBarH;
            float top = topPad + (chartH - bh);
            float bottom = topPad + chartH;
            rect.set(cx - barW / 2f, top, cx + barW / 2f, bottom);
            if (secs[i] > 0) {
                barPaint.setShader(new LinearGradient(0, top, 0, bottom, brand, blue, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, r, r, barPaint);
                long mins = Math.round(secs[i] / 60.0);
                if (mins > 0) {
                    canvas.drawText(SyllabusData.bn(mins) + "ম", cx, top - UiHelper.dp(getContext(), 5), valPaint);
                }
            } else {
                canvas.drawRoundRect(rect, r, r, zeroPaint);
            }
            if (labels[i] != null) {
                canvas.drawText(labels[i], cx, h - UiHelper.dp(getContext(), 4), lblPaint);
            }
        }
    }
}
