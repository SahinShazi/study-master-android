package com.studymaster.hsc.ui;

import android.app.DatePickerDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.data.AcademicProfile;
import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.CurriculumRepository;
import com.studymaster.hsc.data.SyllabusData;

import java.util.Calendar;
import java.util.Locale;

/**
 * Redesigned grouped Native Settings screen (Optional Subject Switch cleanly removed).
 * Looks sharp and cohesive in both Dark Mode and Light Mode.
 */
public class SettingsTab {
    private final Context ctx;
    private final AppHost host;
    private final ScrollView scroll;
    private final LinearLayout root;

    public SettingsTab(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        root = UiHelper.vBox(ctx);
        int p = UiHelper.dp(ctx, 14);
        root.setPadding(p, UiHelper.dp(ctx, 10), p, UiHelper.dp(ctx, 100));
        scroll.addView(root);
        render();
    }

    public View view() { return scroll; }

    public void render() {
        root.removeAllViews();
        ThemeManager tm = host.theme();
        AppState s = host.state();
        boolean loggedIn = host.firebase().isLoggedIn();
        AcademicProfile ap = s.academic;

        // ---------- SECTION 1: ACADEMIC ----------
        addSectionLabel(tm, "একাডেমিক ও সিলেবাস");
        String clsBn = CurriculumRepository.getClassBnName(ap != null ? ap.classLevel : "hsc");
        String grpStr = (ap != null && CurriculumRepository.classHasGroups(ap.classLevel))
            ? " • " + CurriculumRepository.getGroupLabel(ap.group) : "";
        String boardStr = (ap != null && ap.board != null && !ap.board.isEmpty()) ? ap.board : "সাধারণ (NCTB)";

        LinearLayout acadCard = UiHelper.card(ctx, tm, 15);
        LinearLayout acTop = UiHelper.hBox(ctx);
        TextView acIcon = Icons.view(ctx, "graduation-cap", 17, Color.WHITE);
        acIcon.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 11)));
        acTop.addView(acIcon, UiHelper.lp(UiHelper.dp(ctx, 42), UiHelper.dp(ctx, 42)));
        acTop.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout acInfo = UiHelper.vBox(ctx);
        acInfo.addView(UiHelper.text(ctx, clsBn + grpStr, 14.5f, tm.txt, Fonts.bold(ctx)));
        acInfo.addView(UiHelper.text(ctx,
            SyllabusData.bn(host.activeSyllabus().size()) + "টি বিষয় • "
                + SyllabusData.bn(host.totalChapters()) + "টি অধ্যায় • " + boardStr,
            11.5f, tm.txt2, Fonts.med(ctx)));
        acTop.addView(acInfo, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        acadCard.addView(acTop);
        acadCard.addView(UiHelper.spacer(ctx, 12));

        LinearLayout acadBtn = btnRow(tm, "sliders", "ক্লাস, বিভাগ ও সাবজেক্ট পরিবর্তন", Color.WHITE, tm.brand, tm.brand);
        acadBtn.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 12)));
        acadBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openOnboardingWizard(); });
        acadCard.addView(acadBtn);
        acadCard.addView(UiHelper.spacer(ctx, 8));

        if (host.remoteConfig() == null || host.remoteConfig().get().routineEnabled) {
            LinearLayout rtBtn = btnRow(tm, "calendar-day", "ক্লাস রুটিন সাজান / পরিবর্তন করুন", tm.brand,
                tm.brandSoft, ThemeManager.withAlpha(tm.brand, 110));
            rtBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openRoutineEditor(); });
            acadCard.addView(rtBtn);
        }
        root.addView(acadCard);
        root.addView(UiHelper.spacer(ctx, 14));

        // ---------- SECTION 2: STUDY TARGETS ----------
        addSectionLabel(tm, "পরীক্ষা ও রিভিশন লক্ষ্য");
        LinearLayout targetCard = UiHelper.card(ctx, tm, 15);

        // Exam Date row
        targetCard.addView(titleRow(tm, "calendar-check", tm.brand, "পরীক্ষার টার্গেট তারিখ"));
        targetCard.addView(UiHelper.spacer(ctx, 4));
        targetCard.addView(UiHelper.text(ctx, "পড়ার গতি ও বাকি দিন এই তারিখ অনুযায়ী হিসাব হবে।", 11.5f, tm.txt2, Fonts.reg(ctx)));
        targetCard.addView(UiHelper.spacer(ctx, 9));

        LinearLayout dateRow = UiHelper.hBox(ctx);
        TextView dateField = UiHelper.text(ctx, s.targetDate, 13.5f, tm.txt, Fonts.numSemi(ctx));
        dateField.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        dateField.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
        dateField.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            try {
                String[] parts = s.targetDate.split("-");
                cal.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[2]));
            } catch (Exception ignored) {}
            new DatePickerDialog(ctx, (dp, y, m, d) -> {
                String chosen = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d);
                dateField.setText(chosen);
                s.targetDate = chosen;
                host.save(true);
                host.refreshStatsOnly();
                host.toast("🎯 টার্গেট তারিখ সেভ হয়েছে", "ok");
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });
        dateRow.addView(dateField, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        dateRow.addView(UiHelper.hSpacer(ctx, 8));
        LinearLayout dSave = btnRow(tm, "check", "বদলান", Color.WHITE, tm.brand, tm.brand);
        dSave.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 10)));
        dSave.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10));
        dSave.setOnClickListener(v -> dateField.performClick());
        dateRow.addView(dSave);
        targetCard.addView(dateRow);

        targetCard.addView(UiHelper.spacer(ctx, 14));
        targetCard.addView(UiHelper.divider(ctx, tm.line));
        targetCard.addView(UiHelper.spacer(ctx, 14));

        // Revision Gap row
        targetCard.addView(titleRow(tm, "bell", tm.amber, "ফাইনাল রিভিশন রিমাইন্ডার"));
        targetCard.addView(UiHelper.spacer(ctx, 4));
        targetCard.addView(UiHelper.text(ctx, "৫টি স্টেপ শেষ হওয়ার কত দিন পর রিভিশন সতর্কতা আসবে:", 11.5f, tm.txt2, Fonts.reg(ctx)));
        targetCard.addView(UiHelper.spacer(ctx, 9));

        LinearLayout revRow = UiHelper.hBox(ctx);
        EditText revInput = new EditText(ctx);
        revInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        revInput.setText(String.valueOf(s.revGapDays > 0 ? s.revGapDays : 7));
        revInput.setTextColor(tm.txt);
        revInput.setHint("যেমন: 7");
        revInput.setHintTextColor(tm.txt3);
        revInput.setTextSize(13.5f);
        revInput.setTypeface(Fonts.numSemi(ctx));
        revInput.setIncludeFontPadding(true);
        revInput.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        revInput.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
        revRow.addView(revInput, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        revRow.addView(UiHelper.hSpacer(ctx, 8));
        LinearLayout rSave = btnRow(tm, "check", "সেভ", Color.WHITE, tm.brand, tm.brand);
        rSave.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 10)));
        rSave.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 10));
        rSave.setOnClickListener(v -> {
            int days = 7;
            try { days = Math.max(1, Math.min(60, Integer.parseInt(revInput.getText().toString().trim()))); }
            catch (Exception ignored) {}
            s.revGapDays = days;
            revInput.setText(String.valueOf(days));
            host.save(true);
            host.refreshStatsOnly();
            host.toast("⏰ " + SyllabusData.bn(days) + " দিন পর রিভিশন রিমাইন্ডার সেট হয়েছে!", "ok");
        });
        revRow.addView(rSave);
        targetCard.addView(revRow);
        root.addView(targetCard);
        root.addView(UiHelper.spacer(ctx, 14));

        // ---------- SECTION 3: ACCOUNT & CLOUD SYNC ----------
        addSectionLabel(tm, "অ্যাকাউন্ট ও ক্লাউড সিঙ্ক");
        LinearLayout accCard = UiHelper.card(ctx, tm, 15);
        LinearLayout infoBox = UiHelper.hBox(ctx);
        infoBox.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 12)));
        infoBox.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11));
        TextView uIcon = Icons.view(ctx, loggedIn ? "user-check" : "user", 15, loggedIn ? tm.brand : tm.txt2);
        uIcon.setBackground(tm.round(loggedIn ? tm.brandSoft : tm.surface, UiHelper.dp(ctx, 10)));
        infoBox.addView(uIcon, UiHelper.lp(UiHelper.dp(ctx, 36), UiHelper.dp(ctx, 36)));
        infoBox.addView(UiHelper.hSpacer(ctx, 10));
        LinearLayout uTxt = UiHelper.vBox(ctx);
        uTxt.addView(UiHelper.text(ctx,
            loggedIn ? (host.firebase().getCurrentEmail() != null ? host.firebase().getCurrentEmail() : "ইমেইল পাওয়া যায়নি")
                     : "গেস্ট মোড (অফলাইন)",
            12.8f, tm.txt, Fonts.bold(ctx)));
        uTxt.addView(UiHelper.text(ctx,
            (host.remoteConfig() != null && !host.remoteConfig().get().cloudSyncEnabled)
                ? "অ্যাডমিন কর্তৃক ক্লাউড সিঙ্ক সাময়িক বন্ধ (অফলাইন মোড)"
                : (loggedIn ? "UID: " + host.firebase().getCurrentUid() : "ডেটা সরাসরি ফোনের মেমোরিতে সংরক্ষিত"),
            10.8f, tm.txt2, Fonts.reg(ctx)));
        infoBox.addView(uTxt, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        accCard.addView(infoBox);
        accCard.addView(UiHelper.spacer(ctx, 11));

        if (loggedIn) {
            accCard.addView(UiHelper.text(ctx, "পাসওয়ার্ড পরিবর্তন করুন", 12, tm.txt2, Fonts.semi(ctx)));
            accCard.addView(UiHelper.spacer(ctx, 6));
            LinearLayout pwRow = UiHelper.hBox(ctx);
            EditText pwInput = new EditText(ctx);
            pwInput.setHint("নতুন পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)");
            pwInput.setHintTextColor(tm.txt3);
            pwInput.setTextColor(tm.txt);
            pwInput.setTextSize(12.5f);
            pwInput.setTypeface(Fonts.reg(ctx));
            pwInput.setIncludeFontPadding(true);
            pwInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            pwInput.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
            pwInput.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9));
            pwRow.addView(pwInput, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            pwRow.addView(UiHelper.hSpacer(ctx, 8));

            TextView pwBtn = UiHelper.text(ctx, "আপডেট", 12, Color.WHITE, Fonts.bold(ctx));
            pwBtn.setBackground(tm.round(tm.brand, UiHelper.dp(ctx, 10)));
            pwBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10));
            pwBtn.setOnClickListener(v -> host.handleChangePassword(pwInput.getText().toString().trim()));
            pwRow.addView(pwBtn);
            accCard.addView(pwRow);
            accCard.addView(UiHelper.spacer(ctx, 10));

            LinearLayout loBtn = btnRow(tm, "arrow-right-from-bracket", "লগআউট করুন", tm.rose,
                ThemeManager.withAlpha(tm.rose, 22), ThemeManager.withAlpha(tm.rose, 100));
            loBtn.setOnClickListener(v -> host.handleLogout());
            accCard.addView(loBtn);
        } else {
            LinearLayout loginBtn = btnRow(tm, "right-to-bracket", "লগইন / নতুন অ্যাকাউন্ট তৈরি করুন", Color.WHITE, tm.brand, tm.brand);
            loginBtn.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 11)));
            loginBtn.setOnClickListener(v -> host.openAuthModal());
            accCard.addView(loginBtn);
        }
        root.addView(accCard);
        root.addView(UiHelper.spacer(ctx, 14));

        // ---------- SECTION 4: BACKUP & DATA ----------
        addSectionLabel(tm, "ব্যাকআপ ও ডেটা নিয়ন্ত্রণ");
        LinearLayout bkCard = UiHelper.card(ctx, tm, 15);
        LinearLayout bkRow = UiHelper.hBox(ctx);
        LinearLayout expBtn = btnRow(tm, "download", "ডাউনলোড", tm.txt, tm.surface2, tm.line);
        expBtn.setOnClickListener(v -> host.exportBackupFile());
        bkRow.addView(expBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        bkRow.addView(UiHelper.hSpacer(ctx, 8));
        LinearLayout impBtn = btnRow(tm, "upload", "রিস্টোর", tm.txt, tm.surface2, tm.line);
        impBtn.setOnClickListener(v -> host.triggerImportBackup());
        bkRow.addView(impBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        bkCard.addView(bkRow);
        bkCard.addView(UiHelper.spacer(ctx, 8));

        LinearLayout copyBtn = btnRow(tm, "code", "ব্যাকআপ কোড দেখুন / কপি করুন", tm.txt, tm.surface2, tm.line);
        copyBtn.setOnClickListener(v -> host.openManualBackupModal());
        bkCard.addView(copyBtn);
        bkCard.addView(UiHelper.spacer(ctx, 8));

        LinearLayout rstBtn = btnRow(tm, "trash-can", "সব প্রগ্রেস রিসেট করুন", tm.rose,
            ThemeManager.withAlpha(tm.rose, 20), ThemeManager.withAlpha(tm.rose, 100));
        rstBtn.setOnClickListener(v -> host.openResetConfirmModal());
        bkCard.addView(rstBtn);
        root.addView(bkCard);
        root.addView(UiHelper.spacer(ctx, 14));

        // ---------- SECTION 5: ABOUT & AUTHOR (Real Cropped Portrait!) ----------
        addSectionLabel(tm, "অ্যাপ সম্পর্কে ও নির্মাতা");
        LinearLayout aboutCard = UiHelper.card(ctx, tm, 15);
        LinearLayout abBox = UiHelper.hBox(ctx);
        abBox.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 12)));
        abBox.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11));

        int avSize = UiHelper.dp(ctx, 48);
        FrameLayout avRing = new FrameLayout(ctx);
        avRing.setBackground(tm.circle(tm.surface, tm.brand, UiHelper.dp(ctx, 2)));
        ImageView avImg = new ImageView(ctx);
        Bitmap ab = UiHelper.loadAssetBitmap(ctx, "images/author.jpg");
        if (ab != null) avImg.setImageBitmap(UiHelper.toCircularBitmap(ab, avSize));
        avRing.addView(avImg, new FrameLayout.LayoutParams(UiHelper.dp(ctx, 44), UiHelper.dp(ctx, 44), Gravity.CENTER));
        abBox.addView(avRing, UiHelper.lp(avSize, avSize));
        abBox.addView(UiHelper.hSpacer(ctx, 12));

        LinearLayout abInfo = UiHelper.vBox(ctx);
        String authorName = (host.remoteConfig() != null && host.remoteConfig().get().authorName != null)
            ? host.remoteConfig().get().authorName : "শাহিন শাজী (Sahin Shazi)";
        abInfo.addView(UiHelper.text(ctx, authorName, 14f, tm.txt, Fonts.bold(ctx)));
        abInfo.addView(UiHelper.text(ctx, "Creator & Developer • Study Master v2.2.0", 11.2f, tm.brand, Fonts.semi(ctx)));
        abBox.addView(abInfo, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        aboutCard.addView(abBox);
        aboutCard.addView(UiHelper.spacer(ctx, 10));

        LinearLayout guideBtn = btnRow(tm, "book-open", "ওয়েলকাম গাইড ও ব্যবহারবিধি দেখুন", tm.brand,
            tm.brandSoft, ThemeManager.withAlpha(tm.brand, 110));
        guideBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openWelcomeGuide(); });
        aboutCard.addView(guideBtn);
        root.addView(aboutCard);
    }

    private void addSectionLabel(ThemeManager tm, String label) {
        TextView tv = UiHelper.text(ctx, label, 12, tm.txt2, Fonts.bold(ctx));
        tv.setPadding(UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 2), 0, UiHelper.dp(ctx, 7));
        root.addView(tv);
    }

    private LinearLayout titleRow(ThemeManager tm, String icon, int icCol, String title) {
        LinearLayout r = UiHelper.hBox(ctx);
        r.addView(Icons.view(ctx, icon, 13.5f, icCol));
        r.addView(UiHelper.hSpacer(ctx, 7));
        r.addView(UiHelper.text(ctx, title, 13.5f, tm.txt, Fonts.bold(ctx)));
        return r;
    }

    private LinearLayout btnRow(ThemeManager tm, String icon, String label, int fg, int bg, int border) {
        LinearLayout b = UiHelper.hBox(ctx);
        b.setGravity(Gravity.CENTER);
        b.setBackground(tm.roundBorder(bg, border, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 11)));
        b.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11));
        b.addView(Icons.view(ctx, icon, 12.5f, fg));
        b.addView(UiHelper.hSpacer(ctx, 7));
        b.addView(UiHelper.text(ctx, label, 12.5f, fg, Fonts.bold(ctx)));
        return b;
    }
}
