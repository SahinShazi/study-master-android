package com.studymaster.admin.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared mockup components for the redesigned admin panel. */
public final class UiKit {
    private UiKit() {}

    public static int tileBg(ThemeManager tm, String kind) {
        if ("amber".equals(kind)) return tm.tileAmberBg;
        if ("green".equals(kind)) return tm.tileGreenBg;
        if ("rose".equals(kind)) return tm.isDark ? Color.parseColor("#3A2440") : Color.parseColor("#FDE3EC");
        return tm.tileIndigoBg;
    }

    public static int tileIcon(ThemeManager tm, String kind) {
        if ("amber".equals(kind)) return tm.tileAmberIcon;
        if ("green".equals(kind)) return tm.tileGreenIcon;
        if ("rose".equals(kind)) return tm.rose;
        return tm.tileIndigoIcon;
    }

    public static TextView iconTile(Context ctx, ThemeManager tm, String kind, String icon, float iconSp, int sizeDp) {
        TextView tv = Icons.view(ctx, icon, iconSp, tileIcon(tm, kind));
        tv.setBackground(tm.round(tileBg(tm, kind), UiHelper.dp(ctx, sizeDp * 0.32f)));
        tv.setLayoutParams(UiHelper.lp(UiHelper.dp(ctx, sizeDp), UiHelper.dp(ctx, sizeDp)));
        return tv;
    }

    public static LinearLayout cardBox(Context ctx, ThemeManager tm, int padDp) {
        LinearLayout c = UiHelper.vBox(ctx);
        c.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
        c.setClipToOutline(true);
        c.setClipChildren(false);
        int p = UiHelper.dp(ctx, padDp);
        c.setPadding(p, p, p, p);
        return c;
    }

