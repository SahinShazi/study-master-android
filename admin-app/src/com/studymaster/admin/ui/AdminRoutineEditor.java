package com.studymaster.admin.ui;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.admin.data.AdminModels;

import java.util.List;

/**
 * Reusable 7-day Routine Editor inside the Admin Panel
 * (used for both Global Default Routine and editing any User's personal routine).
 */
public class AdminRoutineEditor {
    public interface Listener {
        void onSave(AdminModels.RoutineData updated);
        void onClear();
    }

    private final Context ctx;
    private final ThemeManager tm;
    private final Listener listener;

    public AdminRoutineEditor(Context ctx, ThemeManager tm, Listener listener) {
        this.ctx = ctx; this.tm = tm; this.listener = listener;
    }

    public void show(AdminModels.RoutineData source, String heading, String clearLabel) {
        AdminModels.RoutineData draft = (source != null ? source.copy() : new AdminModels.RoutineData());
        draft.isCustom = true;

        Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        LinearLayout outer = UiHelper.vBox(ctx);
        int m = UiHelper.dp(ctx, 12);
        outer.setPadding(m, m, m, m);

        LinearLayout card = UiHelper.card(ctx, tm, 16);

        LinearLayout hdr = UiHelper.hBox(ctx);
        hdr.addView(Icons.view(ctx, "calendar-day", 15, tm.brand));
        hdr.addView(UiHelper.hSpacer(ctx, 8));
        hdr.addView(UiHelper.text(ctx, heading, 15, tm.txt, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView close = Icons.view(ctx, "xmark", 13.5f, tm.txt2);
        close.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 8)));
        close.setOnClickListener(v -> d.dismiss());
        hdr.addView(close, UiHelper.lp(UiHelper.dp(ctx, 30), UiHelper.dp(ctx, 30)));
        card.addView(hdr);
        card.addView(UiHelper.spacer(ctx, 10));

