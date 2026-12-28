package com.studymaster.hsc.ui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.Window;

/**
 * Design tokens matched exactly to the Study Master mockup screens
 * (white + dark themes): indigo hero, amber CTA, green progress,
 * navy text on lavender-white / deep-navy backgrounds.
 */
public class ThemeManager {
    public boolean isDark = true;

    public int bg, bg2, surface, surface2, line;
    public int txt, txt2, txt3;
    public int brand, brand2, brandSoft, accent, amber, rose, violet, blue;
    public int logoBg, logoBorder;
    public int heat0, heat1, heat2, heat3;
    public int heroStart, heroMid, heroEnd;
    // Mockup tokens
    public int green, navActive, btnAmber1, btnAmber2, onAmber;
    public int dialRing, dialTrack, dialBg, chipOnBg, chipOnTxt;
    public int tileAmberBg, tileAmberIcon, tileIndigoBg, tileIndigoIcon;
    public int tileGreenBg, tileGreenIcon, progressTrack;

    public ThemeManager(String theme) {
        apply(theme);
    }

    public void apply(String theme) {
        isDark = !"light".equals(theme);
        heroStart = Color.parseColor("#5E4FDD");
        heroMid   = Color.parseColor("#4C44C9");
        heroEnd   = Color.parseColor("#3D39AC");
        btnAmber1 = Color.parseColor("#FFD968");
        btnAmber2 = Color.parseColor("#F5B93F");
        onAmber   = Color.parseColor("#14213D");
        if (isDark) {
            bg         = Color.parseColor("#191C42");
            bg2        = Color.parseColor("#141736");
            surface    = Color.parseColor("#21264C");
            surface2   = Color.parseColor("#262C55");
            line       = Color.parseColor("#2F3560");
            txt        = Color.parseColor("#F4F5FF");
            txt2       = Color.parseColor("#A9B0D3");
            txt3       = Color.parseColor("#7E87AD");
            brand      = Color.parseColor("#A78BFA");
            brand2     = Color.parseColor("#818CF8");
            brandSoft  = Color.parseColor("#1E2A2F5E");
            accent     = Color.parseColor("#60A5FA");
            amber      = Color.parseColor("#FBBF24");
            rose       = Color.parseColor("#FB7185");
            violet     = Color.parseColor("#A78BFA");
            blue       = Color.parseColor("#818CF8");
            logoBg     = Color.parseColor("#FFFFFF");
            logoBorder = Color.parseColor("#2F3560");
            heat0      = Color.parseColor("#262C55");
            heat1      = Color.parseColor("#175C38");
            heat2      = Color.parseColor("#1E7A46");
            heat3      = Color.parseColor("#22B45E");
            green      = Color.parseColor("#2BD47E");
            navActive  = Color.parseColor("#FBBF24");
            dialRing   = Color.parseColor("#7C6CFF");
            dialTrack  = Color.parseColor("#2A3060");
            dialBg     = Color.parseColor("#141736");
            chipOnBg   = Color.parseColor("#F4F5FF");
            chipOnTxt  = Color.parseColor("#14213D");
            tileAmberBg   = Color.parseColor("#2E2C55");
            tileAmberIcon = Color.parseColor("#FBBF24");
            tileIndigoBg   = Color.parseColor("#2A2F5E");
            tileIndigoIcon = Color.parseColor("#A5B4FC");
            tileGreenBg   = Color.parseColor("#173A30");
            tileGreenIcon = Color.parseColor("#34D399");
            progressTrack = Color.parseColor("#2A3060");
        } else {
            bg         = Color.parseColor("#F5F6FB");
            bg2        = Color.parseColor("#F5F6FB");
            surface    = Color.parseColor("#FFFFFF");
            surface2   = Color.parseColor("#EDEFF6");
            line       = Color.parseColor("#E4E7F1");
            txt        = Color.parseColor("#14213D");
            txt2       = Color.parseColor("#5D6B8C");
            txt3       = Color.parseColor("#8B94AB");
            brand      = Color.parseColor("#2B3FE0");
            brand2     = Color.parseColor("#4F46E5");
            brandSoft  = Color.parseColor("#E3E7FF");
            accent     = Color.parseColor("#2563EB");
            amber      = Color.parseColor("#B45309");
            rose       = Color.parseColor("#E11D48");
            violet     = Color.parseColor("#6D28D9");
            blue       = Color.parseColor("#2B3FE0");
            logoBg     = Color.parseColor("#FFFFFF");
            logoBorder = Color.parseColor("#E4E7F1");
            heat0      = Color.parseColor("#E9EBF3");
            heat1      = Color.parseColor("#A8DDB9");
            heat2      = Color.parseColor("#3FA66A");
            heat3      = Color.parseColor("#159947");
            green      = Color.parseColor("#159947");
            navActive  = Color.parseColor("#2B3FE0");
            dialRing   = Color.parseColor("#2B3FE0");
            dialTrack  = Color.parseColor("#E7E9F2");
            dialBg     = Color.parseColor("#FFFFFF");
            chipOnBg   = Color.parseColor("#14213D");
            chipOnTxt  = Color.parseColor("#FFFFFF");
            tileAmberBg   = Color.parseColor("#FEF0C7");
            tileAmberIcon = Color.parseColor("#8F6108");
            tileIndigoBg   = Color.parseColor("#E6E9FF");
            tileIndigoIcon = Color.parseColor("#3543D8");
            tileGreenBg   = Color.parseColor("#DCF3E3");
            tileGreenIcon = Color.parseColor("#15803D");
            progressTrack = Color.parseColor("#E7E9F2");
        }
    }

    public void applySystemBars(Activity activity) {
        Window w = activity.getWindow();
        if (w == null) return;
        w.setStatusBarColor(isDark ? bg2 : bg);
        w.setNavigationBarColor(surface);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            View decor = w.getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (!isDark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!isDark) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    /** Full-screen background: subtle vertical gradient of the mockups. */
    public GradientDrawable bgDrawable() {
        GradientDrawable d = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            isDark ? new int[] { Color.parseColor("#21254F"), Color.parseColor("#10122B") }
                   : new int[] { Color.parseColor("#F6F7FC"), Color.parseColor("#EEF0F7") }
        );
        return d;
    }

    public GradientDrawable amberBtnBg(float radiusPx) {
        GradientDrawable d = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { btnAmber1, btnAmber2 }
        );
        d.setCornerRadius(radiusPx);
        return d;
    }

    public GradientDrawable round(int fill, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public GradientDrawable roundBorder(int fill, int strokeColor, int strokePx, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setStroke(strokePx, strokeColor);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public GradientDrawable dashedBorder(int fill, int strokeColor, int strokePx, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setStroke(strokePx, strokeColor, strokePx * 2.2f, strokePx * 1.8f);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public GradientDrawable heroBg(float radiusPx) {
        GradientDrawable d = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] { heroStart, heroMid, heroEnd }
        );
        d.setCornerRadius(radiusPx);
        return d;
    }

    public GradientDrawable gradientBtn(int c1, int c2, float radiusPx) {
        GradientDrawable d = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] { c1, c2 }
        );
        d.setCornerRadius(radiusPx);
        return d;
    }

    public GradientDrawable circle(int fill, int strokeColor, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        if (strokePx > 0) d.setStroke(strokePx, strokeColor);
        return d;
    }

    public static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
