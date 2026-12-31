package com.studymaster.hsc.ui;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.RoutineManager;
import com.studymaster.hsc.data.SyllabusData;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** "আজ" tab — mockup home + plan / exams / attendance sub-screens. */
public class DashboardTab {
    private static final int MODE_HOME = 0, MODE_PLAN = 1, MODE_EXAMS = 2, MODE_ATTEND = 3;

    private final Context ctx;
    private final AppHost host;
    private final FrameLayout shellBox;
    private final LinearLayout fixedHeader;
    private final TextView headerTitle;
    private final TextView headerSub;
    private final FrameLayout headerAvatarWrap;
    private final ScrollView scroll;
    private final LinearLayout root;
    private int mode = MODE_HOME;

    public DashboardTab(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        // Overlay pattern: scroll fills the whole area (content padded below the
        // header), fixed header is the LAST child with elevation so it always
        // draws on top; its background fades to transparent at the bottom edge
        // so there is no visible band against the page gradient.
        this.shellBox = new FrameLayout(ctx);
        shellBox.setClipChildren(true);
        ThemeManager tm0 = host.theme();

        this.scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipChildren(true);
        scroll.setClipToPadding(true);
        scroll.setVerticalFadingEdgeEnabled(false);
        this.root = UiHelper.vBox(ctx);
        root.setClipChildren(false);
        root.setClipToPadding(false);
        int pad = UiHelper.dp(ctx, 16);
        root.setPadding(pad, UiHelper.dp(ctx, 104), pad, UiHelper.dp(ctx, 96));
        scroll.addView(root);
        shellBox.addView(scroll, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        this.fixedHeader = UiHelper.hBox(ctx);
        fixedHeader.setElevation(UiHelper.dp(ctx, 6));
        fixedHeader.setClipChildren(false);
        int hp = UiHelper.dp(ctx, 16);
        fixedHeader.setPadding(hp, UiHelper.dp(ctx, 14), hp, UiHelper.dp(ctx, 26));
        LinearLayout hCol = UiHelper.vBox(ctx);
        this.headerTitle = UiHelper.text(ctx, "", 25, tm0.txt, Fonts.bold(ctx));
        hCol.addView(headerTitle);
        hCol.addView(UiHelper.spacer(ctx, 3));
        this.headerSub = UiHelper.text(ctx, "", 13, tm0.txt2, Fonts.reg(ctx));
        hCol.addView(headerSub);
        fixedHeader.addView(hCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        this.headerAvatarWrap = new FrameLayout(ctx);
        int avs = UiHelper.dp(ctx, 42);
        headerAvatarWrap.setLayoutParams(UiHelper.lp(avs, avs));
        headerAvatarWrap.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.goTab(4); });
        fixedHeader.addView(headerAvatarWrap);
        shellBox.addView(fixedHeader, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        headerHandler.postDelayed(headerTicker, 60000);
    }

    private android.graphics.drawable.GradientDrawable headerScrim(ThemeManager tm) {
        int top = tm.isDark ? Color.parseColor("#21254F") : Color.parseColor("#F6F7FC");
        // Fully opaque over the greeting text; fade only in the last ~20%
        // (bottom runway below the text) so scrolled content never ghosts
        // through the header, and resting content sits below the fade zone.
        return new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { top, top, top, top, top, Color.TRANSPARENT });
    }

    public View view() { return shellBox; }

    private final android.os.Handler headerHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable headerTicker = new Runnable() {
        @Override public void run() {
            updateHeader();
            headerHandler.postDelayed(this, 60000);
        }
    };

