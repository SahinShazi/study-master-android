package com.studymaster.hsc.ui;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.data.AcademicProfile;
import com.studymaster.hsc.data.CurriculumRepository;
import com.studymaster.hsc.data.SyllabusData;
import com.studymaster.hsc.data.UserProfile;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Personalized Academic Setup Wizard (Class 6 -> HSC).
 * - Gentle "Complete Your Profile" prompt popup with Skip option
 * - 4-step interactive wizard: Class -> Group/Religion/Board -> Subjects -> Exam Goal & Summary
 */
public class OnboardingModal {
    public interface Listener {
        void onComplete(AcademicProfile ap, String targetDate, String studentName, String schoolName);
        void onSkip();
    }

    private final Context ctx;
    private final AppHost host;
    private final Listener listener;

    public OnboardingModal(Context ctx, AppHost host, Listener listener) {
        this.ctx = ctx;
        this.host = host;
        this.listener = listener;
    }

    private Dialog makeDialog(boolean cancelable) {
        Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(cancelable);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }

    /**
     * Friendly non-blocking prompt shown to users who haven't completed their academic profile yet.
     */
    public void showPrompt() {
        ThemeManager tm = host.theme();
        Dialog d = makeDialog(true);

        LinearLayout outer = UiHelper.vBox(ctx);
        int m = UiHelper.dp(ctx, 18);
        outer.setPadding(m, m, m, m);

        FrameLayout cardFrame = new FrameLayout(ctx);
        cardFrame.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 20)));
        cardFrame.setClipToOutline(true);

        LinearLayout inner = UiHelper.vBox(ctx);
        cardFrame.addView(inner, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        // Top Gradient Banner
        LinearLayout banner = UiHelper.vBox(ctx);
        banner.setGravity(Gravity.CENTER_HORIZONTAL);
        banner.setBackground(new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            new int[] { Color.parseColor("#12664f"), Color.parseColor("#287986") }
        ));
        banner.setPadding(UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 24), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 22));
        TextView ico = Icons.view(ctx, "graduation-cap", 30, Color.WHITE);
        ico.setGravity(Gravity.CENTER);
        banner.addView(ico, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        banner.addView(UiHelper.spacer(ctx, 8));
        TextView bt = UiHelper.text(ctx, "আপনার প্রোফাইল সম্পূর্ণ করুন", 17.5f, Color.WHITE, Fonts.bold(ctx));
        bt.setGravity(Gravity.CENTER);
        banner.addView(bt, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        banner.addView(UiHelper.spacer(ctx, 4));
        TextView bs = UiHelper.text(ctx, "ষষ্ঠ শ্রেণি থেকে HSC পর্যন্ত সবার জন্য পার্সোনালাইজড সিলেবাস!", 11.5f, Color.argb(230, 255, 255, 255), Fonts.reg(ctx));
        bs.setGravity(Gravity.CENTER);
        banner.addView(bs, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        inner.addView(banner);

        LinearLayout body = UiHelper.vBox(ctx);
        body.setPadding(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 18));

        String[] perks = {
            "নিজের শ্রেণি ও বিভাগ (বিজ্ঞান / মানবিক / ব্যবসায় শিক্ষা) বাছাই করুন",
            "NCTB-এর আসল বইয়ের সাবজেক্ট ও অধ্যায় অটোমেটিক লোড হবে",
            "অফলাইন ও অনলাইন (Firebase) দুই জায়গাতেই নিরাপদ সেভ থাকবে"
        };
        for (int i = 0; i < perks.length; i++) {
            LinearLayout r = UiHelper.hBox(ctx);
            r.addView(Icons.view(ctx, "circle-check", 13, tm.brand));
            r.addView(UiHelper.hSpacer(ctx, 8));
            r.addView(UiHelper.text(ctx, perks[i], 12f, tm.txt, Fonts.med(ctx)),
                UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            body.addView(r);
            if (i < perks.length - 1) body.addView(UiHelper.spacer(ctx, 9));
        }
        body.addView(UiHelper.spacer(ctx, 16));

        TextView goBtn = UiHelper.text(ctx, "এখনই সেটআপ করুন", 13.5f, Color.WHITE, Fonts.bold(ctx));
        goBtn.setGravity(Gravity.CENTER);
        goBtn.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 12)));
        goBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12));
        goBtn.setOnClickListener(v -> { d.dismiss(); showWizard(null); });
        body.addView(goBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        body.addView(UiHelper.spacer(ctx, 8));

        TextView skipBtn = UiHelper.text(ctx, "পরে করব / স্কিপ করুন", 12.5f, tm.txt2, Fonts.semi(ctx));
        skipBtn.setGravity(Gravity.CENTER);
        skipBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        skipBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10));
        skipBtn.setOnClickListener(v -> { d.dismiss(); listener.onSkip(); });
        body.addView(skipBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        inner.addView(body);
        outer.addView(cardFrame);
        d.setContentView(outer);
        if (d.getWindow() != null) {
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    /**
     * Full 4-step Academic Profile Personalization Wizard.
     */
    public void showWizard(AcademicProfile existing) {
        ThemeManager tm = host.theme();
        UserProfile up = host.profile();
        AcademicProfile draft = (existing != null) ? existing.copy()
            : (host.state().academic != null ? host.state().academic.copy()
               : AcademicProfile.defaultHsc(host.optionalSubject()));
        final boolean hadSelections = (existing != null && !existing.selectedSubjectIds.isEmpty())
            || (host.state().academic != null && host.state().academic.onboarded && !host.state().academic.selectedSubjectIds.isEmpty());

        final Set<String> chosenSubjects = new LinkedHashSet<>(draft.selectedSubjectIds);
        final String[] targetDate = { host.state().targetDate != null ? host.state().targetDate : "2026-06-30" };
        final String[] nameVal = { (up != null && up.fullName != null && !"গেস্ট শিক্ষার্থী".equals(up.fullName)) ? up.fullName : "" };
        final String[] schoolVal = { (up != null && up.college != null && !"শিক্ষা প্রতিষ্ঠান দেওয়া হয়নি".equals(up.college)) ? up.college : "" };

        Dialog d = makeDialog(true);
        LinearLayout outer = UiHelper.vBox(ctx);
        int m = UiHelper.dp(ctx, 12);
        outer.setPadding(m, m, m, m);

        LinearLayout card = UiHelper.vBox(ctx);
        card.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 20)));
        int cp = UiHelper.dp(ctx, 16);
        card.setPadding(cp, cp, cp, cp);

        // Header
        LinearLayout hdr = UiHelper.hBox(ctx);
        hdr.addView(Icons.view(ctx, "graduation-cap", 15, tm.brand));
        hdr.addView(UiHelper.hSpacer(ctx, 8));
        TextView hdrTitle = UiHelper.text(ctx, "একাডেমিক প্রোফাইল সেটআপ", 15.5f, tm.txt, Fonts.bold(ctx));
        hdr.addView(hdrTitle, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView xBtn = Icons.view(ctx, "xmark", 13.5f, tm.txt2);
        xBtn.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 8)));
        xBtn.setOnClickListener(v -> d.dismiss());
        hdr.addView(xBtn, UiHelper.lp(UiHelper.dp(ctx, 30), UiHelper.dp(ctx, 30)));
        card.addView(hdr);
        card.addView(UiHelper.spacer(ctx, 10));

        // Progress dots (4 steps)
        View[] dots = new View[4];
        LinearLayout dotsRow = UiHelper.hBox(ctx);
        dotsRow.setGravity(Gravity.CENTER);
        for (int i = 0; i < 4; i++) {
            dots[i] = new View(ctx);
            dotsRow.addView(dots[i], UiHelper.lp(0, UiHelper.dp(ctx, 5), 1));
            if (i < 3) dotsRow.addView(UiHelper.hSpacer(ctx, 6));
        }
        card.addView(dotsRow);
        card.addView(UiHelper.spacer(ctx, 12));

        // Scrollable step content
        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout stepHost = UiHelper.vBox(ctx);
        sv.addView(stepHost);
        card.addView(sv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 390)));
        card.addView(UiHelper.spacer(ctx, 12));

        // Footer buttons
        LinearLayout footer = UiHelper.hBox(ctx);
        TextView prevBtn = UiHelper.text(ctx, "পূর্ববর্তী", 13, tm.txt2, Fonts.bold(ctx));
        prevBtn.setGravity(Gravity.CENTER);
        prevBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 11)));
        prevBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11));

        TextView nextBtn = UiHelper.text(ctx, "পরবর্তী", 13, Color.WHITE, Fonts.bold(ctx));
        nextBtn.setGravity(Gravity.CENTER);
        nextBtn.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 11)));
        nextBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11));

        footer.addView(prevBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        footer.addView(UiHelper.hSpacer(ctx, 8));
        footer.addView(nextBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(footer);

        outer.addView(card);
        d.setContentView(outer);
        if (d.getWindow() != null) {
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        final int[] step = { 1 };
        final String[] initialClassGrpRel = { draft.classLevel + "|" + draft.group + "|" + draft.religion };
        final Runnable[] renderStep = new Runnable[1];

        renderStep[0] = () -> {
            stepHost.removeAllViews();
            sv.scrollTo(0, 0);
            for (int i = 0; i < 4; i++) {
                dots[i].setBackground(tm.round(i + 1 <= step[0] ? tm.brand : tm.line, UiHelper.dp(ctx, 99)));
            }
            prevBtn.setVisibility(step[0] == 1 ? View.GONE : View.VISIBLE);
            nextBtn.setText(step[0] == 4 ? "সম্পন্ন করুন" : "পরবর্তী");

            if (step[0] == 1) {
                // ---------- STEP 1: CLASS SELECTION ----------
                stepHost.addView(UiHelper.text(ctx, "১. আপনি কোন শ্রেণিতে পড়েন?", 15, tm.txt, Fonts.bold(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 4));
                stepHost.addView(UiHelper.text(ctx, "আপনার শ্রেণি নির্বাচন করুন, আমরা সে অনুযায়ী NCTB সিলেবাস সাজিয়ে দেব।", 11.5f, tm.txt2, Fonts.reg(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 12));

                for (CurriculumRepository.ClassDef c : CurriculumRepository.getClasses()) {
                    boolean on = c.id.equals(draft.classLevel);
                    LinearLayout row = UiHelper.hBox(ctx);
                    row.setBackground(tm.roundBorder(on ? tm.brandSoft : tm.surface2,
                        on ? tm.brand : tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
                    row.setPadding(UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 12));

                    TextView badge = UiHelper.text(ctx, c.badge, 11.5f, on ? Color.WHITE : tm.brand, Fonts.bold(ctx));
                    badge.setGravity(Gravity.CENTER);
                    badge.setBackground(tm.round(on ? tm.brand : tm.brandSoft, UiHelper.dp(ctx, 9)));
                    row.addView(badge, UiHelper.lp(UiHelper.dp(ctx, 46), UiHelper.dp(ctx, 36)));
                    row.addView(UiHelper.hSpacer(ctx, 12));

                    LinearLayout info = UiHelper.vBox(ctx);
                    info.addView(UiHelper.text(ctx, c.name, 13.5f, on ? tm.brand : tm.txt, Fonts.bold(ctx)));
                    String hint = c.hasGroups ? "বিজ্ঞান / মানবিক / ব্যবসায় শিক্ষা" : "সাধারণ NCTB শিক্ষাক্রম";
                    info.addView(UiHelper.text(ctx, hint, 11, tm.txt2, Fonts.reg(ctx)));
                    row.addView(info, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

                    row.addView(Icons.view(ctx, on ? "circle-check" : "chevron-right", 14, on ? tm.brand : tm.txt3));
                    row.setOnClickListener(v -> {
                        draft.classLevel = c.id;
                        if (!c.hasGroups) draft.group = "general";
                        else if ("general".equals(draft.group)) draft.group = "science";
                        UiHelper.buzz(ctx, 8);
                        renderStep[0].run();
                    });
                    stepHost.addView(row);
                    stepHost.addView(UiHelper.spacer(ctx, 8));
                }
            } else if (step[0] == 2) {
                // ---------- STEP 2: GROUP, RELIGION & BOARD ----------
                boolean hasGrp = CurriculumRepository.classHasGroups(draft.classLevel);
                boolean hasRel = CurriculumRepository.classHasReligion(draft.classLevel);

                stepHost.addView(UiHelper.text(ctx, "২. বিভাগ ও শিক্ষাগত তথ্য", 15, tm.txt, Fonts.bold(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 4));
                stepHost.addView(UiHelper.text(ctx, CurriculumRepository.getClassBnName(draft.classLevel) + "-এর জন্য তথ্য বাছাই করুন।", 11.5f, tm.txt2, Fonts.reg(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 12));

                if (hasGrp) {
                    stepHost.addView(UiHelper.text(ctx, "আপনার বিভাগ নির্বাচন করুন:", 12.5f, tm.txt, Fonts.bold(ctx)));
                    stepHost.addView(UiHelper.spacer(ctx, 7));
                    for (CurriculumRepository.GroupDef g : CurriculumRepository.getGroups()) {
                        boolean on = g.id.equals(draft.group);
                        LinearLayout row = UiHelper.hBox(ctx);
                        row.setBackground(tm.roundBorder(on ? tm.brandSoft : tm.surface2,
                            on ? tm.brand : tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 11)));
                        row.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
                        row.addView(Icons.view(ctx, g.icon, 14, on ? tm.brand : tm.txt2));
                        row.addView(UiHelper.hSpacer(ctx, 10));
                        row.addView(UiHelper.text(ctx, g.name, 13, on ? tm.brand : tm.txt, Fonts.bold(ctx)),
                            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        row.addView(Icons.view(ctx, "circle-check", 14, on ? tm.brand : Color.TRANSPARENT));
                        row.setOnClickListener(v -> {
                            draft.group = g.id;
                            UiHelper.buzz(ctx, 8);
                            renderStep[0].run();
                        });
                        stepHost.addView(row);
                        stepHost.addView(UiHelper.spacer(ctx, 7));
                    }
                    stepHost.addView(UiHelper.spacer(ctx, 6));
                }

                if (hasRel) {
                    stepHost.addView(UiHelper.text(ctx, "ধর্ম ও নৈতিক শিক্ষা বিষয়:", 12.5f, tm.txt, Fonts.bold(ctx)));
                    stepHost.addView(UiHelper.spacer(ctx, 7));
                    for (CurriculumRepository.ReligionDef r : CurriculumRepository.getReligions()) {
                        boolean on = r.id.equals(draft.religion);
                        LinearLayout row = UiHelper.hBox(ctx);
                        row.setBackground(tm.roundBorder(on ? tm.brandSoft : tm.surface2,
                            on ? tm.brand : tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
                        row.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9));
                        row.addView(UiHelper.text(ctx, r.name, 12.5f, on ? tm.brand : tm.txt, Fonts.semi(ctx)),
                            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        row.addView(Icons.view(ctx, "circle-check", 13, on ? tm.brand : Color.TRANSPARENT));
                        row.setOnClickListener(v -> {
                            draft.religion = r.id;
                            UiHelper.buzz(ctx, 6);
                            renderStep[0].run();
                        });
                        stepHost.addView(row);
                        stepHost.addView(UiHelper.spacer(ctx, 6));
                    }
                    stepHost.addView(UiHelper.spacer(ctx, 6));
                }

                // Board selector row
                stepHost.addView(UiHelper.text(ctx, "শিক্ষা বোর্ড (ঐচ্ছিক):", 12.5f, tm.txt, Fonts.bold(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 6));
                TextView boardBtn = UiHelper.text(ctx, draft.board, 12.5f, tm.txt, Fonts.semi(ctx));
                boardBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
                boardBtn.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11));
                boardBtn.setOnClickListener(v -> {
                    List<String> boards = CurriculumRepository.getBoards();
                    String[] arr = boards.toArray(new String[0]);
                    new android.app.AlertDialog.Builder(ctx)
                        .setTitle("শিক্ষা বোর্ড নির্বাচন করুন")
                        .setItems(arr, (dlg, which) -> {
                            draft.board = arr[which];
                            boardBtn.setText(draft.board);
                        }).show();
                });
                stepHost.addView(boardBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            } else if (step[0] == 3) {
                // ---------- STEP 3: FULL SUBJECT MULTI-SELECT (ALL GROUPS) ----------
                if (!CurriculumRepository.isLoaded()) {
                    stepHost.addView(UiHelper.text(ctx, "৩. আপনার সব বই নির্বাচন করুন", 15, tm.txt, Fonts.bold(ctx)));
                    stepHost.addView(UiHelper.spacer(ctx, 14));
                    stepHost.addView(UiHelper.text(ctx,
                        "ফায়ারবেস থেকে সর্বশেষ বই ও অধ্যায়ের তালিকা লোড হচ্ছে...",
                        12.5f, tm.brand, Fonts.semi(ctx)));
                    stepHost.addView(UiHelper.spacer(ctx, 10));
                    TextView retryBtn = UiHelper.text(ctx, "আবার চেষ্টা করুন", 12, Color.WHITE, Fonts.bold(ctx));
                    retryBtn.setGravity(Gravity.CENTER);
                    retryBtn.setBackground(tm.round(tm.brand, UiHelper.dp(ctx, 10)));
                    retryBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10));
                    retryBtn.setVisibility(View.GONE);
                    retryBtn.setOnClickListener(v -> renderStep[0].run());
                    stepHost.addView(retryBtn);
                    CurriculumRepository.fetchFromFirebaseAsync(ctx, ok -> {
                        if (ok) {
                            if (chosenSubjects.isEmpty()) {
                                chosenSubjects.addAll(CurriculumRepository.getDefaultSubjectIds(
                                    draft.classLevel, draft.group, draft.religion));
                            }
                            renderStep[0].run();
                        } else {
                            retryBtn.setVisibility(View.VISIBLE);
                            host.toast("ইন্টারনেট সংযোগ চেক করুন এবং আবার চেষ্টা করুন", "warn");
                        }
                    });
                    return;
                }
                List<CurriculumRepository.SubjectDef> avail = CurriculumRepository.getAvailableSubjects(
                    draft.classLevel, draft.group, draft.religion);

                stepHost.addView(UiHelper.text(ctx, "৩. আপনার সব বই নির্বাচন করুন", 15, tm.txt, Fonts.bold(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 3));
                stepHost.addView(UiHelper.text(ctx,
                    "এই শ্রেণির সব বিভাগের ও ঐচ্ছিক বই নিচে দেওয়া আছে। আপনার যেসব বই আছে, সেগুলো টিক দিন।",
                    11.2f, tm.txt2, Fonts.reg(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 6));

                TextView counter = UiHelper.text(ctx, "", 12, tm.brand, Fonts.bold(ctx));
                stepHost.addView(counter);
                stepHost.addView(UiHelper.spacer(ctx, 8));

                EditText searchIn = makeInput("বইয়ের নাম লিখে খুঁজুন (যেমন: কৃষি, অর্থনীতি)...", "", InputType.TYPE_CLASS_TEXT);
                stepHost.addView(searchIn);
                stepHost.addView(UiHelper.spacer(ctx, 10));

                LinearLayout listHost = UiHelper.vBox(ctx);
                stepHost.addView(listHost);

                final Runnable updateCounter = () -> {
                    int chCount = 0, subCount = 0;
                    for (CurriculumRepository.SubjectDef s : avail) {
                        if (chosenSubjects.contains(s.subject.id)) {
                            subCount++;
                            chCount += s.subject.chapters.size();
                        }
                    }
                    counter.setText("নির্বাচিত: " + SyllabusData.bn(subCount) + "টি বিষয় • " + SyllabusData.bn(chCount) + "টি অধ্যায় (মোট " + SyllabusData.bn(avail.size()) + "টি বই)");
                };

                final String[] query = { "" };
                final Runnable paintList = () -> {
                    listHost.removeAllViews();
                    String q = query[0].trim().toLowerCase(Locale.ROOT);
                    String lastSec = null;
                    int shown = 0;
                    for (CurriculumRepository.SubjectDef sd : avail) {
                        String sname = sd.subject.subject;
                        String grpBadge = groupBadgeLabel(sd.group);
                        if (!q.isEmpty() && !sname.toLowerCase(Locale.ROOT).contains(q)
                                && !grpBadge.toLowerCase(Locale.ROOT).contains(q)
                                && !(sd.tag != null && sd.tag.toLowerCase(Locale.ROOT).contains(q))) {
                            continue;
                        }
                        shown++;
                        if (q.isEmpty()) {
                            String secKey = "common".equals(sd.group) ? "আবশ্যিক ও সহায়ক বিষয়"
                                : ("optional".equals(sd.group) ? "ঐচ্ছিক / ৪র্থ বিষয় (সব বিভাগের জন্য)"
                                : ("religion".equals(sd.group) ? "ধর্ম ও নৈতিক শিক্ষা"
                                : (sd.group.equals(draft.group) ? "আপনার বিভাগের বিষয় (" + grpBadge + ")"
                                : "অন্যান্য বিভাগের বিষয় (" + grpBadge + ")")));
                            if (!secKey.equals(lastSec)) {
                                lastSec = secKey;
                                if (listHost.getChildCount() > 0) listHost.addView(UiHelper.spacer(ctx, 8));
                                TextView secTv = UiHelper.text(ctx, secKey, 11.5f, tm.brand, Fonts.bold(ctx));
                                secTv.setPadding(UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 2), 0, UiHelper.dp(ctx, 5));
                                listHost.addView(secTv);
                            }
                        }

                        LinearLayout row = UiHelper.hBox(ctx);
                        int padH = UiHelper.dp(ctx, 11), padV = UiHelper.dp(ctx, 10);
                        row.setPadding(padH, padV, padH, padV);

                        TextView chk = Icons.view(ctx, "check", 9.5f, Color.TRANSPARENT);
                        row.addView(chk, UiHelper.lp(UiHelper.dp(ctx, 19), UiHelper.dp(ctx, 19)));
                        row.addView(UiHelper.hSpacer(ctx, 10));

                        TextView ico = Icons.view(ctx, sd.subject.icon, 13, tm.txt2);
                        row.addView(ico, UiHelper.lp(UiHelper.dp(ctx, 18), LinearLayout.LayoutParams.WRAP_CONTENT));
                        row.addView(UiHelper.hSpacer(ctx, 8));

                        LinearLayout info = UiHelper.vBox(ctx);
                        TextView titleTv = UiHelper.text(ctx, sname, 12.5f, tm.txt, Fonts.bold(ctx));
                        info.addView(titleTv);
                        String meta = SyllabusData.bn(sd.subject.chapters.size()) + "টি অধ্যায় • " + grpBadge
                            + (sd.tag != null && !sd.tag.isEmpty() ? " • " + sd.tag : "");
                        info.addView(UiHelper.text(ctx, meta, 10.5f, tm.txt2, Fonts.reg(ctx)));
                        row.addView(info, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

                        Runnable styleRow = () -> {
                            boolean on = chosenSubjects.contains(sd.subject.id);
                            row.setBackground(tm.roundBorder(on ? tm.brandSoft : tm.surface2,
                                on ? tm.brand : tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 11)));
                            chk.setTextColor(on ? Color.WHITE : Color.TRANSPARENT);
                            chk.setBackground(on ? tm.round(tm.brand, UiHelper.dp(ctx, 6))
                                : tm.roundBorder(Color.TRANSPARENT, tm.line, UiHelper.dp(ctx, 1.5f), UiHelper.dp(ctx, 6)));
                            ico.setTextColor(on ? tm.brand : tm.txt2);
                            titleTv.setTextColor(on ? tm.brand : tm.txt);
                        };
                        styleRow.run();

                        row.setOnClickListener(v -> {
                            if (chosenSubjects.contains(sd.subject.id)) chosenSubjects.remove(sd.subject.id);
                            else chosenSubjects.add(sd.subject.id);
                            UiHelper.buzz(ctx, 6);
                            styleRow.run();
                            updateCounter.run();
                        });
                        listHost.addView(row);
                        listHost.addView(UiHelper.spacer(ctx, 7));
                    }
                    if (shown == 0) {
                        listHost.addView(UiHelper.text(ctx, "এই নামে কোনো বই পাওয়া যায়নি।", 12, tm.txt2, Fonts.reg(ctx)));
                    }
                };

                updateCounter.run();
                paintList.run();
                searchIn.addTextChangedListener(new SimpleWatcher(s -> {
                    query[0] = s;
                    paintList.run();
                }));
            } else {
                // ---------- STEP 4: SMART EXAM YEAR AUTO-CALCULATOR & PERSONALIZE ----------
                boolean isHsc = "hsc".equals(draft.classLevel);
                boolean isSsc = "ssc".equals(draft.classLevel);
                int cycleYears = isHsc ? 2 : 1;
                Calendar nowCal = Calendar.getInstance();
                int curYear = nowCal.get(Calendar.YEAR);
                int curMonth = nowCal.get(Calendar.MONTH); // 0..11

                // Build smart year choices (Class 6-10: 1yr cycle; HSC: 2yr cycle)
                int[] yearChoices = isHsc
                    ? new int[] { curYear, curYear + 1, curYear + 2 }
                    : new int[] { curYear, curYear + 1 };

                // Initialize default examYear cleanly if missing or outdated
                int selYear = curYear;
                try { selYear = Integer.parseInt(draft.examYear); } catch (Exception ignored) {}
                boolean validChoice = false;
                for (int y : yearChoices) if (y == selYear) validChoice = true;
                if (!validChoice) {
                    if (isHsc) selYear = (curMonth >= 6) ? curYear + 2 : curYear + 1;
                    else if (isSsc) selYear = (curMonth >= 2) ? curYear + 1 : curYear;
                    else selYear = (curMonth >= 10) ? curYear + 1 : curYear;
                    draft.examYear = String.valueOf(selYear);
                    targetDate[0] = computeSmartTargetDate(draft.classLevel, selYear, curYear, curMonth);
                }

                stepHost.addView(UiHelper.text(ctx, "৪. পরীক্ষার সাল ও লক্ষ্য", 15, tm.txt, Fonts.bold(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 4));
                stepHost.addView(UiHelper.text(ctx,
                    (isHsc ? "একাদশ-দ্বাদশ (HSC) সাধারণত ২ বছরের প্রস্তুতি চক্র।" : "ষষ্ঠ–দশম শ্রেণি সাধারণত ১ বছরের প্রস্তুতি চক্র।")
                        + " আপনার পরীক্ষার সাল জানালে বাকি সময় অটোমেটিক হিসাব হবে!",
                    11.5f, tm.txt2, Fonts.reg(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 11));

                stepHost.addView(UiHelper.text(ctx, "আপনি কোন সালে পরীক্ষা দেবেন?", 12.5f, tm.txt, Fonts.bold(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 7));

                LinearLayout yrRow = UiHelper.hBox(ctx);
                for (int i = 0; i < yearChoices.length; i++) {
                    final int yr = yearChoices[i];
                    boolean on = String.valueOf(yr).equals(draft.examYear);
                    TextView chip = UiHelper.text(ctx, SyllabusData.bn(yr), 13.5f, on ? Color.WHITE : tm.txt2, Fonts.bold(ctx));
                    chip.setGravity(Gravity.CENTER);
                    chip.setBackground(on ? tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 10))
                        : tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
                    chip.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10));
                    chip.setOnClickListener(v -> {
                        draft.examYear = String.valueOf(yr);
                        targetDate[0] = computeSmartTargetDate(draft.classLevel, yr, curYear, curMonth);
                        UiHelper.buzz(ctx, 8);
                        renderStep[0].run();
                    });
                    yrRow.addView(chip, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    if (i < yearChoices.length - 1) yrRow.addView(UiHelper.hSpacer(ctx, 8));
                }
                stepHost.addView(yrRow);
                stepHost.addView(UiHelper.spacer(ctx, 10));

                // Live Auto-Calculated Remaining Time Card
                int daysLeft = Math.max(0, SyllabusData.daysBetween(SyllabusData.todayStr(), targetDate[0]));
                int totalCycleDays = cycleYears * 365;
                int elapsedDays = Math.max(0, totalCycleDays - daysLeft);
                int remMonths = daysLeft / 30;
                int remDays = daysLeft % 30;
                int elapsedMonths = elapsedDays / 30;

                LinearLayout calcBox = UiHelper.vBox(ctx);
                calcBox.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 11)));
                calcBox.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11));
                LinearLayout ch = UiHelper.hBox(ctx);
                ch.addView(Icons.view(ctx, "hourglass-half", 12, tm.amber));
                ch.addView(UiHelper.hSpacer(ctx, 6));
                ch.addView(UiHelper.text(ctx, "অটো-ক্যালকুলেটেড টার্গেট সময়", 12, tm.amber, Fonts.bold(ctx)));
                calcBox.addView(ch);
                calcBox.addView(UiHelper.spacer(ctx, 4));
                calcBox.addView(UiHelper.text(ctx,
                    "টার্গেট তারিখ: " + SyllabusData.bn(targetDate[0]) + "  •  বাকি: "
                        + SyllabusData.bn(remMonths) + " মাস " + SyllabusData.bn(remDays) + " দিন (" + SyllabusData.bn(daysLeft) + " দিন)",
                    11.8f, tm.txt, Fonts.semi(ctx)));
                String cycleNote = "মোট চক্র: " + SyllabusData.bn(cycleYears) + " বছর"
                    + (elapsedMonths > 0 ? " • ইতোমধ্যে প্রায় " + SyllabusData.bn(elapsedMonths) + " মাস অতিবাহিত" : " • একদম শুরু থেকেই প্রস্তুতি!");
                calcBox.addView(UiHelper.text(ctx, cycleNote, 11, tm.txt2, Fonts.reg(ctx)));
                calcBox.addView(UiHelper.spacer(ctx, 6));

                TextView customDateBtn = UiHelper.text(ctx, "তারিখ নিজে পরিবর্তন করুন (কাস্টম)", 11.5f, tm.brand, Fonts.bold(ctx));
                customDateBtn.setPadding(0, UiHelper.dp(ctx, 3), 0, UiHelper.dp(ctx, 2));
                customDateBtn.setOnClickListener(v -> {
                    Calendar cal = Calendar.getInstance();
                    try {
                        String[] p = targetDate[0].split("-");
                        cal.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
                    } catch (Exception ignored) {}
                    new DatePickerDialog(ctx, (dp, y, mo, dy) -> {
                        targetDate[0] = String.format(Locale.US, "%04d-%02d-%02d", y, mo + 1, dy);
                        draft.examYear = String.valueOf(y);
                        renderStep[0].run();
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
                });
                calcBox.addView(customDateBtn);
                stepHost.addView(calcBox);
                stepHost.addView(UiHelper.spacer(ctx, 11));

                EditText nameIn = makeInput("আপনার নাম (ঐচ্ছিক)", nameVal[0], InputType.TYPE_CLASS_TEXT);
                EditText schoolIn = makeInput("স্কুল / কলেজের নাম (ঐচ্ছিক)", schoolVal[0], InputType.TYPE_CLASS_TEXT);
                nameIn.addTextChangedListener(new SimpleWatcher(s -> nameVal[0] = s));
                schoolIn.addTextChangedListener(new SimpleWatcher(s -> schoolVal[0] = s));

                stepHost.addView(UiHelper.text(ctx, "নাম ও শিক্ষা প্রতিষ্ঠান", 11.5f, tm.txt2, Fonts.semi(ctx)));
                stepHost.addView(UiHelper.spacer(ctx, 4));
                stepHost.addView(nameIn);
                stepHost.addView(UiHelper.spacer(ctx, 8));
                stepHost.addView(schoolIn);
                stepHost.addView(UiHelper.spacer(ctx, 12));

                // Summary Card
                int totCh = CurriculumRepository.countChaptersForIds(chosenSubjects);
                LinearLayout sum = UiHelper.vBox(ctx);
                sum.setBackground(tm.roundBorder(tm.brandSoft, tm.brand, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
                sum.setPadding(UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 11));
                sum.addView(UiHelper.text(ctx, "আপনার প্রোফাইল সারাংশ", 12, tm.brand, Fonts.bold(ctx)));
                sum.addView(UiHelper.spacer(ctx, 3));
                String grpStr = CurriculumRepository.classHasGroups(draft.classLevel)
                    ? " • " + CurriculumRepository.getGroupLabel(draft.group) : "";
                sum.addView(UiHelper.text(ctx,
                    CurriculumRepository.getClassBnName(draft.classLevel) + grpStr + " • পরীক্ষা " + SyllabusData.bn(draft.examYear),
                    13f, tm.txt, Fonts.bold(ctx)));
                sum.addView(UiHelper.text(ctx,
                    "মোট " + SyllabusData.bn(chosenSubjects.size()) + "টি বিষয় • " + SyllabusData.bn(totCh) + "টি অধ্যায় • বোর্ড: " + draft.board,
                    11.5f, tm.txt2, Fonts.med(ctx)));
                stepHost.addView(sum);
            }
        };

        prevBtn.setOnClickListener(v -> {
            if (step[0] > 1) {
                step[0]--;
                renderStep[0].run();
            }
        });

        nextBtn.setOnClickListener(v -> {
            if (step[0] == 1) {
                step[0] = 2;
                renderStep[0].run();
            } else if (step[0] == 2) {
                String nowKey = draft.classLevel + "|" + draft.group + "|" + draft.religion;
                if (!nowKey.equals(initialClassGrpRel[0]) || !hadSelections || chosenSubjects.isEmpty()) {
                    chosenSubjects.clear();
                    chosenSubjects.addAll(CurriculumRepository.getDefaultSubjectIds(
                        draft.classLevel, draft.group, draft.religion));
                    initialClassGrpRel[0] = nowKey;
                }
                step[0] = 3;
                renderStep[0].run();
            } else if (step[0] == 3) {
                if (chosenSubjects.isEmpty()) {
                    host.toast("কমপক্ষে একটি সাবজেক্ট নির্বাচন করুন", "warn");
                    return;
                }
                step[0] = 4;
                renderStep[0].run();
            } else {
                draft.selectedSubjectIds = new ArrayList<>(chosenSubjects);
                draft.onboarded = true;
                draft.skipped = false;
                draft.updatedAt = System.currentTimeMillis();
                d.dismiss();
                listener.onComplete(draft, targetDate[0], nameVal[0].trim(), schoolVal[0].trim());
            }
        });

        renderStep[0].run();
        d.show();
    }

    private String computeSmartTargetDate(String classLevel, int examYear, int curYear, int curMonth) {
        String candidate;
        if ("hsc".equals(classLevel)) {
            // Typical HSC Board Exam window: June 30
            candidate = examYear + "-06-30";
        } else if ("ssc".equals(classLevel)) {
            // Typical SSC Board Exam window: Feb 15
            candidate = examYear + "-02-15";
        } else {
            // Class 6-8 Annual Exam window: Nov 30
            candidate = examYear + "-11-30";
        }
        int d = SyllabusData.daysBetween(SyllabusData.todayStr(), candidate);
        if (d <= 0) {
            // Selected year's typical date already passed — use end of current year or next year's date
            if (examYear == curYear && curMonth < 11) return examYear + "-12-15";
            return (examYear + 1) + ("hsc".equals(classLevel) ? "-06-30" : ("ssc".equals(classLevel) ? "-02-15" : "-11-30"));
        }
        return candidate;
    }

    private String groupBadgeLabel(String group) {
        if ("common".equals(group)) return "আবশ্যিক";
        if ("science".equals(group)) return "বিজ্ঞান";
        if ("humanities".equals(group)) return "মানবিক";
        if ("business".equals(group)) return "ব্যবসায় শিক্ষা";
        if ("optional".equals(group)) return "ঐচ্ছিক";
        if ("religion".equals(group)) return "ধর্ম শিক্ষা";
        return "সাধারণ";
    }

    private EditText makeInput(String hint, String value, int inputType) {
        ThemeManager tm = host.theme();
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(tm.txt3);
        if (value != null) et.setText(value);
        et.setTextColor(tm.txt);
        et.setTextSize(13f);
        et.setTypeface(Fonts.reg(ctx));
        et.setSingleLine(true);
        et.setInputType(inputType);
        et.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        et.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
        return et;
    }

    private static class SimpleWatcher implements android.text.TextWatcher {
        interface StrCb { void on(String s); }
        private final StrCb cb;
        SimpleWatcher(StrCb cb) { this.cb = cb; }
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
        @Override public void afterTextChanged(android.text.Editable s) { cb.on(s.toString()); }
    }
}
