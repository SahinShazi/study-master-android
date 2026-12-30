package com.studymaster.hsc;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.studymaster.hsc.data.AcademicProfile;
import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.CurriculumRepository;
import com.studymaster.hsc.data.FirebaseClient;
import com.studymaster.hsc.data.RemoteConfigManager;
import com.studymaster.hsc.data.RoutineManager;
import com.studymaster.hsc.data.StorageManager;
import com.studymaster.hsc.data.SyllabusData;
import com.studymaster.hsc.data.UserProfile;
import com.studymaster.hsc.ui.AppHost;
import com.studymaster.hsc.ui.ConfettiView;
import com.studymaster.hsc.ui.DashboardTab;
import com.studymaster.hsc.ui.Fonts;
import com.studymaster.hsc.ui.Icons;
import com.studymaster.hsc.ui.ModalHelper;
import com.studymaster.hsc.ui.OnboardingModal;
import com.studymaster.hsc.ui.RoutineEditorModal;
import com.studymaster.hsc.ui.WelcomeModal;
import com.studymaster.hsc.ui.ProfileTab;
import com.studymaster.hsc.ui.SyllabusTab;
import com.studymaster.hsc.ui.ThemeManager;
import com.studymaster.hsc.ui.TimerTab;
import com.studymaster.hsc.ui.UiHelper;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity implements AppHost {
    private static final int REQ_IMPORT_JSON = 1001;
    private static final int REQ_PICK_PROFILE_PHOTO = 1002;
    private static final int REQ_PICK_REG_PHOTO = 1003;
    private static final int REQ_NOTIF_PERM = 1004;
    public static final int APP_VERSION_CODE = 9;

    private StorageManager storage;
    private FirebaseClient firebase;
    private RemoteConfigManager remoteConfig;
    private RoutineManager routineManager;
    private boolean timerReceiverRegistered = false;
    private int timerTickSaveCount = 0;
    private int lastDialogUpdateCode = 0;
    private android.app.AlertDialog activeUpdateDialog = null;
    private LinearLayout maintenanceOverlay = null;
    private Runnable liveRemotePollRunnable;
    private String lastConfigSig = null;

    private final BroadcastReceiver timerReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || timerTab == null) return;
            String mode = intent.getStringExtra(TimerService.EXTRA_MODE);
            int tot = intent.getIntExtra(TimerService.EXTRA_TOTAL_SEC, 25 * 60);
            int left = intent.getIntExtra(TimerService.EXTRA_LEFT_SEC, tot);
            boolean running = intent.getBooleanExtra(TimerService.EXTRA_RUNNING, false);
            boolean finished = intent.getBooleanExtra(TimerService.EXTRA_FINISHED, false);
            int elapsed = intent.getIntExtra(TimerService.EXTRA_ELAPSED_STUDY, 0);
            timerTab.syncFromService(mode, tot, left, running, finished, elapsed);
            if (elapsed > 0) {
                timerTickSaveCount += elapsed;
                if (timerTickSaveCount >= 5) {
                    timerTickSaveCount = 0;
                    save(false);
                }
            }
        }
    };
    private ThemeManager tm;
    private AppState state;
    private UserProfile profile;
    private String optionalSubject;
    private List<SyllabusData.Subject> activeSyllabus;
    private Map<String, SyllabusData.Chapter> chapterIndex;
    private int totalChapters;
    private int totalSteps;

    private boolean cloudReady = false;
    private boolean allowEmptyWrite = false;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Runnable pendingCloudPush;
    private Runnable hideToastRunnable;
    private Runnable autoSyncRunnable;

    private FrameLayout rootFrame;
    private LinearLayout shell;
    private LinearLayout header;
    private View cloudDot;
    private TextView hdrSub;
    private FrameLayout hdrAvatarWrap;
    private TextView themeBtn;
    private FrameLayout tabHost;
    private LinearLayout navBar;
    private LinearLayout toastBanner;
    private TextView toastIcon;
    private TextView toastText;
    private ConfettiView confettiView;
    private ImageView splashView;

    private DashboardTab dashboardTab;
    private SyllabusTab syllabusTab;
    private TimerTab timerTab;
    private ProfileTab profileTab;
    private ModalHelper modals;
    private OnboardingModal onboardingModal;
    private WelcomeModal welcomeModal;
    private boolean pendingRegOnboarding = false;
    private boolean pendingPostLoginCheck = false;
    private boolean initialPromptShown = false;
    private int currentTab = 0;

    // Swipe navigation
    private float downX = 0f, downY = 0f;
    private boolean trackingSwipe = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        storage = new StorageManager(this);
        firebase = new FirebaseClient(this, storage);
        remoteConfig = new RemoteConfigManager(this);
        routineManager = new RoutineManager(this);
        CurriculumRepository.init(this);
        CurriculumRepository.reloadWithRemoteIfPresent(this);
        optionalSubject = storage.getOptionalSubject();

        // Load fastest local state
        String lastUid = storage.getLastUid();
        AppState cached = (lastUid != null ? storage.loadState(lastUid) : null);
        if (cached == null) cached = storage.loadState(null);
        state = (cached != null) ? cached : AppState.blank();
        if (state.academic == null) {
            state.academic = AcademicProfile.defaultHsc(optionalSubject);
        }
        state.theme = storage.getTheme();
        state.checkStreakExpiry();
        rebuildSyllabusIndex();

        UserProfile cachedProf = (lastUid != null ? storage.loadProfile(lastUid) : null);
        if (cachedProf == null) cachedProf = storage.loadProfile(null);
        profile = (cachedProf != null) ? cachedProf : UserProfile.guest();

        tm = new ThemeManager(state.theme);
        tm.applySystemBars(this);

        modals = new ModalHelper(
            this, this,
            purpose -> {
                Intent pick = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                pick.setType("image/*");
                try {
                    startActivityForResult(pick, purpose == 1 ? REQ_PICK_PROFILE_PHOTO : REQ_PICK_REG_PHOTO);
                } catch (Exception e) {
                    Intent get = new Intent(Intent.ACTION_GET_CONTENT);
                    get.setType("image/*");
                    startActivityForResult(Intent.createChooser(get, "ছবি নির্বাচন করুন"),
                        purpose == 1 ? REQ_PICK_PROFILE_PHOTO : REQ_PICK_REG_PHOTO);
                }
            },
            (authRes, regProfile) -> {
                if (regProfile != null) {
                    profile = regProfile;
                    storage.saveProfile(authRes.uid, profile);
                    firebase.saveProfile(authRes.uid, profile, false, null);
                    pendingRegOnboarding = true;
                } else {
                    // Existing user just signed in -> check after cloud pull if academic setup is done
                    pendingPostLoginCheck = true;
                }
                initCloudSession(authRes.uid);
            },
            this::performDataWipe
        );

        onboardingModal = new OnboardingModal(this, this, new OnboardingModal.Listener() {
            @Override
            public void onComplete(AcademicProfile ap, String targetDate, String studentName, String schoolName) {
                state.academic = ap;
                if (targetDate != null && !targetDate.isEmpty()) state.targetDate = targetDate;
                if (studentName != null && !studentName.isEmpty()) {
                    profile.fullName = studentName;
                    String[] parts = studentName.split("\\s+", 2);
                    profile.firstName = parts[0];
                    profile.lastName = parts.length > 1 ? parts[1] : "";
                }
                if (schoolName != null && !schoolName.isEmpty()) profile.college = schoolName;
                String uid = firebase.isLoggedIn() ? firebase.getCurrentUid() : null;
                storage.saveProfile(uid, profile);
                if (uid != null && firebase.isOnline()) {
                    firebase.saveProfile(uid, profile, true, null);
                    firebase.saveAcademicProfile(uid, ap, null);
                }
                rebuildSyllabusIndex();
                CurriculumRepository.saveSelectedSyllabusSnapshot(MainActivity.this, activeSyllabus);
                save(true);
                paintChrome();
                refreshAll();
                celebrate();
                toast("🎉 প্রোফাইল ও সিলেবাস প্রস্তুত হয়েছে!", "ok");
                // After academic setup, gently offer custom routine setup!
                String rUid = firebase.isLoggedIn() ? firebase.getCurrentUid() : null;
                if (!routineManager.wasPrompted(rUid)) {
                    main.postDelayed(() -> promptRoutineSetup(rUid), 450);
                }
            }
            @Override
            public void onSkip() {
                if (state.academic == null) state.academic = AcademicProfile.defaultHsc(optionalSubject);
                state.academic.skipped = true;
                state.academic.updatedAt = System.currentTimeMillis();
                save(false);
                dashboardTab.render();
                toast("পরে সেটিংস বা ড্যাশবোর্ড থেকে প্রোফাইল সম্পন্ন করতে পারবেন।", "info");
            }
        });

        welcomeModal = new WelcomeModal(this, this, () -> {
            storage.setSeenWelcome(true);
            revealHomeUI();
            runLaunchAuthFlow();
        });

        buildRootUI();
        // CRITICAL: On first launch, hide home chrome completely behind opaque splash so ZERO flash occurs!
        if (!storage.hasSeenWelcome()) {
            shell.setVisibility(View.INVISIBLE);
            navBar.setVisibility(View.INVISIBLE);
            View navDiv = rootFrame.findViewWithTag("navDiv");
            if (navDiv != null) navDiv.setVisibility(View.INVISIBLE);
        }
        setContentView(rootFrame);

        // Register TimerService live broadcast receiver & schedule closed-app background checker
        registerTimerReceiver();
        RemoteNotifier.ensureChannel(this);
        com.studymaster.hsc.ui.ReminderScheduler.sync(this);
        RemoteCheckJobService.schedule(this);
        ensureNotificationPermission();

        // Check cached config immediately so Maintenance Mode blocks instantaneously even offline!
        applyRemoteAdminState(remoteConfig.get(), false);
        lastConfigSig = configSignature(remoteConfig.get());

        // Fetch live admin config from Firebase `/app_config.json` right away
        checkRemoteConfigNow();

        // Live poll every 20 seconds while app is open so Admin Panel changes reflect almost instantly
        liveRemotePollRunnable = new Runnable() {
            @Override public void run() {
                if (firebase != null && firebase.isOnline()) {
                    checkRemoteConfigNow();
                }
                main.postDelayed(this, 20000);
            }
        };
        main.postDelayed(liveRemotePollRunnable, 20000);

        // Smooth launch transition: NEVER flash home screen before Welcome!
        main.postDelayed(() -> {
            if (!storage.hasSeenWelcome()) {
                welcomeModal.show();
            } else {
                revealHomeUI();
                runLaunchAuthFlow();
            }
        }, storage.hasSeenWelcome() ? 120 : 450);

        // Restore Firebase session if logged in
        if (firebase.isLoggedIn()) {
            initCloudSession(firebase.getCurrentUid());
        } else {
            setCloudDot("");
        }

        // Periodic pending sync flush every 30s
        autoSyncRunnable = new Runnable() {
            @Override public void run() {
                if (firebase.isLoggedIn() && cloudReady && storage.isPendingSync() && firebase.isOnline()) {
                    pushCloud();
                }
                main.postDelayed(this, 30000);
            }
        };
        main.postDelayed(autoSyncRunnable, 30000);
    }

    private void rebuildSyllabusIndex() {
        activeSyllabus = CurriculumRepository.getSelectedSubjects(state != null ? state.academic : null, optionalSubject);
        chapterIndex = SyllabusData.buildChapterIndex(activeSyllabus);
        totalChapters = SyllabusData.countChapters(activeSyllabus);
        totalSteps = totalChapters * SyllabusData.STEPS.length;
    }

    private void buildRootUI() {
        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(tm.bg2);

        shell = UiHelper.vBox(this);
        rootFrame.addView(shell, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Header (hidden in redesigned UI — every screen carries its own title)
        header = UiHelper.hBox(this);
        header.setVisibility(View.GONE);
        shell.addView(header);
        View hdrDiv = UiHelper.divider(this, tm.line);
        hdrDiv.setTag("hdrDiv");
        hdrDiv.setVisibility(View.GONE);
        shell.addView(hdrDiv);

        // Tabs Container
        tabHost = new FrameLayout(this);
        dashboardTab = new DashboardTab(this, this);
        syllabusTab = new SyllabusTab(this, this);
        timerTab = new TimerTab(this, this);
        profileTab = new ProfileTab(this, this);
        tabHost.addView(dashboardTab.view(), new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        tabHost.addView(syllabusTab.view(), new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        tabHost.addView(timerTab.view(), new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        tabHost.addView(profileTab.view(), new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        shell.addView(tabHost, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        // Bottom Navigation Bar
        View navDiv = UiHelper.divider(this, tm.line);
        navDiv.setTag("navDiv");
        rootFrame.addView(navDiv, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 1), Gravity.BOTTOM) {{
                bottomMargin = UiHelper.dp(MainActivity.this, 68);
            }});

        navBar = UiHelper.hBox(this);
        rootFrame.addView(navBar, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 68), Gravity.BOTTOM));

        // Toast Pill
        toastBanner = UiHelper.hBox(this);
        toastBanner.setElevation(UiHelper.dp(this, 10));
        toastBanner.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 10), UiHelper.dp(this, 16), UiHelper.dp(this, 10));
        toastIcon = Icons.view(this, "circle-check", 14, tm.brand);
        toastText = UiHelper.text(this, "", 12.5f, tm.txt, Fonts.semi(this));
        toastBanner.addView(toastIcon);
        toastBanner.addView(UiHelper.hSpacer(this, 8));
        toastBanner.addView(toastText);
        toastBanner.setVisibility(View.GONE);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        tlp.bottomMargin = UiHelper.dp(this, 78);
        rootFrame.addView(toastBanner, tlp);

        // Confetti Celebration Layer
        confettiView = new ConfettiView(this);
        rootFrame.addView(confettiView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // No splash screen: home UI shows immediately.
        splashView = null;

        paintChrome();
        goTab(0);
        dashboardTab.render();
        syllabusTab.renderList();
    }

    private void paintChrome() {
        tm.applySystemBars(this);
        rootFrame.setBackground(tm.bgDrawable());

        View hdrDiv = shell.findViewWithTag("hdrDiv");
        if (hdrDiv != null) hdrDiv.setBackgroundColor(tm.line);
        View navDiv = rootFrame.findViewWithTag("navDiv");
        if (navDiv != null) navDiv.setBackgroundColor(tm.line);

        // Header
        header.removeAllViews();
        header.setBackgroundColor(tm.isDark ? tm.bg2 : tm.surface);
        header.setElevation(tm.isDark ? 0 : UiHelper.dp(this, 2));
        header.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 12), UiHelper.dp(this, 14), UiHelper.dp(this, 12));

        FrameLayout logoBox = new FrameLayout(this);
        logoBox.setBackground(tm.roundBorder(tm.logoBg, tm.logoBorder, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        ImageView logoImg = new ImageView(this);
        Bitmap lb = UiHelper.loadAssetBitmap(this, "images/logo_light.png");
        if (lb != null) {
            logoImg.setImageBitmap(lb);
            logoImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int p = UiHelper.dp(this, 2);
            logoImg.setPadding(p, p, p, p);
        }
        logoBox.addView(logoImg);
        header.addView(logoBox, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        header.addView(UiHelper.hSpacer(this, 10));

        LinearLayout titleCol = UiHelper.vBox(this);
        LinearLayout tRow = UiHelper.hBox(this);
        tRow.addView(UiHelper.text(this, "Study Master", 15.5f, tm.txt, Fonts.bold(this)));
        tRow.addView(UiHelper.hSpacer(this, 6));
        cloudDot = new View(this);
        cloudDot.setBackground(tm.circle(tm.txt3, 0, 0));
        tRow.addView(cloudDot, UiHelper.lp(UiHelper.dp(this, 7), UiHelper.dp(this, 7)));
        titleCol.addView(tRow);
        hdrSub = UiHelper.text(this,
            CurriculumRepository.buildHeaderSubtitle(state.academic, totalChapters),
            11, tm.brand, Fonts.semi(this));
        titleCol.addView(hdrSub);
        header.addView(titleCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        // Profile Button
        hdrAvatarWrap = new FrameLayout(this);
        hdrAvatarWrap.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        updateHeaderProfileUI();
        hdrAvatarWrap.setOnClickListener(v -> { UiHelper.buzz(this, 8); openProfileModal(); });
        header.addView(hdrAvatarWrap, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        header.addView(UiHelper.hSpacer(this, 8));

        // Theme Toggle Button
        themeBtn = Icons.view(this, tm.isDark ? "moon" : "sun", 14.5f, tm.txt);
        themeBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        themeBtn.setOnClickListener(v -> toggleTheme());
        header.addView(themeBtn, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));

        // Toast Theme
        toastBanner.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 99)));
        toastText.setTextColor(tm.txt);

        paintNav();
        setCloudDot(firebase.isLoggedIn() ? (firebase.isOnline() ? "ok" : "warn") : "");
    }

    private void updateHeaderProfileUI() {
        if (hdrAvatarWrap == null) return;
        hdrAvatarWrap.removeAllViews();
        if (profile != null && profile.photoUrl != null && !profile.photoUrl.isEmpty()) {
            ImageView iv = new ImageView(this);
            modals.loadAvatarInto(iv, profile.photoUrl, 32);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                UiHelper.dp(this, 30), UiHelper.dp(this, 30), Gravity.CENTER);
            hdrAvatarWrap.addView(iv, lp);
        } else if (firebase.isLoggedIn()) {
            TextView ic = Icons.view(this, "user-check", 14.5f, tm.brand);
            hdrAvatarWrap.addView(ic, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        } else {
            TextView ic = Icons.view(this, "user", 14, tm.txt2);
            hdrAvatarWrap.addView(ic, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
    }

    private void paintNav() {
        navBar.removeAllViews();
        navBar.setBackgroundColor(tm.surface);
        navBar.setElevation(tm.isDark ? 0 : UiHelper.dp(this, 2));
        navBar.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 8), UiHelper.dp(this, 6), UiHelper.dp(this, 8));
        String[][] defs = new String[][] {
            { "house", "আজ" },
            { "book-open", "সিলেবাস" },
            { "stopwatch", "পড়া শুরু" },
            { "user", "আমি" }
        };
        for (int i = 0; i < defs.length; i++) {
            final int idx = i;
            boolean on = i == currentTab;
            LinearLayout item = UiHelper.vBox(this);
            item.setGravity(Gravity.CENTER);
            TextView iconTv = Icons.view(this, defs[i][0], 19f, on ? tm.navActive : tm.txt3);
            iconTv.setGravity(Gravity.CENTER);
            item.addView(iconTv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            item.addView(UiHelper.spacer(this, 3));
            TextView lblTv = UiHelper.text(this, defs[i][1], 11f, on ? tm.navActive : tm.txt3,
                on ? Fonts.bold(this) : Fonts.med(this));
            lblTv.setGravity(Gravity.CENTER);
            lblTv.setSingleLine(true);
            item.addView(lblTv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            item.setOnClickListener(v -> { UiHelper.buzz(this, 8); goTab(idx); });
            LinearLayout.LayoutParams ilp = UiHelper.lp(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
            ilp.leftMargin = UiHelper.dp(this, 3);
            ilp.rightMargin = UiHelper.dp(this, 3);
            navBar.addView(item, ilp);
        }
    }

    private void setCloudDot(String cls) {
        if (cloudDot == null) return;
        int col = "ok".equals(cls) ? Color.parseColor("#34d399")
            : "warn".equals(cls) ? tm.amber : tm.txt3;
        cloudDot.setBackground(tm.circle(col, 0, 0));
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            downY = ev.getY();
            trackingSwipe = true;
        } else if (ev.getAction() == MotionEvent.ACTION_UP && trackingSwipe) {
            trackingSwipe = false;
            float dx = ev.getX() - downX;
            float dy = ev.getY() - downY;
            if (Math.abs(dx) > UiHelper.dp(this, 85) && Math.abs(dx) > Math.abs(dy) * 1.8f) {
                int next = Math.max(0, Math.min(3, currentTab + (dx < 0 ? 1 : -1)));
                if (next != currentTab) goTab(next);
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    // ---------- Cloud Sync Engine ----------
    private void initCloudSession(String uid) {
        if (uid == null || uid.isEmpty()) {
            cloudReady = false;
            setCloudDot("");
            updateHeaderProfileUI();
            profileTab.render();
            return;
        }
        cloudReady = false;
        AppState accountCache = storage.loadState(uid);
        AppState guestCache = storage.loadState(null);
        List<AppState> candidates = new ArrayList<>();
        if (state.dataScore() > 0) candidates.add(state);
        if (accountCache != null && accountCache.dataScore() > 0) candidates.add(accountCache);
        if (guestCache != null && guestCache.dataScore() > 0) candidates.add(guestCache);
        if (!candidates.isEmpty()) {
            Collections.sort(candidates, (a, b) -> Long.compare(b.rev, a.rev));
            state = candidates.get(0);
            storage.setPendingSync(true);
            refreshAll();
        }
        UserProfile cachedProf = storage.loadProfile(uid);
        if (cachedProf != null) {
            profile = cachedProf;
            updateHeaderProfileUI();
        }
        setCloudDot(firebase.isOnline() ? "ok" : "warn");
        pullCloudToLocal(uid);
        firebase.fetchProfile(uid, new FirebaseClient.Callback<UserProfile>() {
            @Override public void onSuccess(UserProfile remote) {
                if (remote != null) {
                    if ((remote.email == null || remote.email.isEmpty()) && firebase.getCurrentEmail() != null) {
                        remote.email = firebase.getCurrentEmail();
                    }
                    profile = remote;
                    storage.saveProfile(uid, profile);
                    updateHeaderProfileUI();
                }
            }
            @Override public void onError(String message) {}
        });
        profileTab.render();
    }

    private String configSignature(RemoteConfigManager.Config cfg) {
        if (cfg == null) return "";
        StringBuilder sb = new StringBuilder();
        try {
            if (cfg.announcement != null) {
                sb.append(cfg.announcement.active).append('|')
                  .append(cfg.announcement.id).append('|')
                  .append(cfg.announcement.title).append('|')
                  .append(cfg.announcement.message).append('|')
                  .append(cfg.announcement.type).append('|');
            }
            if (cfg.maintenance != null) {
                sb.append(cfg.maintenance.active).append('|')
                  .append(cfg.maintenance.title).append('|')
                  .append(cfg.maintenance.message).append('|');
            }
            if (cfg.appUpdate != null) {
                sb.append(cfg.appUpdate.latestVersionCode).append('|')
                  .append(cfg.appUpdate.latestVersionName).append('|')
                  .append(cfg.appUpdate.message).append('|')
                  .append(cfg.appUpdate.downloadUrl).append('|')
                  .append(cfg.appUpdate.forceUpdate).append('|');
            }
            if (cfg.support != null) {
                sb.append(cfg.support.enabled).append('|')
                  .append(cfg.support.heroKicker).append('|')
                  .append(cfg.support.heroTitle).append('|')
                  .append(cfg.support.heroSubtitle).append('|')
                  .append(cfg.support.noteTitle).append('|')
                  .append(cfg.support.noteText).append('|');
                if (cfg.support.links != null) {
                    for (RemoteConfigManager.SupportLink l : cfg.support.links) {
                        sb.append(l.id).append(':').append(l.title).append(':')
                          .append(l.subtitle).append(':').append(l.url).append(':')
                          .append(l.icon).append(':').append(l.kind).append(':')
                          .append(l.enabled).append(';');
                    }
                }
                sb.append('|');
            }
            sb.append(cfg.appName).append('|')
              .append(cfg.authorName).append('|')
              .append(cfg.tagline).append('|')
              .append(cfg.routineEnabled).append('|')
              .append(cfg.timerEnabled).append('|')
              .append(cfg.cloudSyncEnabled).append('|')
              .append(cfg.curriculumVersion).append('|')
              .append(cfg.curriculumJsonUrl);
        } catch (Exception ignored) {}
        return sb.toString();
    }

    private void checkRemoteConfigNow() {
        remoteConfig.fetchAsync((cfg, currUpdated) -> {
            String sig = configSignature(cfg);
            boolean changed = currUpdated || lastConfigSig == null || !sig.equals(lastConfigSig);
            lastConfigSig = sig;
            if (currUpdated) {
                CurriculumRepository.reloadWithRemoteIfPresent(this);
                rebuildSyllabusIndex();
                if (state != null && state.academic != null && state.academic.onboarded) {
                    CurriculumRepository.saveSelectedSyllabusSnapshot(this, activeSyllabus);
                }
            }
            // Fire high-priority system notifications with default phone sound (for notice, update, curriculum!)
            RemoteNotifier.processConfig(this, cfg, APP_VERSION_CODE, currUpdated);
            // Skip the expensive full UI rebuild when nothing actually changed
            // (the 20s poll previously re-rendered every tab + reset scroll).
            if (!changed) return;
            applyRemoteAdminState(cfg, currUpdated);
            refreshAll();
        });
    }

    private void pullCloudToLocal(String uid) {
        if (!firebase.isOnline()) return;
        if (remoteConfig != null && !remoteConfig.get().cloudSyncEnabled) {
            setCloudDot("warn");
            return;
        }
        firebase.pullUserData(uid, new FirebaseClient.Callback<AppState>() {
            @Override public void onSuccess(AppState remote) {
                if (!uid.equals(firebase.getCurrentUid())) return;
                int localScore = state.dataScore();
                if (remote != null) {
                    int remoteScore = remote.dataScore();
                    if (localScore > 0 && storage.isPendingSync()) {
                        // IRONCLAD SAFETY: Save local snapshot + NON-DESTRUCTIVE UNION MERGE!
                        storage.saveSafetyBackup(uid, state);
                        state.mergeFromRemote(remote);
                        if (state.academic == null) state.academic = AcademicProfile.defaultHsc(optionalSubject);
                        rebuildSyllabusIndex();
                        storage.saveState(uid, state);
                        cloudReady = true;
                        paintChrome();
                        refreshAll();
                        pushCloud();
                        toast("🛡️ অফলাইন ও ক্লাউড ডেটা নিরাপদে মার্জ হয়েছে!", "ok");
                    } else if (localScore == 0 && remoteScore > 0) {
                        // Local is EMPTY — restore strictly from cloud (never wipe cloud!)
                        String curTheme = state.theme;
                        state = remote;
                        state.theme = curTheme;
                        if (state.academic == null) state.academic = AcademicProfile.defaultHsc(optionalSubject);
                        rebuildSyllabusIndex();
                        storage.saveState(uid, state);
                        storage.setPendingSync(false);
                        cloudReady = true;
                        paintChrome();
                        refreshAll();
                        toast("🛡️ ক্লাউড থেকে ডেটা ফিরিয়ে আনা হয়েছে", "ok");
                    } else {
                        // Both synced — safe union merge to guarantee zero lost progress
                        storage.saveSafetyBackup(uid, state);
                        String curTheme = state.theme;
                        state.mergeFromRemote(remote);
                        state.theme = curTheme;
                        if (state.academic == null) state.academic = AcademicProfile.defaultHsc(optionalSubject);
                        rebuildSyllabusIndex();
                        storage.saveState(uid, state);
                        storage.setPendingSync(false);
                        cloudReady = true;
                        paintChrome();
                        refreshAll();
                    }
                } else {
                    // Cloud is completely empty — upload local if meaningful
                    cloudReady = true;
                    if (localScore > 0) pushCloud();
                }
                // Also pull separate academic profile node if present
                firebase.fetchAcademicProfile(uid, new FirebaseClient.Callback<AcademicProfile>() {
                    @Override public void onSuccess(AcademicProfile rap) {
                        if (rap != null && rap.onboarded && !rap.selectedSubjectIds.isEmpty()) {
                            if (state.academic == null || !state.academic.onboarded || rap.updatedAt > state.academic.updatedAt) {
                                state.academic = rap;
                                rebuildSyllabusIndex();
                                storage.saveState(uid, state);
                                paintChrome();
                                refreshAll();
                            }
                        } else if (pendingRegOnboarding) {
                            pendingRegOnboarding = false;
                            pendingPostLoginCheck = false;
                            onboardingModal.showWizard(state.academic);
                        } else if (pendingPostLoginCheck || !initialPromptShown) {
                            pendingPostLoginCheck = false;
                            initialPromptShown = true;
                            if (state.academic == null || (!state.academic.onboarded && !state.academic.skipped)) {
                                onboardingModal.showPrompt();
                            }
                        }
                    }
                    @Override public void onError(String message) {
                        if (pendingRegOnboarding) {
                            pendingRegOnboarding = false;
                            pendingPostLoginCheck = false;
                            onboardingModal.showWizard(state.academic);
                        } else if (pendingPostLoginCheck) {
                            pendingPostLoginCheck = false;
                            if (state.academic == null || !state.academic.onboarded) {
                                onboardingModal.showPrompt();
                            }
                        }
                    }
                });
                // Also sync user's custom routine from cloud & check suspended status
                firebase.fetchUserRoutine(uid, new FirebaseClient.Callback<RoutineManager.CustomMeta>() {
                    @Override public void onSuccess(RoutineManager.CustomMeta remRt) {
                        RoutineManager.CustomMeta locRt = routineManager.loadUserRoutine(uid);
                        if (remRt != null && remRt.hasAnyClass()) {
                            if (locRt == null || remRt.updatedAt >= locRt.updatedAt) {
                                routineManager.saveUserRoutine(uid, remRt);
                                dashboardTab.render();
                            } else {
                                firebase.saveUserRoutine(uid, locRt, null);
                            }
                        } else if (locRt != null && locRt.isCustom && locRt.hasAnyClass()) {
                            firebase.saveUserRoutine(uid, locRt, null);
                        }
                    }
                    @Override public void onError(String message) {}
                });
                firebase.checkUserBanned(uid, new FirebaseClient.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean banned) {
                        if (banned != null && banned) {
                            new android.app.AlertDialog.Builder(MainActivity.this)
                                .setTitle("অ্যাকাউন্ট সাময়িক স্থগিত")
                                .setMessage("অ্যাডমিন আপনার অ্যাকাউন্টটি সাময়িকভাবে স্থগিত করেছেন। সহায়তার জন্য যোগাযোগ করুন।")
                                .setCancelable(false)
                                .setPositiveButton("লগআউট", (dlg, w) -> {
                                    firebase.signOut();
                                    cloudReady = false;
                                    profile = UserProfile.guest();
                                    paintChrome();
                                    refreshAll();
                                })
                                .show();
                        }
                    }
                    @Override public void onError(String message) {}
                });
                setCloudDot("ok");
            }
            @Override public void onError(String message) {
                storage.setPendingSync(true);
                setCloudDot("warn");
                if (pendingRegOnboarding) {
                    pendingRegOnboarding = false;
                    pendingPostLoginCheck = false;
                    onboardingModal.showWizard(state.academic);
                } else if (pendingPostLoginCheck) {
                    pendingPostLoginCheck = false;
                    if (state.academic == null || !state.academic.onboarded) {
                        onboardingModal.showPrompt();
                    }
                }
            }
        });
    }

    private void pushCloud() {
        if (!firebase.isLoggedIn() || !cloudReady) return;
        if (!firebase.isOnline()) {
            storage.setPendingSync(true);
            setCloudDot("warn");
            return;
        }
        String uid = firebase.getCurrentUid();
        if (state.dataScore() == 0 && !allowEmptyWrite) {
            firebase.pullUserData(uid, new FirebaseClient.Callback<AppState>() {
                @Override public void onSuccess(AppState remote) {
                    if (remote != null && remote.dataScore() > 0) {
                        String curTheme = state.theme;
                        state = remote;
                        state.theme = curTheme;
                        storage.saveState(uid, state);
                        storage.setPendingSync(false);
                        refreshAll();
                        setCloudDot("ok");
                        toast("🛡️ লোকাল ডেটা খালি ছিল — ক্লাউড থেকে ফিরিয়ে আনা হয়েছে", "ok");
                    }
                }
                @Override public void onError(String message) {
                    storage.setPendingSync(true);
                    setCloudDot("warn");
                }
            });
            return;
        }
        firebase.pushUserData(uid, state, true, new FirebaseClient.Callback<Boolean>() {
            @Override public void onSuccess(Boolean ok) {
                storage.setPendingSync(false);
                setCloudDot("ok");
                if (state.academic != null && state.academic.onboarded) {
                    firebase.saveAcademicProfile(uid, state.academic, null);
                }
            }
            @Override public void onError(String message) {
                storage.setPendingSync(true);
                setCloudDot("warn");
            }
        });
    }

    private void performDataWipe() {
        String th = state.theme;
        state = AppState.blank();
        state.theme = th;
        allowEmptyWrite = true;
        save(true);
        main.postDelayed(() -> allowEmptyWrite = false, 2000);
        refreshAll();
    }

    // ---------- AppHost Implementation ----------
    @Override public AppState state() { return state; }
    @Override public ThemeManager theme() { return tm; }
    @Override public StorageManager storage() { return storage; }
    @Override public FirebaseClient firebase() { return firebase; }
    @Override public UserProfile profile() { return profile; }
    @Override public String optionalSubject() { return optionalSubject; }
    @Override public List<SyllabusData.Subject> activeSyllabus() { return activeSyllabus; }
    @Override public Map<String, SyllabusData.Chapter> chapterIndex() { return chapterIndex; }
    @Override public int totalChapters() { return totalChapters; }
    @Override public int totalSteps() { return totalSteps; }

    @Override
    public void save(boolean instant) {
        state.rev = System.currentTimeMillis();
        String uid = firebase.isLoggedIn() ? firebase.getCurrentUid() : null;
        storage.saveState(uid, state);
        storage.setPendingSync(true);
        if (pendingCloudPush != null) main.removeCallbacks(pendingCloudPush);
        if (firebase.isLoggedIn() && cloudReady && (remoteConfig == null || remoteConfig.get().cloudSyncEnabled)) {
            if (firebase.isOnline()) {
                if (instant) pushCloud();
                else {
                    pendingCloudPush = this::pushCloud;
                    main.postDelayed(pendingCloudPush, 800);
                }
            } else {
                setCloudDot("warn");
            }
        }
    }

    @Override
    public void refreshAll() {
        updateHeaderProfileUI();
        if (hdrSub != null) hdrSub.setText(CurriculumRepository.buildHeaderSubtitle(state.academic, totalChapters));
        dashboardTab.render();
        syllabusTab.applyChromeTheme();
        timerTab.render();
        profileTab.render();
    }

    @Override
    public void refreshStatsOnly() {
        dashboardTab.render();
        timerTab.updateLiveStudyTime();
        timerTab.updateChapterPickerTrigger();
    }

    @Override
    public void toast(String msg, String kind) {
        main.post(() -> {
            toastText.setText(msg);
            if ("warn".equals(kind)) {
                toastIcon.setText(Icons.s("circle-exclamation"));
                toastIcon.setTextColor(tm.rose);
            } else if ("info".equals(kind)) {
                toastIcon.setText(Icons.s("circle-info"));
                toastIcon.setTextColor(tm.accent);
            } else {
                toastIcon.setText(Icons.s("circle-check"));
                toastIcon.setTextColor(tm.brand);
            }
            toastBanner.setVisibility(View.VISIBLE);
            toastBanner.setAlpha(0f);
            toastBanner.animate().alpha(1f).setDuration(180).start();
            if (hideToastRunnable != null) main.removeCallbacks(hideToastRunnable);
            hideToastRunnable = () -> toastBanner.animate().alpha(0f).setDuration(200)
                .withEndAction(() -> toastBanner.setVisibility(View.GONE)).start();
            main.postDelayed(hideToastRunnable, 2400);
        });
    }

    @Override public void celebrate() { confettiView.burst(); }

    @Override
    public void goTab(int idx) {
        if (idx == currentTab && tabHost != null && dashboardTab != null) {
            // Re-tapping the active tab returns to that tab's home screen.
            dashboardTab.view().setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
            syllabusTab.view().setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
            timerTab.view().setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
            profileTab.view().setVisibility(idx == 3 ? View.VISIBLE : View.GONE);
            dashboardTab.resetToHome();
            syllabusTab.resetToList();
            timerTab.resetRoom();
            profileTab.resetToProfile();
            paintNav();
            return;
        }
        currentTab = idx;
        dashboardTab.view().setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
        syllabusTab.view().setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
        timerTab.view().setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
        profileTab.view().setVisibility(idx == 3 ? View.VISIBLE : View.GONE);
        if (idx == 0) dashboardTab.render();
        if (idx == 1) syllabusTab.renderList();
        if (idx == 2) timerTab.onTabShown();
        if (idx == 3) profileTab.render();
        if (tabHost != null) {
            tabHost.setAlpha(0.55f);
            tabHost.animate().alpha(1f).setDuration(200).start();
        }
        paintNav();
    }

    @Override
    public void openScreen(String key) {
        if (key == null) return;
        switch (key) {
            case "plan": goTab(0); dashboardTab.openPlan(); break;
            case "exams": goTab(0); dashboardTab.openExams(); break;
            case "attendance": goTab(0); dashboardTab.openAttendance(); break;
            case "revision": goTab(1); syllabusTab.openRevision(); break;
            case "hardnotes": goTab(1); syllabusTab.openHardNotes(); break;
            case "room": goTab(2); timerTab.openRoom(); break;
            case "report": goTab(3); profileTab.openReport(); break;
            case "settings": goTab(3); profileTab.openSettings(); break;
            case "support": goTab(3); profileTab.openSupport(); break;
            default: break;
        }
    }

    @Override
    public void toggleTheme() {
        state.theme = "dark".equals(state.theme) ? "light" : "dark";
        storage.setTheme(state.theme);
        tm.apply(state.theme);
        UiHelper.buzz(this, 8);
        paintChrome();
        refreshAll();
        save(true);
    }

    @Override
    public void startStudyWith(String chapterId, int minutes) {
        if (chapterId != null && !chapterId.isEmpty()) state.focusChapterId = chapterId;
        save(false);
        timerTab.prepareStudy(chapterId, Math.max(1, minutes));
        goTab(2);
    }

    @Override
    public void jumpToChapter(String chapterId) {
        goTab(1);
        syllabusTab.jumpTo(chapterId);
    }

    @Override
    public void openRoutine() {
        if (remoteConfig != null && !remoteConfig.get().routineEnabled) {
            toast("রুটিন ফিচারটি অ্যাডমিন কর্তৃক সাময়িকভাবে বন্ধ আছে", "warn");
            return;
        }
        startActivity(new Intent(this, RoutineActivity.class));
    }

    @Override public void openAuthModal() { modals.showAuth(); }
    @Override public void openProfileModal() { modals.showProfile(); }
    @Override public void openChapterPickerModal() { modals.showChapterPicker(); }
    @Override public void openManualTimeModal() { modals.showManualTime(); }
    @Override public void openManualBackupModal() { modals.showBackupText(); }
    private void runLaunchAuthFlow() {
        if (!firebase.isLoggedIn()) {
            // User has no active account logged in -> show Login / Register / Guest screen first!
            modals.showAuth();
        } else {
            // Already logged in -> check cloud/local profile; show popup only if NOT set up yet
            if (!firebase.isOnline()) {
                if (state.academic == null || (!state.academic.onboarded && !state.academic.skipped)) {
                    initialPromptShown = true;
                    onboardingModal.showPrompt();
                }
            } else {
                // If cloud pull already completed before splash faded
                if (cloudReady && !initialPromptShown) {
                    initialPromptShown = true;
                    if (state.academic == null || (!state.academic.onboarded && !state.academic.skipped)) {
                        onboardingModal.showPrompt();
                    }
                }
            }
        }
    }

    private void revealHomeUI() {
        if (shell != null) shell.setVisibility(View.VISIBLE);
        if (navBar != null) navBar.setVisibility(View.VISIBLE);
        View navDiv = rootFrame != null ? rootFrame.findViewWithTag("navDiv") : null;
        if (navDiv != null) navDiv.setVisibility(View.VISIBLE);
        if (splashView != null && splashView.getVisibility() == View.VISIBLE) {
            splashView.animate().alpha(0f).setDuration(250)
                .withEndAction(() -> splashView.setVisibility(View.GONE)).start();
        }
    }

    private void registerTimerReceiver() {
        if (timerReceiverRegistered) return;
        try {
            IntentFilter f = new IntentFilter(TimerService.BROADCAST_UPDATE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(timerReceiver, f, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(timerReceiver, f);
            }
            timerReceiverRegistered = true;
        } catch (Exception ignored) {}
    }

    private void applyRemoteAdminState(RemoteConfigManager.Config cfg, boolean currUpdated) {
        if (cfg == null || rootFrame == null) return;

        // 1. REAL BLOCKING MAINTENANCE OVERLAY (cannot be dismissed or bypassed!)
        boolean maintOn = cfg.maintenance != null && cfg.maintenance.active;
        if (maintOn) {
            if (maintenanceOverlay == null) {
                maintenanceOverlay = UiHelper.vBox(this);
                maintenanceOverlay.setGravity(Gravity.CENTER);
                maintenanceOverlay.setClickable(true);
                maintenanceOverlay.setFocusable(true);
                maintenanceOverlay.setElevation(UiHelper.dp(this, 40));
                int p = UiHelper.dp(this, 26);
                maintenanceOverlay.setPadding(p, p, p, p);
                rootFrame.addView(maintenanceOverlay, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            }
            maintenanceOverlay.removeAllViews();
            maintenanceOverlay.setBackgroundColor(tm.bg2);
            LinearLayout card = UiHelper.card(this, tm, 24);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView ic = Icons.view(this, "sliders", 36, tm.amber);
            ic.setGravity(Gravity.CENTER);
            card.addView(ic, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            card.addView(UiHelper.spacer(this, 12));
            TextView mt = UiHelper.text(this, cfg.maintenance.title, 19, tm.txt, Fonts.bold(this));
            mt.setGravity(Gravity.CENTER);
            card.addView(mt, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            card.addView(UiHelper.spacer(this, 8));
            TextView mm = UiHelper.text(this, cfg.maintenance.message, 13, tm.txt2, Fonts.reg(this));
            mm.setGravity(Gravity.CENTER);
            card.addView(mm, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            card.addView(UiHelper.spacer(this, 18));
            TextView retry = UiHelper.text(this, "পুনরায় চেক করুন", 13.5f, Color.WHITE, Fonts.bold(this));
            retry.setGravity(Gravity.CENTER);
            retry.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(this, 12)));
            retry.setPadding(UiHelper.dp(this, 18), UiHelper.dp(this, 12), UiHelper.dp(this, 18), UiHelper.dp(this, 12));
            retry.setOnClickListener(v -> {
                toast("সার্ভার স্ট্যাটাস চেক হচ্ছে...", "info");
                checkRemoteConfigNow();
            });
            card.addView(retry, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            maintenanceOverlay.addView(card, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            maintenanceOverlay.setVisibility(View.VISIBLE);
            return;
        } else if (maintenanceOverlay != null) {
            maintenanceOverlay.setVisibility(View.GONE);
        }

        // 2. CURRICULUM UPDATED POPUP (when admin publishes new syllabus version!)
        if (currUpdated) {
            new android.app.AlertDialog.Builder(this)
                .setTitle("📚 নতুন সিলেবাস আপডেট হয়েছে!")
                .setMessage("অ্যাডমিন প্যানেল থেকে নতুন সিলেবাস (ভার্সন " + SyllabusData.bn(cfg.curriculumVersion)
                    + ") যুক্ত করা হয়েছে। আপনার অ্যাপে এটি স্বয়ংক্রিয়ভাবে ডাউনলোড ও আপডেট হয়ে গেছে!")
                .setPositiveButton("দেখুন", (dlg, w) -> goTab(1))
                .show();
        }

        // 3. APP UPDATE PUSH DIALOG
        if (cfg.appUpdate != null && cfg.appUpdate.latestVersionCode > APP_VERSION_CODE) {
            boolean needShow = cfg.appUpdate.forceUpdate
                || cfg.appUpdate.latestVersionCode != lastDialogUpdateCode
                || activeUpdateDialog == null || !activeUpdateDialog.isShowing();
            if (needShow && (activeUpdateDialog == null || !activeUpdateDialog.isShowing())) {
                lastDialogUpdateCode = cfg.appUpdate.latestVersionCode;
                android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(this)
                    .setTitle("নতুন আপডেট পাওয়া গেছে (v" + cfg.appUpdate.latestVersionName + ")")
                    .setMessage(cfg.appUpdate.message != null && !cfg.appUpdate.message.isEmpty()
                        ? cfg.appUpdate.message : "আরও ভালো পারফরম্যান্স ও নতুন ফিচারের জন্য অ্যাপটি আপডেট করুন।")
                    .setCancelable(!cfg.appUpdate.forceUpdate);
                if (cfg.appUpdate.downloadUrl != null && cfg.appUpdate.downloadUrl.startsWith("http")) {
                    b.setPositiveButton("আপডেট করুন", (dlg, w) -> {
                        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(cfg.appUpdate.downloadUrl))); }
                        catch (Exception ignored) {}
                    });
                } else {
                    b.setPositiveButton("ঠিক আছে", null);
                }
                if (!cfg.appUpdate.forceUpdate) b.setNegativeButton("পরে", null);
                activeUpdateDialog = b.show();
            }
        }
    }

    @Override
    public void ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, REQ_NOTIF_PERM);
            }
        }
    }

    @Override
    public RemoteConfigManager remoteConfig() {
        return remoteConfig;
    }

    @Override
    public RoutineManager routineManager() {
        return routineManager;
    }

    private void promptRoutineSetup(String uid) {
        new RoutineEditorModal(this, tm, null).showPrompt(
            () -> {
                routineManager.setPrompted(uid, true);
                openRoutineEditor();
            },
            () -> {
                routineManager.setPrompted(uid, true);
                toast("ডিফল্ট রুটিন সক্রিয় রাখা হয়েছে — পরে যেকোনো সময় পরিবর্তন করতে পারবেন।", "info");
            }
        );
    }

    @Override
    public void openRoutineEditor() {
        if (remoteConfig != null && !remoteConfig.get().routineEnabled) {
            toast("রুটিন ফিচারটি অ্যাডমিন কর্তৃক সাময়িকভাবে বন্ধ আছে", "warn");
            return;
        }
        String uid = firebase.isLoggedIn() ? firebase.getCurrentUid() : null;
        RoutineManager.CustomMeta cur = routineManager.getEffectiveRoutine(uid);
        new RoutineEditorModal(this, tm, new RoutineEditorModal.Listener() {
            @Override
            public void onSave(RoutineManager.CustomMeta updated) {
                routineManager.saveUserRoutine(uid, updated);
                routineManager.setPrompted(uid, true);
                if (firebase.isLoggedIn() && firebase.isOnline()) {
                    firebase.saveUserRoutine(uid, updated, null);
                }
                dashboardTab.render();
                toast("✅ আপনার ক্লাস রুটিন সেভ হয়েছে!", "ok");
            }
            @Override
            public void onResetToDefault() {
                routineManager.clearUserRoutine(uid);
                if (firebase.isLoggedIn() && firebase.isOnline()) {
                    firebase.deleteUserRoutine(uid, null);
                }
                dashboardTab.render();
                toast("ডিফল্ট রুটিন ফিরে এসেছে", "info");
            }
        }).showEditor(cur, "ক্লাস রুটিন সাজান");
    }

    @Override public void openResetConfirmModal() { modals.showConfirmReset(); }
    @Override public void openOnboardingWizard() { onboardingModal.showWizard(state.academic); }
    @Override public void openWelcomeGuide() { welcomeModal.show(); }

    @Override
    public void exportBackupFile() {
        String fileName = "StudyMaster_Backup_" + SyllabusData.todayStr() + ".json";
        String json = state.toPrettyJson();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                cv.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri != null) {
                    try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                        if (os != null) os.write(json.getBytes(StandardCharsets.UTF_8));
                    }
                }
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!dir.exists()) dir.mkdirs();
                try (FileOutputStream fos = new FileOutputStream(new File(dir, fileName))) {
                    fos.write(json.getBytes(StandardCharsets.UTF_8));
                }
            }
            toast("📥 Downloads ফোল্ডারে সেভ হয়েছে: " + fileName, "ok");
        } catch (Exception e) {
            modals.showBackupText();
        }
    }

    @Override
    public void triggerImportBackup() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(Intent.createChooser(i, "ব্যাকআপ JSON ফাইল নির্বাচন করুন"), REQ_IMPORT_JSON);
        } catch (Exception e) {
            Intent g = new Intent(Intent.ACTION_GET_CONTENT);
            g.setType("*/*");
            startActivityForResult(g, REQ_IMPORT_JSON);
        }
    }

    @Override
    public void switchOptionalSubject(String opt) {
        optionalSubject = "econ".equals(opt) ? "econ" : "bio";
        storage.setOptionalSubject(optionalSubject);
        if (state.academic != null && "hsc".equals(state.academic.classLevel) && "science".equals(state.academic.group)) {
            state.academic.selectedSubjectIds.remove("bio1");
            state.academic.selectedSubjectIds.remove("bio2");
            state.academic.selectedSubjectIds.remove("econ1");
            state.academic.selectedSubjectIds.remove("econ2");
            if ("econ".equals(optionalSubject)) {
                state.academic.selectedSubjectIds.add("econ1");
                state.academic.selectedSubjectIds.add("econ2");
            } else {
                state.academic.selectedSubjectIds.add("bio1");
                state.academic.selectedSubjectIds.add("bio2");
            }
            state.academic.updatedAt = System.currentTimeMillis();
            save(true);
        }
        rebuildSyllabusIndex();
        refreshAll();
        paintChrome();
        toast("bio".equals(optionalSubject) ? "জীববিজ্ঞান চালু হলো" : "অর্থনীতি চালু হলো", "ok");
    }

    @Override
    public void handleLogout() {
        new android.app.AlertDialog.Builder(this)
            .setTitle("লগআউট নিশ্চিত করুন")
            .setMessage("আপনি কি নিশ্চিতভাবে লগআউট করতে চান?")
            .setPositiveButton("হ্যাঁ, লগআউট", (dlg, which) -> {
                firebase.signOut();
                cloudReady = false;
                profile = UserProfile.guest();
                setCloudDot("");
                paintChrome();
                refreshAll();
                toast("লগআউট সম্পন্ন হয়েছে (অফলাইন মোড সক্রিয়)", "info");
            })
            .setNegativeButton("বাতিল", null)
            .show();
    }

    @Override
    public void handleChangePassword(String newPass) {
        if (!firebase.isLoggedIn()) { toast("লগইন করা নেই", "warn"); return; }
        if (newPass.isEmpty()) { toast("নতুন পাসওয়ার্ড লিখুন", "warn"); return; }
        if (newPass.length() < 6) { toast("পাসওয়ার্ড অন্তত ৬ অক্ষরের হতে হবে", "warn"); return; }
        firebase.updatePassword(newPass, new FirebaseClient.Callback<Boolean>() {
            @Override public void onSuccess(Boolean ok) { toast("🔒 পাসওয়ার্ড সফলভাবে আপডেট হয়েছে!", "ok"); }
            @Override public void onError(String message) { toast(message, "warn"); }
        });
    }

    @Override public void onLiveStudyTimeChanged() { timerTab.updateLiveStudyTime(); }
    @Override public void updateChapterPickerTrigger() { timerTab.updateChapterPickerTrigger(); }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (req == REQ_IMPORT_JSON) {
            try (InputStream is = getContentResolver().openInputStream(uri);
                 ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096]; int r;
                while (is != null && (r = is.read(buf)) != -1) bos.write(buf, 0, r);
                String raw = new String(bos.toByteArray(), StandardCharsets.UTF_8);
                if (!AppState.isValidBackupJson(raw)) {
                    toast("ভুল ফরম্যাটের ফাইল", "warn");
                    return;
                }
                AppState imported = AppState.fromJsonString(raw);
                if (imported != null) {
                    state = imported;
                    storage.setTheme(state.theme);
                    tm.apply(state.theme);
                    save(true);
                    paintChrome();
                    refreshAll();
                    toast("🎉 ডেটা সফলভাবে রিস্টোর হয়েছে", "ok");
                }
            } catch (Exception e) {
                toast("ফাইল পড়তে ব্যর্থ হয়েছে", "warn");
            }
        } else if (req == REQ_PICK_PROFILE_PHOTO) {
            String base64 = UiHelper.compressUriToBase64(this, uri, 250, 75);
            if (base64 == null) { toast("ছবি প্রসেস করতে সমস্যা হয়েছে", "warn"); return; }
            profile.photoUrl = base64;
            String uid = firebase.isLoggedIn() ? firebase.getCurrentUid() : null;
            storage.saveProfile(uid, profile);
            if (uid != null && firebase.isOnline()) firebase.patchProfilePhoto(uid, base64, null);
            updateHeaderProfileUI();
            toast("প্রোফাইল ছবি আপডেট হয়েছে!", "ok");
        } else if (req == REQ_PICK_REG_PHOTO) {
            String base64 = UiHelper.compressUriToBase64(this, uri, 250, 75);
            if (base64 != null) modals.setRegPhotoResult(base64);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Sync theme if changed from RoutineActivity
        String storedTheme = storage.getTheme();
        if (!storedTheme.equals(state.theme)) {
            state.theme = storedTheme;
            tm.apply(state.theme);
            paintChrome();
            refreshAll();
        }
        timerTab.onResume();
        if (remoteConfig != null && firebase != null && firebase.isOnline()) {
            checkRemoteConfigNow();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        syllabusTab.flushPendingNote();
        if (pendingCloudPush != null) {
            main.removeCallbacks(pendingCloudPush);
            pendingCloudPush = null;
            pushCloud();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timerReceiverRegistered) {
            try { unregisterReceiver(timerReceiver); } catch (Exception ignored) {}
            timerReceiverRegistered = false;
        }
        timerTab.onDestroy();
        if (autoSyncRunnable != null) main.removeCallbacks(autoSyncRunnable);
        if (liveRemotePollRunnable != null) main.removeCallbacks(liveRemotePollRunnable);
    }

    private long lastBackMs = 0L;
    @Override
    public void onBackPressed() {
        if (maintenanceOverlay != null && maintenanceOverlay.getVisibility() == View.VISIBLE) {
            // Block navigating behind maintenance mode!
            return;
        }
        if (dashboardTab != null && dashboardTab.handleBack()) return;
        if (syllabusTab != null && syllabusTab.handleBack()) return;
        if (timerTab != null && timerTab.handleBack()) return;
        if (profileTab != null && profileTab.handleBack()) return;
        if (currentTab != 0) {
            goTab(0);
            return;
        }
        if (System.currentTimeMillis() - lastBackMs < 2000) {
            super.onBackPressed();
        } else {
            lastBackMs = System.currentTimeMillis();
            toast("অ্যাপ বন্ধ করতে আবার ব্যাক চাপুন", "info");
        }
    }
}