        EditText titleIn = inp("শিরোনাম", draft.title);
        EditText roomIn = inp("রুম / প্রতিষ্ঠান", draft.room);
        LinearLayout meta = UiHelper.hBox(ctx);
        meta.addView(titleIn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f));
        meta.addView(UiHelper.hSpacer(ctx, 8));
        meta.addView(roomIn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(meta);
        card.addView(UiHelper.spacer(ctx, 10));

        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout dayRow = UiHelper.hBox(ctx);
        hsv.addView(dayRow);
        card.addView(hsv);
        card.addView(UiHelper.spacer(ctx, 10));

        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout listBox = UiHelper.vBox(ctx);
        sv.addView(listBox);
        card.addView(sv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 270)));
        card.addView(UiHelper.spacer(ctx, 10));

        final int[] curDay = { 0 };
        Runnable[] paint = new Runnable[1];

        LinearLayout addBtn = UiHelper.hBox(ctx);
        addBtn.setGravity(Gravity.CENTER);
        addBtn.setBackground(tm.roundBorder(tm.brandSoft, tm.brand, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        addBtn.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9));
        addBtn.addView(Icons.view(ctx, "plus", 12, tm.brand));
        addBtn.addView(UiHelper.hSpacer(ctx, 6));
        addBtn.addView(UiHelper.text(ctx, "নতুন পিরিয়ড / বিরতি যোগ করুন", 12, tm.brand, Fonts.bold(ctx)));
        addBtn.setOnClickListener(v -> showItem(null, it -> { draft.days.get(curDay[0]).add(it); paint[0].run(); }));
        card.addView(addBtn);
        card.addView(UiHelper.spacer(ctx, 10));

        LinearLayout foot = UiHelper.hBox(ctx);
        TextView clrBtn = UiHelper.text(ctx, clearLabel, 12, tm.rose, Fonts.bold(ctx));
        clrBtn.setGravity(Gravity.CENTER);
        clrBtn.setBackground(tm.roundBorder(ThemeManager.withAlpha(tm.rose, 20), tm.rose, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        clrBtn.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
        clrBtn.setOnClickListener(v -> { d.dismiss(); if (listener != null) listener.onClear(); });
        foot.addView(clrBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        foot.addView(UiHelper.hSpacer(ctx, 8));

        TextView saveBtn = UiHelper.text(ctx, "সেভ ও সিঙ্ক করুন", 12.5f, Color.WHITE, Fonts.bold(ctx));
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 10)));
        saveBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10));
        saveBtn.setOnClickListener(v -> {
            draft.title = titleIn.getText().toString().trim();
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
                TextView db = UiHelper.text(ctx, AdminModels.DAY_NAMES[i], 11.5f, on ? Color.WHITE : tm.txt2, Fonts.bold(ctx));
                db.setBackground(on ? tm.round(tm.brand, UiHelper.dp(ctx, 9))
                    : tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 9)));
                db.setPadding(UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 7));
                db.setOnClickListener(v -> { curDay[0] = di; paint[0].run(); });
                dayRow.addView(db);
                if (i < 6) dayRow.addView(UiHelper.hSpacer(ctx, 6));
            }
            listBox.removeAllViews();
            List<AdminModels.RoutineItem> items = draft.days.get(curDay[0]);
            if (items == null || items.isEmpty()) {
                TextView e = UiHelper.text(ctx, "কোনো ক্লাস নেই (ছুটি)", 12, tm.txt3, Fonts.med(ctx));
                e.setGravity(Gravity.CENTER);
                e.setPadding(0, UiHelper.dp(ctx, 30), 0, UiHelper.dp(ctx, 30));
                listBox.addView(e, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                return;
            }
            for (int i = 0; i < items.size(); i++) {
                final int idx = i;
                AdminModels.RoutineItem it = items.get(i);
                LinearLayout row = UiHelper.hBox(ctx);
                row.setBackground(tm.roundBorder(tm.surface2, it.isBreak ? tm.amber : tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
                row.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 9));
                LinearLayout info = UiHelper.vBox(ctx);
                info.addView(UiHelper.text(ctx, it.isBreak ? "বিরতি (" + it.time + ")" : it.subject,
                    12.5f, it.isBreak ? tm.amber : tm.txt, Fonts.bold(ctx)));
                info.addView(UiHelper.text(ctx, it.time + " • " + it.teacher, 11, tm.txt2, Fonts.reg(ctx)));
                row.addView(info, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                TextView ed = Icons.view(ctx, "pencil", 12, tm.brand);
                ed.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8));
                ed.setOnClickListener(v -> showItem(it, up -> { items.set(idx, up); paint[0].run(); }));
                row.addView(ed);
                TextView dl = Icons.view(ctx, "trash", 12, tm.rose);
                dl.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8));
                dl.setOnClickListener(v -> { items.remove(idx); paint[0].run(); });
                row.addView(dl);
                listBox.addView(row);
                if (i < items.size() - 1) listBox.addView(UiHelper.spacer(ctx, 7));
            }
        };

        paint[0].run();
        outer.addView(card);
        d.setContentView(outer);
        if (d.getWindow() != null) d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        d.show();
    }

    private interface Cb { void done(AdminModels.RoutineItem it); }
    private void showItem(AdminModels.RoutineItem ex, Cb cb) {
        LinearLayout f = UiHelper.vBox(ctx);
        int p = UiHelper.dp(ctx, 16);
        f.setPadding(p, p, p, UiHelper.dp(ctx, 8));
        EditText t = inp("সময় (যেমন: ৯.০০–৯.৪৫)", ex != null ? ex.time : "");
        EditText s = inp("বিষয়", ex != null ? ex.subject : "");
        EditText tc = inp("শিক্ষক / নোট", ex != null ? ex.teacher : "");
        CheckBox br = new CheckBox(ctx);
        br.setText("টিফিন বিরতি"); br.setTextColor(tm.txt);
        if (ex != null) br.setChecked(ex.isBreak);
        f.addView(t); f.addView(UiHelper.spacer(ctx, 8));
        f.addView(s); f.addView(UiHelper.spacer(ctx, 8));
        f.addView(tc); f.addView(UiHelper.spacer(ctx, 6));
        f.addView(br);
        new AlertDialog.Builder(ctx)
            .setTitle(ex != null ? "পিরিয়ড সম্পাদনা" : "নতুন পিরিয়ড")
            .setView(f)
            .setPositiveButton("সংরক্ষণ", (dlg, w) -> cb.done(new AdminModels.RoutineItem(
                t.getText().toString().trim().isEmpty() ? "৯.০০–৯.৪৫" : t.getText().toString().trim(),
                s.getText().toString().trim().isEmpty() ? (br.isChecked() ? "বিরতি" : "ক্লাস") : s.getText().toString().trim(),
                tc.getText().toString().trim().isEmpty() ? "—" : tc.getText().toString().trim(),
                br.isChecked()
            )))
            .setNegativeButton("বাতিল", null)
            .show();
    }

    private EditText inp(String hint, String val) {
        EditText et = new EditText(ctx);
        et.setHint(hint); et.setHintTextColor(tm.txt3);
        if (val != null) et.setText(val);
        et.setTextColor(tm.txt); et.setTextSize(12.5f);
        et.setTypeface(Fonts.reg(ctx)); et.setIncludeFontPadding(true); et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        et.setPadding(UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 9));
        return et;
    }
}
