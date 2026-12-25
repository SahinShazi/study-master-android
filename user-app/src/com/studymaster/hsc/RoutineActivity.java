package com.studymaster.hsc;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.studymaster.hsc.data.FirebaseClient;
import com.studymaster.hsc.data.RoutineManager;
import com.studymaster.hsc.data.StorageManager;
import com.studymaster.hsc.data.SyllabusData;
import com.studymaster.hsc.ui.Fonts;
import com.studymaster.hsc.ui.Icons;
import com.studymaster.hsc.ui.RoutineEditorModal;
import com.studymaster.hsc.ui.ThemeManager;
import com.studymaster.hsc.ui.UiHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Dynamic Class Routine Activity: displays user's custom routine, admin default routine,
 * or built-in default routine — with an inline Edit button to customize all 7 days!
 */
public class RoutineActivity extends Activity {
    private StorageManager storage;
    private FirebaseClient firebase;
    private RoutineManager routineManager;
    private ThemeManager tm;
    private LinearLayout rootLayout;
    private String activeFilter;
    private int currentDayIdx;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        storage = new StorageManager(this);
        firebase = new FirebaseClient(this, storage);
        routineManager = new RoutineManager(this);
        tm = new ThemeManager(storage.getTheme());
        currentDayIdx = SyllabusData.todayJsDayOfWeek();
        activeFilter = String.valueOf(currentDayIdx);

