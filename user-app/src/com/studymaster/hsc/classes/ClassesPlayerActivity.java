package com.studymaster.hsc.classes;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.util.Rational;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.studymaster.hsc.R;
import com.studymaster.hsc.data.SyllabusData;
import com.studymaster.hsc.ui.Fonts;
import com.studymaster.hsc.ui.Icons;

import java.util.List;

/**
 * Video class player — redesigned to the reference mockups:
 *  Portrait: video with overlay transport (back / brightness, -10s / play-pause / +10s,
 *            time + fullscreen + seekbar), then title, speed/notes/progress cards,
 *            mark-complete CTA, prev/next class buttons, "এরপর" up-next list.
 *  Landscape fullscreen: full-bleed video, center transport incl. prev/next,
 *            top lock + brightness, bottom seekbar with time / speed / quality / notes / exit.
 * YouTube's own chrome is off (controls:0 in PlayerServer) and the WebView
 * never receives touches, so no YouTube logo/flash/share UI can appear.
 */
public class ClassesPlayerActivity extends Activity {
    private ClsTheme th;
    private ClassesStore store;
    private String classId;
    private ClassesModels.Cls cls;
    private WebView web;
    private SeekBar seek;
    private TextView curTime, durTime, markBtn, speedLabel, fsSpeedBtn, brightLabel;
    private ImageView playIcon;
    private FrameLayout videoWrap, overlayRoot;
    private View errorOverlay, scrollView, playerRoot;
    private LinearLayout bottomBlock;
    private FrameLayout prevCenterBtn, nextCenterBtn, lockBtn, unlockBtn;
    private View fsTitleBox;
    private ImageView lockIcon;
    private LinearLayout prevBtnB, nextBtnB;
    private boolean scrubbing = false, playing = false, ready = false, fullscreen = false;
    private boolean orientationLocked = false, resultSent = false;
    private boolean controlsLocked = false, inPip = false, wasFullscreenBeforePip = false;
    private boolean bgServiceRunning = false;
    private long reportedDelta = 0;
    private long lastWallMs = 0;
    private double realWatchedAccum = 0;
    private long realCreditedWhole = 0;
    private boolean reportedCompletion = false;
    private BroadcastReceiver pipReceiver;
    private static final String PIP_ACTION = "com.studymaster.hsc.PIP_TOGGLE";

    public interface ProgressListener { void onProgress(long deltaSec); void onCompleted(String chapterId); }
    private static ProgressListener progressListener;
    public static void setProgressListener(ProgressListener l) { progressListener = l; }
    private double lastPos = -1, duration = 0;
    private ClassesModels.Session session;
    private final Handler handler = new Handler();
    private Runnable tickSaver, hideOverlayRunnable, backgroundResumer;
    private boolean wasPlayingBeforePause = false;
    private android.os.PowerManager.WakeLock bgWakeLock;
    private boolean activityResumed = false;
    private double speed = 1.25;
    private double holdSpeed = 2.0;
    private FrameLayout startupCover, bufferShield;
    private View topMask, botMask;
    private final Runnable hideMasksRunnable = () -> hideChromeMasksNow();
    private boolean pinchActive = false;
    private float pinchStartDist = 1f, pinchStartScale = 1f;
    private float pinchStartMidX, pinchStartMidY, pinchBaseTX, pinchBaseTY;
    private final Runnable singleTapRunnable = () -> {
        try {
            if (controlsLocked) return;
            if (overlayRoot != null && overlayRoot.getVisibility() == View.VISIBLE) {
                hideOverlayNow();
                hideChromeMasksNow();
            }
            else showOverlayTemporarily();
        } catch (Exception ignored) {}
    };
    private double[] supportedRates = {0.25, 0.5, 0.75, 1, 1.25, 1.5, 1.75, 2};
    private final java.util.List<String> availableQualities = new java.util.ArrayList<>();
    private boolean holdActive = false, holdArmed = false, holdCancelled = false;
    private float holdDownX, holdDownY;
    private TextView holdBadge;
    private final Runnable holdTimer = () -> {
        holdArmed = false;
        if (!holdCancelled && playing && ready) setHoldActive(true);
    };
    private float downX, downY;
    private long downTime, lastTapTime;
    private int brightIdx = 4; // 0..3 = 25/50/75/100%, 4 = auto

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        th = ClsTheme.get(this);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        store = ClassesStore.get(this);
        classId = getIntent().getStringExtra("class_id");
        cls = store.cls(classId);
        if (cls == null) { finish(); return; }
        speed = getSharedPreferences("classes_prefs", MODE_PRIVATE).getFloat("play_speed", 1.25f);
        holdSpeed = getSharedPreferences("classes_prefs", MODE_PRIVATE).getFloat("hold_speed", 2f);
        currentQuality = getSharedPreferences("classes_prefs", MODE_PRIVATE).getString("play_quality", "auto");
        if (currentQuality == null || currentQuality.isEmpty()) currentQuality = "auto";

        session = new ClassesModels.Session();
        session.classId = cls.id;
        store.sessions.add(session);

        LinearLayout root = new LinearLayout(this);
        playerRoot = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(th.bg);

