package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.SyllabusData;

/** Mockup weekly chart: solid green rounded bars, bare minute values, "আজ" for today. */
public class WeeklyChartView extends View {
    private final long[] secs = new long[7];
    private final String[] labels = new String[7];
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint zeroPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lblPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int green = 0xFF159947;

    public WeeklyChartView(Context ctx) {
        super(ctx);
        valPaint.setTextAlign(Paint.Align.CENTER);
        valPaint.setTextSize(UiHelper.dp(ctx, 11.5f));
        valPaint.setTypeface(Fonts.med(ctx));

        lblPaint.setTextAlign(Paint.Align.CENTER);
        lblPaint.setTextSize(UiHelper.dp(ctx, 11.5f));
        lblPaint.setTypeface(Fonts.med(ctx));
    }

    public void update(AppState state, ThemeManager tm) {
        green = tm.green;
        barPaint.setColor(green);
        zeroPaint.setColor(tm.progressTrack);
        valPaint.setColor(tm.txt2);
        lblPaint.setColor(tm.txt2);

        String today = SyllabusData.todayStr();
        for (int i = 0; i < 7; i++) {
            String d = SyllabusData.dayShift(today, -(6 - i));
            Long v = state.studyLog.get(d);
            secs[i] = v != null ? v : 0L;
            labels[i] = (i == 6) ? "আজ" : SyllabusData.WD[SyllabusData.jsDayOfWeek(d)];
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long maxSec = 3600;
        long maxFound = 0;
        for (long sc : secs) if (sc > maxFound) maxFound = sc;
        if (maxFound > maxSec) maxSec = maxFound;

        float topPad = UiHelper.dp(getContext(), 22);
        float bottomPad = UiHelper.dp(getContext(), 24);
        float chartH = Math.max(10f, h - topPad - bottomPad);
        float colW = w / 7f;
        float barW = Math.min(colW * 0.62f, UiHelper.dp(getContext(), 36));
        float r = UiHelper.dp(getContext(), 8);
        float minBarH = UiHelper.dp(getContext(), 4);

        for (int i = 0; i < 7; i++) {
            float cx = colW * i + colW / 2f;
            float bh = secs[i] > 0 ? Math.max(UiHelper.dp(getContext(), 10), (float) secs[i] / maxSec * chartH) : minBarH;
            float top = topPad + (chartH - bh);
            float bottom = topPad + chartH;
            rect.set(cx - barW / 2f, top, cx + barW / 2f, bottom);
            if (secs[i] > 0) {
                barPaint.setColor(green);
                canvas.drawRoundRect(rect, r, r, barPaint);
                long mins = Math.round(secs[i] / 60.0);
                if (mins > 0 && secs[i] >= 60) {
                    canvas.drawText(SyllabusData.bn(mins), cx, top - UiHelper.dp(getContext(), 6), valPaint);
                }
            } else {
                canvas.drawRoundRect(rect, r, r, zeroPaint);
            }
            if (labels[i] != null) {
                canvas.drawText(labels[i], cx, h - UiHelper.dp(getContext(), 5), lblPaint);
            }
        }
    }
}
