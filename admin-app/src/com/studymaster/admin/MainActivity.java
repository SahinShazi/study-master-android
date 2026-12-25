package com.studymaster.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.studymaster.admin.data.AdminFirebaseApi;
import com.studymaster.admin.data.AdminModels;
import com.studymaster.admin.ui.AdminRoutineEditor;
import com.studymaster.admin.ui.Fonts;
import com.studymaster.admin.ui.Icons;
import com.studymaster.admin.ui.ThemeManager;
import com.studymaster.admin.ui.UiHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private AdminFirebaseApi api;
    private ThemeManager tm;
    private final Handler main = new Handler(Looper.getMainLooper());

    private List<AdminModels.UserRecord> users = new ArrayList<>();
    private List<AdminModels.AdminAccount> admins = new ArrayList<>();
    private AdminModels.AppConfig appConfig = new AdminModels.AppConfig();
    private JSONObject curriculumJson = null;

    private int currentTab = 0;
    private String userFilter = "all";
    private String userQuery = "";
    private String currClassFilter = "all";
    private String currQuery = "";

    private FrameLayout rootFrame;
    private LinearLayout shell;
    private LinearLayout header;
    private LinearLayout contentHost;
    private LinearLayout navBar;
    private LinearLayout toastBanner;
    private TextView toastText;
    private Runnable hideToast;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        api = new AdminFirebaseApi(this);
        tm = new ThemeManager(api.getTheme());
        loadBundledCurriculum();

        if (!api.isLoggedIn()) {
            showLoginScreen();
        } else {
            initMainUI();
            refreshCloudData();
        }
    }

    private void loadBundledCurriculum() {
        try (InputStream is = getAssets().open("curriculum/nctb_curriculum.json");
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = is.read(buf)) != -1) bos.write(buf, 0, r);
            curriculumJson = new JSONObject(new String(bos.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // LOGIN SCREEN
    // =========================================================================
    private void showLoginScreen() {
        tm.applySystemBars(this);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(tm.bg2);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout outer = UiHelper.vBox(this);
        outer.setGravity(Gravity.CENTER);
        outer.setPadding(UiHelper.dp(this, 22), UiHelper.dp(this, 24), UiHelper.dp(this, 22), UiHelper.dp(this, 24));

        LinearLayout card = UiHelper.card(this, tm, 22);
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        int avSize = UiHelper.dp(this, 78);
        FrameLayout avRing = new FrameLayout(this);
        avRing.setBackground(tm.circle(tm.surface, tm.brand, UiHelper.dp(this, 3)));
        ImageView av = new ImageView(this);
        Bitmap ab = UiHelper.loadAssetBitmap(this, "images/author.jpg");
        if (ab != null) av.setImageBitmap(UiHelper.toCircularBitmap(ab, avSize));
        avRing.addView(av, new FrameLayout.LayoutParams(UiHelper.dp(this, 72), UiHelper.dp(this, 72), Gravity.CENTER));
        card.addView(avRing, UiHelper.lp(avSize, avSize));
        card.addView(UiHelper.spacer(this, 12));

        TextView title = UiHelper.text(this, "Study Master Admin", 20, tm.txt, Fonts.bold(this));
        title.setGravity(Gravity.CENTER);
        card.addView(title, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView sub = UiHelper.text(this, "সম্পূর্ণ অ্যাপ কন্ট্রোল প্যানেল • শুধু অ্যাডমিনদের জন্য", 11.5f, tm.brand, Fonts.semi(this));
        sub.setGravity(Gravity.CENTER);
        card.addView(sub, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(UiHelper.spacer(this, 18));

        EditText emailIn = input("অ্যাডমিন ইমেইল", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText passIn = input("পাসওয়ার্ড", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        card.addView(emailIn);
        card.addView(UiHelper.spacer(this, 10));
        card.addView(passIn);
        card.addView(UiHelper.spacer(this, 16));

        TextView status = UiHelper.text(this, "", 11.5f, tm.rose, Fonts.med(this));
        status.setGravity(Gravity.CENTER);
        status.setVisibility(View.GONE);
        card.addView(status, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(UiHelper.spacer(this, 6));

        TextView loginBtn = UiHelper.text(this, "অ্যাডমিন লগইন", 14, Color.WHITE, Fonts.bold(this));
        loginBtn.setGravity(Gravity.CENTER);
        loginBtn.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(this, 12)));
        loginBtn.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 13), UiHelper.dp(this, 16), UiHelper.dp(this, 13));
        loginBtn.setOnClickListener(v -> {
            String em = emailIn.getText().toString().trim();
            String pw = passIn.getText().toString();
            if (em.isEmpty() || pw.isEmpty()) {
                status.setText("ইমেইল ও পাসওয়ার্ড লিখুন");
                status.setVisibility(View.VISIBLE);
                return;
            }
            loginBtn.setEnabled(false);
            loginBtn.setText("যাচাই হচ্ছে...");
            status.setVisibility(View.GONE);
            api.loginAdmin(em, pw, new AdminFirebaseApi.Callback<AdminModels.AdminAccount>() {
                @Override public void onSuccess(AdminModels.AdminAccount acc) {
                    UiHelper.buzz(MainActivity.this, 12);
                    initMainUI();
                    refreshCloudData();
                    toast("স্বাগতম " + acc.name + "!");
                }
                @Override public void onError(String message) {
                    loginBtn.setEnabled(true);
                    loginBtn.setText("অ্যাডমিন লগইন");
                    status.setText(message);
                    status.setVisibility(View.VISIBLE);
                }
            });
        });
        card.addView(loginBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(UiHelper.spacer(this, 12));

        TextView hint = UiHelper.text(this, "লগইনের পর সেটিংস থেকে ইমেইল, পাসওয়ার্ড ও নতুন অ্যাডমিন যুক্ত করতে পারবেন।", 10.8f, tm.txt3, Fonts.reg(this));
        hint.setGravity(Gravity.CENTER);
        card.addView(hint, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        outer.addView(card, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        sv.addView(outer);
        frame.addView(sv);
        setContentView(frame);
    }

    // =========================================================================
    // MAIN ADMIN UI
    // =========================================================================
    private void initMainUI() {
        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(tm.bg2);

        shell = UiHelper.vBox(this);
        rootFrame.addView(shell, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        header = UiHelper.hBox(this);
        shell.addView(header);
        View hd = UiHelper.divider(this, tm.line); hd.setTag("hd");
        shell.addView(hd);

        contentHost = UiHelper.vBox(this);
        shell.addView(contentHost, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        View nd = UiHelper.divider(this, tm.line); nd.setTag("nd");
        FrameLayout.LayoutParams ndlp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 1), Gravity.BOTTOM);
        ndlp.bottomMargin = UiHelper.dp(this, 68);
        rootFrame.addView(nd, ndlp);

        navBar = UiHelper.hBox(this);
        rootFrame.addView(navBar, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 68), Gravity.BOTTOM));

        toastBanner = UiHelper.hBox(this);
        toastBanner.setElevation(UiHelper.dp(this, 10));
        toastBanner.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 10), UiHelper.dp(this, 16), UiHelper.dp(this, 10));
        toastText = UiHelper.text(this, "", 12.2f, tm.txt, Fonts.bold(this));
        toastBanner.addView(toastText);
        toastBanner.setVisibility(View.GONE);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        tlp.bottomMargin = UiHelper.dp(this, 80);
        rootFrame.addView(toastBanner, tlp);

        setContentView(rootFrame);
        paintChrome();
        renderCurrentTab();
    }

    private void paintChrome() {
        tm.applySystemBars(this);
        rootFrame.setBackgroundColor(tm.bg2);
        View hd = shell.findViewWithTag("hd"); if (hd != null) hd.setBackgroundColor(tm.line);
        View nd = rootFrame.findViewWithTag("nd"); if (nd != null) nd.setBackgroundColor(tm.line);

        header.removeAllViews();
        header.setBackgroundColor(tm.isDark ? tm.bg2 : tm.surface);
        header.setElevation(tm.isDark ? 0 : UiHelper.dp(this, 2));
        header.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 12), UiHelper.dp(this, 14), UiHelper.dp(this, 12));

        FrameLayout logoBox = new FrameLayout(this);
        logoBox.setBackground(tm.gradientBtn(Color.parseColor("#12664f"), Color.parseColor("#287986"), UiHelper.dp(this, 10)));
        TextView lg = Icons.view(this, "user-shield", 16, Color.WHITE);
        logoBox.addView(lg, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        header.addView(logoBox, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        header.addView(UiHelper.hSpacer(this, 10));

        LinearLayout tCol = UiHelper.vBox(this);
        tCol.addView(UiHelper.text(this, "SM Admin Panel", 15.5f, tm.txt, Fonts.bold(this)));
        tCol.addView(UiHelper.text(this, api.getSessionEmail(), 10.5f, tm.brand, Fonts.semi(this)));
        header.addView(tCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView refBtn = Icons.view(this, "arrows-rotate", 13.5f, tm.brand);
        refBtn.setBackground(tm.roundBorder(tm.brandSoft, ThemeManager.withAlpha(tm.brand, 120), UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        refBtn.setOnClickListener(v -> { UiHelper.buzz(this, 8); refreshCloudData(); toast("রিফ্রেশ হচ্ছে..."); });
        header.addView(refBtn, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        header.addView(UiHelper.hSpacer(this, 7));

        TextView thBtn = Icons.view(this, tm.isDark ? "moon" : "sun", 14, tm.txt);
        thBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        thBtn.setOnClickListener(v -> {
            String next = tm.isDark ? "light" : "dark";
            api.setTheme(next);
            tm.apply(next);
            UiHelper.buzz(this, 8);
            paintChrome();
            renderCurrentTab();
        });
        header.addView(thBtn, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));

        toastBanner.setBackground(tm.roundBorder(tm.surface, tm.brand, UiHelper.dp(this, 1), UiHelper.dp(this, 99)));
        toastText.setTextColor(tm.txt);

        navBar.removeAllViews();
        navBar.setBackgroundColor(tm.surface);
        navBar.setElevation(tm.isDark ? 0 : UiHelper.dp(this, 6));
        navBar.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 6), UiHelper.dp(this, 6), UiHelper.dp(this, 6));
        String[][] defs = {
            { "chart-pie", "ড্যাশবোর্ড" },
            { "user-tie",  "ইউজার" },
            { "sliders",   "কন্ট্রোল" },
            { "layer-group", "সিলেবাস ও অ্যাডমিন" }
        };
        for (int i = 0; i < defs.length; i++) {
            final int idx = i;
            boolean on = i == currentTab;
            LinearLayout item = UiHelper.vBox(this);
            item.setGravity(Gravity.CENTER);
            if (on) item.setBackground(tm.round(tm.brandSoft, UiHelper.dp(this, 12)));
            TextView ic = Icons.view(this, defs[i][0], 15.5f, on ? tm.brand : tm.txt3);
            ic.setGravity(Gravity.CENTER);
            item.addView(ic, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            item.addView(UiHelper.spacer(this, 3));
            TextView lb = UiHelper.text(this, defs[i][1], 10f, on ? tm.brand : tm.txt3, on ? Fonts.bold(this) : Fonts.med(this));
            lb.setGravity(Gravity.CENTER);
            lb.setSingleLine(true);
            item.addView(lb, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            item.setOnClickListener(v -> { currentTab = idx; UiHelper.buzz(this, 6); paintChrome(); renderCurrentTab(); });
            LinearLayout.LayoutParams ilp = UiHelper.lp(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
            ilp.leftMargin = UiHelper.dp(this, 2); ilp.rightMargin = UiHelper.dp(this, 2);
            navBar.addView(item, ilp);
        }
    }

    private void refreshCloudData() {
        api.fetchAllUsers(new AdminFirebaseApi.Callback<List<AdminModels.UserRecord>>() {
            @Override public void onSuccess(List<AdminModels.UserRecord> r) {
                users = r;
                if (currentTab == 0 || currentTab == 1) renderCurrentTab();
            }
            @Override public void onError(String m) { toast(m); }
        });
        api.fetchAppConfig(new AdminFirebaseApi.Callback<AdminModels.AppConfig>() {
            @Override public void onSuccess(AdminModels.AppConfig cfg) {
                appConfig = cfg;
                if (currentTab == 2 || currentTab == 3) renderCurrentTab();
            }
            @Override public void onError(String m) { toast(m); }
        });
        api.fetchAdmins(new AdminFirebaseApi.Callback<List<AdminModels.AdminAccount>>() {
            @Override public void onSuccess(List<AdminModels.AdminAccount> list) {
                admins = list;
                if (currentTab == 3) renderCurrentTab();
            }
            @Override public void onError(String m) {}
        });
        api.fetchCloudCurriculum(new AdminFirebaseApi.Callback<JSONObject>() {
            @Override public void onSuccess(JSONObject obj) {
                if (obj != null && obj.has("subjects")) {
                    curriculumJson = obj;
                    if (currentTab == 3) renderCurrentTab();
                }
            }
            @Override public void onError(String m) {}
        });
    }

    private void renderCurrentTab() {
        contentHost.removeAllViews();
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = UiHelper.vBox(this);
        int p = UiHelper.dp(this, 14);
        body.setPadding(p, UiHelper.dp(this, 12), p, UiHelper.dp(this, 96));

        if (currentTab == 0) renderDashboard(body);
        else if (currentTab == 1) renderUsers(body);
        else if (currentTab == 2) renderControls(body);
        else renderCurriculumAndAdmins(body);

        sv.addView(body);
        contentHost.addView(sv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
    }

    // =========================================================================
    // TAB 1: ANALYTICS DASHBOARD
    // =========================================================================
    private void renderDashboard(LinearLayout body) {
        int total = users.size(), activeToday = 0, banned = 0, customRt = 0;
        long totalSec = 0;
        int totalChDone = 0;
        Map<String, Integer> clsCount = new LinkedHashMap<>();
        clsCount.put("c6", 0); clsCount.put("c7", 0); clsCount.put("c8", 0);
        clsCount.put("ssc", 0); clsCount.put("hsc", 0);
        int gSci = 0, gHum = 0, gBus = 0;

        for (AdminModels.UserRecord u : users) {
            if (u.todayStudySeconds > 0) activeToday++;
            if (u.banned) banned++;
            if (u.hasCustomRoutine) customRt++;
            totalSec += u.totalStudySeconds;
            totalChDone += u.completedChapters;
            clsCount.put(u.classLevel, clsCount.getOrDefault(u.classLevel, 0) + 1);
            if ("humanities".equals(u.group)) gHum++;
            else if ("business".equals(u.group)) gBus++;
            else gSci++;
        }

        // Hero Banner
        LinearLayout hero = UiHelper.vBox(this);
        hero.setBackground(tm.heroBg(UiHelper.dp(this, 18)));
        hero.setPadding(UiHelper.dp(this, 18), UiHelper.dp(this, 16), UiHelper.dp(this, 18), UiHelper.dp(this, 16));
        hero.addView(UiHelper.text(this, "Study Master লাইভ কন্ট্রোল", 12, Color.argb(220, 255, 255, 255), Fonts.semi(this)));
        hero.addView(UiHelper.spacer(this, 4));
        hero.addView(UiHelper.text(this, AdminModels.bn(total) + " জন নিবন্ধিত শিক্ষার্থী", 22, Color.WHITE, Fonts.bold(this)));
        hero.addView(UiHelper.text(this,
            "আজ অ্যাক্টিভ: " + AdminModels.bn(activeToday) + " • কাস্টম রুটিন: " + AdminModels.bn(customRt) + " • স্থগিত: " + AdminModels.bn(banned),
            11.8f, Color.argb(230, 255, 255, 255), Fonts.med(this)));
        body.addView(hero);
        body.addView(UiHelper.spacer(this, 12));

        // 2x2 KPIs
        LinearLayout r1 = UiHelper.hBox(this);
        r1.addView(kpi("clock", "মোট পড়ার সময়", AdminModels.bn(String.format(Locale.US, "%.1f", totalSec / 3600.0)) + " ঘণ্টা", tm.brand), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        r1.addView(UiHelper.hSpacer(this, 9));
        r1.addView(kpi("circle-check", "সম্পন্ন অধ্যায়", AdminModels.bn(totalChDone) + " টি", tm.blue), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(r1);
        body.addView(UiHelper.spacer(this, 9));

        LinearLayout r2 = UiHelper.hBox(this);
        r2.addView(kpi("bell", "নোটিশ ব্যানার", appConfig.annActive ? "চালু" : "বন্ধ", appConfig.annActive ? tm.amber : tm.txt3), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        r2.addView(UiHelper.hSpacer(this, 9));
        r2.addView(kpi("shield-halved", "মেইনটেনেন্স", appConfig.maintActive ? "চালু" : "স্বাভাবিক", appConfig.maintActive ? tm.rose : tm.brand), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(r2);
        body.addView(UiHelper.spacer(this, 12));

        // Class Breakdown
        LinearLayout cCard = UiHelper.card(this, tm, 14);
        cCard.addView(UiHelper.text(this, "শ্রেণি ও বিভাগ অনুযায়ী শিক্ষার্থী", 13.5f, tm.txt, Fonts.bold(this)));
        cCard.addView(UiHelper.spacer(this, 8));
        String[][] clDefs = { {"c6","ষষ্ঠ শ্রেণি"}, {"c7","সপ্তম শ্রেণি"}, {"c8","অষ্টম শ্রেণি"}, {"ssc","নবম-দশম (SSC)"}, {"hsc","একাদশ-দ্বাদশ (HSC)"} };
        for (String[] cd : clDefs) {
            int cnt = clsCount.getOrDefault(cd[0], 0);
            int pct = total > 0 ? Math.round(cnt * 100f / total) : 0;
            LinearLayout row = UiHelper.hBox(this);
            row.setPadding(0, UiHelper.dp(this, 5), 0, UiHelper.dp(this, 5));
            row.addView(UiHelper.text(this, cd[1], 12, tm.txt, Fonts.med(this)), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            int bw = UiHelper.dp(this, 80);
            FrameLayout tr = new FrameLayout(this); tr.setBackground(tm.round(tm.surface2, UiHelper.dp(this, 99)));
            View fl = new View(this); fl.setBackground(tm.round(tm.brand, UiHelper.dp(this, 99)));
            tr.addView(fl, new FrameLayout.LayoutParams(Math.round(bw * pct / 100f), UiHelper.dp(this, 6)));
            row.addView(tr, UiHelper.lp(bw, UiHelper.dp(this, 6)));
            row.addView(UiHelper.hSpacer(this, 8));
            row.addView(UiHelper.text(this, AdminModels.bn(cnt) + " জন", 11.5f, tm.txt2, Fonts.bold(this)));
            cCard.addView(row);
        }
        cCard.addView(UiHelper.spacer(this, 6));
        cCard.addView(UiHelper.text(this, "বিভাগ: বিজ্ঞান " + AdminModels.bn(gSci) + " • মানবিক " + AdminModels.bn(gHum) + " • ব্যবসায় শিক্ষা " + AdminModels.bn(gBus), 11, tm.txt2, Fonts.semi(this)));
        body.addView(cCard);
        body.addView(UiHelper.spacer(this, 12));

        // Top Streak Leaderboard
        LinearLayout topCard = UiHelper.card(this, tm, 14);
        topCard.addView(UiHelper.text(this, "টপ স্ট্রিক শিক্ষার্থী", 13.5f, tm.txt, Fonts.bold(this)));
        topCard.addView(UiHelper.spacer(this, 8));
        List<AdminModels.UserRecord> sorted = new ArrayList<>(users);
        sorted.sort((a, b) -> Integer.compare(b.streak, a.streak));
        int show = Math.min(5, sorted.size());
        if (show == 0) topCard.addView(UiHelper.text(this, "এখনো কোনো ইউজার ডেটা লোড হয়নি।", 12, tm.txt3, Fonts.reg(this)));
        for (int i = 0; i < show; i++) {
            AdminModels.UserRecord u = sorted.get(i);
            LinearLayout row = UiHelper.hBox(this);
            row.setBackground(tm.round(tm.surface2, UiHelper.dp(this, 10)));
            row.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8));
            row.addView(UiHelper.text(this, AdminModels.bn(i + 1) + ".", 12, tm.amber, Fonts.bold(this)));
            row.addView(UiHelper.hSpacer(this, 8));
            LinearLayout inf = UiHelper.vBox(this);
            inf.addView(UiHelper.text(this, u.fullName, 12.5f, tm.txt, Fonts.bold(this)));
            inf.addView(UiHelper.text(this, u.classLevel.toUpperCase() + " • " + AdminModels.bn(u.completedChapters) + " অধ্যায়", 10.5f, tm.txt2, Fonts.reg(this)));
            row.addView(inf, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            row.addView(UiHelper.text(this, "🔥 " + AdminModels.bn(u.streak) + " দিন", 11.5f, tm.amber, Fonts.bold(this)));
            row.setOnClickListener(v -> showUserDetail(u));
            topCard.addView(row);
            if (i < show - 1) topCard.addView(UiHelper.spacer(this, 6));
        }
        body.addView(topCard);
    }

    // =========================================================================
    // TAB 2: USERS MANAGEMENT (Search, Filter, Profile, Routine, Suspend, Reset, Delete)
    // =========================================================================
    private void renderUsers(LinearLayout body) {
        EditText search = input("নাম, ইমেইল, কলেজ বা রোল দিয়ে খুঁজুন...", userQuery, InputType.TYPE_CLASS_TEXT);
        body.addView(search);
        body.addView(UiHelper.spacer(this, 9));

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = UiHelper.hBox(this);
        String[][] fDefs = { {"all","সবগুলো"}, {"school","৬ষ্ঠ–৮ম"}, {"ssc","SSC"}, {"hsc","HSC"}, {"routine","কাস্টম রুটিন"}, {"banned","স্থগিত"} };
        for (int i = 0; i < fDefs.length; i++) {
            final String fk = fDefs[i][0];
            boolean on = fk.equals(userFilter);
            TextView ch = UiHelper.text(this, fDefs[i][1], 11.5f, on ? Color.WHITE : tm.txt2, Fonts.bold(this));
            ch.setBackground(on ? tm.round(tm.brand, UiHelper.dp(this, 99))
                : tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 99)));
            ch.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 6), UiHelper.dp(this, 12), UiHelper.dp(this, 6));
            ch.setOnClickListener(v -> { userFilter = fk; renderCurrentTab(); });
            chips.addView(ch);
            if (i < fDefs.length - 1) chips.addView(UiHelper.hSpacer(this, 6));
        }
        hsv.addView(chips);
        body.addView(hsv);
        body.addView(UiHelper.spacer(this, 10));

        LinearLayout listBox = UiHelper.vBox(this);
        body.addView(listBox);

        Runnable paintList = () -> {
            listBox.removeAllViews();
            String q = userQuery.trim().toLowerCase();
            int count = 0;
            for (AdminModels.UserRecord u : users) {
                boolean ok = true;
                if ("school".equals(userFilter)) ok = u.classLevel.startsWith("c");
                else if ("ssc".equals(userFilter)) ok = "ssc".equals(u.classLevel);
                else if ("hsc".equals(userFilter)) ok = "hsc".equals(u.classLevel);
                else if ("routine".equals(userFilter)) ok = u.hasCustomRoutine;
                else if ("banned".equals(userFilter)) ok = u.banned;
                if (ok && !q.isEmpty()) {
                    String hay = (u.fullName + " " + u.email + " " + u.college + " " + u.roll + " " + u.reg).toLowerCase();
                    ok = hay.contains(q);
                }
                if (!ok) continue;
                count++;
                LinearLayout c = UiHelper.card(this, tm, 12);
                LinearLayout row = UiHelper.hBox(this);
                TextView badge = UiHelper.text(this, u.classLevel.toUpperCase(), 10.5f, u.banned ? tm.rose : tm.brand, Fonts.bold(this));
                badge.setGravity(Gravity.CENTER);
                badge.setBackground(tm.round(u.banned ? ThemeManager.withAlpha(tm.rose, 26) : tm.brandSoft, UiHelper.dp(this, 9)));
                row.addView(badge, UiHelper.lp(UiHelper.dp(this, 44), UiHelper.dp(this, 36)));
                row.addView(UiHelper.hSpacer(this, 10));

                LinearLayout inf = UiHelper.vBox(this);
                inf.addView(UiHelper.text(this, u.fullName + (u.banned ? " (স্থগিত)" : ""), 13, u.banned ? tm.rose : tm.txt, Fonts.bold(this)));
                inf.addView(UiHelper.text(this, (u.email.isEmpty() ? u.uid : u.email), 10.8f, tm.txt2, Fonts.reg(this)));
                inf.addView(UiHelper.text(this,
                    AdminModels.bn(u.completedChapters) + " অধ্যায় • "
                        + AdminModels.bn(String.format(Locale.US, "%.1f", u.totalStudySeconds / 3600.0)) + "h • 🔥" + AdminModels.bn(u.streak)
                        + (u.hasCustomRoutine ? " • 📅 কাস্টম রুটিন" : ""),
                    10.5f, tm.brand, Fonts.semi(this)));
                row.addView(inf, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                row.addView(Icons.view(this, "chevron-right", 11, tm.txt3));
                c.addView(row);
                c.setOnClickListener(v -> showUserDetail(u));
                listBox.addView(c);
                listBox.addView(UiHelper.spacer(this, 8));
            }
            if (count == 0) {
                TextView emp = UiHelper.text(this, "কোনো শিক্ষার্থী পাওয়া যায়নি।", 12.5f, tm.txt3, Fonts.med(this));
                emp.setGravity(Gravity.CENTER);
                emp.setPadding(0, UiHelper.dp(this, 24), 0, UiHelper.dp(this, 24));
                listBox.addView(emp, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            }
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { userQuery = s.toString(); paintList.run(); }
        });
        paintList.run();
    }

    private void showUserDetail(AdminModels.UserRecord u) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        LinearLayout outer = UiHelper.vBox(this);
        int m = UiHelper.dp(this, 14); outer.setPadding(m, m, m, m);
        LinearLayout card = UiHelper.card(this, tm, 18);

        LinearLayout h = UiHelper.hBox(this);
        h.addView(UiHelper.text(this, u.fullName, 16, tm.txt, Fonts.bold(this)), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView x = Icons.view(this, "xmark", 13, tm.txt2);
        x.setBackground(tm.round(tm.surface2, UiHelper.dp(this, 8)));
        x.setOnClickListener(v -> d.dismiss());
        h.addView(x, UiHelper.lp(UiHelper.dp(this, 30), UiHelper.dp(this, 30)));
        card.addView(h);
        card.addView(UiHelper.text(this, u.email + " • " + u.college, 11.5f, tm.txt2, Fonts.reg(this)));
        card.addView(UiHelper.spacer(this, 10));

        LinearLayout box = UiHelper.vBox(this);
        box.setBackground(tm.round(tm.surface2, UiHelper.dp(this, 11)));
        box.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
        box.addView(UiHelper.text(this, "শ্রেণি: " + u.classLevel.toUpperCase() + " (" + u.group + ") • বোর্ড: " + u.board, 11.8f, tm.txt, Fonts.semi(this)));
        box.addView(UiHelper.text(this, "রোল: " + u.roll + " • রেজি: " + u.reg + " • ব্যাচ: " + u.batch, 11.5f, tm.txt2, Fonts.reg(this)));
        box.addView(UiHelper.text(this, "অধ্যায় সম্পন্ন: " + AdminModels.bn(u.completedChapters) + " • স্টেপ: " + AdminModels.bn(u.completedSteps) + " • মোট পড়া: " + AdminModels.bn(String.format(Locale.US, "%.1f", u.totalStudySeconds / 3600.0)) + "h", 11.5f, tm.brand, Fonts.bold(this)));
        box.addView(UiHelper.text(this, "কাস্টম রুটিন: " + (u.hasCustomRoutine ? "আছে (" + AdminModels.bn(u.routine.totalPeriods()) + "টি পিরিয়ড)" : "ডিফল্ট ব্যবহার করছে"), 11.5f, tm.amber, Fonts.semi(this)));
        card.addView(box);
        card.addView(UiHelper.spacer(this, 12));

        // Edit User Profile
        card.addView(actionBtn("user-pen", "প্রোফাইল তথ্য এডিট করুন", tm.txt, tm.surface2, tm.line, () -> {
            d.dismiss();
            showEditUserDialog(u);
        }));
        card.addView(UiHelper.spacer(this, 8));

        // View / Edit User's Routine!
        card.addView(actionBtn("calendar-day", "ইউজারের রুটিন দেখুন / এডিট করুন", Color.WHITE, tm.brand, tm.brand, () -> {
            d.dismiss();
            new AdminRoutineEditor(this, tm, new AdminRoutineEditor.Listener() {
                @Override public void onSave(AdminModels.RoutineData updated) {
                    api.saveUserRoutine(u.uid, updated, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) { toast("ইউজারের রুটিন আপডেট হয়েছে!"); refreshCloudData(); }
                        @Override public void onError(String m) { toast(m); }
                    });
                }
                @Override public void onClear() {
                    api.deleteUserRoutine(u.uid, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) { toast("ইউজারের রুটিন ডিফল্টে রিসেট হয়েছে!"); refreshCloudData(); }
                        @Override public void onError(String m) { toast(m); }
                    });
                }
            }).show(u.routine, u.fullName + " - রুটিন", "ডিফল্ট করুন");
        }));
        card.addView(UiHelper.spacer(this, 8));

        // Send Password Reset Email (Firebase Auth hashes passwords and never exposes plaintext)
        if (u.email != null && !u.email.isEmpty()) {
            card.addView(actionBtn("key", "পাসওয়ার্ড রিসেট ইমেইল পাঠান", tm.blue,
                ThemeManager.withAlpha(tm.blue, 22), tm.blue, () -> {
                    api.sendPasswordResetEmail(u.email, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) {
                            toast("রিসেট লিংক পাঠানো হয়েছে: " + u.email);
                        }
                        @Override public void onError(String m) { toast(m); }
                    });
                }));
            card.addView(UiHelper.spacer(this, 8));
        }

        // Suspend / Unblock
        card.addView(actionBtn("ban", u.banned ? "অ্যাকাউন্ট আনব্লক করুন" : "অ্যাকাউন্ট স্থগিত (ব্লক) করুন",
            u.banned ? tm.brand : tm.amber, tm.surface2, u.banned ? tm.brand : tm.amber, () -> {
                boolean next = !u.banned;
                api.setUserBanned(u.uid, next, new AdminFirebaseApi.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean ok) {
                        u.banned = next; d.dismiss();
                        toast(next ? "অ্যাকাউন্ট স্থগিত করা হয়েছে" : "অ্যাকাউন্ট আনব্লক করা হয়েছে");
                        renderCurrentTab();
                    }
                    @Override public void onError(String m) { toast(m); }
                });
            }));
        card.addView(UiHelper.spacer(this, 8));

        // Reset progress
        card.addView(actionBtn("rotate-left", "ইউজারের প্রগ্রেস রিসেট", tm.amber,
            ThemeManager.withAlpha(tm.amber, 20), tm.amber, () ->
            new AlertDialog.Builder(this)
                .setTitle("প্রগ্রেস রিসেট নিশ্চিত করুন")
                .setMessage(u.fullName + "-এর সব প্রগ্রেস ও স্টাডি লগ মুছে যাবে!")
                .setPositiveButton("হ্যাঁ, রিসেট", (dlg, w) -> api.resetUserProgress(u.uid, new AdminFirebaseApi.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean ok) { d.dismiss(); toast("প্রগ্রেস রিসেট সম্পন্ন"); refreshCloudData(); }
                    @Override public void onError(String m) { toast(m); }
                })).setNegativeButton("বাতিল", null).show()));
        card.addView(UiHelper.spacer(this, 8));

        // Delete User
        card.addView(actionBtn("trash-can", "ইউজার সম্পূর্ণ ডিলিট করুন", tm.rose,
            ThemeManager.withAlpha(tm.rose, 22), tm.rose, () ->
            new AlertDialog.Builder(this)
                .setTitle("সতর্কতা: সম্পূর্ণ ডিলিট!")
                .setMessage(u.fullName + "-এর সব ডেটা ক্লাউড থেকে স্থায়ীভাবে মুছে যাবে।")
                .setPositiveButton("ডিলিট", (dlg, w) -> api.deleteUserCompletely(u.uid, new AdminFirebaseApi.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean ok) { d.dismiss(); toast("ইউজার ডিলিট করা হয়েছে"); refreshCloudData(); }
                    @Override public void onError(String m) { toast(m); }
                })).setNegativeButton("বাতিল", null).show()));

        outer.addView(card);
        d.setContentView(outer);
        if (d.getWindow() != null) d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        d.show();
    }

    private void showEditUserDialog(AdminModels.UserRecord u) {
        LinearLayout f = UiHelper.vBox(this);
        int p = UiHelper.dp(this, 16); f.setPadding(p, p, p, UiHelper.dp(this, 6));
        EditText nm = input("নাম", u.fullName, InputType.TYPE_CLASS_TEXT);
        EditText col = input("কলেজ/স্কুল", u.college, InputType.TYPE_CLASS_TEXT);
        EditText rl = input("রোল", u.roll, InputType.TYPE_CLASS_TEXT);
        EditText rg = input("রেজিস্ট্রেশন", u.reg, InputType.TYPE_CLASS_TEXT);
        EditText bt = input("ব্যাচ", u.batch, InputType.TYPE_CLASS_TEXT);
        f.addView(nm); f.addView(UiHelper.spacer(this, 8));
        f.addView(col); f.addView(UiHelper.spacer(this, 8));
        f.addView(rl); f.addView(UiHelper.spacer(this, 8));
        f.addView(rg); f.addView(UiHelper.spacer(this, 8));
        f.addView(bt);
        new AlertDialog.Builder(this)
            .setTitle("ইউজার প্রোফাইল এডিট")
            .setView(f)
            .setPositiveButton("সেভ করুন", (dlg, w) -> {
                try {
                    JSONObject patch = new JSONObject();
                    patch.put("fullName", nm.getText().toString().trim());
                    patch.put("college", col.getText().toString().trim());
                    patch.put("roll", rl.getText().toString().trim());
                    patch.put("reg", rg.getText().toString().trim());
                    patch.put("batch", bt.getText().toString().trim());
                    api.updateUserProfile(u.uid, patch, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) { toast("প্রোফাইল আপডেট হয়েছে!"); refreshCloudData(); }
                        @Override public void onError(String m) { toast(m); }
                    });
                } catch (Exception ignored) {}
            })
            .setNegativeButton("বাতিল", null)
            .show();
    }

    // =========================================================================
    // TAB 3: LIVE APP CONTROL (Notice, Update, Maintenance, Flags, Global Default Routine)
    // =========================================================================
    private void renderControls(LinearLayout body) {
        AdminModels.AppConfig c = appConfig;

        // 1. Live Announcement
        LinearLayout annCard = UiHelper.card(this, tm, 14);
        annCard.addView(UiHelper.text(this, "লাইভ নোটিশ / ঘোষণা ব্যানার", 14, tm.txt, Fonts.bold(this)));
        annCard.addView(UiHelper.spacer(this, 8));
        Switch annSw = makeSwitch("নোটিশ ব্যানার চালু রাখুন", c.annActive);
        EditText annTitle = input("শিরোনাম", c.annTitle, InputType.TYPE_CLASS_TEXT);
        EditText annMsg = input("বার্তা লিখুন...", c.annMessage, InputType.TYPE_CLASS_TEXT);
        EditText annUrl = input("ক্লিকেবল লিংক (ঐচ্ছিক https://...)", c.annActionUrl, InputType.TYPE_TEXT_VARIATION_URI);
        CheckBox rePush = new CheckBox(this);
        rePush.setText("নতুন আইডি দিয়ে সবার ফোনে আবার দেখান"); rePush.setTextColor(tm.txt);
        annCard.addView(annSw); annCard.addView(UiHelper.spacer(this, 8));
        annCard.addView(annTitle); annCard.addView(UiHelper.spacer(this, 8));
        annCard.addView(annMsg); annCard.addView(UiHelper.spacer(this, 8));
        annCard.addView(annUrl); annCard.addView(UiHelper.spacer(this, 6));
        annCard.addView(rePush);
        body.addView(annCard);
        body.addView(UiHelper.spacer(this, 12));

        // 2. App Update Push
        LinearLayout upCard = UiHelper.card(this, tm, 14);
        upCard.addView(UiHelper.text(this, "অ্যাপ আপডেট পুশ (Remote Update)", 14, tm.txt, Fonts.bold(this)));
        upCard.addView(UiHelper.spacer(this, 8));
        EditText upCode = input("সর্বশেষ ভার্সন কোড (ইউজার অ্যাপ এখন ৮ — ৯ দিলে আপডেট যাবে)", String.valueOf(c.updateCode), InputType.TYPE_CLASS_NUMBER);
        EditText upName = input("ভার্সন নাম (যেমন: 2.4.0)", c.updateName, InputType.TYPE_CLASS_TEXT);
        EditText upMsg = input("আপডেট মেসেজ", c.updateMessage, InputType.TYPE_CLASS_TEXT);
        EditText upUrl = input("APK ডাউনলোড লিংক (https://...)", c.updateUrl, InputType.TYPE_TEXT_VARIATION_URI);
        Switch upForce = makeSwitch("Force Update (বাধ্যতামূলক আপডেট)", c.updateForce);
        upCard.addView(upCode); upCard.addView(UiHelper.spacer(this, 8));
        upCard.addView(upName); upCard.addView(UiHelper.spacer(this, 8));
        upCard.addView(upMsg); upCard.addView(UiHelper.spacer(this, 8));
        upCard.addView(upUrl); upCard.addView(UiHelper.spacer(this, 6));
        upCard.addView(upForce);
        body.addView(upCard);
        body.addView(UiHelper.spacer(this, 12));

        // 3. Maintenance Mode
        LinearLayout mnCard = UiHelper.card(this, tm, 14);
        mnCard.addView(UiHelper.text(this, "মেইনটেনেন্স মোড", 14, tm.txt, Fonts.bold(this)));
        mnCard.addView(UiHelper.spacer(this, 8));
        Switch mnSw = makeSwitch("অ্যাপ সাময়িক বন্ধ রাখুন", c.maintActive);
        EditText mnTitle = input("মেইনটেনেন্স শিরোনাম", c.maintTitle, InputType.TYPE_CLASS_TEXT);
        EditText mnMsg = input("মেইনটেনেন্স বার্তা", c.maintMessage, InputType.TYPE_CLASS_TEXT);
        mnCard.addView(mnSw); mnCard.addView(UiHelper.spacer(this, 8));
        mnCard.addView(mnTitle); mnCard.addView(UiHelper.spacer(this, 8));
        mnCard.addView(mnMsg);
        body.addView(mnCard);
        body.addView(UiHelper.spacer(this, 12));

        // 4. Branding & Feature Flags
        LinearLayout flCard = UiHelper.card(this, tm, 14);
        flCard.addView(UiHelper.text(this, "ব্র্যান্ডিং ও ফিচার কন্ট্রোল", 14, tm.txt, Fonts.bold(this)));
        flCard.addView(UiHelper.spacer(this, 8));
        EditText appNm = input("অ্যাপের নাম", c.appName, InputType.TYPE_CLASS_TEXT);
        EditText authNm = input("অথর নাম", c.authorName, InputType.TYPE_CLASS_TEXT);
        Switch fRt = makeSwitch("ক্লাস রুটিন ফিচার চালু", c.routineEnabled);
        Switch fTm = makeSwitch("টাইমার ফিচার চালু", c.timerEnabled);
        Switch fCl = makeSwitch("ক্লাউড সিঙ্ক চালু", c.cloudSyncEnabled);
        flCard.addView(appNm); flCard.addView(UiHelper.spacer(this, 8));
        flCard.addView(authNm); flCard.addView(UiHelper.spacer(this, 6));
        flCard.addView(fRt); flCard.addView(fTm); flCard.addView(fCl);
        body.addView(flCard);
        body.addView(UiHelper.spacer(this, 12));

        // 5. Global Default Routine Editor
        LinearLayout drCard = UiHelper.card(this, tm, 14);
        drCard.addView(UiHelper.text(this, "গ্লোবাল ডিফল্ট রুটিন", 14, tm.txt, Fonts.bold(this)));
        drCard.addView(UiHelper.text(this, "যে ইউজাররা নিজস্ব রুটিন সেট করেনি, তারা এই রুটিনটি দেখতে পাবে।", 11.5f, tm.txt2, Fonts.reg(this)));
        drCard.addView(UiHelper.spacer(this, 9));
        drCard.addView(actionBtn("calendar-day", "ডিফল্ট রুটিন এডিট করুন", tm.brand, tm.brandSoft, tm.brand, () ->
            new AdminRoutineEditor(this, tm, new AdminRoutineEditor.Listener() {
                @Override public void onSave(AdminModels.RoutineData updated) {
                    appConfig.defaultRoutine = updated;
                    api.saveAppConfig(appConfig, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) { toast("গ্লোবাল ডিফল্ট রুটিন প্রকাশিত!"); }
                        @Override public void onError(String m) { toast(m); }
                    });
                }
                @Override public void onClear() {
                    appConfig.defaultRoutine = null;
                    api.saveAppConfig(appConfig, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) { toast("অ্যাপের বিল্ট-ইন ডিফল্টে ফিরে গেছে"); }
                        @Override public void onError(String m) { toast(m); }
                    });
                }
            }).show(appConfig.defaultRoutine, "গ্লোবাল ডিফল্ট রুটিন", "বিল্ট-ইন রিসেট")));
        body.addView(drCard);
        body.addView(UiHelper.spacer(this, 14));

        // MASTER SAVE BUTTON
        TextView saveAll = UiHelper.text(this, "সব পরিবর্তন Firebase-এ পাবলিশ করুন", 14, Color.WHITE, Fonts.bold(this));
        saveAll.setGravity(Gravity.CENTER);
        saveAll.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(this, 13)));
        saveAll.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 13), UiHelper.dp(this, 16), UiHelper.dp(this, 13));
        saveAll.setOnClickListener(v -> {
            c.annActive = annSw.isChecked();
            c.annTitle = annTitle.getText().toString().trim();
            c.annMessage = annMsg.getText().toString().trim();
            c.annActionUrl = annUrl.getText().toString().trim();
            if (rePush.isChecked() || c.annId == null || c.annId.isEmpty()) c.annId = "ann_" + System.currentTimeMillis();
            try { c.updateCode = Integer.parseInt(upCode.getText().toString().trim()); } catch (Exception ignored) {}
            c.updateName = upName.getText().toString().trim();
            c.updateMessage = upMsg.getText().toString().trim();
            c.updateUrl = upUrl.getText().toString().trim();
            c.updateForce = upForce.isChecked();
            c.maintActive = mnSw.isChecked();
            c.maintTitle = mnTitle.getText().toString().trim();
            c.maintMessage = mnMsg.getText().toString().trim();
            c.appName = appNm.getText().toString().trim();
            c.authorName = authNm.getText().toString().trim();
            c.routineEnabled = fRt.isChecked();
            c.timerEnabled = fTm.isChecked();
            c.cloudSyncEnabled = fCl.isChecked();

            api.saveAppConfig(c, new AdminFirebaseApi.Callback<Boolean>() {
                @Override public void onSuccess(Boolean ok) { UiHelper.buzz(MainActivity.this, 15); toast("✅ লাইভ কনফিগারেশন আপডেট হয়েছে!"); }
                @Override public void onError(String m) { toast(m); }
            });
        });
        body.addView(saveAll, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    // =========================================================================
    // TAB 4: CURRICULUM MANAGER + MULTI-ADMIN ACCOUNTS
    // =========================================================================
    private void renderCurriculumAndAdmins(LinearLayout body) {
        // ---------- SECTION A: ADMIN ACCOUNTS ----------
        LinearLayout admCard = UiHelper.card(this, tm, 14);
        admCard.addView(UiHelper.text(this, "অ্যাডমিন অ্যাকাউন্ট ও অ্যাক্সেস", 14.5f, tm.txt, Fonts.bold(this)));
        admCard.addView(UiHelper.text(this, "নিজের ইমেইল/পাসওয়ার্ড আপডেট করুন অথবা নতুন অ্যাডমিন যুক্ত করুন।", 11.2f, tm.txt2, Fonts.reg(this)));
        admCard.addView(UiHelper.spacer(this, 10));

        for (AdminModels.AdminAccount a : admins) {
            LinearLayout row = UiHelper.hBox(this);
            row.setBackground(tm.round(tm.surface2, UiHelper.dp(this, 10)));
            row.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 9), UiHelper.dp(this, 6), UiHelper.dp(this, 9));
            row.addView(Icons.view(this, "user-shield", 14, "super".equals(a.role) ? tm.amber : tm.brand));
            row.addView(UiHelper.hSpacer(this, 9));
            LinearLayout inf = UiHelper.vBox(this);
            inf.addView(UiHelper.text(this, a.name + (a.key.equals(api.getSessionKey()) ? " (আপনি)" : ""), 12.5f, tm.txt, Fonts.bold(this)));
            inf.addView(UiHelper.text(this, a.email, 11, tm.txt2, Fonts.reg(this)));
            row.addView(inf, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

            TextView ed = Icons.view(this, "pencil", 12, tm.brand);
            ed.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 8), UiHelper.dp(this, 8), UiHelper.dp(this, 8));
            ed.setOnClickListener(v -> showAdminDialog(a));
            row.addView(ed);

            if (admins.size() > 1 && !a.key.equals(api.getSessionKey())) {
                TextView dl = Icons.view(this, "trash", 12, tm.rose);
                dl.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 8), UiHelper.dp(this, 8), UiHelper.dp(this, 8));
                dl.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("অ্যাডমিন সরান")
                    .setMessage(a.email + " কে অ্যাডমিন তালিকা থেকে সরাতে চান?")
                    .setPositiveButton("সরান", (dlg, w) -> api.deleteAdmin(a.key, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) { toast("অ্যাডমিন সরানো হয়েছে"); refreshCloudData(); }
                        @Override public void onError(String m) { toast(m); }
                    })).setNegativeButton("বাতিল", null).show());
                row.addView(dl);
            }
            admCard.addView(row);
            admCard.addView(UiHelper.spacer(this, 7));
        }

        LinearLayout aBtns = UiHelper.hBox(this);
        aBtns.addView(actionBtn("plus", "নতুন অ্যাডমিন", Color.WHITE, tm.brand, tm.brand, () -> showAdminDialog(null)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        aBtns.addView(UiHelper.hSpacer(this, 8));
        aBtns.addView(actionBtn("arrow-right-from-bracket", "লগআউট", tm.rose, ThemeManager.withAlpha(tm.rose, 20), tm.rose, () -> {
            api.logout(); showLoginScreen();
        }), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        admCard.addView(aBtns);
        body.addView(admCard);
        body.addView(UiHelper.spacer(this, 14));

        // ---------- SECTION B: CURRICULUM MANAGER ----------
        LinearLayout cCard = UiHelper.card(this, tm, 14);
        cCard.addView(UiHelper.text(this, "সিলেবাস ও অধ্যায় এডিটর (Live Cloud)", 14.5f, tm.txt, Fonts.bold(this)));
        JSONArray subjects = curriculumJson != null ? curriculumJson.optJSONArray("subjects") : null;
        int sCount = subjects != null ? subjects.length() : 0;
        int chCount = 0;
        if (subjects != null) {
            for (int i = 0; i < subjects.length(); i++) {
                JSONArray ca = subjects.optJSONObject(i).optJSONArray("chapters");
                if (ca != null) chCount += ca.length();
            }
        }
        cCard.addView(UiHelper.text(this,
            "মোট " + AdminModels.bn(sCount) + "টি বিষয় • " + AdminModels.bn(chCount) + "টি অধ্যায় • ভার্সন v" + AdminModels.bn(appConfig.curriculumVersion),
            11.5f, tm.brand, Fonts.bold(this)));
        cCard.addView(UiHelper.spacer(this, 9));

        LinearLayout pubBtn = actionBtn("cloud-arrow-up", "নতুন সিলেবাস ক্লাউডে পাবলিশ করুন", Color.WHITE, tm.brand, tm.brand, () -> {
            if (curriculumJson == null) return;
            int nextVer = appConfig.curriculumVersion + 1;
            api.publishCurriculum(curriculumJson, nextVer, new AdminFirebaseApi.Callback<Boolean>() {
                @Override public void onSuccess(Boolean ok) {
                    appConfig.curriculumVersion = nextVer;
                    toast("🎉 সিলেবাস v" + AdminModels.bn(nextVer) + " সব ইউজারের জন্য প্রকাশিত!");
                    renderCurrentTab();
                }
                @Override public void onError(String m) { toast(m); }
            });
        });
        cCard.addView(pubBtn);
        cCard.addView(UiHelper.spacer(this, 10));

        // Add New Subject button
        cCard.addView(actionBtn("plus", "নতুন বিষয় যোগ করুন", tm.brand, tm.brandSoft, tm.brand, this::showAddSubjectDialog));
        cCard.addView(UiHelper.spacer(this, 10));

        EditText cSearch = input("বিষয় খুঁজুন...", currQuery, InputType.TYPE_CLASS_TEXT);
        cCard.addView(cSearch);
        cCard.addView(UiHelper.spacer(this, 8));

        LinearLayout subListBox = UiHelper.vBox(this);
        cCard.addView(subListBox);
        body.addView(cCard);

        Runnable paintSubs = () -> {
            subListBox.removeAllViews();
            if (subjects == null) return;
            String q = currQuery.trim().toLowerCase();
            int shown = 0;
            for (int i = 0; i < subjects.length() && shown < 25; i++) {
                JSONObject s = subjects.optJSONObject(i);
                if (s == null) continue;
                String sname = s.optString("subject", "");
                if (!q.isEmpty() && !sname.toLowerCase().contains(q)) continue;
                shown++;
                JSONArray chs = s.optJSONArray("chapters");
                LinearLayout row = UiHelper.hBox(this);
                row.setBackground(tm.round(tm.surface2, UiHelper.dp(this, 10)));
                row.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 9), UiHelper.dp(this, 10), UiHelper.dp(this, 9));
                LinearLayout inf = UiHelper.vBox(this);
                inf.addView(UiHelper.text(this, sname, 12.2f, tm.txt, Fonts.bold(this)));
                inf.addView(UiHelper.text(this, AdminModels.bn(chs != null ? chs.length() : 0) + "টি অধ্যায় • " + s.optString("group", ""), 10.5f, tm.txt2, Fonts.reg(this)));
                row.addView(inf, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                row.addView(Icons.view(this, "pencil", 12, tm.brand));
                row.setOnClickListener(v -> showEditSubjectChapters(s));
                subListBox.addView(row);
                subListBox.addView(UiHelper.spacer(this, 6));
            }
            if (q.isEmpty() && subjects.length() > 25) {
                subListBox.addView(UiHelper.text(this, "আরও বিষয় দেখতে উপরে নাম লিখে খুঁজুন।", 10.8f, tm.txt3, Fonts.reg(this)));
            }
        };
        cSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { currQuery = s.toString(); paintSubs.run(); }
        });
        paintSubs.run();
    }

    private void showAdminDialog(AdminModels.AdminAccount existing) {
        LinearLayout f = UiHelper.vBox(this);
        int p = UiHelper.dp(this, 16); f.setPadding(p, p, p, UiHelper.dp(this, 6));
        EditText nm = input("অ্যাডমিনের নাম", existing != null ? existing.name : "", InputType.TYPE_CLASS_TEXT);
        EditText em = input("ইমেইল", existing != null ? existing.email : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText pw = input(existing != null ? "নতুন পাসওয়ার্ড (বদলাতে চাইলে)" : "পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        f.addView(nm); f.addView(UiHelper.spacer(this, 8));
        f.addView(em); f.addView(UiHelper.spacer(this, 8));
        f.addView(pw);

        new AlertDialog.Builder(this)
            .setTitle(existing != null ? "অ্যাডমিন আপডেট করুন" : "নতুন অ্যাডমিন যুক্ত করুন")
            .setView(f)
            .setPositiveButton("সেভ করুন", (dlg, w) -> {
                String name = nm.getText().toString().trim();
                String email = em.getText().toString().trim().toLowerCase();
                String pass = pw.getText().toString();
                if (email.isEmpty()) { toast("ইমেইল লিখুন"); return; }
                if (existing == null && pass.length() < 6) { toast("কমপক্ষে ৬ অক্ষরের পাসওয়ার্ড দিন"); return; }
                if (!pass.isEmpty() && pass.length() < 6) { toast("কমপক্ষে ৬ অক্ষরের পাসওয়ার্ড দিন"); return; }

                AdminModels.AdminAccount acc = new AdminModels.AdminAccount();
                acc.key = AdminModels.sanitizeKey(email);
                acc.name = name.isEmpty() ? "Admin" : name;
                acc.email = email;
                acc.role = existing != null ? existing.role : "admin";
                acc.createdAt = existing != null ? existing.createdAt : System.currentTimeMillis();
                acc.passwordHash = !pass.isEmpty() ? AdminFirebaseApi.sha256(pass) : (existing != null ? existing.passwordHash : "");

                api.upsertAdmin(acc, existing != null ? existing.key : null, new AdminFirebaseApi.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean ok) { toast("অ্যাডমিন সেভ হয়েছে!"); paintChrome(); refreshCloudData(); }
                    @Override public void onError(String m) { toast(m); paintChrome(); refreshCloudData(); }
                });
            })
            .setNegativeButton("বাতিল", null)
            .show();
    }

    private void showAddSubjectDialog() {
        LinearLayout f = UiHelper.vBox(this);
        int p = UiHelper.dp(this, 16); f.setPadding(p, p, p, UiHelper.dp(this, 6));
        EditText idIn = input("বিষয়ের আইডি (যেমন: hsc_stat1)", "", InputType.TYPE_CLASS_TEXT);
        EditText nameIn = input("বিষয়ের নাম (বাংলায়)", "", InputType.TYPE_CLASS_TEXT);
        EditText clsIn = input("শ্রেণি (c6, c7, c8, ssc, অথবা hsc)", "hsc", InputType.TYPE_CLASS_TEXT);
        EditText grpIn = input("গ্রুপ (common/science/humanities/business/optional)", "science", InputType.TYPE_CLASS_TEXT);
        f.addView(idIn); f.addView(UiHelper.spacer(this, 8));
        f.addView(nameIn); f.addView(UiHelper.spacer(this, 8));
        f.addView(clsIn); f.addView(UiHelper.spacer(this, 8));
        f.addView(grpIn);
        new AlertDialog.Builder(this)
            .setTitle("নতুন বিষয় যোগ করুন")
            .setView(f)
            .setPositiveButton("যোগ করুন", (dlg, w) -> {
                try {
                    String sid = idIn.getText().toString().trim();
                    String sname = nameIn.getText().toString().trim();
                    if (sid.isEmpty() || sname.isEmpty()) return;
                    JSONObject ns = new JSONObject();
                    ns.put("id", sid); ns.put("subject", sname); ns.put("icon", "book-open");
                    ns.put("group", grpIn.getText().toString().trim()); ns.put("defaultOn", false);
                    JSONArray cl = new JSONArray(); cl.put(clsIn.getText().toString().trim());
                    ns.put("classes", cl);
                    ns.put("chapters", new JSONArray());
                    curriculumJson.getJSONArray("subjects").put(ns);
                    toast("নতুন বিষয় যোগ হয়েছে — ক্লাউডে পাবলিশ চাপুন!");
                    renderCurrentTab();
                } catch (Exception e) { toast(e.getMessage()); }
            }).setNegativeButton("বাতিল", null).show();
    }

    private void showEditSubjectChapters(JSONObject subj) {
        JSONArray chs = subj.optJSONArray("chapters");
        if (chs == null) chs = new JSONArray();
        final JSONArray fChs = chs;
        String[] names = new String[fChs.length() + 1];
        names[0] = "➕ নতুন অধ্যায় যোগ করুন";
        for (int i = 0; i < fChs.length(); i++) {
            names[i + 1] = fChs.optJSONObject(i).optString("name", "");
        }
        new AlertDialog.Builder(this)
            .setTitle(subj.optString("subject", "অধ্যায়সমূহ"))
            .setItems(names, (dlg, which) -> {
                if (which == 0) {
                    EditText et = input("অধ্যায়ের নাম লিখুন", "", InputType.TYPE_CLASS_TEXT);
                    new AlertDialog.Builder(this).setTitle("নতুন অধ্যায়").setView(et)
                        .setPositiveButton("যোগ করুন", (d2, w2) -> {
                            try {
                                JSONObject ch = new JSONObject();
                                ch.put("id", subj.optString("id") + "_" + (fChs.length() + 1));
                                ch.put("name", et.getText().toString().trim());
                                fChs.put(ch);
                                subj.put("chapters", fChs);
                                toast("অধ্যায় যোগ হয়েছে — পাবলিশ করতে ভুলবেন না!");
                                renderCurrentTab();
                            } catch (Exception ignored) {}
                        }).setNegativeButton("বাতিল", null).show();
                } else {
                    int idx = which - 1;
                    JSONObject cObj = fChs.optJSONObject(idx);
                    EditText et = input("অধ্যায়ের নাম", cObj.optString("name"), InputType.TYPE_CLASS_TEXT);
                    new AlertDialog.Builder(this).setTitle("অধ্যায় সম্পাদনা").setView(et)
                        .setPositiveButton("আপডেট", (d2, w2) -> {
                            try {
                                cObj.put("name", et.getText().toString().trim());
                                toast("আপডেট হয়েছে — পাবলিশ চাপুন!");
                                renderCurrentTab();
                            } catch (Exception ignored) {}
                        })
                        .setNeutralButton("মুছে ফেলুন", (d2, w2) -> {
                            fChs.remove(idx);
                            toast("অধ্যায় বাদ দেওয়া হয়েছে");
                            renderCurrentTab();
                        })
                        .setNegativeButton("বাতিল", null).show();
                }
            }).show();
    }

    // =========================================================================
    // UI HELPERS
    // =========================================================================
    private LinearLayout kpi(String icon, String lbl, String val, int col) {
        LinearLayout c = UiHelper.card(this, tm, 13);
        LinearLayout t = UiHelper.hBox(this);
        t.addView(Icons.view(this, icon, 11.5f, col));
        t.addView(UiHelper.hSpacer(this, 6));
        t.addView(UiHelper.text(this, lbl, 11.2f, tm.txt2, Fonts.med(this)));
        c.addView(t);
        c.addView(UiHelper.spacer(this, 4));
        c.addView(UiHelper.text(this, val, 17.5f, col, Fonts.bold(this)));
        return c;
    }

    private LinearLayout actionBtn(String icon, String lbl, int fg, int bg, int border, Runnable onClick) {
        LinearLayout b = UiHelper.hBox(this);
        b.setGravity(Gravity.CENTER);
        b.setBackground(tm.roundBorder(bg, border, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        b.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
        b.addView(Icons.view(this, icon, 12.5f, fg));
        b.addView(UiHelper.hSpacer(this, 7));
        b.addView(UiHelper.text(this, lbl, 12.2f, fg, Fonts.bold(this)));
        b.setOnClickListener(v -> { UiHelper.buzz(this, 8); onClick.run(); });
        return b;
    }

    private Switch makeSwitch(String label, boolean checked) {
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setChecked(checked);
        sw.setTextColor(tm.txt);
        sw.setTypeface(Fonts.semi(this));
        sw.setTextSize(12.5f);
        sw.setPadding(0, UiHelper.dp(this, 4), 0, UiHelper.dp(this, 4));
        return sw;
    }

    private EditText input(String hint, String val, int type) {
        EditText et = new EditText(this);
        et.setHint(hint); et.setHintTextColor(tm.txt3);
        if (val != null) et.setText(val);
        et.setTextColor(tm.txt); et.setTextSize(12.8f);
        et.setTypeface(Fonts.reg(this)); et.setIncludeFontPadding(true);
        et.setSingleLine(true); et.setInputType(type);
        et.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        et.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
        return et;
    }

    private void toast(String msg) {
        main.post(() -> {
            if (toastBanner == null || toastText == null) return;
            toastText.setText(msg);
            toastBanner.setVisibility(View.VISIBLE);
            toastBanner.setAlpha(0f);
            toastBanner.animate().alpha(1f).setDuration(180).start();
            if (hideToast != null) main.removeCallbacks(hideToast);
            hideToast = () -> toastBanner.animate().alpha(0f).setDuration(200)
                .withEndAction(() -> toastBanner.setVisibility(View.GONE)).start();
            main.postDelayed(hideToast, 2600);
        });
    }
}