        // ---- video area with overlay ----
        videoWrap = new FrameLayout(this);
        videoWrap.setBackgroundColor(Color.BLACK);
        int vw = Math.min(getResources().getDisplayMetrics().widthPixels,
                getResources().getDisplayMetrics().heightPixels);
        videoWrap.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (vw * 9f / 16f)));
        web = new BgWebView(this);
        web.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        videoWrap.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if ((r - l) != (or - ol) || (b - t) != (ob - ot)) {
                handler.postDelayed(() -> callJs("resizePlayer()"), 80);
            }
        });
        web.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                downX = ev.getX(); downY = ev.getY(); downTime = System.currentTimeMillis();
            } else if (ev.getAction() == android.view.MotionEvent.ACTION_UP) {
                float dx = ev.getX() - downX, dy = ev.getY() - downY;
                long dt = System.currentTimeMillis() - downTime;
                float lim = ClsUi.dp(this, 24);
                if (dt < 350 && dx * dx + dy * dy < lim * lim) {
                    if (controlsLocked) {
                        if (unlockBtn != null) {
                            unlockBtn.animate().scaleX(1.25f).scaleY(1.25f).setDuration(120)
                                    .withEndAction(() -> unlockBtn.animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();
                        }
                        return true;
                    }
                    long now = System.currentTimeMillis();
                    if (lastTapTime > 0 && now - lastTapTime < 320) {
                        lastTapTime = 0;
                        handler.removeCallbacks(singleTapRunnable);
                        togglePlayPause();
                    } else {
                        lastTapTime = now;
                        handler.removeCallbacks(singleTapRunnable);
                        handler.postDelayed(singleTapRunnable, 300);
                    }
                }
            }
            return true; // consume: YouTube tap chrome (logo/share/pause flash) never appears
        });
        videoWrap.addView(web);
        startupCover = buildStartupCover();
        videoWrap.addView(startupCover);
        bufferShield = buildBufferShield();
        videoWrap.addView(bufferShield);
        topMask = buildChromeMask(true);
        videoWrap.addView(topMask);
        botMask = buildChromeMask(false);
        videoWrap.addView(botMask);
        overlayRoot = buildOverlay();
        videoWrap.addView(overlayRoot);
        unlockBtn = buildUnlockBtn();
        videoWrap.addView(unlockBtn);
        errorOverlay = buildErrorOverlay();
        errorOverlay.setVisibility(View.GONE);
        videoWrap.addView(errorOverlay);
        holdBadge = ClsUi.txt(this, trimSpeed(holdSpeed) + "×", 15, Color.WHITE, true);
        holdBadge.setGravity(Gravity.CENTER);
        holdBadge.setPadding(ClsUi.dp(this, 16), ClsUi.dp(this, 8), ClsUi.dp(this, 16), ClsUi.dp(this, 8));
        android.graphics.drawable.GradientDrawable holdBg = new android.graphics.drawable.GradientDrawable();
        holdBg.setColor(0xB3000000);
        holdBg.setCornerRadius(ClsUi.dp(this, 20));
        holdBadge.setBackground(holdBg);
        holdBadge.setVisibility(View.GONE);
        FrameLayout.LayoutParams holdLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        holdLp.topMargin = ClsUi.dp(this, 62);
        holdBadge.setLayoutParams(holdLp);
        videoWrap.addView(holdBadge);
        root.addView(videoWrap);

        // ---- below-video content (portrait) ----
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scrollView = scroll;
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ClsUi.dp(this, 18), ClsUi.dp(this, 16), ClsUi.dp(this, 18), ClsUi.dp(this, 20));
        scroll.addView(body);

        TextView title = ClsUi.txt(this, cls.title, 24, th.text, true);
        body.addView(title);
        String sub = "";
        ClassesModels.Subject s = store.subject(cls.subjectId);
        if (s != null) sub = s.name;
        ClassesModels.Topic tp = store.topic(cls.topicId);
        if (tp != null) sub += (sub.isEmpty() ? "" : " • ") + tp.name;
        TextView subTv = ClsUi.txt(this, sub, 13.5f, th.sub, false);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.setMargins(0, ClsUi.dp(this, 3), 0, ClsUi.dp(this, 14));
        subTv.setLayoutParams(subLp);
        body.addView(subTv);

        // three action cards: speed / notes / progress
        LinearLayout cardsRow = ClsUi.hRow(this);
        LinearLayout speedCard = actionCard("gauge-high", trimSpeed(speed) + "×", v -> showSpeedSheet());
        speedLabel = (TextView) speedCard.getChildAt(1);
        LinearLayout progCard = actionCard("chart-column", "অগ্রগতি", v -> openRoute("classProgress:" + cls.id));
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        c1.setMargins(0, 0, ClsUi.dp(this, 5), 0);
        speedCard.setLayoutParams(c1);
        LinearLayout.LayoutParams c3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        c3.setMargins(ClsUi.dp(this, 5), 0, 0, 0);
        // (progress card keeps right slot)
        progCard.setLayoutParams(c3);
        cardsRow.addView(speedCard);
        cardsRow.addView(progCard);
        root.addView(scroll);
        body.addView(cardsRow);
        body.addView(ClsUi.spacer(this, 1, 6));

        markBtn = ClsUi.primaryBtn(this, cls.completed ? "✓  সম্পন্ন হয়েছে" : "✓  সম্পন্ন হিসাবে চিহ্নিত করুন");
        LinearLayout.LayoutParams mbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ClsUi.dp(this, 56));
        mbp.setMargins(0, ClsUi.dp(this, 6), 0, ClsUi.dp(this, 10));
        markBtn.setLayoutParams(mbp);
        body.addView(markBtn);
        markBtn.setOnClickListener(v -> {
            cls.completed = !cls.completed;
            cls.completedAt = cls.completed ? System.currentTimeMillis() : 0;
            markBtn.setText(cls.completed ? "✓  সম্পন্ন হয়েছে" : "✓  সম্পন্ন হিসাবে চিহ্নিত করুন");
            store.save();
            ClsUi.toast(this, cls.completed ? "সম্পন্ন চিহ্নিত হয়েছে" : "সম্পন্ন বাতিল হয়েছে");
        });

        // prev / next class buttons
        LinearLayout navRow = ClsUi.hRow(this);
        prevBtnB = navClassBtn(R.drawable.ic_prev, "আগের ক্লাস", v -> neighbour(-1));
        nextBtnB = navClassBtn(R.drawable.ic_next, "পরের ক্লাস", v -> neighbour(1));
        LinearLayout.LayoutParams n1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        n1.setMargins(0, 0, ClsUi.dp(this, 6), 0);
        prevBtnB.setLayoutParams(n1);
        LinearLayout.LayoutParams n2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        n2.setMargins(ClsUi.dp(this, 6), 0, 0, 0);
        nextBtnB.setLayoutParams(n2);
        navRow.addView(prevBtnB);
        navRow.addView(nextBtnB);
        body.addView(navRow);
        body.addView(ClsUi.spacer(this, 1, 8));

        TextView upNextLabel = ClsUi.txt(this, "এরপর", 17, th.text, true);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.setMargins(0, ClsUi.dp(this, 10), 0, ClsUi.dp(this, 8));
        upNextLabel.setLayoutParams(ulp);
        body.addView(upNextLabel);
        List<ClassesModels.Cls> nexts = store.nextInTopic(cls, 5);
        if (nexts.isEmpty()) {
            body.addView(ClsUi.txt(this, "এই টপিকে আর কোনো ক্লাস এখনো নেই।", 13, th.sub, false));
        } else {
            for (final ClassesModels.Cls n : nexts) body.addView(classRow(n));
        }

        setContentView(root);
        applyBar();

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (fromUser && duration > 0) {
                    long sec = (long) (duration * p / 1000f);
                    curTime.setText(ClassesStore.fmtClock(sec));
                }
            }
            public void onStartTrackingTouch(SeekBar sb) { scrubbing = true; showOverlay(); cancelHide(); }
            public void onStopTrackingTouch(SeekBar sb) {
                scrubbing = false;
                if (duration > 0) callJs("seekToSec(" + (duration * sb.getProgress() / 1000f) + ")");
                scheduleHide();
            }
        });

        setupWeb();
        startSaver();
        updateTransportState();
        showOverlay();
        scheduleHide();
        registerPipReceiver();
    }

    // ---------- overlay ----------
    private FrameLayout buildUnlockBtn() {
        FrameLayout b = new FrameLayout(this);
        b.setBackground(ClsUi.roundBg(0x99000000, 22, this));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ClsUi.dp(this, 44), ClsUi.dp(this, 44), Gravity.TOP | Gravity.END);
        lp.setMargins(ClsUi.dp(this, 10), ClsUi.dp(this, 10), ClsUi.dp(this, 10), 0);
        b.setLayoutParams(lp);
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.ic_unlock);
        iv.setColorFilter(Color.WHITE);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(ClsUi.dp(this, 22), ClsUi.dp(this, 22));
        ilp.gravity = Gravity.CENTER;
        iv.setLayoutParams(ilp);
        b.addView(iv);
        b.setClickable(true);
        b.setVisibility(View.GONE);
        b.setOnClickListener(v -> toggleLock());
        return b;
    }

    private FrameLayout buildOverlay() {
        FrameLayout ov = new FrameLayout(this);
        ov.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ov.setClickable(false);
        // (YouTube chrome masks live in videoWrap: topMask/botMask, see updateChromeMasks)


        // top row: back | lock (fullscreen) + brightness
        LinearLayout topRow = ClsUi.hRow(this);
        topRow.setPadding(ClsUi.dp(this, 8), ClsUi.dp(this, 10), ClsUi.dp(this, 8), ClsUi.dp(this, 6));
        TextView backBtn = ClsUi.txt(this, "‹", 30, Color.WHITE, true);
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setPadding(ClsUi.dp(this, 10), ClsUi.dp(this, 4), ClsUi.dp(this, 12), ClsUi.dp(this, 6));
        backBtn.setClickable(true);
        backBtn.setOnClickListener(v -> { saveNow(); finishWithResult(null); });
        topRow.addView(backBtn);
        // landscape-only title block (next to back arrow, like the reference)
        LinearLayout fsTitle = new LinearLayout(this);
        fsTitle.setOrientation(LinearLayout.VERTICAL);
        fsTitle.setTag("fsTitleBox");
        TextView fsT = ClsUi.txt(this, cls.title, 15, Color.WHITE, true);
        fsT.setMaxLines(1);
        fsT.setEllipsize(android.text.TextUtils.TruncateAt.END);
        fsTitle.addView(fsT);
        ClassesModels.Subject fsSub = store.subject(cls.subjectId);
        TextView fsS = ClsUi.txt(this, fsSub != null ? fsSub.name : "", 11.5f, 0xFFC7CCF5, false);
        fsTitle.addView(fsS);
        LinearLayout.LayoutParams ftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        ftLp.setMargins(ClsUi.dp(this, 4), 0, ClsUi.dp(this, 8), 0);
        fsTitle.setLayoutParams(ftLp);
        fsTitle.setVisibility(View.GONE);
        topRow.addView(fsTitle);
        fsTitleBox = fsTitle;
        topRow.addView(ClsUi.hSpacerWeight(this));

        lockBtn = new FrameLayout(this);
        lockBtn.setLayoutParams(new LinearLayout.LayoutParams(
                ClsUi.dp(this, 42), ClsUi.dp(this, 42)));
        lockIcon = new ImageView(this);
        lockIcon.setImageResource(R.drawable.ic_lock);
        lockIcon.setColorFilter(Color.WHITE);
        lockIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams lkp = new FrameLayout.LayoutParams(ClsUi.dp(this, 21), ClsUi.dp(this, 21));
        lkp.gravity = Gravity.CENTER;
        lockIcon.setLayoutParams(lkp);
        lockBtn.addView(lockIcon);
        lockBtn.setClickable(true);
        lockBtn.setVisibility(View.GONE);
        lockBtn.setOnClickListener(v -> toggleLock());
        topRow.addView(lockBtn);

        FrameLayout brightBtn = new FrameLayout(this);
        brightBtn.setLayoutParams(new LinearLayout.LayoutParams(ClsUi.dp(this, 42), ClsUi.dp(this, 42)));
        TextView sunIc = Icons.view(this, "sun", 20, Color.WHITE);
        sunIc.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        brightBtn.addView(sunIc);
        brightBtn.setClickable(true);
        brightBtn.setOnClickListener(v -> cycleBrightness());
        topRow.addView(brightBtn);
        FrameLayout settBtn = new FrameLayout(this);
        settBtn.setLayoutParams(new LinearLayout.LayoutParams(ClsUi.dp(this, 42), ClsUi.dp(this, 42)));
        TextView settIc = Icons.view(this, "gear", 19, Color.WHITE);
        settIc.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        settBtn.addView(settIc);
        settBtn.setClickable(true);
        settBtn.setOnClickListener(v -> showPlayerSettings());
        topRow.addView(settBtn);
        FrameLayout.LayoutParams topLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        topRow.setLayoutParams(topLp);
        ov.addView(topRow);

        // brightness / lock pill label
        brightLabel = ClsUi.txt(this, "", 12.5f, Color.WHITE, true);
        brightLabel.setGravity(Gravity.CENTER);
        brightLabel.setBackground(ClsUi.roundBg(0x99000000, 12, this));
        brightLabel.setPadding(ClsUi.dp(this, 14), ClsUi.dp(this, 8), ClsUi.dp(this, 14), ClsUi.dp(this, 8));
        FrameLayout.LayoutParams blLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        blLp.setMargins(0, ClsUi.dp(this, 62), 0, 0);
        brightLabel.setLayoutParams(blLp);
        brightLabel.setVisibility(View.GONE);
        ov.addView(brightLabel);

        // center transport
        FrameLayout centerWrap = new FrameLayout(this);
        centerWrap.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout centerRow = ClsUi.hRow(this);
        centerRow.setGravity(Gravity.CENTER);
        prevCenterBtn = transportIconBtn(R.drawable.ic_prev, 44, v -> neighbour(-1));
        prevCenterBtn.setVisibility(View.GONE);
        centerRow.addView(prevCenterBtn);
        centerRow.addView(seekStepBtn("rotate-left", -10));
        // play / pause
        FrameLayout playBox = new FrameLayout(this);
        playBox.setBackground(ClsUi.roundBg(0xCC343B57, 34, this));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(ClsUi.dp(this, 68), ClsUi.dp(this, 68));
        pbLp.setMargins(ClsUi.dp(this, 10), 0, ClsUi.dp(this, 10), 0);
        playBox.setLayoutParams(pbLp);
        playBox.setClickable(true);
        playIcon = new ImageView(this);
        playIcon.setImageResource(R.drawable.nav_play);
        playIcon.setColorFilter(Color.WHITE);
        FrameLayout.LayoutParams piLp = new FrameLayout.LayoutParams(ClsUi.dp(this, 28), ClsUi.dp(this, 28));
        piLp.gravity = Gravity.CENTER;
        playIcon.setLayoutParams(piLp);
        playBox.addView(playIcon);
        playBox.setOnClickListener(v -> togglePlayPause());
        centerRow.addView(playBox);
        centerRow.addView(seekStepBtn("rotate-right", 10));
        nextCenterBtn = transportIconBtn(R.drawable.ic_next, 44, v -> neighbour(1));
        nextCenterBtn.setVisibility(View.GONE);
        centerRow.addView(nextCenterBtn);
        centerRow.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        centerWrap.addView(centerRow);
        ov.addView(centerWrap);

        // bottom block: times row + seekbar (portrait order; reversed in fullscreen)
        bottomBlock = new LinearLayout(this);
        bottomBlock.setOrientation(LinearLayout.VERTICAL);
        bottomBlock.setPadding(ClsUi.dp(this, 14), ClsUi.dp(this, 6), ClsUi.dp(this, 14), ClsUi.dp(this, 10));
        LinearLayout timesRow = ClsUi.hRow(this);
        curTime = ClsUi.txt(this, ClassesStore.fmtClock((long) cls.positionSec), 12.5f, Color.WHITE, false);
        durTime = ClsUi.txt(this, ClassesStore.fmtClock(cls.durationSec), 12.5f, 0xFFC7CCF5, false);
        TextView slash = ClsUi.txt(this, " / ", 12.5f, 0xFFC7CCF5, false);
        timesRow.addView(curTime);
        timesRow.addView(slash);
        timesRow.addView(durTime);
        timesRow.addView(ClsUi.hSpacerWeight(this));
        fsSpeedBtn = ClsUi.txt(this, trimSpeed(speed) + "×", 13, Color.WHITE, true);
        fsSpeedBtn.setPadding(ClsUi.dp(this, 10), ClsUi.dp(this, 8), ClsUi.dp(this, 10), ClsUi.dp(this, 8));
        fsSpeedBtn.setClickable(true);
        fsSpeedBtn.setVisibility(View.GONE);
        fsSpeedBtn.setOnClickListener(v -> showSpeedSheet());
        timesRow.addView(fsSpeedBtn);
        TextView qualityBtn = ClsUi.txt(this, "কোয়ালিটি", 13, Color.WHITE, true);
        qualityBtn.setPadding(ClsUi.dp(this, 10), ClsUi.dp(this, 8), ClsUi.dp(this, 10), ClsUi.dp(this, 8));
        qualityBtn.setClickable(true);
        qualityBtn.setVisibility(View.GONE);
        qualityBtn.setTag("qualityBtn");
        qualityBtn.setOnClickListener(v -> showQualitySheet());
        timesRow.addView(qualityBtn);
        FrameLayout pipBtn = new FrameLayout(this);
        pipBtn.setLayoutParams(new LinearLayout.LayoutParams(ClsUi.dp(this, 40), ClsUi.dp(this, 40)));
        ImageView pipIc = new ImageView(this);
        pipIc.setImageResource(R.drawable.ic_pip);
        pipIc.setColorFilter(Color.WHITE);
        FrameLayout.LayoutParams pipLp = new FrameLayout.LayoutParams(ClsUi.dp(this, 21), ClsUi.dp(this, 21));
        pipLp.gravity = Gravity.CENTER;
        pipIc.setLayoutParams(pipLp);
        pipBtn.addView(pipIc);
        pipBtn.setClickable(true);
        pipBtn.setOnClickListener(v -> enterPip());
        timesRow.addView(pipBtn);
        FrameLayout fsBtn = new FrameLayout(this);
        fsBtn.setLayoutParams(new LinearLayout.LayoutParams(ClsUi.dp(this, 40), ClsUi.dp(this, 40)));
        ImageView fsIc = new ImageView(this);
        fsIc.setImageResource(R.drawable.ic_expand);
        fsIc.setColorFilter(Color.WHITE);
        FrameLayout.LayoutParams fsLp2 = new FrameLayout.LayoutParams(ClsUi.dp(this, 20), ClsUi.dp(this, 20));
        fsLp2.gravity = Gravity.CENTER;
        fsIc.setLayoutParams(fsLp2);
        fsBtn.addView(fsIc);
        fsBtn.setClickable(true);
        fsBtn.setOnClickListener(v -> toggleFullscreen());
        timesRow.addView(fsBtn);
        bottomBlock.addView(timesRow);

        seek = new SeekBar(this);
        seek.setMax(1000);
        seek.setProgressTintList(ColorStateList.valueOf(0xFFA78BFA));
        seek.setThumbTintList(ColorStateList.valueOf(0xFFA78BFA));
        seek.setPadding(ClsUi.dp(this, 2), ClsUi.dp(this, 6), ClsUi.dp(this, 2), ClsUi.dp(this, 6));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, ClsUi.dp(this, 2), 0, 0);
        seek.setLayoutParams(slp);
        bottomBlock.addView(seek);

        FrameLayout.LayoutParams bbLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        bottomBlock.setLayoutParams(bbLp);
        ov.addView(bottomBlock);
        // keep refs for fullscreen toggling via tags
        timesRow.setTag("timesRow");
        return ov;
    }

    private FrameLayout transportIconBtn(int resId, int sizeDp, View.OnClickListener cb) {
        FrameLayout b = new FrameLayout(this);
        b.setLayoutParams(new LinearLayout.LayoutParams(ClsUi.dp(this, sizeDp), ClsUi.dp(this, sizeDp)));
        ImageView iv = new ImageView(this);
        iv.setImageResource(resId);
        iv.setColorFilter(Color.WHITE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ClsUi.dp(this, 24), ClsUi.dp(this, 24));
        lp.gravity = Gravity.CENTER;
        iv.setLayoutParams(lp);
        b.addView(iv);
        b.setClickable(true);
        b.setOnClickListener(cb);
        return b;
    }

    private FrameLayout seekStepBtn(String iconName, int seconds) {
        FrameLayout b = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ClsUi.dp(this, 60), ClsUi.dp(this, 60));
        lp.setMargins(ClsUi.dp(this, 6), 0, ClsUi.dp(this, 6), 0);
        b.setLayoutParams(lp);
        TextView ic = Icons.view(this, iconName, 25, Color.WHITE);
        ic.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        b.addView(ic);
        TextView num = ClsUi.txt(this, "10", 8.5f, Color.WHITE, true);
        num.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        nlp.setMargins(0, ClsUi.dp(this, 20), 0, 0);
        num.setLayoutParams(nlp);
        b.addView(num);
        b.setClickable(true);
        b.setOnClickListener(v -> { callJs("seekBy(" + seconds + ")"); showOverlayTemporarily(); });
        return b;
    }

    private LinearLayout actionCard(String iconName, String label, View.OnClickListener cb) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setBackground(ClsUi.roundStroke(th.card, th.border, 18, this));
        c.setPadding(ClsUi.dp(this, 8), ClsUi.dp(this, 14), ClsUi.dp(this, 8), ClsUi.dp(this, 12));
        c.setClickable(true);
        ClsUi.pressAnim(c);
        TextView ic = Icons.view(this, iconName, 21, th.text);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        ic.setLayoutParams(ilp);
        c.addView(ic);
        TextView lb = ClsUi.txt(this, label, 13, th.text, true);
        lb.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.setMargins(0, ClsUi.dp(this, 7), 0, 0);
        lb.setLayoutParams(llp);
        c.addView(lb);
        c.setOnClickListener(cb);
        return c;
    }

    private LinearLayout navClassBtn(int iconRes, String label, View.OnClickListener cb) {
        LinearLayout b = ClsUi.hRow(this);
        b.setGravity(Gravity.CENTER);
        b.setBackground(ClsUi.roundStroke(th.card, th.border, 16, this));
        b.setPadding(ClsUi.dp(this, 12), ClsUi.dp(this, 14), ClsUi.dp(this, 12), ClsUi.dp(this, 14));
        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setColorFilter(th.text);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ClsUi.dp(this, 17), ClsUi.dp(this, 17));
        ilp.setMargins(0, 0, ClsUi.dp(this, 8), 0);
        iv.setLayoutParams(ilp);
        b.addView(iv);
        b.addView(ClsUi.txt(this, label, 14.5f, th.text, true));
        b.setClickable(true);
        ClsUi.pressAnim(b);
        b.setOnClickListener(cb);
        return b;
    }

    private void updateTransportState() {
        boolean hasPrev = neighbourIndex(-1) >= 0;
        boolean hasNext = neighbourIndex(1) >= 0;
        if (prevCenterBtn != null) prevCenterBtn.setAlpha(hasPrev ? 1f : 0.35f);
        if (nextCenterBtn != null) nextCenterBtn.setAlpha(hasNext ? 1f : 0.35f);
        if (prevBtnB != null) prevBtnB.setAlpha(hasPrev ? 1f : 0.45f);
        if (nextBtnB != null) nextBtnB.setAlpha(hasNext ? 1f : 0.45f);
    }

    private int neighbourIndex(int dir) {
        List<ClassesModels.Cls> all;
        if (cls.topicId != null && !cls.topicId.isEmpty()) all = store.classesOfTopic(cls.topicId);
        else all = store.classesOfSubject(cls.subjectId);
        int idx = -1;
        for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals(cls.id)) idx = i;
        int ni = idx + dir;
        return (idx >= 0 && ni >= 0 && ni < all.size() && ni >= 0) ? ni : -1;
    }

    // ---------- overlay show/hide ----------
    private void showOverlay() {
        if (controlsLocked) {
            if (unlockBtn != null) unlockBtn.setVisibility(View.VISIBLE);
            return;
        }
        if (overlayRoot == null) return;
        cancelHide();
        overlayRoot.setVisibility(View.VISIBLE);
        overlayRoot.setAlpha(0f);
        overlayRoot.animate().alpha(1f).setDuration(180).start();
    }

    private void showOverlayTemporarily() {
        showOverlay();
        scheduleHide();
    }

    private void scheduleHide() {
        cancelHide();
        if (!playing) return;
        hideOverlayRunnable = () -> { if (playing && !scrubbing) hideOverlayNow(); };
        handler.postDelayed(hideOverlayRunnable, 3500);
    }

    private void cancelHide() {
        if (hideOverlayRunnable != null) { handler.removeCallbacks(hideOverlayRunnable); hideOverlayRunnable = null; }
    }

    private void hideOverlayNow() {
        if (overlayRoot == null) return;
        cancelHide();
        overlayRoot.animate().alpha(0f).setDuration(160).withEndAction(() -> {
            overlayRoot.setVisibility(View.GONE);
            overlayRoot.setAlpha(1f);
        }).start();
    }

    // ---------- brightness / lock ----------
    private void cycleBrightness() {
        int[] levels = {25, 50, 75, 100, -1};
        brightIdx = (brightIdx + 1) % levels.length;
        int v = levels[brightIdx];
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = v < 0 ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : v / 100f;
        getWindow().setAttributes(lp);
        showPillLabel(v < 0 ? "উজ্জ্বলতা স্বয়ংক্রিয়" : "উজ্জ্বলতা " + SyllabusData.bn(v) + "%");
        showOverlayTemporarily();
    }

    private void toggleLock() {
        if (!controlsLocked) {
            // Lock = true fullscreen: fixed landscape, immersive bars, video
            // fills the screen and the below-video content is hidden.
            controlsLocked = true;
            orientationLocked = true;
            if (lockIcon != null) {
                lockIcon.setImageResource(R.drawable.ic_lock);
                lockIcon.setColorFilter(0xFFFBBF24);
            }
            enterFullscreen();
            hideOverlayNow();
            if (unlockBtn != null) unlockBtn.setVisibility(View.VISIBLE);
            ClsUi.toast(this, "কন্ট্রোল লক হয়েছে — আনলক বাটনে ট্যাপ করুন");
        } else {
            // Unlock = leave fullscreen back to the inline portrait layout.
            // exitFullscreen() clears the lock state + icons itself; preserve
            // the user's brightness choice across the restore.
            int savedBright = brightIdx;
            exitFullscreen();
            if (savedBright >= 0 && savedBright < 4) {
                brightIdx = savedBright;
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.screenBrightness = new int[]{25, 50, 75, 100}[savedBright] / 100f;
                getWindow().setAttributes(lp);
            }
            ClsUi.toast(this, "লক খোলা হয়েছে");
        }
    }

    private void showPillLabel(String text) {
        if (brightLabel == null) return;
        brightLabel.setText(text);
        brightLabel.setVisibility(View.VISIBLE);
        brightLabel.setAlpha(1f);
        brightLabel.animate().alpha(0f).setStartDelay(1100).setDuration(350)
                .withEndAction(() -> brightLabel.setVisibility(View.GONE)).start();
    }

    // ---------- fullscreen ----------
    private void toggleFullscreen() {
        if (!fullscreen) enterFullscreen();
        else exitFullscreen();
    }

    private View findByTag(View root, String tag) {
        if (root == null) return null;
        if (tag.equals(root.getTag())) return root;
        if (root instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) {
                View f = findByTag(((ViewGroup) root).getChildAt(i), tag);
                if (f != null) return f;
            }
        }
        return null;
    }

    private void setFsOnlyViews(boolean on) {
        View q = findByTag(overlayRoot, "qualityBtn");
        if (q != null) q.setVisibility(on ? View.VISIBLE : View.GONE);
        if (fsSpeedBtn != null) fsSpeedBtn.setVisibility(on ? View.VISIBLE : View.GONE);
        if (lockBtn != null) lockBtn.setVisibility(on ? View.VISIBLE : View.GONE);
        if (prevCenterBtn != null) prevCenterBtn.setVisibility(on ? View.VISIBLE : View.GONE);
        if (fsTitleBox != null) fsTitleBox.setVisibility(on ? View.VISIBLE : View.GONE);
        if (nextCenterBtn != null) nextCenterBtn.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void enterFullscreen() {
        fullscreen = true;
        setRequestedOrientation(orientationLocked
                ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        if (scrollView != null) scrollView.setVisibility(View.GONE);
        // seekbar first (above the times row), like the landscape mockup
        if (bottomBlock != null && seek != null && seek.getParent() == bottomBlock) {
            bottomBlock.removeView(seek);
            bottomBlock.addView(seek, 0);
        }
        setFsOnlyViews(true);
        videoWrap.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        videoWrap.requestLayout();
        showOverlayTemporarily();
    }

    private void exitFullscreen() {
        fullscreen = false;
        if (controlsLocked) {
            controlsLocked = false;
            orientationLocked = false;
            if (unlockBtn != null) unlockBtn.setVisibility(View.GONE);
            if (lockIcon != null) {
                lockIcon.setImageResource(R.drawable.ic_unlock);
                lockIcon.setColorFilter(Color.WHITE);
            }
        }
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        WindowManager.LayoutParams wlp = getWindow().getAttributes();
        wlp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(wlp);
        brightIdx = 4;
        applyBar();
        if (bottomBlock != null && seek != null && seek.getParent() == bottomBlock) {
            bottomBlock.removeView(seek);
            bottomBlock.addView(seek);
        }
        setFsOnlyViews(false);
        if (scrollView != null) scrollView.setVisibility(View.VISIBLE);
        int portraitW = Math.min(getResources().getDisplayMetrics().widthPixels,
                getResources().getDisplayMetrics().heightPixels);
        videoWrap.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (portraitW * 9f / 16f)));
        videoWrap.requestLayout();
        showOverlayTemporarily();
    }

    // ---------- Picture-in-Picture (floating mini player over any app) ----------
    private void startBackgroundService() {
        if (bgServiceRunning) return;
        try {
            Intent i = new Intent(this, BackgroundPlayService.class);
            i.putExtra("class_title", cls != null ? cls.title : "ক্লাস");
            i.putExtra("class_id", cls != null ? cls.id : "");
            i.putExtra("start_at", cls != null ? cls.positionSec : 0L);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
            else startService(i);
            bgServiceRunning = true;
        } catch (Exception ignored) {}
    }

    private void stopBackgroundService() {
        if (!bgServiceRunning) return;
        try { stopService(new Intent(this, BackgroundPlayService.class)); } catch (Exception ignored) {}
        bgServiceRunning = false;
    }

    private void applyCaptionSetting(PlayerServer srv) {
        try {
            srv.captionsOn = getSharedPreferences("study_master_prefs", MODE_PRIVATE)
                    .getBoolean("captions_enabled", false);
        } catch (Exception ignored) {
            srv.captionsOn = false;
        }
    }

    /** Recreate the iframe at the current window size (PiP/fullscreen/resized). */
    private void reloadPlayerAtCurrentPosition() {
        if (web == null || cls == null) return;
        try {
            PlayerServer srv = PlayerServer.get();
            srv.videoId = cls.videoId;
            srv.startAt = Math.max(0, (long) lastPos >= 0 ? (long) lastPos : cls.positionSec);
            applyCaptionSetting(srv);
            srv.quality = currentQuality;
            ready = false;
            resetVideoZoom();
            showStartupCover();
            web.loadUrl(srv.url());
        } catch (Exception ignored) {}
    }

    private void enterPip() {
        if (inPip || !ready) return;
        resetVideoZoom();
        try {
            wasFullscreenBeforePip = fullscreen;
            if (!fullscreen) {
                if (scrollView != null) scrollView.setVisibility(View.GONE);
                videoWrap.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                videoWrap.requestLayout();
            }
            PictureInPictureParams.Builder b = new PictureInPictureParams.Builder();
            b.setAspectRatio(new Rational(16, 9));
            try {
                android.graphics.Rect srcRect = new android.graphics.Rect();
                videoWrap.getGlobalVisibleRect(srcRect);
                if (srcRect.width() > 0) b.setSourceRectHint(srcRect);
            } catch (Exception ignored) {}
            try { java.util.ArrayList<RemoteAction> acts = new java.util.ArrayList<>(); acts.add(buildPipAction()); b.setActions(acts); } catch (Exception ignored) {}
            enterPictureInPictureMode(b.build());
        } catch (Exception e) {
            ClsUi.toast(this, "মিনি প্লেয়ার চালু করা যাচ্ছে না");
            if (!fullscreen) {
                if (scrollView != null) scrollView.setVisibility(View.VISIBLE);
                int pw = Math.min(getResources().getDisplayMetrics().widthPixels,
                        getResources().getDisplayMetrics().heightPixels);
                videoWrap.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, (int) (pw * 9f / 16f)));
                videoWrap.requestLayout();
            }
        }
    }

    private RemoteAction buildPipAction() {
        Icon icon = Icon.createWithResource(this, playing ? R.drawable.ic_pause : R.drawable.nav_play);
        Intent i = new Intent(PIP_ACTION);
        i.setPackage(getPackageName());
        PendingIntent pi = PendingIntent.getBroadcast(this, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String label = playing ? "বিরতি" : "চালান";
        return new RemoteAction(icon, label, label, pi);
    }


    private void updatePipParams() {
        if (!inPip) return;
        try {
            PictureInPictureParams.Builder b = new PictureInPictureParams.Builder();
            b.setAspectRatio(new Rational(16, 9));
            java.util.ArrayList<RemoteAction> acts = new java.util.ArrayList<>();
            acts.add(buildPipAction());
            b.setActions(acts);
            setPictureInPictureParams(b.build());
        } catch (Exception ignored) {}
    }

    @Override public void onPictureInPictureModeChanged(boolean isInPip) {
        super.onPictureInPictureModeChanged(isInPip);
        inPip = isInPip;
        if (isInPip) {
            cancelHide();
            if (unlockBtn != null) unlockBtn.setVisibility(View.GONE);
            if (overlayRoot != null) overlayRoot.setVisibility(View.GONE);
            if (scrollView != null) scrollView.setVisibility(View.GONE);
            if (playerRoot != null) playerRoot.setBackgroundColor(Color.BLACK);
            videoWrap.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (web != null) {
                web.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                web.getSettings().setUseWideViewPort(false);
                web.getSettings().setLoadWithOverviewMode(false);
                web.requestLayout();
            }
            videoWrap.requestLayout();
            // Resize the live iframe after PiP bounds settle — no destructive reload
            handler.postDelayed(() -> callJs("resizePlayer()"), 100);
            handler.postDelayed(() -> callJs("resizePlayer()"), 350);
            handler.postDelayed(() -> callJs("resizePlayer()"), 700);
            updatePipParams();
        } else {
            if (playerRoot != null) playerRoot.setBackgroundColor(th.bg);
            if (controlsLocked && unlockBtn != null) unlockBtn.setVisibility(View.VISIBLE);
            if (wasFullscreenBeforePip) {
                fullscreen = true;
                videoWrap.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
                videoWrap.requestLayout();
                showOverlayTemporarily();
            } else {
                fullscreen = false;
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                setFsOnlyViews(false);
                if (scrollView != null) scrollView.setVisibility(View.VISIBLE);
                int pw = Math.min(getResources().getDisplayMetrics().widthPixels,
                        getResources().getDisplayMetrics().heightPixels);
                videoWrap.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, (int) (pw * 9f / 16f)));
                videoWrap.requestLayout();
                showOverlayTemporarily();
            }
            handler.postDelayed(() -> callJs("resizePlayer()"), 120);
            handler.postDelayed(() -> callJs("resizePlayer()"), 400);
        }
    }

    private void registerPipReceiver() {
        pipReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (!ready) return;
                togglePlayPause();
            }
        };
        IntentFilter filter = new IntentFilter(PIP_ACTION);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(pipReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(pipReceiver, filter);
        }
    }

    private void applyBar() {
        Window w = getWindow();
        w.setStatusBarColor(th.bg);
        w.setNavigationBarColor(th.dark ? 0xFF141736 : Color.WHITE);
        if (!th.dark) w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        else w.getDecorView().setSystemUiVisibility(0);
        w.getDecorView().setSystemUiVisibility(th.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (videoWrap == null) return;
        boolean pipNow = inPip;
        try { pipNow = pipNow || isInPictureInPictureMode(); } catch (Exception ignored) {}
        if (pipNow) {
            if (scrollView != null) scrollView.setVisibility(View.GONE);
            if (overlayRoot != null) overlayRoot.setVisibility(View.GONE);
            if (unlockBtn != null) unlockBtn.setVisibility(View.GONE);
            videoWrap.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            videoWrap.requestLayout();
            if (web != null) {
                web.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                web.requestLayout();
            }
            handler.postDelayed(() -> callJs("resizePlayer()"), 80);
            return;
        }
        if (!fullscreen) {
            int portraitW = Math.min(getResources().getDisplayMetrics().widthPixels,
                    getResources().getDisplayMetrics().heightPixels);
            videoWrap.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) (portraitW * 9f / 16f)));
            videoWrap.requestLayout();
        }
    }

    // ---------- sheets ----------
    private String trimSpeed(double s) {
        if (s == Math.floor(s)) return String.valueOf((int) s);
        return String.valueOf(s);
    }

    private String currentQuality = "auto";


    private void applyHoldSpeed(double sp) {
        sp = clampRate(sp);
        holdSpeed = sp;
        getSharedPreferences("classes_prefs", MODE_PRIVATE).edit().putFloat("hold_speed", (float) sp).apply();
        if (holdBadge != null) holdBadge.setText(trimSpeed(sp) + "×");
        if (holdActive) callJs("setSpeed(" + sp + ")");
        ClsUi.toast(this, "হোল্ড স্পিড: " + trimSpeed(sp) + "×");
    }

    private void setHoldActive(boolean on) {
        if (on == holdActive) return;
        holdActive = on;
        try { callJs("setSpeed(" + (on ? holdSpeed : speed) + ")"); } catch (Exception ignored) {}
        if (holdBadge != null) {
            if (on) {
                holdBadge.setText(trimSpeed(holdSpeed) + "×");
                holdBadge.setVisibility(View.VISIBLE);
            } else {
                holdBadge.setVisibility(View.GONE);
            }
        }
    }

    private void cancelHoldArm() {
        handler.removeCallbacks(holdTimer);
        holdArmed = false;
    }

    private boolean isPointOnControl(View parent, float rawX, float rawY) {
        if (parent == null || !parent.isShown()) return false;
        if (parent.isClickable()) {
            Rect cr = new Rect();
            if (parent.getGlobalVisibleRect(cr) && cr.contains((int) rawX, (int) rawY)) return true;
        }
        if (parent instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) parent;
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (isPointOnControl(vg.getChildAt(i), rawX, rawY)) return true;
            }
        }
        return false;
    }

    private boolean isHoldTarget(float rawX, float rawY) {
        if (videoWrap == null || !videoWrap.isShown()) return false;
        if (controlsLocked) return false;
        if (errorOverlay != null && errorOverlay.getVisibility() == View.VISIBLE) return false;
        Rect r = new Rect();
        if (!videoWrap.getGlobalVisibleRect(r) || !r.contains((int) rawX, (int) rawY)) return false;
        if (seek != null && seek.getVisibility() == View.VISIBLE) {
            Rect sr = new Rect();
            if (seek.getGlobalVisibleRect(sr) && sr.contains((int) rawX, (int) rawY)) return false;
        }
        // Don't arm hold when the press starts on an overlay button (play, gear, fullscreen, ...).
        if (overlayRoot != null && isPointOnControl(overlayRoot, rawX, rawY)) return false;
        return true;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        try {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                holdCancelled = false;
                cancelHoldArm();
                if (isHoldTarget(ev.getRawX(), ev.getRawY())) {
                    holdDownX = ev.getRawX();
                    holdDownY = ev.getRawY();
                    holdArmed = true;
                    handler.postDelayed(holdTimer, 350);
                }
            } else if (act == MotionEvent.ACTION_POINTER_DOWN) {
                holdCancelled = true;
                cancelHoldArm();
                if (holdActive) setHoldActive(false);
                if (ev.getPointerCount() >= 2) beginPinch(ev);
            } else if (act == MotionEvent.ACTION_MOVE) {
                if (pinchActive && ev.getPointerCount() >= 2) updatePinch(ev);
                // Single-finger MOVE intentionally ignored for hold: once holding,
                // moving the finger anywhere keeps the hold speed active.
            } else if (act == MotionEvent.ACTION_POINTER_UP) {
                pinchActive = false;
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                holdCancelled = true;
                cancelHoldArm();
                if (holdActive) setHoldActive(false);
                pinchActive = false;
            }
        } catch (Exception ignored) {}
        return super.dispatchTouchEvent(ev);
    }

    // YouTube only honors rates from getAvailablePlaybackRates(); clamp everything to that list.
    private double clampRate(double r) {
        double best = -1;
        for (double s : supportedRates) if (s <= r + 0.001 && s > best) best = s;
        if (best < 0) {
            best = supportedRates[0];
            for (double s : supportedRates) if (s < best) best = s;
        }
        return best;
    }

    private double effectiveRate() { return clampRate(holdActive ? holdSpeed : speed); }

    private double[] speedOptions() { return supportedRates.clone(); }

    private void onSupportedRates(double[] rates) {
        if (rates == null || rates.length == 0) return;
        java.util.Arrays.sort(rates);
        supportedRates = rates;
        double cs = clampRate(speed), ch = clampRate(holdSpeed);
        if (Math.abs(cs - speed) > 0.001 || Math.abs(ch - holdSpeed) > 0.001) {
            speed = cs; holdSpeed = ch;
            getSharedPreferences("classes_prefs", MODE_PRIVATE).edit()
                    .putFloat("play_speed", (float) cs).putFloat("hold_speed", (float) ch).apply();
            if (speedLabel != null) speedLabel.setText(trimSpeed(cs) + "×");
            if (fsSpeedBtn != null) fsSpeedBtn.setText(trimSpeed(cs) + "×");
            callJs("setSpeed(" + effectiveRate() + ")");
        }
        if (holdBadge != null) holdBadge.setText(trimSpeed(holdSpeed) + "×");
    }

    private int qualityRank(String q) {
        switch (q) {
            case "small": return 0;
            case "medium": return 1;
            case "large": return 2;
            case "hd720": return 3;
            case "hd1080": return 4;
            case "hd1440": return 5;
            case "hd2160": return 6;
            case "highres": return 7;
            default: return -1;
        }
    }

    private String[][] qualityOptions() {
        java.util.List<String> levels = new java.util.ArrayList<>();
        for (String q : availableQualities) {
            if (!"auto".equals(q) && !levels.contains(q)) levels.add(q);
        }
        levels.sort((a, b) -> Integer.compare(qualityRank(b), qualityRank(a)));
        java.util.List<String[]> opts = new java.util.ArrayList<>();
        opts.add(new String[]{"auto", "সর্বোচ্চ (অটো)"});
        for (String q : levels) opts.add(new String[]{q, qualityLabel(q)});
        return opts.toArray(new String[0][]);
    }

    private String effectiveQualitySel() {
        if (currentQuality == null || currentQuality.equals("auto") || currentQuality.equals("highres")) return "auto";
        if (availableQualities.contains(currentQuality)) return currentQuality;
        String best = "auto"; int br = -1;
        for (String q : availableQualities) {
            int r = qualityRank(q);
            if (r > br) { br = r; best = q; }
        }
        return best;
    }


    private View buildChromeMask(boolean top) {
        View v = new View(this);
        android.graphics.drawable.GradientDrawable g;
        if (top) {
            g = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF000000, 0xFF000000, 0x00000000});
            v.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ClsUi.dp(this, 72), Gravity.TOP));
        } else {
            g = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0xFF000000, 0xFF000000});
            v.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ClsUi.dp(this, 88), Gravity.BOTTOM));
        }
        v.setBackground(g);
        v.setVisibility(View.GONE);
        return v;
    }

    private void showChromeMasks(long delayMs) {
        try {
            if (topMask != null) topMask.setVisibility(View.VISIBLE);
            if (botMask != null) botMask.setVisibility(View.VISIBLE);
            handler.removeCallbacks(hideMasksRunnable);
            handler.postDelayed(hideMasksRunnable, delayMs);
        } catch (Exception ignored) {}
    }

    private void hideChromeMasksNow() {
        try {
            handler.removeCallbacks(hideMasksRunnable);
            if (topMask != null) topMask.setVisibility(View.GONE);
            if (botMask != null) botMask.setVisibility(View.GONE);
        } catch (Exception ignored) {}
    }

    private void togglePlayPause() {
        if (!ready || web == null) return;
        if (playing) {
            callJs("pauseVideo()");
        } else {
            try { web.resumeTimers(); } catch (Exception ignored) {}
            try { web.onResume(); } catch (Exception ignored) {}
            callJs("playVideo()");
        }
        showOverlayTemporarily();
    }

    private FrameLayout buildStartupCover() {
        FrameLayout c = new FrameLayout(this);
        c.setBackgroundColor(Color.BLACK);
        c.setLayoutParams(new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ImageView thumb = new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setLayoutParams(new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        try { ClassesWidgets.loadThumb(thumb, cls.videoId); } catch (Exception ignored) {}
        c.addView(thumb);
        View dim = new View(this);
        dim.setBackgroundColor(0x4D000000);
        dim.setLayoutParams(new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        c.addView(dim);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        android.widget.ProgressBar pb = new android.widget.ProgressBar(this);
        try {
            pb.getIndeterminateDrawable().setColorFilter(Color.WHITE, android.graphics.PorterDuff.Mode.SRC_IN);
        } catch (Exception ignored) {}
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
            ClsUi.dp(this, 40), ClsUi.dp(this, 40));
        pbLp.gravity = Gravity.CENTER_HORIZONTAL;
        pb.setLayoutParams(pbLp);
        col.addView(pb);
        col.addView(ClsUi.spacer(this, 1, 10));
        TextView lt = ClsUi.txt(this, "লোড হচ্ছে...", 14, Color.WHITE, true);
        lt.setGravity(Gravity.CENTER);
        col.addView(lt);
        col.setLayoutParams(new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        c.addView(col);
        return c;
    }

    private FrameLayout buildBufferShield() {
        FrameLayout s = new FrameLayout(this);
        s.setBackgroundColor(0x66000000);
        s.setLayoutParams(new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        android.widget.ProgressBar pb = new android.widget.ProgressBar(this);
        try {
            pb.getIndeterminateDrawable().setColorFilter(Color.WHITE, android.graphics.PorterDuff.Mode.SRC_IN);
        } catch (Exception ignored) {}
        FrameLayout.LayoutParams pbLp = new FrameLayout.LayoutParams(
            ClsUi.dp(this, 44), ClsUi.dp(this, 44), Gravity.CENTER);
        pb.setLayoutParams(pbLp);
        s.addView(pb);
        s.setVisibility(View.GONE);
        return s;
    }

    private void showStartupCover() {
        try {
            if (startupCover != null) {
                startupCover.animate().cancel();
                startupCover.setAlpha(1f);
                startupCover.setVisibility(View.VISIBLE);
            }
        } catch (Exception ignored) {}
    }

    private void hideStartupCover() {
        try {
            if (startupCover != null && startupCover.getVisibility() == View.VISIBLE) {
                startupCover.animate().alpha(0f).setDuration(250)
                    .withEndAction(() -> {
                        startupCover.setVisibility(View.GONE);
                        startupCover.setAlpha(1f);
                    }).start();
            }
        } catch (Exception ignored) {}
    }

    private void showBufferShield() {
        try { if (bufferShield != null) bufferShield.setVisibility(View.VISIBLE); } catch (Exception ignored) {}
    }

    private void hideBufferShield() {
        try { if (bufferShield != null) bufferShield.setVisibility(View.GONE); } catch (Exception ignored) {}
    }

    private void resetVideoZoom() {
        pinchActive = false;
        try {
            if (web != null) {
                web.setScaleX(1f);
                web.setScaleY(1f);
                web.setTranslationX(0f);
                web.setTranslationY(0f);
            }
        } catch (Exception ignored) {}
    }

    private void beginPinch(MotionEvent ev) {
        try {
            float dx = ev.getX(0) - ev.getX(1), dy = ev.getY(0) - ev.getY(1);
            float d = (float) Math.hypot(dx, dy);
            if (d < 1f || web == null) return;
            pinchStartDist = d;
            pinchStartScale = web.getScaleX();
            pinchStartMidX = (ev.getX(0) + ev.getX(1)) / 2f;
            pinchStartMidY = (ev.getY(0) + ev.getY(1)) / 2f;
            pinchBaseTX = web.getTranslationX();
            pinchBaseTY = web.getTranslationY();
            web.setPivotX(web.getWidth() / 2f);
            web.setPivotY(web.getHeight() / 2f);
            pinchActive = true;
        } catch (Exception ignored) {}
    }

    private void updatePinch(MotionEvent ev) {
        try {
            if (web == null || pinchStartDist < 1f) return;
            float dx = ev.getX(0) - ev.getX(1), dy = ev.getY(0) - ev.getY(1);
            float d = (float) Math.hypot(dx, dy);
            float scale = pinchStartScale * (d / pinchStartDist);
            if (scale < 1f) scale = 1f;
            if (scale > 3f) scale = 3f;
            float midX = (ev.getX(0) + ev.getX(1)) / 2f;
            float midY = (ev.getY(0) + ev.getY(1)) / 2f;
            float maxX = Math.max(0f, web.getWidth() * (scale - 1f) / 2f);
            float maxY = Math.max(0f, web.getHeight() * (scale - 1f) / 2f);
            float tx = pinchBaseTX + (midX - pinchStartMidX);
            float ty = pinchBaseTY + (midY - pinchStartMidY);
            if (tx > maxX) tx = maxX; if (tx < -maxX) tx = -maxX;
            if (ty > maxY) ty = maxY; if (ty < -maxY) ty = -maxY;
            web.setScaleX(scale);
            web.setScaleY(scale);
            web.setTranslationX(tx);
            web.setTranslationY(ty);
        } catch (Exception ignored) {}
    }

    private void applySpeed(double sp) {
        sp = clampRate(sp);
        speed = sp;
        getSharedPreferences("classes_prefs", MODE_PRIVATE).edit().putFloat("play_speed", (float) sp).apply();
        if (speedLabel != null) speedLabel.setText(trimSpeed(sp) + "×");
        if (fsSpeedBtn != null) fsSpeedBtn.setText(trimSpeed(sp) + "×");
        // While holding, don't jump to normal speed yet — releasing restores to this selected speed.
        if (!holdActive) callJs("setSpeed(" + sp + ")");
    }

    private void applyQuality(String q, String label) {
        currentQuality = q;
        getSharedPreferences("classes_prefs", MODE_PRIVATE).edit().putString("play_quality", q).apply();
        try { PlayerServer.get().quality = q; } catch (Exception ignored) {}
        callJs("setQuality(\"" + q + "\")");
        ClsUi.toast(this, "কোয়ালিটি: " + label);
    }

    private boolean isCaptionsEnabled() {
        return getSharedPreferences("study_master_prefs", MODE_PRIVATE).getBoolean("captions_enabled", false);
    }

    private void toggleCaptions() {
        boolean next = !isCaptionsEnabled();
        getSharedPreferences("study_master_prefs", MODE_PRIVATE).edit().putBoolean("captions_enabled", next).apply();
        try { PlayerServer.get().captionsOn = next; } catch (Exception ignored) {}
        callJs("setCaptions(" + next + ")");
        ClsUi.toast(this, next ? "ক্যাপশন চালু হয়েছে" : "ক্যাপশন বন্ধ হয়েছে");
    }

    private TextView settingsOptionRow(String label, boolean checked, View.OnClickListener cb) {
        TextView row = ClsUi.txt(this, label + (checked ? "   ✓" : ""), 15.5f, th.text, checked);
        row.setPadding(ClsUi.dp(this, 6), ClsUi.dp(this, 13), ClsUi.dp(this, 6), ClsUi.dp(this, 13));
        row.setClickable(true);
        ClsUi.pressAnim(row);
        if (cb != null) row.setOnClickListener(cb);
        return row;
    }

    private TextView settingsSectionLabel(String text) {
        TextView t = ClsUi.txt(this, text, 12f, th.sub, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(ClsUi.dp(this, 4), ClsUi.dp(this, 14), 0, ClsUi.dp(this, 7));
        t.setLayoutParams(lp);
        return t;
    }

    private LinearLayout settingsGroupCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int fill = th.dark ? th.cardAlt : Color.parseColor("#F5F7FC");
        card.setBackground(ClsUi.roundStroke(fill, th.border, 16, this));
        card.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private View settingsDivider() {
        View d = new View(this);
        d.setBackgroundColor(th.border);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, ClsUi.dp(this, 0.7f)));
        lp.setMargins(ClsUi.dp(this, 56), 0, ClsUi.dp(this, 14), 0);
        d.setLayoutParams(lp);
        return d;
    }

    private FrameLayout settingsIconTile(String faIcon, int tint) {
        FrameLayout tile = new FrameLayout(this);
        int soft = (tint & 0x00FFFFFF) | (th.dark ? 0x2E000000 : 0x1F000000);
        tile.setBackground(ClsUi.roundBg(soft, 11, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ClsUi.dp(this, 36), ClsUi.dp(this, 36));
        lp.setMargins(0, 0, ClsUi.dp(this, 12), 0);
        tile.setLayoutParams(lp);
        TextView ic = Icons.view(this, faIcon, 16, tint);
        ic.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        tile.addView(ic);
        return tile;
    }

    private FrameLayout settingsTogglePill(boolean on) {
        FrameLayout f = new FrameLayout(this);
        f.setLayoutParams(new LinearLayout.LayoutParams(ClsUi.dp(this, 46), ClsUi.dp(this, 26)));
        View thumb = new View(this);
        thumb.setTag("st_thumb");
        thumb.setBackground(ClsUi.roundBg(Color.WHITE, 12, this));
        int ts = ClsUi.dp(this, 20);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(ts, ts, Gravity.CENTER_VERTICAL | Gravity.START);
        tlp.leftMargin = ClsUi.dp(this, 3);
        thumb.setLayoutParams(tlp);
        f.addView(thumb);
        updateSettingsTogglePill(f, on);
        return f;
    }

    private void updateSettingsTogglePill(FrameLayout f, boolean on) {
        int activeColor = th.dark ? 0xFF8B5CF6 : ClsTheme.BLUE;
        f.setBackground(ClsUi.roundBg(on ? activeColor : (th.dark ? 0xFF334155 : 0xFFCBD5E1), 14, this));
        View thumb = f.findViewWithTag("st_thumb");
        if (thumb != null) {
            thumb.animate().translationX(on ? ClsUi.dp(this, 20) : 0f).setDuration(160).start();
        }
    }

    private LinearLayout settingsSheetHeader(String title, boolean showBack, View.OnClickListener onBack, final android.app.Dialog d) {
        LinearLayout head = ClsUi.hRow(this);
        head.setPadding(0, 0, 0, ClsUi.dp(this, 10));
        if (showBack) {
            FrameLayout bk = new FrameLayout(this);
            bk.setBackground(ClsUi.roundBg(th.dark ? 0xFF282E52 : 0xFFEFF2F9, 18, this));
            LinearLayout.LayoutParams bklp = new LinearLayout.LayoutParams(ClsUi.dp(this, 34), ClsUi.dp(this, 34));
            bklp.setMargins(0, 0, ClsUi.dp(this, 10), 0);
            bk.setLayoutParams(bklp);
            TextView bic = Icons.view(this, "arrow-left", 14, th.text);
            bic.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            bk.addView(bic);
            bk.setClickable(true);
            ClsUi.pressAnim(bk);
            bk.setOnClickListener(onBack);
            head.addView(bk);
        }
        TextView t = ClsUi.txt(this, title, 18.5f, th.text, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        head.addView(t);
        FrameLayout closeBtn = new FrameLayout(this);
        closeBtn.setBackground(ClsUi.roundBg(th.dark ? 0xFF282E52 : 0xFFEFF2F9, 17, this));
        closeBtn.setLayoutParams(new LinearLayout.LayoutParams(ClsUi.dp(this, 32), ClsUi.dp(this, 32)));
        TextView xic = Icons.view(this, "xmark", 14, th.sub);
        xic.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        closeBtn.addView(xic);
        closeBtn.setClickable(true);
        ClsUi.pressAnim(closeBtn);
        closeBtn.setOnClickListener(v -> d.dismiss());
        head.addView(closeBtn);
        return head;
    }

    private LinearLayout quickActionTile(int iconRes, String label, boolean active, View.OnClickListener cb) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        int bg = active
                ? (th.dark ? 0xFF3A3163 : 0xFFEDE9FE)
                : (th.dark ? th.cardAlt : Color.parseColor("#F5F7FC"));
        int stroke = active ? 0xFFA78BFA : th.border;
        int fg = active ? (th.dark ? 0xFFDDD6FE : 0xFF5B21B6) : th.text;
        tile.setBackground(ClsUi.roundStroke(bg, stroke, 15, this));
        tile.setPadding(ClsUi.dp(this, 8), ClsUi.dp(this, 13), ClsUi.dp(this, 8), ClsUi.dp(this, 12));
        tile.setClickable(true);
        ClsUi.pressAnim(tile);
        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setColorFilter(fg);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ClsUi.dp(this, 21), ClsUi.dp(this, 21));
        ilp.setMargins(0, 0, 0, ClsUi.dp(this, 6));
        iv.setLayoutParams(ilp);
        tile.addView(iv);
        TextView tv = ClsUi.txt(this, label, 12.5f, fg, true);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tile.addView(tv);
        if (cb != null) tile.setOnClickListener(cb);
        return tile;
    }

    private String qualityLabel(String q) {
        switch (q) {
            case "auto": return "সর্বোচ্চ (অটো)";
            case "highres": return "সর্বোচ্চ (সোর্স)";
            case "hd2160": return "2160p (4K)";
            case "hd1440": return "1440p";
            case "hd1080": return "1080p";
            case "hd720": return "720p";
            case "large": return "480p";
            case "medium": return "360p";
            case "small": return "240p";
            case "tiny": return "144p";
            default: return "অটো";
        }
    }

    private LinearLayout settingsMenuRow(String faIcon, int tint, String label, String value, View.OnClickListener cb) {
        LinearLayout row = ClsUi.hRow(this);
        row.setPadding(ClsUi.dp(this, 12), ClsUi.dp(this, 12), ClsUi.dp(this, 12), ClsUi.dp(this, 12));
        row.setClickable(true);
        ClsUi.pressAnim(row);
        row.addView(settingsIconTile(faIcon, tint));
        TextView l = ClsUi.txt(this, label, 15f, th.text, true);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(l);
        if (value != null && !value.isEmpty()) {
            TextView badge = ClsUi.txt(this, value, 12.5f, th.dark ? 0xFFC4B5FD : ClsTheme.BLUE, true);
            badge.setBackground(ClsUi.roundBg(th.dark ? 0xFF2D2754 : 0xFFEDE9FE, 10, this));
            badge.setPadding(ClsUi.dp(this, 10), ClsUi.dp(this, 4), ClsUi.dp(this, 10), ClsUi.dp(this, 4));
            row.addView(badge);
        }
        TextView ch = Icons.view(this, "chevron-right", 12, th.sub);
        ch.setPadding(ClsUi.dp(this, 8), 0, ClsUi.dp(this, 2), 0);
        row.addView(ch);
        if (cb != null) row.setOnClickListener(cb);
        return row;
    }

    private void showPlayerSettings() {
        final ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, ClsUi.dp(this, 4));
        sv.addView(body);
        final android.app.Dialog d = ClsUi.bottomSheet(this, th, sv);
        final Runnable[] showMain = new Runnable[1];

        final Runnable showQualitySub = () -> {
            body.removeAllViews();
            body.addView(settingsSheetHeader("কোয়ালিটি", true, v -> showMain[0].run(), d));
            LinearLayout card = settingsGroupCard();
            final String[][] qopts = qualityOptions();
            for (int i = 0; i < qopts.length; i++) {
                final String[] o = qopts[i];
                final boolean sel = o[0].equals(effectiveQualitySel());
                LinearLayout row = ClsUi.hRow(this);
                row.setPadding(ClsUi.dp(this, 16), ClsUi.dp(this, 12), ClsUi.dp(this, 16), ClsUi.dp(this, 12));
                row.setClickable(true);
                ClsUi.pressAnim(row);
                TextView lbl = ClsUi.txt(this, o[1], 14.5f, sel ? (th.dark ? 0xFFC4B5FD : ClsTheme.BLUE) : th.text, sel);
                lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                row.addView(lbl);
                if (sel) {
                    TextView chk = Icons.view(this, "check", 14, th.dark ? 0xFFA78BFA : ClsTheme.BLUE);
                    row.addView(chk);
                }
                row.setOnClickListener(v -> {
                    applyQuality(o[0], o[1]);
                    d.dismiss();
                    showOverlayTemporarily();
                });
                card.addView(row);
                if (i < qopts.length - 1) {
                    View div = new View(this);
                    div.setBackgroundColor(th.border);
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, ClsUi.dp(this, 0.7f)));
                    dlp.setMargins(ClsUi.dp(this, 16), 0, ClsUi.dp(this, 16), 0);
                    div.setLayoutParams(dlp);
                    card.addView(div);
                }
            }
            body.addView(card);
            sv.scrollTo(0, 0);
        };

        final Runnable showSpeedSub = () -> {
            body.removeAllViews();
            body.addView(settingsSheetHeader("প্লেব্যাক গতি", true, v -> showMain[0].run(), d));
            final double[] speeds = speedOptions();
            LinearLayout grid = new LinearLayout(this);
            grid.setOrientation(LinearLayout.VERTICAL);
            LinearLayout row = null;
            for (int i = 0; i < speeds.length; i++) {
                if (i % 3 == 0) {
                    row = ClsUi.hRow(this);
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.setMargins(0, 0, 0, ClsUi.dp(this, 8));
                    row.setLayoutParams(rlp);
                    grid.addView(row);
                }
                final double sp = speeds[i];
                final boolean sel = Math.abs(sp - speed) < 0.01;
                TextView pill = ClsUi.txt(this, trimSpeed(sp) + "×", 14.5f,
                        sel ? Color.WHITE : th.text, true);
                pill.setGravity(Gravity.CENTER);
                pill.setPadding(0, ClsUi.dp(this, 13), 0, ClsUi.dp(this, 13));
                pill.setBackground(sel ? ClsUi.gradBlue(14, this)
                        : ClsUi.roundStroke(th.dark ? th.cardAlt : Color.parseColor("#F5F7FC"), th.border, 14, this));
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                plp.setMargins(i % 3 == 0 ? 0 : ClsUi.dp(this, 4), 0, i % 3 == 2 ? 0 : ClsUi.dp(this, 4), 0);
                pill.setLayoutParams(plp);
                pill.setClickable(true);
                ClsUi.pressAnim(pill);
                pill.setOnClickListener(v -> {
                    applySpeed(sp);
                    d.dismiss();
                    showOverlayTemporarily();
                });
                row.addView(pill);
            }
            body.addView(grid);
            sv.scrollTo(0, 0);
        };


        final Runnable showHoldSub = () -> {
            body.removeAllViews();
            body.addView(settingsSheetHeader("হোল্ড স্পিড", true, v -> showMain[0].run(), d));
            body.addView(ClsUi.txt(this, "ভিডিওতে ট্যাপ করে ধরে রাখলে এই স্পিডে চলবে। ছেড়ে দিলে আগের স্পিডে ফিরে যাবে।", 12.5f, th.sub, false));
            body.addView(ClsUi.spacer(this, 1, 8));
            final java.util.List<Double> holdOpts = new java.util.ArrayList<>();
            for (double s : supportedRates) if (s >= 1.49) holdOpts.add(s);
            if (holdOpts.isEmpty()) holdOpts.add(clampRate(holdSpeed));
            final double[] opts = new double[holdOpts.size()];
            for (int i = 0; i < holdOpts.size(); i++) opts[i] = holdOpts.get(i);
            for (final double sp : opts) {
                body.addView(settingsOptionRow("ট্যাপ করে ধরলে " + trimSpeed(sp) + "×", Math.abs(sp - holdSpeed) < 0.01, v -> {
                    applyHoldSpeed(sp);
                    d.dismiss();
                    showOverlayTemporarily();
                }));
            }
        };

        showMain[0] = () -> {
            body.removeAllViews();
            body.addView(settingsSheetHeader("প্লেয়ার সেটিংস", false, null, d));

            // Group 1: Playback settings card
            LinearLayout pbCard = settingsGroupCard();
            pbCard.addView(settingsMenuRow("sliders", 0xFF818CF8, "কোয়ালিটি", qualityLabel(effectiveQualitySel()), v -> showQualitySub.run()));
            pbCard.addView(settingsDivider());
            pbCard.addView(settingsMenuRow("gauge-high", 0xFF38BDF8, "প্লেব্যাক গতি", trimSpeed(speed) + "×", v -> showSpeedSub.run()));
            pbCard.addView(settingsDivider());
            pbCard.addView(settingsMenuRow("bolt", 0xFFFBBF24, "হোল্ড স্পিড", trimSpeed(holdSpeed) + "×", v -> showHoldSub.run()));
            pbCard.addView(settingsDivider());

            // Captions inline switch row
            final boolean ccInit = isCaptionsEnabled();
            LinearLayout ccRow = ClsUi.hRow(this);
            ccRow.setPadding(ClsUi.dp(this, 12), ClsUi.dp(this, 11), ClsUi.dp(this, 12), ClsUi.dp(this, 11));
            ccRow.setClickable(true);
            ClsUi.pressAnim(ccRow);
            ccRow.addView(settingsIconTile("comment", 0xFF34D399));
            LinearLayout ccTexts = new LinearLayout(this);
            ccTexts.setOrientation(LinearLayout.VERTICAL);
            ccTexts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            ccTexts.addView(ClsUi.txt(this, "ক্যাপশন", 15f, th.text, true));
            final TextView ccSub = ClsUi.txt(this, ccInit ? "চালু আছে" : "বন্ধ আছে", 11.5f, th.sub, false);
            ccTexts.addView(ccSub);
            ccRow.addView(ccTexts);
            final FrameLayout ccPill = settingsTogglePill(ccInit);
            ccRow.addView(ccPill);
            ccRow.setOnClickListener(v -> {
                toggleCaptions();
                boolean now = isCaptionsEnabled();
                ccSub.setText(now ? "চালু আছে" : "বন্ধ আছে");
                updateSettingsTogglePill(ccPill, now);
            });
            pbCard.addView(ccRow);
            body.addView(pbCard);

            // Group 2: Brightness card
            body.addView(settingsSectionLabel("ডিসপ্লে"));
            LinearLayout brCard = settingsGroupCard();
            brCard.setPadding(ClsUi.dp(this, 12), ClsUi.dp(this, 12), ClsUi.dp(this, 12), ClsUi.dp(this, 10));
            LinearLayout brTop = ClsUi.hRow(this);
            brTop.addView(settingsIconTile("sun", 0xFFFBBF24));
            LinearLayout brTexts = new LinearLayout(this);
            brTexts.setOrientation(LinearLayout.VERTICAL);
            brTexts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            brTexts.addView(ClsUi.txt(this, "উজ্জ্বলতা", 15f, th.text, true));
            int curBright = brightIdx >= 0 && brightIdx < 4 ? new int[]{25, 50, 75, 100}[brightIdx] : 100;
            final TextView brVal = ClsUi.txt(this,
                    brightIdx == 4 ? "স্বয়ংক্রিয়" : SyllabusData.bn(curBright) + "%", 11.5f, th.sub, false);
            brTexts.addView(brVal);
            brTop.addView(brTexts);

            final TextView autoChip = ClsUi.txt(this, "অটো", 12f,
                    brightIdx == 4 ? Color.WHITE : th.text, true);
            autoChip.setBackground(brightIdx == 4
                    ? ClsUi.gradBlue(12, this)
                    : ClsUi.roundStroke(th.card, th.border, 12, this));
            autoChip.setPadding(ClsUi.dp(this, 12), ClsUi.dp(this, 5), ClsUi.dp(this, 12), ClsUi.dp(this, 5));
            autoChip.setClickable(true);
            ClsUi.pressAnim(autoChip);
            brTop.addView(autoChip);
            brCard.addView(brTop);

            final SeekBar brightSeek = new SeekBar(this);
            brightSeek.setMax(100);
            brightSeek.setProgressTintList(ColorStateList.valueOf(0xFFA78BFA));
            brightSeek.setThumbTintList(ColorStateList.valueOf(0xFFA78BFA));
            brightSeek.setProgress(curBright);
            LinearLayout.LayoutParams bsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bsLp.setMargins(0, ClsUi.dp(this, 8), 0, 0);
            brightSeek.setLayoutParams(bsLp);
            brightSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    int v = Math.max(10, progress);
                    WindowManager.LayoutParams lp = getWindow().getAttributes();
                    lp.screenBrightness = v / 100f;
                    getWindow().setAttributes(lp);
                    brightIdx = 3;
                    brVal.setText(SyllabusData.bn(v) + "%");
                    autoChip.setTextColor(th.text);
                    autoChip.setBackground(ClsUi.roundStroke(th.card, th.border, 12, ClassesPlayerActivity.this));
                }
                public void onStartTrackingTouch(SeekBar sb) {}
                public void onStopTrackingTouch(SeekBar sb) {}
            });
            autoChip.setOnClickListener(v -> {
                brightIdx = 4;
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
                getWindow().setAttributes(lp);
                brVal.setText("স্বয়ংক্রিয়");
                autoChip.setTextColor(Color.WHITE);
                autoChip.setBackground(ClsUi.gradBlue(12, ClassesPlayerActivity.this));
                ClsUi.toast(ClassesPlayerActivity.this, "উজ্জ্বলতা স্বয়ংক্রিয়");
            });
            brCard.addView(brightSeek);
            body.addView(brCard);

            // Group 3: Quick action tiles
            body.addView(settingsSectionLabel("দ্রুত কন্ট্রোল"));
            LinearLayout qRow = ClsUi.hRow(this);
            LinearLayout lockTile = quickActionTile(
                    controlsLocked ? R.drawable.ic_unlock : R.drawable.ic_lock,
                    controlsLocked ? "আনলক" : "লক", controlsLocked, v -> {
                        d.dismiss();
                        toggleLock();
                    });
            LinearLayout pipTile = quickActionTile(R.drawable.ic_pip, "মিনি (PiP)", false, v -> {
                d.dismiss();
                enterPip();
            });
            LinearLayout fsTile = quickActionTile(R.drawable.ic_expand,
                    fullscreen ? "স্বাভাবিক" : "ফুলস্ক্রিন", fullscreen, v -> {
                        d.dismiss();
                        toggleFullscreen();
                    });
            LinearLayout.LayoutParams t1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            t1.setMargins(0, 0, ClsUi.dp(this, 4), 0);
            lockTile.setLayoutParams(t1);
            LinearLayout.LayoutParams t2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            t2.setMargins(ClsUi.dp(this, 4), 0, ClsUi.dp(this, 4), 0);
            pipTile.setLayoutParams(t2);
            LinearLayout.LayoutParams t3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            t3.setMargins(ClsUi.dp(this, 4), 0, 0, 0);
            fsTile.setLayoutParams(t3);
            qRow.addView(lockTile);
            qRow.addView(pipTile);
            qRow.addView(fsTile);
            body.addView(qRow);
            sv.scrollTo(0, 0);
        };
        showMain[0].run();
        d.show();
    }

    private void showSpeedSheet() {
        final double[] speeds = speedOptions();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(ClsUi.txt(this, "প্লেব্যাক গতি", 19, th.text, true));
        col.addView(ClsUi.spacer(this, 1, 8));
        final android.app.Dialog d = ClsUi.bottomSheet(this, th, col);
        for (final double sp : speeds) {
            String label = trimSpeed(sp) + "×" + (Math.abs(sp - speed) < 0.01 ? "  ✓" : "");
            TextView row = ClsUi.txt(this, label, 16, th.text, false);
            row.setPadding(ClsUi.dp(this, 4), ClsUi.dp(this, 14), ClsUi.dp(this, 4), ClsUi.dp(this, 14));
            row.setClickable(true);
            col.addView(row);
            row.setOnClickListener(v -> {
                applySpeed(sp);
                d.dismiss();
                showOverlayTemporarily();
            });
        }
        d.show();
    }

    private void showQualitySheet() {
        final String[][] opts = qualityOptions();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(ClsUi.txt(this, "কোয়ালিটি", 19, th.text, true));
        col.addView(ClsUi.spacer(this, 1, 8));
        final android.app.Dialog d = ClsUi.bottomSheet(this, th, col);
        for (final String[] o : opts) {
            String label = o[1] + (o[0].equals(effectiveQualitySel()) ? "  ✓" : "");
            TextView row = ClsUi.txt(this, label, 16, th.text, false);
            row.setPadding(ClsUi.dp(this, 4), ClsUi.dp(this, 14), ClsUi.dp(this, 4), ClsUi.dp(this, 14));
            row.setClickable(true);
            col.addView(row);
            row.setOnClickListener(v -> {
                applyQuality(o[0], o[1]);
                d.dismiss();
                showOverlayTemporarily();
            });
        }
        d.show();
    }

    // ---------- up-next rows ----------
    private View classRow(final ClassesModels.Cls c) {
        LinearLayout card = ClsUi.card(this, th);
        LinearLayout row = ClsUi.hRow(this);
        FrameLayout thumbBox = new FrameLayout(this);
        thumbBox.setBackground(ClsUi.gradThumb(this));
        final int trad = ClsUi.dp(this, 14);
        thumbBox.setClipToOutline(true);
        thumbBox.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), trad);
            }
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ClsUi.dp(this, 86), ClsUi.dp(this, 54));
        tlp.setMargins(0, 0, ClsUi.dp(this, 12), 0);
        thumbBox.setLayoutParams(tlp);
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        thumbBox.addView(img);
        TextView play = ClsUi.txt(this, "▶", 13, Color.WHITE, true);
        play.setGravity(Gravity.CENTER);
        play.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        thumbBox.addView(play);
        ClassesWidgets.loadThumb(img, c.videoId);
        row.addView(thumbBox);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(ClsUi.txt(this, c.title, 15, th.text, true));
        texts.addView(ClsUi.txt(this, c.durationSec > 0 ? ClassesStore.fmtClock(c.durationSec) : "ক্লাস", 12, th.sub, false));
        row.addView(texts);
        card.addView(row);
        card.setClickable(true);
        card.setOnClickListener(v -> openClass(c.id));
        return card;
    }

    private void openClass(String id) {
        saveNow();
        ClassesModels.Cls target = store.cls(id);
        Intent i = new Intent(this, ClassesPlayerActivity.class);
        i.putExtra("class_id", id);
        i.putExtra("start_at", target != null ? target.positionSec : 0L);
        startActivity(i);
        // singleTop: delivered via onNewIntent -> recreate() reloads the new class in place.
    }

    private void neighbour(int dir) {
        int ni = neighbourIndex(dir);
        if (ni < 0) {
            ClsUi.toast(this, dir > 0 ? "পরের কোনো ক্লাস নেই" : "আগের কোনো ক্লাস নেই");
            return;
        }
        List<ClassesModels.Cls> all;
        if (cls.topicId != null && !cls.topicId.isEmpty()) all = store.classesOfTopic(cls.topicId);
        else all = store.classesOfSubject(cls.subjectId);
        openClass(all.get(ni).id);
    }

    private void finishWithResult(String route) {
        if (resultSent) return;
        resultSent = true;
        saveNow();
        Intent r = new Intent();
        r.putExtra("watched_delta", Math.max(0, (session != null ? session.watchedSec : 0) - reportedDelta));
        r.putExtra("chapter_id", cls != null ? cls.syllabusChapterId : "");
        r.putExtra("completed", cls != null && cls.completed);
        if (route != null && route.startsWith("notes:")) r.putExtra("open_notes_for", route.substring(6));
        else if (route != null && route.startsWith("classProgress:")) r.putExtra("open_progress_for", route.substring(14));
        setResult(RESULT_OK, r);
        finish();
    }

    private void openRoute(String route) {
        saveNow();
        finishWithResult(route);
    }

    private void openInYouTube() {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=" + cls.videoId));
            startActivity(i);
        } catch (Exception e) {
            ClsUi.toast(this, "YouTube খোলা যাচ্ছে না");
        }
    }

    /** Keeps HTML5/YouTube media playing when the activity leaves the foreground. */
    private class BgWebView extends WebView {
        public BgWebView(Context c) { super(c); }
        @Override protected void onWindowVisibilityChanged(int visibility) {
            if ((visibility == View.GONE || visibility == View.INVISIBLE)
                    && (playing || wasPlayingBeforePause)) {
                super.onWindowVisibilityChanged(View.VISIBLE);
            } else {
                super.onWindowVisibilityChanged(visibility);
            }
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        try {
            String nid = intent.getStringExtra("class_id");
            if (nid != null && !nid.equals(classId)) {
                saveNow();
                recreate();
            }
        } catch (Exception ignored) {}
    }

    private void setupWeb() {
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setUseWideViewPort(false);
        ws.setLoadWithOverviewMode(false);
        web.setBackgroundColor(Color.BLACK);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        long startAt = getIntent().getLongExtra("start_at", cls.positionSec);
        PlayerServer srv = PlayerServer.get();
        srv.videoId = cls.videoId;
        srv.startAt = startAt;
        applyCaptionSetting(srv);
        srv.quality = currentQuality;
        web.getSettings().setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        resetVideoZoom();
        showStartupCover();
        web.loadUrl(srv.url());
    }

    private void callJs(final String fn) {
        if (web == null) return;
        runOnUiThread(() -> web.evaluateJavascript(fn, null));
    }

    private void startSaver() {
        tickSaver = () -> {
            saveNow();
            handler.postDelayed(tickSaver, 5000);
        };
        handler.postDelayed(tickSaver, 5000);
    }

    private void saveNow() {
        if (cls == null) return;
        if (lastPos >= 0) cls.positionSec = Math.max(0, (long) lastPos);
        if (duration > 0) cls.durationSec = (long) duration;
        cls.lastWatchedAt = System.currentTimeMillis();
        if (duration > 0 && lastPos / duration >= 0.92 && !cls.completed) {
            cls.completed = true;
            cls.completedAt = System.currentTimeMillis();
            runOnUiThread(() -> { if (markBtn != null) markBtn.setText("✓  সম্পন্ন হয়েছে"); });
        }
        // stream watched seconds into Study Master study log continuously,
        // so time is never lost even if the app is killed mid-class
        if (session != null && progressListener != null) {
            long d = session.watchedSec - reportedDelta;
            if (d > 0) {
                progressListener.onProgress(d);
                reportedDelta = session.watchedSec;
            }
            if (cls.completed && !reportedCompletion
                    && cls.syllabusChapterId != null && !cls.syllabusChapterId.isEmpty()) {
                progressListener.onCompleted(cls.syllabusChapterId);
                reportedCompletion = true;
            }
        }
        store.save();
    }

    @Override public void onUserLeaveHint() {
        super.onUserLeaveHint();
        // User is leaving the app (Home/recents): start background playback
        // service NOW while still foreground (reliable FGS start window).
        // No overlay/PiP — PiP only from the explicit PiP button.
        if (playing && !inPip) startBackgroundService();
    }

    private void acquireBgWakeLock() {
        try {
            if (bgWakeLock == null || !bgWakeLock.isHeld()) {
                android.os.PowerManager pm = (android.os.PowerManager) getSystemService(android.content.Context.POWER_SERVICE);
                if (pm != null) {
                    bgWakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "StudyMaster:PlayerBg");
                    bgWakeLock.setReferenceCounted(false);
                    bgWakeLock.acquire(30L * 60L * 1000L);
                }
            }
        } catch (Exception ignored) {}
    }

    private void releaseBgWakeLock() {
        try { if (bgWakeLock != null && bgWakeLock.isHeld()) bgWakeLock.release(); } catch (Exception ignored) {}
    }

    @Override protected void onPause() {
        super.onPause();
        holdCancelled = true;
        cancelHoldArm();
        if (holdActive) setHoldActive(false);
        activityResumed = false;
        try { web.resumeTimers(); } catch (Exception ignored) {}
        if (playing) acquireBgWakeLock();
        wasPlayingBeforePause = playing;
        saveNow();
        // Background playback (no overlay): keep the class playing while the
        // user is in another app; PiP only happens from the explicit PiP button.
        if (backgroundResumer == null) {
            backgroundResumer = () -> {
                if (wasPlayingBeforePause && !playing && ready && !inPip) callJs("playVideo()");
                handler.postDelayed(backgroundResumer, 2000);
            };
        }
        handler.removeCallbacks(backgroundResumer);
        handler.postDelayed(() -> {
            if (wasPlayingBeforePause && !playing && ready && !inPip) callJs("playVideo()");
        }, 400);
        handler.postDelayed(backgroundResumer, 1000);
        if (wasPlayingBeforePause && !inPip) startBackgroundService();
    }

    @Override protected void onStop() {
        super.onStop();
        if (wasPlayingBeforePause || playing) {
            try { web.resumeTimers(); } catch (Exception ignored) {}
            acquireBgWakeLock();
            if (!inPip) startBackgroundService();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        activityResumed = true;
        releaseBgWakeLock();
        stopBackgroundService();
        if (backgroundResumer != null) handler.removeCallbacks(backgroundResumer);
        if (wasPlayingBeforePause && !playing && ready && !inPip) {
            handler.postDelayed(() -> { if (!playing && ready) callJs("playVideo()"); }, 300);
        }
        wasPlayingBeforePause = false;
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (pipReceiver != null) {
            try { unregisterReceiver(pipReceiver); } catch (Exception ignored) {}
            pipReceiver = null;
        }
        saveNow();
        if (isFinishing() && !resultSent) {
            resultSent = true;
            Intent r = new Intent();
            r.putExtra("watched_delta", Math.max(0, (session != null ? session.watchedSec : 0) - reportedDelta));
            r.putExtra("chapter_id", cls != null ? cls.syllabusChapterId : "");
            r.putExtra("completed", cls != null && cls.completed);
            setResult(RESULT_OK, r);
        }
        stopBackgroundService();
        releaseBgWakeLock();
        if (web != null) { web.stopLoading(); web.destroy(); }
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (fullscreen) { exitFullscreen(); return; }
        saveNow();
        finishWithResult(null);
    }

    private View buildErrorOverlay() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setBackgroundColor(0xF20A0F24);
        col.setPadding(ClsUi.dp(this, 28), ClsUi.dp(this, 16), ClsUi.dp(this, 28), ClsUi.dp(this, 16));
        col.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView t1 = ClsUi.txt(this, "এই ভিডিও অ্যাপে চলছে না", 17, Color.WHITE, true);
        t1.setGravity(Gravity.CENTER);
        col.addView(t1);
        TextView t2 = ClsUi.txt(this, "এই ভিডিওতে embedding বন্ধ থাকতে পারে। তুমি YouTube অ্যাপে দেখতে পারো — তোমার অবস্থান এখানেই সংরক্ষিত থাকবে।", 13, 0xFFC7D2FE, false);
        t2.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, ClsUi.dp(this, 8), 0, ClsUi.dp(this, 14));
        t2.setLayoutParams(lp);
        col.addView(t2);
        TextView btn = ClsUi.txt(this, "YouTube-এ খুলুন", 15, Color.WHITE, true);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(ClsUi.gradBlue(14, this));
        btn.setPadding(ClsUi.dp(this, 22), ClsUi.dp(this, 13), ClsUi.dp(this, 22), ClsUi.dp(this, 13));
        btn.setClickable(true);
        btn.setOnClickListener(v -> openInYouTube());
        col.addView(btn);
        return col;
    }

    public class Bridge {
        @JavascriptInterface public void ready(final double startSec) {
            runOnUiThread(() -> {
                ready = true;
                lastPos = startSec;
                lastWallMs = System.currentTimeMillis();
                realWatchedAccum = 0;
                realCreditedWhole = 0;
                // Always restore the saved selected rates after (re)load — never fall back to 1x.
                speed = getSharedPreferences("classes_prefs", MODE_PRIVATE).getFloat("play_speed", (float) speed);
                holdSpeed = getSharedPreferences("classes_prefs", MODE_PRIVATE).getFloat("hold_speed", (float) holdSpeed);
                speed = clampRate(speed);
                holdSpeed = clampRate(holdSpeed);
                callJs("setSpeed(" + effectiveRate() + ")");
                callJs("setQuality(\"" + currentQuality + "\")");
                callJs("playVideo()");
                handler.postDelayed(() -> callJs("setSpeed(" + effectiveRate() + ")"), 700);
                handler.postDelayed(() -> callJs("resizePlayer()"), 300);
                handler.postDelayed(() -> { if (!playing) hideStartupCover(); }, 6000);
            });
        }
        @JavascriptInterface public void state(final int st) {
            runOnUiThread(() -> {
                playing = (st == 1);
                if (st == 1) showChromeMasks(4500);
                else if (st == 3) showChromeMasks(2500);
                else showChromeMasks(5000);
                playIcon.setImageResource(playing ? R.drawable.ic_pause : R.drawable.nav_play);
                if (st == 1) {
                    hideStartupCover();
                    hideBufferShield();
                    // Re-assert selected rate: YouTube resets it to 1x on rebuffer/reconnect/resume.
                    callJs("setSpeed(" + effectiveRate() + ")");
                    if (!inPip) startBackgroundService();
                    if (inPip) updatePipParams();
                    scheduleHide();
                } else {
                    if (st == 3) showBufferShield();
                    else hideBufferShield();
                    if (activityResumed && !wasPlayingBeforePause) stopBackgroundService();
                    if (inPip) updatePipParams();
                    showOverlay();
                }
                if (st == 0) { // ended
                    if (duration > 0) cls.positionSec = (long) duration;
                    cls.completed = true; cls.completedAt = System.currentTimeMillis();
                    if (markBtn != null) markBtn.setText("✓  সম্পন্ন হয়েছে");
                    saveNow();
                }
            });
        }
        @JavascriptInterface public void error(final int code) {
            runOnUiThread(() -> {
                hideStartupCover();
                hideBufferShield();
                if (errorOverlay != null) errorOverlay.setVisibility(View.VISIBLE);
                playing = false;
                if (playIcon != null) playIcon.setImageResource(R.drawable.nav_play);
            });
        }
        @JavascriptInterface public void time(final double cur, final double dur) {
            runOnUiThread(() -> {
                if (dur > 0) duration = dur;
                long nowWallMs = System.currentTimeMillis();
                double wallDelta = lastWallMs > 0 ? (nowWallMs - lastWallMs) / 1000.0 : 0;
                lastWallMs = nowWallMs;
                if (playing && lastPos >= 0 && cur >= lastPos) {
                    double vidDelta = cur - lastPos;
                    // Credit REAL elapsed seconds only: at 2x the video advances
                    // 2s per real second, but study time must grow by wall-clock.
                    // credit is capped by wallDelta, so seeks never over-credit.
                    if (vidDelta > 0.05 && wallDelta > 0 && wallDelta < 30 && vidDelta < 30) {
                        double credit = Math.min(wallDelta, vidDelta);
                        realWatchedAccum += credit;
                        long whole = (long) Math.floor(realWatchedAccum);
                        if (whole > realCreditedWhole) {
                            long add = whole - realCreditedWhole;
                            realCreditedWhole = whole;
                            cls.watchedSec += add;
                            if (session != null) session.watchedSec += add;
                        }
                    }
                }
                lastPos = cur;
                cls.positionSec = (long) cur;
                if (duration > 0) cls.durationSec = (long) duration;
                cls.lastWatchedAt = System.currentTimeMillis();
                if (!scrubbing && duration > 0) seek.setProgress((int) (cur * 1000 / duration));
                curTime.setText(ClassesStore.fmtClock((long) cur));
                durTime.setText(ClassesStore.fmtClock((long) duration));
            });
        }
        @JavascriptInterface public void rates(final String json) {
            runOnUiThread(() -> {
                try {
                    String t = json == null ? "" : json.replaceAll("[\\[\\]\\s]", "");
                    if (t.isEmpty()) return;
                    String[] parts = t.split(",");
                    double[] arr = new double[parts.length];
                    for (int i = 0; i < parts.length; i++) arr[i] = Double.parseDouble(parts[i]);
                    onSupportedRates(arr);
                } catch (Exception ignored) {}
            });
        }
        @JavascriptInterface public void qualities(final String json) {
            runOnUiThread(() -> {
                try {
                    String t = json == null ? "" : json.replaceAll("[\\[\\]\"\\s]", "");
                    if (t.isEmpty()) return;
                    java.util.List<String> list = new java.util.ArrayList<>();
                    for (String q : t.split(",")) {
                        if (!q.isEmpty() && !list.contains(q)) list.add(q);
                    }
                    availableQualities.clear();
                    availableQualities.addAll(list);
                } catch (Exception ignored) {}
            });
        }
    }
}
