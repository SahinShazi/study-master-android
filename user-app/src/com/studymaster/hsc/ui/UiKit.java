package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.SyllabusData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Shared mockup components + data helpers for all redesigned screens. */
public final class UiKit {
    private UiKit() {}

    public static final String[] STEP_ORDER = {"theory", "notes", "mcq", "cq", "rev1", "rev2"};

    public static String stepShortLabel(String key) {
        switch (key) {
            case "theory": return "থিওরি";
            case "notes": return "নোট";
            case "mcq": return "MCQ";
            case "cq": return "CQ";
            case "rev1": return "অনুশীলন";
            case "rev2": return "রিভিশন";
            default: return key;
        }
    }

    // ---------- colors per tile kind ----------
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

    // ---------- containers ----------
    public static LinearLayout cardBox(Context ctx, ThemeManager tm, int padDp) {
        LinearLayout c = UiHelper.vBox(ctx);
        c.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
        c.setClipToOutline(true);
        c.setElevation(0);
        int p = UiHelper.dp(ctx, padDp);
        c.setPadding(p, p, p, p);
        return c;
    }

    public static LinearLayout heroBox(Context ctx, ThemeManager tm) {
        LinearLayout c = UiHelper.vBox(ctx);
        c.setBackground(tm.heroBg(UiHelper.dp(ctx, 24)));
        c.setClipToOutline(true);
        c.setElevation(0);
        int px = UiHelper.dp(ctx, 20);
        c.setPadding(px, UiHelper.dp(ctx, 18), px, UiHelper.dp(ctx, 20));
        return c;
    }

    /** Smooth staggered fade+rising entrance for a container's rows/cards (2 levels deep). */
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

