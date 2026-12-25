package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.SyllabusData;

import java.util.List;
import java.util.Locale;

public class TimerTab {
    private final Context ctx;
    private final AppHost host;
    private final ScrollView scroll;
    private final LinearLayout root;

    private String tMode = "study";
    private int tTotal = 25 * 60;
    private int tLeft = 25 * 60;
    private boolean isRunning = false;
    private long targetEndTimeMs = 0L;
    private int secondBatchCount = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TimerDialView dialView;
    private TextView statusBadge;
    private TextView digitView;
    private TextView pctView;
    private LinearLayout toggleBtn;
    private TextView toggleIcon;
    private TextView toggleLabel;
    private TextView todayTimeTxt;
    private TextView chapLabel;
    private TextView goalMetaTxt;
    private LinearLayout goalListBox;
    private EditText goalInput;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!isRunning) return;
            if ("study".equals(tMode) || "deep".equals(tMode)) {
                host.state().addStudySeconds(SyllabusData.todayStr(), 1);
                updateLiveStudyTime();
                secondBatchCount++;
                if (secondBatchCount >= 5) {
                    host.save(false);
                    secondBatchCount = 0;
                }
            }
            if (tLeft > 0) {
                tLeft--;
                paintTimer();
                handler.postDelayed(this, 1000);
            } else {
                finishTimer();
            }
        }
    };

    public TimerTab(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        root = UiHelper.vBox(ctx);
        int p = UiHelper.dp(ctx, 14);
        root.setPadding(p, UiHelper.dp(ctx, 12), p, UiHelper.dp(ctx, 96));
        scroll.addView(root);
        render();
    }

    public View view() { return scroll; }

    public void render() {
        root.removeAllViews();
        ThemeManager tm = host.theme();

        // Enforce Admin Feature Flag: timerEnabled
        if (host.remoteConfig() != null && !host.remoteConfig().get().timerEnabled) {
            if (isRunning) pauseTimer(false);
            LinearLayout off = UiHelper.card(ctx, tm, 24);
            off.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView ic = Icons.view(ctx, "ban", 34, tm.amber);
            ic.setGravity(Gravity.CENTER);
            off.addView(ic, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            off.addView(UiHelper.spacer(ctx, 10));
            TextView ot = UiHelper.text(ctx, "টাইমার সাময়িকভাবে বন্ধ আছে", 16.5f, tm.txt, Fonts.bold(ctx));
            ot.setGravity(Gravity.CENTER);
            off.addView(ot, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            off.addView(UiHelper.spacer(ctx, 6));
            TextView os = UiHelper.text(ctx, "অ্যাডমিন প্যানেল থেকে এই ফিচারটি সাময়িকভাবে বন্ধ রাখা হয়েছে। চালু হলেই আবার ব্যবহার করতে পারবেন।", 12.2f, tm.txt2, Fonts.reg(ctx));
            os.setGravity(Gravity.CENTER);
            off.addView(os, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            root.addView(off);
            return;
        }

        // ---------- 1. TIMER PRO CARD ----------
        LinearLayout card = UiHelper.card(ctx, tm, 16);

        // Segmented Modes
        LinearLayout modes = UiHelper.hBox(ctx);
        modes.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 12)));
        int mp = UiHelper.dp(ctx, 4);
        modes.setPadding(mp, mp, mp, mp);

        Object[][] defs = new Object[][] {
            { "study", "🎯 স্টাডি ২৫", 25 },
            { "deep",  "🧠 ডিপ ৫০",    50 },
            { "short", "☕ ব্রেক ৫",    5 },
            { "long",  "🌿 ব্রেক ১৫",  15 }
        };
        for (int i = 0; i < defs.length; i++) {
            final String m = (String) defs[i][0];
            final int mins = (Integer) defs[i][2];
            boolean on = m.equals(tMode);
            TextView chip = UiHelper.text(ctx, (String) defs[i][1], 11, on ? Color.WHITE : tm.txt2,
                on ? Fonts.bold(ctx) : Fonts.med(ctx));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 8));
            if (on) chip.setBackground(tm.round(tm.brand, UiHelper.dp(ctx, 9)));
            chip.setOnClickListener(v -> {
                if (isRunning) pauseTimer(false);
                tMode = m;
                tTotal = mins * 60;
                tLeft = tTotal;
                UiHelper.buzz(ctx, 8);
                render();
            });
            modes.addView(chip, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        }
        card.addView(modes);
        card.addView(UiHelper.spacer(ctx, 18));

        // Dial Container
        FrameLayout dialFrame = new FrameLayout(ctx);
        int dialSize = UiHelper.dp(ctx, 238);
        dialView = new TimerDialView(ctx);
        dialView.applyTheme(tm);
        dialFrame.addView(dialView, new FrameLayout.LayoutParams(dialSize, dialSize, Gravity.CENTER));

        LinearLayout center = UiHelper.vBox(ctx);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        statusBadge = UiHelper.text(ctx, "🎯 ফোকাস মোড", 11.5f, tm.brand, Fonts.bold(ctx));
        statusBadge.setGravity(Gravity.CENTER);
        statusBadge.setBackground(tm.round(tm.brandSoft, UiHelper.dp(ctx, 99)));
        statusBadge.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 4));
        center.addView(statusBadge, UiHelper.lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        center.addView(UiHelper.spacer(ctx, 6));

        digitView = UiHelper.text(ctx, fmt(tLeft), 44, tm.txt, Fonts.numExtra(ctx));
        digitView.setGravity(Gravity.CENTER);
        center.addView(digitView, UiHelper.lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        center.addView(UiHelper.spacer(ctx, 4));

        pctView = UiHelper.text(ctx, "১০০% সময় অবশিষ্ট", 11.5f, tm.txt2, Fonts.med(ctx));
        pctView.setGravity(Gravity.CENTER);
        center.addView(pctView, UiHelper.lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        dialFrame.addView(center, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        LinearLayout dialWrap = UiHelper.hBox(ctx);
        dialWrap.setGravity(Gravity.CENTER);
        dialWrap.addView(dialFrame, UiHelper.lp(dialSize, dialSize));
        card.addView(dialWrap);
        card.addView(UiHelper.spacer(ctx, 14));

        // Controls Hub: -5m | Start/Pause | +5m
        LinearLayout hub = UiHelper.hBox(ctx);
        hub.setGravity(Gravity.CENTER);

        TextView minusBtn = UiHelper.text(ctx, "−৫মি", 13, tm.txt, Fonts.numBold(ctx));
        minusBtn.setGravity(Gravity.CENTER);
        minusBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        minusBtn.setOnClickListener(v -> adjustTimer(-5));
        hub.addView(minusBtn, UiHelper.lp(UiHelper.dp(ctx, 64), UiHelper.dp(ctx, 46)));
        hub.addView(UiHelper.hSpacer(ctx, 12));

        toggleBtn = UiHelper.hBox(ctx);
        toggleBtn.setGravity(Gravity.CENTER);
        toggleBtn.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 14)));
        toggleIcon = Icons.view(ctx, isRunning ? "pause" : "play", 14, Color.WHITE);
        toggleLabel = UiHelper.text(ctx, isRunning ? "থামুন" : "শুরু করুন", 15, Color.WHITE, Fonts.bold(ctx));
        toggleBtn.addView(toggleIcon);
        toggleBtn.addView(UiHelper.hSpacer(ctx, 8));
        toggleBtn.addView(toggleLabel);
        toggleBtn.setOnClickListener(v -> {
            if (isRunning) pauseTimer(true);
            else startTimer();
            UiHelper.buzz(ctx, 10);
        });
        hub.addView(toggleBtn, UiHelper.lp(0, UiHelper.dp(ctx, 48), 1));
        hub.addView(UiHelper.hSpacer(ctx, 12));

        TextView plusBtn = UiHelper.text(ctx, "+৫মি", 13, tm.txt, Fonts.numBold(ctx));
        plusBtn.setGravity(Gravity.CENTER);
        plusBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        plusBtn.setOnClickListener(v -> adjustTimer(5));
        hub.addView(plusBtn, UiHelper.lp(UiHelper.dp(ctx, 64), UiHelper.dp(ctx, 46)));
        card.addView(hub);
        card.addView(UiHelper.spacer(ctx, 12));

        // Reset + Manual Time Row
        LinearLayout subBtns = UiHelper.hBox(ctx);
        LinearLayout resetBtn = UiHelper.hBox(ctx);
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        resetBtn.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9));
        resetBtn.addView(Icons.view(ctx, "rotate-left", 12, tm.txt2));
        resetBtn.addView(UiHelper.hSpacer(ctx, 6));
        resetBtn.addView(UiHelper.text(ctx, "রিসেট", 12.5f, tm.txt2, Fonts.semi(ctx)));
        resetBtn.setOnClickListener(v -> {
            if (isRunning) pauseTimer(true);
            tLeft = tTotal;
            paintTimer();
            UiHelper.buzz(ctx, 12);
        });
        subBtns.addView(resetBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        subBtns.addView(UiHelper.hSpacer(ctx, 9));

        LinearLayout manualBtn = UiHelper.hBox(ctx);
        manualBtn.setGravity(Gravity.CENTER);
        manualBtn.setBackground(tm.roundBorder(tm.brandSoft, ThemeManager.withAlpha(tm.brand, 120), UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        manualBtn.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9));
        manualBtn.addView(Icons.view(ctx, "plus", 12, tm.brand));
        manualBtn.addView(UiHelper.hSpacer(ctx, 6));
        manualBtn.addView(UiHelper.text(ctx, "সময় যোগ করুন", 12.5f, tm.brand, Fonts.bold(ctx)));
        manualBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openManualTimeModal(); });
        subBtns.addView(manualBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(subBtns);
        card.addView(UiHelper.spacer(ctx, 14));

        // Today's Live Study Time Banner
        LinearLayout liveBox = UiHelper.hBox(ctx);
        liveBox.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 12)));
        liveBox.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
        liveBox.addView(Icons.view(ctx, "stopwatch", 14, tm.brand));
        liveBox.addView(UiHelper.hSpacer(ctx, 8));
        liveBox.addView(UiHelper.text(ctx, "আজকের মোট পড়া:", 12, tm.txt2, Fonts.med(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        todayTimeTxt = UiHelper.text(ctx, SyllabusData.formatSeconds(host.state().todayStudySeconds()),
            13.5f, tm.brand, Fonts.numBold(ctx));
        liveBox.addView(todayTimeTxt);
        card.addView(liveBox);
        card.addView(UiHelper.spacer(ctx, 12));

        // Focus Chapter Picker Trigger
        card.addView(UiHelper.text(ctx, "ফোকাস অধ্যায় (শেষ হলে থিওরি ✓ হবে)", 11.5f, tm.txt2, Fonts.semi(ctx)));
        card.addView(UiHelper.spacer(ctx, 6));
        LinearLayout picker = UiHelper.hBox(ctx);
        picker.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        picker.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11));
        picker.addView(Icons.view(ctx, "bullseye", 13, tm.brand));
        picker.addView(UiHelper.hSpacer(ctx, 9));
        chapLabel = UiHelper.text(ctx, "", 12.5f, tm.txt, Fonts.semi(ctx));
        chapLabel.setSingleLine(true);
        picker.addView(chapLabel, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        picker.addView(Icons.view(ctx, "chevron-right", 11, tm.txt3));
        picker.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openChapterPickerModal(); });
        card.addView(picker);
        root.addView(card);
        root.addView(UiHelper.spacer(ctx, 14));

        // ---------- 2. DAILY GOALS CARD ----------
        LinearLayout gCard = UiHelper.card(ctx, tm, 14);
        LinearLayout gHead = UiHelper.hBox(ctx);
        gHead.addView(Icons.view(ctx, "bullseye", 13, tm.brand));
        gHead.addView(UiHelper.hSpacer(ctx, 6));
        gHead.addView(UiHelper.text(ctx, "আজকের লক্ষ্য", 13.5f, tm.txt, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        goalMetaTxt = UiHelper.text(ctx, "", 11, tm.txt2, Fonts.semi(ctx));
        gHead.addView(goalMetaTxt);
        gCard.addView(gHead);
        gCard.addView(UiHelper.spacer(ctx, 10));

        LinearLayout addRow = UiHelper.hBox(ctx);
        goalInput = new EditText(ctx);
        goalInput.setHint("নতুন লক্ষ্য লিখুন...");
        goalInput.setHintTextColor(tm.txt3);
        goalInput.setTextColor(tm.txt);
        goalInput.setTextSize(13f);
        goalInput.setTypeface(Fonts.reg(ctx));
        goalInput.setSingleLine(true);
        goalInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        goalInput.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        goalInput.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
        goalInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                addGoal();
                return true;
            }
            return false;
        });
        addRow.addView(goalInput, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        addRow.addView(UiHelper.hSpacer(ctx, 8));

        TextView addBtn = Icons.view(ctx, "plus", 15, Color.WHITE);
        addBtn.setBackground(tm.round(tm.brand, UiHelper.dp(ctx, 10)));
        addBtn.setOnClickListener(v -> addGoal());
        addRow.addView(addBtn, UiHelper.lp(UiHelper.dp(ctx, 42), UiHelper.dp(ctx, 42)));
        gCard.addView(addRow);
        gCard.addView(UiHelper.spacer(ctx, 10));

        goalListBox = UiHelper.vBox(ctx);
        gCard.addView(goalListBox);
        root.addView(gCard);

        updateChapterPickerTrigger();
        paintTimer();
        renderGoals();
    }

    public void updateChapterPickerTrigger() {
        if (chapLabel == null) return;
        ThemeManager tm = host.theme();
        String cid = host.state().focusChapterId;
        SyllabusData.Chapter c = (cid != null && !cid.isEmpty()) ? host.chapterIndex().get(cid) : null;
        if (c != null) {
            chapLabel.setText(c.subject + ": " + c.name);
            chapLabel.setTextColor(tm.brand);
        } else {
            chapLabel.setText("অধ্যায় নির্বাচন করুন (ক্লিক করুন)");
            chapLabel.setTextColor(tm.txt);
        }
    }

    public void updateLiveStudyTime() {
        if (todayTimeTxt != null) {
            todayTimeTxt.setText(SyllabusData.formatSeconds(host.state().todayStudySeconds()));
        }
    }

    public void renderGoals() {
        if (goalListBox == null) return;
        goalListBox.removeAllViews();
        ThemeManager tm = host.theme();
        List<AppState.GoalItem> goals = host.state().goals;
        int doneCnt = 0;
        for (AppState.GoalItem g : goals) if (g.done) doneCnt++;
        goalMetaTxt.setText(goals.isEmpty() ? "" : SyllabusData.bn(doneCnt) + "/" + SyllabusData.bn(goals.size()) + " সম্পন্ন");

        if (goals.isEmpty()) {
            LinearLayout emp = UiHelper.hBox(ctx);
            emp.setGravity(Gravity.CENTER);
            emp.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10));
            emp.addView(Icons.reg(ctx, "clipboard", 14, tm.txt3));
            emp.addView(UiHelper.hSpacer(ctx, 8));
            emp.addView(UiHelper.text(ctx, "আজকের জন্য লক্ষ্য যোগ করুন।", 12, tm.txt3, Fonts.reg(ctx)));
            goalListBox.addView(emp);
            return;
        }

        for (int i = 0; i < goals.size(); i++) {
            final AppState.GoalItem g = goals.get(i);
            LinearLayout row = UiHelper.hBox(ctx);
            row.setBackground(tm.roundBorder(tm.surface2, g.done ? ThemeManager.withAlpha(tm.brand, 100) : tm.line,
                UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
            row.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9));

            TextView chk = Icons.view(ctx, "check", 10, g.done ? Color.WHITE : Color.TRANSPARENT);
            chk.setBackground(g.done
                ? tm.round(tm.brand, UiHelper.dp(ctx, 6))
                : tm.roundBorder(Color.TRANSPARENT, tm.line, UiHelper.dp(ctx, 1.5f), UiHelper.dp(ctx, 6)));
            chk.setOnClickListener(v -> {
                g.done = !g.done;
                host.state().markActivity();
                host.save(true);
                renderGoals();
                host.refreshStatsOnly();
                UiHelper.buzz(ctx, 8);
            });
            row.addView(chk, UiHelper.lp(UiHelper.dp(ctx, 22), UiHelper.dp(ctx, 22)));
            row.addView(UiHelper.hSpacer(ctx, 10));

            TextView txt = UiHelper.text(ctx, g.text, 12.5f, g.done ? tm.txt3 : tm.txt, Fonts.med(ctx));
            if (g.done) txt.setPaintFlags(txt.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            row.addView(txt, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            row.addView(UiHelper.hSpacer(ctx, 8));

            TextView del = Icons.view(ctx, "trash", 12, tm.rose);
            del.setPadding(UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 6));
            del.setOnClickListener(v -> {
                host.state().goals.remove(g);
                host.save(true);
                renderGoals();
                host.refreshStatsOnly();
                UiHelper.buzz(ctx, 8);
            });
            row.addView(del);
            goalListBox.addView(row);
            if (i < goals.size() - 1) goalListBox.addView(UiHelper.spacer(ctx, 7));
        }
    }

    private void addGoal() {
        String v = goalInput.getText().toString().trim();
        if (v.isEmpty()) return;
        host.state().goals.add(new AppState.GoalItem("g" + System.currentTimeMillis(), v, false));
        goalInput.setText("");
        host.save(true);
        renderGoals();
        UiHelper.buzz(ctx, 8);
    }

    private void paintTimer() {
        if (digitView == null) return;
        digitView.setText(fmt(Math.max(0, tLeft)));
        float ratio = tTotal > 0 ? (float) tLeft / tTotal : 0f;
        dialView.setProgress(ratio, isRunning);
        pctView.setText(SyllabusData.bn(Math.round(ratio * 100)) + "% সময় অবশিষ্ট");

        String modeText = "🎯 ফোকাস মোড";
        if ("deep".equals(tMode)) modeText = "🧠 ডিপ ফোকাস";
        else if ("short".equals(tMode)) modeText = "☕ বিরতি মোড";
        else if ("long".equals(tMode)) modeText = "🌿 দীর্ঘ বিরতি";
        statusBadge.setText((isRunning ? "চলমান: " : "") + modeText);
    }

    private void startTimer() {
        host.ensureNotificationPermission();
        isRunning = true;
        targetEndTimeMs = System.currentTimeMillis() + tLeft * 1000L;
        if (toggleIcon != null) toggleIcon.setText(Icons.s("pause"));
        if (toggleLabel != null) toggleLabel.setText("থামুন");
        if (toggleBtn != null) toggleBtn.setBackground(host.theme().gradientBtn(
            Color.parseColor("#f59e0b"), Color.parseColor("#d97706"), UiHelper.dp(ctx, 14)));
        // Launch foreground TimerService for continuous background running + live notification
        boolean serviceStarted = false;
        try {
            android.content.Intent si = new android.content.Intent(ctx, com.studymaster.hsc.TimerService.class);
            si.setAction(com.studymaster.hsc.TimerService.ACTION_START);
            si.putExtra(com.studymaster.hsc.TimerService.EXTRA_MODE, tMode);
            si.putExtra(com.studymaster.hsc.TimerService.EXTRA_TOTAL_SEC, tTotal);
            si.putExtra(com.studymaster.hsc.TimerService.EXTRA_LEFT_SEC, tLeft);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) ctx.startForegroundService(si);
            else ctx.startService(si);
            serviceStarted = true;
        } catch (Exception ignored) {}
        handler.removeCallbacks(ticker);
        if (!serviceStarted) {
            handler.postDelayed(ticker, 1000);
        }
        paintTimer();
    }

    public void pauseTimer(boolean showMessage) {
        isRunning = false;
        targetEndTimeMs = 0L;
        handler.removeCallbacks(ticker);
        try {
            android.content.Intent si = new android.content.Intent(ctx, com.studymaster.hsc.TimerService.class);
            si.setAction(com.studymaster.hsc.TimerService.ACTION_STOP);
            ctx.startService(si);
        } catch (Exception ignored) {}
        if (toggleIcon != null) toggleIcon.setText(Icons.s("play"));
        if (toggleLabel != null) toggleLabel.setText("শুরু করুন");
        if (toggleBtn != null) toggleBtn.setBackground(host.theme().gradientBtn(
            host.theme().brand, host.theme().brand2, UiHelper.dp(ctx, 14)));
        host.save(true);
        host.refreshStatsOnly();
        paintTimer();
        if (showMessage) {
            boolean cloud = host.firebase().isLoggedIn() && host.firebase().isOnline();
            host.toast(cloud ? "⏸️ স্টাডি টাইম ক্লাউডে সেভ হয়েছে" : "⏸️ স্টাডি টাইম সেভ হয়েছে", "info");
        }
    }

    public void syncFromService(String mode, int totalSec, int leftSec, boolean running, boolean finished, int elapsedStudy) {
        if (elapsedStudy > 0) {
            host.state().addStudySeconds(SyllabusData.todayStr(), elapsedStudy);
            updateLiveStudyTime();
        }
        tMode = mode != null ? mode : tMode;
        tTotal = Math.max(60, totalSec);
        tLeft = Math.max(0, leftSec);
        isRunning = running;
        if (finished) {
            finishTimer();
            return;
        }
        if (running) {
            targetEndTimeMs = com.studymaster.hsc.TimerService.sEndTimeMs;
            if (toggleIcon != null) toggleIcon.setText(Icons.s("pause"));
            if (toggleLabel != null) toggleLabel.setText("থামুন");
            if (toggleBtn != null) toggleBtn.setBackground(host.theme().gradientBtn(
                Color.parseColor("#f59e0b"), Color.parseColor("#d97706"), UiHelper.dp(ctx, 14)));
            handler.removeCallbacks(ticker);
        } else {
            if (toggleIcon != null) toggleIcon.setText(Icons.s("play"));
            if (toggleLabel != null) toggleLabel.setText("শুরু করুন");
            if (toggleBtn != null) toggleBtn.setBackground(host.theme().gradientBtn(
                host.theme().brand, host.theme().brand2, UiHelper.dp(ctx, 14)));
        }
        paintTimer();
    }

    private void finishTimer() {
        pauseTimer(false);
        playChime();
        UiHelper.buzz(ctx, 220);
        if ("study".equals(tMode) || "deep".equals(tMode)) {
            String cid = host.state().focusChapterId;
            if (cid != null && !cid.isEmpty() && host.chapterIndex().containsKey(cid)) {
                AppState.ChapterProgress p = host.state().prog(cid);
                if (!p.theory) p.setStep("theory", true);
            }
            host.state().markActivity();
            host.save(true);
            host.refreshAll();
            host.celebrate();
            host.toast("🎉 সেশন সম্পন্ন হয়েছে!", "ok");
        } else {
            host.toast("☕ ব্রেক শেষ — আবার শুরু করুন", "info");
        }
        tLeft = tTotal;
        paintTimer();
    }

    private void adjustTimer(int deltaMin) {
        int deltaSec = deltaMin * 60;
        if (tLeft + deltaSec <= 60) {
            host.toast("টাইম ১ মিনিটের নিচে নেওয়া যাবে না", "warn");
            return;
        }
        tLeft += deltaSec;
        tTotal = Math.max(tTotal, tLeft);
        if (isRunning && targetEndTimeMs > 0) targetEndTimeMs += deltaSec * 1000L;
        if (com.studymaster.hsc.TimerService.sRunning) {
            try {
                android.content.Intent si = new android.content.Intent(ctx, com.studymaster.hsc.TimerService.class);
                si.setAction(com.studymaster.hsc.TimerService.ACTION_ADJUST);
                si.putExtra(com.studymaster.hsc.TimerService.EXTRA_DELTA_SEC, deltaSec);
                ctx.startService(si);
            } catch (Exception ignored) {}
        }
        paintTimer();
        UiHelper.buzz(ctx, 10);
        host.toast((deltaMin > 0 ? "+" : "") + SyllabusData.bn(deltaMin) + " মিনিট সমন্বয় করা হয়েছে", "info");
    }

    public void onResume() {
        if (com.studymaster.hsc.TimerService.sRunning) {
            syncFromService(
                com.studymaster.hsc.TimerService.sMode,
                com.studymaster.hsc.TimerService.sTotalSec,
                com.studymaster.hsc.TimerService.sLeftSec,
                true, false, 0
            );
            return;
        }
        if (isRunning && targetEndTimeMs > 0) {
            int rem = Math.max(0, Math.round((targetEndTimeMs - System.currentTimeMillis()) / 1000f));
            int passed = Math.max(0, tLeft - rem);
            if (("study".equals(tMode) || "deep".equals(tMode)) && passed > 0) {
                host.state().addStudySeconds(SyllabusData.todayStr(), passed);
                updateLiveStudyTime();
                host.save(false);
            }
            tLeft = rem;
            paintTimer();
            if (rem == 0) finishTimer();
        }
    }

    public void onDestroy() {
        handler.removeCallbacks(ticker);
    }

    private String fmt(int sec) {
        int s = Math.max(0, sec);
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    private void playChime() {
        new Thread(() -> {
            try {
                int sr = 22050;
                double dur = 0.55;
                int n = (int) (sr * dur);
                short[] buf = new short[n * 2];
                double[] freqs = { 660.0, 880.0 };
                for (int t = 0; t < 2; t++) {
                    int offset = (int) (t * 0.28 * sr);
                    for (int i = 0; i < n; i++) {
                        int idx = offset + i;
                        if (idx >= buf.length) break;
                        double env = Math.sin(Math.PI * i / n) * Math.exp(-3.2 * i / n);
                        double sample = Math.sin(2.0 * Math.PI * freqs[t] * i / sr) * env * 0.35;
                        buf[idx] += (short) (sample * Short.MAX_VALUE);
                    }
                }
                AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                    .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                    .setBufferSizeInBytes(buf.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
                track.write(buf, 0, buf.length);
                track.play();
                Thread.sleep(1100);
                track.release();
            } catch (Exception ignored) {}
        }).start();
    }
}