        rootLayout = UiHelper.vBox(this);
        setContentView(rootLayout);
        renderAll();
    }

    private String uid() {
        return firebase.isLoggedIn() ? firebase.getCurrentUid() : null;
    }

    private void openEditor() {
        RoutineManager.CustomMeta cur = routineManager.getEffectiveRoutine(uid());
        new RoutineEditorModal(this, tm, new RoutineEditorModal.Listener() {
            @Override
            public void onSave(RoutineManager.CustomMeta updated) {
                routineManager.saveUserRoutine(uid(), updated);
                if (firebase.isLoggedIn() && firebase.isOnline()) {
                    firebase.saveUserRoutine(uid(), updated, null);
                }
                Toast.makeText(RoutineActivity.this, "রুটিন সফলভাবে সেভ হয়েছে!", Toast.LENGTH_SHORT).show();
                renderAll();
            }
            @Override
            public void onResetToDefault() {
                routineManager.clearUserRoutine(uid());
                if (firebase.isLoggedIn() && firebase.isOnline()) {
                    firebase.deleteUserRoutine(uid(), null);
                }
                Toast.makeText(RoutineActivity.this, "ডিফল্ট রুটিন ফিরে এসেছে", Toast.LENGTH_SHORT).show();
                renderAll();
            }
        }).showEditor(cur, "ক্লাস রুটিন সাজান");
    }

    private void renderAll() {
        tm.applySystemBars(this);
        rootLayout.removeAllViews();
        rootLayout.setBackgroundColor(tm.bg2);
        RoutineManager.CustomMeta eff = routineManager.getEffectiveRoutine(uid());

        // Header
        LinearLayout hdr = UiHelper.hBox(this);
        hdr.setBackgroundColor(tm.isDark ? tm.bg2 : tm.surface);
        hdr.setElevation(tm.isDark ? 0 : UiHelper.dp(this, 2));
        hdr.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 12), UiHelper.dp(this, 14), UiHelper.dp(this, 12));

        TextView backBtn = Icons.view(this, "arrow-left", 14, tm.txt);
        backBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        backBtn.setOnClickListener(v -> finish());
        hdr.addView(backBtn, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        hdr.addView(UiHelper.hSpacer(this, 10));

        FrameLayout logoBox = new FrameLayout(this);
        logoBox.setBackground(tm.roundBorder(tm.logoBg, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        ImageView logoImg = new ImageView(this);
        Bitmap lb = UiHelper.loadAssetBitmap(this, "images/logo_light.png");
        if (lb != null) {
            logoImg.setImageBitmap(lb);
            logoImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int lp = UiHelper.dp(this, 2);
            logoImg.setPadding(lp, lp, lp, lp);
        }
        logoBox.addView(logoImg);
        hdr.addView(logoBox, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        hdr.addView(UiHelper.hSpacer(this, 10));

        LinearLayout titleCol = UiHelper.vBox(this);
        titleCol.addView(UiHelper.text(this, "Study Master", 15, tm.txt, Fonts.bold(this)));
        titleCol.addView(UiHelper.text(this,
            eff.isCustom ? "ব্যক্তিগত ক্লাস রুটিন" : "ডিফল্ট ক্লাস রুটিন",
            11, tm.brand, Fonts.semi(this)));
        hdr.addView(titleCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView editBtn = Icons.view(this, "pencil", 13.5f, tm.brand);
        editBtn.setBackground(tm.roundBorder(tm.brandSoft, ThemeManager.withAlpha(tm.brand, 120), UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        editBtn.setOnClickListener(v -> { UiHelper.buzz(this, 8); openEditor(); });
        hdr.addView(editBtn, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        hdr.addView(UiHelper.hSpacer(this, 7));

        TextView themeBtn = Icons.view(this, tm.isDark ? "moon" : "sun", 14, tm.txt);
        themeBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        themeBtn.setOnClickListener(v -> {
            String next = tm.isDark ? "light" : "dark";
            storage.setTheme(next);
            tm.apply(next);
            UiHelper.buzz(this, 8);
            renderAll();
        });
        hdr.addView(themeBtn, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        rootLayout.addView(hdr);
        rootLayout.addView(UiHelper.divider(this, tm.line));

        // Scrollable Body
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UiHelper.vBox(this);

        // Info Bar
        LinearLayout inst = UiHelper.vBox(this);
        inst.setBackgroundColor(tm.surface);
        inst.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 14), UiHelper.dp(this, 16), UiHelper.dp(this, 13));
        LinearLayout instHead = UiHelper.hBox(this);
        instHead.addView(Icons.view(this, "graduation-cap", 14, tm.brand));
        instHead.addView(UiHelper.hSpacer(this, 7));
        instHead.addView(UiHelper.text(this, eff.title == null || eff.title.isEmpty() ? "আমার ক্লাস রুটিন" : eff.title,
            15f, tm.txt, Fonts.bold(this)));
        inst.addView(instHead);
        inst.addView(UiHelper.spacer(this, 8));

        LinearLayout tags = UiHelper.hBox(this);
        if (eff.room != null && !eff.room.isEmpty()) {
            tags.addView(instTag("door-open", eff.room, true));
            tags.addView(UiHelper.hSpacer(this, 6));
        }
        if (eff.timeRange != null && !eff.timeRange.isEmpty()) {
            tags.addView(instTag("clock", eff.timeRange, false));
            tags.addView(UiHelper.hSpacer(this, 6));
        }
        tags.addView(instTag(eff.isCustom ? "user-check" : "layer-group",
            eff.isCustom ? "কাস্টম রুটিন" : "ডিফল্ট রুটিন", false));
        inst.addView(tags);
        body.addView(inst);
        body.addView(UiHelper.divider(this, tm.line));

        // Day Filter Bar (all 7 days + All)
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout dayNav = UiHelper.hBox(this);
        dayNav.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 12), UiHelper.dp(this, 16), UiHelper.dp(this, 12));
        for (int i = 0; i < 8; i++) {
            final String key = (i == 7) ? "all" : String.valueOf(i);
            String lbl = (i == 7) ? "সব দিন" : RoutineManager.DAY_NAMES[i];
            if (i == currentDayIdx) lbl = "আজ (" + lbl + ")";
            boolean on = key.equals(activeFilter);
            TextView btn = UiHelper.text(this, lbl, 12, on ? Color.WHITE : tm.txt2, on ? Fonts.bold(this) : Fonts.semi(this));
            btn.setBackground(on ? tm.round(tm.brand, UiHelper.dp(this, 10))
                : tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
            btn.setPadding(UiHelper.dp(this, 13), UiHelper.dp(this, 7), UiHelper.dp(this, 13), UiHelper.dp(this, 7));
            btn.setOnClickListener(v -> {
                activeFilter = key;
                UiHelper.buzz(this, 8);
                renderAll();
            });
            dayNav.addView(btn);
            if (i < 7) dayNav.addView(UiHelper.hSpacer(this, 7));
        }
        hsv.addView(dayNav);
        body.addView(hsv);

        // Routine Cards
        LinearLayout wrap = UiHelper.vBox(this);
        wrap.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 4), UiHelper.dp(this, 16), UiHelper.dp(this, 28));

        List<Integer> showDays = new ArrayList<>();
        if ("all".equals(activeFilter)) {
            for (int i = 0; i < 7; i++) {
                List<SyllabusData.RoutineItem> items = eff.days.get(i);
                if (items != null && !items.isEmpty()) showDays.add(i);
            }
        } else {
            try { showDays.add(Integer.parseInt(activeFilter)); } catch (Exception ignored) {}
        }

        if (showDays.isEmpty() || (showDays.size() == 1 && (eff.days.get(showDays.get(0)) == null || eff.days.get(showDays.get(0)).isEmpty()))) {
            int di = showDays.isEmpty() ? currentDayIdx : showDays.get(0);
            String dayName = RoutineManager.DAY_NAMES[Math.max(0, Math.min(6, di))];
            LinearLayout hol = UiHelper.vBox(this);
            hol.setGravity(Gravity.CENTER);
            hol.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
            hol.setPadding(UiHelper.dp(this, 20), UiHelper.dp(this, 36), UiHelper.dp(this, 20), UiHelper.dp(this, 36));
            hol.addView(Icons.view(this, "mug-hot", 36, tm.amber));
            hol.addView(UiHelper.spacer(this, 12));
            TextView holTitle = UiHelper.text(this, dayName + " — ছুটি!", 16, tm.txt, Fonts.bold(this));
            holTitle.setGravity(Gravity.CENTER);
            hol.addView(holTitle, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            hol.addView(UiHelper.spacer(this, 6));
            TextView msg = UiHelper.text(this, "উপরের পেন্সিল আইকনে ট্যাপ করে এই দিনের ক্লাস বা কোচিং রুটিন যোগ করতে পারবেন।",
                12.5f, tm.txt2, Fonts.reg(this));
            msg.setGravity(Gravity.CENTER);
            hol.addView(msg, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            wrap.addView(hol);
        } else {
            for (int d = 0; d < showDays.size(); d++) {
                int di = showDays.get(d);
                List<SyllabusData.RoutineItem> items = eff.days.get(di);
                if (items == null || items.isEmpty()) continue;
                boolean isToday = di == currentDayIdx;

                LinearLayout dHead = UiHelper.hBox(this);
                dHead.setPadding(0, UiHelper.dp(this, 8), 0, UiHelper.dp(this, 7));
                dHead.addView(UiHelper.text(this, RoutineManager.DAY_NAMES[di], 14, tm.txt, Fonts.bold(this)),
                    UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                if (isToday) {
                    TextView b = UiHelper.text(this, "আজকের শিডিউল", 10.5f, tm.brand, Fonts.bold(this));
                    b.setBackground(tm.roundBorder(tm.brandSoft, tm.brand, UiHelper.dp(this, 1), UiHelper.dp(this, 6)));
                    b.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 2), UiHelper.dp(this, 8), UiHelper.dp(this, 2));
                    dHead.addView(b);
                }
                wrap.addView(dHead);
                wrap.addView(UiHelper.divider(this, tm.line));
                wrap.addView(UiHelper.spacer(this, 10));

                int pIdx = 1;
                for (int i = 0; i < items.size(); i++) {
                    SyllabusData.RoutineItem item = items.get(i);
                    if (item.isBreak) {
                        LinearLayout brk = UiHelper.hBox(this);
                        brk.setGravity(Gravity.CENTER);
                        brk.setBackground(tm.roundBorder(ThemeManager.withAlpha(tm.amber, 24),
                            ThemeManager.withAlpha(tm.amber, 90), UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
                        brk.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 9), UiHelper.dp(this, 12), UiHelper.dp(this, 9));
                        brk.addView(Icons.view(this, "mug-saucer", 12, tm.amber));
                        brk.addView(UiHelper.hSpacer(this, 7));
                        brk.addView(UiHelper.text(this, "টিফিন বিরতি (" + item.time + ")", 12, tm.amber, Fonts.bold(this)));
                        wrap.addView(brk);
                    } else {
                        LinearLayout row = UiHelper.hBox(this);
                        row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 12)));
                        row.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 11), UiHelper.dp(this, 12), UiHelper.dp(this, 11));

                        LinearLayout tBox = UiHelper.vBox(this);
                        tBox.setGravity(Gravity.CENTER);
                        tBox.setBackground(tm.round(tm.surface2, UiHelper.dp(this, 9)));
                        tBox.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 7), UiHelper.dp(this, 8), UiHelper.dp(this, 7));
                        TextView tmTv = UiHelper.text(this, item.time, 11.5f, tm.txt, Fonts.bold(this));
                        tmTv.setGravity(Gravity.CENTER);
                        tBox.addView(tmTv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                        TextView pTv = UiHelper.text(this, "পিরিয়ড " + SyllabusData.bn(pIdx++), 10, tm.brand, Fonts.semi(this));
                        pTv.setGravity(Gravity.CENTER);
                        tBox.addView(pTv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                        row.addView(tBox, UiHelper.lp(UiHelper.dp(this, 98), LinearLayout.LayoutParams.WRAP_CONTENT));
                        row.addView(UiHelper.hSpacer(this, 12));

                        LinearLayout det = UiHelper.vBox(this);
                        det.addView(UiHelper.text(this, item.subject, 14, tm.txt, Fonts.bold(this)));
                        det.addView(UiHelper.spacer(this, 3));
                        LinearLayout tc = UiHelper.hBox(this);
                        tc.addView(Icons.reg(this, "user", 10.5f, tm.txt3));
                        tc.addView(UiHelper.hSpacer(this, 5));
                        tc.addView(UiHelper.text(this, item.teacher, 12, tm.txt2, Fonts.med(this)));
                        det.addView(tc);
                        row.addView(det, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        wrap.addView(row);
                    }
                    if (i < items.size() - 1) wrap.addView(UiHelper.spacer(this, 8));
                }
                if (d < showDays.size() - 1) wrap.addView(UiHelper.spacer(this, 16));
            }
        }
        body.addView(wrap);
        scroll.addView(body);
        rootLayout.addView(scroll, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
    }

    private LinearLayout instTag(String icon, String text, boolean active) {
        LinearLayout t = UiHelper.hBox(this);
        t.setBackground(tm.roundBorder(active ? tm.brandSoft : tm.surface2,
            active ? ThemeManager.withAlpha(tm.brand, 120) : tm.line,
            UiHelper.dp(this, 1), UiHelper.dp(this, 6)));
        t.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 4), UiHelper.dp(this, 8), UiHelper.dp(this, 4));
        t.addView(Icons.view(this, icon, 10, active ? tm.brand : tm.txt2));
        t.addView(UiHelper.hSpacer(this, 4));
        t.addView(UiHelper.text(this, text, 10.5f, active ? tm.brand : tm.txt2, Fonts.semi(this)));
        return t;
    }
}
