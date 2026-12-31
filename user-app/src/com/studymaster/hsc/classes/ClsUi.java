package com.studymaster.hsc.classes;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.studymaster.hsc.R;
import com.studymaster.hsc.ui.Fonts;

import java.util.List;

public class ClsUi {
    public interface Cb { void run(); }
    public interface PickCb { void pick(int index, String value); }

    public static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    public static GradientDrawable roundBg(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }
    public static GradientDrawable roundStroke(int fill, int stroke, float radiusDp, Context c) {
        GradientDrawable g = roundBg(fill, radiusDp, c);
        g.setStroke(dp(c, 1), stroke);
        return g;
    }
    public static GradientDrawable gradBlue(float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF5E4FDD, 0xFF3D39AC});
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }
    public static GradientDrawable gradThumb(Context c) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{0xFF3D39AC, 0xFF4F46E5, 0xFF818CF8});
        g.setCornerRadius(dp(c, 14));
        return g;
    }

    private static void elevate(View v, Context c, float dpElevation) {
        if (Build.VERSION.SDK_INT >= 26) {
            v.setElevation(dp(c, dpElevation));
            // default outline provider follows the background shape — correct per-view radius
        }
    }

    public static TextView txt(Context c, String text, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        try { t.setTypeface(bold ? Fonts.bold(c) : Fonts.reg(c)); } catch (Exception ignored) {}
        return t;
    }

    public static LinearLayout card(Context c, ClsTheme th) { return card(c, th, 20); }
    public static LinearLayout card(Context c, ClsTheme th, float radius) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(roundStroke(th.card, th.dark ? th.border : 0xFFE7EDFA, radius, c));
        int p = dp(c, 18);
        l.setPadding(p, dp(c, 16), p, dp(c, 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(c, 14));
        l.setLayoutParams(lp);
        return l;
    }

    public static void pressAnim(final View v) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
            } else if (ev.getAction() == android.view.MotionEvent.ACTION_UP
                    || ev.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
            }
            return false;
        });
    }

    private static TextView baseBtn(Context c, String text, int color, int textColor, float size) {
        TextView b = txt(c, text, size, textColor, true);
        pressAnim(b);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        b.setClickable(true);
        return b;
    }

    public static TextView primaryBtn(Context c, String text) {
        TextView b = baseBtn(c, text, ClsTheme.BLUE, Color.WHITE, 16);
        b.setBackground(gradBlue(16, c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 54));
        lp.setMargins(0, dp(c, 8), 0, dp(c, 8));
        b.setLayoutParams(lp);
        return b;
    }

    public static TextView ghostBtn(Context c, ClsTheme th, String text) {
        TextView b = baseBtn(c, text, th.card, th.text, 15);
        b.setBackground(roundStroke(th.card, th.border, 16, c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 52));
        lp.setMargins(0, dp(c, 8), 0, dp(c, 8));
        b.setLayoutParams(lp);
        return b;
    }

    public static TextView redBtn(Context c, String text) {
        TextView b = baseBtn(c, text, 0xFFE11D48, Color.WHITE, 16);
        b.setBackground(roundBg(0xFFE11D48, 16, c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 54));
        lp.setMargins(0, dp(c, 8), 0, dp(c, 8));
        b.setLayoutParams(lp);
        return b;
    }

    public static TextView fab(Context c, String text) {
        TextView b = txt(c, text, 15, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(gradBlue(26, c));
        b.setPadding(dp(c, 20), dp(c, 13), dp(c, 20), dp(c, 13));
        b.setClickable(true);
        pressAnim(b);
        return b;
    }

    public static EditText input(Context c, ClsTheme th, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(th.sub);
        e.setTextColor(th.text);
        e.setTextSize(15);
        e.setSingleLine(true);
        int fill = th.dark ? th.cardAlt : Color.WHITE;
        e.setBackground(roundStroke(fill, th.border, 14, c));
        e.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        e.setMinHeight(dp(c, 54));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(c, 14));
        e.setLayoutParams(lp);
        return e;
    }

    public static EditText areaInput(Context c, ClsTheme th, String hint, int lines) {
        EditText e = input(c, th, hint);
        e.setSingleLine(false);
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setMinLines(lines);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        return e;
    }

    /** Search field: rounded box with leading magnifier icon. Returns a container; EditText is its child (get via container tag). */
    public static LinearLayout searchBox(Context c, ClsTheme th, String hint, EditText outHolder) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int fill = th.dark ? th.cardAlt : Color.WHITE;
        row.setBackground(roundStroke(fill, th.border, 16, c));
        row.setPadding(dp(c, 14), 0, dp(c, 8), 0);
        ImageView ic = ClsUi.icon(c, R.drawable.ic_search, th.sub, 21);
        row.addView(ic);
        outHolder.setHint(hint);
        outHolder.setHintTextColor(th.sub);
        outHolder.setTextColor(th.text);
        outHolder.setTextSize(15);
        outHolder.setSingleLine(true);
        outHolder.setBackground(null);
        outHolder.setPadding(dp(c, 8), dp(c, 14), dp(c, 6), dp(c, 14));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        outHolder.setLayoutParams(elp);
        row.addView(outHolder);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(c, 14));
        row.setLayoutParams(lp);
        row.setTag(outHolder);
        return row;
    }

    public static TextView label(Context c, ClsTheme th, String text) {
        TextView t = txt(c, text, 13, th.sub, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, 2), 0, dp(c, 7));
        t.setLayoutParams(lp);
        return t;
    }

    public static TextView chip(Context c, ClsTheme th, String text, boolean selected) {
        TextView t = txt(c, text, 13, selected ? Color.WHITE : th.sub, selected);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setMinHeight(dp(c, 44));
        t.setPadding(dp(c, 16), dp(c, 7), dp(c, 16), dp(c, 7));
        if (selected) {
            t.setBackground(gradBlue(14, c));
        } else {
            t.setBackground(roundStroke(th.chipBg, th.border, 14, c));
        }
        t.setClickable(true);
        pressAnim(t);
        return t;
    }

    public static HorizontalScrollView hScroll(Context c, View child) {
        HorizontalScrollView sv = new HorizontalScrollView(c);
        sv.setHorizontalScrollBarEnabled(false);
        sv.setClipChildren(false);
        sv.setPadding(0, dp(c, 6), 0, dp(c, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 60));
        lp.setMargins(0, dp(c, 10), -ClsUi.dp(c, 18), ClsUi.dp(c, 10));
        sv.setLayoutParams(lp);
        if (child instanceof LinearLayout) {
            child.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        sv.addView(child);
        return sv;
    }

    public static ImageView icon(Context c, int resId, int tint, int sizeDp) {
        ImageView v = new ImageView(c);
        v.setImageResource(resId);
        v.setColorFilter(tint);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp));
        v.setLayoutParams(lp);
        return v;
    }

    /** Gradient rounded-square tile holding a white vector icon, or a colored soft tile with a letter. */
    public static View iconTile(Context c, int resId, int sizeDp) {
        FrameLayout box = new FrameLayout(c);
        box.setBackground(gradBlue(14, c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp));
        lp.setMargins(0, 0, dp(c, 14), 0);
        box.setLayoutParams(lp);
        ImageView iv = new ImageView(c);
        iv.setImageResource(resId);
        iv.setColorFilter(Color.WHITE);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(c, sizeDp * 0.52f), dp(c, sizeDp * 0.52f));
        ilp.gravity = Gravity.CENTER;
        iv.setLayoutParams(ilp);
        box.addView(iv);
        return box;
    }

    /** Soft tinted tile with a tinted vector icon — used for settings rows. */
    public static View softIconTile(Context c, int resId, int tint, int sizeDp) {
        FrameLayout box = new FrameLayout(c);
        int soft = (tint & 0x00FFFFFF) | 0x20000000;
        box.setBackground(roundBg(soft, 14, c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp));
        lp.setMargins(0, 0, dp(c, 14), 0);
        box.setLayoutParams(lp);
        ImageView iv = new ImageView(c);
        iv.setImageResource(resId);
        iv.setColorFilter(tint);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(c, sizeDp * 0.52f), dp(c, sizeDp * 0.52f));
        ilp.gravity = Gravity.CENTER;
        iv.setLayoutParams(ilp);
        box.addView(iv);
        return box;
    }

    public static TextView avatarSq(Context c, String letter, int color, int sizeDp) {
        TextView t = txt(c, letter, sizeDp > 48 ? 19 : 17, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(color == ClsTheme.BLUE ? gradBlue(15, c) : roundBg(color, 15, c));
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return t;
    }

    /** Centered empty state: soft circle icon + title + subtitle. */
    public static LinearLayout emptyState(Context c, ClsTheme th, int iconRes, String title, String sub) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(ClsUi.dp(c, 12), ClsUi.dp(c, 18), ClsUi.dp(c, 12), ClsUi.dp(c, 6));
        FrameLayout.LayoutParams wrapLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        col.setLayoutParams(wrapLp);
        FrameLayout circ = new FrameLayout(c);
        circ.setBackground(ClsUi.roundBg(th.dark ? 0xFF1E3A8A : 0xFFDBEAFE, 36, c));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ClsUi.dp(c, 76), ClsUi.dp(c, 76));
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        clp.setMargins(0, 0, 0, ClsUi.dp(c, 14));
        circ.setLayoutParams(clp);
        ImageView iv = new ImageView(c);
        iv.setImageResource(iconRes);
        iv.setColorFilter(ClsTheme.BLUE);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(ClsUi.dp(c, 34), ClsUi.dp(c, 34));
        ilp.gravity = Gravity.CENTER;
        iv.setLayoutParams(ilp);
        circ.addView(iv);
        col.addView(circ);
        TextView t1 = ClsUi.txt(c, title, 17, th.text, true);
        t1.setGravity(Gravity.CENTER);
        col.addView(t1);
        if (sub != null && !sub.isEmpty()) {
            TextView t2 = ClsUi.txt(c, sub, 13, th.sub, false);
            t2.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(ClsUi.dp(c, 16), ClsUi.dp(c, 5), ClsUi.dp(c, 16), 0);
            t2.setLayoutParams(lp);
            col.addView(t2);
        }
        return col;
    }

    public static View progressBar(Context c, ClsTheme th, int percent, int heightDp) {
        return progressBar(c, th, percent, heightDp, ClsTheme.BLUE);
    }

    public static View progressBar(Context c, ClsTheme th, int percent, int heightDp, int fillColor) {
        LinearLayout f = new LinearLayout(c);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setBackground(roundBg(th.track, heightDp / 2f, c));
        f.setClipChildren(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, heightDp));
        lp.setMargins(0, dp(c, 7), 0, dp(c, 2));
        f.setLayoutParams(lp);
        int pc = Math.max(0, Math.min(100, percent));
        float r = dp(c, heightDp / 2f);
        if (pc > 0) {
            View fill = new View(c);
            GradientDrawable g;
            if (fillColor == ClsTheme.BLUE) {
                g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF5E4FDD, 0xFF3D39AC});
            } else {
                g = new GradientDrawable();
                g.setColor(fillColor);
            }
            if (pc >= 100) g.setCornerRadius(r);
            else g.setCornerRadii(new float[]{r, r, 0, 0, 0, 0, r, r});
            fill.setBackground(g);
            fill.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, pc));
            f.addView(fill);
        }
        if (pc < 100) {
            View rest = new View(c);
            rest.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 100 - pc));
            f.addView(rest);
        }
        return f;
    }

    public static LinearLayout hRow(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        l.setLayoutParams(lp);
        return l;
    }
    public static View spacer(Context c, int wDp, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, wDp), dp(c, hDp)));
        return v;
    }
    public static View hSpacerWeight(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    public static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }

    public static Dialog bottomSheet(Context c, ClsTheme th, View content) {
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackground(roundBg(th.card, 26, c));
        int p = dp(c, 22);
        wrap.setPadding(p, dp(c, 12), p, dp(c, 22));
        View handle = new View(c);
        handle.setBackground(roundBg(th.track, 4, c));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(c, 44), dp(c, 5));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.setMargins(0, 0, 0, dp(c, 16));
        handle.setLayoutParams(hp);
        wrap.addView(handle);
        wrap.addView(content);
        d.setContentView(wrap);
        Window w = d.getWindow();
        if (w != null) {
            try { w.setWindowAnimations(R.style.SheetAnimation); } catch (Exception ignored) {}
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setGravity(Gravity.BOTTOM);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            w.setAttributes(lp);
        }
        return d;
    }

    public static Dialog confirmDelete(Context c, ClsTheme th, String title, String message,
                                       String confirmText, String cancelText, final Cb onConfirm) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(txt(c, title, 20, th.text, true));
        TextView msg = txt(c, message, 14, th.sub, false);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.setMargins(0, dp(c, 10), 0, dp(c, 16));
        msg.setLayoutParams(mp);
        col.addView(msg);
        TextView del = redBtn(c, confirmText);
        TextView keep = ghostBtn(c, th, cancelText);
        col.addView(del); col.addView(keep);
        final Dialog d = bottomSheet(c, th, col);
        del.setOnClickListener(v -> { d.dismiss(); if (onConfirm != null) onConfirm.run(); });
        keep.setOnClickListener(v -> d.dismiss());
        d.show();
        return d;
    }

    public static void picker(Context c, ClsTheme th, String title, final List<String> options, final PickCb cb) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(txt(c, title, 19, th.text, true));
        ScrollView sv = new ScrollView(c);
        LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, 12), 0, 0);
        list.setLayoutParams(lp);
        final Dialog d = bottomSheet(c, th, col);
        for (int i = 0; i < options.size(); i++) {
            final int idx = i;
            TextView row = txt(c, options.get(i), 15, th.text, false);
            row.setPadding(dp(c, 4), dp(c, 14), dp(c, 4), dp(c, 14));
            row.setClickable(true);
            list.addView(row);
            if (i < options.size() - 1) {
                View div = new View(c);
                div.setBackgroundColor(th.border);
                div.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1)));
                list.addView(div);
            }
            row.setOnClickListener(v -> { d.dismiss(); if (cb != null) cb.pick(idx, options.get(idx)); });
        }
        sv.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 340));
        slp.setMargins(0, dp(c, 6), 0, 0);
        sv.setLayoutParams(slp);
        col.addView(sv);
        d.show();
    }

    public static TextView pickerField(Context c, ClsTheme th, String value) {
        TextView t = txt(c, value + "  ▾", 15, th.text, false);
        t.setPadding(dp(c, 16), dp(c, 15), dp(c, 16), dp(c, 15));
        int fill = th.dark ? th.cardAlt : Color.WHITE;
        t.setBackground(roundStroke(fill, th.border, 14, c));
        t.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(c, 14));
        t.setLayoutParams(lp);
        return t;
    }



    /** Colored rounded tile with a FontAwesome glyph (or fallback letter). Caller sets margins if needed. */


    public static void staggerIn(ViewGroup parent, Context c) {
        if (parent == null) return;
        int n = parent.getChildCount();
        for (int i = 0; i < n; i++) {
            View ch = parent.getChildAt(i);
            if (ch == null || ch.getVisibility() != View.VISIBLE) continue;
            ch.setAlpha(0f);
            ch.setTranslationY(dp(c, 14));
            ch.animate().alpha(1f).translationY(0f)
                    .setStartDelay(i * 35L).setDuration(260).start();
        }
    }

    public static void setInputTypePassword(EditText e) {
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    }
}
