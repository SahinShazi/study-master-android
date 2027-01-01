package com.studymaster.hsc.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.classes.ClassesModels;
import com.studymaster.hsc.classes.ClassesPlayerActivity;
import com.studymaster.hsc.classes.ClassesStore;
import com.studymaster.hsc.classes.ClassesWidgets;
import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.SyllabusData;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** "ক্লাস" tab — StudyFlow merged in: syllabus-linked + personal video classes, player, notes, history. */
public class ClassesTab {
    public static final int REQ_PLAYER = 4701;
    public static final int REQ_CLASSES_EXPORT = 4710;
    public static final int REQ_CLASSES_IMPORT = 4711;

    private static final String[] TILE_KINDS = {"indigo", "amber", "green", "rose"};

    private final Context ctx;
    private final AppHost host;
    private final FrameLayout shell;
    private final ScrollView scroll;
    private final LinearLayout root;
    private final List<String> stack = new ArrayList<>();
    private String classFilter = "সব";
    private String historyFilter = "সব";
    private String syncedUid = null;

    public ClassesTab(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        this.shell = new FrameLayout(ctx);
        this.scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        this.root = UiHelper.vBox(ctx);
        int p = UiHelper.dp(ctx, 16);
        root.setPadding(p, UiHelper.dp(ctx, 14), p, UiHelper.dp(ctx, 96));
        scroll.addView(root);
        shell.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        stack.add("home");
        render();
        maybePullCloud();
    }

    public View view() { return shell; }

    public void onTabShown() {
        maybePullCloud();
        render();
    }

    public void resetToClasses() {
        stack.clear();
        stack.add("home");
        render();
    }

    public boolean handleBack() {
        if (stack.size() > 1) {
            stack.remove(stack.size() - 1);
            render();
            return true;
        }
        return false;
    }

    public void openChapter(String chapterId) {
        push("chapter:" + chapterId);
    }

    public void openAddForChapter(String chapterId) {
        SyllabusData.Chapter ch = host.chapterIndex() != null ? host.chapterIndex().get(chapterId) : null;
        SyllabusData.Subject sms = findSyllabusSubjectOf(chapterId);
        if (ch == null || sms == null) { push("home"); return; }
        ClassesStore store = ClassesStore.get(ctx);
        ClassesModels.Subject subj = store.ensureLinkedSubject(sms);
        int serial = sms.chapters.indexOf(ch) + 1;
        ClassesModels.Topic topic = store.ensureLinkedTopic(subj, ch, serial);
        store.save();
        push("addClass:" + subj.id + ":" + topic.id + ":" + chapterId);
    }

    public void openProgressFor(String classId) {
        push("progress:" + classId);
    }

    public ClassesStore store() { return ClassesStore.get(ctx); }

    public String exportClassesJson() { return store().toJsonObj().toString(); }

    public boolean importClassesJson(String raw) {
        try {
            JSONObject o = new JSONObject(raw);
            if (!o.has("subjects") && !o.has("classes")) return false;
            if (store().fromJsonObj(o)) { store().save(); render(); return true; }
        } catch (Exception ignored) {}
        return false;
    }

