package com.studymaster.hsc.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.SyllabusData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SyllabusTab {
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s<'\"]+", Pattern.CASE_INSENSITIVE);

    private final Context ctx;
    private final AppHost host;
    private final ScrollView scroll;
    private final LinearLayout root;
    private final LinearLayout listContainer;
    private final LinearLayout chipsRow;
    private final TextView visCountView;
    private final EditText searchInput;
    private final TextView clearBtn;

    private String filter = "all";
    private String query = "";
    private final Set<String> openSubjects = new HashSet<>();
    private final Map<String, String> openChapterBySubject = new HashMap<>();
    private final Set<String> editingNotes = new HashSet<>();
    private final Map<String, View> chapterViews = new HashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;
    private Runnable pendingNoteSave;

    public SyllabusTab(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;

        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        root = UiHelper.vBox(ctx);
        int p = UiHelper.dp(ctx, 14);
        root.setPadding(p, UiHelper.dp(ctx, 12), p, UiHelper.dp(ctx, 96));
        scroll.addView(root);

        // Search input row
        searchInput = new EditText(ctx);
        clearBtn = Icons.view(ctx, "xmark", 13, host.theme().txt3);
        chipsRow = UiHelper.hBox(ctx);
        visCountView = UiHelper.text(ctx, "", 11.5f, host.theme().txt2, Fonts.med(ctx));
        listContainer = UiHelper.vBox(ctx);

        buildChrome();
    }

    public View view() { return scroll; }

    public void applyChromeTheme() {
        root.removeAllViews();
        buildChrome();
        renderList();
    }

    private void buildChrome() {
        ThemeManager tm = host.theme();

        // Search Bar
        LinearLayout searchWrap = UiHelper.hBox(ctx);
        searchWrap.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        searchWrap.setPadding(UiHelper.dp(ctx, 12), 0, UiHelper.dp(ctx, 8), 0);
        searchWrap.addView(Icons.view(ctx, "magnifying-glass", 13, tm.txt3));
        searchWrap.addView(UiHelper.hSpacer(ctx, 8));

        searchInput.setHint("অধ্যায় বা বিষয় খুঁজুন...");
        searchInput.setHintTextColor(tm.txt3);
        searchInput.setTextColor(tm.txt);
        searchInput.setTextSize(13.5f);
        searchInput.setTypeface(Fonts.reg(ctx));
        searchInput.setBackgroundColor(Color.TRANSPARENT);
        searchInput.setSingleLine(true);
        searchInput.setPadding(0, UiHelper.dp(ctx, 11), 0, UiHelper.dp(ctx, 11));
        if (searchInput.getParent() instanceof LinearLayout) {
            ((LinearLayout) searchInput.getParent()).removeView(searchInput);
        }
        searchWrap.addView(searchInput, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        clearBtn.setTextColor(tm.txt3);
        clearBtn.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 8));
        clearBtn.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
        if (clearBtn.getParent() instanceof LinearLayout) {
            ((LinearLayout) clearBtn.getParent()).removeView(clearBtn);
        }
        searchWrap.addView(clearBtn);
        root.addView(searchWrap);
        root.addView(UiHelper.spacer(ctx, 10));

        // Filter Chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(ctx);
        chipScroll.setHorizontalScrollBarEnabled(false);
        if (chipsRow.getParent() instanceof HorizontalScrollView) {
            ((HorizontalScrollView) chipsRow.getParent()).removeView(chipsRow);
        }
        rebuildChips();
        chipScroll.addView(chipsRow);
        root.addView(chipScroll);
        root.addView(UiHelper.spacer(ctx, 10));

        // Action Bar (count + open all / close all)
        LinearLayout abar = UiHelper.hBox(ctx);
        visCountView.setTextColor(tm.txt2);
        if (visCountView.getParent() instanceof LinearLayout) {
            ((LinearLayout) visCountView.getParent()).removeView(visCountView);
        }
        abar.addView(visCountView, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView openAll = UiHelper.text(ctx, "সব খুলুন", 11.5f, tm.brand, Fonts.bold(ctx));
        openAll.setPadding(UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 4));
        openAll.setOnClickListener(v -> {
            for (SyllabusData.Subject s : host.activeSyllabus()) openSubjects.add(s.id);
            renderList();
            UiHelper.buzz(ctx, 8);
        });
        TextView dot = UiHelper.text(ctx, " · ", 11.5f, tm.txt3, Fonts.reg(ctx));
        TextView closeAll = UiHelper.text(ctx, "সব বন্ধ", 11.5f, tm.txt2, Fonts.bold(ctx));
        closeAll.setPadding(UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 4));
        closeAll.setOnClickListener(v -> {
            openSubjects.clear();
            openChapterBySubject.clear();
            renderList();
            UiHelper.buzz(ctx, 8);
        });
        abar.addView(openAll);
        abar.addView(dot);
        abar.addView(closeAll);
        root.addView(abar);
        root.addView(UiHelper.spacer(ctx, 8));

        if (listContainer.getParent() instanceof LinearLayout) {
            ((LinearLayout) listContainer.getParent()).removeView(listContainer);
        }
        root.addView(listContainer);

        // Attach search listeners once via tag check
        if (searchInput.getTag() == null) {
            searchInput.setTag(true);
            searchInput.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    String val = s.toString();
                    clearBtn.setVisibility(val.isEmpty() ? View.GONE : View.VISIBLE);
                    if (pendingSearch != null) handler.removeCallbacks(pendingSearch);
                    pendingSearch = () -> {
                        query = val.trim().toLowerCase();
                        renderList();
                    };
                    handler.postDelayed(pendingSearch, 160);
                }
            });
            clearBtn.setOnClickListener(v -> {
                searchInput.setText("");
                query = "";
                clearBtn.setVisibility(View.GONE);
                renderList();
            });
        }
    }

    private void rebuildChips() {
        ThemeManager tm = host.theme();
        chipsRow.removeAllViews();
        String[][] defs = new String[][] {
            { "all", "সবগুলো" },
            { "pending", "বাকি আছে" },
            { "done", "পড়া হয়েছে" },
            { "due", "রিভিশন ডিউ" },
            { "hard", "🔴 কঠিন" }
        };
        for (int i = 0; i < defs.length; i++) {
            final String key = defs[i][0];
            boolean on = key.equals(filter);
            TextView chip = UiHelper.text(ctx, defs[i][1], 12, on ? Color.WHITE : tm.txt2,
                on ? Fonts.bold(ctx) : Fonts.med(ctx));
            chip.setBackground(on
                ? tm.round(tm.brand, UiHelper.dp(ctx, 99))
                : tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 99)));
            chip.setPadding(UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 7));
            chip.setOnClickListener(v -> {
                filter = key;
                rebuildChips();
                renderList();
                UiHelper.buzz(ctx, 8);
            });
            chipsRow.addView(chip);
            if (i < defs.length - 1) chipsRow.addView(UiHelper.hSpacer(ctx, 7));
        }
    }

    public void jumpTo(String chapterId) {
        SyllabusData.Chapter c = host.chapterIndex().get(chapterId);
        if (c == null) return;
        filter = "all";
        query = "";
        searchInput.setText("");
        rebuildChips();
        openSubjects.add(c.subId);
        openChapterBySubject.put(c.subId, chapterId);
        renderList();
        handler.postDelayed(() -> {
            View target = chapterViews.get(chapterId);
            if (target != null) {
                int[] loc = new int[2];
                target.getLocationOnScreen(loc);
                int[] sloc = new int[2];
                scroll.getLocationOnScreen(sloc);
                int targetY = scroll.getScrollY() + (loc[1] - sloc[1]) - UiHelper.dp(ctx, 80);
                scroll.smoothScrollTo(0, Math.max(0, targetY));
            }
        }, 180);
    }

    public void renderList() {
        listContainer.removeAllViews();
        chapterViews.clear();
        ThemeManager tm = host.theme();
        AppState state = host.state();
        List<SyllabusData.Subject> syllabus = host.activeSyllabus();

        int visibleTotal = 0;
        boolean filtering = !query.isEmpty() || !"all".equals(filter);

        for (SyllabusData.Subject sub : syllabus) {
            int shown = 0, sDone = 0, sSteps = 0;
            for (SyllabusData.Chapter c : sub.chapters) {
                AppState.ChapterProgress p = state.prog(c.id);
                if (p.isDone()) sDone++;
                sSteps += p.stepsDone();
                if (matchesFilter(sub, c, p)) shown++;
            }
            if (shown == 0) continue;
            visibleTotal += shown;

            boolean isSubOpen = filtering || openSubjects.contains(sub.id);
            int sPct = Math.round(sSteps * 100f / (sub.chapters.size() * 6f));
            boolean isFull = sDone == sub.chapters.size();

            LinearLayout subBox = UiHelper.vBox(ctx);
            subBox.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));

            // Subject Header
            LinearLayout shead = UiHelper.hBox(ctx);
            shead.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 12));

            TextView si = Icons.view(ctx, sub.icon, 14, tm.brand);
            si.setBackground(tm.round(tm.brandSoft, UiHelper.dp(ctx, 10)));
            shead.addView(si, UiHelper.lp(UiHelper.dp(ctx, 34), UiHelper.dp(ctx, 34)));
            shead.addView(UiHelper.hSpacer(ctx, 10));

            LinearLayout titleCol = UiHelper.vBox(ctx);
            titleCol.addView(UiHelper.text(ctx, sub.subject, 13.5f, tm.txt, Fonts.bold(ctx)));
            String subMeta = filtering
                ? SyllabusData.bn(shown) + "/" + SyllabusData.bn(sub.chapters.size()) + " অধ্যায় দেখা যাচ্ছে"
                : SyllabusData.bn(sDone) + "/" + SyllabusData.bn(sub.chapters.size()) + " শেষ";
            titleCol.addView(UiHelper.text(ctx, subMeta, 11, tm.txt2, Fonts.reg(ctx)));
            shead.addView(titleCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

            TextView spill = UiHelper.text(ctx, SyllabusData.bn(sPct) + "%", 11,
                isFull ? Color.WHITE : tm.brand, Fonts.numBold(ctx));
            spill.setBackground(tm.round(isFull ? tm.brand : tm.brandSoft, UiHelper.dp(ctx, 99)));
            spill.setPadding(UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 3), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 3));
            shead.addView(spill);
            shead.addView(UiHelper.hSpacer(ctx, 8));

            TextView chev = Icons.view(ctx, isSubOpen ? "chevron-down" : "chevron-right", 11, tm.txt3);
            shead.addView(chev);

            shead.setOnClickListener(v -> {
                if (openSubjects.contains(sub.id)) openSubjects.remove(sub.id);
                else openSubjects.add(sub.id);
                renderList();
                UiHelper.buzz(ctx, 6);
            });
            subBox.addView(shead);

            if (isSubOpen) {
                subBox.addView(UiHelper.divider(ctx, tm.line));
                LinearLayout holder = UiHelper.vBox(ctx);
                holder.setPadding(UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 9));
                int added = 0;
                for (SyllabusData.Chapter c : sub.chapters) {
                    AppState.ChapterProgress p = state.prog(c.id);
                    if (!matchesFilter(sub, c, p)) continue;
                    if (added > 0) holder.addView(UiHelper.spacer(ctx, 7));
                    View chView = buildChapterCard(sub, c, p, tm);
                    chapterViews.put(c.id, chView);
                    holder.addView(chView);
                    added++;
                }
                subBox.addView(holder);
            }

            listContainer.addView(subBox);
            listContainer.addView(UiHelper.spacer(ctx, 10));
        }

        visCountView.setText(SyllabusData.bn(visibleTotal) + "টি অধ্যায় প্রদর্শিত");
        if (visibleTotal == 0) {
            LinearLayout empty = UiHelper.vBox(ctx);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 36), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 36));
            empty.addView(Icons.view(ctx, "magnifying-glass", 26, tm.txt3));
            empty.addView(UiHelper.spacer(ctx, 10));
            TextView empTxt = UiHelper.text(ctx, "কোনো অধ্যায় পাওয়া যায়নি।", 13.5f, tm.txt2, Fonts.med(ctx));
            empTxt.setGravity(Gravity.CENTER);
            empty.addView(empTxt, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            listContainer.addView(empty);
        }
    }

    private boolean matchesFilter(SyllabusData.Subject s, SyllabusData.Chapter c, AppState.ChapterProgress p) {
        boolean done = p.isDone();
        boolean ok = true;
        if ("pending".equals(filter)) ok = !done;
        else if ("done".equals(filter)) ok = done;
        else if ("due".equals(filter)) ok = host.state().isFinalRevDue(c.id);
        else if ("hard".equals(filter)) ok = "hard".equals(p.diff);
        if (ok && !query.isEmpty()) {
            ok = (c.name + " " + s.subject).toLowerCase().contains(query);
        }
        return ok;
    }

    private View buildChapterCard(SyllabusData.Subject sub, SyllabusData.Chapter c, AppState.ChapterProgress p, ThemeManager tm) {
        int n = p.stepsDone();
        boolean done = p.isDone();
        boolean isOpen = c.id.equals(openChapterBySubject.get(sub.id));

        LinearLayout card = UiHelper.vBox(ctx);
        int borderCol = done ? ThemeManager.withAlpha(tm.brand, 140) : tm.line;
        card.setBackground(tm.roundBorder(tm.surface2, borderCol, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 11)));

        // Top Row
        LinearLayout top = UiHelper.hBox(ctx);
        top.setPadding(UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 9));

        top.addView(Icons.view(ctx, isOpen ? "chevron-down" : "chevron-right", 10, tm.txt3));
        top.addView(UiHelper.hSpacer(ctx, 7));
        top.addView(UiHelper.text(ctx, c.name, 12.2f, done ? tm.brand : tm.txt, Fonts.semi(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        top.addView(UiHelper.hSpacer(ctx, 6));

        int badgeBg = n == 6 ? tm.brand : (n > 0 ? ThemeManager.withAlpha(tm.amber, 36) : tm.surface);
        int badgeFg = n == 6 ? Color.WHITE : (n > 0 ? tm.amber : tm.txt3);
        TextView badge = UiHelper.text(ctx, SyllabusData.bn(n) + "/৬", 10.5f, badgeFg, Fonts.numBold(ctx));
        badge.setBackground(tm.round(badgeBg, UiHelper.dp(ctx, 99)));
        badge.setPadding(UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 3), UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 3));
        top.addView(badge);
        top.addView(UiHelper.hSpacer(ctx, 5));

        TextView diffBtn = UiHelper.text(ctx, SyllabusData.diffLabel(p.diff), 10f, tm.txt, Fonts.semi(ctx));
        diffBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 7)));
        diffBtn.setPadding(UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 4));
        diffBtn.setOnClickListener(v -> {
            if ("easy".equals(p.diff)) p.diff = "med";
            else if ("med".equals(p.diff)) p.diff = "hard";
            else p.diff = "easy";
            host.save(false);
            renderList();
            UiHelper.buzz(ctx, 8);
        });
        top.addView(diffBtn);
        top.addView(UiHelper.hSpacer(ctx, 5));

        TextView allBtn = Icons.view(ctx, n == 6 ? "rotate-left" : "check-double", 11.5f, n == 6 ? tm.amber : tm.brand);
        allBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 7)));
        allBtn.setOnClickListener(v -> {
            boolean target = p.stepsDone() != 6;
            for (SyllabusData.StepDef st : SyllabusData.STEPS) p.setStep(st.key, target);
            host.state().markActivity();
            host.save(false);
            host.refreshStatsOnly();
            renderList();
            host.toast(target ? "✅ পুরো অধ্যায় সম্পন্ন" : "🔄 অধ্যায় রিসেট", "ok");
            if (target) host.celebrate();
            UiHelper.buzz(ctx, 12);
        });
        top.addView(allBtn, UiHelper.lp(UiHelper.dp(ctx, 28), UiHelper.dp(ctx, 26)));

        top.setOnClickListener(v -> {
            if (isOpen) openChapterBySubject.remove(sub.id);
            else openChapterBySubject.put(sub.id, c.id);
            renderList();
            UiHelper.buzz(ctx, 6);
        });
        card.addView(top);

        // Expanded Body
        if (isOpen) {
            card.addView(UiHelper.divider(ctx, tm.line));
            LinearLayout body = UiHelper.vBox(ctx);
            body.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 10));

            // 6 Step Pills (3 rows x 2 cols)
            for (int i = 0; i < SyllabusData.STEPS.length; i += 2) {
                LinearLayout srow = UiHelper.hBox(ctx);
                srow.addView(stepPill(c.id, p, SyllabusData.STEPS[i], tm),
                    UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                srow.addView(UiHelper.hSpacer(ctx, 7));
                srow.addView(stepPill(c.id, p, SyllabusData.STEPS[i + 1], tm),
                    UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                body.addView(srow);
                if (i + 2 < SyllabusData.STEPS.length) body.addView(UiHelper.spacer(ctx, 7));
            }

            body.addView(UiHelper.spacer(ctx, 10));

            // Notes section with toggle pencil & clickable link pills
            boolean isEditing = editingNotes.contains(c.id);
            LinearLayout noteHead = UiHelper.hBox(ctx);
            noteHead.addView(UiHelper.text(ctx, "অধ্যায়ের নোট", 11.5f, tm.txt2, Fonts.bold(ctx)),
                UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView noteToggle = Icons.view(ctx, isEditing ? "check" : "pencil", 11, isEditing ? Color.WHITE : tm.brand);
            noteToggle.setBackground(isEditing ? tm.round(tm.brand, UiHelper.dp(ctx, 7)) : tm.round(tm.brandSoft, UiHelper.dp(ctx, 7)));
            noteToggle.setOnClickListener(v -> {
                if (editingNotes.contains(c.id)) {
                    editingNotes.remove(c.id);
                    host.save(false);
                } else {
                    editingNotes.add(c.id);
                }
                renderList();
                UiHelper.buzz(ctx, 6);
            });
            noteHead.addView(noteToggle, UiHelper.lp(UiHelper.dp(ctx, 28), UiHelper.dp(ctx, 26)));
            body.addView(noteHead);
            body.addView(UiHelper.spacer(ctx, 6));

            if (isEditing) {
                EditText ta = new EditText(ctx);
                ta.setText(p.note == null ? "" : p.note);
                ta.setHint("নোট বা ক্লাসের লিংক লিখুন...");
                ta.setHintTextColor(tm.txt3);
                ta.setTextColor(tm.txt);
                ta.setTextSize(12.5f);
                ta.setTypeface(Fonts.reg(ctx));
                ta.setMinLines(3);
                ta.setGravity(Gravity.TOP | Gravity.START);
                ta.setBackground(tm.roundBorder(tm.surface, tm.brand, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 9)));
                ta.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8));
                LinearLayout linksBox = UiHelper.vBox(ctx);
                ta.addTextChangedListener(new TextWatcher() {
                    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                    @Override public void afterTextChanged(Editable s) {
                        p.note = s.toString();
                        renderLinkPills(linksBox, p.note, tm);
                        if (pendingNoteSave != null) handler.removeCallbacks(pendingNoteSave);
                        pendingNoteSave = () -> host.save(false);
                        handler.postDelayed(pendingNoteSave, 500);
                    }
                });
                body.addView(ta);
                body.addView(UiHelper.spacer(ctx, 6));
                renderLinkPills(linksBox, p.note, tm);
                body.addView(linksBox);
            } else {
                LinearLayout linksBox = UiHelper.vBox(ctx);
                renderLinkPills(linksBox, p.note, tm);
                if (linksBox.getChildCount() > 0) {
                    body.addView(linksBox);
                } else {
                    TextView emptyNote = UiHelper.text(ctx, "কোনো নোট লেখা হয়নি — পেন্সিল আইকনে ট্যাপ করে লিখুন।", 11, tm.txt3, Fonts.reg(ctx));
                    emptyNote.setOnClickListener(v -> {
                        editingNotes.add(c.id);
                        renderList();
                    });
                    body.addView(emptyNote);
                }
            }

            card.addView(body);
        }
        return card;
    }

    private View stepPill(String chapId, AppState.ChapterProgress p, SyllabusData.StepDef st, ThemeManager tm) {
        boolean on = p.getStep(st.key);
        LinearLayout pill = UiHelper.hBox(ctx);
        pill.setBackground(tm.roundBorder(
            on ? tm.brandSoft : tm.surface,
            on ? tm.brand : tm.line,
            UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 9)));
        pill.setPadding(UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 8));

        TextView box = Icons.view(ctx, "check", 9.5f, on ? Color.WHITE : Color.TRANSPARENT);
        box.setBackground(on
            ? tm.round(tm.brand, UiHelper.dp(ctx, 5))
            : tm.roundBorder(Color.TRANSPARENT, tm.line, UiHelper.dp(ctx, 1.5f), UiHelper.dp(ctx, 5)));
        pill.addView(box, UiHelper.lp(UiHelper.dp(ctx, 17), UiHelper.dp(ctx, 17)));
        pill.addView(UiHelper.hSpacer(ctx, 7));

        TextView lbl = UiHelper.text(ctx, st.title, 11.5f, on ? tm.brand : tm.txt,
            on ? Fonts.bold(ctx) : Fonts.med(ctx));
        pill.addView(lbl, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        pill.setOnClickListener(v -> {
            p.setStep(st.key, !on);
            host.state().markActivity();
            host.save(false);
            host.refreshStatsOnly();
            renderList();
            if (p.stepsDone() == 6) {
                host.celebrate();
                host.toast("🎉 অধ্যায় সম্পূর্ণ!", "ok");
            }
            UiHelper.buzz(ctx, 10);
        });
        return pill;
    }

    private void renderLinkPills(LinearLayout box, String noteText, ThemeManager tm) {
        box.removeAllViews();
        if (noteText == null || noteText.trim().isEmpty()) return;
        Matcher m = URL_PATTERN.matcher(noteText);
        String plain = noteText.replaceAll("https?://[^\\s<'\"]+", "").trim();
        if (!plain.isEmpty()) {
            TextView tv = UiHelper.text(ctx, plain, 12, tm.txt, Fonts.reg(ctx));
            box.addView(tv);
            box.addView(UiHelper.spacer(ctx, 5));
        }
        LinearLayout linksRow = null;
        int count = 0;
        while (m.find()) {
            String raw = m.group();
            while (raw.length() > 0 && ".,;:!?)".indexOf(raw.charAt(raw.length() - 1)) >= 0) {
                raw = raw.substring(0, raw.length() - 1);
            }
            final String url = raw;
            String label = "ওয়েব লিংক", icon = "globe";
            boolean isBrand = false;
            int col = tm.brand;
            String low = url.toLowerCase();
            if (low.contains("youtube.com") || low.contains("youtu.be")) {
                label = "YouTube ক্লাস"; icon = "youtube"; isBrand = true; col = tm.rose;
            } else if (low.contains("facebook.com") || low.contains("fb.watch") || low.contains("fb.com")) {
                label = "Facebook ক্লাস"; icon = "facebook-f"; isBrand = true; col = tm.accent;
            } else if (low.contains("drive.google.com") || low.contains("docs.google.com")) {
                label = "Google Drive"; icon = "google-drive"; isBrand = true; col = tm.amber;
            } else if (low.contains("instagram.com")) {
                label = "Instagram"; icon = "instagram"; isBrand = true; col = tm.rose;
            } else if (low.contains("tiktok.com")) {
                label = "TikTok"; icon = "tiktok"; isBrand = true; col = tm.txt;
            }

            if (count % 2 == 0) {
                linksRow = UiHelper.hBox(ctx);
                box.addView(linksRow);
                box.addView(UiHelper.spacer(ctx, 5));
            }
            LinearLayout lp = UiHelper.hBox(ctx);
            lp.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 99)));
            lp.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 5), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 5));
            lp.addView(isBrand ? Icons.brand(ctx, icon, 11.5f, col) : Icons.view(ctx, icon, 11.5f, col));
            lp.addView(UiHelper.hSpacer(ctx, 5));
            lp.addView(UiHelper.text(ctx, label, 11, col, Fonts.semi(ctx)));
            lp.setOnClickListener(v -> {
                try {
                    ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception e) {
                    host.toast("লিংক খোলা যায়নি", "warn");
                }
            });
            linksRow.addView(lp);
            linksRow.addView(UiHelper.hSpacer(ctx, 6));
            count++;
        }
    }

    public void flushPendingNote() {
        if (pendingNoteSave != null) {
            handler.removeCallbacks(pendingNoteSave);
            pendingNoteSave = null;
            host.save(false);
        }
    }
}
