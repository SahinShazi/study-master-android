package com.studymaster.admin.ui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.Window;

/**
 * Polished Native Material-inspired Design Tokens for BOTH Dark Mode & crisp Light Mode.
 */
public class ThemeManager {
    public boolean isDark = true;

    public int bg, bg2, surface, surface2, line;
    public int txt, txt2, txt3;
    public int brand, brand2, brandSoft, accent, amber, rose, violet, blue;
    public int logoBg, logoBorder;
    public int heat0, heat1, heat2, heat3;
    public int heroStart, heroMid, heroEnd;

    public ThemeManager(String theme) {
        apply(theme);
    }

    public void apply(String theme) {
        isDark = !"light".equals(theme);
        if (isDark) {
            // Refined Deep Forest-Slate Dark Palette
            bg         = Color.parseColor("#0D1211");
            bg2        = Color.parseColor("#121817");
            surface    = Color.parseColor("#19211F");
            surface2   = Color.parseColor("#212C29");
            line       = Color.parseColor("#2D3A36");
            txt        = Color.parseColor("#F1F5F3");
            txt2       = Color.parseColor("#A8B6B0");
            txt3       = Color.parseColor("#778780");
            brand      = Color.parseColor("#34D399");
            brand2     = Color.parseColor("#2DD4BF");
            brandSoft  = Color.parseColor("#2234D399");
            accent     = Color.parseColor("#38BDF8");
            amber      = Color.parseColor("#FBBF24");
            rose       = Color.parseColor("#FB7185");
            violet     = Color.parseColor("#A78BFA");
            blue       = Color.parseColor("#60A5FA");
            logoBg     = Color.parseColor("#FFFFFF");
            logoBorder = Color.parseColor("#33443F");
            heat0      = Color.parseColor("#212C29");
            heat1      = Color.parseColor("#1B5240");
            heat2      = Color.parseColor("#248567");
            heat3      = Color.parseColor("#34D399");
            heroStart  = Color.parseColor("#0D6951");
            heroMid    = Color.parseColor("#166E78");
            heroEnd    = Color.parseColor("#1A3530");
        } else {
            // Crisp, High-Contrast Professional Light Palette (Elevated White Cards on Cool Mist)
            bg         = Color.parseColor("#EBF1EF");
            bg2        = Color.parseColor("#F4F7F6");
            surface    = Color.parseColor("#FFFFFF");
            surface2   = Color.parseColor("#EEF3F1");
            line       = Color.parseColor("#DCE4E1");
            txt        = Color.parseColor("#0F172A");
            txt2       = Color.parseColor("#475569");
            txt3       = Color.parseColor("#7C8B99");
            brand      = Color.parseColor("#0D7A5F");
            brand2     = Color.parseColor("#0F8A8C");
            brandSoft  = Color.parseColor("#160D7A5F");
            accent     = Color.parseColor("#0284C7");
            amber      = Color.parseColor("#B45309");
            rose       = Color.parseColor("#E11D48");
            violet     = Color.parseColor("#6D28D9");
            blue       = Color.parseColor("#2563EB");
            logoBg     = Color.parseColor("#FFFFFF");
            logoBorder = Color.parseColor("#D1DDD8");
            heat0      = Color.parseColor("#E3EAE7");
            heat1      = Color.parseColor("#99DFC7");
            heat2      = Color.parseColor("#34A882");
            heat3      = Color.parseColor("#0D7A5F");
            heroStart  = Color.parseColor("#0B6E56");
            heroMid    = Color.parseColor("#107E87");
            heroEnd    = Color.parseColor("#134E4A");
        }
    }

    public void applySystemBars(Activity activity) {
        Window w = activity.getWindow();
        if (w == null) return;
        w.setStatusBarColor(isDark ? bg2 : surface);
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
