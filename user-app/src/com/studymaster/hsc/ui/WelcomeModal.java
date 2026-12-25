package com.studymaster.hsc.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Full-screen polished 4-slide Welcome & App Guide showcasing:
 * Slide 1: Welcome to Study Master
 * Slide 2: What it does / Key features
 * Slide 3: How to use (step-by-step guide)
 * Slide 4: Creator & Author — শাহিন শাজী (Sahin Shazi)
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
        Dialog d = new Dialog(ctx, android.R.style.Theme_DeviceDefault_NoActionBar);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(false);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(tm.bg2));
            d.getWindow().setStatusBarColor(tm.bg2);
            d.getWindow().setNavigationBarColor(tm.bg2);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                View dec = d.getWindow().getDecorView();
                int fl = dec.getSystemUiVisibility();
                if (!tm.isDark) fl |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                else fl &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                dec.setSystemUiVisibility(fl);
            }
        }

        LinearLayout root = UiHelper.vBox(ctx);
        root.setBackgroundColor(tm.bg2);
        root.setPadding(UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 22));

        // Top Bar: Logo + Skip button
        LinearLayout top = UiHelper.hBox(ctx);
        FrameLayout logoBox = new FrameLayout(ctx);
        logoBox.setBackground(tm.roundBorder(tm.logoBg, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        ImageView logoImg = new ImageView(ctx);
        Bitmap lb = UiHelper.loadAssetBitmap(ctx, "images/logo_light.png");
        if (lb != null) {
            logoImg.setImageBitmap(lb);
            logoImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int lp = UiHelper.dp(ctx, 2);
            logoImg.setPadding(lp, lp, lp, lp);
        }
        logoBox.addView(logoImg);
        top.addView(logoBox, UiHelper.lp(UiHelper.dp(ctx, 34), UiHelper.dp(ctx, 34)));
        top.addView(UiHelper.hSpacer(ctx, 8));
        top.addView(UiHelper.text(ctx, "Study Master", 15, tm.txt, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView skipBtn = UiHelper.text(ctx, "স্কিপ", 12.5f, tm.txt2, Fonts.bold(ctx));
        skipBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 99)));
        skipBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 6));
        skipBtn.setOnClickListener(v -> { d.dismiss(); if (listener != null) listener.onFinished(); });
        top.addView(skipBtn);
        root.addView(top);

        // Scrollable Center Stage
        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(true);
        LinearLayout stage = UiHelper.vBox(ctx);
        stage.setGravity(Gravity.CENTER);
        stage.setPadding(0, UiHelper.dp(ctx, 12), 0, UiHelper.dp(ctx, 12));
        sv.addView(stage);
        root.addView(sv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        // Indicator Dots
        View[] dots = new View[4];
        LinearLayout dotsRow = UiHelper.hBox(ctx);
        dotsRow.setGravity(Gravity.CENTER);
        for (int i = 0; i < 4; i++) {
            dots[i] = new View(ctx);
            dotsRow.addView(dots[i], UiHelper.lp(UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 6)));
            if (i < 3) dotsRow.addView(UiHelper.hSpacer(ctx, 6));
        }
        root.addView(dotsRow);
        root.addView(UiHelper.spacer(ctx, 16));

        // Footer Navigation
        LinearLayout nav = UiHelper.hBox(ctx);
        TextView prevBtn = UiHelper.text(ctx, "পূর্ববর্তী", 13.5f, tm.txt2, Fonts.bold(ctx));
        prevBtn.setGravity(Gravity.CENTER);
        prevBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 13)));
        prevBtn.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 13));

        TextView nextBtn = UiHelper.text(ctx, "পরবর্তী", 13.5f, Color.WHITE, Fonts.bold(ctx));
        nextBtn.setGravity(Gravity.CENTER);
        nextBtn.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 13)));
        nextBtn.setPadding(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 13));

        nav.addView(prevBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        nav.addView(UiHelper.hSpacer(ctx, 10));
        nav.addView(nextBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f));
        root.addView(nav);

        final int[] idx = { 0 };
        Runnable[] paint = new Runnable[1];
        paint[0] = () -> {
            stage.removeAllViews();
            sv.scrollTo(0, 0);
            for (int i = 0; i < 4; i++) {
                dots[i].setBackground(tm.round(i == idx[0] ? tm.brand : tm.line, UiHelper.dp(ctx, 99)));
                dots[i].getLayoutParams().width = UiHelper.dp(ctx, i == idx[0] ? 28 : 8);
                dots[i].requestLayout();
            }
            prevBtn.setVisibility(idx[0] == 0 ? View.GONE : View.VISIBLE);
            nextBtn.setText(idx[0] == 3 ? "শুরু করুন" : "পরবর্তী");
            skipBtn.setVisibility(idx[0] == 3 ? View.GONE : View.VISIBLE);

            // Illustration Art (Slide 4 displays the real cropped author portrait!)
            if (idx[0] == 3) {
                int avSize = UiHelper.dp(ctx, 136);
                FrameLayout avFrame = new FrameLayout(ctx);
                avFrame.setBackground(tm.circle(tm.surface, tm.brand, UiHelper.dp(ctx, 3)));
                avFrame.setElevation(UiHelper.dp(ctx, 8));
                ImageView av = new ImageView(ctx);
                Bitmap ab = UiHelper.loadAssetBitmap(ctx, "images/author.jpg");
                if (ab != null) av.setImageBitmap(UiHelper.toCircularBitmap(ab, avSize));
                avFrame.addView(av, new FrameLayout.LayoutParams(
                    UiHelper.dp(ctx, 126), UiHelper.dp(ctx, 126), Gravity.CENTER));
                stage.addView(avFrame, UiHelper.lp(avSize, avSize));
                stage.addView(UiHelper.spacer(ctx, 16));
            } else {
                WelcomeArtView art = new WelcomeArtView(ctx, idx[0], tm);
                stage.addView(art, UiHelper.lp(UiHelper.dp(ctx, 210), UiHelper.dp(ctx, 175)));
                stage.addView(UiHelper.spacer(ctx, 14));
            }

            if (idx[0] == 0) {
                addCentered(stage, "Study Master-এ স্বাগতম!", 22, tm.txt, Fonts.bold(ctx));
                stage.addView(UiHelper.spacer(ctx, 8));
                addCentered(stage,
                    "ষষ্ঠ শ্রেণি থেকে একাদশ-দ্বাদশ (HSC) পর্যন্ত বাংলাদেশের সকল শিক্ষার্থীর জন্য একটি আধুনিক, অফলাইন ও অনলাইন সিলেবাস ট্র্যাকার অ্যাপ।",
                    13.5f, tm.txt2, Fonts.reg(ctx));
                stage.addView(UiHelper.spacer(ctx, 16));
                addPillRow(stage, tm, new String[][] {
                    { "graduation-cap", "ক্লাস ৬ – HSC" },
                    { "layer-group", "১০১+ বিষয়" },
                    { "book-open", "৯৭৬+ অধ্যায়" }
                });
            } else if (idx[0] == 1) {
                addCentered(stage, "অ্যাপটি কী কাজে লাগবে?", 21, tm.txt, Fonts.bold(ctx));
                stage.addView(UiHelper.spacer(ctx, 12));
                addFeatureCard(stage, tm, "check-double", tm.brand, "স্মার্ট ৬-স্টেপ ট্র্যাকিং", "থিওরি, সূত্র ও নোট, CQ, MCQ, ১ম ও ফাইনাল রিভিশন — প্রতি অধ্যায়ের পুরো হিসাব।");
                stage.addView(UiHelper.spacer(ctx, 9));
                addFeatureCard(stage, tm, "stopwatch", tm.amber, "পোমোডোরো ফোকাস টাইমার", "স্টাডি ২৫ / ডিপ ৫০ মোডে পড়ে প্রতিদিনের আসল পড়ার সময় ও স্ট্রিক রেকর্ড করুন।");
                stage.addView(UiHelper.spacer(ctx, 9));
                addFeatureCard(stage, tm, "cloud-arrow-up", tm.blue, "নিরাপদ অফলাইন + ক্লাউড সিঙ্ক", "ইন্টারনেট না থাকলেও কাজ করবে; নেট এলেই Firebase-এ নিরাপদে মার্জ হয়ে সেভ থাকবে।");
            } else if (idx[0] == 2) {
                addCentered(stage, "কীভাবে ব্যবহার করবেন?", 21, tm.txt, Fonts.bold(ctx));
                stage.addView(UiHelper.spacer(ctx, 12));
                addGuideStep(stage, tm, "১", "লগইন / অ্যাকাউন্ট তৈরি করুন", "আপনার প্রগ্রেস সবসময় নিরাপদ রাখতে ইমেইল দিয়ে লগইন করুন বা গেস্ট হিসেবে শুরু করুন।");
                stage.addView(UiHelper.spacer(ctx, 9));
                addGuideStep(stage, tm, "২", "শ্রেণি, বিভাগ ও সাবজেক্ট বাছাই করুন", "কোন শ্রেণিতে পড়েন এবং কোন সালে পরীক্ষা দেবেন জানালেই সিলেবাস ও টার্গেট অটোমেটিক তৈরি হবে।");
                stage.addView(UiHelper.spacer(ctx, 9));
                addGuideStep(stage, tm, "৩", "প্রতিদিন পড়ুন ও টিক দিন", "টাইমার চালিয়ে পড়ুন, অধ্যায় শেষ হলে ৬টি স্টেপ টিক দিন এবং ৭/২৮ দিনের অগ্রগতি দেখুন!");
            } else {
                addCentered(stage, "অ্যাপের নির্মাতা ও অথর", 20, tm.txt, Fonts.bold(ctx));
                stage.addView(UiHelper.spacer(ctx, 12));

                LinearLayout authorCard = UiHelper.vBox(ctx);
                authorCard.setGravity(Gravity.CENTER_HORIZONTAL);
                authorCard.setBackground(tm.roundBorder(tm.surface, tm.brand, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 16)));
                authorCard.setPadding(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 18));

                addCentered(authorCard, "শাহিন শাজী (Sahin Shazi)", 19, tm.txt, Fonts.bold(ctx));
                authorCard.addView(UiHelper.spacer(ctx, 3));
                addCentered(authorCard, "Creator & Developer • Study Master", 12, tm.brand, Fonts.semi(ctx));
                authorCard.addView(UiHelper.spacer(ctx, 10));
                addCentered(authorCard,
                    "\"বাংলাদেশের প্রতিটি শিক্ষার্থীর পড়াশোনাকে আরও গোছানো, সহজ ও আনন্দময় করার লক্ষ্য নিয়েই Study Master তৈরি করা হয়েছে। নিয়মিত পড়ুন, নিজের লক্ষ্য জয় করুন!\"",
                    12.5f, tm.txt2, Fonts.reg(ctx));
                authorCard.addView(UiHelper.spacer(ctx, 10));
                TextView ver = UiHelper.text(ctx, "ভার্সন ২.২.০ • ১০০% নেটিভ অ্যান্ড্রয়েড", 11, tm.amber, Fonts.semi(ctx));
                ver.setGravity(Gravity.CENTER);
                ver.setBackground(tm.round(ThemeManager.withAlpha(tm.amber, 26), UiHelper.dp(ctx, 99)));
                ver.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 4));
                authorCard.addView(ver, UiHelper.lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                stage.addView(authorCard, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            }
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
            p.setBackground(tm.roundBorder(tm.brandSoft, ThemeManager.withAlpha(tm.brand, 120), UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 99)));
            p.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 6), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 6));
            p.addView(Icons.view(ctx, items[i][0], 10.5f, tm.brand));
            p.addView(UiHelper.hSpacer(ctx, 5));
            p.addView(UiHelper.text(ctx, items[i][1], 11, tm.brand, Fonts.bold(ctx)));
            row.addView(p);
            if (i < items.length - 1) row.addView(UiHelper.hSpacer(ctx, 6));
        }
        box.addView(row, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void addFeatureCard(LinearLayout box, ThemeManager tm, String icon, int col, String title, String desc) {
        LinearLayout c = UiHelper.hBox(ctx);
        c.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
        c.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11));
        TextView ic = Icons.view(ctx, icon, 15, col);
        ic.setBackground(tm.round(ThemeManager.withAlpha(col, 32), UiHelper.dp(ctx, 10)));
        c.addView(ic, UiHelper.lp(UiHelper.dp(ctx, 38), UiHelper.dp(ctx, 38)));
        c.addView(UiHelper.hSpacer(ctx, 11));
        LinearLayout t = UiHelper.vBox(ctx);
        t.addView(UiHelper.text(ctx, title, 13, tm.txt, Fonts.bold(ctx)));
        t.addView(UiHelper.text(ctx, desc, 11.2f, tm.txt2, Fonts.reg(ctx)));
        c.addView(t, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        box.addView(c, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void addGuideStep(LinearLayout box, ThemeManager tm, String num, String title, String desc) {
        LinearLayout c = UiHelper.hBox(ctx);
        c.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
        c.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 11));
        TextView n = UiHelper.text(ctx, num, 14, Color.WHITE, Fonts.bold(ctx));
        n.setGravity(Gravity.CENTER);
        n.setBackground(tm.gradientBtn(tm.brand, tm.brand2, UiHelper.dp(ctx, 10)));
        c.addView(n, UiHelper.lp(UiHelper.dp(ctx, 34), UiHelper.dp(ctx, 34)));
        c.addView(UiHelper.hSpacer(ctx, 11));
        LinearLayout t = UiHelper.vBox(ctx);
        t.addView(UiHelper.text(ctx, title, 13, tm.txt, Fonts.bold(ctx)));
        t.addView(UiHelper.text(ctx, desc, 11.2f, tm.txt2, Fonts.reg(ctx)));
        c.addView(t, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        box.addView(c, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }
}
