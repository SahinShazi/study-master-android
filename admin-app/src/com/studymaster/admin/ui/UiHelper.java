package com.studymaster.admin.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public final class UiHelper {
    public static int dp(Context ctx, float dp) {
        return Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics()));
    }

    public static void buzz(Context ctx, int ms) {
        try {
            Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                v.vibrate(ms);
            }
        } catch (Exception ignored) {}
    }

    public static boolean containsBengali(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0980' && c <= '\u09FF') return true;
        }
        return false;
    }

    public static TextView text(Context ctx, String s, float sp, int color, Typeface tf) {
        TextView tv = new TextView(ctx);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        // CRITICAL: Always use HindSiliguri when string contains Bengali so Outfit never mismatches metrics/clips!
        if (containsBengali(s) && (tf == Fonts.numReg(ctx) || tf == Fonts.numMed(ctx)
            || tf == Fonts.numSemi(ctx) || tf == Fonts.numBold(ctx) || tf == Fonts.numExtra(ctx))) {
            if (tf == Fonts.numReg(ctx)) tf = Fonts.reg(ctx);
            else if (tf == Fonts.numMed(ctx)) tf = Fonts.med(ctx);
            else if (tf == Fonts.numSemi(ctx)) tf = Fonts.semi(ctx);
            else tf = Fonts.bold(ctx);
        }
        if (tf != null) tv.setTypeface(tf);
        // CRITICAL: Keep font padding ON for Bengali vowel signs & descenders ('এক', 'ু', 'ূ', 'ৃ')!
        tv.setIncludeFontPadding(true);
        if (containsBengali(s)) {
            tv.setLineSpacing(dp(ctx, 2), 1.04f);
        }
        return tv;
    }

    public static LinearLayout vBox(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout hBox(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static View spacer(Context ctx, int heightDp) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, heightDp)));
        return v;
    }

    public static View hSpacer(Context ctx, int widthDp) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, widthDp), 1));
        return v;
    }

    public static View divider(Context ctx, int color) {
        View v = new View(ctx);
        v.setBackgroundColor(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 1)));
        return v;
    }

    public static LinearLayout card(Context ctx, ThemeManager tm, int padDp) {
        LinearLayout c = vBox(ctx);
        c.setBackground(tm.roundBorder(tm.surface, tm.line, dp(ctx, 1), dp(ctx, 16)));
        c.setElevation(tm.isDark ? dp(ctx, 1) : dp(ctx, 2.5f));
        int p = dp(ctx, padDp);
        c.setPadding(p, p, p, p);
        return c;
    }

    public static Bitmap loadAssetBitmap(Context ctx, String path) {
        try (InputStream is = ctx.getAssets().open(path)) {
            return BitmapFactory.decodeStream(is);
        } catch (Exception e) {
            return null;
        }
    }

    public static Bitmap decodeBase64Bitmap(String dataUrlOrBase64) {
        if (dataUrlOrBase64 == null || dataUrlOrBase64.isEmpty()) return null;
        try {
            String raw = dataUrlOrBase64;
            int comma = raw.indexOf(',');
            if (raw.startsWith("data:") && comma > 0) raw = raw.substring(comma + 1);
            byte[] bytes = Base64.decode(raw, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    public static Bitmap downloadBitmap(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            try (InputStream is = conn.getInputStream()) {
                return BitmapFactory.decodeStream(is);
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static Bitmap toCircularBitmap(Bitmap src, int sizePx) {
        if (src == null) return null;
        int min = Math.min(src.getWidth(), src.getHeight());
        int x = (src.getWidth() - min) / 2;
        int y = (src.getHeight() - min) / 2;
        Bitmap sq = Bitmap.createBitmap(src, x, y, min, min);
        Bitmap scaled = Bitmap.createScaledBitmap(sq, sizePx, sizePx, true);
        Bitmap out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float r = sizePx / 2f;
        c.drawCircle(r, r, r, p);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        c.drawBitmap(scaled, new Rect(0, 0, sizePx, sizePx), new Rect(0, 0, sizePx, sizePx), p);
        return out;
    }

    public static String compressUriToBase64(Context ctx, Uri uri, int maxDim, int quality) {
        try {
            InputStream is = ctx.getContentResolver().openInputStream(uri);
            Bitmap src = BitmapFactory.decodeStream(is);
            if (is != null) is.close();
            if (src == null) return null;
            int w = src.getWidth(), h = src.getHeight();
            if (w > h) {
                if (w > maxDim) { h = Math.round((float) h * maxDim / w); w = maxDim; }
            } else {
                if (h > maxDim) { w = Math.round((float) w * maxDim / h); h = maxDim; }
            }
            Bitmap scaled = Bitmap.createScaledBitmap(src, Math.max(1, w), Math.max(1, h), true);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, bos);
            return "data:image/jpeg;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }
}
