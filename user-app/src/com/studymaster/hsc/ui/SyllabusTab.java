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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "সিলেবাস" tab — mockup subject list, chapters, revision and hard-notes screens. */
public class SyllabusTab {
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s<'\"]+", Pattern.CASE_INSENSITIVE);
    private static final int MODE_LIST = 0, MODE_CHAPTERS = 1, MODE_REVISION = 2, MODE_HARD = 3;

    private final Context ctx;
    private final AppHost host;
    private final ScrollView scroll;
    private final LinearLayout root;
    private final LinearLayout listContainer;
    private final LinearLayout chipsRow;
    private final EditText searchInput;
    private final TextView clearBtn;
    private LinearLayout titleBox;
    private View searchWrapView;
    private View chipScrollView;

    private int mode = MODE_LIST;
    private String currentSubjectId = null;
    private String expandedChapterId = null;
    private String revisionSelectedId = null;
    private String hardFilterBase = "সব";
    private boolean expandedAllSubjects = false;

    private String filter = "all";
    private String query = "";
    private final Set<String> editingNotes = new HashSet<>();
    private final Map<String, View> chapterViews = new LinkedHashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;
    private Runnable pendingNoteSave;

    public SyllabusTab(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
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
        searchInput = new EditText(ctx);
        clearBtn = Icons.view(ctx, "xmark", 13, host.theme().txt3);
        chipsRow = UiHelper.hBox(ctx);
        listContainer = UiHelper.vBox(ctx);
        listContainer.setClipChildren(false);
        listContainer.setClipToPadding(false);
        buildChrome();
    }

    public View view() { return scroll; }

    public void applyChromeTheme() {
        root.removeAllViews();
        buildChrome();
        renderList();
    }

    public void resetToList() {
        mode = MODE_LIST;
        expandedChapterId = null;
        renderList();
        scroll.scrollTo(0, 0);
    }

    public void openRevision() {
        mode = MODE_REVISION;
        revisionSelectedId = null;
        renderList();
        scroll.scrollTo(0, 0);
    }

    public void openHardNotes() {
        mode = MODE_HARD;
        renderList();
        scroll.scrollTo(0, 0);
    }

    public boolean handleBack() {
        if (mode != MODE_LIST) {
            mode = MODE_LIST;
            expandedChapterId = null;
            renderList();
            scroll.scrollTo(0, 0);
            return true;
        }
        return false;
    }

