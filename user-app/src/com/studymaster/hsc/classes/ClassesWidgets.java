package com.studymaster.hsc.classes;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ClassesWidgets {

    public static class BarChart extends View {
        public List<Long> values = new ArrayList<>();
        public List<String> labels = new ArrayList<>();
        public boolean dark = false;
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint todayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public BarChart(Context c) {
            super(c);
            barPaint.setColor(0xFF2563EB);
            todayPaint.setColor(0xFFF59E0B);
            emptyPaint.setColor(0xFFE4EAF6);
            textPaint.setColor(0xFF64748F);
            textPaint.setTextAlign(Paint.Align.CENTER);
            gridPaint.setColor(0xFFE9EEF9);
            gridPaint.setStrokeWidth(2);
        }
        public void setDark(boolean d) {
            dark = d;
            emptyPaint.setColor(d ? 0xFF26315E : 0xFFE4EAF6);
            textPaint.setColor(d ? 0xFF9AA8CE : 0xFF64748F);
            gridPaint.setColor(d ? 0xFF26315E : 0xFFE9EEF9);
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (values.isEmpty()) return;
            float w = getWidth(), h = getHeight();
            float labelH = 46, padB = labelH, top = 18;
            float chartH = h - padB - top;
            long max = 1;
            for (Long v : values) if (v > max) max = v;
            float slot = w / Math.max(1, values.size());
            float barW = Math.min(slot * 0.55f, 44);
            textPaint.setTextSize(Math.min(30, slot * 0.38f));
            canvas.drawLine(0, top + chartH, w, top + chartH, gridPaint);
            for (int i = 0; i < values.size(); i++) {
                float x = slot * i + (slot - barW) / 2f;
                long v = values.get(i);
                Paint p = (i == values.size() - 1) ? todayPaint : barPaint;
                if (v <= 0) {
                    // visible placeholder stub so an empty chart still reads as a chart
                    float stubH = Math.min(16, chartH * 0.08f);
                    RectF r = new RectF(x, top + chartH - stubH, x + barW, top + chartH);
                    canvas.drawRoundRect(r, 8, 8, emptyPaint);
                } else {
                    float bh = chartH * (v / (float) max);
                    bh = Math.max(bh, 12);
                    RectF r = new RectF(x, top + chartH - bh, x + barW, top + chartH);
                    canvas.drawRoundRect(r, 10, 10, p);
                }
                String lab = i < labels.size() ? labels.get(i) : "";
                canvas.drawText(lab, x + barW / 2f, top + chartH + 38, textPaint);
            }
        }
    }

    public static class Ring extends View {
        public int percent = 0;
        public boolean dark = false;
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Ring(Context c) {
            super(c);
            track.setStyle(Paint.Style.STROKE); fg.setStyle(Paint.Style.STROKE);
            track.setColor(Color.parseColor("#E4EAF6")); fg.setColor(Color.parseColor("#2563EB"));
            track.setStrokeCap(Paint.Cap.ROUND); fg.setStrokeCap(Paint.Cap.ROUND);
            tp.setTextAlign(Paint.Align.CENTER); tp.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        }
        public void setDark(boolean d) { dark = d; track.setColor(d ? Color.parseColor("#26315E") : Color.parseColor("#E4EAF6")); invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float stroke = Math.min(getWidth(), getHeight()) * 0.11f;
            track.setStrokeWidth(stroke); fg.setStrokeWidth(stroke);
            RectF r = new RectF(stroke, stroke, getWidth() - stroke, getHeight() - stroke);
            canvas.drawArc(r, 210, 300, false, track);
            canvas.drawArc(r, 210, 300 * percent / 100f, false, fg);
            tp.setTextSize(getWidth() * 0.24f);
            tp.setColor(dark ? Color.WHITE : Color.parseColor("#0B1533"));
            canvas.drawText(percent + "%", getWidth() / 2f, getHeight() / 2f + tp.getTextSize() * 0.35f, tp);
        }
    }

    // ---- YouTube thumbnails (plain HttpURLConnection, memory cache) ----
    private static final Map<String, android.graphics.Bitmap> CACHE = new HashMap<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void loadThumb(final ImageView target, final String videoId) {
        if (videoId == null || videoId.isEmpty()) return;
        android.graphics.Bitmap cached = CACHE.get(videoId);
        if (cached != null) { target.setImageBitmap(cached); return; }
        target.setTag(videoId);
        new Thread(() -> {
            try {
                URL u = new URL("https://i.ytimg.com/vi/" + videoId + "/hqdefault.jpg");
                HttpURLConnection conn = (HttpURLConnection) u.openConnection();
                conn.setConnectTimeout(8000); conn.setReadTimeout(8000);
                conn.setRequestProperty("User-Agent", "StudyFlow");
                InputStream in = conn.getInputStream();
                final android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeStream(in);
                in.close(); conn.disconnect();
                if (bmp != null) {
                    CACHE.put(videoId, bmp);
                    MAIN.post(() -> {
                        if (videoId.equals(target.getTag())) target.setImageBitmap(bmp);
                    });
                }
            } catch (Exception ignored) {}
        }).start();
    }
}
