package com.studymaster.hsc.ui;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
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
import java.util.List;
import java.util.Locale;

/**
 * Mockup settings screen (accessed from Profile tab "আমি"), with the
 * older account / backup / about actions kept below in the same style.
 */
public class SettingsTab {
    private final Context ctx;
    private final AppHost host;
    private final ScrollView scroll;
    private final LinearLayout root;
    public Runnable onBack;
    private boolean backupExpanded = false;
    private boolean studyRemExpanded = false;
    private boolean streakRemExpanded = false;

    public SettingsTab(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipChildren(true);
        scroll.setClipToPadding(true);
        scroll.setVerticalFadingEdgeEnabled(false);
        root = UiHelper.vBox(ctx);
        root.setClipChildren(false);
        root.setClipToPadding(false);
        int p = UiHelper.dp(ctx, 16);
        root.setPadding(p, UiHelper.dp(ctx, 14), p, UiHelper.dp(ctx, 96));
        scroll.addView(root);
        render();
    }

    public View view() { return scroll; }

    public void render() {
        root.removeAllViews();
        ThemeManager tm = host.theme();
        scroll.setBackground(tm.bgDrawable());
        AppState s = host.state();
        boolean loggedIn = host.firebase().isLoggedIn();

        // Header (back arrow when hosted inside the Profile tab)
        LinearLayout head = UiHelper.hBox(ctx);
        if (onBack != null) {
            TextView back = Icons.view(ctx, "arrow-left", 18, tm.txt);
            back.setPadding(UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 8));
            back.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); onBack.run(); });
            head.addView(back);
        }
        head.addView(UiHelper.text(ctx, "সেটিংস", 24, tm.txt, Fonts.bold(ctx)));
        root.addView(head);

        // ---------- পড়ার অভ্যাস ----------
        root.addView(UiKit.sectionTitle(ctx, tm, "পড়ার অভ্যাস"));

        LinearLayout goalRow = UiKit.rowCard(ctx, tm, "indigo", "bullseye",
            "দৈনিক লক্ষ্য", SyllabusData.bn(s.dailyGoalMinutes > 0 ? s.dailyGoalMinutes : 120) + " মিনিট", "chevron");
        goalRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); showDailyGoalDialog(); });
        root.addView(goalRow);
        root.addView(UiHelper.spacer(ctx, 12));

        root.addView(reminderSection(tm, ReminderScheduler.TYPE_STUDY, "পড়ার রিমাইন্ডার", "bell"));
        root.addView(UiHelper.spacer(ctx, 12));

        root.addView(reminderSection(tm, ReminderScheduler.TYPE_STREAK, "ধারা ভাঙার আগে জানান", "fire"));
        root.addView(UiHelper.spacer(ctx, 12));

        LinearLayout dateRow = UiKit.rowCard(ctx, tm, "indigo", "calendar-check",
            "পরীক্ষার তারিখ", UiKit.formatBnDate(s.targetDate), "chevron");
        dateRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); pickExamDate(); });
        root.addView(dateRow);

        // ---------- অ্যাপ ----------
        root.addView(UiKit.sectionTitle(ctx, tm, "অ্যাপ"));

        LinearLayout darkRow = UiKit.rowCard(ctx, tm, "indigo", tm.isDark ? "sun" : "moon",
            tm.isDark ? "লাইট মোড" : "ডার্ক মোড",
            tm.isDark ? "হোয়াইট থিমে বদলান" : "রাতে চোখের আরামের জন্য", "chevron");
        darkRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.toggleTheme(); });
        root.addView(darkRow);
        root.addView(UiHelper.spacer(ctx, 12));

        // Merged video-classes system — OFF by default (pure Study Master), opt-in here.
        LinearLayout mergeRow = switchRow(tm, "indigo", "play",
            "ভিডিও ক্লাস ফিচার",
            s.mergeEnabled ? "ক্লাস ভিডিও সুবিধা চালু আছে" : "ক্লাস ভিডিও সুবিধা বন্ধ আছে",
            s.mergeEnabled,
            v -> {
                boolean next = !s.mergeEnabled;
                s.mergeEnabled = next;
                host.setMergeClassesEnabled(next);
                render();
            },
            v -> {
                boolean next = !s.mergeEnabled;
                s.mergeEnabled = next;
                host.setMergeClassesEnabled(next);
                render();
            });
        root.addView(mergeRow);
        root.addView(UiHelper.spacer(ctx, 12));

        LinearLayout routineRow = UiKit.rowCard(ctx, tm, "indigo", "calendar-day",
            "ক্লাস রুটিন", "ক্লাস, সময় ও শিক্ষক বদলান", "chevron");
        routineRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openRoutineEditor(); });
        root.addView(routineRow);
        root.addView(UiHelper.spacer(ctx, 12));

        LinearLayout backupRow = UiKit.rowCard(ctx, tm, "green", "cloud-arrow-up",
            "ব্যাকআপ", "আপনার অগ্রগতি সংরক্ষণ করুন", "chevron");
        backupRow.setOnClickListener(v -> { backupExpanded = !backupExpanded; render(); UiHelper.buzz(ctx, 8); });
        root.addView(backupRow);
        if (backupExpanded) {
            root.addView(UiHelper.spacer(ctx, 10));
            LinearLayout bk = UiKit.cardBox(ctx, tm, 10);
            bk.addView(miniAction(tm, "download", "ব্যাকআপ ফাইল ডাউনলোড করুন", v -> host.exportBackupFile()));
            bk.addView(UiHelper.spacer(ctx, 8));
            bk.addView(miniAction(tm, "upload", "ব্যাকআপ রিস্টোর করুন", v -> host.triggerImportBackup()));
            bk.addView(UiHelper.spacer(ctx, 8));
            bk.addView(miniAction(tm, "code", "ব্যাকআপ কোড দেখুন / কপি করুন", v -> host.openManualBackupModal()));
            root.addView(bk);
        }
        root.addView(UiHelper.spacer(ctx, 12));

        LinearLayout logoutRow = UiKit.rowCard(ctx, tm, "indigo",
            loggedIn ? "arrow-right-from-bracket" : "right-to-bracket",
            loggedIn ? "লগআউট" : "লগইন করুন",
            loggedIn ? "অ্যাকাউন্ট থেকে বের হন" : "অ্যাকাউন্টে সাইন ইন করুন", "chevron");
        logoutRow.setOnClickListener(v -> {
            UiHelper.buzz(ctx, 8);
            if (loggedIn) host.handleLogout();
            else host.openAuthModal();
        });
        root.addView(logoutRow);

        // ---------- অ্যাকাউন্ট (preserved) ----------
        root.addView(UiKit.sectionTitle(ctx, tm, "অ্যাকাউন্ট"));

        LinearLayout accCard = UiKit.cardBox(ctx, tm, 14);
        LinearLayout infoBox = UiHelper.hBox(ctx);
        infoBox.addView(UiKit.iconTile(ctx, tm, loggedIn ? "green" : "indigo",
            loggedIn ? "user-check" : "user", 16, 44));
        infoBox.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout uTxt = UiHelper.vBox(ctx);
        uTxt.addView(UiHelper.text(ctx,
            loggedIn ? (host.firebase().getCurrentEmail() != null ? host.firebase().getCurrentEmail() : "ইমেইল পাওয়া যায়নি")
                     : "গেস্ট মোড (অফলাইন)",
            13.5f, tm.txt, Fonts.bold(ctx)));
        uTxt.addView(UiHelper.spacer(ctx, 2));
        uTxt.addView(UiHelper.text(ctx,
            (host.remoteConfig() != null && !host.remoteConfig().get().cloudSyncEnabled)
                ? "অ্যাডমিন কর্তৃক ক্লাউড সিঙ্ক সাময়িক বন্ধ (অফলাইন মোড)"
                : (loggedIn ? "ক্লাউড সিঙ্ক চালু আছে" : "ডেটা সরাসরি ফোনের মেমোরিতে সংরক্ষিত"),
            11.5f, tm.txt2, Fonts.reg(ctx)));
        infoBox.addView(uTxt, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        accCard.addView(infoBox);

        if (loggedIn) {
            accCard.addView(UiHelper.spacer(ctx, 14));
            accCard.addView(UiHelper.text(ctx, "পাসওয়ার্ড পরিবর্তন করুন", 12.5f, tm.txt2, Fonts.semi(ctx)));
            accCard.addView(UiHelper.spacer(ctx, 7));
            LinearLayout pwRow = UiHelper.hBox(ctx);
            EditText pwInput = new EditText(ctx);
            pwInput.setHint("নতুন পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)");
            pwInput.setHintTextColor(tm.txt3);
            pwInput.setTextColor(tm.txt);
            pwInput.setTextSize(13f);
            pwInput.setTypeface(Fonts.reg(ctx));
            pwInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            pwInput.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
            int pp = UiHelper.dp(ctx, 12);
            pwInput.setPadding(pp, pp, pp, pp);
            pwRow.addView(pwInput, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            pwRow.addView(UiHelper.hSpacer(ctx, 8));
            TextView pwBtn = UiHelper.text(ctx, "আপডেট", 13f, tm.onAmber, Fonts.bold(ctx));
            pwBtn.setGravity(Gravity.CENTER);
            pwBtn.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 12)));
            pwBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12));
            pwBtn.setOnClickListener(v -> host.handleChangePassword(pwInput.getText().toString().trim()));
            pwRow.addView(pwBtn);
            accCard.addView(pwRow);
        }
        root.addView(accCard);
        root.addView(UiHelper.spacer(ctx, 12));

        AcademicProfile ap = s.academic;
        String clsBn = CurriculumRepository.getClassBnName(ap != null ? ap.classLevel : "hsc");
        String grpStr = (ap != null && CurriculumRepository.classHasGroups(ap.classLevel))
            ? " • " + CurriculumRepository.getGroupLabel(ap.group) : "";
        LinearLayout acadRow = UiKit.rowCard(ctx, tm, "indigo", "graduation-cap",
            "ক্লাস, বিভাগ ও সাবজেক্ট বদলান",
            clsBn + grpStr + " • " + SyllabusData.bn(host.totalChapters()) + "টি অধ্যায়", "chevron");
        acadRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openOnboardingWizard(); });
        root.addView(acadRow);

        // ---------- ডেটা (preserved) ----------
        root.addView(UiKit.sectionTitle(ctx, tm, "ডেটা"));
        LinearLayout resetRow = UiKit.rowCard(ctx, tm, "rose", "trash-can",
            "সব প্রগ্রেস রিসেট করুন", "সাবধান — একবার করলে ফেরানো যাবে না", "chevron");
        resetRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openResetConfirmModal(); });
        root.addView(resetRow);

        // ---------- অ্যাপ সম্পর্কে (preserved) ----------
        root.addView(UiKit.sectionTitle(ctx, tm, "অ্যাপ সম্পর্কে"));
        LinearLayout aboutCard = UiKit.cardBox(ctx, tm, 14);
        LinearLayout abBox = UiHelper.hBox(ctx);
        int avSize = UiHelper.dp(ctx, 48);
        FrameLayout avRing = new FrameLayout(ctx);
        avRing.setBackground(tm.circle(tm.surface, tm.line, UiHelper.dp(ctx, 1)));
        ImageView avImg = new ImageView(ctx);
        Bitmap ab = UiHelper.loadAssetBitmap(ctx, "images/author.jpg");
        if (ab != null) avImg.setImageBitmap(UiHelper.toCircularBitmap(ab, UiHelper.dp(ctx, 44)));
        avRing.addView(avImg, new FrameLayout.LayoutParams(UiHelper.dp(ctx, 44), UiHelper.dp(ctx, 44), Gravity.CENTER));
        abBox.addView(avRing, UiHelper.lp(avSize, avSize));
        abBox.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout abInfo = UiHelper.vBox(ctx);
        String authorName = (host.remoteConfig() != null && host.remoteConfig().get().authorName != null)
            ? host.remoteConfig().get().authorName : "শাহিন শাজী (Sahin Shazi)";
        abInfo.addView(UiHelper.text(ctx, authorName, 14.5f, tm.txt, Fonts.bold(ctx)));
        abInfo.addView(UiHelper.spacer(ctx, 2));
        abInfo.addView(UiHelper.text(ctx, "Creator & Developer • Study Master v2.5.0", 11.5f, tm.brand, Fonts.semi(ctx)));
        abBox.addView(abInfo, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        aboutCard.addView(abBox);
        root.addView(aboutCard);
        root.addView(UiHelper.spacer(ctx, 12));

        LinearLayout guideRow = UiKit.rowCard(ctx, tm, "indigo", "book-open",
            "ওয়েলকাম গাইড", "ব্যবহারবিধি দেখুন", "chevron");
        guideRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openWelcomeGuide(); });
        root.addView(guideRow);

        boolean supEnabled = host.remoteConfig() == null || host.remoteConfig().get().support == null
            || host.remoteConfig().get().support.enabled;
        if (supEnabled) {
            root.addView(UiKit.sectionTitle(ctx, tm, "সাহায্য"));
            LinearLayout supRow = UiKit.rowCard(ctx, tm, "indigo", "headset",
                "যোগাযোগ সাপোর্ট", "সাহায্য ও সাপোর্ট পেজ খুলুন", "chevron");
            supRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openScreen("support"); });
            root.addView(supRow);
        }
    }

    private LinearLayout switchRow(ThemeManager tm, String kind, String icon, String title, String sub,
                                   boolean on, View.OnClickListener switchClick, View.OnClickListener rowClick) {
        LinearLayout row = UiHelper.hBox(ctx);
        row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
        row.setElevation(0);
        int px = UiHelper.dp(ctx, 14);
        row.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        row.addView(UiKit.iconTile(ctx, tm, kind, icon, 19, 48));
        row.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(UiHelper.text(ctx, title, 15.5f, tm.txt, Fonts.bold(ctx)));
        col.addView(UiHelper.spacer(ctx, 2));
        col.addView(UiHelper.text(ctx, sub, 12, tm.txt2, Fonts.reg(ctx)));
        row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(UiHelper.hSpacer(ctx, 14));
        FrameLayout sw = UiKit.switchUi(ctx, tm, on);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                UiHelper.dp(ctx, 48), UiHelper.dp(ctx, 28));
        swLp.gravity = Gravity.CENTER_VERTICAL;
        sw.setLayoutParams(swLp);
        sw.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); switchClick.onClick(v); });
        row.addView(sw);
        row.setOnClickListener(rowClick);
        return row;
    }

    private LinearLayout miniAction(ThemeManager tm, String icon, String label, View.OnClickListener click) {
        LinearLayout r = UiHelper.hBox(ctx);
        r.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 14)));
        int p = UiHelper.dp(ctx, 12);
        r.setPadding(p, p, p, p);
        r.addView(Icons.view(ctx, icon, 14, tm.txt));
        r.addView(UiHelper.hSpacer(ctx, 10));
        r.addView(UiHelper.text(ctx, label, 13f, tm.txt, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        r.addView(Icons.view(ctx, "chevron-right", 12, tm.txt3));
        r.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); click.onClick(v); });
        return r;
    }

    private LinearLayout reminderSection(ThemeManager tm, String type, String title, String icon) {
        boolean expanded = ReminderScheduler.TYPE_STUDY.equals(type) ? studyRemExpanded : streakRemExpanded;
        List<ReminderScheduler.Item> items = ReminderScheduler.loadItems(host.storage(), type);
        StringBuilder sub = new StringBuilder();
        int onCount = 0;
        for (ReminderScheduler.Item it : items) {
            if (!it.on) continue;
            onCount++;
            if (onCount <= 2) {
                if (sub.length() > 0) sub.append(" • ");
                sub.append(UiKit.bnTimeOfDay(it.h, it.m));
            }
        }
        String subText = onCount == 0 ? "বন্ধ আছে — ট্যাপ করে সময় সেট করুন"
            : sub.toString() + (onCount > 2 ? " • আরও " + SyllabusData.bn(onCount - 2) + "টি" : "");

        LinearLayout wrap = UiHelper.vBox(ctx);
        wrap.setClipChildren(false);
        LinearLayout head = UiHelper.hBox(ctx);
        head.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
        head.setClipToOutline(true);
        head.setElevation(0);
        int px = UiHelper.dp(ctx, 14);
        head.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        head.addView(UiKit.iconTile(ctx, tm, "amber", icon, 19, 48));
        head.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(UiHelper.text(ctx, title, 15.5f, tm.txt, Fonts.bold(ctx)));
        col.addView(UiHelper.spacer(ctx, 2));
        col.addView(UiHelper.text(ctx, subText, 12, tm.txt2, Fonts.reg(ctx)));
        head.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Icons.view(ctx, expanded ? "chevron-down" : "chevron-right", 14, tm.txt));
        head.setOnClickListener(v -> {
            if (ReminderScheduler.TYPE_STUDY.equals(type)) studyRemExpanded = !studyRemExpanded;
            else streakRemExpanded = !streakRemExpanded;
            render();
            UiHelper.buzz(ctx, 8);
        });
        wrap.addView(head);

        if (expanded) {
            wrap.addView(UiHelper.spacer(ctx, 10));
            LinearLayout card = UiKit.cardBox(ctx, tm, 12);
            for (int i = 0; i < items.size(); i++) {
                final int idx = i;
                final ReminderScheduler.Item it = items.get(i);
                LinearLayout row = UiHelper.hBox(ctx);
                row.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 12)));
                int rp = UiHelper.dp(ctx, 10);
                row.setPadding(rp, rp, rp, rp);
                TextView timeTv = UiHelper.text(ctx, UiKit.bnTimeOfDay(it.h, it.m), 14, tm.txt, Fonts.bold(ctx));
                timeTv.setOnClickListener(v -> editReminderTime(type, idx));
                row.addView(timeTv, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                FrameLayout sw = UiKit.switchUi(ctx, tm, it.on);
                sw.setOnClickListener(v -> {
                    ReminderScheduler.setItemOn(ctx, host.storage(), type, idx, !it.on);
                    render();
                    UiHelper.buzz(ctx, 8);
                });
                row.addView(sw);
                row.addView(UiHelper.hSpacer(ctx, 6));
                TextView del = Icons.view(ctx, "trash", 13, tm.rose);
                del.setPadding(UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 6));
                del.setOnClickListener(v -> {
                    ReminderScheduler.removeItem(ctx, host.storage(), type, idx);
                    host.toast("রিমাইন্ডার সরানো হয়েছে", "info");
                    render();
                });
                row.addView(del);
                card.addView(row);
                if (i < items.size() - 1) card.addView(UiHelper.spacer(ctx, 8));
            }
            if (!items.isEmpty()) card.addView(UiHelper.spacer(ctx, 10));
            LinearLayout addBtn = UiHelper.hBox(ctx);
            addBtn.setGravity(Gravity.CENTER);
            addBtn.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 12)));
            addBtn.setClipToOutline(true);
            addBtn.addView(Icons.view(ctx, "plus", 13, tm.onAmber));
            addBtn.addView(UiHelper.hSpacer(ctx, 7));
            addBtn.addView(UiHelper.text(ctx, "নতুন সময় যোগ করুন", 13.5f, tm.onAmber, Fonts.bold(ctx)));
            addBtn.setOnClickListener(v -> {
                Calendar now = Calendar.getInstance();
                new TimePickerDialog(ctx, (tv, hh, mm) -> {
                    ReminderScheduler.addItem(ctx, host.storage(), type, hh, mm);
                    host.toast("রিমাইন্ডার যোগ হয়েছে: " + UiKit.bnTimeOfDay(hh, mm), "ok");
                    render();
                }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), true).show();
            });
            card.addView(addBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 44)));
            card.addView(UiHelper.spacer(ctx, 9));
            card.addView(UiHelper.text(ctx,
                "পড়া শুরু না করা পর্যন্ত প্রতি ১৫ মিনিটে নতুন বার্তা দিয়ে মনে করিয়ে দেওয়া হবে।",
                11.5f, tm.txt2, Fonts.reg(ctx)));
            wrap.addView(card);
        }
        return wrap;
    }

    private void editReminderTime(String type, int idx) {
        List<ReminderScheduler.Item> items = ReminderScheduler.loadItems(host.storage(), type);
        if (idx < 0 || idx >= items.size()) return;
        ReminderScheduler.Item it = items.get(idx);
        new TimePickerDialog(ctx, (v, hh, mm) -> {
            ReminderScheduler.setItemTime(ctx, host.storage(), type, idx, hh, mm);
            host.toast("সময় সেট হয়েছে: " + UiKit.bnTimeOfDay(hh, mm), "ok");
            render();
        }, it.h, it.m, true).show();
    }

    private void pickExamDate() {
        AppState s = host.state();
        Calendar cal = Calendar.getInstance();
        try {
            String[] parts = s.targetDate.split("-");
            cal.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[2]));
        } catch (Exception ignored) {}
        new DatePickerDialog(ctx, (dp, y, mo, d) -> {
            s.targetDate = String.format(Locale.US, "%04d-%02d-%02d", y, mo + 1, d);
            host.save(true);
            host.refreshStatsOnly();
            host.toast("পরীক্ষার তারিখ সেভ হয়েছে", "ok");
            render();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void showDailyGoalDialog() {
        ThemeManager tm = host.theme();
        AppState s = host.state();
        int current = s.dailyGoalMinutes > 0 ? s.dailyGoalMinutes : 120;
        Dialog d = new Dialog(ctx);
        LinearLayout box = UiKit.cardBox(ctx, tm, 18);
        box.addView(UiHelper.text(ctx, "দৈনিক লক্ষ্য", 17, tm.txt, Fonts.bold(ctx)));
        box.addView(UiHelper.spacer(ctx, 4));
        box.addView(UiHelper.text(ctx, "প্রতিদিন কত মিনিট পড়তে চান?", 12.5f, tm.txt2, Fonts.reg(ctx)));
        box.addView(UiHelper.spacer(ctx, 12));
        int[] options = {30, 60, 90, 120, 150, 180, 240};
        for (final int opt : options) {
            LinearLayout row = UiHelper.hBox(ctx);
            boolean sel = opt == current;
            row.setBackground(sel ? tm.round(tm.tileGreenBg, UiHelper.dp(ctx, 12))
                : tm.round(Color.TRANSPARENT, UiHelper.dp(ctx, 12)));
            int p = UiHelper.dp(ctx, 12);
            row.setPadding(p, p, p, p);
            row.addView(UiHelper.text(ctx, SyllabusData.bn(opt) + " মিনিট", 14f,
                sel ? tm.tileGreenIcon : tm.txt, sel ? Fonts.bold(ctx) : Fonts.semi(ctx)),
                UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            if (sel) row.addView(Icons.view(ctx, "check", 13, tm.tileGreenIcon));
            row.setOnClickListener(v -> {
                s.dailyGoalMinutes = opt;
                host.save(true);
                d.dismiss();
                host.toast("দৈনিক লক্ষ্য " + SyllabusData.bn(opt) + " মিনিট সেট হয়েছে", "ok");
                render();
            });
            box.addView(row);
        }
        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(UiHelper.dp(ctx, 320), android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }
}
