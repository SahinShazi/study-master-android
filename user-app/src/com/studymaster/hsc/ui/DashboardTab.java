package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.SyllabusData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DashboardTab {
    private final Context ctx;
    private final AppHost host;
    private final ScrollView scroll;
    private final LinearLayout root;

    public DashboardTab(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        this.scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        this.root = UiHelper.vBox(ctx);
        int pad = UiHelper.dp(ctx, 14);
        root.setPadding(pad, UiHelper.dp(ctx, 12), pad, UiHelper.dp(ctx, 96));
        scroll.addView(root);
    }

    public View view() { return scroll; }

    public void render() {
        root.removeAllViews();
        ThemeManager tm = host.theme();
        AppState s = host.state();
        List<SyllabusData.Subject> syllabus = host.activeSyllabus();
        int totalChaps = host.totalChapters();
        int totalSteps = host.totalSteps();

        int done = 0, steps = 0, pts = 0;
        for (SyllabusData.Subject sub : syllabus) {
            for (SyllabusData.Chapter c : sub.chapters) {
                AppState.ChapterProgress p = s.progress.get(c.id);
                if (p != null) {
                    steps += p.stepsDone();
                    pts += p.weightedPoints();
                    if (p.isDone()) done++;
                }
            }
        }
        int pct = totalSteps > 0 ? Math.round(steps * 100f / totalSteps) : 0;
        int ready = totalChaps > 0 ? Math.round(pts * 100f / (totalChaps * 100f)) : 0;
        int left = Math.max(0, totalChaps - done);

        // (In-app announcement banner intentionally removed — announcements now arrive as HIGH-priority system notifications with sound!)

        // ---------- 1. HERO CARD ----------
        LinearLayout hero = UiHelper.vBox(ctx);
        hero.setBackground(tm.heroBg(UiHelper.dp(ctx, 20)));
        int hp = UiHelper.dp(ctx, 18);
        hero.setPadding(hp, hp, hp, hp);

        LinearLayout heroTop = UiHelper.hBox(ctx);
        String heroTagLabel = com.studymaster.hsc.data.CurriculumRepository.getClassLabel(
            s.academic != null ? s.academic.classLevel : "hsc");
        if (s.academic != null && com.studymaster.hsc.data.CurriculumRepository.classHasGroups(s.academic.classLevel)) {
            heroTagLabel += " • " + com.studymaster.hsc.data.CurriculumRepository.getGroupLabel(s.academic.group);
        }
        TextView heroTagTitle = UiHelper.text(ctx, heroTagLabel + " সিলেবাস ট্র্যাকার", 12, Color.argb(230, 255, 255, 255), Fonts.semi(ctx));
        heroTop.addView(heroTagTitle, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        LinearLayout datePill = UiHelper.hBox(ctx);
        datePill.setBackground(tm.round(Color.argb(46, 255, 255, 255), UiHelper.dp(ctx, 99)));
        datePill.setPadding(UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 4));
        datePill.addView(Icons.view(ctx, "flag-checkered", 10, Color.WHITE));
        datePill.addView(UiHelper.hSpacer(ctx, 5));
        datePill.addView(UiHelper.text(ctx, SyllabusData.bn(s.targetDate), 11, Color.WHITE, Fonts.numSemi(ctx)));
        heroTop.addView(datePill);
        hero.addView(heroTop);
        hero.addView(UiHelper.spacer(ctx, 14));

        LinearLayout ringRow = UiHelper.hBox(ctx);
        ProgressRingView ring = new ProgressRingView(ctx);
        ring.setPercent(pct, true);
        int rs = UiHelper.dp(ctx, 88);
        ringRow.addView(ring, UiHelper.lp(rs, rs));
        ringRow.addView(UiHelper.hSpacer(ctx, 15));

        LinearLayout heroStats = UiHelper.vBox(ctx);
        heroStats.addView(UiHelper.text(ctx, "সিলেবাস সম্পন্ন", 17, Color.WHITE, Fonts.bold(ctx)));
        heroStats.addView(UiHelper.spacer(ctx, 8));

        FrameLayout barTrack = new FrameLayout(ctx);
        barTrack.setBackground(tm.round(Color.argb(56, 255, 255, 255), UiHelper.dp(ctx, 99)));
        int barH = UiHelper.dp(ctx, 8);
        View barFill = new View(ctx);
        barFill.setBackground(tm.gradientBtn(Color.parseColor("#5fc5a4"), Color.parseColor("#b99aff"), UiHelper.dp(ctx, 99)));
        barTrack.addView(barFill, new FrameLayout.LayoutParams(
            Math.max(pct > 0 ? UiHelper.dp(ctx, 8) : 0, 1), barH));
        barTrack.post(() -> {
            int w = barTrack.getWidth();
            barFill.getLayoutParams().width = Math.round(w * (pct / 100f));
            barFill.requestLayout();
        });
        heroStats.addView(barTrack, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, barH));
        heroStats.addView(UiHelper.spacer(ctx, 7));

        LinearLayout stepRow = UiHelper.hBox(ctx);
        stepRow.addView(UiHelper.text(ctx,
            SyllabusData.bn(steps) + " / " + SyllabusData.bn(totalSteps) + " স্টেপ",
            11.5f, Color.argb(230, 255, 255, 255), Fonts.med(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stepRow.addView(UiHelper.text(ctx,
            SyllabusData.bn(done) + " / " + SyllabusData.bn(totalChaps) + " অধ্যায়",
            11.5f, Color.argb(230, 255, 255, 255), Fonts.med(ctx)));
        heroStats.addView(stepRow);
        heroStats.addView(UiHelper.spacer(ctx, 7));

        LinearLayout readyRow = UiHelper.hBox(ctx);
        readyRow.addView(Icons.view(ctx, "shield-halved", 11, Color.parseColor("#a5f3fc")));
        readyRow.addView(UiHelper.hSpacer(ctx, 5));
        readyRow.addView(UiHelper.text(ctx, "এক্সাম রেডিনেস: ", 11.5f, Color.argb(220, 255, 255, 255), Fonts.reg(ctx)));
        readyRow.addView(UiHelper.text(ctx, SyllabusData.bn(ready) + "%", 12f, Color.WHITE, Fonts.numBold(ctx)));
        heroStats.addView(readyRow);

        ringRow.addView(heroStats, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        hero.addView(ringRow);
        root.addView(hero);
        root.addView(UiHelper.spacer(ctx, 13));

        // Gentle reminder banner if user hasn't finished academic onboarding
        if (s.academic == null || !s.academic.onboarded) {
            LinearLayout ob = UiHelper.hBox(ctx);
            ob.setBackground(tm.roundBorder(tm.brandSoft, tm.brand, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
            ob.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
            ob.addView(Icons.view(ctx, "graduation-cap", 16, tm.brand));
            ob.addView(UiHelper.hSpacer(ctx, 10));
            LinearLayout obTxt = UiHelper.vBox(ctx);
            obTxt.addView(UiHelper.text(ctx, "নিজের শ্রেণি ও সাবজেক্ট সেট করুন", 12.5f, tm.txt, Fonts.bold(ctx)));
            obTxt.addView(UiHelper.text(ctx, "ষষ্ঠ শ্রেণি থেকে HSC পর্যন্ত সব NCTB সিলেবাস!", 10.8f, tm.txt2, Fonts.reg(ctx)));
            ob.addView(obTxt, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView goOb = UiHelper.text(ctx, "সেটআপ →", 11.5f, tm.brand, Fonts.bold(ctx));
            ob.addView(goOb);
            ob.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openOnboardingWizard(); });
            root.addView(ob);
            root.addView(UiHelper.spacer(ctx, 12));
        }

        // ---------- 2. QUAD KPI GRID ----------
        int daysLeft = SyllabusData.daysBetween(SyllabusData.todayStr(), s.targetDate);
        String daysText = daysLeft > 0 ? SyllabusData.bn(daysLeft) + " দিন" : (daysLeft == 0 ? "আজকে!" : "সময় শেষ");

        LinearLayout qRow1 = UiHelper.hBox(ctx);
        qRow1.addView(kpiCard(tm, "calendar-day", "পরীক্ষা বাকি", daysText, tm.violet),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        qRow1.addView(UiHelper.hSpacer(ctx, 10));
        qRow1.addView(kpiCard(tm, "fire", "স্ট্রিক", SyllabusData.bn(s.streak) + " দিন", tm.amber),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        root.addView(qRow1);
        root.addView(UiHelper.spacer(ctx, 10));

        LinearLayout qRow2 = UiHelper.hBox(ctx);
        qRow2.addView(kpiCard(tm, "circle-check", "শেষ হয়েছে", SyllabusData.bn(done) + " টি", tm.brand),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        qRow2.addView(UiHelper.hSpacer(ctx, 10));
        qRow2.addView(kpiCard(tm, "hourglass-half", "বাকি অধ্যায়", SyllabusData.bn(left) + " টি", tm.rose),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        root.addView(qRow2);
        root.addView(UiHelper.spacer(ctx, 13));

        // ---------- 3. PACE CARD ----------
        LinearLayout pace = UiHelper.hBox(ctx);
        pace.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
        int pp = UiHelper.dp(ctx, 13);
        pace.setPadding(pp, pp, pp, pp);

        TextView pIcon = Icons.view(ctx, "gauge-high", 22, tm.brand);
        pIcon.setBackground(tm.round(tm.brandSoft, UiHelper.dp(ctx, 12)));
        int is = UiHelper.dp(ctx, 44);
        pace.addView(pIcon, UiHelper.lp(is, is));
        pace.addView(UiHelper.hSpacer(ctx, 12));

        LinearLayout pDetails = UiHelper.vBox(ctx);
        pDetails.addView(UiHelper.text(ctx, "প্রয়োজনীয় পড়ার গতি", 11.5f, tm.txt2, Fonts.semi(ctx)));
        String paceVal, paceNote;
        if (left == 0) {
            paceVal = "🎉 সিলেবাস শেষ!";
            paceNote = "এখন শুধু রিভিশন আর মডেল টেস্ট।";
        } else if (daysLeft <= 0) {
            paceVal = "সময় শেষ";
            paceNote = "সেটিংসে নতুন টার্গেট তারিখ দিন।";
        } else {
            double perDay = (double) left / daysLeft;
            if (perDay <= 1.0) {
                paceVal = SyllabusData.bn(String.format(java.util.Locale.US, "%.1f", (double) daysLeft / left)) + " দিন / অধ্যায়";
            } else {
                paceVal = SyllabusData.bn(String.format(java.util.Locale.US, "%.1f", perDay)) + " অধ্যায় / দিন";
            }
            paceNote = "বাকি " + SyllabusData.bn(daysLeft) + " দিনে " + SyllabusData.bn(left) + "টি অধ্যায় শেষ করতে হবে।";
        }
        pDetails.addView(UiHelper.text(ctx, paceVal, 18, tm.txt, Fonts.numBold(ctx)));
        pDetails.addView(UiHelper.text(ctx, paceNote, 11.5f, tm.txt2, Fonts.reg(ctx)));
        pace.addView(pDetails, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        root.addView(pace);
        root.addView(UiHelper.spacer(ctx, 13));

        // ---------- 4. REVISION DUE CARD ----------
        Map<String, SyllabusData.Chapter> chapIdx = host.chapterIndex();
        List<SyllabusData.Chapter> dueList = new ArrayList<>();
        for (Map.Entry<String, SyllabusData.Chapter> e : chapIdx.entrySet()) {
            if (s.isFinalRevDue(e.getKey())) dueList.add(e.getValue());
        }
        LinearLayout revCard = UiHelper.card(ctx, tm, 14);
        revCard.addView(sectionHeader(tm, "clock-rotate-left", tm.amber,
            "রিভিশন ডিউ (ফাইনাল রিভিশন বাকি)",
            dueList.isEmpty() ? "সব ঠিক আছে" : SyllabusData.bn(dueList.size()) + "টি বাকি"));
        revCard.addView(UiHelper.spacer(ctx, 10));

        if (dueList.isEmpty()) {
            revCard.addView(emptyRow(tm, "circle-check", "আপাতত কোনো ফাইনাল রিভিশন ডিউ নেই।", true));
        } else {
            int max = Math.min(5, dueList.size());
            for (int i = 0; i < max; i++) {
                SyllabusData.Chapter c = dueList.get(i);
                LinearLayout row = UiHelper.hBox(ctx);
                row.setBackground(tm.roundBorder(tm.surface2, ThemeManager.withAlpha(tm.amber, 90), UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
                row.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9));

                TextView ico = Icons.view(ctx, "rotate", 13, tm.amber);
                ico.setBackground(tm.round(ThemeManager.withAlpha(tm.amber, 32), UiHelper.dp(ctx, 8)));
                row.addView(ico, UiHelper.lp(UiHelper.dp(ctx, 30), UiHelper.dp(ctx, 30)));
                row.addView(UiHelper.hSpacer(ctx, 10));

                LinearLayout info = UiHelper.vBox(ctx);
                info.addView(UiHelper.text(ctx, c.name, 12.5f, tm.txt, Fonts.semi(ctx)));
                info.addView(UiHelper.text(ctx, c.subject + " • ৫টি বক্স শেষ, ফাইনাল রিভিশন বাকি", 10.5f, tm.txt2, Fonts.reg(ctx)));
                row.addView(info, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                row.addView(Icons.view(ctx, "chevron-right", 11, tm.txt3));

                row.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.jumpToChapter(c.id); });
                revCard.addView(row);
                if (i < max - 1) revCard.addView(UiHelper.spacer(ctx, 7));
            }
        }
        root.addView(revCard);
        root.addView(UiHelper.spacer(ctx, 13));

        // ---------- 5. TODAY'S CLASS ROUTINE CARD (Dynamic!) ----------
        boolean routineEnabled = host.remoteConfig() == null || host.remoteConfig().get().routineEnabled;
        if (routineEnabled) {
        LinearLayout rtCard = UiHelper.card(ctx, tm, 14);
        LinearLayout rtHead = UiHelper.hBox(ctx);
        rtHead.addView(Icons.view(ctx, "calendar-day", 13, tm.brand));
        rtHead.addView(UiHelper.hSpacer(ctx, 6));
        rtHead.addView(UiHelper.text(ctx, "আজকের ক্লাস রুটিন", 13.5f, tm.txt, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView editRtBtn = Icons.view(ctx, "pencil", 11.5f, tm.brand);
        editRtBtn.setBackground(tm.round(tm.brandSoft, UiHelper.dp(ctx, 7)));
        editRtBtn.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 5), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 5));
        editRtBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openRoutineEditor(); });
        rtHead.addView(editRtBtn);
        rtHead.addView(UiHelper.hSpacer(ctx, 7));

        LinearLayout fullBtn = UiHelper.hBox(ctx);
        fullBtn.addView(UiHelper.text(ctx, "সম্পূর্ণ রুটিন", 11.5f, tm.brand, Fonts.bold(ctx)));
        fullBtn.addView(UiHelper.hSpacer(ctx, 4));
        fullBtn.addView(Icons.view(ctx, "arrow-right", 10, tm.brand));
        fullBtn.setPadding(UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 4));
        fullBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openRoutine(); });
        rtHead.addView(fullBtn);
        rtCard.addView(rtHead);
        rtCard.addView(UiHelper.spacer(ctx, 6));

        int todayDay = SyllabusData.todayJsDayOfWeek();
        String uid = host.firebase().isLoggedIn() ? host.firebase().getCurrentUid() : null;
        com.studymaster.hsc.data.RoutineManager.CustomMeta effRt = host.routineManager().getEffectiveRoutine(uid);
        List<SyllabusData.RoutineItem> dayClasses = effRt.days.get(todayDay);
        if (dayClasses == null || dayClasses.isEmpty()) {
            String dayName = com.studymaster.hsc.data.RoutineManager.DAY_NAMES[Math.max(0, Math.min(6, todayDay))];
            rtCard.addView(UiHelper.text(ctx, dayName + " • সাপ্তাহিক ছুটি", 11.5f, tm.txt2, Fonts.semi(ctx)));
            rtCard.addView(UiHelper.spacer(ctx, 10));
            LinearLayout hol = UiHelper.vBox(ctx);
            hol.setGravity(Gravity.CENTER);
            hol.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
            hol.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 18));
            hol.addView(Icons.view(ctx, "mug-hot", 28, tm.amber));
            hol.addView(UiHelper.spacer(ctx, 8));
            TextView hb = UiHelper.text(ctx, "আজ " + dayName + " — ছুটি!", 14, tm.txt, Fonts.bold(ctx));
            hb.setGravity(Gravity.CENTER);
            hol.addView(hb);
            hol.addView(UiHelper.spacer(ctx, 4));
            TextView hpTxt = UiHelper.text(ctx, "নিজের প্রয়োজন অনুযায়ী রিভিশন করুন অথবা পেন্সিল আইকনে ট্যাপ করে রুটিন সাজান।",
                11.5f, tm.txt2, Fonts.reg(ctx));
            hpTxt.setGravity(Gravity.CENTER);
            hol.addView(hpTxt);
            rtCard.addView(hol);
        } else {
            int clsCount = 0;
            for (SyllabusData.RoutineItem item : dayClasses) if (!item.isBreak) clsCount++;
            String dayName = com.studymaster.hsc.data.RoutineManager.DAY_NAMES[Math.max(0, Math.min(6, todayDay))];
            String roomMeta = (effRt.room != null && !effRt.room.isEmpty()) ? (" • " + effRt.room) : "";
            rtCard.addView(UiHelper.text(ctx,
                dayName + " • মোট " + SyllabusData.bn(clsCount) + "টি ক্লাস" + roomMeta + (effRt.isCustom ? " (কাস্টম)" : ""),
                11.5f, tm.txt2, Fonts.semi(ctx)));
            rtCard.addView(UiHelper.spacer(ctx, 8));

            int pNum = 1;
            for (int i = 0; i < dayClasses.size(); i++) {
                SyllabusData.RoutineItem item = dayClasses.get(i);
                if (item.isBreak) {
                    LinearLayout brk = UiHelper.hBox(ctx);
                    brk.setGravity(Gravity.CENTER);
                    android.graphics.drawable.GradientDrawable bd = new android.graphics.drawable.GradientDrawable();
                    bd.setColor(ThemeManager.withAlpha(tm.amber, 22));
                    bd.setCornerRadius(UiHelper.dp(ctx, 10));
                    bd.setStroke(UiHelper.dp(ctx, 1), tm.amber, UiHelper.dp(ctx, 5), UiHelper.dp(ctx, 4));
                    brk.setBackground(bd);
                    brk.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 7));
                    brk.addView(Icons.view(ctx, "mug-saucer", 11, tm.amber));
                    brk.addView(UiHelper.hSpacer(ctx, 6));
                    brk.addView(UiHelper.text(ctx, "টিফিন বিরতি (" + item.time + ")", 11, tm.amber, Fonts.semi(ctx)));
                    rtCard.addView(brk);
                } else {
                    LinearLayout pr = UiHelper.hBox(ctx);
                    pr.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
                    pr.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9));

                    TextView num = UiHelper.text(ctx, SyllabusData.bn(pNum++), 11, tm.txt2, Fonts.bold(ctx));
                    num.setGravity(Gravity.CENTER);
                    num.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 6)));
                    pr.addView(num, UiHelper.lp(UiHelper.dp(ctx, 24), UiHelper.dp(ctx, 24)));
                    pr.addView(UiHelper.hSpacer(ctx, 9));

                    TextView tTv = UiHelper.text(ctx, item.time, 10.5f, tm.brand, Fonts.bold(ctx));
                    tTv.setMinWidth(UiHelper.dp(ctx, 68));
                    pr.addView(tTv);
                    pr.addView(UiHelper.hSpacer(ctx, 8));

                    TextView sTv = UiHelper.text(ctx, item.subject, 12f, tm.txt, Fonts.bold(ctx));
                    sTv.setSingleLine(true);
                    sTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    pr.addView(sTv, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    pr.addView(UiHelper.hSpacer(ctx, 6));

                    LinearLayout tc = UiHelper.hBox(ctx);
                    tc.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 6)));
                    tc.setPadding(UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 2));
                    tc.addView(Icons.view(ctx, "user-tie", 9, tm.txt3));
                    tc.addView(UiHelper.hSpacer(ctx, 4));
                    tc.addView(UiHelper.text(ctx, item.teacher, 10.5f, tm.txt2, Fonts.med(ctx)));
                    pr.addView(tc);
                    rtCard.addView(pr);
                }
                if (i < dayClasses.size() - 1) rtCard.addView(UiHelper.spacer(ctx, 6));
            }
        }
        root.addView(rtCard);
        root.addView(UiHelper.spacer(ctx, 13));
        }

        // ---------- 6. WEEKLY CHART + 28-DAY HEATMAP ----------
        long weekSec = 0;
        String today = SyllabusData.todayStr();
        for (int i = 0; i < 7; i++) {
            Long v = s.studyLog.get(SyllabusData.dayShift(today, -i));
            if (v != null) weekSec += v;
        }
        LinearLayout chCard = UiHelper.card(ctx, tm, 14);
        chCard.addView(sectionHeader(tm, "chart-column", tm.blue,
            "শেষ ৭ দিনের পড়া",
            "মোট " + SyllabusData.bn(Math.round(weekSec / 60.0)) + " মিনিট"));
        chCard.addView(UiHelper.spacer(ctx, 8));
        WeeklyChartView chart = new WeeklyChartView(ctx);
        chart.update(s, tm);
        chCard.addView(chart, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 128)));
        chCard.addView(UiHelper.spacer(ctx, 12));
        chCard.addView(UiHelper.text(ctx, "শেষ ২৮ দিনের অ্যাক্টিভিটি", 11.5f, tm.txt2, Fonts.med(ctx)));
        chCard.addView(UiHelper.spacer(ctx, 6));
        HeatmapView heat = new HeatmapView(ctx);
        heat.update(s, tm);
        chCard.addView(heat, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 48)));
        root.addView(chCard);
        root.addView(UiHelper.spacer(ctx, 13));

        // ---------- 7. SUBJECT-WISE PROGRESS ----------
        LinearLayout subCard = UiHelper.card(ctx, tm, 14);
        subCard.addView(sectionHeader(tm, "layer-group", tm.brand,
            "বিষয়ভিত্তিক প্রস্তুতি",
            SyllabusData.bn(syllabus.size()) + " টি পত্র"));
        subCard.addView(UiHelper.spacer(ctx, 10));

        for (int i = 0; i < syllabus.size(); i++) {
            SyllabusData.Subject sub = syllabus.get(i);
            int sSteps = 0, sDone = 0;
            for (SyllabusData.Chapter c : sub.chapters) {
                AppState.ChapterProgress p = s.progress.get(c.id);
                if (p != null) {
                    sSteps += p.stepsDone();
                    if (p.isDone()) sDone++;
                }
            }
            int spct = Math.round(sSteps * 100f / (sub.chapters.size() * 6f));

            // Exact index1.html .srow single-line flex row: [icon + name (stat)] [66dp bar] [XX%]
            LinearLayout row = UiHelper.hBox(ctx);
            row.setPadding(0, UiHelper.dp(ctx, 9), 0, UiHelper.dp(ctx, 9));

            row.addView(Icons.view(ctx, sub.icon, 11.5f, tm.brand),
                UiHelper.lp(UiHelper.dp(ctx, 16), LinearLayout.LayoutParams.WRAP_CONTENT));
            row.addView(UiHelper.hSpacer(ctx, 7));

            TextView nm = UiHelper.text(ctx,
                sub.subject + " (" + SyllabusData.bn(sDone) + "/" + SyllabusData.bn(sub.chapters.size()) + " শেষ)",
                12.2f, tm.txt, Fonts.semi(ctx));
            nm.setSingleLine(true);
            nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(nm, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            row.addView(UiHelper.hSpacer(ctx, 9));

            int mbarW = UiHelper.dp(ctx, 66);
            int mbarH = UiHelper.dp(ctx, 6);
            FrameLayout track = new FrameLayout(ctx);
            track.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 99)));
            View fill = new View(ctx);
            fill.setBackground(tm.round(tm.brand, UiHelper.dp(ctx, 99)));
            int fillW = Math.round(mbarW * (spct / 100f));
            track.addView(fill, new FrameLayout.LayoutParams(fillW, mbarH));
            row.addView(track, UiHelper.lp(mbarW, mbarH));
            row.addView(UiHelper.hSpacer(ctx, 8));

            TextView pc = UiHelper.text(ctx, SyllabusData.bn(spct) + "%", 11.5f, tm.txt2, Fonts.numBold(ctx));
            pc.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            pc.setSingleLine(true);
            row.addView(pc, UiHelper.lp(UiHelper.dp(ctx, 34), LinearLayout.LayoutParams.WRAP_CONTENT));

            subCard.addView(row);

            if (i < syllabus.size() - 1) {
                View dashed = new View(ctx);
                dashed.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
                GradientDrawable lineDraw = new GradientDrawable();
                lineDraw.setShape(GradientDrawable.LINE);
                lineDraw.setStroke(UiHelper.dp(ctx, 1), tm.line, UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 3));
                dashed.setBackground(lineDraw);
                subCard.addView(dashed, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 2)));
            }
        }
        root.addView(subCard);
        root.addView(UiHelper.spacer(ctx, 13));

        // ---------- 8. ACHIEVEMENTS ----------
        long totalSec = s.totalStudySeconds();
        LinearLayout achCard = UiHelper.card(ctx, tm, 14);
        achCard.addView(sectionHeader(tm, "trophy", tm.amber, "অর্জন", ""));
        achCard.addView(UiHelper.spacer(ctx, 10));

        Object[][] achs = new Object[][] {
            { "shoe-prints", "প্রথম অধ্যায় শেষ", done >= 1 },
            { "fire", "৭ দিনের স্ট্রিক", s.streak >= 7 },
            { "book", "২৫ অধ্যায় শেষ", done >= 25 },
            { "medal", "অর্ধেক সিলেবাস", steps >= totalSteps / 2.0 },
            { "clock", "১০ ঘণ্টা পড়া", totalSec >= 36000 },
            { "crown", "পুরো সিলেবাস", done >= totalChaps }
        };
        for (int i = 0; i < achs.length; i += 2) {
            LinearLayout ar = UiHelper.hBox(ctx);
            ar.addView(achBadge(tm, (String) achs[i][0], (String) achs[i][1], (Boolean) achs[i][2]),
                UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            ar.addView(UiHelper.hSpacer(ctx, 8));
            ar.addView(achBadge(tm, (String) achs[i+1][0], (String) achs[i+1][1], (Boolean) achs[i+1][2]),
                UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            achCard.addView(ar);
            if (i + 2 < achs.length) achCard.addView(UiHelper.spacer(ctx, 8));
        }
        root.addView(achCard);
    }

    private LinearLayout kpiCard(ThemeManager tm, String icon, String label, String value, int color) {
        LinearLayout c = UiHelper.vBox(ctx);
        c.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
        int p = UiHelper.dp(ctx, 13);
        c.setPadding(p, p, p, p);
        LinearLayout top = UiHelper.hBox(ctx);
        top.addView(Icons.view(ctx, icon, 11, color));
        top.addView(UiHelper.hSpacer(ctx, 5));
        top.addView(UiHelper.text(ctx, label, 11.5f, tm.txt2, Fonts.med(ctx)));
        c.addView(top);
        c.addView(UiHelper.spacer(ctx, 5));
        c.addView(UiHelper.text(ctx, value, 19, color, Fonts.numBold(ctx)));
        return c;
    }

    private LinearLayout sectionHeader(ThemeManager tm, String icon, int icColor, String title, String meta) {
        LinearLayout h = UiHelper.hBox(ctx);
        h.addView(Icons.view(ctx, icon, 13, icColor));
        h.addView(UiHelper.hSpacer(ctx, 6));
        h.addView(UiHelper.text(ctx, title, 13.5f, tm.txt, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (meta != null && !meta.isEmpty()) {
            h.addView(UiHelper.text(ctx, meta, 11, tm.txt2, Fonts.semi(ctx)));
        }
        return h;
    }

    private LinearLayout emptyRow(ThemeManager tm, String icon, String msg, boolean regular) {
        LinearLayout e = UiHelper.hBox(ctx);
        e.setGravity(Gravity.CENTER);
        e.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 14));
        e.addView(regular ? Icons.reg(ctx, icon, 15, tm.txt3) : Icons.view(ctx, icon, 15, tm.txt3));
        e.addView(UiHelper.hSpacer(ctx, 8));
        e.addView(UiHelper.text(ctx, msg, 12, tm.txt3, Fonts.reg(ctx)));
        return e;
    }

    private LinearLayout achBadge(ThemeManager tm, String icon, String title, boolean unlocked) {
        LinearLayout b = UiHelper.hBox(ctx);
        b.setBackground(tm.roundBorder(tm.surface2, unlocked ? ThemeManager.withAlpha(tm.amber, 130) : tm.line,
            UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        b.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9));
        b.setAlpha(unlocked ? 1f : 0.42f);
        b.addView(Icons.view(ctx, icon, 13, unlocked ? tm.amber : tm.txt3));
        b.addView(UiHelper.hSpacer(ctx, 7));
        b.addView(UiHelper.text(ctx, title, 11.5f, tm.txt, Fonts.med(ctx)));
        return b;
    }
}
