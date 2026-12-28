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

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.FirebaseClient;
import com.studymaster.hsc.data.RoutineManager;
import com.studymaster.hsc.data.StorageManager;
import com.studymaster.hsc.data.UserProfile;
import com.studymaster.hsc.data.SyllabusData;
import com.studymaster.hsc.ui.Fonts;
import com.studymaster.hsc.ui.Icons;
import com.studymaster.hsc.ui.RoutineEditorModal;
import com.studymaster.hsc.ui.ThemeManager;
import com.studymaster.hsc.ui.UiKit;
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
        rootLayout.setBackground(tm.bgDrawable());
        RoutineManager.CustomMeta eff = routineManager.getEffectiveRoutine(uid());

        // Routine bar (fixed header)
        LinearLayout hdr = UiHelper.hBox(this);
        // Transparent over the page gradient (no visible header band)
        hdr.setElevation(0);
        hdr.setClipChildren(false);
        hdr.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10), UiHelper.dp(this, 16), UiHelper.dp(this, 12));

        TextView backBtn = Icons.view(this, "arrow-left", 14, tm.txt);
        backBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        backBtn.setOnClickListener(v -> finish());
        hdr.addView(backBtn, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        hdr.addView(UiHelper.hSpacer(this, 10));

        LinearLayout titleCol = UiHelper.vBox(this);
        titleCol.addView(UiHelper.text(this, "ক্লাস রুটিন", 20, tm.txt, Fonts.bold(this)));
        titleCol.addView(UiHelper.spacer(this, 2));
        String hdrSub = eff.subtitle != null && !eff.subtitle.isEmpty() ? eff.subtitle
            : (eff.isCustom ? "ব্যক্তিগত ক্লাস রুটিন" : "ডিফল্ট ক্লাস রুটিন");
        TextView hdrSubTv = UiHelper.text(this, hdrSub, 11.5f, tm.txt2, Fonts.reg(this));
        hdrSubTv.setSingleLine(true);
        hdrSubTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleCol.addView(hdrSubTv);
        hdr.addView(titleCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView editBtn = Icons.view(this, "pencil", 13.5f, tm.brand);
        editBtn.setBackground(tm.roundBorder(tm.brandSoft, ThemeManager.withAlpha(tm.brand, 120), UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        editBtn.setOnClickListener(v -> { UiHelper.buzz(this, 8); openEditor(); });
        hdr.addView(editBtn, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        hdr.addView(UiHelper.hSpacer(this, 7));

        TextView themeBtn = Icons.view(this, tm.isDark ? "sun" : "moon", 14, tm.txt);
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

        // Scrollable Body
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(false);
        scroll.setClipChildren(true);
        scroll.setClipToPadding(true);
        LinearLayout body = UiHelper.vBox(this);
        body.setClipChildren(false);
        body.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 12), UiHelper.dp(this, 16), 0);

        // Info card (mockup card style)
        LinearLayout inst = UiKit.cardBox(this, tm, 14);
        LinearLayout instHead = UiHelper.hBox(this);
        instHead.addView(UiKit.iconTile(this, tm, "indigo", "graduation-cap", 17, 44));
        instHead.addView(UiHelper.hSpacer(this, 12));
        LinearLayout instCol = UiHelper.vBox(this);
        instCol.addView(UiHelper.text(this, eff.title == null || eff.title.isEmpty() ? "আমার ক্লাস রুটিন" : eff.title,
            15.5f, tm.txt, Fonts.bold(this)));
        instCol.addView(UiHelper.spacer(this, 2));
        instCol.addView(UiHelper.text(this,
            eff.isCustom ? SyllabusData.bn(eff.days.size()) + " দিনের ব্যক্তিগত রুটিন" : "আপনার সাবজেক্ট অনুযায়ী তৈরি",
            12, tm.txt2, Fonts.reg(this)));
        instHead.addView(instCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        inst.addView(instHead);
        inst.addView(UiHelper.spacer(this, 12));

        LinearLayout tags = UiHelper.hBox(this);
        if (eff.room != null && !eff.room.isEmpty()) {
            tags.addView(instTag("door-open", eff.room, true));
            tags.addView(UiHelper.hSpacer(this, 6));
        }
        if (eff.timeRange != null && !eff.timeRange.isEmpty()) {
            tags.addView(instTag("clock", eff.timeRange, true));
            tags.addView(UiHelper.hSpacer(this, 6));
        }
        tags.addView(instTag(eff.isCustom ? "user-check" : "layer-group",
            eff.isCustom ? "কাস্টম রুটিন" : "ডিফল্ট রুটিন", false));
        inst.addView(tags);
        body.addView(inst);
        body.addView(UiHelper.spacer(this, 6));

        // Day Filter Bar (all 7 days + All)
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout dayNav = UiHelper.hBox(this);
        dayNav.setPadding(0, UiHelper.dp(this, 12), 0, UiHelper.dp(this, 12));
        for (int i = 0; i < 8; i++) {
            final String key = (i == 7) ? "all" : String.valueOf(i);
            String lbl = (i == 7) ? "সব দিন" : SyllabusData.WD[i];
            boolean on = key.equals(activeFilter);
            TextView btn = UiKit.chip(this, tm, lbl, on);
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
        wrap.setPadding(0, UiHelper.dp(this, 4), 0, UiHelper.dp(this, 28));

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
            hol.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 18)));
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
                dHead.addView(UiHelper.text(this, RoutineManager.DAY_NAMES[di], 16, tm.txt, Fonts.bold(this)),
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
                        brk.setBackground(tm.round(tm.tileAmberBg, UiHelper.dp(this, 14)));
                        brk.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 9), UiHelper.dp(this, 12), UiHelper.dp(this, 9));
                        brk.addView(Icons.view(this, "mug-saucer", 12, tm.amber));
                        brk.addView(UiHelper.hSpacer(this, 7));
                        brk.addView(UiHelper.text(this, "টিফিন বিরতি (" + item.time + ")", 12, tm.tileAmberIcon, Fonts.bold(this)));
                        wrap.addView(brk);
                    } else {
                        LinearLayout row = UiHelper.hBox(this);
                        row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 18)));
                        row.setPadding(UiHelper.dp(this, 13), UiHelper.dp(this, 12), UiHelper.dp(this, 13), UiHelper.dp(this, 12));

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
        UiKit.applyEnterAnimations(body);
    }

    private LinearLayout instTag(String icon, String text, boolean active) {
        LinearLayout t = UiHelper.hBox(this);
        t.setBackground(tm.round(active ? tm.tileIndigoBg : tm.surface2, UiHelper.dp(this, 99)));
        t.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 6), UiHelper.dp(this, 10), UiHelper.dp(this, 6));
        t.addView(Icons.view(this, icon, 10, active ? tm.tileIndigoIcon : tm.txt2));
        t.addView(UiHelper.hSpacer(this, 5));
        t.addView(UiHelper.text(this, text, 11, active ? tm.tileIndigoIcon : tm.txt2, Fonts.bold(this)));
        return t;
    }
}
