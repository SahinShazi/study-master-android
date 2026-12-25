package com.studymaster.hsc.ui;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.data.RoutineManager;
import com.studymaster.hsc.data.SyllabusData;

import java.util.List;

/**
 * Full-featured visual Class Routine Editor modal.
 * Used both in the User App (personal routine) and in the Admin Panel (default or per-user routine).
 */
public class RoutineEditorModal {
    public interface Listener {
        void onSave(RoutineManager.CustomMeta updated);
        void onResetToDefault();
    }

    private final Context ctx;
    private final ThemeManager tm;
    private final Listener listener;

    public RoutineEditorModal(Context ctx, ThemeManager tm, Listener listener) {
        this.ctx = ctx;
        this.tm = tm;
        this.listener = listener;
    }

    public void showPrompt(Runnable onCustomize, Runnable onSkip) {
        Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        LinearLayout outer = UiHelper.vBox(ctx);
        int m = UiHelper.dp(ctx, 20);
        outer.setPadding(m, m, m, m);

        LinearLayout card = UiHelper.card(ctx, tm, 20);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView ic = Icons.view(ctx, "calendar-day", 26, Color.WHITE);
        ic.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 16)));
        card.addView(ic, UiHelper.lp(UiHelper.dp(ctx, 56), UiHelper.dp(ctx, 56)));
        card.addView(UiHelper.spacer(ctx, 12));

        TextView t = UiHelper.text(ctx, "আপনার ক্লাস রুটিন সাজাবেন?", 17, tm.txt, Fonts.bold(ctx));
        t.setGravity(Gravity.CENTER);
        card.addView(t, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(UiHelper.spacer(ctx, 6));

        TextView sub = UiHelper.text(ctx,
            "নিজের স্কুল বা কলেজের ক্লাস রুটিন সহজেই যুক্ত করতে পারবেন। স্কিপ করলে ডিফল্ট রুটিনটিই থাকবে।",
            12.2f, tm.txt2, Fonts.reg(ctx));
        sub.setGravity(Gravity.CENTER);
        card.addView(sub, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(UiHelper.spacer(ctx, 16));

        TextView go = UiHelper.text(ctx, "হ্যাঁ, রুটিন সাজাই", 13.5f, Color.WHITE, Fonts.bold(ctx));
        go.setGravity(Gravity.CENTER);
        go.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 11)));
        go.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11));
        go.setOnClickListener(v -> { d.dismiss(); if (onCustomize != null) onCustomize.run(); });
        card.addView(go, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(UiHelper.spacer(ctx, 8));

        TextView skip = UiHelper.text(ctx, "পরে করব (ডিফল্ট থাকবে)", 12.5f, tm.txt2, Fonts.semi(ctx));
        skip.setGravity(Gravity.CENTER);
        skip.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 11)));
        skip.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10));
        skip.setOnClickListener(v -> { d.dismiss(); if (onSkip != null) onSkip.run(); });
        card.addView(skip, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        outer.addView(card);
        d.setContentView(outer);
        if (d.getWindow() != null) {
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    public void showEditor(RoutineManager.CustomMeta source, String heading) {
        RoutineManager.CustomMeta draft = (source != null ? source.copy() : RoutineManager.builtInDefault());
        draft.isCustom = true;

        Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout outer = UiHelper.vBox(ctx);
        int m = UiHelper.dp(ctx, 12);
        outer.setPadding(m, m, m, m);

        LinearLayout card = UiHelper.card(ctx, tm, 16);

        // Header
        LinearLayout hdr = UiHelper.hBox(ctx);
        hdr.addView(Icons.view(ctx, "calendar-day", 15, tm.brand));
        hdr.addView(UiHelper.hSpacer(ctx, 8));
        hdr.addView(UiHelper.text(ctx, heading != null ? heading : "রুটিন এডিটর", 15.5f, tm.txt, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView close = Icons.view(ctx, "xmark", 13.5f, tm.txt2);
        close.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 8)));
        close.setOnClickListener(v -> d.dismiss());
        hdr.addView(close, UiHelper.lp(UiHelper.dp(ctx, 30), UiHelper.dp(ctx, 30)));
        card.addView(hdr);
        card.addView(UiHelper.spacer(ctx, 10));

        // Title & Room inputs
        EditText titleIn = makeInput("রুটিনের শিরোনাম (যেমন: একাদশ বিজ্ঞান)", draft.title);
        EditText roomIn = makeInput("রুম / প্রতিষ্ঠান (যেমন: রুম ৫৪)", draft.room);
        LinearLayout metaRow = UiHelper.hBox(ctx);
        metaRow.addView(titleIn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f));
        metaRow.addView(UiHelper.hSpacer(ctx, 8));
        metaRow.addView(roomIn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(metaRow);
        card.addView(UiHelper.spacer(ctx, 10));

        // Day Selector Tabs (রবি..শনি)
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout dayRow = UiHelper.hBox(ctx);
        hsv.addView(dayRow);
        card.addView(hsv);
        card.addView(UiHelper.spacer(ctx, 10));

        // Scrollable list of classes for selected day
        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout listBox = UiHelper.vBox(ctx);
        sv.addView(listBox);
        card.addView(sv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 290)));
        card.addView(UiHelper.spacer(ctx, 10));

        final int[] curDay = { Math.max(0, Math.min(6, SyllabusData.todayJsDayOfWeek())) };
        Runnable[] paint = new Runnable[1];

        // Add Class button
        LinearLayout addBtn = UiHelper.hBox(ctx);
        addBtn.setGravity(Gravity.CENTER);
        addBtn.setBackground(tm.roundBorder(tm.brandSoft, ThemeManager.withAlpha(tm.brand, 120), UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        addBtn.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9));
        addBtn.addView(Icons.view(ctx, "plus", 12, tm.brand));
        addBtn.addView(UiHelper.hSpacer(ctx, 6));
        addBtn.addView(UiHelper.text(ctx, "নতুন পিরিয়ড / বিরতি যোগ করুন", 12, tm.brand, Fonts.bold(ctx)));
        addBtn.setOnClickListener(v -> showItemDialog(null, item -> {
            draft.days.get(curDay[0]).add(item);
            paint[0].run();
        }));
        card.addView(addBtn);
        card.addView(UiHelper.spacer(ctx, 10));

        // Action row: Reset Default | Save Routine
        LinearLayout foot = UiHelper.hBox(ctx);
        TextView resetBtn = UiHelper.text(ctx, "ডিফল্ট রিসেট", 12.2f, tm.rose, Fonts.bold(ctx));
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setBackground(tm.roundBorder(ThemeManager.withAlpha(tm.rose, 20), ThemeManager.withAlpha(tm.rose, 110), UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 11)));
        resetBtn.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11));
        resetBtn.setOnClickListener(v -> new AlertDialog.Builder(ctx)
            .setTitle("ডিফল্ট রুটিনে ফিরবেন?")
            .setMessage("আপনার কাস্টম পরিবর্তন মুছে ডিফল্ট রুটিন ফিরে আসবে।")
            .setPositiveButton("হ্যাঁ, রিসেট", (dlg, w) -> {
                d.dismiss();
                if (listener != null) listener.onResetToDefault();
            })
            .setNegativeButton("বাতিল", null)
            .show());
        foot.addView(resetBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        foot.addView(UiHelper.hSpacer(ctx, 8));

        TextView saveBtn = UiHelper.text(ctx, "রুটিন সংরক্ষণ করুন", 12.5f, Color.WHITE, Fonts.bold(ctx));
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 11)));
        saveBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11));
        saveBtn.setOnClickListener(v -> {
            String t = titleIn.getText().toString().trim();
            draft.title = t.isEmpty() ? "আমার ক্লাস রুটিন" : t;
            draft.room = roomIn.getText().toString().trim();
            draft.updatedAt = System.currentTimeMillis();
            d.dismiss();
            if (listener != null) listener.onSave(draft);
        });
        foot.addView(saveBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f));
        card.addView(foot);

        paint[0] = () -> {
            dayRow.removeAllViews();
            for (int i = 0; i < 7; i++) {
                final int di = i;
                boolean on = di == curDay[0];
                TextView db = UiHelper.text(ctx, RoutineManager.DAY_NAMES[i], 11.5f, on ? Color.WHITE : tm.txt2, Fonts.bold(ctx));
                db.setBackground(on ? tm.round(tm.brand, UiHelper.dp(ctx, 9))
                    : tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 9)));
                db.setPadding(UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 7));
                db.setOnClickListener(v -> { curDay[0] = di; paint[0].run(); });
                dayRow.addView(db);
                if (i < 6) dayRow.addView(UiHelper.hSpacer(ctx, 6));
            }

            listBox.removeAllViews();
            List<SyllabusData.RoutineItem> items = draft.days.get(curDay[0]);
            if (items == null || items.isEmpty()) {
                LinearLayout emp = UiHelper.vBox(ctx);
                emp.setGravity(Gravity.CENTER);
                emp.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
                emp.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 30), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 30));
                emp.addView(Icons.view(ctx, "mug-hot", 24, tm.amber));
                emp.addView(UiHelper.spacer(ctx, 6));
                emp.addView(UiHelper.text(ctx, RoutineManager.DAY_NAMES[curDay[0]] + "-এ কোনো ক্লাস নেই (ছুটি)", 12.2f, tm.txt2, Fonts.med(ctx)));
                listBox.addView(emp);
                return;
            }
            for (int i = 0; i < items.size(); i++) {
                final int idx = i;
                SyllabusData.RoutineItem it = items.get(i);
                LinearLayout row = UiHelper.hBox(ctx);
                row.setBackground(tm.roundBorder(tm.surface2, it.isBreak ? tm.amber : tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
                row.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 9));

                LinearLayout info = UiHelper.vBox(ctx);
                info.addView(UiHelper.text(ctx,
                    it.isBreak ? "টিফিন বিরতি (" + it.time + ")" : it.subject,
                    12.5f, it.isBreak ? tm.amber : tm.txt, Fonts.bold(ctx)));
                info.addView(UiHelper.text(ctx,
                    it.isBreak ? "বিরতি" : (it.time + "  •  " + it.teacher),
                    11, tm.txt2, Fonts.reg(ctx)));
                row.addView(info, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

                TextView editIc = Icons.view(ctx, "pencil", 12, tm.brand);
                editIc.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8));
                editIc.setOnClickListener(v -> showItemDialog(it, updated -> {
                    items.set(idx, updated);
                    paint[0].run();
                }));
                row.addView(editIc);

                TextView delIc = Icons.view(ctx, "trash", 12, tm.rose);
                delIc.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8));
                delIc.setOnClickListener(v -> {
                    items.remove(idx);
                    paint[0].run();
                });
                row.addView(delIc);

                listBox.addView(row);
                if (i < items.size() - 1) listBox.addView(UiHelper.spacer(ctx, 7));
            }
        };

        paint[0].run();
        outer.addView(card);
        d.setContentView(outer);
        if (d.getWindow() != null) {
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private interface ItemCb { void onDone(SyllabusData.RoutineItem item); }

    private void showItemDialog(SyllabusData.RoutineItem existing, ItemCb cb) {
        LinearLayout form = UiHelper.vBox(ctx);
        int p = UiHelper.dp(ctx, 16);
        form.setPadding(p, p, p, UiHelper.dp(ctx, 8));

        EditText timeIn = makeInput("সময় (যেমন: ৯.০০–৯.৪৫)", existing != null ? existing.time : "");
        EditText subIn = makeInput("বিষয় (যেমন: পদার্থবিজ্ঞান)", existing != null ? existing.subject : "");
        EditText tcIn = makeInput("শিক্ষক / নোট (ঐচ্ছিক)", existing != null && !"—".equals(existing.teacher) ? existing.teacher : "");
        CheckBox brk = new CheckBox(ctx);
        brk.setText("এটি টিফিন / বিরতি");
        brk.setTextColor(tm.txt);
        brk.setTypeface(Fonts.med(ctx));
        if (existing != null) brk.setChecked(existing.isBreak);

        form.addView(timeIn); form.addView(UiHelper.spacer(ctx, 8));
        form.addView(subIn); form.addView(UiHelper.spacer(ctx, 8));
        form.addView(tcIn); form.addView(UiHelper.spacer(ctx, 6));
        form.addView(brk);

        new AlertDialog.Builder(ctx)
            .setTitle(existing != null ? "পিরিয়ড সম্পাদনা" : "নতুন পিরিয়ড যোগ করুন")
            .setView(form)
            .setPositiveButton("সংরক্ষণ", (dlg, w) -> {
                String time = timeIn.getText().toString().trim();
                String sub = subIn.getText().toString().trim();
                String tc = tcIn.getText().toString().trim();
                boolean isB = brk.isChecked();
                if (time.isEmpty()) time = "৯.০০–৯.৪৫";
                if (sub.isEmpty()) sub = isB ? "বিরতি" : "নতুন ক্লাস";
                if (tc.isEmpty()) tc = "—";
                cb.onDone(new SyllabusData.RoutineItem(time, sub, tc, isB));
            })
            .setNegativeButton("বাতিল", null)
            .show();
    }

    private EditText makeInput(String hint, String value) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(tm.txt3);
        if (value != null) et.setText(value);
        et.setTextColor(tm.txt);
        et.setTextSize(12.5f);
        et.setTypeface(Fonts.reg(ctx));
        et.setIncludeFontPadding(true);
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        et.setPadding(UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 9));
        return et;
    }
}