    private void updateHeader() {
        ThemeManager tm = host.theme();
        fixedHeader.setBackground(headerScrim(tm));
        fixedHeader.setElevation(UiHelper.dp(ctx, 6));
        AppState s = host.state();
        String first = host.profile() != null && host.profile().firstName != null && !host.profile().firstName.isEmpty()
            ? host.profile().firstName
            : (host.profile() != null && host.profile().fullName != null && !host.profile().fullName.isEmpty()
                ? host.profile().fullName.split("\\s+")[0] : "শিক্ষার্থী");
        headerTitle.setText(UiKit.greeting() + ", " + first);
        headerTitle.setTextColor(tm.txt);
        int daysLeft = SyllabusData.daysBetween(SyllabusData.todayStr(), s.targetDate);
        headerSub.setText(daysLeft > 0 ? "পরীক্ষার বাকি " + SyllabusData.bn(daysLeft) + " দিন"
            : (daysLeft == 0 ? "আজ পরীক্ষা!" : "পরীক্ষার তারিখ পার হয়েছে"));
        headerSub.setTextColor(tm.txt2);
        headerSub.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); openExams(); });
        headerAvatarWrap.removeAllViews();
        android.widget.ImageView av = UiKit.avatar(ctx, host.profile() != null ? host.profile().photoUrl : "", 42);
        av.setLayoutParams(new FrameLayout.LayoutParams(
            UiHelper.dp(ctx, 42), UiHelper.dp(ctx, 42), Gravity.CENTER));
        headerAvatarWrap.addView(av);
    }

    public void resetToHome() { mode = MODE_HOME; render(); }
    public void openPlan() { mode = MODE_PLAN; render(); scroll.scrollTo(0, 0); }
    public void openExams() { mode = MODE_EXAMS; render(); scroll.scrollTo(0, 0); }
    public void openAttendance() { mode = MODE_ATTEND; render(); scroll.scrollTo(0, 0); }

    public boolean handleBack() {
        if (mode != MODE_HOME) { mode = MODE_HOME; render(); return true; }
        return false;
    }

    public void render() {
        updateHeader();
        root.removeAllViews();
        ThemeManager tm = host.theme();
        scroll.setBackground(tm.bgDrawable());
        switch (mode) {
            case MODE_PLAN: renderPlan(tm); break;
            case MODE_EXAMS: renderExams(tm); break;
            case MODE_ATTEND: renderAttendance(tm); break;
            default: renderHome(tm); break;
        }
        UiKit.applyEnterAnimations(root);
    }

    // ================= HOME =================
    private void renderHome(ThemeManager tm) {
        AppState s = host.state();
        List<SyllabusData.Subject> syllabus = host.activeSyllabus();
        int totalChaps = host.totalChapters();
        int doneChaps = 0, stepsDoneAll = 0;
        for (SyllabusData.Subject sub : syllabus) {
            for (SyllabusData.Chapter c : sub.chapters) {
                AppState.ChapterProgress p = s.prog(c.id);
                stepsDoneAll += p.stepsDone();
                if (p.isDone()) doneChaps++;
            }
        }
        int pctSteps = host.totalSteps() > 0 ? Math.round(stepsDoneAll * 100f / host.totalSteps()) : 0;

        // Hero: next chapter to study / revise
        SyllabusData.Chapter next = UiKit.nextStudyChapter(host);
        boolean isDue = next != null && s.isFinalRevDue(next.id);
        LinearLayout hero = UiKit.heroBox(ctx, tm);
        hero.addView(UiHelper.text(ctx, "এখন এটা পড়ুন", 12.5f, Color.argb(215, 255, 255, 255), Fonts.reg(ctx)));
        hero.addView(UiHelper.spacer(ctx, 5));
        String heroTitle;
        String heroDesc;
        if (next == null) {
            heroTitle = "সব অধ্যায় শেষ!";
            heroDesc = "এখন শুধু রিভিশন আর মডেল টেস্ট করুন।";
        } else {
            SyllabusData.Subject nSub = UiKit.subjectOf(host, next);
            int leftSteps = 6 - s.prog(next.id).stepsDone();
            heroTitle = UiKit.chapterShortName(next.name) + (isDue ? " রিভিশন দিন" : " পড়ুন");
            heroDesc = (nSub != null ? nSub.subject : next.subject) + ", অধ্যায় "
                + SyllabusData.bn(UiKit.chapterPos(nSub, next)) + "। "
                + (leftSteps <= 0 ? "অধ্যায়টি পুরো শেষ।"
                    : leftSteps == 1 ? "আর মাত্র ১টি ধাপ দিলেই অধ্যায়টি পুরো শেষ।"
                    : "আর " + SyllabusData.bn(leftSteps) + "টি ধাপ দিলেই অধ্যায়টি পুরো শেষ।");
        }
        hero.addView(UiHelper.text(ctx, heroTitle, 21, Color.WHITE, Fonts.bold(ctx)));
        hero.addView(UiHelper.spacer(ctx, 6));
        hero.addView(UiHelper.text(ctx, heroDesc, 13.5f, Color.argb(215, 255, 255, 255), Fonts.reg(ctx)));
        hero.addView(UiHelper.spacer(ctx, 14));
        LinearLayout heroBtn = UiKit.amberButton(ctx, tm, next == null ? "রিভিশন শুরু করুন" : "২৫ মিনিট পড়া শুরু করুন");
        heroBtn.setOnClickListener(v -> {
            UiHelper.buzz(ctx, 8);
            if (next == null) host.openScreen("revision");
            else host.startStudyWith(next.id, 25);
        });
        hero.addView(heroBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 52)));
        root.addView(hero);
        root.addView(UiHelper.spacer(ctx, 14));

        // Onboarding reminder (only until academic setup is done/skipped)
        if (s.academic == null || (!s.academic.onboarded && !s.academic.skipped)) {
            LinearLayout ob = UiKit.rowCard(ctx, tm, "indigo", "graduation-cap",
                "নিজের শ্রেণি ও সাবজেক্ট সেট করুন", "ষষ্ঠ শ্রেণি থেকে HSC পর্যন্ত NCTB সিলেবাস", "chevron");
            ob.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openOnboardingWizard(); });
            root.addView(ob);
            root.addView(UiHelper.spacer(ctx, 12));
        }

        // Today's goal ring card -> today's plan
        int goalMins = s.dailyGoalMinutes > 0 ? s.dailyGoalMinutes : 120;
        int todayMins = (int) Math.round(s.todayStudySeconds() / 60.0);
        int remain = Math.max(0, goalMins - todayMins);
        int goalPct = goalMins > 0 ? Math.min(100, Math.round(todayMins * 100f / goalMins)) : 0;
        LinearLayout goalCard = UiKit.cardBox(ctx, tm, 16);
        LinearLayout goalRow = UiHelper.hBox(ctx);
        ProgressRingView ring = new ProgressRingView(ctx);
        ring.applyTheme(tm);
        ring.setGoal(goalPct, SyllabusData.bn(todayMins), true);
        int rs = UiHelper.dp(ctx, 92);
        goalRow.addView(ring, UiHelper.lp(rs, rs));
        goalRow.addView(UiHelper.hSpacer(ctx, 16));
        LinearLayout gCol = UiHelper.vBox(ctx);
        gCol.addView(UiHelper.text(ctx,
            remain > 0 ? "আর মাত্র " + SyllabusData.bn(remain) + " মিনিট!" : "আজকের লক্ষ্য পূরণ!",
            16.5f, tm.txt, Fonts.bold(ctx)));
        gCol.addView(UiHelper.spacer(ctx, 5));
        String goalSub;
        if (remain <= 0) goalSub = "আজকের " + SyllabusData.bn(goalMins) + " মিনিটের লক্ষ্য পূরণ হয়েছে";
        else if (goalPct >= 80) goalSub = "আজকের " + SyllabusData.bn(goalMins) + " মিনিটের লক্ষ্য প্রায় পূরণ";
        else goalSub = "আজকের " + SyllabusData.bn(goalMins) + " মিনিটের লক্ষ্যে " + SyllabusData.bn(todayMins) + " মিনিট পড়েছেন";
        gCol.addView(UiHelper.text(ctx, goalSub, 12.5f, tm.txt2, Fonts.reg(ctx)));
        goalRow.addView(gCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        goalCard.addView(goalRow);
        goalCard.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); openPlan(); });
        root.addView(goalCard);
        root.addView(UiHelper.spacer(ctx, 12));

        // Streak week card
        LinearLayout streakCard = UiKit.cardBox(ctx, tm, 16);
        LinearLayout stHead = UiHelper.hBox(ctx);
        boolean todayStudied = s.todayStudySeconds() > 0;
        stHead.addView(UiHelper.text(ctx, "পড়ার ধারা: " + SyllabusData.bn(s.streak) + " দিন", 15, tm.txt, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stHead.addView(UiHelper.text(ctx,
            todayStudied ? "ধারা চলছে" : "কালও পড়লে " + SyllabusData.bn(s.streak + 1) + " দিন",
            12, tm.txt2, Fonts.reg(ctx)));
        streakCard.addView(stHead);
        streakCard.addView(UiHelper.spacer(ctx, 12));
        LinearLayout cells = UiHelper.hBox(ctx);
        String today = SyllabusData.todayStr();
        for (int i = 6; i >= 0; i--) {
            String d = SyllabusData.dayShift(today, -i);
            Long sec = s.studyLog.get(d);
            boolean studied = sec != null && sec > 0;
            boolean isToday = i == 0;
            LinearLayout col = UiHelper.vBox(ctx);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout cell = UiHelper.vBox(ctx);
            cell.setGravity(Gravity.CENTER);
            cell.setBackground(tm.round(studied ? tm.green : (isToday ? tm.heat1 : tm.heat0), UiHelper.dp(ctx, 12)));
            if (studied && isToday) cell.addView(Icons.view(ctx, "fire", 16, Color.WHITE));
            else if (studied) cell.addView(Icons.view(ctx, "check", 14, Color.WHITE));
            col.addView(cell, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 42)));
            col.addView(UiHelper.spacer(ctx, 5));
            TextView lbl = UiHelper.text(ctx, isToday ? "আজ" : SyllabusData.WD[SyllabusData.jsDayOfWeek(d)], 10.5f, tm.txt2, Fonts.med(ctx));
            lbl.setGravity(Gravity.CENTER);
            col.addView(lbl);
            cells.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            if (i > 0) cells.addView(UiHelper.hSpacer(ctx, 7));
        }
        streakCard.addView(cells);
        root.addView(streakCard);

        // "আজ আরও যা আছে"
        root.addView(UiKit.sectionTitle(ctx, tm, "আজ আরও যা আছে"));

        List<SyllabusData.Chapter> due = UiKit.dueChapters(host);
        LinearLayout revRow = UiKit.rowCard(ctx, tm, "amber", "rotate-left",
            due.isEmpty() ? "রিভিশন বাকি নেই" : "রিভিশন বাকি " + SyllabusData.bn(due.size()) + "টি",
            due.isEmpty() ? "সব অধ্যায় ঠিক সময়ে আছে" : "সবচেয়ে পুরোনোটা আগে", "chevron");
        revRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openScreen("revision"); });
        root.addView(revRow);
        root.addView(UiHelper.spacer(ctx, 12));

        TodayInfo ti = todayInfo();
        String classSub;
        if (ti.classes.isEmpty()) {
            classSub = "আজ কোনো ক্লাস নেই — রিভিশনের দিন";
        } else {
            String roomStr = (ti.room != null && !ti.room.isEmpty()) ? ti.room + ", " : "";
            classSub = roomStr + ti.classes.get(0).time + " থেকে "
                + ti.classes.get(ti.classes.size() - 1).time;
        }
        LinearLayout clsRow = UiKit.rowCard(ctx, tm, "indigo", "calendar-day",
            "আজ " + SyllabusData.bn(ti.classes.size()) + "টি ক্লাস", classSub, "chevron");
        clsRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); openAttendance(); });
        root.addView(clsRow);
        root.addView(UiHelper.spacer(ctx, 12));

        LinearLayout sylRow = UiHelper.hBox(ctx);
        sylRow.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 22)));
        sylRow.setElevation(0);
        int px = UiHelper.dp(ctx, 14);
        sylRow.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        sylRow.addView(UiKit.iconTile(ctx, tm, "green", "bullseye", 19, 48));
        sylRow.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout sylCol = UiHelper.vBox(ctx);
        sylCol.addView(UiHelper.text(ctx, "পুরো সিলেবাসের " + SyllabusData.bn(pctSteps) + "% শেষ", 15.5f, tm.txt, Fonts.bold(ctx)));
        sylCol.addView(UiHelper.spacer(ctx, 2));
        sylCol.addView(UiHelper.text(ctx,
            SyllabusData.bn(totalChaps) + "টির মধ্যে " + SyllabusData.bn(doneChaps) + "টি অধ্যায়",
            12, tm.txt2, Fonts.reg(ctx)));
        sylCol.addView(UiHelper.spacer(ctx, 7));
        sylCol.addView(UiKit.progressBar(ctx, tm, pctSteps / 100f));
        sylRow.addView(sylCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        sylRow.addView(UiHelper.hSpacer(ctx, 8));
        sylRow.addView(Icons.view(ctx, "chevron-right", 14, tm.txt));
        sylRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.goTab(1); });
        root.addView(sylRow);
    }

    // ================= TODAY'S PLAN =================
    private void renderPlan(ThemeManager tm) {
        AppState s = host.state();
        root.addView(UiKit.screenHeader(ctx, tm, "আজকের প্ল্যান", "পরীক্ষার তারিখ দেখে অ্যাপ নিজেই সাজিয়েছে"));
        root.addView(UiHelper.spacer(ctx, 16));

        // Queue: revision-due first, then in-progress, then untouched (syllabus order)
        List<SyllabusData.Chapter> due = UiKit.dueChapters(host);
        List<SyllabusData.Chapter> queue = new ArrayList<>(due);
        for (SyllabusData.Subject sub : host.activeSyllabus()) {
            for (SyllabusData.Chapter c : sub.chapters) {
                int d = s.prog(c.id).stepsDone();
                if (d > 0 && d < 6 && !queue.contains(c)) queue.add(c);
            }
        }
        for (SyllabusData.Subject sub : host.activeSyllabus()) {
            for (SyllabusData.Chapter c : sub.chapters) {
                if (s.prog(c.id).stepsDone() == 0 && !queue.contains(c)) queue.add(c);
            }
        }
        SyllabusData.Chapter now = queue.isEmpty() ? null : queue.get(0);
        boolean nowIsRev = now != null && s.isFinalRevDue(now.id);

        List<String[]> items = new ArrayList<>(); // kind, icon, title, sub, chapterId
        int doneGoals = 0;
        for (AppState.GoalItem g : s.goals) {
            if (!g.done || doneGoals >= 2) continue;
            items.add(new String[]{"green", "check", g.text, "শেষ হয়েছে", ""});
            doneGoals++;
        }
        if (now != null) {
            items.add(new String[]{nowIsRev ? "amber" : "indigo", nowIsRev ? "rotate-left" : "book-open",
                UiKit.chapterShortName(now.name) + (nowIsRev ? " রিভিশন" : ""), "২৫ মিনিট, এখন এটা", now.id});
            for (int i = 1; i < queue.size() && items.size() < 4; i++) {
                SyllabusData.Chapter c = queue.get(i);
                items.add(new String[]{"indigo", "book-open",
                    UiKit.chapterShortName(c.name), "২৫ মিনিট, এরপর", c.id});
            }
        }
        if (items.isEmpty()) {
            items.add(new String[]{"green", "check", "সব শেষ!", "আজকের পড়া সম্পন্ন", ""});
        }
        for (int i = 0; i < items.size(); i++) {
            String[] it = items.get(i);
            LinearLayout row = UiKit.rowCard(ctx, tm, it[0], it[1], it[2], it[3], null);
            final String cid = it[4];
            if (!cid.isEmpty()) {
                row.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.startStudyWith(cid, 25); });
            }
            root.addView(row);
            root.addView(UiHelper.spacer(ctx, 12));
        }
        LinearLayout btn = UiKit.amberButton(ctx, tm, now != null ? "পরের কাজ শুরু করুন" : "রিভিশন শুরু করুন");
        btn.setOnClickListener(v -> {
            UiHelper.buzz(ctx, 8);
            if (now != null) host.startStudyWith(now.id, 25);
            else host.openScreen("revision");
        });
        root.addView(btn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 52)));
        root.addView(UiHelper.spacer(ctx, 14));
        TextView shortLink = UiHelper.text(ctx, "আজ সময় কম? ১৫ মিনিটের ছোট প্ল্যান নিন", 13, tm.txt2, Fonts.med(ctx));
        shortLink.setGravity(Gravity.CENTER);
        shortLink.setLayoutParams(UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        shortLink.setOnClickListener(v -> {
            UiHelper.buzz(ctx, 8);
            if (now != null) host.startStudyWith(now.id, 15);
            else host.toast("আজকের প্ল্যানের কাজ শেষ — রিভিশন করুন", "info");
        });
        root.addView(shortLink);
    }

    // ================= EXAMS =================
    private static class Exam {
        String name = "", date = "", syllabus = "";
        boolean sample = false, hsc = false;
    }

    private List<Exam> loadExams() {
        List<Exam> out = new ArrayList<>();
        String raw = host.storage().getPrefString("exams_v1", null);
        boolean cleaned = false;
        if (raw != null) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Exam e = new Exam();
                    e.name = o.optString("name", "পরীক্ষা");
                    e.date = o.optString("date", SyllabusData.todayStr());
                    e.syllabus = o.optString("syllabus", "");
                    e.sample = o.optBoolean("sample", false);
                    e.hsc = o.optBoolean("hsc", false);
                    if (e.sample) { cleaned = true; continue; } // drop old seeded samples
                    out.add(e);
                }
            } catch (Exception ignored) {}
        }
        // Final exam is derived live from the user's own target date (not stored)
        Exam hsc = new Exam();
        String cls = s0ClassLabel();
        hsc.name = cls + " পরীক্ষা";
        hsc.date = host.state().targetDate;
        hsc.hsc = true;
        hsc.sample = false;
        out.add(hsc);
        if (cleaned) saveExams(out);
        Collections.sort(out, Comparator.comparing(e -> e.hsc ? host.state().targetDate : e.date));
        return out;
    }

    private String s0ClassLabel() {
        try {
            AppState s = host.state();
            if (s != null && s.academic != null) {
                return com.studymaster.hsc.data.CurriculumRepository.getClassLabel(s.academic.classLevel);
            }
        } catch (Exception ignored) {}
        return "HSC";
    }

    private void saveExams(List<Exam> exams) {
        try {
            JSONArray arr = new JSONArray();
            for (Exam e : exams) {
                if (e.hsc) continue; // derived from target date, not stored
                JSONObject o = new JSONObject();
                o.put("name", e.name); o.put("date", e.date); o.put("syllabus", e.syllabus);
                o.put("sample", e.sample); o.put("hsc", e.hsc);
                arr.put(o);
            }
            host.storage().putPrefString("exams_v1", arr.toString());
        } catch (Exception ignored) {}
    }

    private String examDate(Exam e) {
        return e.hsc ? host.state().targetDate : e.date;
    }

    private String daysText(Exam e, boolean forTitle) {
        int d = SyllabusData.daysBetween(SyllabusData.todayStr(), examDate(e));
        if (d > 0) return SyllabusData.bn(d) + " দিন বাকি";
        if (d == 0) return forTitle ? "আজ!" : "আজ পরীক্ষা";
        return "পরীক্ষা শেষ";
    }

    private void renderExams(ThemeManager tm) {
        List<Exam> exams = loadExams();
        root.addView(UiKit.screenHeader(ctx, tm, "পরীক্ষার সূচি", "সামনে কী আছে, এক জায়গায়"));
        root.addView(UiHelper.spacer(ctx, 16));

        Exam nearest = null;
        for (Exam e : exams) {
            int d = SyllabusData.daysBetween(SyllabusData.todayStr(), examDate(e));
            if (d >= 0) { nearest = e; break; }
        }
        if (nearest == null && !exams.isEmpty()) nearest = exams.get(exams.size() - 1);

        if (nearest != null) {
            LinearLayout hero = UiKit.heroBox(ctx, tm);
            hero.addView(UiHelper.text(ctx,
                "সবচেয়ে কাছের পরীক্ষা" + (nearest.sample ? " (নমুনা)" : ""),
                12.5f, Color.argb(215, 255, 255, 255), Fonts.reg(ctx)));
            hero.addView(UiHelper.spacer(ctx, 5));
            hero.addView(UiHelper.text(ctx, nearest.name + ", " + daysText(nearest, true), 20, Color.WHITE, Fonts.bold(ctx)));
            if (nearest.syllabus != null && !nearest.syllabus.isEmpty()) {
                hero.addView(UiHelper.spacer(ctx, 6));
                hero.addView(UiHelper.text(ctx, nearest.syllabus, 13, Color.argb(215, 255, 255, 255), Fonts.reg(ctx)));
            }
            root.addView(hero);
            root.addView(UiHelper.spacer(ctx, 14));
        }

        for (Exam e : exams) {
            if (e == nearest) continue;
            boolean isFlag = e.hsc || e.name.contains("HSC") || e.name.contains("ফাইনাল");
            LinearLayout row = UiKit.rowCard(ctx, tm, isFlag ? "amber" : "indigo",
                isFlag ? "flag" : "calendar-day", e.name, daysText(e, false), "chevron");
            row.setOnClickListener(v -> {
                UiHelper.buzz(ctx, 8);
                SyllabusData.Chapter hit = null;
                for (SyllabusData.Subject sub : host.activeSyllabus()) {
                    if (e.name.contains(UiKit.baseSubject(sub.subject)) && !sub.chapters.isEmpty()) {
                        hit = sub.chapters.get(0);
                        break;
                    }
                }
                if (hit != null) host.startStudyWith(hit.id, 25);
                else host.toast(e.name + " — " + daysText(e, false), "info");
            });
            root.addView(row);
            root.addView(UiHelper.spacer(ctx, 12));
        }

        LinearLayout btn = UiKit.amberButton(ctx, tm, "পরীক্ষার প্রস্তুতি শুরু করুন");
        btn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); openPlan(); });
        root.addView(btn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 52)));
        root.addView(UiHelper.spacer(ctx, 12));

        LinearLayout addRow = UiKit.rowCard(ctx, tm, "indigo", "plus",
            "নতুন পরীক্ষা যোগ করুন", "তারিখ আর অধ্যায় বেছে নিন", null);
        addRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); showAddExamDialog(exams); });
        root.addView(addRow);
    }

    private void showAddExamDialog(List<Exam> exams) {
        ThemeManager tm = host.theme();
        Dialog d = new Dialog(ctx);
        LinearLayout box = UiKit.cardBox(ctx, tm, 18);
        box.addView(UiHelper.text(ctx, "নতুন পরীক্ষা যোগ করুন", 17, tm.txt, Fonts.bold(ctx)));
        box.addView(UiHelper.spacer(ctx, 12));

        EditText nameIn = smallInput(tm, "পরীক্ষার নাম (যেমন: পদার্থবিজ্ঞান ক্লাস টেস্ট)");
        box.addView(nameIn);
        box.addView(UiHelper.spacer(ctx, 9));
        EditText sylIn = smallInput(tm, "সিলেবাস (যেমন: অধ্যায় ১ ও ২) — ঐচ্ছিক");
        box.addView(sylIn);
        box.addView(UiHelper.spacer(ctx, 9));

        final String[] dateHolder = { SyllabusData.dayShift(SyllabusData.todayStr(), 7) };
        TextView dateField = UiHelper.text(ctx, UiKit.formatBnDate(dateHolder[0]), 13.5f, tm.txt, Fonts.semi(ctx));
        dateField.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        int dp12 = UiHelper.dp(ctx, 12);
        dateField.setPadding(dp12, dp12, dp12, dp12);
        dateField.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            try {
                String[] p = dateHolder[0].split("-");
                cal.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
            } catch (Exception ignored) {}
            new DatePickerDialog(ctx, (dp, y, m, dd) -> {
                dateHolder[0] = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, dd);
                dateField.setText(UiKit.formatBnDate(dateHolder[0]));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });
        box.addView(dateField);
        box.addView(UiHelper.spacer(ctx, 14));

        LinearLayout btns = UiHelper.hBox(ctx);
        TextView cancel = UiHelper.text(ctx, "বাতিল", 13.5f, tm.txt2, Fonts.bold(ctx));
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> d.dismiss());
        btns.addView(cancel, UiHelper.lp(0, UiHelper.dp(ctx, 46), 1));
        TextView save = UiHelper.text(ctx, "যোগ করুন", 13.5f, tm.onAmber, Fonts.bold(ctx));
        save.setGravity(Gravity.CENTER);
        save.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 12)));
        save.setOnClickListener(v -> {
            String nm = nameIn.getText().toString().trim();
            if (nm.isEmpty()) { host.toast("পরীক্ষার নাম লিখুন", "warn"); return; }
            Exam e = new Exam();
            e.name = nm;
            e.date = dateHolder[0];
            e.syllabus = sylIn.getText().toString().trim();
            if (!e.syllabus.isEmpty() && !e.syllabus.startsWith("সিলেবাস")) e.syllabus = "সিলেবাস: " + e.syllabus;
            e.sample = false;
            exams.add(e);
            saveExams(exams);
            d.dismiss();
            host.toast("পরীক্ষা যোগ হয়েছে", "ok");
            render();
        });
        btns.addView(save, UiHelper.lp(0, UiHelper.dp(ctx, 46), 1));
        box.addView(btns);

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(UiHelper.dp(ctx, 340), android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private EditText smallInput(ThemeManager tm, String hint) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(tm.txt3);
        et.setTextColor(tm.txt);
        et.setTextSize(13.5f);
        et.setTypeface(Fonts.reg(ctx));
        et.setSingleLine(true);
        int p = UiHelper.dp(ctx, 12);
        et.setPadding(p, p, p, p);
        et.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        return et;
    }

    // ================= ATTENDANCE =================
    private static class TodayInfo {
        List<SyllabusData.RoutineItem> classes = new ArrayList<>();
        String room = "";
    }

    private TodayInfo todayInfo() {
        TodayInfo ti = new TodayInfo();
        try {
            int todayDay = SyllabusData.todayJsDayOfWeek();
            String uid = host.firebase().isLoggedIn() ? host.firebase().getCurrentUid() : null;
            RoutineManager.CustomMeta eff = host.routineManager().getEffectiveRoutine(uid);
            ti.room = eff.room != null ? eff.room : "";
            List<SyllabusData.RoutineItem> day = eff.days.get(todayDay);
            if (day != null) {
                for (SyllabusData.RoutineItem it : day) if (!it.isBreak) ti.classes.add(it);
            }
        } catch (Exception ignored) {}
        return ti;
    }

    @SuppressWarnings("unchecked")
    private JSONObject loadAttendance() {
        String raw = host.storage().getPrefString("attendance_v1", null);
        if (raw != null) {
            try {
                JSONObject o = new JSONObject(raw);
                if (o.optBoolean("sample", false)) {
                    // Migrate: drop old seeded sample counts, keep it dynamic from now on
                    JSONObject fresh = new JSONObject();
                    fresh.put("counts", new JSONObject());
                    fresh.put("marks", o.optJSONArray("marks") == null ? new JSONArray() : o.optJSONArray("marks"));
                    fresh.put("sample", false);
                    host.storage().putPrefString("attendance_v1", fresh.toString());
                    return fresh;
                }
                return o;
            } catch (Exception ignored) {}
        }
        JSONObject o = new JSONObject();
        try {
            o.put("counts", new JSONObject());
            o.put("marks", new JSONArray());
            o.put("sample", false);
        } catch (Exception ignored) {}
        host.storage().putPrefString("attendance_v1", o.toString());
        return o;
    }

    private void renderAttendance(ThemeManager tm) {
        JSONObject att = loadAttendance();
        JSONObject counts = att.optJSONObject("counts");
        if (counts == null) counts = new JSONObject();
        JSONArray marks = att.optJSONArray("marks");
        if (marks == null) marks = new JSONArray();
        boolean sample = att.optBoolean("sample", false);
        final JSONObject attF = att;
        final JSONObject countsF = counts;
        final JSONArray marksF = marks;
        TodayInfo ti = todayInfo();
        String today = SyllabusData.todayStr();

        root.addView(UiKit.screenHeader(ctx, tm, "হাজিরা", "ক্লাস রুটিন থেকে এক ট্যাপে"));
        root.addView(UiHelper.spacer(ctx, 16));

        String unmarkedBase = null;
        for (SyllabusData.RoutineItem it : ti.classes) {
            String base = UiKit.baseSubject(it.subject);
            String key = base + "|" + today;
            boolean marked = false;
            for (int i = 0; i < marks.length(); i++) if (key.equals(marks.optString(i))) { marked = true; break; }
            if (!marked) { unmarkedBase = base; break; }
        }

        LinearLayout topCard = UiKit.cardBox(ctx, tm, 16);
        if (ti.classes.isEmpty()) {
            topCard.addView(UiHelper.text(ctx, "আজ কোনো ক্লাস নেই", 16, tm.txt, Fonts.bold(ctx)));
            topCard.addView(UiHelper.spacer(ctx, 4));
            topCard.addView(UiHelper.text(ctx, "আজ রিভিশনের দিন — নিচের হিসাব দেখুন।", 12.5f, tm.txt2, Fonts.reg(ctx)));
        } else if (unmarkedBase == null) {
            topCard.addView(UiHelper.text(ctx, "আজকের ক্লাসের হাজিরা দেওয়া শেষ", 16, tm.txt, Fonts.bold(ctx)));
            topCard.addView(UiHelper.spacer(ctx, 4));
            topCard.addView(UiHelper.text(ctx, "সব ক্লাসে হাজিরা নেওয়া হয়েছে।", 12.5f, tm.txt2, Fonts.reg(ctx)));
        } else {
            topCard.addView(UiHelper.text(ctx, unmarkedBase + " ক্লাসে আজ ছিলেন?", 16.5f, tm.txt, Fonts.bold(ctx)));
            topCard.addView(UiHelper.spacer(ctx, 14));
            LinearLayout btns = UiHelper.hBox(ctx);
            LinearLayout yes = UiKit.amberButton(ctx, tm, "ছিলাম");
            final String baseF = unmarkedBase;
            yes.setOnClickListener(v -> markAttendance(attF, countsF, marksF, baseF, true));
            btns.addView(yes, UiHelper.lp(0, UiHelper.dp(ctx, 50), 1));
            btns.addView(UiHelper.hSpacer(ctx, 10));
            TextView noBtn = UiHelper.text(ctx, "ছিলাম না", 14.5f, tm.txt, Fonts.bold(ctx));
            noBtn.setGravity(Gravity.CENTER);
            noBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 16)));
            noBtn.setElevation(0);
            noBtn.setOnClickListener(v -> markAttendance(attF, countsF, marksF, baseF, false));
            btns.addView(noBtn, UiHelper.lp(0, UiHelper.dp(ctx, 50), 1));
            topCard.addView(btns);
        }
        root.addView(topCard);

        root.addView(UiKit.sectionTitle(ctx, tm, "বিষয় অনুযায়ী"));

        // Subject rows sorted by percentage desc
        List<String[]> rows = new ArrayList<>();
        java.util.Iterator<String> keys = counts.keys();
        while (keys.hasNext()) {
            String base = keys.next();
            JSONObject c = counts.optJSONObject(base);
            if (c == null) continue;
            int a = c.optInt("a", 0), t = c.optInt("t", 0);
            int pct = t > 0 ? Math.round(a * 100f / t) : 0;
            rows.add(new String[]{base, String.valueOf(a), String.valueOf(t), String.valueOf(pct)});
        }
        Collections.sort(rows, (x, y) -> Integer.compare(Integer.parseInt(y[3]), Integer.parseInt(x[3])));
        for (String[] r : rows) {
            int pct = Integer.parseInt(r[3]);
            String kind = pct >= 80 ? "green" : "amber";
            String sub = SyllabusData.bn(r[2]) + "টির মধ্যে " + SyllabusData.bn(r[1]) + "টি ক্লাস"
                + (pct < 70 ? ", আরও নিয়মিত হোন" : "");
            LinearLayout row = statRow(tm, kind, "user-check", r[0], sub, SyllabusData.bn(pct) + "%");
            root.addView(row);
            root.addView(UiHelper.spacer(ctx, 12));
        }
        if (rows.isEmpty()) {
            root.addView(UiHelper.text(ctx, "এখনো কোনো হিসাব নেই — আজকের ক্লাসে হাজিরা দিন।", 13, tm.txt2, Fonts.reg(ctx)));
            root.addView(UiHelper.spacer(ctx, 12));
        }

        LinearLayout rtRow = UiKit.rowCard(ctx, tm, "indigo", "calendar-day",
            "ক্লাস রুটিন", "আজ " + SyllabusData.bn(ti.classes.size()) + "টি ক্লাস", "chevron");
        rtRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openRoutine(); });
        root.addView(rtRow);
    }

    private void markAttendance(JSONObject att, JSONObject counts, JSONArray marks, String base, boolean present) {
        try {
            JSONObject c = counts.optJSONObject(base);
            if (c == null) { c = new JSONObject().put("a", 0).put("t", 0); counts.put(base, c); }
            c.put("t", c.optInt("t", 0) + 1);
            if (present) c.put("a", c.optInt("a", 0) + 1);
            marks.put(base + "|" + SyllabusData.todayStr());
            att.put("counts", counts);
            att.put("marks", marks);
            att.put("sample", false);
            host.storage().putPrefString("attendance_v1", att.toString());
        } catch (Exception ignored) {}
        host.toast(present ? "হাজিরা দেওয়া হয়েছে" : "অনুপস্থিত হিসেবে রাখা হয়েছে", "ok");
        UiHelper.buzz(ctx, 8);
        render();
    }

    private LinearLayout statRow(ThemeManager tm, String kind, String icon, String title, String sub, String rightText) {
        LinearLayout row = UiHelper.hBox(ctx);
        row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 22)));
        row.setElevation(0);
        int px = UiHelper.dp(ctx, 14);
        row.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        row.addView(UiKit.iconTile(ctx, tm, kind, icon, 19, 48));
        row.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(UiHelper.text(ctx, title, 15.5f, tm.txt, Fonts.bold(ctx)));
        if (sub != null && !sub.isEmpty()) {
            col.addView(UiHelper.spacer(ctx, 2));
            col.addView(UiHelper.text(ctx, sub, 12, tm.txt2, Fonts.reg(ctx)));
        }
        row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(UiHelper.text(ctx, rightText, 15, tm.txt, Fonts.numBold(ctx)));
        return row;
    }
}