    public static TextView sectionTitle(Context ctx, ThemeManager tm, String text) {
        TextView tv = UiHelper.text(ctx, text, 17, tm.txt, Fonts.bold(ctx));
        tv.setPadding(UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 10));
        return tv;
    }

    public static LinearLayout screenHeader(Context ctx, ThemeManager tm, String title, String sub) {
        LinearLayout h = UiHelper.vBox(ctx);
        h.addView(UiHelper.text(ctx, title, 26, tm.txt, Fonts.bold(ctx)));
        if (sub != null && !sub.isEmpty()) {
            h.addView(UiHelper.spacer(ctx, 3));
            h.addView(UiHelper.text(ctx, sub, 13, tm.txt2, Fonts.reg(ctx)));
        }
        return h;
    }

    public static LinearLayout rowCard(Context ctx, ThemeManager tm, String kind, String icon,
                                       String title, String sub, String right) {
        LinearLayout row = UiHelper.hBox(ctx);
        row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
        row.setClipToOutline(true);
        row.setClipChildren(false);
        int px = UiHelper.dp(ctx, 14);
        row.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        row.addView(iconTile(ctx, tm, kind, icon, 19, 48));
        row.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(UiHelper.text(ctx, title, 15.5f, tm.txt, Fonts.bold(ctx)));
        if (sub != null && !sub.isEmpty()) {
            col.addView(UiHelper.spacer(ctx, 2));
            col.addView(UiHelper.text(ctx, sub, 12, tm.txt2, Fonts.reg(ctx)));
        }
        row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if ("chevron".equals(right)) {
            row.addView(Icons.view(ctx, "chevron-right", 14, tm.txt));
        } else if ("plus".equals(right)) {
            row.addView(Icons.view(ctx, "plus", 17, tm.txt));
        }
        pressScale(row);
        return row;
    }

    public static LinearLayout amberButton(Context ctx, ThemeManager tm, String label) {
        return amberButtonIcon(ctx, tm, label, "play");
    }

    public static LinearLayout amberButtonIcon(Context ctx, ThemeManager tm, String label, String icon) {
        LinearLayout b = UiHelper.hBox(ctx);
        b.setGravity(Gravity.CENTER);
        b.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 16)));
        b.setClipToOutline(true);
        b.addView(Icons.view(ctx, icon, 15, tm.onAmber));
        b.addView(UiHelper.hSpacer(ctx, 8));
        b.addView(UiHelper.text(ctx, label, 15.5f, tm.onAmber, Fonts.bold(ctx)));
        pressScale(b);
        return b;
    }

    /** Full-width amber publish button used across control pages. */
    public static LinearLayout publishButton(Context ctx, ThemeManager tm) {
        LinearLayout b = amberButtonIcon(ctx, tm, "সব পরিবর্তন Firebase-এ পাবলিশ করুন", "cloud-arrow-up");
        b.setLayoutParams(UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 52)));
        return b;
    }

    public static LinearLayout progressBar(Context ctx, ThemeManager tm, float pct01) {
        float p = Math.max(0f, Math.min(1f, pct01));
        LinearLayout track = UiHelper.hBox(ctx);
        track.setBackground(tm.round(tm.progressTrack, UiHelper.dp(ctx, 99)));
        int h = UiHelper.dp(ctx, 8);
        if (p > 0f) {
            View fill = new View(ctx);
            fill.setBackground(tm.round(tm.green, UiHelper.dp(ctx, 99)));
            track.addView(fill, UiHelper.lp(0, h, p * 100f));
        }
        View rest = new View(ctx);
        track.addView(rest, UiHelper.lp(0, h, Math.max(0.01f, (1f - p) * 100f)));
        return track;
    }

    public static TextView chip(Context ctx, ThemeManager tm, String label, boolean on) {
        TextView c = UiHelper.text(ctx, label, 13.5f, on ? tm.chipOnTxt : tm.txt, on ? Fonts.bold(ctx) : Fonts.med(ctx));
        c.setBackground(on ? tm.round(tm.chipOnBg, UiHelper.dp(ctx, 99))
            : tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 99)));
        c.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 9));
        c.setSingleLine(true);
        pressScale(c);
        return c;
    }

    private static final String TAG_THUMB = "uikit_switch_thumb";

    public static FrameLayout switchUi(Context ctx, ThemeManager tm, boolean on) {
        FrameLayout f = new FrameLayout(ctx);
        int w = UiHelper.dp(ctx, 48), h = UiHelper.dp(ctx, 28);
        f.setLayoutParams(UiHelper.lp(w, h));
        View thumb = new View(ctx);
        thumb.setTag(TAG_THUMB);
        thumb.setBackground(tm.circle(Color.WHITE, 0, 0));
        thumb.setElevation(UiHelper.dp(ctx, 2));
        int ts = UiHelper.dp(ctx, 21);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ts, ts, Gravity.CENTER_VERTICAL | Gravity.START);
        lp.leftMargin = UiHelper.dp(ctx, 3.5f);
        thumb.setLayoutParams(lp);
        f.addView(thumb);
        setSwitchUi(f, tm, on);
        return f;
    }

    public static void setSwitchUi(FrameLayout f, ThemeManager tm, boolean on) {
        Context ctx = f.getContext();
        f.setBackground(tm.round(on ? tm.green : tm.progressTrack, UiHelper.dp(ctx, 99)));
        View thumb = f.findViewWithTag(TAG_THUMB);
        if (thumb != null) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) thumb.getLayoutParams();
            lp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
            lp.leftMargin = UiHelper.dp(ctx, 3.5f);
            lp.rightMargin = 0;
            thumb.setLayoutParams(lp);
            float travel = UiHelper.dp(ctx, 20);
            thumb.animate().translationX(on ? travel : 0f).setDuration(180)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
    }

    public static void pressScale(View v) {
        if (v == null) return;
        v.setOnTouchListener((view, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.965f).scaleY(0.965f).setDuration(90).start();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(170)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }
            return false;
        });
    }

    public static void applyEnterAnimations(View container) {
        if (!(container instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup vg = (android.view.ViewGroup) container;
        int idx = 0;
        for (int i = 0; i < vg.getChildCount(); i++) {
            View child = vg.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            enterAnim(child, Math.min(idx, 8) * 35);
            idx++;
            if (child instanceof android.view.ViewGroup) {
                android.view.ViewGroup inner = (android.view.ViewGroup) child;
                for (int j = 0; j < inner.getChildCount(); j++) {
                    View gc = inner.getChildAt(j);
                    if (gc.getVisibility() != View.VISIBLE) continue;
                    enterAnim(gc, Math.min(idx, 12) * 22);
                    idx++;
                }
            }
        }
    }

    public static void enterAnim(View v, int delayMs) {
        if (v == null) return;
        v.setAlpha(0f);
        v.setTranslationY(UiHelper.dp(v.getContext(), 10));
        v.animate().alpha(1f).translationY(0f)
            .setStartDelay(delayMs).setDuration(320)
            .setInterpolator(new android.view.animation.DecelerateInterpolator())
            .start();
    }
}