    public static TextView sectionTitle(Context ctx, ThemeManager tm, String text) {
        TextView tv = UiHelper.text(ctx, text, 17, tm.txt, Fonts.bold(ctx));
        tv.setPadding(UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 10));
        return tv;
    }

    public static LinearLayout screenHeader(Context ctx, ThemeManager tm, String title, String sub) {
        LinearLayout h = UiHelper.vBox(ctx);
        h.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        h.setClipChildren(false);
        h.setClipToPadding(false);
        h.setPadding(0, 0, 0, UiHelper.dp(ctx, 2));
        TextView titleView = UiHelper.text(ctx, title, 26, tm.txt, Fonts.bold(ctx));
        titleView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        h.addView(titleView);
        if (sub != null && !sub.isEmpty()) {
            h.addView(UiHelper.spacer(ctx, 4));
            TextView subView = UiHelper.text(ctx, sub, 13, tm.txt2, Fonts.reg(ctx));
            subView.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            subView.setPadding(0, UiHelper.dp(ctx, 2), 0, UiHelper.dp(ctx, 4));
            // Bengali glyphs (Hind Siliguri) can exceed the measured line box;
            // extra min-height keeps descenders from being clipped/overlapped.
            subView.setMinHeight(Math.round(13 * ctx.getResources().getDisplayMetrics().scaledDensity * 1.85f));
            h.addView(subView);
        }
        return h;
    }

    /** Standard list row: [tile] Title/sub ... chevron|plus (mockup). */
    public static LinearLayout rowCard(Context ctx, ThemeManager tm, String kind, String icon,
                                       String title, String sub, String right) {
        LinearLayout row = UiHelper.hBox(ctx);
        row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
        row.setClipToOutline(true);
        row.setElevation(0);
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
        LinearLayout b = UiHelper.hBox(ctx);
        b.setGravity(Gravity.CENTER);
        b.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 16)));
        b.setClipToOutline(true);
        b.setElevation(0);
        b.addView(Icons.view(ctx, "play", 14, tm.onAmber));
        b.addView(UiHelper.hSpacer(ctx, 8));
        b.addView(UiHelper.text(ctx, label, 15.5f, tm.onAmber, Fonts.bold(ctx)));
        pressScale(b);
        return b;
    }

    /** Green progress bar; pct01 in 0..1. Weighted fill, no measuring needed. */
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

    // ---------- switch ----------
    private static final String TAG_THUMB = "uikit_switch_thumb";

    public static FrameLayout switchUi(Context ctx, ThemeManager tm, boolean on) {
        FrameLayout f = new FrameLayout(ctx);
        int w = UiHelper.dp(ctx, 48), h = UiHelper.dp(ctx, 28);
        f.setLayoutParams(UiHelper.lp(w, h));
        View thumb = new View(ctx);
        thumb.setTag(TAG_THUMB);
        thumb.setBackground(tm.circle(Color.WHITE, 0, 0));
        thumb.setElevation(0);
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

    // ---------- avatar ----------
    public static ImageView avatar(Context ctx, String photoUrl, int sizeDp) {
        ImageView iv = new ImageView(ctx);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int px = UiHelper.dp(ctx, sizeDp);
        iv.setLayoutParams(UiHelper.lp(px, px));
        Bitmap fallback = UiHelper.loadAssetBitmap(ctx, "images/default-avatar.png");
        if (fallback != null) iv.setImageBitmap(UiHelper.toCircularBitmap(fallback, px));
        if (photoUrl != null && !photoUrl.isEmpty()) {
            if (photoUrl.startsWith("data:")) {
                Bitmap b = UiHelper.decodeBase64Bitmap(photoUrl);
                if (b != null) iv.setImageBitmap(UiHelper.toCircularBitmap(b, px));
            } else if (photoUrl.startsWith("http")) {
                new Thread(() -> {
                    Bitmap b = UiHelper.downloadBitmap(photoUrl);
                    if (b != null) iv.post(() -> iv.setImageBitmap(UiHelper.toCircularBitmap(b, px)));
                }).start();
            }
        }
        return iv;
    }

    // ---------- text/data helpers ----------
    /** "বাংলা ১ম পত্র" -> "বাংলা"; "তথ্য ও যোগাযোগ প্রযুক্তি" stays. */
    public static String baseSubject(String subject) {
        if (subject == null) return "";
        int p = subject.indexOf(" পত্র");
        if (p > 0) {
            String pre = subject.substring(0, p);
            int sp = pre.lastIndexOf(' ');
            if (sp > 0) {
                String tok = pre.substring(sp + 1);
                if (tok.matches(".*[0-9০-৯].*") || "প্রথম".equals(tok) || "দ্বিতীয়".equals(tok)) {
                    return pre.substring(0, sp);
                }
            }
            return pre;
        }
        return subject;
    }

    public static String chapterShortName(String name) {
        if (name == null) return "";
        return name.replaceFirst("^অধ্যায়\\s*[0-9০-৯]+\\s*:\\s*", "")
                   .replaceFirst("^অধ্যায়\\s*[0-9০-৯]+\\s*:\\s*", "").trim();
    }

    public static int chapterPos(SyllabusData.Subject sub, SyllabusData.Chapter c) {
        if (sub == null || c == null) return 1;
        int i = sub.chapters.indexOf(c);
        return i >= 0 ? i + 1 : 1;
    }

    public static String chapterDisplay(SyllabusData.Subject sub, SyllabusData.Chapter c) {
        return SyllabusData.bn(chapterPos(sub, c)) + ". " + chapterShortName(c.name);
    }

    public static int subjectDoneCount(AppState s, SyllabusData.Subject sub) {
        int n = 0;
        for (SyllabusData.Chapter c : sub.chapters) if (s.prog(c.id).isDone()) n++;
        return n;
    }

    public static int subjectPct(AppState s, SyllabusData.Subject sub) {
        if (sub.chapters.isEmpty()) return 0;
        int steps = 0;
        for (SyllabusData.Chapter c : sub.chapters) steps += s.prog(c.id).stepsDone();
        return Math.round(steps * 100f / (sub.chapters.size() * 6f));
    }

    public static List<SyllabusData.Chapter> dueChapters(AppHost host) {
        List<SyllabusData.Chapter> out = new ArrayList<>();
        AppState s = host.state();
        for (SyllabusData.Subject sub : host.activeSyllabus()) {
            for (SyllabusData.Chapter c : sub.chapters) {
                if (s.isFinalRevDue(c.id)) out.add(c);
            }
        }
        Collections.sort(out, new Comparator<SyllabusData.Chapter>() {
            @Override public int compare(SyllabusData.Chapter a, SyllabusData.Chapter b) {
                String da = s.prog(a.id).dates.get("rev1");
                String db = s.prog(b.id).dates.get("rev1");
                if (da == null) da = "";
                if (db == null) db = "";
                return da.compareTo(db);
            }
        });
        return out;
    }

    /** Next chapter to study: first revision-due, else first in-progress, else first untouched. */
    public static SyllabusData.Chapter nextStudyChapter(AppHost host) {
        List<SyllabusData.Chapter> due = dueChapters(host);
        if (!due.isEmpty()) return due.get(0);
        AppState s = host.state();
        SyllabusData.Chapter firstUntouched = null;
        for (SyllabusData.Subject sub : host.activeSyllabus()) {
            for (SyllabusData.Chapter c : sub.chapters) {
                int d = s.prog(c.id).stepsDone();
                if (d > 0 && d < 6) return c;
                if (d == 0 && firstUntouched == null) firstUntouched = c;
            }
        }
        return firstUntouched;
    }

    public static SyllabusData.Subject subjectOf(AppHost host, SyllabusData.Chapter c) {
        for (SyllabusData.Subject sub : host.activeSyllabus()) {
            if (sub.id.equals(c.subId)) return sub;
        }
        return null;
    }

    public static String greeting() {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (h >= 5 && h < 12) return "শুভ সকাল";
        if (h >= 12 && h < 16) return "শুভ দুপুর";
        if (h >= 16 && h < 18) return "শুভ বিকেল";
        if (h >= 18 && h < 20) return "শুভ সন্ধ্যা";
        return "শুভ রাত";
    }

    /** Subtle press-down scale feedback for buttons/rows/chips (click still works). */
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

    private static final String[] BN_MONTHS = {
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    };

    /** "2028-07-01" -> "০১ জুলাই ২০২৮" */
    public static String formatBnDate(String iso) {
        try {
            String[] p = iso.split("-");
            int y = Integer.parseInt(p[0]);
            int m = Integer.parseInt(p[1]);
            int d = Integer.parseInt(p[2]);
            return SyllabusData.bn(String.format(Locale.US, "%02d", d)) + " "
                + BN_MONTHS[Math.max(0, Math.min(11, m - 1))] + " " + SyllabusData.bn(y);
        } catch (Exception e) {
            return SyllabusData.bn(iso == null ? "" : iso);
        }
    }

    /** ("সন্ধ্যা ৭টা" style) for a 24h time. */
    public static String bnTimeOfDay(int hour24, int minute) {
        String part;
        if (hour24 < 4 || hour24 >= 20) part = "রাত";
        else if (hour24 < 12) part = "সকাল";
        else if (hour24 < 16) part = "দুপুর";
        else if (hour24 < 19) part = "বিকেল";
        else part = "সন্ধ্যা";
        int h12 = hour24 % 12;
        if (h12 == 0) h12 = 12;
        if (minute == 0) return part + " " + SyllabusData.bn(h12) + "টা";
        return part + " " + SyllabusData.bn(h12) + ":" + SyllabusData.bn(String.format(Locale.US, "%02d", minute));
    }

    /** "১ ঘণ্টা ৪৮ মিনিট" / "২৫ মিনিট" / "৪০ সেকেন্ড" */
    public static String bnDuration(long sec) {
        if (sec <= 0) return "০ মিনিট";
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        if (h > 0 && m > 0) return SyllabusData.bn(h) + " ঘণ্টা " + SyllabusData.bn(m) + " মিনিট";
        if (h > 0) return SyllabusData.bn(h) + " ঘণ্টা";
        if (m > 0) return SyllabusData.bn(m) + " মিনিট";
        return SyllabusData.bn(s) + " সেকেন্ড";
    }

    /** Bengali MM:SS for clocks. */
    public static String bnClock(int totalSec) {
        int s = Math.max(0, totalSec);
        return SyllabusData.bn(String.format(Locale.US, "%02d:%02d", s / 60, s % 60));
    }
}