    // ---------- cloud sync via Study Master FirebaseClient ----------
    private void maybePullCloud() {
        if (host.state() == null || !host.state().mergeEnabled) { store().setSyncSink(null); return; }
        try {
            if (host.firebase() == null || !host.firebase().isLoggedIn()) return;
            final String uid = host.firebase().getCurrentUid();
            if (uid == null) return;
            if (uid.equals(syncedUid)) return;
            String prev = syncedUid;
            syncedUid = uid;
            if (prev != null) {
                // account switched on this device: drop previous user's local classes
                store().setSyncSink(null);
                store().resetEmpty();
            }
            final int[] retries = {0};
            store().setSyncSink(data -> {
                try {
                    host.firebase().putJson("users/" + uid + "/classes", data,
                            new com.studymaster.hsc.data.FirebaseClient.Callback<Boolean>() {
                                @Override public void onSuccess(Boolean r) {
                                    retries[0] = 0;
                                    ctx.getSharedPreferences("classes_sync", Context.MODE_PRIVATE).edit()
                                            .putLong("last_sync_at", System.currentTimeMillis()).apply();
                                }
                                @Override public void onError(String m) {
                                    if (retries[0] < 3) {
                                        retries[0]++;
                                        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                                                () -> store().pushNow(), 5000L * retries[0]);
                                    }
                                }
                            });
                } catch (Exception ignored) {}
            });
            host.firebase().fetchJson("users/" + uid + "/classes",
                    new com.studymaster.hsc.data.FirebaseClient.Callback<JSONObject>() {
                        @Override public void onSuccess(JSONObject remote) {
                            if (remote == null) return;
                            long remoteAt = remote.optLong("updatedAt", 0);
                            long lastSync = ctx.getSharedPreferences("classes_sync", Context.MODE_PRIVATE)
                                    .getLong("last_sync_at", 0);
                            ClassesStore st = store();
                            boolean empty = st.subjects.isEmpty() && st.classes.isEmpty();
                            if (empty || remoteAt > lastSync) {
                                int rawSessions = remote.optJSONArray("sessions") != null ? remote.optJSONArray("sessions").length() : 0;
                                if (st.fromJsonObj(remote)) {
                                    st.save();
                                    ctx.getSharedPreferences("classes_sync", Context.MODE_PRIVATE).edit()
                                            .putLong("last_sync_at", Math.max(remoteAt, System.currentTimeMillis())).apply();
                                    render();
                                }
                            } else if (st.pruneOldSessions()) {
                                st.save();
                            }
                        }
                        @Override public void onError(String m) {}
                    });
        } catch (Exception ignored) {}
    }

    // ---------- navigation / render ----------
    private void push(String route) {
        if (!stack.isEmpty() && stack.get(stack.size() - 1).equals(route)) { render(); return; }
        stack.add(route);
        render();
    }

    private void pop() {
        if (stack.size() > 1) stack.remove(stack.size() - 1);
        render();
    }

    private void replaceTop(String route) {
        if (!stack.isEmpty()) stack.set(stack.size() - 1, route);
        else stack.add(route);
        render();
    }

    private String top() { return stack.isEmpty() ? "home" : stack.get(stack.size() - 1); }

    public void render() {
        ThemeManager tm = host.theme();
        ClassesStore store = store();
        try { store.syncSyllabusNames(host.activeSyllabus()); } catch (Exception ignored) {}
        root.removeAllViews();
        String route = top();
        if (route.equals("home")) screenHome(tm, store);
        else if (route.startsWith("syllabusSubject:")) screenSyllabusSubject(tm, store, route.substring(16));
        else if (route.startsWith("chapter:")) screenChapter(tm, store, route.substring(8));
        else if (route.startsWith("subject:")) screenSubject(tm, store, route.substring(8));
        else if (route.startsWith("topic:")) screenTopicClasses(tm, store, route.substring(6));
        else if (route.equals("all")) screenAllClasses(tm, store);
        else if (route.startsWith("addClass:")) screenClassForm(tm, store, route.substring(9), null);
        else if (route.startsWith("editClass:")) screenClassForm(tm, store, "", store.cls(route.substring(10)));
        else if (route.startsWith("bulk")) screenBulk(tm, store);
        else if (route.startsWith("progress:")) screenClassProgress(tm, store, route.substring(9));
        else if (route.equals("history")) screenHistory(tm, store);
        else screenHome(tm, store);
        scroll.scrollTo(0, 0);
        UiKit.applyEnterAnimations(root);
    }

    // ---------- small helpers ----------
    private ThemeManager tm() { return host.theme(); }

    private TextView txt(String s, float sp, int color, boolean bold) {
        return UiHelper.text(ctx, s, sp, color, bold ? Fonts.bold(ctx) : Fonts.reg(ctx));
    }

    private View weightSpacer() {
        View v = new View(ctx);
        v.setLayoutParams(UiHelper.lp(0, 1, 1));
        return v;
    }

    private void addCard(View v, int bottomMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, UiHelper.dp(ctx, bottomMarginDp));
        root.addView(v, lp);
    }

    private TextView sectionLabel(String text) {
        TextView t = txt(text, 16.5f, tm().txt, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiHelper.dp(ctx, 16), 0, UiHelper.dp(ctx, 8));
        t.setLayoutParams(lp);
        return t;
    }

    private View backHeader(ThemeManager tm, String title, String sub) {
        LinearLayout col = UiHelper.vBox(ctx);
        LinearLayout row = UiHelper.hBox(ctx);
        TextView back = Icons.view(ctx, "arrow-left", 19, tm.txt);
        back.setPadding(UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 6));
        back.setClickable(true);
        back.setOnClickListener(v -> { UiHelper.buzz(ctx, 6); pop(); });
        row.addView(back);
        LinearLayout texts = UiHelper.vBox(ctx);
        texts.addView(txt(title, 23, tm.txt, true));
        if (sub != null && !sub.isEmpty()) texts.addView(txt(sub, 12.5f, tm.txt2, false));
        row.addView(texts);
        col.addView(row);
        col.addView(UiHelper.spacer(ctx, 10));
        return col;
    }

    private View statCol(ThemeManager tm, String value, String label) {
        LinearLayout c = UiHelper.vBox(ctx);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setLayoutParams(UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        float vSize = value.length() > 8 ? 15f : 20f;
        TextView v = UiHelper.text(ctx, value, vSize, tm.txt, Fonts.numBold(ctx));
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        v.setMaxLines(1);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(v);
        TextView l = UiHelper.text(ctx, label, 10.5f, tm.txt3, Fonts.semi(ctx));
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        c.addView(l);
        return c;
    }

    private View vDivider(ThemeManager tm) {
        View v = new View(ctx);
        v.setBackgroundColor(tm.line);
        LinearLayout.LayoutParams lp = UiHelper.lp(1, UiHelper.dp(ctx, 34));
        lp.setMargins(UiHelper.dp(ctx, 4), 0, UiHelper.dp(ctx, 4), 0);
        v.setLayoutParams(lp);
        return v;
    }

    private EditText styledInput(String hint) {
        ThemeManager tm = tm();
        EditText e = new EditText(ctx);
        e.setHint(hint);
        e.setHintTextColor(tm.txt3);
        e.setTextColor(tm.txt);
        e.setTextSize(14.5f);
        e.setTypeface(Fonts.reg(ctx));
        e.setSingleLine(true);
        e.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        e.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, UiHelper.dp(ctx, 12));
        e.setLayoutParams(lp);
        return e;
    }

    private EditText styledArea(String hint, int lines) {
        EditText e = styledInput(hint);
        e.setSingleLine(false);
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setMinLines(lines);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        return e;
    }

    private TextView fieldLabel(String text) {
        TextView t = txt(text, 12.5f, tm().txt2, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiHelper.dp(ctx, 4), 0, UiHelper.dp(ctx, 6));
        t.setLayoutParams(lp);
        return t;
    }

    private LinearLayout primaryBtn(ThemeManager tm, String label) {
        LinearLayout b = UiHelper.hBox(ctx);
        b.setGravity(Gravity.CENTER);
        b.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 16)));
        b.setClickable(true);
        b.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 14));
        TextView t = UiHelper.text(ctx, label, 15.5f, tm.onAmber, Fonts.bold(ctx));
        t.setGravity(Gravity.CENTER);
        b.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiHelper.dp(ctx, 8), 0, UiHelper.dp(ctx, 8));
        b.setLayoutParams(lp);
        UiKit.pressScale(b);
        return b;
    }

    private TextView ghostBtn(ThemeManager tm, String label) {
        TextView b = UiHelper.text(ctx, label, 14.5f, tm.txt, Fonts.semi(ctx));
        b.setGravity(Gravity.CENTER);
        b.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 16)));
        b.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 13));
        b.setClickable(true);
        UiKit.pressScale(b);
        return b;
    }

    private View thumbView(String videoId, int wDp, int hDp) {
        ThemeManager tm = tm();
        FrameLayout box = new FrameLayout(ctx);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{tm.heroStart, tm.heroEnd});
        g.setCornerRadius(UiHelper.dp(ctx, 14));
        box.setBackground(g);
        final int rad = UiHelper.dp(ctx, 14);
        box.setClipToOutline(true);
        box.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), rad);
            }
        });
        box.setLayoutParams(UiHelper.lp(UiHelper.dp(ctx, wDp), UiHelper.dp(ctx, hDp)));
        android.widget.ImageView img = new android.widget.ImageView(ctx);
        img.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        img.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        box.addView(img);
        FrameLayout circ = new FrameLayout(ctx);
        circ.setBackground(tm.circle(0xB3000000, 0, 0));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(UiHelper.dp(ctx, 30), UiHelper.dp(ctx, 30));
        clp.gravity = Gravity.CENTER;
        circ.setLayoutParams(clp);
        TextView play = Icons.view(ctx, "play", 11, Color.WHITE);
        play.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        circ.addView(play);
        box.addView(circ);
        ClassesWidgets.loadThumb(img, videoId);
        return box;
    }

    private View colorTile(String iconKey, int bgColor, int sizeDp) {
        FrameLayout box = new FrameLayout(ctx);
        box.setBackground(tm().round(bgColor, UiHelper.dp(ctx, sizeDp * 0.32f)));
        LinearLayout.LayoutParams lp = UiHelper.lp(UiHelper.dp(ctx, sizeDp), UiHelper.dp(ctx, sizeDp));
        lp.setMargins(0, 0, UiHelper.dp(ctx, 12), 0);
        box.setLayoutParams(lp);
        TextView g = Icons.view(ctx, resolveIconKey(iconKey), sizeDp * 0.44f, Color.WHITE);
        g.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        box.addView(g);
        return box;
    }

    private String resolveIconKey(String key) {
        if (key == null || key.isEmpty()) return "book";
        switch (key) {
            case "science": return "flask";
            case "math": return "square-root-variable";
            case "ict": return "code";
            case "language": return "feather";
            case "business": return "briefcase";
            case "religion": return "book";
            case "other": return "star";
            default: return key;
        }
    }

    private void openPlayer(ClassesModels.Cls c, long startAt) {
        Intent i = new Intent(ctx, ClassesPlayerActivity.class);
        i.putExtra("class_id", c.id);
        i.putExtra("start_at", startAt);
        ((Activity) ctx).startActivityForResult(i, REQ_PLAYER);
    }

    // ---------- sheets / dialogs (SM styled) ----------
    private Dialog sheet(View content) {
        ThemeManager tm = tm();
        Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout wrap = UiHelper.vBox(ctx);
        GradientDrawable g = new GradientDrawable();
        g.setColor(tm.surface);
        float r = UiHelper.dp(ctx, 24);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        wrap.setBackground(g);
        int p = UiHelper.dp(ctx, 20);
        wrap.setPadding(p, UiHelper.dp(ctx, 12), p, UiHelper.dp(ctx, 20));
        View handle = new View(ctx);
        handle.setBackground(tm.round(tm.line, UiHelper.dp(ctx, 4)));
        LinearLayout.LayoutParams hp = UiHelper.lp(UiHelper.dp(ctx, 44), UiHelper.dp(ctx, 5));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.setMargins(0, 0, 0, UiHelper.dp(ctx, 14));
        handle.setLayoutParams(hp);
        wrap.addView(handle);
        wrap.addView(content);
        d.setContentView(wrap);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setGravity(Gravity.BOTTOM);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            w.setAttributes(lp);
        }
        return d;
    }

    private interface PickCb { void pick(int index); }

    private void listPicker(String title, List<String> labels, List<String> subs, final PickCb cb) {
        ThemeManager tm = tm();
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(txt(title, 18, tm.txt, true));
        ScrollView sv = new ScrollView(ctx);
        LinearLayout list = UiHelper.vBox(ctx);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.setMargins(0, UiHelper.dp(ctx, 10), 0, 0);
        list.setLayoutParams(llp);
        final Dialog d = sheet(col);
        for (int i = 0; i < labels.size(); i++) {
            final int idx = i;
            LinearLayout row = UiHelper.hBox(ctx);
            row.setPadding(0, UiHelper.dp(ctx, 12), 0, UiHelper.dp(ctx, 12));
            row.setClickable(true);
            LinearLayout texts = UiHelper.vBox(ctx);
            texts.setLayoutParams(UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            texts.addView(txt(labels.get(i), 14.5f, tm.txt, false));
            if (subs != null && subs.get(i) != null && !subs.get(i).isEmpty())
                texts.addView(txt(subs.get(i), 12, tm.txt3, false));
            row.addView(texts);
            list.addView(row);
            if (i < labels.size() - 1) list.addView(UiHelper.divider(ctx, tm.line));
            row.setOnClickListener(v -> { d.dismiss(); if (cb != null) cb.pick(idx); });
        }
        sv.addView(list);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 340)));
        col.addView(sv);
        d.show();
    }

    private void confirmSheet(String title, String message, String confirmText, final Runnable onConfirm) {
        ThemeManager tm = tm();
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(txt(title, 19, tm.txt, true));
        TextView m = txt(message, 13.5f, tm.txt2, false);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.setMargins(0, UiHelper.dp(ctx, 8), 0, UiHelper.dp(ctx, 14));
        m.setLayoutParams(mlp);
        col.addView(m);
        TextView del = UiHelper.text(ctx, confirmText, 15, Color.WHITE, Fonts.bold(ctx));
        del.setGravity(Gravity.CENTER);
        del.setBackground(tm.round(0xFFE11D48, UiHelper.dp(ctx, 16)));
        del.setPadding(0, UiHelper.dp(ctx, 14), 0, UiHelper.dp(ctx, 14));
        del.setClickable(true);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMargins(0, UiHelper.dp(ctx, 4), 0, UiHelper.dp(ctx, 8));
        del.setLayoutParams(dlp);
        col.addView(del);
        TextView keep = ghostBtn(tm, "বাতিল করুন");
        col.addView(keep);
        final Dialog d = sheet(col);
        del.setOnClickListener(v -> { d.dismiss(); if (onConfirm != null) onConfirm.run(); });
        keep.setOnClickListener(v -> d.dismiss());
        d.show();
    }

    // ---------- icon picker ----------
    private static final String[][] ICON_DEFS = {
            {"book", "বই"}, {"book-open", "খোলা বই"}, {"flask", "বিজ্ঞান"}, {"atom", "পরমাণু"},
            {"square-root-variable", "গণিত"}, {"code", "কোড/ICT"}, {"globe", "বিশ্ব"}, {"graduation-cap", "স্নাতক"},
            {"pen-nib", "কলম"}, {"pencil", "পেন্সিল"}, {"feather", "পালক"}, {"chart-line", "গ্রাফ"},
            {"chart-column", "বার চার্ট"}, {"bolt", "আইডিয়া"}, {"compass", "কম্পাস"}, {"clock", "ঘড়ি"},
            {"calendar", "ক্যালেন্ডার"}, {"palette", "আর্ট"}, {"music", "সংগীত"}, {"briefcase", "ব্যবসায়"},
            {"coins", "টাকা/ব্যাংক"}, {"shield-halved", "আইন/ঢাল"}, {"map", "মানচিত্র"}, {"trophy", "ট্রফি"},
            {"heart-pulse", "হার্ট"}, {"star", "স্টার"}, {"gear", "সেটিংস"}, {"brain", "মস্তিষ্ক"},
            {"leaf", "প্রকৃতি"}, {"scroll", "স্ক্রল"}, {"graduation-cap", "স্কুল"}, {"dna", "DNA"},
            {"target", "লক্ষ্য"}, {"camera", "ক্যামেরা"}, {"image", "ছবি"}, {"microchip", "চিপ"},
            {"house", "বাড়ি"}, {"bookmark", "বুকমার্ক"}, {"flag", "পতাকা"}, {"fire", "আগুন"},
            {"moon", "চাঁদ"}, {"sun", "সূর্য"}, {"key", "চাবি"}, {"shield-halved", "ঢাল"},
            {"mosque", "মসজিদ"}, {"cross", "ক্রস"}, {"dharmachakra", "ধর্মচক্র"}, {"utensils", "খাবার"},
            {"seedling", "চারা"}, {"database", "ডেটা"}, {"gauge-high", "মাপ"}, {"infinity", "অসীম"},
    };

    private String smIconKey(String defKey) {
        if (defKey.endsWith("-x")) return defKey.substring(0, defKey.length() - 2);
        return defKey;
    }

    private void iconPicker(String title, String currentKey, boolean allowNone, final String[] holder,
                            final Runnable onPicked) {
        final ThemeManager tm = tm();
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(txt(title, 19, tm.txt, true));
        final String[] pending = {currentKey == null ? "" : currentKey};
        final LinearLayout previewBox = UiHelper.hBox(ctx);
        final TextView previewLabel = txt("", 15, tm.txt, true);
        TextView previewSub = txt("আইকনে ট্যাপ করুন, তারপর নিশ্চিত করুন", 12, tm.txt3, false);
        LinearLayout pcol = UiHelper.vBox(ctx);
        pcol.addView(previewLabel);
        pcol.addView(previewSub);
        LinearLayout prow = UiHelper.hBox(ctx);
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        prlp.setMargins(0, UiHelper.dp(ctx, 12), 0, UiHelper.dp(ctx, 8));
        prow.setLayoutParams(prlp);
        prow.addView(previewBox);
        prow.addView(pcol);
        col.addView(prow);

        final LinearLayout grid = UiHelper.vBox(ctx);
        ScrollView sv = new ScrollView(ctx);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 312)));
        sv.addView(grid);
        col.addView(sv);

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            previewBox.removeAllViews();
            String pk = pending[0].isEmpty() ? "ban" : resolveIconKey(pending[0]);
            String plabel = "কোনো আইকন নয় (নম্বর)";
            for (String[] def : ICON_DEFS) {
                if (smIconKey(def[0]).equals(pk)) { plabel = def[1]; break; }
            }
            previewLabel.setText(plabel);
            FrameLayout tile = new FrameLayout(ctx);
            tile.setBackground(tm.heroBg(UiHelper.dp(ctx, 16)));
            tile.setLayoutParams(UiHelper.lp(UiHelper.dp(ctx, 54), UiHelper.dp(ctx, 54)));
            ((LinearLayout.LayoutParams) tile.getLayoutParams()).setMargins(0, 0, UiHelper.dp(ctx, 12), 0);
            TextView g = Icons.view(ctx, pk, 24, Color.WHITE);
            g.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            tile.addView(g);
            previewBox.addView(tile);

            grid.removeAllViews();
            int screenDp = (int) (ctx.getResources().getDisplayMetrics().widthPixels / ctx.getResources().getDisplayMetrics().density);
            int cols = Math.max(4, Math.min(6, screenDp / 60));
            int tileDp = Math.max(40, Math.min(52, (screenDp - 56) / cols - 8));
            List<String[]> defs = new ArrayList<>();
            if (allowNone) defs.add(new String[]{"ban-skip", "নম্বর"});
            defs.addAll(java.util.Arrays.asList(ICON_DEFS));
            LinearLayout rowL = null;
            int inRow = 0;
            for (final String[] def : defs) {
                final String key = "ban-skip".equals(def[0]) ? "" : smIconKey(def[0]);
                final String glyphKey = key.isEmpty() ? "ban" : key;
                if (rowL == null || inRow == 0) {
                    rowL = UiHelper.hBox(ctx);
                    grid.addView(rowL);
                }
                final boolean sel = key.equals(pending[0]);
                FrameLayout cell = new FrameLayout(ctx);
                cell.setBackground(sel ? tm.heroBg(UiHelper.dp(ctx, 14))
                        : tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
                LinearLayout.LayoutParams clp = UiHelper.lp(UiHelper.dp(ctx, tileDp), UiHelper.dp(ctx, tileDp));
                clp.setMargins(UiHelper.dp(ctx, 3), UiHelper.dp(ctx, 3), UiHelper.dp(ctx, 3), UiHelper.dp(ctx, 3));
                cell.setLayoutParams(clp);
                cell.setClickable(true);
                UiKit.pressScale(cell);
                TextView cg = Icons.view(ctx, glyphKey, tileDp * 0.44f, sel ? Color.WHITE : tm.txt);
                cg.setLayoutParams(new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                cell.addView(cg);
                cell.setOnClickListener(v -> { pending[0] = key; rebuild[0].run(); });
                rowL.addView(cell);
                inRow++;
                if (inRow == cols) inRow = 0;
            }
        };
        rebuild[0].run();

        LinearLayout confirm = primaryBtn(tm, "এই আইকন ব্যবহার করুন");
        col.addView(confirm);
        final Dialog d = sheet(col);
        confirm.setOnClickListener(v -> {
            d.dismiss();
            holder[0] = pending[0];
            if (onPicked != null) onPicked.run();
        });
        d.show();
    }

    // ---------- syllabus helpers ----------
    private SyllabusData.Subject findSyllabusSubject(String smsId) {
        if (host.activeSyllabus() == null) return null;
        for (SyllabusData.Subject s : host.activeSyllabus()) if (s.id.equals(smsId)) return s;
        return null;
    }

    private SyllabusData.Subject findSyllabusSubjectOf(String chapterId) {
        if (host.activeSyllabus() == null) return null;
        for (SyllabusData.Subject s : host.activeSyllabus())
            for (SyllabusData.Chapter c : s.chapters) if (c.id.equals(chapterId)) return s;
        return null;
    }

    private String kindForIndex(int i) { return TILE_KINDS[Math.abs(i) % TILE_KINDS.length]; }

    // ---------- HOME ----------
    private void screenHome(ThemeManager tm, ClassesStore store) {
        root.addView(UiKit.screenHeader(ctx, tm, "ক্লাস", "ভিডিও ক্লাস · তোমার অগ্রগতি"));

        ClassesModels.Cls cont = store.continueClass();
        if (cont != null) {
            LinearLayout hero = UiKit.heroBox(ctx, tm);
            LinearLayout row = UiHelper.hBox(ctx);
            View thumb = thumbView(cont.videoId, 104, 64);
            LinearLayout.LayoutParams tlp = (LinearLayout.LayoutParams) thumb.getLayoutParams();
            tlp.setMargins(0, 0, UiHelper.dp(ctx, 14), 0);
            thumb.setLayoutParams(tlp);
            row.addView(thumb);
            LinearLayout texts = UiHelper.vBox(ctx);
            texts.setLayoutParams(UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            texts.addView(UiHelper.text(ctx, "চালিয়ে যান", 11, Color.parseColor("#C7CCF5"), Fonts.bold(ctx)));
            TextView ct = UiHelper.text(ctx, cont.title, 18, Color.WHITE, Fonts.bold(ctx));
            ct.setMaxLines(2);
            texts.addView(ct);
            String sub = "";
            ClassesModels.Subject s = store.subject(cont.subjectId);
            if (s != null) sub = s.name;
            if (cont.durationSec > 0) {
                long leftSec = Math.max(0, cont.durationSec - cont.positionSec);
                sub += (sub.isEmpty() ? "" : " • ") + UiKit.bnDuration(leftSec) + " বাকি";
            }
            texts.addView(UiHelper.text(ctx, sub, 12, Color.parseColor("#D8DBF7"), Fonts.reg(ctx)));
            row.addView(texts);
            FrameLayout playCirc = new FrameLayout(ctx);
            playCirc.setBackground(tm.circle(Color.WHITE, 0, 0));
            playCirc.setLayoutParams(UiHelper.lp(UiHelper.dp(ctx, 52), UiHelper.dp(ctx, 52)));
            TextView playIc = Icons.view(ctx, "play", 18, tm.heroMid);
            playIc.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            playCirc.addView(playIc);
            playCirc.setClickable(true);
            final String cid = cont.id;
            final long cpos = cont.positionSec;
            playCirc.setOnClickListener(v -> { ClassesModels.Cls cc = store.cls(cid); if (cc != null) openPlayer(cc, cpos); });
            row.addView(playCirc);
            hero.addView(row);
            LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 8));
            pbLp.setMargins(0, UiHelper.dp(ctx, 12), 0, 0);
            LinearLayout pb = UiKit.progressBar(ctx, tm, store.percent(cont) / 100f);
            pb.setLayoutParams(pbLp);
            hero.addView(pb);
            hero.setClickable(true);
            hero.setOnClickListener(v -> { ClassesModels.Cls cc = store.cls(cid); if (cc != null) openPlayer(cc, cpos); });
            LinearLayout.LayoutParams herolp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            herolp.setMargins(0, UiHelper.dp(ctx, 14), 0, UiHelper.dp(ctx, 6));
            hero.setLayoutParams(herolp);
            root.addView(hero);
        }

        // overview mini-stats
        LinearLayout ov = UiKit.cardBox(ctx, tm, 16);
        LinearLayout r1 = UiHelper.hBox(ctx);
        r1.addView(statCol(tm, SyllabusData.bn(store.subjects.size()), "সাবজেক্ট"));
        r1.addView(vDivider(tm));
        r1.addView(statCol(tm, SyllabusData.bn(store.topics.size()), "টপিক"));
        r1.addView(vDivider(tm));
        r1.addView(statCol(tm, SyllabusData.bn(store.classes.size()), "ক্লাস"));
        ov.addView(r1);
        View ovDiv = new View(ctx);
        ovDiv.setBackgroundColor(tm.line);
        LinearLayout.LayoutParams odLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 1));
        odLp.setMargins(0, UiHelper.dp(ctx, 14), 0, UiHelper.dp(ctx, 12));
        ovDiv.setLayoutParams(odLp);
        ov.addView(ovDiv);
        LinearLayout r2 = UiHelper.hBox(ctx);
        r2.addView(statCol(tm, SyllabusData.bn(store.completedCount()), "সম্পন্ন"));
        r2.addView(vDivider(tm));
        r2.addView(statCol(tm, SyllabusData.bn(store.classes.size() - store.completedCount()), "বাকি"));
        ov.addView(r2);
        // total study time: full-width strip (long duration text never wraps)
        LinearLayout studyStrip = UiHelper.hBox(ctx);
        LinearLayout.LayoutParams ssLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ssLp.setMargins(0, UiHelper.dp(ctx, 14), 0, 0);
        studyStrip.setLayoutParams(ssLp);
        studyStrip.addView(Icons.view(ctx, "stopwatch", 18, tm.brand));
        studyStrip.addView(UiHelper.hSpacer(ctx, 8));
        studyStrip.addView(UiHelper.text(ctx, "মোট পড়ার সময়", 13.5f, tm.txt2, Fonts.semi(ctx)));
        View stripSpacer = new View(ctx);
        stripSpacer.setLayoutParams(UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        studyStrip.addView(stripSpacer);
        TextView studyVal = UiHelper.text(ctx, UiKit.bnDuration(store.totalWatchedSec()),
            16.5f, tm.txt, Fonts.numBold(ctx));
        studyVal.setMaxLines(1);
        studyVal.setEllipsize(android.text.TextUtils.TruncateAt.END);
        studyStrip.addView(studyVal);
        ov.addView(studyStrip);
        addCard(ov, 4);

        // syllabus-linked section
        root.addView(sectionLabel("আমার সিলেবাসের ভিডিও"));
        List<SyllabusData.Subject> syllabus = host.activeSyllabus();
        if (syllabus == null || syllabus.isEmpty()) {
            LinearLayout c = UiKit.cardBox(ctx, tm, 16);
            c.addView(txt("এখনো সিলেবাস সিলেক্ট করা হয়নি", 14.5f, tm.txt, true));
            c.addView(UiHelper.spacer(ctx, 4));
            c.addView(txt("সিলেবাস ট্যাবে গিয়ে তোমার ক্লাস/গ্রুপ ও সাবজেক্ট সিলেক্ট করো — সেই অধ্যায়গুলোতেই এখানে ভিডিও যোগ করা যাবে।", 12.5f, tm.txt2, false));
            addCard(c, 10);
        } else {
            int idx = 0;
            for (final SyllabusData.Subject sms : syllabus) {
                int vids = 0;
                for (SyllabusData.Chapter ch : sms.chapters) vids += store.videoCountForChapter(ch.id);
                LinearLayout row = UiKit.rowCard(ctx, tm, kindForIndex(idx), sms.icon == null || sms.icon.isEmpty() ? "book" : sms.icon,
                        sms.subject,
                        sms.chapters.size() + " অধ্যায়" + (vids > 0 ? " • " + vids + "টি ভিডিও" : " • কোনো ভিডিও নেই"),
                        "chevron");
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.setMargins(0, 0, 0, UiHelper.dp(ctx, 10));
                row.setLayoutParams(rlp);
                final String sid = sms.id;
                row.setOnClickListener(v -> { UiHelper.buzz(ctx, 6); push("syllabusSubject:" + sid); });
                root.addView(row);
                idx++;
            }
        }

        // personal subjects
        root.addView(sectionLabel("আমার সাবজেক্ট"));
        List<ClassesModels.Subject> mine = new ArrayList<>();
        for (ClassesModels.Subject s : store.subjects) if (s.linkedSubjectId == null || s.linkedSubjectId.isEmpty()) mine.add(s);
        if (mine.isEmpty()) {
            LinearLayout c = UiKit.cardBox(ctx, tm, 16);
            c.addView(txt("নিজের সাবজেক্ট তৈরি করো", 14.5f, tm.txt, true));
            c.addView(UiHelper.spacer(ctx, 4));
            c.addView(txt("সিলেবাসের বাইরের যেকোনো YouTube ক্লাস নিজের সাবজেক্ট ও টপিকে সাজিয়ে রাখতে পারো।", 12.5f, tm.txt2, false));
            addCard(c, 10);
        } else {
            for (final ClassesModels.Subject s : mine) {
                root.addView(subjectRow(tm, store, s));
            }
        }

        if (!store.classes.isEmpty()) {
            root.addView(sectionLabel("সাম্প্রতিক ক্লাস"));
            for (ClassesModels.Cls c : store.recentClasses(3)) root.addView(classRow(tm, store, c, true));
        }

        LinearLayout addClass = primaryBtn(tm, "+ ভিডিও ক্লাস যোগ করুন");
        addClass.setOnClickListener(v -> startAddClass(tm, store, "", "", ""));
        root.addView(addClass);
        TextView bulk = ghostBtn(tm, "বাল্ক ইমপোর্ট (একসাথে অনেক লিংক)");
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp2.setMargins(0, 0, 0, UiHelper.dp(ctx, 8));
        bulk.setLayoutParams(blp2);
        bulk.setOnClickListener(v -> push("bulk"));
        root.addView(bulk);
        if (!store.sessions.isEmpty() || !store.classes.isEmpty()) {
            LinearLayout hc = UiKit.cardBox(ctx, tm, 6);
            hc.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 4));
            hc.addView(settingsRowSimple(tm, "clock", "ওয়াচ হিস্টোরি",
                    store.sessions.size() + "টি সেশন", () -> push("history")));
            addCard(hc, 8);
        }

        LinearLayout backupRow = UiHelper.hBox(ctx);
        TextView expBtn = ghostBtn(tm, "ব্যাকআপ এক্সপোর্ট");
        LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        ebLp.setMargins(0, UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 4));
        expBtn.setLayoutParams(ebLp);
        expBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, "studyflow-classes-backup.json");
            try { ((Activity) ctx).startActivityForResult(i, REQ_CLASSES_EXPORT); }
            catch (Exception e) { host.toast("ফাইল পিকার পাওয়া যায়নি", "warn"); }
        });
        backupRow.addView(expBtn);
        TextView impBtn = ghostBtn(tm, "ব্যাকআপ ইমপোর্ট");
        LinearLayout.LayoutParams ibLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        ibLp.setMargins(UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 4), 0, UiHelper.dp(ctx, 4));
        impBtn.setLayoutParams(ibLp);
        impBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            try { ((Activity) ctx).startActivityForResult(i, REQ_CLASSES_IMPORT); }
            catch (Exception e) { host.toast("ফাইল পিকার পাওয়া যায়নি", "warn"); }
        });
        backupRow.addView(impBtn);
        root.addView(backupRow);
    }

    private View settingsRowSimple(ThemeManager tm, String icon, String title, String sub, Runnable action) {
        LinearLayout row = UiHelper.hBox(ctx);
        row.setPadding(0, UiHelper.dp(ctx, 12), 0, UiHelper.dp(ctx, 12));
        row.setClickable(true);
        row.setOnClickListener(v -> action.run());
        row.addView(UiKit.iconTile(ctx, tm, "indigo", icon, 17, 42));
        row.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout texts = UiHelper.vBox(ctx);
        texts.setLayoutParams(UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        texts.addView(txt(title, 14.5f, tm.txt, true));
        texts.addView(txt(sub, 12, tm.txt2, false));
        row.addView(texts);
        row.addView(Icons.view(ctx, "chevron-right", 14, tm.txt3));
        return row;
    }

    private View subjectRow(final ThemeManager tm, final ClassesStore store, final ClassesModels.Subject s) {
        LinearLayout card = UiKit.cardBox(ctx, tm, 14);
        LinearLayout row = UiHelper.hBox(ctx);
        row.addView(colorTile(s.icon, s.color, 50));
        LinearLayout texts = UiHelper.vBox(ctx);
        texts.setLayoutParams(UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        texts.addView(txt(s.name, 15.5f, tm.txt, true));
        int tc = store.topicsOf(s.id).size();
        int cc = store.classesOfSubject(s.id).size();
        String sub = tc + " টপিক • " + cc + " ক্লাস";
        if (s.desc != null && !s.desc.isEmpty()) sub = s.desc;
        texts.addView(txt(sub, 12, tm.txt2, false));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 8));
        pbLp.setMargins(0, UiHelper.dp(ctx, 8), 0, 0);
        LinearLayout pb = UiKit.progressBar(ctx, tm, store.subjectPercent(s.id) / 100f);
        pb.setLayoutParams(pbLp);
        texts.addView(pb);
        row.addView(texts);
        TextView menu = txt("⋮", 20, tm.txt3, true);
        menu.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 8));
        menu.setClickable(true);
        menu.setOnClickListener(v -> subjectMenu(tm, store, s));
        row.addView(menu);
        card.addView(row);
        card.setClickable(true);
        card.setOnClickListener(v -> { UiHelper.buzz(ctx, 6); push("subject:" + s.id); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, UiHelper.dp(ctx, 10));
        card.setLayoutParams(lp);
        UiKit.pressScale(card);
        return card;
    }

    private void subjectMenu(final ThemeManager tm, final ClassesStore store, final ClassesModels.Subject s) {
        List<String> opts = new ArrayList<>();
        Collections.addAll(opts, "খুলুন", "এডিট করুন", "ডিলিট করুন");
        listPicker(s.name, opts, null, idx -> {
            if (idx == 0) push("subject:" + s.id);
            else if (idx == 1) showSubjectSheet(tm, store, s, null, null);
            else confirmSheet("ডিলিট করুন?", "\"" + s.name + "\" ও এর সব টপিক ও ক্লাস মুছে যাবে।", "ডিলিট করুন", () -> {
                store.deleteSubject(s.id);
                host.toast("সাবজেক্ট ডিলিট হয়েছে", "ok");
                render();
            });
        });
    }

    // ---------- syllabus subject / chapter ----------
    private void screenSyllabusSubject(ThemeManager tm, ClassesStore store, String smsId) {
        SyllabusData.Subject sms = findSyllabusSubject(smsId);
        if (sms == null) {
            root.addView(backHeader(tm, "সিলেবাস", ""));
            root.addView(txt("এই সাবজেক্ট পাওয়া যায়নি।", 14, tm.txt2, false));
            return;
        }
        root.addView(backHeader(tm, sms.subject, sms.chapters.size() + "টি অধ্যায়"));
        int idx = 0;
        for (final SyllabusData.Chapter ch : sms.chapters) {
            AppState.ChapterProgress p = host.state().prog(ch.id);
            int vids = store.videoCountForChapter(ch.id);
            LinearLayout rowCard = UiKit.rowCard(ctx, tm, kindForIndex(idx), ch.icon == null || ch.icon.isEmpty() ? "book" : ch.icon,
                    ch.name,
                    (vids > 0 ? vids + "টি ভিডিও • " : "কোনো ভিডিও নেই • ") + "স্টেপ " + SyllabusData.bn(p.stepsDone()) + "/৬ সম্পন্ন",
                    "chevron");
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, 0, 0, UiHelper.dp(ctx, 10));
            rowCard.setLayoutParams(rlp);
            final String cid = ch.id;
            rowCard.setOnClickListener(v -> { UiHelper.buzz(ctx, 6); push("chapter:" + cid); });
            root.addView(rowCard);
            idx++;
        }
    }

    private void screenChapter(ThemeManager tm, ClassesStore store, String chapterId) {
        SyllabusData.Chapter ch = host.chapterIndex() != null ? host.chapterIndex().get(chapterId) : null;
        SyllabusData.Subject sms = findSyllabusSubjectOf(chapterId);
        if (ch == null) {
            root.addView(backHeader(tm, "অধ্যায়", ""));
            root.addView(txt("এই অধ্যায় পাওয়া যায়নি।", 14, tm.txt2, false));
            return;
        }
        root.addView(backHeader(tm, ch.name, sms != null ? sms.subject : ""));
        List<ClassesModels.Cls> list = store.classesForChapter(chapterId);
        if (list.isEmpty()) {
            LinearLayout c = UiKit.cardBox(ctx, tm, 18);
            c.addView(txt("এই অধ্যায়ে কোনো ভিডিও ক্লাস নেই", 15, tm.txt, true));
            c.addView(UiHelper.spacer(ctx, 4));
            c.addView(txt("YouTube লিংক যোগ করলেই তা এখানে এবং সিলেবাসের এই অধ্যায়ের সাথে যুক্ত হয়ে দেখাবে।", 12.5f, tm.txt2, false));
            addCard(c, 10);
        } else {
            for (ClassesModels.Cls c : list) root.addView(classRow(tm, store, c, false));
        }
        LinearLayout add = primaryBtn(tm, "+ এই অধ্যায়ে ভিডিও যোগ করুন");
        final String fc = chapterId;
        add.setOnClickListener(v -> openAddForChapter(fc));
        root.addView(add);
        TextView hint = txt("ভিডিও ৯২% দেখলেই অধ্যায়ের থিওরি স্টেপ স্বয়ংক্রিয়ভাবে সম্পন্ন হবে।", 12, tm.txt3, false);
        root.addView(hint);
    }

    // ---------- subject detail (personal / linked mirror) ----------
    private void screenSubject(ThemeManager tm, ClassesStore store, String subjectId) {
        final ClassesModels.Subject subj = store.subject(subjectId);
        if (subj == null) {
            root.addView(backHeader(tm, "সাবজেক্ট", ""));
            root.addView(txt("এই সাবজেক্ট পাওয়া যায়নি।", 14, tm.txt2, false));
            return;
        }
        root.addView(backHeader(tm, subj.name, subj.desc));
        int pct = store.subjectPercent(subj.id);
        int totalCls = store.classesOfSubject(subj.id).size();
        int done = store.subjectCompleted(subj.id);
        long studied = 0;
        for (ClassesModels.Cls c : store.classesOfSubject(subj.id)) studied += c.watchedSec;
        LinearLayout hero = UiKit.heroBox(ctx, tm);
        hero.addView(UiHelper.text(ctx, SyllabusData.bn(pct) + "% সম্পন্ন", 23, Color.WHITE, Fonts.bold(ctx)));
        hero.addView(UiHelper.text(ctx, done + "/" + totalCls + " ক্লাস • " + UiKit.bnDuration(studied) + " পড়া হয়েছে", 13, Color.parseColor("#D8DBF7"), Fonts.reg(ctx)));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 8));
        pbLp.setMargins(0, UiHelper.dp(ctx, 12), 0, 0);
        LinearLayout pb = UiKit.progressBar(ctx, tm, pct / 100f);
        pb.setLayoutParams(pbLp);
        hero.addView(pb);
        LinearLayout.LayoutParams herolp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        herolp.setMargins(0, 0, 0, UiHelper.dp(ctx, 12));
        hero.setLayoutParams(herolp);
        root.addView(hero);

        LinearLayout topicsHead = UiHelper.hBox(ctx);
        topicsHead.addView(txt("টপিকসমূহ", 16.5f, tm.txt, true));
        topicsHead.addView(weightSpacer());
        TextView addTopic = UiKit.chip(ctx, tm, "+ টপিক", true);
        addTopic.setMinHeight(UiHelper.dp(ctx, 38));
        addTopic.setOnClickListener(v -> showTopicSheet(tm, store, subj, null));
        topicsHead.addView(addTopic);
        LinearLayout.LayoutParams thLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        thLp.setMargins(0, UiHelper.dp(ctx, 6), 0, UiHelper.dp(ctx, 8));
        topicsHead.setLayoutParams(thLp);
        root.addView(topicsHead);

        List<ClassesModels.Topic> topics = store.topicsOf(subj.id);
        if (topics.isEmpty()) {
            LinearLayout c = UiKit.cardBox(ctx, tm, 16);
            c.addView(txt("কোনো টপিক নেই", 14.5f, tm.txt, true));
            c.addView(txt("টপিক যোগ করে ক্লাসগুলো অধ্যায় অনুযায়ী সাজাও।", 12.5f, tm.txt2, false));
            addCard(c, 8);
        } else {
            final LinearLayout tl = UiHelper.vBox(ctx);
            root.addView(tl);
            final Runnable rebuildTopics = () -> {
                tl.removeAllViews();
                for (final ClassesModels.Topic tp : store.topicsOf(subj.id)) {
                    tl.addView(topicRow(tm, store, subj, tp, () -> render()));
                }
            };
            rebuildTopics.run();
        }
        LinearLayout addTopic2 = primaryBtn(tm, "+ নতুন টপিক যোগ করুন");
        addTopic2.setOnClickListener(v -> showTopicSheet(tm, store, subj, null));
        root.addView(addTopic2);
    }

    private View topicRow(final ThemeManager tm, final ClassesStore store, final ClassesModels.Subject subj,
                          final ClassesModels.Topic tp, final Runnable refresh) {
        LinearLayout card = UiKit.cardBox(ctx, tm, 14);
        card.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12));
        LinearLayout row = UiHelper.hBox(ctx);
        if (tp.icon != null && !tp.icon.isEmpty() && !tp.icon.equals("ban")) {
            row.addView(colorTile(tp.icon, subj.color, 44));
        } else {
            TextView num = UiHelper.text(ctx, String.valueOf(tp.serial), 16, Color.WHITE, Fonts.bold(ctx));
            num.setGravity(Gravity.CENTER);
            num.setBackground(tm.round(subj.color, UiHelper.dp(ctx, 14)));
            LinearLayout.LayoutParams nlp = UiHelper.lp(UiHelper.dp(ctx, 44), UiHelper.dp(ctx, 44));
            nlp.setMargins(0, 0, UiHelper.dp(ctx, 12), 0);
            num.setLayoutParams(nlp);
            row.addView(num);
        }
        LinearLayout texts = UiHelper.vBox(ctx);
        texts.setLayoutParams(UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        texts.addView(txt(tp.serial + ". " + tp.name, 15, tm.txt, true));
        List<ClassesModels.Cls> cl = store.classesOfTopic(tp.id);
        String sub = cl.isEmpty() ? "কোনো ক্লাস নেই" : store.topicCompleted(tp.id) + "/" + cl.size() + " ক্লাস সম্পন্ন";
        texts.addView(txt(sub, 12, tm.txt2, false));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 7));
        pbLp.setMargins(0, UiHelper.dp(ctx, 7), 0, 0);
        LinearLayout pb = UiKit.progressBar(ctx, tm, store.topicPercent(tp.id) / 100f);
        pb.setLayoutParams(pbLp);
        texts.addView(pb);
        row.addView(texts);
        TextView up = txt("↑", 17, tm.txt3, true);
        up.setPadding(UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 8));
        up.setClickable(true);
        up.setOnClickListener(v -> { moveTopic(store, tp, -1); if (refresh != null) refresh.run(); else render(); });
        TextView down = txt("↓", 17, tm.txt3, true);
        down.setPadding(UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 8));
        down.setClickable(true);
        down.setOnClickListener(v -> { moveTopic(store, tp, 1); if (refresh != null) refresh.run(); else render(); });
        row.addView(up);
        row.addView(down);
        TextView menu = txt("⋮", 19, tm.txt3, true);
        menu.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 8));
        menu.setClickable(true);
        menu.setOnClickListener(v -> {
            List<String> opts = new ArrayList<>();
            Collections.addAll(opts, "খুলুন", "এডিট করুন", "ডিলিট করুন");
            listPicker(tp.name, opts, null, idx -> {
                if (idx == 0) push("topic:" + tp.id);
                else if (idx == 1) showTopicSheet(tm, store, subj, tp);
                else confirmSheet("টপিক ডিলিট করুন?", "\"" + tp.name + "\" এর ক্লাস মুছে যাবে।", "ডিলিট করুন", () -> {
                    store.deleteTopic(tp.id);
                    host.toast("টপিক ডিলিট হয়েছে", "ok");
                    render();
                });
            });
        });
        row.addView(menu);
        card.addView(row);
        card.setClickable(true);
        card.setOnClickListener(v -> { UiHelper.buzz(ctx, 6); push("topic:" + tp.id); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, UiHelper.dp(ctx, 10));
        card.setLayoutParams(lp);
        return card;
    }

    private void moveTopic(ClassesStore store, ClassesModels.Topic tp, int dir) {
        List<ClassesModels.Topic> list = store.topicsOf(tp.subjectId);
        int idx = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(tp.id)) idx = i;
        int swap = idx + dir;
        if (idx < 0 || swap < 0 || swap >= list.size()) return;
        list.remove(idx);
        list.add(swap, tp);
        for (int i = 0; i < list.size(); i++) list.get(i).serial = i + 1;
        store.save();
    }

    private void screenTopicClasses(ThemeManager tm, ClassesStore store, String topicId) {
        final ClassesModels.Topic topic = store.topic(topicId);
        if (topic == null) {
            root.addView(backHeader(tm, "টপিক", ""));
            root.addView(txt("এই টপিক পাওয়া যায়নি।", 14, tm.txt2, false));
            return;
        }
        ClassesModels.Subject subj = store.subject(topic.subjectId);
        root.addView(backHeader(tm, topic.name,
                (subj == null ? "" : subj.name + " • ") + store.topicCompleted(topic.id) + "/" + store.classesOfTopic(topic.id).size() + " সম্পন্ন"));
        List<ClassesModels.Cls> list = store.classesOfTopic(topicId);
        if (list.isEmpty()) {
            LinearLayout c = UiKit.cardBox(ctx, tm, 18);
            c.addView(txt("এই টপিকে কোনো ক্লাস নেই", 15, tm.txt, true));
            c.addView(txt("YouTube লিংক যোগ করে প্রথম ক্লাস শুরু করো।", 12.5f, tm.txt2, false));
            addCard(c, 10);
        } else {
            for (ClassesModels.Cls c : list) root.addView(classRow(tm, store, c, false));
        }
        LinearLayout add = primaryBtn(tm, "+ ক্লাস যোগ করুন");
        add.setOnClickListener(v -> push("addClass:" + topic.subjectId + ":" + topicId + ":" + dash(topic.linkedChapterId)));
        root.addView(add);
    }

    private static String dash(String s) { return (s == null || s.isEmpty()) ? "-" : s; }

    // ---------- class rows ----------
    private View classRow(final ThemeManager tm, final ClassesStore store, final ClassesModels.Cls c, boolean showMeta) {
        LinearLayout card = UiKit.cardBox(ctx, tm, 12);
        card.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 12));
        LinearLayout row = UiHelper.hBox(ctx);
        View thumb = thumbView(c.videoId, 78, 50);
        LinearLayout.LayoutParams tlp = (LinearLayout.LayoutParams) thumb.getLayoutParams();
        tlp.setMargins(0, 0, UiHelper.dp(ctx, 12), 0);
        thumb.setLayoutParams(tlp);
        row.addView(thumb);
        LinearLayout texts = UiHelper.vBox(ctx);
        texts.setLayoutParams(UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        texts.addView(txt(c.title, 15, tm.txt, true));
        String sub = "";
        if (showMeta) {
            ClassesModels.Subject s = store.subject(c.subjectId);
            if (s != null) sub = s.name + " • ";
        } else if (c.syllabusChapterId != null && !c.syllabusChapterId.isEmpty()) {
            sub = "সিলেবাস • ";
        }
        sub += c.durationSec > 0 ? ClassesStore.fmtClock(c.durationSec) + " • " : "";
        sub += ClassesStore.status(c);
        texts.addView(txt(sub, 12, tm.txt2, false));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 7));
        pbLp.setMargins(0, UiHelper.dp(ctx, 7), 0, 0);
        LinearLayout pb = UiKit.progressBar(ctx, tm, ClassesStore.percent(c) / 100f);
        pb.setLayoutParams(pbLp);
        texts.addView(pb);
        row.addView(texts);
        if (c.completed) {
            TextView tick = Icons.view(ctx, "circle-check", 17, tm.green);
            tick.setPadding(UiHelper.dp(ctx, 4), 0, UiHelper.dp(ctx, 2), 0);
            row.addView(tick);
        }
        TextView menu = txt("⋮", 20, tm.txt3, true);
        menu.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 8));
        menu.setClickable(true);
        menu.setOnClickListener(v -> classMenu(tm, store, c));
        row.addView(menu);
        card.addView(row);
        card.setClickable(true);
        card.setOnClickListener(v -> openPlayer(c, c.positionSec));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, UiHelper.dp(ctx, 10));
        card.setLayoutParams(lp);
        UiKit.pressScale(card);
        return card;
    }

    private void classMenu(final ThemeManager tm, final ClassesStore store, final ClassesModels.Cls c) {
        List<String> opts = new ArrayList<>();
        Collections.addAll(opts, "ক্লাস খুলুন", "অগ্রগতি দেখুন",
                c.completed ? "সম্পন্ন বাতিল করুন" : "সম্পন্ন চিহ্নিত করুন", "এডিট করুন", "ডিলিট করুন");
        listPicker(c.title, opts, null, idx -> {
            if (idx == 0) openPlayer(c, c.positionSec);
            else if (idx == 1) push("progress:" + c.id);
            else if (idx == 2) {
                c.completed = !c.completed;
                c.completedAt = c.completed ? System.currentTimeMillis() : 0;
                store.save();
                host.toast(c.completed ? "সম্পন্ন চিহ্নিত হয়েছে" : "সম্পন্ন বাতিল হয়েছে", "ok");
                applyCompletionToChapter(c);
                render();
            } else if (idx == 3) push("editClass:" + c.id);
            else confirmSheet("ক্লাস ডিলিট করুন?", "\"" + c.title + "\" মুছে যাবে।", "ডিলিট করুন", () -> {
                store.deleteClass(c.id);
                host.toast("ক্লাস ডিলিট হয়েছে", "ok");
                render();
            });
        });
    }

    private void applyCompletionToChapter(ClassesModels.Cls c) {
        if (c == null || !c.completed || c.syllabusChapterId == null || c.syllabusChapterId.isEmpty()) return;
        try {
            AppState.ChapterProgress p = host.state().prog(c.syllabusChapterId);
            if (p != null && !p.getStep("theory")) {
                p.setStep("theory", true);
                host.save(false);
                host.refreshStatsOnly();
            }
        } catch (Exception ignored) {}
    }

    // ---------- all classes ----------
    private void screenAllClasses(ThemeManager tm, final ClassesStore store) {
        root.addView(UiKit.screenHeader(ctx, tm, "সব ক্লাস", store.classes.size() + "টি ক্লাস"));
        root.addView(backHeaderSpacer(tm));
        final EditText search = styledInput("ক্লাস খুঁজুন");
        root.addView(search);
        final LinearLayout chipsRow = UiHelper.hBox(ctx);
        final LinearLayout listBox = UiHelper.vBox(ctx);
        listBox.setClipChildren(false);
        final String[] filters = {"সব", "চলছে", "সম্পন্ন", "শুরু হয়নি"};
        final Runnable[] refresh = new Runnable[1];
        final Runnable[] rebuildChips = new Runnable[1];
        refresh[0] = () -> {
            listBox.removeAllViews();
            String q = search.getText().toString().toLowerCase(Locale.US);
            List<ClassesModels.Cls> filtered = new ArrayList<>();
            for (ClassesModels.Cls c : store.classes) {
                String st = ClassesStore.status(c);
                String want = "সব".equals(classFilter) ? null
                        : "চলছে".equals(classFilter) ? "In progress"
                        : "সম্পন্ন".equals(classFilter) ? "Completed" : "Not started";
                if (want != null && !want.equals(st)) continue;
                if (!q.isEmpty() && !c.title.toLowerCase(Locale.US).contains(q)) {
                    ClassesModels.Subject s = store.subject(c.subjectId);
                    if (s == null || !s.name.toLowerCase(Locale.US).contains(q)) continue;
                }
                filtered.add(c);
            }
            Collections.sort(filtered, (a, b) -> Long.compare(Math.max(b.lastWatchedAt, b.createdAt), Math.max(a.lastWatchedAt, a.createdAt)));
            if (filtered.isEmpty()) {
                LinearLayout ec = UiKit.cardBox(ctx, tm, 18);
                ec.addView(txt(store.classes.isEmpty() ? "কোনো ক্লাস নেই" : "কোনো ক্লাস পাওয়া যায়নি", 15, tm.txt, true));
                ec.addView(txt("YouTube লিংক যোগ করে প্রথম ক্লাস শুরু করো।", 12.5f, tm.txt2, false));
                LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                elp.setMargins(0, 0, 0, UiHelper.dp(ctx, 10));
                ec.setLayoutParams(elp);
                listBox.addView(ec);
            } else {
                for (ClassesModels.Cls c : filtered) listBox.addView(classRow(tm, store, c, true));
            }
        };
        rebuildChips[0] = () -> {
            chipsRow.removeAllViews();
            for (String f : filters) {
                TextView chip = UiKit.chip(ctx, tm, f, f.equals(classFilter));
                chip.setBackground(f.equals(classFilter)
                        ? tm.round(tm.chipOnBg, UiHelper.dp(ctx, 14))
                        : tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
                chip.setMinHeight(UiHelper.dp(ctx, 42));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10));
                chip.setLayoutParams(lp);
                final String ff = f;
                chip.setOnClickListener(v -> { classFilter = ff; rebuildChips[0].run(); refresh[0].run(); });
                chipsRow.addView(chip);
            }
        };
        rebuildChips[0].run();
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipChildren(false);
        hsv.setPadding(0, UiHelper.dp(ctx, 11), 0, UiHelper.dp(ctx, 11));
        hsv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 66)));
        hsv.addView(chipsRow);
        root.addView(hsv);
        root.addView(listBox);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { refresh[0].run(); }
            public void afterTextChanged(Editable s) {}
        });
        refresh[0].run();
        LinearLayout add = primaryBtn(tm, "+ ক্লাস যোগ করুন");
        add.setOnClickListener(v -> startAddClass(tm, store, "", "", ""));
        root.addView(add);
    }

    private View backHeaderSpacer(ThemeManager tm) { return UiHelper.spacer(ctx, 8); }

    private void startAddClass(ThemeManager tm, ClassesStore store, String subjectId, String topicId, String chapterId) {
        boolean hasSyllabus = host.activeSyllabus() != null && !host.activeSyllabus().isEmpty();
        if (store.subjects.isEmpty() && !hasSyllabus) {
            host.toast("আগে একটি সাবজেক্ট তৈরি করুন বা সিলেবাস সিলেক্ট করুন", "warn");
            return;
        }
        push("addClass:" + dash(subjectId) + ":" + dash(topicId) + ":" + dash(chapterId));
    }

    // ---------- source picker (personal vs syllabus) ----------
    private static class PickState {
        Runnable onChapterPicked;
        String mode = "personal"; // personal | syllabus
        String subjectId = "", topicId = "", smsId = "", chapterId = "";
        TextView subjectField, topicField;
        LinearLayout segBox;
    }

    private void buildSourcePickers(ThemeManager tm, ClassesStore store, LinearLayout col, final PickState st) {
        // segmented
        LinearLayout seg = UiHelper.hBox(ctx);
        seg.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 16)));
        seg.setPadding(UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 4));
        final TextView segPersonal = UiHelper.text(ctx, "আমার সাবজেক্ট", 13.5f, tm.txt, Fonts.bold(ctx));
        final TextView segSyllabus = UiHelper.text(ctx, "আমার সিলেবাস", 13.5f, tm.txt, Fonts.bold(ctx));
        segPersonal.setGravity(Gravity.CENTER);
        segSyllabus.setGravity(Gravity.CENTER);
        segPersonal.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10));
        segSyllabus.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10));
        segPersonal.setLayoutParams(UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams s2lp = UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        s2lp.setMargins(UiHelper.dp(ctx, 4), 0, 0, 0);
        segSyllabus.setLayoutParams(s2lp);
        segPersonal.setClickable(true);
        segSyllabus.setClickable(true);
        seg.addView(segPersonal);
        seg.addView(segSyllabus);
        st.segBox = seg;
        final Runnable paintSeg = () -> {
            boolean pers = "personal".equals(st.mode);
            segPersonal.setBackground(pers ? tm.round(tm.chipOnBg, UiHelper.dp(ctx, 12)) : tm.round(Color.TRANSPARENT, UiHelper.dp(ctx, 12)));
            segPersonal.setTextColor(pers ? tm.chipOnTxt : tm.txt2);
            segSyllabus.setBackground(!pers ? tm.round(tm.chipOnBg, UiHelper.dp(ctx, 12)) : tm.round(Color.TRANSPARENT, UiHelper.dp(ctx, 12)));
            segSyllabus.setTextColor(!pers ? tm.chipOnTxt : tm.txt2);
        };
        segPersonal.setOnClickListener(v -> { st.mode = "personal"; paintSeg.run(); refreshPickFields(tm, store, st); });
        segSyllabus.setOnClickListener(v -> { st.mode = "syllabus"; paintSeg.run(); refreshPickFields(tm, store, st); });
        paintSeg.run();
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        segLp.setMargins(0, UiHelper.dp(ctx, 4), 0, UiHelper.dp(ctx, 12));
        seg.setLayoutParams(segLp);
        col.addView(seg);

        col.addView(fieldLabel("সাবজেক্ট"));
        st.subjectField = pickerField(tm, "");
        col.addView(st.subjectField);
        col.addView(fieldLabel("টপিক / অধ্যায়"));
        st.topicField = pickerField(tm, "");
        col.addView(st.topicField);

        st.subjectField.setOnClickListener(v -> {
            if ("syllabus".equals(st.mode)) {
                List<SyllabusData.Subject> syllabus = host.activeSyllabus() == null ? new ArrayList<>() : host.activeSyllabus();
                if (syllabus.isEmpty()) { host.toast("সিলেবাস সিলেক্ট করা হয়নি", "warn"); return; }
                List<String> labels = new ArrayList<>(), subs = new ArrayList<>();
                for (SyllabusData.Subject s : syllabus) {
                    labels.add(s.subject);
                    subs.add(s.chapters.size() + " অধ্যায়");
                }
                listPicker("সিলেবাস সাবজেক্ট বেছে নিন", labels, subs, idx -> {
                    st.smsId = syllabus.get(idx).id;
                    st.chapterId = "";
                    st.subjectId = "";
                    st.topicId = "";
                    refreshPickFields(tm, store, st);
                });
            } else {
                List<ClassesModels.Subject> mine = new ArrayList<>();
                for (ClassesModels.Subject s : store.subjects)
                    if (s.linkedSubjectId == null || s.linkedSubjectId.isEmpty()) mine.add(s);
                List<String> labels = new ArrayList<>(), subs = new ArrayList<>();
                for (ClassesModels.Subject s : mine) {
                    labels.add(s.name);
                    subs.add(store.topicsOf(s.id).size() + " টপিক • " + store.classesOfSubject(s.id).size() + " ক্লাস");
                }
                if (mine.isEmpty()) { host.toast("কোনো সাবজেক্ট নেই — সিলেবাস মোড ব্যবহার করুন", "warn"); return; }
                final List<ClassesModels.Subject> mineFinal = mine;
                listPicker("সাবজেক্ট বেছে নিন", labels, subs, idx -> {
                    st.subjectId = mineFinal.get(idx).id;
                    st.topicId = "";
                    refreshPickFields(tm, store, st);
                });
            }
        });

        st.topicField.setOnClickListener(v -> {
            if ("syllabus".equals(st.mode)) {
                SyllabusData.Subject sms = findSyllabusSubject(st.smsId);
                if (sms == null) { host.toast("আগে সিলেবাস সাবজেক্ট বেছে নিন", "warn"); return; }
                List<String> labels = new ArrayList<>(), subs = new ArrayList<>();
                for (SyllabusData.Chapter ch : sms.chapters) {
                    labels.add(ch.name);
                    int vc = store.videoCountForChapter(ch.id);
                    subs.add(vc > 0 ? vc + "টি ভিডিও আছে" : "কোনো ভিডিও নেই");
                }
                listPicker("অধ্যায় বেছে নিন", labels, subs, idx -> {
                    st.chapterId = sms.chapters.get(idx).id;
                    refreshPickFields(tm, store, st);
                    if (st.onChapterPicked != null) st.onChapterPicked.run();
                });
            } else {
                if (st.subjectId == null || st.subjectId.isEmpty()) { host.toast("আগে সাবজেক্ট বেছে নিন", "warn"); return; }
                List<ClassesModels.Topic> topics = store.topicsOf(st.subjectId);
                List<String> labels = new ArrayList<>(), subs = new ArrayList<>();
                labels.add("টপিক ছাড়া");
                subs.add("");
                for (ClassesModels.Topic tp : topics) {
                    labels.add(tp.name);
                    subs.add(store.classesOfTopic(tp.id).size() + " ক্লাস");
                }
                labels.add("+ নতুন টপিক তৈরি করুন");
                subs.add("");
                listPicker("টপিক বেছে নিন", labels, subs, idx -> {
                    if (idx == 0) { st.topicId = ""; refreshPickFields(tm, store, st); return; }
                    if (idx > topics.size()) {
                        ClassesModels.Subject subj = store.subject(st.subjectId);
                        if (subj != null) showTopicSheet(tm, store, subj, null, tp -> {
                            st.topicId = tp.id;
                            refreshPickFields(tm, store, st);
                        });
                        return;
                    }
                    st.topicId = topics.get(idx - 1).id;
                    refreshPickFields(tm, store, st);
                });
            }
        });
        refreshPickFields(tm, store, st);
    }

    private TextView pickerField(ThemeManager tm, String value) {
        TextView t = txt(value + "  ▾", 14.5f, tm.txt, false);
        t.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 13));
        t.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        t.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, UiHelper.dp(ctx, 12));
        t.setLayoutParams(lp);
        return t;
    }

    private void refreshPickFields(ThemeManager tm, ClassesStore store, PickState st) {
        if (st.subjectField == null) return;
        if ("syllabus".equals(st.mode)) {
            SyllabusData.Subject sms = findSyllabusSubject(st.smsId);
            st.subjectField.setText((sms == null ? "সিলেবাস সাবজেক্ট বেছে নিন" : sms.subject) + "  ▾");
            SyllabusData.Chapter ch = (st.chapterId != null && !st.chapterId.isEmpty() && host.chapterIndex() != null)
                    ? host.chapterIndex().get(st.chapterId) : null;
            st.topicField.setText((ch == null ? "অধ্যায় বেছে নিন" : ch.name) + "  ▾");
        } else {
            ClassesModels.Subject s = store.subject(st.subjectId);
            st.subjectField.setText((s == null ? "সাবজেক্ট বেছে নিন" : s.name) + "  ▾");
            ClassesModels.Topic tp = store.topic(st.topicId);
            st.topicField.setText((tp == null ? "টপিক ছাড়া" : tp.name) + "  ▾");
        }
    }

    private String autoClassTitle(ClassesStore store, String chapterId, String topicId) {
        String name = null;
        int count = 0;
        if (chapterId != null && !chapterId.isEmpty()) {
            SyllabusData.Chapter ch = host.chapterIndex() != null ? host.chapterIndex().get(chapterId) : null;
            if (ch != null) { name = ch.name; count = store.classesForChapter(chapterId).size(); }
        }
        if (name == null && topicId != null && !topicId.isEmpty()) {
            ClassesModels.Topic tp = store.topic(topicId);
            if (tp != null) { name = tp.name; count = store.classesOfTopic(topicId).size(); }
        }
        if (name == null || name.isEmpty()) return null;
        return name + " - " + SyllabusData.bn(count + 1);
    }

    // ---------- class form ----------
    private void screenClassForm(ThemeManager tm, final ClassesStore store, String preset, final ClassesModels.Cls editing) {
        String preSub = "", preTop = "", preChapter = "";
        if (preset != null && !preset.isEmpty()) {
            String[] parts = preset.split(":");
            if (parts.length > 0 && !"-".equals(parts[0])) preSub = parts[0];
            if (parts.length > 1 && !"-".equals(parts[1])) preTop = parts[1];
            if (parts.length > 2 && !"-".equals(parts[2])) preChapter = parts[2];
        }
        final PickState st = new PickState();
        if (editing != null) {
            if (editing.syllabusChapterId != null && !editing.syllabusChapterId.isEmpty()) {
                st.mode = "syllabus";
                st.chapterId = editing.syllabusChapterId;
                st.smsId = editing.syllabusSubjectId;
                if ((st.smsId == null || st.smsId.isEmpty())) {
                    SyllabusData.Subject sms = findSyllabusSubjectOf(st.chapterId);
                    st.smsId = sms != null ? sms.id : "";
                }
            } else {
                st.subjectId = editing.subjectId;
                st.topicId = editing.topicId;
            }
        } else {
            if (!preChapter.isEmpty()) {
                st.mode = "syllabus";
                st.chapterId = preChapter;
                SyllabusData.Subject sms = findSyllabusSubjectOf(preChapter);
                st.smsId = sms != null ? sms.id : "";
            } else if (!preSub.isEmpty()) {
                st.subjectId = preSub;
                st.topicId = preTop;
            } else if (host.activeSyllabus() != null && !host.activeSyllabus().isEmpty()) {
                st.mode = "syllabus";
                st.smsId = host.activeSyllabus().get(0).id;
            } else {
                st.subjectId = preSub;
                st.topicId = preTop;
            }
        }

        root.addView(backHeader(tm, editing == null ? "ক্লাস যোগ করুন" : "ক্লাস এডিট করুন",
                editing == null ? "একটি YouTube লিংক যোগ করুন" : "ক্লাসের তথ্য বদলান"));
        TextView bulkChip = UiKit.chip(ctx, tm, "বাল্ক ইমপোর্ট", false);
        bulkChip.setMinHeight(UiHelper.dp(ctx, 38));
        bulkChip.setOnClickListener(v -> push("bulk"));
        root.addView(bulkChip);
        root.addView(UiHelper.spacer(ctx, 8));

        root.addView(fieldLabel("YouTube URL"));
        final EditText urlEt = styledInput("youtube.com/watch?v=… বা youtu.be/…");
        if (editing != null) urlEt.setText(editing.url);
        root.addView(urlEt);
        final TextView validTv = txt("", 12.5f, tm.green, true);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.setMargins(0, 0, 0, UiHelper.dp(ctx, 8));
        validTv.setLayoutParams(vlp);
        root.addView(validTv);

        final FrameLayout preview = new FrameLayout(ctx);
        GradientDrawable pg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{tm.heroStart, tm.heroEnd});
        pg.setCornerRadius(UiHelper.dp(ctx, 16));
        preview.setBackground(pg);
        final int prad = UiHelper.dp(ctx, 16);
        preview.setClipToOutline(true);
        preview.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), prad);
            }
        });
        LinearLayout.LayoutParams pplp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 170));
        pplp.setMargins(0, 0, 0, UiHelper.dp(ctx, 12));
        preview.setLayoutParams(pplp);
        final android.widget.ImageView prevImg = new android.widget.ImageView(ctx);
        prevImg.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        prevImg.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        preview.addView(prevImg);
        TextView prevPlay = Icons.view(ctx, "play", 26, Color.WHITE);
        prevPlay.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        preview.addView(prevPlay);
        root.addView(preview);

        urlEt.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                String vid = ClassesStore.extractVideoId(s.toString());
                if (vid != null) {
                    validTv.setText("✓ সঠিক YouTube লিংক");
                    validTv.setTextColor(tm.green);
                    ClassesWidgets.loadThumb(prevImg, vid);
                } else if (s.toString().trim().isEmpty()) {
                    validTv.setText("");
                } else {
                    validTv.setText("✕ সঠিক YouTube লিংক নয়");
                    validTv.setTextColor(tm.rose);
                }
            }
            public void afterTextChanged(Editable s) {}
        });
        if (editing != null && editing.videoId != null && !editing.videoId.isEmpty()) {
            validTv.setText("✓ সঠিক YouTube লিংক");
            ClassesWidgets.loadThumb(prevImg, editing.videoId);
        }

        root.addView(fieldLabel("শিরোনাম"));
        final EditText titleEt = styledInput("যেমন: নিউটনের সূত্র — ক্লাস ১");
        if (editing != null) titleEt.setText(editing.title);
        else {
            String auto = autoClassTitle(store, preChapter, preTop);
            if (auto != null) titleEt.setText(auto);
        }
        root.addView(titleEt);
        st.onChapterPicked = () -> {
            if (titleEt.getText().toString().trim().isEmpty()) {
                String auto = autoClassTitle(store, st.chapterId, st.topicId);
                if (auto != null) titleEt.setText(auto);
            }
        };

        buildSourcePickers(tm, store, root, st);

        root.addView(fieldLabel("সময়কাল (ঐচ্ছিক, মি:সে)"));
        final EditText durEt = styledInput("যেমন: 42:00 — দেখলেই নিজে থেকে ধরা হবে");
        if (editing != null && editing.durationSec > 0) durEt.setText(ClassesStore.fmtClock(editing.durationSec));
        root.addView(durEt);

        LinearLayout save = primaryBtn(tm, editing == null ? "ক্লাস যোগ করুন" : "পরিবর্তন সংরক্ষণ করুন");
        root.addView(save);
        save.setOnClickListener(v -> {
            String url = urlEt.getText().toString().trim();
            String vid = ClassesStore.extractVideoId(url);
            if (vid == null) { host.toast("সঠিক YouTube লিংক দিন", "warn"); return; }
            String title = titleEt.getText().toString().trim();
            if (title.isEmpty()) title = "শিরোনামহীন ক্লাস";
            ClassesModels.Cls c = editing == null ? new ClassesModels.Cls() : editing;
            c.url = url; c.videoId = vid; c.title = title;
            if ("syllabus".equals(st.mode)) {
                SyllabusData.Subject sms = findSyllabusSubject(st.smsId);
                SyllabusData.Chapter ch = (st.chapterId != null && !st.chapterId.isEmpty() && host.chapterIndex() != null)
                        ? host.chapterIndex().get(st.chapterId) : null;
                if (sms == null || ch == null) { host.toast("সিলেবাস সাবজেক্ট ও অধ্যায় বেছে নিন", "warn"); return; }
                ClassesModels.Subject subj = store.ensureLinkedSubject(sms);
                int serial = sms.chapters.indexOf(ch) + 1;
                ClassesModels.Topic topic = store.ensureLinkedTopic(subj, ch, serial);
                c.subjectId = subj.id;
                c.topicId = topic.id;
                c.syllabusSubjectId = sms.id;
                c.syllabusChapterId = ch.id;
            } else {
                if (st.subjectId == null || st.subjectId.isEmpty()) { host.toast("সাবজেক্ট বেছে নিন", "warn"); return; }
                c.subjectId = st.subjectId;
                c.topicId = st.topicId == null ? "" : st.topicId;
                c.syllabusSubjectId = "";
                c.syllabusChapterId = "";
            }
            long d = ClassesStore.parseClock(durEt.getText().toString());
            if (d > 0) c.durationSec = d;
            if (editing == null) store.classes.add(c);
            store.save();
            host.toast(editing == null ? "ক্লাস যোগ হয়েছে" : "ক্লাস আপডেট হয়েছে", "ok");
            pop();
        });
        if (editing != null) {
            TextView del = ghostBtn(tm, "ক্লাস ডিলিট করুন");
            del.setTextColor(tm.rose);
            del.setOnClickListener(v -> confirmSheet("ক্লাস ডিলিট করুন?",
                    "\"" + editing.title + "\" মুছে যাবে।", "ডিলিট করুন", () -> {
                        store.deleteClass(editing.id);
                        host.toast("ক্লাস ডিলিট হয়েছে", "ok");
                        pop();
                    }));
            root.addView(del);
        }
    }

    // ---------- bulk import ----------
    private void screenBulk(ThemeManager tm, final ClassesStore store) {
        root.addView(backHeader(tm, "বাল্ক ইমপোর্ট", "প্রতি লাইনে একটি করে লিংক"));
        final PickState st = new PickState();
        if (host.activeSyllabus() != null && !host.activeSyllabus().isEmpty()) {
            st.mode = "syllabus";
            st.smsId = host.activeSyllabus().get(0).id;
        }
        buildSourcePickers(tm, store, root, st);
        root.addView(fieldLabel("YouTube লিংকসমূহ"));
        final EditText linksEt = styledArea("প্রতি লাইনে একটি লিংক পেস্ট করুন…", 6);
        linksEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        root.addView(linksEt);
        final LinearLayout listBox = UiHelper.vBox(ctx);
        root.addView(listBox);
        final LinearLayout importBtn = primaryBtn(tm, "ক্লাস ইমপোর্ট করুন");
        root.addView(importBtn);
        final Runnable refresh = () -> {
            listBox.removeAllViews();
            List<String> lines = splitLines(linksEt.getText().toString());
            int valid = 0;
            int n = 1;
            for (String line : lines) {
                boolean ok = ClassesStore.extractVideoId(line) != null;
                if (ok) valid++;
                LinearLayout card = UiKit.cardBox(ctx, tm, 12);
                LinearLayout row = UiHelper.hBox(ctx);
                TextView badge = UiHelper.text(ctx, ok ? "✓" : "!", 15, Color.WHITE, Fonts.bold(ctx));
                badge.setGravity(Gravity.CENTER);
                badge.setBackground(tm.round(ok ? tm.green : tm.rose, UiHelper.dp(ctx, 12)));
                LinearLayout.LayoutParams blp = UiHelper.lp(UiHelper.dp(ctx, 36), UiHelper.dp(ctx, 36));
                blp.setMargins(0, 0, UiHelper.dp(ctx, 12), 0);
                badge.setLayoutParams(blp);
                row.addView(badge);
                LinearLayout texts = UiHelper.vBox(ctx);
                texts.addView(txt("লিংক " + SyllabusData.bn(n), 14.5f, tm.txt, true));
                texts.addView(txt(ok ? "সঠিক" : "ভুল লিংক — ঠিক করুন বা বাদ দিন", 12, tm.txt2, false));
                row.addView(texts);
                card.addView(row);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.setMargins(0, 0, 0, UiHelper.dp(ctx, 10));
                card.setLayoutParams(clp);
                listBox.addView(card);
                n++;
            }
            ((TextView) importBtn.getChildAt(0)).setText(valid == 0 ? "ক্লাস ইমপোর্ট করুন" : valid + "টি ক্লাস ইমপোর্ট করুন");
        };
        linksEt.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { refresh.run(); }
            public void afterTextChanged(Editable s) {}
        });
        importBtn.setOnClickListener(v -> {
            String subjId, topicId = "", smsId = "", chapterId = "";
            if ("syllabus".equals(st.mode)) {
                SyllabusData.Subject sms = findSyllabusSubject(st.smsId);
                SyllabusData.Chapter ch = (st.chapterId != null && !st.chapterId.isEmpty() && host.chapterIndex() != null)
                        ? host.chapterIndex().get(st.chapterId) : null;
                if (sms == null || ch == null) { host.toast("সিলেবাস সাবজেক্ট ও অধ্যায় বেছে নিন", "warn"); return; }
                ClassesModels.Subject subj = store.ensureLinkedSubject(sms);
                ClassesModels.Topic topic = store.ensureLinkedTopic(subj, ch, sms.chapters.indexOf(ch) + 1);
                subjId = subj.id; topicId = topic.id; smsId = sms.id; chapterId = ch.id;
            } else {
                if (st.subjectId == null || st.subjectId.isEmpty()) { host.toast("সাবজেক্ট বেছে নিন", "warn"); return; }
                subjId = st.subjectId;
                topicId = st.topicId == null ? "" : st.topicId;
            }
            List<String> lines = splitLines(linksEt.getText().toString());
            int added = 0, skipped = 0;
            int base = topicId.isEmpty() ? 0 : store.classesOfTopic(topicId).size();
            for (String line : lines) {
                String vid = ClassesStore.extractVideoId(line);
                if (vid == null) continue;
                boolean dup = false;
                for (ClassesModels.Cls c : store.classes)
                    if (vid.equals(c.videoId) && topicId.equals(c.topicId)) { dup = true; break; }
                if (dup) { skipped++; continue; }
                ClassesModels.Cls c = new ClassesModels.Cls();
                c.url = line.trim(); c.videoId = vid;
                if (!chapterId.isEmpty()) {
                    SyllabusData.Chapter bch = host.chapterIndex() != null ? host.chapterIndex().get(chapterId) : null;
                    int bcount = store.classesForChapter(chapterId).size();
                    c.title = (bch != null ? bch.name : "ক্লাস") + " - " + SyllabusData.bn(bcount + 1);
                } else {
                    c.title = "ক্লাস " + SyllabusData.bn(base + added + 1);
                }
                c.subjectId = subjId; c.topicId = topicId;
                c.syllabusSubjectId = smsId; c.syllabusChapterId = chapterId;
                store.classes.add(c);
                added++;
            }
            if (added == 0) { host.toast("যোগ করার মতো নতুন সঠিক লিংক নেই", "warn"); return; }
            store.save();
            host.toast(added + "টি ক্লাস যোগ হয়েছে" + (skipped > 0 ? " (" + skipped + " ডুপ্লিকেট বাদ)" : ""), "ok");
            pop();
        });
        refresh.run();
    }

    private static List<String> splitLines(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (String l : s.split("\\r?\\n")) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    // ---------- class progress ----------
    private void screenClassProgress(ThemeManager tm, final ClassesStore store, String classId) {
        final ClassesModels.Cls c = store.cls(classId);
        if (c == null) {
            root.addView(backHeader(tm, "অগ্রগতি", ""));
            root.addView(txt("এই ক্লাস পাওয়া যায়নি।", 14, tm.txt2, false));
            return;
        }
        root.addView(backHeader(tm, "ক্লাসের অগ্রগতি", c.title));
        LinearLayout card = UiKit.cardBox(ctx, tm, 18);
        LinearLayout centered = UiHelper.vBox(ctx);
        centered.setGravity(Gravity.CENTER_HORIZONTAL);
        ProgressRingView ring = new ProgressRingView(ctx);
        ring.applyTheme(tm);
        LinearLayout.LayoutParams rlp = UiHelper.lp(UiHelper.dp(ctx, 170), UiHelper.dp(ctx, 170));
        rlp.gravity = Gravity.CENTER_HORIZONTAL;
        ring.setLayoutParams(rlp);
        ring.setPercent(ClassesStore.percent(c), true);
        centered.addView(ring);
        TextView st = txt(ClassesStore.status(c), 13.5f, tm.txt2, false);
        st.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.gravity = Gravity.CENTER_HORIZONTAL;
        slp.setMargins(0, UiHelper.dp(ctx, 10), 0, 0);
        st.setLayoutParams(slp);
        centered.addView(st);
        card.addView(centered);
        addCard(card, 12);

        LinearLayout stats = UiKit.cardBox(ctx, tm, 14);
        LinearLayout srow = UiHelper.hBox(ctx);
        srow.addView(statCol(tm, ClassesStore.fmtClock(c.positionSec), "শেষ অবস্থান"));
        srow.addView(vDivider(tm));
        srow.addView(statCol(tm, UiKit.bnDuration(c.watchedSec), "দেখা হয়েছে"));
        srow.addView(vDivider(tm));
        srow.addView(statCol(tm, SyllabusData.bn(store.sessionsOf(c.id).size()), "সেশন"));
        stats.addView(srow);
        addCard(stats, 12);

        LinearLayout resume = primaryBtn(tm, "ক্লাস চালিয়ে যান");
        resume.setOnClickListener(v -> openPlayer(c, c.positionSec));
        root.addView(resume);
        TextView mark = ghostBtn(tm, c.completed ? "সম্পন্ন বাতিল করুন" : "সম্পন্ন চিহ্নিত করুন");
        mark.setOnClickListener(v -> {
            c.completed = !c.completed;
            c.completedAt = c.completed ? System.currentTimeMillis() : 0;
            store.save();
            applyCompletionToChapter(c);
            render();
        });
        root.addView(mark);

        root.addView(sectionLabel("ওয়াচ হিস্টোরি"));
        List<ClassesModels.Session> sessions = store.sessionsOf(c.id);
        if (sessions.isEmpty()) {
            root.addView(txt("এখনো কোনো সেশন নেই। প্লে চাপলেই সেশন এখানে দেখাবে।", 13, tm.txt2, false));
        } else {
            for (ClassesModels.Session s : sessions) root.addView(sessionRow(tm, store, s, c));
        }
    }

    private View sessionRow(ThemeManager tm, ClassesStore store, final ClassesModels.Session s, final ClassesModels.Cls c) {
        LinearLayout card = UiKit.cardBox(ctx, tm, 12);
        card.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11));
        LinearLayout row = UiHelper.hBox(ctx);
        if (c != null && c.videoId != null && !c.videoId.isEmpty()) {
            View th = thumbView(c.videoId, 74, 46);
            LinearLayout.LayoutParams tlp2 = (LinearLayout.LayoutParams) th.getLayoutParams();
            tlp2.setMargins(0, 0, UiHelper.dp(ctx, 12), 0);
            th.setLayoutParams(tlp2);
            row.addView(th);
        } else {
            row.addView(UiKit.iconTile(ctx, tm, "indigo", "clock", 16, 40));
            row.addView(UiHelper.hSpacer(ctx, 12));
        }
        LinearLayout texts = UiHelper.vBox(ctx);
        texts.setLayoutParams(UiHelper.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        texts.addView(txt(fmtWhen(s.startedAt), 14.5f, tm.txt, true));
        texts.addView(txt(UiKit.bnDuration(s.watchedSec) + " দেখা হয়েছে" + (c != null ? " • " + c.title : ""), 12, tm.txt2, false));
        row.addView(texts);
        card.addView(row);
        if (c != null) {
            card.setClickable(true);
            card.setOnClickListener(v -> openPlayer(c, c.positionSec));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, UiHelper.dp(ctx, 10));
        card.setLayoutParams(lp);
        return card;
    }

    private static String fmtWhen(long time) {
        Calendar now = Calendar.getInstance();
        Calendar then = Calendar.getInstance();
        then.setTimeInMillis(time);
        boolean sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
                && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR);
        Calendar yesterday = Calendar.getInstance();
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        boolean isYesterday = yesterday.get(Calendar.YEAR) == then.get(Calendar.YEAR)
                && yesterday.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR);
        String timeStr = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date(time));
        if (sameDay) return "আজ, " + timeStr;
        if (isYesterday) return "গতকাল, " + timeStr;
        return new SimpleDateFormat("d MMMM, h:mm a", Locale.getDefault()).format(new Date(time));
    }

    // ---------- history ----------
    private void screenHistory(ThemeManager tm, final ClassesStore store) {
        if (store.pruneOldSessions()) {
            store.save();
        }
        LinearLayout header = UiKit.screenHeader(ctx, tm, "ওয়াচ হিস্টোরি", "শেষ ৩ দিনের দেখার রেকর্ড");
        final TextView subTv = header.getChildCount() >= 3 && header.getChildAt(2) instanceof TextView
                ? (TextView) header.getChildAt(2) : null;
        root.addView(header);
        root.addView(UiHelper.spacer(ctx, 14));
        final LinearLayout chipsRow = UiHelper.hBox(ctx);
        chipsRow.setGravity(Gravity.CENTER_VERTICAL);
        chipsRow.setPadding(0, UiHelper.dp(ctx, 2), 0, UiHelper.dp(ctx, 2));
        final LinearLayout listBox = UiHelper.vBox(ctx);
        listBox.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final String[] filters = {"সব", "আজ", "এই সপ্তাহ"};
        final TextView[] chipViews = new TextView[filters.length];
        final Runnable[] refresh = new Runnable[1];

        for (int i = 0; i < filters.length; i++) {
            final String ff = filters[i];
            TextView chip = UiKit.chip(ctx, tm, ff, ff.equals(historyFilter));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 9));
            chip.setMinHeight(UiHelper.dp(ctx, 40));
            chip.setClickable(true);
            chip.setFocusable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, UiHelper.dp(ctx, 8), 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                UiHelper.buzz(ctx, 6);
                historyFilter = ff;
                refresh[0].run();
            });
            chipViews[i] = chip;
            chipsRow.addView(chip);
        }

        refresh[0] = () -> {
            // Update chip active states in place without destroying the tapped view
            for (int i = 0; i < filters.length; i++) {
                boolean active = filters[i].equals(historyFilter);
                TextView chip = chipViews[i];
                chip.setTextColor(active ? tm.chipOnTxt : tm.txt);
                chip.setTypeface(active ? Fonts.bold(ctx) : Fonts.med(ctx));
                chip.setBackground(active
                        ? tm.round(tm.chipOnBg, UiHelper.dp(ctx, 14))
                        : tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
            }

            listBox.removeAllViews();
            long cutoff3d = ClassesStore.historyCutoffMs();
            long todayStart = ClassesStore.startOfDayMs(0);
            Calendar weekCal = Calendar.getInstance();
            weekCal.set(Calendar.HOUR_OF_DAY, 0);
            weekCal.set(Calendar.MINUTE, 0);
            weekCal.set(Calendar.SECOND, 0);
            weekCal.set(Calendar.MILLISECOND, 0);
            weekCal.set(Calendar.DAY_OF_WEEK, weekCal.getFirstDayOfWeek());
            long weekStart = Math.max(cutoff3d, weekCal.getTimeInMillis());

            List<ClassesModels.Session> all = new ArrayList<>(store.sessions);
            Collections.sort(all, (a, b) -> Long.compare(b.startedAt, a.startedAt));
            int shown = 0;
            for (ClassesModels.Session s : all) {
                if (s == null || s.startedAt < cutoff3d) continue;
                if ("আজ".equals(historyFilter) && s.startedAt < todayStart) continue;
                if ("এই সপ্তাহ".equals(historyFilter) && s.startedAt < weekStart) continue;
                ClassesModels.Cls c = store.cls(s.classId);
                if (c == null) continue;
                listBox.addView(sessionRow(tm, store, s, c));
                shown++;
            }
            if (subTv != null) {
                subTv.setText("শেষ ৩ দিনের দেখার রেকর্ড • " + SyllabusData.bn(shown) + "টি");
            }
            if (shown == 0) {
                LinearLayout ec = UiKit.cardBox(ctx, tm, 16);
                String emptyTitle = "আজ".equals(historyFilter) ? "আজ কোনো হিস্টোরি নেই"
                        : ("এই সপ্তাহ".equals(historyFilter) ? "এই সপ্তাহে কোনো হিস্টোরি নেই" : "গত ৩ দিনে কোনো হিস্টোরি নেই");
                ec.addView(txt(emptyTitle, 14.5f, tm.txt, true));
                ec.addView(txt("ক্লাস দেখলেই তারিখ ও সময়সহ এখানে দেখাবে। ৩ দিনের পুরোনো রেকর্ড অটো-ডিলিট হয়।", 12.5f, tm.txt2, false));
                LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                elp.setMargins(0, 0, 0, UiHelper.dp(ctx, 10));
                ec.setLayoutParams(elp);
                listBox.addView(ec);
            }
        };
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setFillViewport(false);
        hsv.setClipChildren(true);
        hsv.setPadding(0, UiHelper.dp(ctx, 4), 0, UiHelper.dp(ctx, 4));
        hsv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        hsv.addView(chipsRow);
        root.addView(hsv);
        root.addView(UiHelper.spacer(ctx, 12));
        root.addView(listBox);
        refresh[0].run();
    }

    // ---------- subject / topic sheets ----------
    private interface SubjectCb { void onSaved(ClassesModels.Subject s); }
    private interface TopicCb { void onSaved(ClassesModels.Topic t); }

    private void showSubjectSheet(final ThemeManager tm, final ClassesStore store,
                                  final ClassesModels.Subject editing, final SubjectCb onSaved,
                                  final Runnable onDone) {
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(txt(editing == null ? "নতুন সাবজেক্ট" : "সাবজেক্ট এডিট করুন", 19, tm.txt, true));
        col.addView(UiHelper.spacer(ctx, 10));
        col.addView(fieldLabel("নাম"));
        final EditText nameEt = styledInput("যেমন: পদার্থবিজ্ঞান");
        if (editing != null) nameEt.setText(editing.name);
        col.addView(nameEt);
        col.addView(fieldLabel("বিবরণ"));
        final EditText descEt = styledInput("যেমন: বল ও গতি");
        if (editing != null) descEt.setText(editing.desc);
        col.addView(descEt);

        final int[] colorIdx = {0};
        if (editing != null) {
            for (int i = 0; i < com.studymaster.hsc.classes.ClsTheme.SUBJECT_COLORS.length; i++)
                if (com.studymaster.hsc.classes.ClsTheme.SUBJECT_COLORS[i] == editing.color) colorIdx[0] = i;
        }
        final String[] iconHolder = {(editing == null || editing.icon == null || editing.icon.isEmpty()) ? "book" : editing.icon};
        final LinearLayout iconPreviewBox = UiHelper.hBox(ctx);
        final TextView iconNameTv = txt("", 14.5f, tm.txt, true);
        final Runnable[] refreshPreview = new Runnable[1];
        refreshPreview[0] = () -> {
            iconPreviewBox.removeAllViews();
            iconPreviewBox.addView(colorTile(iconHolder[0], com.studymaster.hsc.classes.ClsTheme.SUBJECT_COLORS[colorIdx[0]], 50));
            iconNameTv.setText(iconLabel(iconHolder[0]));
        };
        col.addView(fieldLabel("আইকন"));
        LinearLayout iconRow = UiHelper.hBox(ctx);
        iconRow.addView(iconPreviewBox);
        iconRow.addView(iconNameTv);
        iconRow.addView(weightSpacer());
        TextView chooseBtn = UiKit.chip(ctx, tm, "আইকন বেছে নিন", false);
        chooseBtn.setMinHeight(UiHelper.dp(ctx, 38));
        final Runnable openPicker = () -> iconPicker("সাবজেক্টের আইকন", iconHolder[0], false, iconHolder, () -> refreshPreview[0].run());
        iconRow.setOnClickListener(v -> openPicker.run());
        chooseBtn.setOnClickListener(v -> openPicker.run());
        iconRow.addView(chooseBtn);
        LinearLayout.LayoutParams irLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        irLp.setMargins(0, 0, 0, UiHelper.dp(ctx, 12));
        iconRow.setLayoutParams(irLp);
        col.addView(iconRow);
        refreshPreview[0].run();

        col.addView(fieldLabel("রঙ"));
        final LinearLayout colorRow = UiHelper.hBox(ctx);
        final Runnable[] drawColors = new Runnable[1];
        drawColors[0] = () -> {
            colorRow.removeAllViews();
            int[] colors = com.studymaster.hsc.classes.ClsTheme.SUBJECT_COLORS;
            for (int i = 0; i < colors.length; i++) {
                final int ci = i;
                final boolean sel = ci == colorIdx[0];
                FrameLayout wrap = new FrameLayout(ctx);
                LinearLayout.LayoutParams wlp = UiHelper.lp(UiHelper.dp(ctx, 42), UiHelper.dp(ctx, 42));
                wlp.setMargins(0, 0, UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 4));
                wrap.setLayoutParams(wlp);
                wrap.setBackground(tm.roundBorder(Color.TRANSPARENT, sel ? colors[i] : Color.TRANSPARENT,
                        UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 21)));
                View dot = new View(ctx);
                FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(UiHelper.dp(ctx, 30), UiHelper.dp(ctx, 30));
                dlp.gravity = Gravity.CENTER;
                dot.setLayoutParams(dlp);
                dot.setBackground(tm.round(colors[i], UiHelper.dp(ctx, 15)));
                wrap.addView(dot);
                if (sel) {
                    TextView chk = UiHelper.text(ctx, "✓", 15, Color.WHITE, Fonts.bold(ctx));
                    chk.setGravity(Gravity.CENTER);
                    chk.setLayoutParams(new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                    wrap.addView(chk);
                }
                wrap.setClickable(true);
                wrap.setOnClickListener(v -> { colorIdx[0] = ci; drawColors[0].run(); refreshPreview[0].run(); });
                colorRow.addView(wrap);
            }
        };
        drawColors[0].run();
        col.addView(colorRow);

        LinearLayout save = primaryBtn(tm, editing == null ? "সাবজেক্ট সংরক্ষণ করুন" : "পরিবর্তন সংরক্ষণ করুন");
        col.addView(save);
        final Dialog d = sheet(col);
        save.setOnClickListener(v -> {
            String nm = nameEt.getText().toString().trim();
            if (nm.isEmpty()) { host.toast("সাবজেক্টের নাম দিন", "warn"); return; }
            ClassesModels.Subject s = editing == null ? new ClassesModels.Subject() : editing;
            s.name = nm;
            s.desc = descEt.getText().toString().trim();
            s.icon = iconHolder[0];
            s.color = com.studymaster.hsc.classes.ClsTheme.SUBJECT_COLORS[colorIdx[0]];
            if (editing == null) store.subjects.add(s);
            store.save();
            d.dismiss();
            host.toast(editing == null ? "সাবজেক্ট যোগ হয়েছে" : "সাবজেক্ট আপডেট হয়েছে", "ok");
            if (onSaved != null) onSaved.onSaved(s);
            if (onDone != null) onDone.run();
            else render();
        });
        d.show();
    }

    private String iconLabel(String key) {
        String resolved = resolveIconKey(key);
        for (String[] def : ICON_DEFS) if (smIconKey(def[0]).equals(resolved)) return def[1];
        return key == null ? "বই" : key;
    }

    private void showTopicSheet(final ThemeManager tm, final ClassesStore store, final ClassesModels.Subject subj,
                                final ClassesModels.Topic editing) {
        showTopicSheet(tm, store, subj, editing, null);
    }

    private void showTopicSheet(final ThemeManager tm, final ClassesStore store, final ClassesModels.Subject subj,
                                final ClassesModels.Topic editing, final TopicCb onSaved) {
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(txt(editing == null ? "নতুন টপিক" : "টপিক এডিট করুন", 19, tm.txt, true));
        col.addView(UiHelper.spacer(ctx, 10));
        col.addView(fieldLabel("টপিকের নাম"));
        final EditText nameEt = styledInput("যেমন: নিউটনের সূত্র");
        if (editing != null) nameEt.setText(editing.name);
        col.addView(nameEt);
        col.addView(fieldLabel("বিবরণ"));
        final EditText descEt = styledInput("যেমন: বল ও গতি");
        if (editing != null) descEt.setText(editing.desc);
        col.addView(descEt);
        col.addView(fieldLabel("ক্রম (সিরিয়াল)"));
        final EditText serialEt = styledInput("1");
        serialEt.setInputType(InputType.TYPE_CLASS_NUMBER);
        serialEt.setText(String.valueOf(editing == null ? store.topicsOf(subj.id).size() + 1 : editing.serial));
        col.addView(serialEt);

        final String[] iconHolder = {editing == null ? "" : (editing.icon == null ? "" : editing.icon)};
        final LinearLayout iconPreviewBox = UiHelper.hBox(ctx);
        final TextView iconNameTv = txt("", 14.5f, tm.txt, true);
        final Runnable[] refreshPreview = new Runnable[1];
        refreshPreview[0] = () -> {
            iconPreviewBox.removeAllViews();
            String pk = iconHolder[0].isEmpty() ? "ban" : iconHolder[0];
            iconPreviewBox.addView(colorTile(pk, subj.color, 46));
            iconNameTv.setText(iconHolder[0].isEmpty() ? "নম্বর" : iconLabel(iconHolder[0]));
        };
        col.addView(fieldLabel("আইকন (ঐচ্ছিক)"));
        LinearLayout iconRow = UiHelper.hBox(ctx);
        iconRow.addView(iconPreviewBox);
        iconRow.addView(iconNameTv);
        iconRow.addView(weightSpacer());
        TextView chooseBtn = UiKit.chip(ctx, tm, "আইকন বেছে নিন", false);
        chooseBtn.setMinHeight(UiHelper.dp(ctx, 38));
        final Runnable openPicker = () -> iconPicker("টপিকের আইকন", iconHolder[0], true, iconHolder, () -> refreshPreview[0].run());
        iconRow.setOnClickListener(v -> openPicker.run());
        chooseBtn.setOnClickListener(v -> openPicker.run());
        iconRow.addView(chooseBtn);
        LinearLayout.LayoutParams irLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        irLp.setMargins(0, 0, 0, UiHelper.dp(ctx, 12));
        iconRow.setLayoutParams(irLp);
        col.addView(iconRow);
        refreshPreview[0].run();

        LinearLayout save = primaryBtn(tm, editing == null ? "টপিক সংরক্ষণ করুন" : "পরিবর্তন সংরক্ষণ করুন");
        col.addView(save);
        if (editing != null) {
            TextView del = txt("টপিক ডিলিট করুন", 14, tm.rose, false);
            del.setGravity(Gravity.CENTER);
            del.setPadding(0, UiHelper.dp(ctx, 12), 0, UiHelper.dp(ctx, 6));
            del.setClickable(true);
            col.addView(del);
            del.setOnClickListener(v -> confirmSheet("টপিক ডিলিট করুন?", "\"" + editing.name + "\" এর ক্লাস মুছে যাবে।", "ডিলিট করুন", () -> {
                store.deleteTopic(editing.id);
                host.toast("টপিক ডিলিট হয়েছে", "ok");
                render();
            }));
        }
        final Dialog d = sheet(col);
        save.setOnClickListener(v -> {
            String nm = nameEt.getText().toString().trim();
            if (nm.isEmpty()) { host.toast("টপিকের নাম দিন", "warn"); return; }
            int serial;
            try { serial = Integer.parseInt(serialEt.getText().toString().trim()); }
            catch (Exception e) { serial = editing == null ? store.topicsOf(subj.id).size() + 1 : editing.serial; }
            ClassesModels.Topic tp = editing == null ? new ClassesModels.Topic() : editing;
            tp.subjectId = subj.id;
            tp.name = nm;
            tp.desc = descEt.getText().toString().trim();
            tp.serial = Math.max(1, serial);
            tp.icon = iconHolder[0];
            if (editing == null) store.topics.add(tp);
            store.save();
            d.dismiss();
            host.toast(editing == null ? "টপিক যোগ হয়েছে" : "টপিক আপডেট হয়েছে", "ok");
            if (onSaved != null) onSaved.onSaved(tp);
            else render();
        });
        d.show();
    }
}
