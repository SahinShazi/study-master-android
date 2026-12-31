package com.studymaster.hsc.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.data.RemoteConfigManager;
import com.studymaster.hsc.data.SyllabusData;

/**
 * Redesigned 4-slide welcome in the app's own design language
 * (indigo hero, amber CTA, green progress; light + dark aware).
 */
public class WelcomeModal {
    public interface Listener {
        void onFinished();
    }

    private final Context ctx;
    private final AppHost host;
    private final Listener listener;

    public WelcomeModal(Context ctx, AppHost host, Listener listener) {
        this.ctx = ctx;
        this.host = host;
        this.listener = listener;
    }

    public void show() {
        ThemeManager tm = host.theme();
        final RemoteConfigManager.Config cfg = host.remoteConfig() != null
            ? host.remoteConfig().get() : new RemoteConfigManager.Config();
        Dialog d = new Dialog(ctx, android.R.style.Theme_DeviceDefault_NoActionBar);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(false);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(tm.bg));
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                View dec = d.getWindow().getDecorView();
                int fl = dec.getSystemUiVisibility();
                if (!tm.isDark) fl |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                else fl &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                dec.setSystemUiVisibility(fl);
            }
        }

        LinearLayout root = UiHelper.vBox(ctx);
        root.setBackground(tm.bgDrawable());
        root.setClipChildren(false);
        root.setPadding(UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 22));

        // Top bar: logo + skip
        LinearLayout top = UiHelper.hBox(ctx);
        FrameLayout logoBox = new FrameLayout(ctx);
        logoBox.setBackground(tm.roundBorder(tm.logoBg, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 12)));
        ImageView logoImg = new ImageView(ctx);
        Bitmap lb = UiHelper.loadAssetBitmap(ctx, "images/logo_light.png");
        if (lb != null) {
            logoImg.setImageBitmap(lb);
            logoImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int lp = UiHelper.dp(ctx, 2);
            logoImg.setPadding(lp, lp, lp, lp);
        }
        logoBox.addView(logoImg);
        top.addView(logoBox, UiHelper.lp(UiHelper.dp(ctx, 36), UiHelper.dp(ctx, 36)));
        top.addView(UiHelper.hSpacer(ctx, 9));
        top.addView(UiHelper.text(ctx, "Study Master", 15.5f, tm.txt, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView skipBtn = UiHelper.text(ctx, "স্কিপ", 12.5f, tm.txt2, Fonts.bold(ctx));
        skipBtn.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
        skipBtn.setOnClickListener(v -> { d.dismiss(); if (listener != null) listener.onFinished(); });
        top.addView(skipBtn);
        root.addView(top);

        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        sv.setVerticalFadingEdgeEnabled(false);
        sv.setClipChildren(false);
        sv.setFillViewport(true);
        LinearLayout stage = UiHelper.vBox(ctx);
        stage.setGravity(Gravity.CENTER);
        stage.setClipChildren(false);
        stage.setPadding(0, UiHelper.dp(ctx, 14), 0, UiHelper.dp(ctx, 12));
        sv.addView(stage);
        root.addView(sv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        View[] dots = new View[4];
        LinearLayout dotsRow = UiHelper.hBox(ctx);
        dotsRow.setGravity(Gravity.CENTER);
        for (int i = 0; i < 4; i++) {
            dots[i] = new View(ctx);
            dotsRow.addView(dots[i], UiHelper.lp(UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 9)));
            if (i < 3) dotsRow.addView(UiHelper.hSpacer(ctx, 7));
        }
        root.addView(dotsRow);
        root.addView(UiHelper.spacer(ctx, 16));

        LinearLayout nav = UiHelper.hBox(ctx);
        TextView prevBtn = UiHelper.text(ctx, "পূর্ববর্তী", 13.5f, tm.txt2, Fonts.bold(ctx));
        prevBtn.setGravity(Gravity.CENTER);
        prevBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
        prevBtn.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 13));

        LinearLayout nextBtn = UiHelper.hBox(ctx);
        nextBtn.setGravity(Gravity.CENTER);
        nextBtn.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 14)));
        nextBtn.setClipToOutline(true);
        nextBtn.setElevation(0);
        TextView nextLabel = UiHelper.text(ctx, "পরবর্তী", 14f, tm.onAmber, Fonts.bold(ctx));
        nextBtn.addView(nextLabel);

        nav.addView(prevBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        nav.addView(UiHelper.hSpacer(ctx, 10));
        nav.addView(nextBtn, UiHelper.lp(0, UiHelper.dp(ctx, 50), 1.4f));
        root.addView(nav);

        final int[] idx = {0};
        Runnable[] paint = new Runnable[1];
        paint[0] = () -> {
            stage.removeAllViews();
            sv.scrollTo(0, 0);
            for (int i = 0; i < 4; i++) {
                dots[i].setBackground(tm.circle(i == idx[0] ? tm.amber : tm.progressTrack, 0, 0));
                dots[i].setLayoutParams(UiHelper.lp(UiHelper.dp(ctx, i == idx[0] ? 22 : 9), UiHelper.dp(ctx, 9)));
                dots[i].requestLayout();
            }
            prevBtn.setVisibility(idx[0] == 0 ? View.GONE : View.VISIBLE);
            nextLabel.setText(idx[0] == 3 ? "শুরু করুন" : "পরবর্তী");
            skipBtn.setVisibility(idx[0] == 3 ? View.GONE : View.VISIBLE);

            if (idx[0] == 3) {
                int avSize = UiHelper.dp(ctx, 168);
                FrameLayout avFrame = new FrameLayout(ctx);
                avFrame.setBackground(tm.circle(tm.btnAmber2, 0, 0));
                avFrame.setElevation(0);
                avFrame.setClipChildren(false);
                ImageView av = new ImageView(ctx);
                av.setScaleType(ImageView.ScaleType.CENTER_CROP);
                av.setLayoutParams(new FrameLayout.LayoutParams(
                    UiHelper.dp(ctx, 154), UiHelper.dp(ctx, 154), Gravity.CENTER));
                loadAuthorPhoto(av, cfg);
                avFrame.addView(av);
                stage.addView(avFrame, UiHelper.lp(avSize, avSize));
                stage.addView(UiHelper.spacer(ctx, 18));
            } else {
                WelcomeArtView art = new WelcomeArtView(ctx, idx[0], tm);
                stage.addView(art, UiHelper.lp(UiHelper.dp(ctx, 260), UiHelper.dp(ctx, 205)));
                stage.addView(UiHelper.spacer(ctx, 6));
            }

            if (idx[0] == 0) {
                addCentered(stage, "পড়াশোনা এখন আরও গোছানো", 23, tm.txt, Fonts.bold(ctx));
                stage.addView(UiHelper.spacer(ctx, 9));
                addCentered(stage,
                    "আজ কী পড়বেন, কতটুকু শেষ হয়েছে আর পরীক্ষা কতদূরে — সব এক জায়গায়, সম্পূর্ণ বাংলায়।",
                    13.5f, tm.txt2, Fonts.reg(ctx));
                stage.addView(UiHelper.spacer(ctx, 16));
                int subjCount = SyllabusData.FULL_SYLLABUS.size();
                int chapCount = SyllabusData.countChapters(SyllabusData.FULL_SYLLABUS);
                addPillRow(stage, tm, new String[][] {
                    { "bolt", "অফলাইনেই চলবে" },
                    { "book-open", SyllabusData.bn(subjCount) + "+ বিষয়" },
                    { "layer-group", SyllabusData.bn(chapCount) + "+ অধ্যায়" }
                });
            } else if (idx[0] == 1) {
                addCentered(stage, "আপনার পড়ার সঙ্গী", 22, tm.txt, Fonts.bold(ctx));
                stage.addView(UiHelper.spacer(ctx, 12));
                addFeatureCard(stage, tm, "green", "bullseye", "আজকের প্ল্যান ও রিমাইন্ডার",
                    "প্রতিদিনের ছোট লক্ষ্য আর সময়মতো রিমাইন্ডার");
                stage.addView(UiHelper.spacer(ctx, 10));
                addFeatureCard(stage, tm, "indigo", "book-open", "৬ ধাপে অধ্যায় শেষ",
                    "থিওরি, নোট, অনুশীলন, MCQ, CQ, রিভিশন");
                stage.addView(UiHelper.spacer(ctx, 10));
                addFeatureCard(stage, tm, "amber", "stopwatch", "ফোকাস টাইমার ও স্টাডি রুম",
                    "বন্ধুদের সঙ্গে মনোযোগ ধরে রাখুন");
            } else if (idx[0] == 2) {
                addCentered(stage, "মাত্র তিন ধাপেই শুরু", 22, tm.txt, Fonts.bold(ctx));
                stage.addView(UiHelper.spacer(ctx, 12));
                addGuideStep(stage, tm, "১", "নিজের ক্লাস বেছে নিন",
                    "শ্রেণি, বিভাগ আর পরীক্ষার সাল দিন");
                stage.addView(UiHelper.spacer(ctx, 10));
                addGuideStep(stage, tm, "২", "আজকের কাজ থেকে শুরু করুন",
                    "জরুরি অধ্যায়টি এক ট্যাপে টাইমারে খুলুন");
                stage.addView(UiHelper.spacer(ctx, 10));
                addGuideStep(stage, tm, "৩", "প্রতিদিন একটু করে এগোন",
                    "ধারা, সাপ্তাহিক রিপোর্ট ও বন্ধুদের সঙ্গে পড়া");
            } else {
                addCentered(stage, "একটি কথা আপনার জন্য", 22, tm.txt, Fonts.bold(ctx));
                stage.addView(UiHelper.spacer(ctx, 12));
                LinearLayout authorCard = UiHelper.vBox(ctx);
                authorCard.setGravity(Gravity.CENTER_HORIZONTAL);
                authorCard.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
                authorCard.setClipToOutline(true);
                authorCard.setElevation(0);
                int acp = UiHelper.dp(ctx, 18);
                authorCard.setPadding(acp, acp, acp, acp);
                String quote = (cfg.authorQuote != null && !cfg.authorQuote.trim().isEmpty()) ? cfg.authorQuote.trim()
                    : "\"প্রতিটি শিক্ষার্থীর পড়াশোনা হোক পরিষ্কার, ছোট ছোট লক্ষ্যে ভরা আর আনন্দের। প্রতিদিন একটু করে এগোলেই সাফল্য একদিন ধরা দেবে।\"";
                addCentered(authorCard, quote, 13.5f, tm.txt2, Fonts.reg(ctx));
                authorCard.addView(UiHelper.spacer(ctx, 12));
                addCentered(authorCard, (cfg.authorName != null && !cfg.authorName.isEmpty()) ? cfg.authorName : "শাহিন শাজী (Sahin Shazi)", 16, tm.txt, Fonts.bold(ctx));
                authorCard.addView(UiHelper.spacer(ctx, 3));
                addCentered(authorCard, "Creator & Developer • Study Master", 11.5f, tm.txt2, Fonts.reg(ctx));
                stage.addView(authorCard, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                stage.addView(UiHelper.spacer(ctx, 12));
                TextView ver = UiHelper.text(ctx, "ভার্সন " + bnDigits(appVersionName()) + " • আপনার সঙ্গেই আছি", 12.5f, tm.tileAmberIcon, Fonts.bold(ctx));
                ver.setGravity(Gravity.CENTER);
                stage.addView(ver, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            }

            stage.setAlpha(0.4f);
            stage.animate().alpha(1f).setDuration(260).start();
        };

        prevBtn.setOnClickListener(v -> {
            if (idx[0] > 0) { idx[0]--; UiHelper.buzz(ctx, 6); paint[0].run(); }
        });
        nextBtn.setOnClickListener(v -> {
            UiHelper.buzz(ctx, 8);
            if (idx[0] < 3) { idx[0]++; paint[0].run(); }
            else { d.dismiss(); if (listener != null) listener.onFinished(); }
        });

        paint[0].run();
        d.setContentView(root);
        d.show();
    }


    private void loadAuthorPhoto(ImageView av, RemoteConfigManager.Config cfg) {
        Bitmap ph = UiHelper.loadAssetBitmap(ctx, "images/logo_light.png");
        if (ph != null) av.setImageBitmap(UiHelper.toCircularBitmap(ph, UiHelper.dp(ctx, 154)));
        String photo = cfg != null ? cfg.authorPhoto : null;
        if (photo == null || photo.trim().isEmpty()) return;
        photo = photo.trim();
        if (photo.startsWith("data:") || photo.indexOf("base64,") > 0) {
            Bitmap b = UiHelper.decodeBase64Bitmap(photo);
            if (b != null) av.setImageBitmap(UiHelper.toCircularBitmap(b, UiHelper.dp(ctx, 154)));
        } else if (photo.startsWith("http")) {
            final String url = photo;
            new Thread(() -> {
                Bitmap b = UiHelper.downloadBitmap(url);
                if (b != null) new Handler(Looper.getMainLooper()).post(() -> {
                    try { av.setImageBitmap(UiHelper.toCircularBitmap(b, UiHelper.dp(ctx, 154))); } catch (Exception ignored) {}
                });
            }).start();
        }
    }

    private String appVersionName() {
        try { return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName; }
        catch (Exception e) { return ""; }
    }

    private static String bnDigits(String s) {
        if (s == null) return "";
        String[] d = {"০", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯"};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') b.append(d[ch - '0']); else b.append(ch);
        }
        return b.toString();
    }

    private void addCentered(LinearLayout box, String text, float sp, int col, android.graphics.Typeface tf) {
        TextView tv = UiHelper.text(ctx, text, sp, col, tf);
        tv.setGravity(Gravity.CENTER);
        tv.setLineSpacing(UiHelper.dp(ctx, 3), 1f);
        box.addView(tv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void addPillRow(LinearLayout box, ThemeManager tm, String[][] items) {
        LinearLayout row = UiHelper.hBox(ctx);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < items.length; i++) {
            LinearLayout p = UiHelper.hBox(ctx);
            p.setBackground(tm.round(tm.tileIndigoBg, UiHelper.dp(ctx, 99)));
            p.setPadding(UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 7));
            p.addView(UiHelper.text(ctx, items[i][1], 11, tm.tileIndigoIcon, Fonts.bold(ctx)));
            row.addView(p);
            if (i < items.length - 1) row.addView(UiHelper.hSpacer(ctx, 6));
        }
        box.addView(row, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void addFeatureCard(LinearLayout box, ThemeManager tm, String kind, String icon, String title, String desc) {
        LinearLayout c = UiHelper.hBox(ctx);
        c.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
        c.setClipToOutline(true);
        c.setElevation(0);
        c.setPadding(UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 12));
        c.addView(UiKit.iconTile(ctx, tm, kind, icon, 16, 42));
        c.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout t = UiHelper.vBox(ctx);
        t.addView(UiHelper.text(ctx, title, 13.5f, tm.txt, Fonts.bold(ctx)));
        t.addView(UiHelper.spacer(ctx, 3));
        t.addView(UiHelper.text(ctx, desc, 11.5f, tm.txt2, Fonts.reg(ctx)));
        c.addView(t, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        box.addView(c, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void addGuideStep(LinearLayout box, ThemeManager tm, String num, String title, String desc) {
        LinearLayout c = UiHelper.hBox(ctx);
        c.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
        c.setClipToOutline(true);
        c.setElevation(0);
        c.setPadding(UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 12));
        TextView n = UiHelper.text(ctx, num, 14, tm.onAmber, Fonts.bold(ctx));
        n.setGravity(Gravity.CENTER);
        n.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 12)));
        c.addView(n, UiHelper.lp(UiHelper.dp(ctx, 36), UiHelper.dp(ctx, 36)));
        c.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout t = UiHelper.vBox(ctx);
        t.addView(UiHelper.text(ctx, title, 13.5f, tm.txt, Fonts.bold(ctx)));
        t.addView(UiHelper.spacer(ctx, 3));
        t.addView(UiHelper.text(ctx, desc, 11.5f, tm.txt2, Fonts.reg(ctx)));
        c.addView(t, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        box.addView(c, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }
}
