package com.studymaster.hsc.ui;

import android.content.Context;
import android.content.Intent;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** "পড়া শুরু" tab — mockup timer dial screen + study room sub-screen. */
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
    private boolean goalsExpanded = false;

    // Study room: live presence peers from Firebase (+ friends by code)
    private boolean modeRoom = false;
    private boolean roomJoined = false;
    private long roomJoinedAt = 0L;
    private long roomOpenedAt = 0L;
    private int roomBeat = 0;
    private TextView roomClockTxt;
    private TextView roomCountTxt;
    private LinearLayout roomListBox;
    private final List<StudyRoomManager.Peer> roomPeers = new ArrayList<>();
    private final List<StudyRoomManager.Peer> roomFriends = new ArrayList<>();
    private List<StudyRoomManager.Peer> roomRandomPeers = new ArrayList<>();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TimerDialView dialView;
    private TextView digitView;
    private TextView pctView;
    private LinearLayout toggleBtn;
    private TextView toggleIcon;
    private TextView toggleLabel;
    private TextView todayTimeTxt;
    private TextView chapTitleTxt;
    private TextView chapSubTxt;
    private TextView goalSubTxt;
    private LinearLayout goalListBox;
    private LinearLayout goalBarBox;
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
            if (roomJoined) {
                roomBeat++;
                if (roomBeat >= 60) {
                    roomBeat = 0;
                    long since = System.currentTimeMillis() - Math.max(0, (tTotal - tLeft)) * 1000L;
                    StudyRoomManager.registerPresence(host, StudyRoomManager.STATE_STUDYING, since);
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

    private final Runnable roomTicker = new Runnable() {
        @Override
        public void run() {
            if (!modeRoom) return;
            if (roomClockTxt != null) {
                roomClockTxt.setText(UiKit.bnClock(computeRoomClockSec()));
            }
            handler.postDelayed(this, 1000);
        }
    };

    private final Runnable roomPoll = new Runnable() {
        @Override
        public void run() {
            if (!modeRoom) return;
            if (roomJoined) {
                long since = isRunning
                    ? System.currentTimeMillis() - Math.max(0, (tTotal - tLeft)) * 1000L
                    : (roomJoinedAt > 0 ? roomJoinedAt : System.currentTimeMillis());
                StudyRoomManager.registerPresence(host,
                    isRunning ? StudyRoomManager.STATE_STUDYING : StudyRoomManager.STATE_PRESENT, since);
            }
            refreshRoomPeers();
            handler.postDelayed(this, 15000);
        }
    };

    private int computeRoomClockSec() {
        long now = System.currentTimeMillis();
        if (roomJoined && roomJoinedAt > 0) return (int) Math.max(0, (now - roomJoinedAt) / 1000);
        long best = 0;
        for (StudyRoomManager.Peer peer : roomPeers) {
            if (peer.since > 0) best = Math.max(best, now - peer.since);
        }
        if (best <= 0) {
            for (StudyRoomManager.Peer rp : roomRandomPeers) best = Math.max(best, rp.since);
            return (int) Math.max(0, best / 1000);
        }
        return (int) Math.max(0, best / 1000);
    }

    private void refreshRoomPeers() {
        StudyRoomManager.fetchPeers(host, new com.studymaster.hsc.data.FirebaseClient.Callback<List<StudyRoomManager.Peer>>() {
            @Override public void onSuccess(List<StudyRoomManager.Peer> peers) {
                if (!modeRoom) return;
                roomPeers.clear();
                if (peers != null) roomPeers.addAll(peers);
                rebuildRoomList();
            }
            @Override public void onError(String message) {}
        });
        StudyRoomManager.fetchFriends(host, new com.studymaster.hsc.data.FirebaseClient.Callback<List<StudyRoomManager.Peer>>() {
            @Override public void onSuccess(List<StudyRoomManager.Peer> friends) {
                if (!modeRoom) return;
                roomFriends.clear();
                if (friends != null) roomFriends.addAll(friends);
                rebuildRoomList();
            }
            @Override public void onError(String message) {}
        });
    }

    public TimerTab(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        this.roomJoined = host.storage().getPrefBoolean("room_joined", false);
        if (this.roomJoined) this.roomJoinedAt = System.currentTimeMillis();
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

    /** Play the entrance animation when the timer tab is shown. */
    public void onTabShown() {
        if (!modeRoom) UiKit.applyEnterAnimations(root);
        paintTimer();
    }

    public void openRoom() {
        modeRoom = true;
        roomOpenedAt = System.currentTimeMillis();
        roomRandomPeers = generateRandomPeers();
        if (roomJoined && roomJoinedAt <= 0) roomJoinedAt = roomOpenedAt;
        StudyRoomManager.ensureMyCode(host);
        render();
        handler.removeCallbacks(roomTicker);
        handler.removeCallbacks(roomPoll);
        handler.post(roomTicker);
        handler.post(roomPoll);
    }

    public void resetRoom() {
        if (modeRoom) {
            modeRoom = false;
            handler.removeCallbacks(roomTicker);
            handler.removeCallbacks(roomPoll);
            render();
        }
    }

    public boolean handleBack() {
        if (modeRoom) {
            modeRoom = false;
            handler.removeCallbacks(roomTicker);
            handler.removeCallbacks(roomPoll);
            render();
            return true;
        }
        return false;
    }

    /** Focus a chapter and load a fresh study session of the given length (idle only). */
    public void prepareStudy(String chapterId, int minutes) {
        if (chapterId != null && !chapterId.isEmpty()) host.state().focusChapterId = chapterId;
        if (modeRoom) {
            modeRoom = false;
            handler.removeCallbacks(roomTicker);
            handler.removeCallbacks(roomPoll);
        }
        if (!isRunning) {
            tMode = "study";
            tTotal = Math.max(1, minutes) * 60;
            tLeft = tTotal;
        }
        render();
    }

    public void render() {
        root.removeAllViews();
        ThemeManager tm = host.theme();
        scroll.setBackground(tm.bgDrawable());
        roomClockTxt = null;
        roomCountTxt = null;
        roomListBox = null;

        // Enforce Admin Feature Flag: timerEnabled
        if (host.remoteConfig() != null && !host.remoteConfig().get().timerEnabled) {
            if (isRunning) pauseTimer(false);
            LinearLayout off = UiKit.cardBox(ctx, tm, 24);
            off.setGravity(Gravity.CENTER_HORIZONTAL);
            off.addView(Icons.view(ctx, "ban", 34, tm.amber));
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

        if (modeRoom) {
            renderRoom(tm);
            return;
        }

        root.addView(UiKit.screenHeader(ctx, tm, "পড়া শুরু", "ফোন পাশে রাখুন, শুধু একটি কাজ করুন"));
        root.addView(UiHelper.spacer(ctx, 16));

        // Focus chapter picker card
        LinearLayout picker = UiHelper.hBox(ctx);
        picker.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 22)));
        picker.setElevation(0);
        int px = UiHelper.dp(ctx, 14);
        picker.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        picker.addView(UiKit.iconTile(ctx, tm, "indigo", "book-open", 19, 48));
        picker.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout pCol = UiHelper.vBox(ctx);
        chapTitleTxt = UiHelper.text(ctx, "", 15.5f, tm.txt, Fonts.bold(ctx));
        pCol.addView(chapTitleTxt);
        pCol.addView(UiHelper.spacer(ctx, 2));
        chapSubTxt = UiHelper.text(ctx, "", 12, tm.txt2, Fonts.reg(ctx));
        pCol.addView(chapSubTxt);
        picker.addView(pCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView changeTxt = UiHelper.text(ctx, "বদলান", 14.5f, tm.brand, Fonts.bold(ctx));
        picker.addView(changeTxt);
        picker.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openChapterPickerModal(); });
        root.addView(picker);
        root.addView(UiHelper.spacer(ctx, 14));

        // Duration chips
        LinearLayout chips = UiHelper.hBox(ctx);
        Object[][] defs = new Object[][] {
            { "study", "২৫ মিনিট", 25 },
            { "deep",  "৫০ মিনিট", 50 },
            { "short", "বিরতি ৫", 5 },
            { "long",  "১৫", 15 }
        };
        for (int i = 0; i < defs.length; i++) {
            final String m = (String) defs[i][0];
            final int mins = (Integer) defs[i][2];
            boolean on = m.equals(tMode);
            TextView chip = UiKit.chip(ctx, tm, (String) defs[i][1], on);
            chip.setOnClickListener(v -> {
                if (isRunning) pauseTimer(false);
                tMode = m;
                tTotal = mins * 60;
                tLeft = tTotal;
                UiHelper.buzz(ctx, 8);
                render();
            });
            chips.addView(chip);
            if (i < defs.length - 1) chips.addView(UiHelper.hSpacer(ctx, 8));
        }
        root.addView(chips);
        root.addView(UiHelper.spacer(ctx, 20));

        // Big dial
        FrameLayout dialFrame = new FrameLayout(ctx);
        int dialSize = UiHelper.dp(ctx, 252);
        dialView = new TimerDialView(ctx);
        dialView.applyTheme(tm);
        dialFrame.addView(dialView, new FrameLayout.LayoutParams(dialSize, dialSize, Gravity.CENTER));
        LinearLayout center = UiHelper.vBox(ctx);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        digitView = UiHelper.text(ctx, SyllabusData.bn(fmt(tLeft)), 50, tm.txt, Fonts.numExtra(ctx));
        digitView.setGravity(Gravity.CENTER);
        center.addView(digitView, UiHelper.lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        center.addView(UiHelper.spacer(ctx, 4));
        pctView = UiHelper.text(ctx, "প্রস্তুত হলে শুরু করুন", 12.5f, tm.txt2, Fonts.reg(ctx));
        pctView.setGravity(Gravity.CENTER);
        center.addView(pctView, UiHelper.lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        dialFrame.addView(center, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        LinearLayout dialWrap = UiHelper.hBox(ctx);
        dialWrap.setGravity(Gravity.CENTER);
        dialWrap.addView(dialFrame, UiHelper.lp(dialSize, dialSize));
        root.addView(dialWrap);
        root.addView(UiHelper.spacer(ctx, 18));

        // Start / pause (amber)
        toggleBtn = UiHelper.hBox(ctx);
        toggleBtn.setGravity(Gravity.CENTER);
        toggleIcon = Icons.view(ctx, "play", 15, tm.onAmber);
        toggleLabel = UiHelper.text(ctx, "শুরু করুন", 16, tm.onAmber, Fonts.bold(ctx));
        toggleBtn.addView(toggleIcon);
        toggleBtn.addView(UiHelper.hSpacer(ctx, 8));
        toggleBtn.addView(toggleLabel);
        toggleBtn.setOnClickListener(v -> {
            if (isRunning) pauseTimer(true);
            else startTimer();
            UiHelper.buzz(ctx, 10);
        });
        root.addView(toggleBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 54)));
        root.addView(UiHelper.spacer(ctx, 12));

        // -5 / +5 minutes
        LinearLayout adjRow = UiHelper.hBox(ctx);
        TextView minusBtn = UiHelper.text(ctx, "-৫ মিনিট", 14.5f, tm.txt, Fonts.bold(ctx));
        minusBtn.setGravity(Gravity.CENTER);
        minusBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 16)));
        minusBtn.setElevation(0);
        minusBtn.setOnClickListener(v -> adjustTimer(-5));
        adjRow.addView(minusBtn, UiHelper.lp(0, UiHelper.dp(ctx, 50), 1));
        adjRow.addView(UiHelper.hSpacer(ctx, 10));
        TextView plusBtn = UiHelper.text(ctx, "+৫ মিনিট", 14.5f, tm.txt, Fonts.bold(ctx));
        plusBtn.setGravity(Gravity.CENTER);
        plusBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 16)));
        plusBtn.setElevation(0);
        plusBtn.setOnClickListener(v -> adjustTimer(5));
        adjRow.addView(plusBtn, UiHelper.lp(0, UiHelper.dp(ctx, 50), 1));
        root.addView(adjRow);

        TextView resetTxt = UiHelper.text(ctx, "রিসেট করুন", 12.5f, tm.txt3, Fonts.semi(ctx));
        resetTxt.setGravity(Gravity.CENTER);
        resetTxt.setLayoutParams(UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        resetTxt.setPadding(0, UiHelper.dp(ctx, 10), 0, 0);
        resetTxt.setOnClickListener(v -> {
            if (isRunning) pauseTimer(true);
            tLeft = tTotal;
            paintTimer();
            UiHelper.buzz(ctx, 12);
        });
        root.addView(resetTxt);
        root.addView(UiHelper.spacer(ctx, 14));

        // Today's studied time -> manual time modal
        todayTimeTxt = UiHelper.text(ctx, "আজ পড়েছেন " + UiKit.bnDuration(host.state().todayStudySeconds()),
            15.5f, tm.txt, Fonts.bold(ctx));
        LinearLayout manualRow = UiHelper.hBox(ctx);
        manualRow.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 22)));
        manualRow.setElevation(0);
        manualRow.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        manualRow.addView(UiKit.iconTile(ctx, tm, "green", "clock", 19, 48));
        manualRow.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout mCol = UiHelper.vBox(ctx);
        mCol.addView(todayTimeTxt);
        mCol.addView(UiHelper.spacer(ctx, 2));
        mCol.addView(UiHelper.text(ctx, "অফলাইনে পড়া সময়ও যোগ করা যায়", 12, tm.txt2, Fonts.reg(ctx)));
        manualRow.addView(mCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        manualRow.addView(Icons.view(ctx, "plus", 17, tm.txt));
        manualRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openManualTimeModal(); });
        root.addView(manualRow);
        root.addView(UiHelper.spacer(ctx, 12));

        // Today's own goals (collapsed row -> expandable editor)
        LinearLayout goalCard = UiKit.cardBox(ctx, tm, 14);
        LinearLayout gHead = UiHelper.hBox(ctx);
        gHead.addView(UiKit.iconTile(ctx, tm, "amber", "list-check", 18, 48));
        gHead.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout gCol = UiHelper.vBox(ctx);
        gCol.addView(UiHelper.text(ctx, "আজকের নিজের লক্ষ্য", 15.5f, tm.txt, Fonts.bold(ctx)));
        gCol.addView(UiHelper.spacer(ctx, 2));
        goalSubTxt = UiHelper.text(ctx, "একটি ছোট কাজ লিখে রাখুন", 12, tm.txt2, Fonts.reg(ctx));
        gCol.addView(goalSubTxt);
        gHead.addView(gCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        gHead.addView(Icons.view(ctx, "plus", 17, tm.txt));
        gHead.setOnClickListener(v -> {
            goalsExpanded = !goalsExpanded;
            render();
            UiHelper.buzz(ctx, 8);
        });
        goalCard.addView(gHead);

        LinearLayout editor = UiHelper.vBox(ctx);
        editor.setVisibility(goalsExpanded ? View.VISIBLE : View.GONE);
        editor.addView(UiHelper.spacer(ctx, 12));
        LinearLayout addRow = UiHelper.hBox(ctx);
        goalInput = new EditText(ctx);
        goalInput.setHint("নতুন লক্ষ্য লিখুন...");
        goalInput.setHintTextColor(tm.txt3);
        goalInput.setTextColor(tm.txt);
        goalInput.setTextSize(13f);
        goalInput.setTypeface(Fonts.reg(ctx));
        goalInput.setSingleLine(true);
        goalInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        goalInput.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        int ip = UiHelper.dp(ctx, 12);
        goalInput.setPadding(ip, ip, ip, ip);
        goalInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                addGoal();
                return true;
            }
            return false;
        });
        addRow.addView(goalInput, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        addRow.addView(UiHelper.hSpacer(ctx, 8));
        TextView addBtn = Icons.view(ctx, "plus", 15, tm.onAmber);
        addBtn.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 12)));
        addBtn.setOnClickListener(v -> addGoal());
        addRow.addView(addBtn, UiHelper.lp(UiHelper.dp(ctx, 44), UiHelper.dp(ctx, 44)));
        editor.addView(addRow);
        editor.addView(UiHelper.spacer(ctx, 10));
        goalBarBox = UiHelper.vBox(ctx);
        editor.addView(goalBarBox);
        goalListBox = UiHelper.vBox(ctx);
        editor.addView(goalListBox);
        goalCard.addView(editor);
        root.addView(goalCard);
        root.addView(UiHelper.spacer(ctx, 12));

        // Study room entry
        LinearLayout roomRow = UiKit.rowCard(ctx, tm, "indigo", "user-plus",
            "স্টাডি রুম", "বন্ধুদের সাথে একই সময়ে পড়ুন", "chevron");
        roomRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); openRoom(); });
        root.addView(roomRow);

        updateChapterPickerTrigger();
        paintTimer();
        renderGoals();
        UiKit.applyEnterAnimations(root);
    }

    // ---------- study room (live presence + friends by code) ----------
    private void renderRoom(ThemeManager tm) {
        root.addView(UiKit.screenHeader(ctx, tm, "স্টাডি রুম", "বন্ধুদের সাথে একই সময়ে পড়ুন"));
        root.addView(UiHelper.spacer(ctx, 16));

        LinearLayout hero = UiKit.heroBox(ctx, tm);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView kick = UiHelper.text(ctx, "চলছে, সবার ফোকাস সময়", 12.5f, Color.argb(215, 255, 255, 255), Fonts.reg(ctx));
        kick.setGravity(Gravity.CENTER);
        hero.addView(kick);
        hero.addView(UiHelper.spacer(ctx, 8));
        roomClockTxt = UiHelper.text(ctx, UiKit.bnClock(computeRoomClockSec()), 44, Color.WHITE, Fonts.numExtra(ctx));
        roomClockTxt.setGravity(Gravity.CENTER);
        hero.addView(roomClockTxt);
        hero.addView(UiHelper.spacer(ctx, 8));
        roomCountTxt = UiHelper.text(ctx, "", 12.5f, Color.argb(215, 255, 255, 255), Fonts.reg(ctx));
        roomCountTxt.setGravity(Gravity.CENTER);
        hero.addView(roomCountTxt);
        root.addView(hero);
        root.addView(UiHelper.spacer(ctx, 14));

        roomListBox = UiHelper.vBox(ctx);
        root.addView(roomListBox);
        rebuildRoomList();

        LinearLayout joinBtn;
        if (roomJoined) {
            joinBtn = UiKit.amberButton(ctx, tm, "রুম থেকে বের হন");
            if (joinBtn.getChildCount() > 0 && joinBtn.getChildAt(0) instanceof TextView) {
                ((TextView) joinBtn.getChildAt(0)).setText(Icons.s("arrow-right-from-bracket"));
            }
        } else {
            joinBtn = UiKit.amberButton(ctx, tm, "আমিও যোগ দিই");
        }
        joinBtn.setOnClickListener(v -> {
            UiHelper.buzz(ctx, 8);
            if (!roomJoined) {
                if (host.firebase().getCurrentUid() == null || host.firebase().getCurrentUid().isEmpty()) {
                    host.toast("রুমে যোগ দিতে লগইন করুন", "warn");
                    host.openAuthModal();
                    return;
                }
                roomJoined = true;
                roomJoinedAt = System.currentTimeMillis();
                host.storage().putPrefBoolean("room_joined", true);
                StudyRoomManager.ensureMyCode(host);
                long since = isRunning
                    ? System.currentTimeMillis() - Math.max(0, (tTotal - tLeft)) * 1000L
                    : roomJoinedAt;
                StudyRoomManager.registerPresence(host,
                    isRunning ? StudyRoomManager.STATE_STUDYING : StudyRoomManager.STATE_PRESENT, since);
                host.toast("স্টাডি রুমে যোগ দিলেন — শুভ পড়াশোনা!", "ok");
                render();
            } else {
                roomJoined = false;
                roomJoinedAt = 0;
                host.storage().putPrefBoolean("room_joined", false);
                StudyRoomManager.leave(host);
                host.toast("স্টাডি রুম থেকে বের হলেন", "info");
                render();
            }
        });
        root.addView(joinBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 52)));
        root.addView(UiHelper.spacer(ctx, 12));

        String myUid = host.firebase().getCurrentUid();
        String myCode = (myUid != null && !myUid.isEmpty())
            ? StudyRoomManager.myCode(myUid) : "লগইন করুন";
        LinearLayout inviteRow = UiKit.rowCard(ctx, tm, "indigo", "user-plus",
            "বন্ধুকে ডাকুন", "আপনার কোড: " + myCode + " • কোড দিয়ে বন্ধু যোগ করুন", "chevron");
        inviteRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); showFriendDialog(); });
        root.addView(inviteRow);
        root.addView(UiHelper.spacer(ctx, 12));
        TextView myCodeHint = UiHelper.text(ctx,
            "স্টাডি রুমে যারা এখন পড়ছে তারাই এখানে দেখা যাবে। কেউ না থাকলে অনুপ্রেরণার জন্য কিছু নাম দেখানো হয়।",
            11.5f, tm.txt3, Fonts.reg(ctx));
        myCodeHint.setGravity(Gravity.CENTER);
        root.addView(myCodeHint);
    }

    private void rebuildRoomList() {
        if (roomListBox == null) return;
        ThemeManager tm = host.theme();
        roomListBox.removeAllViews();
        boolean anyRow = false;
        java.util.Set<String> friendUids = new java.util.HashSet<>();
        for (StudyRoomManager.Peer f : roomFriends) friendUids.add(f.uid);

        // Live peers (studying first, already sorted by manager)
        for (StudyRoomManager.Peer peer : roomPeers) {
            boolean studying = StudyRoomManager.STATE_STUDYING.equals(peer.state);
            String what = !peer.chapter.isEmpty() ? peer.chapter + " পড়ছে"
                : (!peer.subject.isEmpty() ? peer.subject + " পড়ছে" : "পড়ছে");
            if (!studying) what = "বিরতিতে";
            if (friendUids.contains(peer.uid)) what = what + " • বন্ধু";
            long mins = peer.since > 0 ? Math.max(0, (System.currentTimeMillis() - peer.since) / 60000) : 0;
            String right = studying ? SyllabusData.bn(mins) + " মি." : null;
            roomListBox.addView(roomMemberRow(tm, studying ? "indigo" : "amber", peer.name, what, right));
            roomListBox.addView(UiHelper.spacer(ctx, 12));
            anyRow = true;
        }

        // Friends who are not currently in the room
        for (StudyRoomManager.Peer f : roomFriends) {
            boolean inRoom = false;
            for (StudyRoomManager.Peer peer : roomPeers) if (peer.uid.equals(f.uid)) { inRoom = true; break; }
            if (inRoom) continue;
            String sub = "বন্ধু" + (!f.code.isEmpty() ? " • কোড " + f.code : "") + " • এখন রুমে নেই";
            roomListBox.addView(roomMemberRow(tm, "indigo", f.name, sub, null));
            roomListBox.addView(UiHelper.spacer(ctx, 12));
            anyRow = true;
        }

        // Nobody around: inspirational random peers (regenerated each room visit)
        if (!anyRow) {
            if (roomRandomPeers.isEmpty()) roomRandomPeers = generateRandomPeers();
            for (StudyRoomManager.Peer rp : roomRandomPeers) {
                roomListBox.addView(roomMemberRow(tm, "indigo", rp.name, rp.chapter + " পড়ছে",
                    SyllabusData.bn(rp.since / 60000) + " মি."));
                roomListBox.addView(UiHelper.spacer(ctx, 12));
            }
        }

        if (roomCountTxt != null) {
            int studyingCount = 0;
            for (StudyRoomManager.Peer peer : roomPeers) {
                if (StudyRoomManager.STATE_STUDYING.equals(peer.state)) studyingCount++;
            }
            int total = roomPeers.size() + (roomJoined ? 1 : 0);
            if (total == 0) total = Math.max(1, roomRandomPeers.size());
            roomCountTxt.setText(SyllabusData.bn(total) + " জন রুমে আছেন"
                + (studyingCount > 0 ? " • " + SyllabusData.bn(studyingCount) + " জন পড়ছেন" : ""));
        }
    }

    private List<StudyRoomManager.Peer> generateRandomPeers() {
        List<StudyRoomManager.Peer> out = new ArrayList<>();
        String[] names = {"রাফি", "নুসরাত", "তানভীর", "মীম", "সাকিব", "তাহমিদ", "আরিফ",
            "ফারহানা", "তানজিদ", "সাদিয়া", "রাকিব", "নাবিলা", "হাসান", "শারমিন", "রিফাত", "আয়েশা"};
        List<String> pool = new ArrayList<>(java.util.Arrays.asList(names));
        java.util.Collections.shuffle(pool, new java.util.Random());
        java.util.Random rnd = new java.util.Random();
        List<SyllabusData.Subject> subjects = host.activeSyllabus();
        for (int i = 0; i < Math.min(3, pool.size()); i++) {
            StudyRoomManager.Peer peer = new StudyRoomManager.Peer();
            peer.name = pool.get(i);
            peer.state = StudyRoomManager.STATE_STUDYING;
            peer.since = (4 + rnd.nextInt(42)) * 60000L; // stored as minutes in this fallback
            if (subjects != null && !subjects.isEmpty()) {
                SyllabusData.Subject sub = subjects.get(rnd.nextInt(subjects.size()));
                peer.subject = UiKit.baseSubject(sub.subject);
                if (!sub.chapters.isEmpty()) {
                    peer.chapter = UiKit.chapterShortName(sub.chapters.get(rnd.nextInt(sub.chapters.size())).name);
                } else {
                    peer.chapter = peer.subject;
                }
            } else {
                peer.chapter = "পড়ছে";
            }
            out.add(peer);
        }
        return out;
    }

    private LinearLayout roomMemberRow(ThemeManager tm, String kind, String name, String sub, String mins) {
        LinearLayout row = UiHelper.hBox(ctx);
        row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
        row.setClipToOutline(true);
        row.setElevation(0);
        int px = UiHelper.dp(ctx, 14);
        row.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        row.addView(UiKit.iconTile(ctx, tm, kind, "user", 19, 48));
        row.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(UiHelper.text(ctx, name, 15.5f, tm.txt, Fonts.bold(ctx)));
        col.addView(UiHelper.spacer(ctx, 2));
        col.addView(UiHelper.text(ctx, sub, 12, tm.txt2, Fonts.reg(ctx)));
        row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (mins != null) {
            row.addView(UiHelper.text(ctx, mins, 14.5f, tm.tileGreenIcon, Fonts.numBold(ctx)));
        }
        return row;
    }

    private void showFriendDialog() {
        ThemeManager tm = host.theme();
        String myUid = host.firebase().getCurrentUid();
        boolean loggedIn = myUid != null && !myUid.isEmpty();
        String myCode = loggedIn ? StudyRoomManager.ensureMyCode(host) : "";

        android.app.Dialog d = new android.app.Dialog(ctx);
        LinearLayout box = UiKit.cardBox(ctx, tm, 18);
        box.addView(UiHelper.text(ctx, "বন্ধুকে ডাকুন", 17, tm.txt, Fonts.bold(ctx)));
        box.addView(UiHelper.spacer(ctx, 4));
        if (loggedIn) {
            box.addView(UiHelper.text(ctx,
                "আপনার বন্ধু কোড বন্ধুকে দিন — সে কোড দিয়েই আপনাকে খুঁজে পাবে।",
                12.5f, tm.txt2, Fonts.reg(ctx)));
            box.addView(UiHelper.spacer(ctx, 10));
            LinearLayout codeRow = UiHelper.hBox(ctx);
            codeRow.setBackground(tm.round(tm.tileIndigoBg, UiHelper.dp(ctx, 12)));
            codeRow.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12));
            TextView codeTv = UiHelper.text(ctx, myCode, 18, tm.tileIndigoIcon, Fonts.numBold(ctx));
            codeRow.addView(codeTv, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView shareBtn = UiHelper.text(ctx, "শেয়ার", 13, tm.tileIndigoIcon, Fonts.bold(ctx));
            shareBtn.setOnClickListener(v -> {
                try {
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("text/plain");
                    share.putExtra(Intent.EXTRA_TEXT,
                        "Study Master স্টাডি রুমে একসাথে পড়ি! আমার বন্ধু কোড: " + myCode);
                    ctx.startActivity(Intent.createChooser(share, "বন্ধুকে কোড পাঠান"));
                } catch (Exception e) {
                    host.toast("শেয়ার করা যায়নি", "warn");
                }
            });
            codeRow.addView(shareBtn);
            box.addView(codeRow);
            box.addView(UiHelper.spacer(ctx, 14));
        } else {
            box.addView(UiHelper.text(ctx, "বন্ধু যোগ করতে লগইন করুন।", 12.5f, tm.txt2, Fonts.reg(ctx)));
            box.addView(UiHelper.spacer(ctx, 12));
        }

        box.addView(UiHelper.text(ctx, "বন্ধুর কোড দিন", 13, tm.txt, Fonts.bold(ctx)));
        box.addView(UiHelper.spacer(ctx, 7));
        LinearLayout findRow = UiHelper.hBox(ctx);
        EditText codeIn = new EditText(ctx);
        codeIn.setHint("বন্ধুর ৬ অক্ষরের কোড");
        codeIn.setHintTextColor(tm.txt3);
        codeIn.setTextColor(tm.txt);
        codeIn.setTextSize(15f);
        codeIn.setTypeface(Fonts.numSemi(ctx));
        codeIn.setSingleLine(true);
        codeIn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        int cp = UiHelper.dp(ctx, 12);
        codeIn.setPadding(cp, cp, cp, cp);
        findRow.addView(codeIn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        findRow.addView(UiHelper.hSpacer(ctx, 8));
        TextView findBtn = UiHelper.text(ctx, "খুঁজুন", 13.5f, tm.onAmber, Fonts.bold(ctx));
        findBtn.setGravity(Gravity.CENTER);
        findBtn.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 12)));
        findBtn.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 12));
        findRow.addView(findBtn);
        box.addView(findRow);
        box.addView(UiHelper.spacer(ctx, 12));

        LinearLayout resultBox = UiHelper.vBox(ctx);
        box.addView(resultBox);

        findBtn.setOnClickListener(v -> {
            String code = codeIn.getText().toString().trim();
            if (code.isEmpty()) { host.toast("বন্ধুর কোড লিখুন", "warn"); return; }
            resultBox.removeAllViews();
            TextView searching = UiHelper.text(ctx, "খোঁজা হচ্ছে…", 13, tm.txt2, Fonts.med(ctx));
            resultBox.addView(searching);
            StudyRoomManager.lookupCode(host, code, new com.studymaster.hsc.data.FirebaseClient.Callback<StudyRoomManager.FriendInfo>() {
                @Override public void onSuccess(final StudyRoomManager.FriendInfo info) {
                    resultBox.removeAllViews();
                    if (info.uid.equals(myUid)) {
                        resultBox.addView(UiHelper.text(ctx, "এটি আপনার নিজের কোড।", 13, tm.txt2, Fonts.med(ctx)));
                        return;
                    }
                    LinearLayout card = UiHelper.hBox(ctx);
                    card.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 16)));
                    card.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 12));
                    card.addView(UiKit.iconTile(ctx, tm, "green", "user-check", 18, 46));
                    card.addView(UiHelper.hSpacer(ctx, 11));
                    LinearLayout col2 = UiHelper.vBox(ctx);
                    col2.addView(UiHelper.text(ctx, info.name, 15, tm.txt, Fonts.bold(ctx)));
                    col2.addView(UiHelper.spacer(ctx, 2));
                    col2.addView(UiHelper.text(ctx, "কোড: " + info.code, 12, tm.txt2, Fonts.reg(ctx)));
                    card.addView(col2, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    resultBox.addView(card);
                    resultBox.addView(UiHelper.spacer(ctx, 10));
                    LinearLayout addBtn = UiKit.amberButton(ctx, tm, "বন্ধু হিসেবে যোগ করুন");
                    addBtn.setOnClickListener(av -> {
                        StudyRoomManager.addFriend(host, info, new com.studymaster.hsc.data.FirebaseClient.Callback<Boolean>() {
                            @Override public void onSuccess(Boolean ok) {
                                host.toast(info.name + "-কে বন্ধু যোগ করা হয়েছে", "ok");
                                d.dismiss();
                                refreshRoomPeers();
                            }
                            @Override public void onError(String message) {
                                host.toast("যোগ করা যায়নি: " + message, "warn");
                            }
                        });
                    });
                    resultBox.addView(addBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 46)));
                }
                @Override public void onError(String message) {
                    resultBox.removeAllViews();
                    resultBox.addView(UiHelper.text(ctx, message, 13, tm.rose, Fonts.med(ctx)));
                }
            });
        });

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(UiHelper.dp(ctx, 340), android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    public void updateChapterPickerTrigger() {
        if (chapTitleTxt == null || chapSubTxt == null) return;
        ThemeManager tm = host.theme();
        String cid = host.state().focusChapterId;
        SyllabusData.Chapter c = (cid != null && !cid.isEmpty()) ? host.chapterIndex().get(cid) : null;
        if (c != null) {
            chapTitleTxt.setText(UiKit.chapterShortName(c.name));
            SyllabusData.Subject sub = UiKit.subjectOf(host, c);
            chapSubTxt.setText(c.subject + ", অধ্যায় " + SyllabusData.bn(UiKit.chapterPos(sub, c)));
        } else {
            chapTitleTxt.setText("অধ্যায় নির্বাচন করুন");
            chapSubTxt.setText("ট্যাপ করে অধ্যায় বেছে নিন");
        }
        chapTitleTxt.setTextColor(tm.txt);
    }

    public void updateLiveStudyTime() {
        if (todayTimeTxt != null) {
            todayTimeTxt.setText("আজ পড়েছেন " + UiKit.bnDuration(host.state().todayStudySeconds()));
        }
    }

    public void renderGoals() {
        if (goalListBox == null) return;
        goalListBox.removeAllViews();
        ThemeManager tm = host.theme();
        List<AppState.GoalItem> goals = host.state().goals;
        int doneCnt = 0;
        for (AppState.GoalItem g : goals) if (g.done) doneCnt++;
        if (goalSubTxt != null) {
            goalSubTxt.setText(goals.isEmpty() ? "একটি ছোট কাজ লিখে রাখুন"
                : SyllabusData.bn(doneCnt) + "/" + SyllabusData.bn(goals.size()) + " সম্পন্ন");
        }
        if (goalBarBox != null) {
            goalBarBox.removeAllViews();
            if (!goals.isEmpty()) {
                goalBarBox.addView(UiKit.progressBar(ctx, tm, goals.size() > 0 ? doneCnt / (float) goals.size() : 0f));
                goalBarBox.addView(UiHelper.spacer(ctx, 10));
            }
        }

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
            row.setBackground(tm.roundBorder(tm.surface2, g.done ? ThemeManager.withAlpha(tm.green, 120) : tm.line,
                UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
            row.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9));

            TextView chk = Icons.view(ctx, "check", 10, g.done ? Color.WHITE : Color.TRANSPARENT);
            chk.setBackground(g.done
                ? tm.round(tm.green, UiHelper.dp(ctx, 6))
                : tm.roundBorder(Color.TRANSPARENT, tm.line, UiHelper.dp(ctx, 1.5f), UiHelper.dp(ctx, 6)));
            chk.setOnClickListener(v -> toggleGoal(g));
            row.addView(chk, UiHelper.lp(UiHelper.dp(ctx, 22), UiHelper.dp(ctx, 22)));
            row.addView(UiHelper.hSpacer(ctx, 10));

            TextView txt = UiHelper.text(ctx, g.text, 13, g.done ? tm.txt3 : tm.txt, Fonts.med(ctx));
            if (g.done) txt.setPaintFlags(txt.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            txt.setOnClickListener(v -> toggleGoal(g));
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

    private void toggleGoal(AppState.GoalItem g) {
        g.done = !g.done;
        host.state().markActivity();
        host.save(true);
        boolean allDone = !host.state().goals.isEmpty();
        for (AppState.GoalItem o : host.state().goals) if (!o.done) allDone = false;
        renderGoals();
        host.refreshStatsOnly();
        if (allDone && g.done) {
            host.celebrate();
            host.toast("সব লক্ষ্য সম্পন্ন হয়েছে!", "ok");
        }
        UiHelper.buzz(ctx, 10);
    }

    private void addGoal() {
        if (goalInput == null) return;
        String v = goalInput.getText().toString().trim();
        if (v.isEmpty()) return;
        host.state().goals.add(new AppState.GoalItem("g" + System.currentTimeMillis(), v, false));
        goalInput.setText("");
        host.save(true);
        renderGoals();
        UiHelper.buzz(ctx, 8);
    }

    private void paintToggleBtn() {
        if (toggleBtn == null || toggleIcon == null || toggleLabel == null) return;
        ThemeManager tm = host.theme();
        toggleIcon.setText(Icons.s(isRunning ? "pause" : "play"));
        toggleIcon.setTextColor(tm.onAmber);
        toggleLabel.setText(isRunning ? "থামুন" : "শুরু করুন");
        toggleLabel.setTextColor(tm.onAmber);
        toggleBtn.setBackground(isRunning
            ? tm.gradientBtn(Color.parseColor("#F6A609"), Color.parseColor("#EE8A00"), UiHelper.dp(ctx, 16))
            : tm.amberBtnBg(UiHelper.dp(ctx, 16)));
    }

    private void paintTimer() {
        if (digitView == null) return;
        digitView.setText(SyllabusData.bn(fmt(Math.max(0, tLeft))));
        float ratio = tTotal > 0 ? (float) tLeft / tTotal : 0f;
        if (dialView != null) dialView.setProgress(ratio, isRunning);
        if (pctView != null) {
            if (tLeft >= tTotal && !isRunning) pctView.setText("প্রস্তুত হলে শুরু করুন");
            else pctView.setText(SyllabusData.bn(Math.round(ratio * 100)) + "% সময় বাকি");
        }
        paintToggleBtn();
    }

    private void startTimer() {
        host.ensureNotificationPermission();
        ReminderScheduler.cancelRepeats(ctx);
        isRunning = true;
        if (roomJoined) {
            roomBeat = 0;
            long since = System.currentTimeMillis() - Math.max(0, (tTotal - tLeft)) * 1000L;
            StudyRoomManager.registerPresence(host, StudyRoomManager.STATE_STUDYING, since);
        }
        targetEndTimeMs = System.currentTimeMillis() + tLeft * 1000L;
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
        if (roomJoined) {
            StudyRoomManager.registerPresence(host, StudyRoomManager.STATE_PRESENT,
                roomJoinedAt > 0 ? roomJoinedAt : System.currentTimeMillis());
        }
        host.save(true);
        host.refreshStatsOnly();
        paintTimer();
        if (showMessage) {
            boolean cloud = host.firebase().isLoggedIn() && host.firebase().isOnline();
            host.toast(cloud ? "⏸️ স্টাডি টাইম ক্লাউডে সেভ হয়েছে" : "⏸️ স্টাডি টাইম সেভ হয়েছে", "info");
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
            handler.removeCallbacks(ticker);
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
            host.toast("🎉 সেশন সম্পন্ন হয়েছে!", "ok");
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
        host.toast((deltaMin > 0 ? "+" : "") + SyllabusData.bn(deltaMin) + " মিনিট সমন্বয় করা হয়েছে", "info");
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
        handler.removeCallbacks(roomTicker);
        handler.removeCallbacks(roomPoll);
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