    private void buildChrome() {
        ThemeManager tm = host.theme();
        titleBox = UiHelper.vBox(ctx);
        root.addView(titleBox);

        // Search pill
        LinearLayout searchWrap = UiHelper.hBox(ctx);
        searchWrap.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 99)));
        searchWrap.setElevation(0);
        searchWrap.setPadding(UiHelper.dp(ctx, 16), 0, UiHelper.dp(ctx, 8), 0);
        searchWrap.addView(Icons.view(ctx, "magnifying-glass", 15, tm.txt3));
        searchWrap.addView(UiHelper.hSpacer(ctx, 9));
        searchInput.setHint("অধ্যায় বা বিষয় খুঁজুন");
        searchInput.setHintTextColor(tm.txt3);
        searchInput.setTextColor(tm.txt);
        searchInput.setTextSize(14f);
        searchInput.setTypeface(Fonts.reg(ctx));
        searchInput.setBackgroundColor(Color.TRANSPARENT);
        searchInput.setSingleLine(true);
        searchInput.setPadding(0, UiHelper.dp(ctx, 13), 0, UiHelper.dp(ctx, 13));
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
        searchWrapView = searchWrap;
        root.addView(searchWrap);
        root.addView(UiHelper.spacer(ctx, 12));

        // Filter chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(ctx);
        chipScroll.setHorizontalScrollBarEnabled(false);
        if (chipsRow.getParent() instanceof HorizontalScrollView) {
            ((HorizontalScrollView) chipsRow.getParent()).removeView(chipsRow);
        }
        rebuildChips();
        chipScroll.addView(chipsRow);
        chipScrollView = chipScroll;
        root.addView(chipScroll);
        root.addView(UiHelper.spacer(ctx, 14));

        if (listContainer.getParent() instanceof LinearLayout) {
            ((LinearLayout) listContainer.getParent()).removeView(listContainer);
        }
        root.addView(listContainer);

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
            { "all", "সব" },
            { "pending", "বাকি" },
            { "due", "রিভিশন" },
            { "hard", "কঠিন" }
        };
        for (int i = 0; i < defs.length; i++) {
            final String key = defs[i][0];
            boolean on = key.equals(filter);
            TextView chip = UiKit.chip(ctx, tm, defs[i][1], on);
            chip.setOnClickListener(v -> {
                filter = key;
                rebuildChips();
                renderList();
                UiHelper.buzz(ctx, 8);
            });
            chipsRow.addView(chip);
            if (i < defs.length - 1) chipsRow.addView(UiHelper.hSpacer(ctx, 8));
        }
    }

    public void jumpTo(String chapterId) {
        SyllabusData.Chapter c = host.chapterIndex().get(chapterId);
        if (c == null) return;
        filter = "all";
        query = "";
        searchInput.setText("");
        rebuildChips();
        mode = MODE_CHAPTERS;
        currentSubjectId = c.subId;
        expandedChapterId = chapterId;
        renderList();
        scrollToChapter(chapterId);
    }

    private void scrollToChapter(String chapterId) {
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
        ThemeManager tm = host.theme();
        scroll.setBackground(tm.bgDrawable());
        renderTitle(tm);
        boolean isList = mode == MODE_LIST;
        if (searchWrapView != null) searchWrapView.setVisibility(isList ? View.VISIBLE : View.GONE);
        if (chipScrollView != null) chipScrollView.setVisibility(isList ? View.VISIBLE : View.GONE);
        listContainer.removeAllViews();
        chapterViews.clear();
        switch (mode) {
            case MODE_CHAPTERS: renderChapters(tm); break;
            case MODE_REVISION: renderRevision(tm); break;
            case MODE_HARD: renderHard(tm); break;
            default: renderSubjectList(tm); break;
        }
        UiKit.applyEnterAnimations(listContainer);
    }

    private void renderTitle(ThemeManager tm) {
        if (titleBox == null) return;
        titleBox.removeAllViews();
        AppState s = host.state();
        if (mode == MODE_CHAPTERS) {
            SyllabusData.Subject sub = findSubject(currentSubjectId);
            LinearLayout head = UiHelper.hBox(ctx);
            TextView back = Icons.view(ctx, "arrow-left", 18, tm.txt);
            back.setPadding(UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8));
            back.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); handleBack(); });
            head.addView(back);
            LinearLayout col = UiHelper.vBox(ctx);
            col.addView(UiHelper.text(ctx, sub != null ? sub.subject : "সিলেবাস", 24, tm.txt, Fonts.bold(ctx)));
            if (sub != null) {
                col.addView(UiHelper.spacer(ctx, 2));
                col.addView(UiHelper.text(ctx,
                    SyllabusData.bn(sub.chapters.size()) + "টি অধ্যায়ের মধ্যে "
                        + SyllabusData.bn(UiKit.subjectDoneCount(s, sub)) + "টি শেষ",
                    12.5f, tm.txt2, Fonts.reg(ctx)));
            }
            head.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            titleBox.addView(head);
        } else if (mode == MODE_REVISION) {
            titleBox.addView(UiKit.screenHeader(ctx, tm, "রিভিশন", "ভুলে যাওয়ার আগেই আবার পড়ুন"));
        } else if (mode == MODE_HARD) {
            titleBox.addView(UiKit.screenHeader(ctx, tm, "কঠিন খাতা", "যা বুঝতে কষ্ট হয়, পরীক্ষার আগে সেগুলো আগে দেখুন"));
        } else {
            int done = 0;
            for (SyllabusData.Subject sub : host.activeSyllabus()) done += UiKit.subjectDoneCount(s, sub);
            int total = host.totalChapters();
            titleBox.addView(UiKit.screenHeader(ctx, tm, "সিলেবাস",
                SyllabusData.bn(total) + "টি অধ্যায়ের মধ্যে " + SyllabusData.bn(done) + "টি শেষ, বাকি "
                    + SyllabusData.bn(Math.max(0, total - done)) + "টি"));
        }
        titleBox.addView(UiHelper.spacer(ctx, 14));
    }

    private SyllabusData.Subject findSubject(String id) {
        if (id == null) return null;
        for (SyllabusData.Subject sub : host.activeSyllabus()) if (sub.id.equals(id)) return sub;
        return null;
    }

    // ---------- subject list ----------
    private void renderSubjectList(ThemeManager tm) {
        AppState state = host.state();
        boolean filtering = !query.isEmpty() || !"all".equals(filter);
        boolean defaultMode = !filtering;

        class Row { SyllabusData.Subject sub; int shown, done, steps, pct; }
        List<Row> rows = new ArrayList<>();
        for (SyllabusData.Subject sub : host.activeSyllabus()) {
            Row r = new Row();
            r.sub = sub;
            for (SyllabusData.Chapter c : sub.chapters) {
                AppState.ChapterProgress p = state.prog(c.id);
                if (p.isDone()) r.done++;
                r.steps += p.stepsDone();
                if (matchesFilter(sub, c, p)) r.shown++;
            }
            if (r.shown == 0) continue;
            r.pct = sub.chapters.isEmpty() ? 0 : Math.round(r.steps * 100f / (sub.chapters.size() * 6f));
            rows.add(r);
        }

        if (rows.isEmpty()) {
            LinearLayout empty = UiHelper.vBox(ctx);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 36), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 36));
            empty.addView(Icons.view(ctx, "magnifying-glass", 26, tm.txt3));
            empty.addView(UiHelper.spacer(ctx, 10));
            TextView empTxt = UiHelper.text(ctx, "কোনো অধ্যায় পাওয়া যায়নি।", 13.5f, tm.txt2, Fonts.med(ctx));
            empTxt.setGravity(Gravity.CENTER);
            empty.addView(empTxt, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            listContainer.addView(empty);
            return;
        }

        for (Row r : rows) {
            listContainer.addView(subjectRow(tm, r.sub, r.done, r.steps, r.pct, r.shown, filtering));
            listContainer.addView(UiHelper.spacer(ctx, 12));
        }
    }

    private View subjectRow(ThemeManager tm, SyllabusData.Subject sub, int sDone, int sSteps, int sPct, int shown, boolean filtering) {
        LinearLayout row = UiHelper.hBox(ctx);
        row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 22)));
        row.setElevation(0);
        int px = UiHelper.dp(ctx, 14);
        row.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        row.addView(UiKit.iconTile(ctx, tm, sPct >= 50 ? "green" : "indigo", "book-open", 19, 48));
        row.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(UiHelper.text(ctx, sub.subject, 15.5f, tm.txt, Fonts.bold(ctx)));
        col.addView(UiHelper.spacer(ctx, 2));
        String subText = filtering
            ? SyllabusData.bn(shown) + "/" + SyllabusData.bn(sub.chapters.size()) + " অধ্যায় দেখা যাচ্ছে"
            : (sSteps == 0 && sDone == 0
                ? "০/" + SyllabusData.bn(sub.chapters.size()) + " অধ্যায় শেষ। এখনও শুরু হয়নি"
                : SyllabusData.bn(sDone) + "/" + SyllabusData.bn(sub.chapters.size()) + " অধ্যায় শেষ");
        col.addView(UiHelper.text(ctx, subText, 12, tm.txt2, Fonts.reg(ctx)));
        col.addView(UiHelper.spacer(ctx, 7));
        col.addView(UiKit.progressBar(ctx, tm, sPct / 100f));
        row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(UiHelper.hSpacer(ctx, 8));
        row.addView(UiHelper.text(ctx, sPct + "%", 15, tm.txt, Fonts.numBold(ctx)));
        row.addView(UiHelper.hSpacer(ctx, 4));
        row.addView(Icons.view(ctx, "chevron-right", 14, tm.txt));
        row.setOnClickListener(v -> {
            UiHelper.buzz(ctx, 8);
            mode = MODE_CHAPTERS;
            currentSubjectId = sub.id;
            expandedChapterId = null;
            renderList();
            scroll.scrollTo(0, 0);
        });
        return row;
    }

    // ---------- chapters ----------
    private void renderChapters(ThemeManager tm) {
        SyllabusData.Subject sub = findSubject(currentSubjectId);
        if (sub == null) { mode = MODE_LIST; renderList(); return; }
        AppState s = host.state();
        if (sub.chapters.isEmpty()) {
            listContainer.addView(UiHelper.text(ctx, "এই বিষয়ে কোনো অধ্যায় নেই।", 14, tm.txt2, Fonts.reg(ctx)));
            return;
        }

        for (SyllabusData.Chapter c : sub.chapters) {
            View row = buildChapterRow(tm, sub, c, s.prog(c.id));
            chapterViews.put(c.id, row);
            listContainer.addView(row);
            listContainer.addView(UiHelper.spacer(ctx, 12));
        }

        LinearLayout hardRow = UiKit.rowCard(ctx, tm, "amber", "bookmark",
            "কঠিন খাতা", "কঠিন অধ্যায়গুলো এক জায়গায়", "chevron");
        hardRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); openHardNotes(); });
        listContainer.addView(hardRow);
    }

    private View buildChapterRow(ThemeManager tm, SyllabusData.Subject sub, SyllabusData.Chapter c, AppState.ChapterProgress p) {
        boolean isOpen = c.id.equals(expandedChapterId);
        LinearLayout card = UiHelper.vBox(ctx);
        card.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 22)));
        card.setElevation(0);
        LinearLayout head = UiHelper.hBox(ctx);
        int px = UiHelper.dp(ctx, 14);
        head.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        head.addView(UiKit.iconTile(ctx, tm, "amber", "book-open", 19, 48));
        head.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(UiHelper.text(ctx, UiKit.chapterDisplay(sub, c), 15.5f, tm.txt, Fonts.bold(ctx)));
        col.addView(UiHelper.spacer(ctx, 2));
        col.addView(UiHelper.text(ctx,
            SyllabusData.bn(6) + "টির মধ্যে " + SyllabusData.bn(p.stepsDone()) + "টি ধাপ শেষ",
            12, tm.txt2, Fonts.reg(ctx)));
        col.addView(UiHelper.spacer(ctx, 7));
        col.addView(UiKit.progressBar(ctx, tm, p.stepsDone() / 6f));
        head.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(UiHelper.hSpacer(ctx, 8));
        head.addView(Icons.view(ctx, isOpen ? "chevron-down" : "chevron-right", 14, tm.txt));
        head.setOnClickListener(v -> {
            expandedChapterId = isOpen ? null : c.id;
            renderList();
            UiHelper.buzz(ctx, 6);
        });
        card.addView(head);

        if (isOpen) {
            card.addView(UiHelper.divider(ctx, tm.line));
            card.addView(buildExpandedBody(tm, sub, c, p));
        }
        return card;
    }

    private View stepGrid(ThemeManager tm, SyllabusData.Chapter c, AppState.ChapterProgress p) {
        LinearLayout grid = UiHelper.vBox(ctx);
        for (int r = 0; r < 2; r++) {
            LinearLayout row = UiHelper.hBox(ctx);
            for (int i = 0; i < 3; i++) {
                String key = UiKit.STEP_ORDER[r * 3 + i];
                row.addView(stepPillMock(tm, c, p, key), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                if (i < 2) row.addView(UiHelper.hSpacer(ctx, 8));
            }
            grid.addView(row);
            if (r == 0) grid.addView(UiHelper.spacer(ctx, 8));
        }
        return grid;
    }

    private View stepPillMock(ThemeManager tm, SyllabusData.Chapter c, AppState.ChapterProgress p, String key) {
        boolean on = p.getStep(key);
        boolean first5 = p.theory && p.notes && p.cq && p.mcq && p.rev1;
        boolean dashedNext = !on && "rev2".equals(key) && first5;
        LinearLayout pill = UiHelper.hBox(ctx);
        pill.setGravity(Gravity.CENTER);
        if (on) {
            pill.setBackground(tm.round(tm.tileGreenBg, UiHelper.dp(ctx, 12)));
        } else if (dashedNext) {
            pill.setBackground(tm.dashedBorder(tm.tileAmberBg, Color.parseColor("#E8A33D"), UiHelper.dp(ctx, 1.5f), UiHelper.dp(ctx, 12)));
        } else {
            pill.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 12)));
        }
        pill.setPadding(UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 11));
        if (on) {
            pill.addView(Icons.view(ctx, "check", 12, tm.tileGreenIcon));
            pill.addView(UiHelper.hSpacer(ctx, 5));
            pill.addView(UiHelper.text(ctx, UiKit.stepShortLabel(key), 13.5f, tm.tileGreenIcon, Fonts.bold(ctx)));
        } else {
            pill.addView(UiHelper.text(ctx, UiKit.stepShortLabel(key), 13.5f,
                dashedNext ? tm.txt : tm.txt2, dashedNext ? Fonts.bold(ctx) : Fonts.semi(ctx)));
        }
        pill.setOnClickListener(v -> {
            p.setStep(key, !on);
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

    private View buildExpandedBody(ThemeManager tm, SyllabusData.Subject sub, SyllabusData.Chapter c, AppState.ChapterProgress p) {
        LinearLayout body = UiHelper.vBox(ctx);
        int pad = UiHelper.dp(ctx, 12);
        body.setPadding(pad, pad, pad, pad);
        body.addView(stepGrid(tm, c, p));
        body.addView(UiHelper.spacer(ctx, 12));

        // Difficulty + mark-all controls
        LinearLayout controls = UiHelper.hBox(ctx);
        TextView diffBtn = UiHelper.text(ctx, SyllabusData.diffLabel(p.diff), 11.5f, tm.txt, Fonts.semi(ctx));
        diffBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        diffBtn.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8));
        diffBtn.setOnClickListener(v -> {
            if ("easy".equals(p.diff)) p.diff = "med";
            else if ("med".equals(p.diff)) p.diff = "hard";
            else p.diff = "easy";
            host.save(false);
            renderList();
            UiHelper.buzz(ctx, 8);
        });
        controls.addView(diffBtn);
        controls.addView(UiHelper.hSpacer(ctx, 8));
        boolean allDone = p.stepsDone() == 6;
        LinearLayout allBtn = UiHelper.hBox(ctx);
        allBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        allBtn.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 7));
        allBtn.addView(Icons.view(ctx, allDone ? "rotate-left" : "check-double", 12, tm.brand));
        allBtn.addView(UiHelper.hSpacer(ctx, 6));
        allBtn.addView(UiHelper.text(ctx, allDone ? "রিসেট করুন" : "সব শেষ করুন", 11.5f, tm.txt, Fonts.bold(ctx)));
        allBtn.setOnClickListener(v -> {
            boolean target = p.stepsDone() != 6;
            for (String key : UiKit.STEP_ORDER) p.setStep(key, target);
            host.state().markActivity();
            host.save(false);
            host.refreshStatsOnly();
            renderList();
            host.toast(target ? "✅ পুরো অধ্যায় সম্পন্ন" : "🔄 অধ্যায় রিসেট", "ok");
            if (target) host.celebrate();
            UiHelper.buzz(ctx, 12);
        });
        controls.addView(allBtn);
        body.addView(controls);
        body.addView(UiHelper.spacer(ctx, 12));

        // Video classes for this chapter (merged Classes feature)
        LinearLayout videoRow = UiHelper.hBox(ctx);
        LinearLayout watchBtn = UiHelper.hBox(ctx);
        watchBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        watchBtn.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8));
        watchBtn.addView(Icons.view(ctx, "play", 11, tm.brand));
        watchBtn.addView(UiHelper.hSpacer(ctx, 6));
        watchBtn.addView(UiHelper.text(ctx, "ভিডিও ক্লাস", 11.5f, tm.txt, Fonts.bold(ctx)));
        watchBtn.setClickable(true);
        watchBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openChapterVideos(c.id); });
        videoRow.addView(watchBtn);
        videoRow.addView(UiHelper.hSpacer(ctx, 8));
        LinearLayout addVidBtn = UiHelper.hBox(ctx);
        addVidBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        addVidBtn.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8));
        addVidBtn.addView(Icons.view(ctx, "plus", 11, tm.brand));
        addVidBtn.addView(UiHelper.hSpacer(ctx, 6));
        addVidBtn.addView(UiHelper.text(ctx, "ভিডিও যোগ করুন", 11.5f, tm.txt, Fonts.bold(ctx)));
        addVidBtn.setClickable(true);
        addVidBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openAddVideoForChapter(c.id); });
        videoRow.addView(addVidBtn);
        if (host.state() != null && host.state().mergeEnabled) {
            body.addView(UiHelper.spacer(ctx, 10));
            body.addView(videoRow);
            body.addView(UiHelper.spacer(ctx, 12));
        }

        // Notes with editor toggle + clickable link pills (existing behaviour)
        boolean isEditing = editingNotes.contains(c.id);
        LinearLayout noteHead = UiHelper.hBox(ctx);
        noteHead.addView(UiHelper.text(ctx, "অধ্যায়ের নোট", 12.5f, tm.txt2, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView noteToggle = Icons.view(ctx, isEditing ? "check" : "pencil", 11, isEditing ? Color.WHITE : tm.brand);
        noteToggle.setBackground(isEditing ? tm.round(tm.brand, UiHelper.dp(ctx, 8)) : tm.round(tm.brandSoft, UiHelper.dp(ctx, 8)));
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
        noteHead.addView(noteToggle, UiHelper.lp(UiHelper.dp(ctx, 28), UiHelper.dp(ctx, 28)));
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
            ta.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
            int tp = UiHelper.dp(ctx, 10);
            ta.setPadding(tp, tp, tp, tp);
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
        return body;
    }

    // ---------- revision ----------
    private void renderRevision(ThemeManager tm) {
        List<SyllabusData.Chapter> due = UiKit.dueChapters(host);
        int todayCount = Math.min(3, due.size());
        LinearLayout hero = UiKit.heroBox(ctx, tm);
        hero.addView(UiHelper.text(ctx, "আজ করার মতো", 12.5f, Color.argb(215, 255, 255, 255), Fonts.reg(ctx)));
        hero.addView(UiHelper.spacer(ctx, 5));
        hero.addView(UiHelper.text(ctx, SyllabusData.bn(todayCount) + "টি অধ্যায়", 22, Color.WHITE, Fonts.bold(ctx)));
        hero.addView(UiHelper.spacer(ctx, 5));
        hero.addView(UiHelper.text(ctx,
            due.isEmpty() ? "আপাতত কোনো রিভিশন বাকি নেই"
                : "বাকি " + SyllabusData.bn(due.size()) + "টি থেকে অল্প অল্প করে ভাগ করা",
            13, Color.argb(215, 255, 255, 255), Fonts.reg(ctx)));
        listContainer.addView(hero);
        listContainer.addView(UiHelper.spacer(ctx, 14));

        if (due.isEmpty()) {
            LinearLayout row = UiKit.rowCard(ctx, tm, "green", "check",
                "সব রিভিশন ঠিক সময়ে আছে", "নতুন করে পড়া শেষ হলে এখানে আসবে", null);
            listContainer.addView(row);
        } else {
            for (int i = 0; i < todayCount; i++) {
                final SyllabusData.Chapter c = due.get(i);
                LinearLayout row = UiKit.rowCard(ctx, tm, "amber", "rotate-left",
                    UiKit.chapterShortName(c.name), "আজ", "chevron");
                if (c.id.equals(revisionSelectedId)) {
                    row.setBackground(tm.roundBorder(tm.surface, tm.brand, UiHelper.dp(ctx, 1.5f), UiHelper.dp(ctx, 22)));
                }
                row.setOnClickListener(v -> {
                    UiHelper.buzz(ctx, 8);
                    if (c.id.equals(revisionSelectedId)) {
                        host.startStudyWith(c.id, 25);
                    } else {
                        revisionSelectedId = c.id;
                        renderList();
                    }
                });
                listContainer.addView(row);
                listContainer.addView(UiHelper.spacer(ctx, 12));
            }
        }

        listContainer.addView(UiKit.sectionTitle(ctx, tm, "পড়ার পর কেমন মনে আছে?"));
        LinearLayout cards = UiHelper.hBox(ctx);
        String[][] defs = {
            {"ভুলে গেছি", "কাল আবার", "1"},
            {"মোটামুটি", "৩ দিন পর", "3"},
            {"ভালো", "৭ দিন পর", "7"}
        };
        for (int i = 0; i < defs.length; i++) {
            final int days = Integer.parseInt(defs[i][2]);
            LinearLayout c = UiKit.cardBox(ctx, tm, 14);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            c.setPadding(UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 16));
            TextView t1 = UiHelper.text(ctx, defs[i][0], 15, tm.txt, Fonts.bold(ctx));
            t1.setGravity(Gravity.CENTER);
            c.addView(t1);
            c.addView(UiHelper.spacer(ctx, 3));
            TextView t2 = UiHelper.text(ctx, defs[i][1], 12, tm.txt2, Fonts.reg(ctx));
            t2.setGravity(Gravity.CENTER);
            c.addView(t2);
            c.setOnClickListener(v -> applyRevisionFeedback(days));
            cards.addView(c, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            if (i < defs.length - 1) cards.addView(UiHelper.hSpacer(ctx, 10));
        }
        listContainer.addView(cards);
    }

    private void applyRevisionFeedback(int days) {
        AppState s = host.state();
        String targetId = revisionSelectedId;
        if (targetId == null) {
            List<SyllabusData.Chapter> due = UiKit.dueChapters(host);
            targetId = due.isEmpty() ? null : due.get(0).id;
        }
        if (targetId == null) {
            host.toast("আগে একটি রিভিশন অধ্যায় বেছে নিন", "warn");
            return;
        }
        AppState.ChapterProgress p = s.prog(targetId);
        if (p.rev2) {
            host.toast("এই অধ্যায়ের রিভিশন শেষ", "info");
            return;
        }
        int gap = s.revGapDays > 0 ? s.revGapDays : 7;
        p.dates.put("rev1", SyllabusData.dayShift(SyllabusData.todayStr(), -(gap - days)));
        s.markActivity();
        revisionSelectedId = null;
        host.save(true);
        host.refreshStatsOnly();
        host.toast(days == 1 ? "কাল আবার এই অধ্যায়টি দেখানো হবে"
            : SyllabusData.bn(days) + " দিন পর আবার মনে করিয়ে দেওয়া হবে", "ok");
        UiHelper.buzz(ctx, 10);
        renderList();
    }

    // ---------- hard notes ----------
    private void renderHard(ThemeManager tm) {
        AppState s = host.state();
        List<SyllabusData.Chapter> hard = new ArrayList<>();
        List<String> bases = new ArrayList<>();
        for (SyllabusData.Subject sub : host.activeSyllabus()) {
            for (SyllabusData.Chapter c : sub.chapters) {
                if ("hard".equals(s.prog(c.id).diff)) {
                    hard.add(c);
                    String base = UiKit.baseSubject(c.subject);
                    if (!bases.contains(base)) bases.add(base);
                }
            }
        }
        if (!"সব".equals(hardFilterBase) && !bases.contains(hardFilterBase)) hardFilterBase = "সব";

        LinearLayout chipRow = UiHelper.hBox(ctx);
        List<String> chipLabels = new ArrayList<>();
        chipLabels.add("সব");
        chipLabels.addAll(bases);
        for (int i = 0; i < chipLabels.size(); i++) {
            final String label = chipLabels.get(i);
            TextView chip = UiKit.chip(ctx, tm, label, label.equals(hardFilterBase));
            chip.setOnClickListener(v -> { hardFilterBase = label; renderList(); UiHelper.buzz(ctx, 8); });
            chipRow.addView(chip);
            if (i < chipLabels.size() - 1) chipRow.addView(UiHelper.hSpacer(ctx, 8));
        }
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.addView(chipRow);
        listContainer.addView(hsv);
        listContainer.addView(UiHelper.spacer(ctx, 14));

        List<SyllabusData.Chapter> filtered = new ArrayList<>();
        for (SyllabusData.Chapter c : hard) {
            if ("সব".equals(hardFilterBase) || UiKit.baseSubject(c.subject).equals(hardFilterBase)) filtered.add(c);
        }

        if (filtered.isEmpty()) {
            LinearLayout empty = UiKit.cardBox(ctx, tm, 16);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView t = UiHelper.text(ctx,
                hard.isEmpty() ? "এখনো কোনো অধ্যায় কঠিন হিসেবে চিহ্নিত নেই" : "এই বিষয়ে কোনো কঠিন অধ্যায় নেই",
                14.5f, tm.txt, Fonts.bold(ctx));
            t.setGravity(Gravity.CENTER);
            empty.addView(t);
            empty.addView(UiHelper.spacer(ctx, 4));
            TextView sub2 = UiHelper.text(ctx, "অধ্যায়ের ভেতরে কঠিন ট্যাগ বদলে চিহ্নিত করুন।", 12, tm.txt2, Fonts.reg(ctx));
            sub2.setGravity(Gravity.CENTER);
            empty.addView(sub2);
            listContainer.addView(empty);
            listContainer.addView(UiHelper.spacer(ctx, 12));
        } else {
            for (final SyllabusData.Chapter c : filtered) {
                AppState.ChapterProgress p = s.prog(c.id);
                String firstLine = "";
                if (p.note != null && !p.note.trim().isEmpty()) {
                    firstLine = p.note.trim().split("\\n")[0].trim();
                }
                String title = !firstLine.isEmpty()
                    ? (firstLine.length() > 30 ? firstLine.substring(0, 30) + "…" : firstLine)
                    : UiKit.chapterShortName(c.name);
                String sub = UiKit.baseSubject(c.subject) + (!firstLine.isEmpty() ? ", নোট দেখুন" : ", আবার দেখতে হবে");
                LinearLayout row = UiKit.rowCard(ctx, tm, "amber", "bookmark", title, sub, "chevron");
                row.setOnClickListener(v -> {
                    UiHelper.buzz(ctx, 8);
                    mode = MODE_CHAPTERS;
                    currentSubjectId = c.subId;
                    expandedChapterId = c.id;
                    renderList();
                    scrollToChapter(c.id);
                });
                listContainer.addView(row);
                listContainer.addView(UiHelper.spacer(ctx, 12));
            }
        }

        LinearLayout camRow = UiKit.rowCard(ctx, tm, "indigo", "camera",
            "খাতার ছবি তুলে রাখুন", "কঠিন অংক বা বোর্ডের লেখা", "plus");
        camRow.setOnClickListener(v -> {
            UiHelper.buzz(ctx, 8);
            if (filtered.isEmpty()) {
                host.toast("আগে একটি অধ্যায় কঠিন হিসেবে চিহ্নিত করুন", "warn");
                return;
            }
            SyllabusData.Chapter c = filtered.get(0);
            host.toast("কঠিন অধ্যায়ের নোটে ছবির বিবরণ লিখে রাখুন", "info");
            mode = MODE_CHAPTERS;
            currentSubjectId = c.subId;
            expandedChapterId = c.id;
            renderList();
            scrollToChapter(c.id);
        });
        listContainer.addView(camRow);
        listContainer.addView(UiHelper.spacer(ctx, 14));

        LinearLayout btn = UiKit.amberButton(ctx, tm, "কঠিনগুলো রিভিশন দিন");
        btn.setOnClickListener(v -> {
            UiHelper.buzz(ctx, 8);
            if (hard.isEmpty()) host.toast("কোনো কঠিন অধ্যায় নেই", "warn");
            else openRevision();
        });
        listContainer.addView(btn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 52)));
    }

    // ---------- filters ----------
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
