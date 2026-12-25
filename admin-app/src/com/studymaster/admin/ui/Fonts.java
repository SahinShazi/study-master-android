package com.studymaster.admin.ui;

import android.content.Context;
import android.graphics.Typeface;

public final class Fonts {
    private static Typeface bnReg, bnMed, bnSemi, bnBold;
    private static Typeface nfReg, nfMed, nfSemi, nfBold, nfExtra;

    public static synchronized void init(Context ctx) {
        if (bnReg != null) return;
        bnReg   = Typeface.createFromAsset(ctx.getAssets(), "fonts/HindSiliguri-Regular.ttf");
        bnMed   = Typeface.createFromAsset(ctx.getAssets(), "fonts/HindSiliguri-Medium.ttf");
        bnSemi  = Typeface.createFromAsset(ctx.getAssets(), "fonts/HindSiliguri-SemiBold.ttf");
        bnBold  = Typeface.createFromAsset(ctx.getAssets(), "fonts/HindSiliguri-Bold.ttf");

        nfReg   = Typeface.createFromAsset(ctx.getAssets(), "fonts/Outfit-Regular.ttf");
        nfMed   = Typeface.createFromAsset(ctx.getAssets(), "fonts/Outfit-Medium.ttf");
        nfSemi  = Typeface.createFromAsset(ctx.getAssets(), "fonts/Outfit-SemiBold.ttf");
        nfBold  = Typeface.createFromAsset(ctx.getAssets(), "fonts/Outfit-Bold.ttf");
        nfExtra = Typeface.createFromAsset(ctx.getAssets(), "fonts/Outfit-ExtraBold.ttf");
    }

    public static Typeface reg(Context c)   { init(c); return bnReg; }
    public static Typeface med(Context c)   { init(c); return bnMed; }
    public static Typeface semi(Context c)  { init(c); return bnSemi; }
    public static Typeface bold(Context c)  { init(c); return bnBold; }

    public static Typeface numReg(Context c)   { init(c); return nfReg; }
    public static Typeface numMed(Context c)   { init(c); return nfMed; }
    public static Typeface numSemi(Context c)  { init(c); return nfSemi; }
    public static Typeface numBold(Context c)  { init(c); return nfBold; }
    public static Typeface numExtra(Context c) { init(c); return nfExtra; }
}
