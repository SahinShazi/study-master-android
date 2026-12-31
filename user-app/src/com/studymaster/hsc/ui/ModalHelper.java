package com.studymaster.hsc.ui;

import android.app.DatePickerDialog;
import android.app.Activity;
import android.app.Dialog;
import java.io.ByteArrayOutputStream;
import android.graphics.pdf.PdfDocument;
import android.graphics.Shader;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Path;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.Canvas;
import android.content.Intent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.FirebaseClient;
import com.studymaster.hsc.data.SyllabusData;
import com.studymaster.hsc.data.UserProfile;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ModalHelper {
    public interface PhotoCallback {
        void onPickPhoto(int purpose); // 1 = direct profile photo, 2 = registration photo
    }
    public interface AuthCallback {
        void onAuthSuccess(FirebaseClient.AuthResult ar, UserProfile regProfile);
    }
    public interface ResetCallback {
        void onConfirmWipe();
    }

    private final Context ctx;
    private final AppHost host;
    private final PhotoCallback photoCb;
    private final AuthCallback authCb;
    private final ResetCallback resetCb;

    private String pendingRegPhotoBase64 = "";
    private byte[] pendingIdPdf = null;
    public byte[] takePendingIdPdf() { byte[] b = pendingIdPdf; pendingIdPdf = null; return b; }
    private ImageView activeRegPhotoPreview;
    private TextView activeRegPhotoStatus;

    public ModalHelper(Context ctx, AppHost host, PhotoCallback photoCb, AuthCallback authCb, ResetCallback resetCb) {
        this.ctx = ctx;
        this.host = host;
        this.photoCb = photoCb;
        this.authCb = authCb;
        this.resetCb = resetCb;
    }

    public void setRegPhotoResult(String base64) {
        this.pendingRegPhotoBase64 = base64;
        if (activeRegPhotoPreview != null && base64 != null) {
            Bitmap b = UiHelper.decodeBase64Bitmap(base64);
            if (b != null) activeRegPhotoPreview.setImageBitmap(UiHelper.toCircularBitmap(b, UiHelper.dp(ctx, 84)));
        }
        if (activeRegPhotoStatus != null) {
            activeRegPhotoStatus.setText("✅ ছবি নির্বাচিত হয়েছে");
            activeRegPhotoStatus.setTextColor(host.theme().brand);
        }
    }

    private Dialog makeDialog() {
        Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }

    private LinearLayout cardWrap(Dialog d) {
        ThemeManager tm = host.theme();
        LinearLayout outer = UiHelper.vBox(ctx);
        int m = UiHelper.dp(ctx, 16);
        outer.setPadding(m, m, m, m);

        LinearLayout card = UiHelper.vBox(ctx);
        card.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 20)));
        int cp = UiHelper.dp(ctx, 18);
        card.setPadding(cp, cp, cp, cp);
        outer.addView(card);
        d.setContentView(outer);
        if (d.getWindow() != null) {
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return card;
    }

    private LinearLayout modalHeader(Dialog d, String icon, String title) {
        ThemeManager tm = host.theme();
        LinearLayout h = UiHelper.hBox(ctx);
        h.addView(Icons.view(ctx, icon, 15, tm.brand));
        h.addView(UiHelper.hSpacer(ctx, 8));
        h.addView(UiHelper.text(ctx, title, 16, tm.txt, Fonts.bold(ctx)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView close = Icons.view(ctx, "xmark", 14, tm.txt2);
        close.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 8)));
        close.setOnClickListener(v -> d.dismiss());
        h.addView(close, UiHelper.lp(UiHelper.dp(ctx, 30), UiHelper.dp(ctx, 30)));
        return h;
    }

    private EditText input(String hint, String value, int inputType) {
        ThemeManager tm = host.theme();
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(tm.txt3);
        if (value != null) et.setText(value);
        et.setTextColor(tm.txt);
        et.setTextSize(13f);
        et.setTypeface(Fonts.reg(ctx));
        et.setSingleLine(true);
        et.setInputType(inputType);
        et.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        et.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
        return et;
    }

    private TextView primaryBtn(String label, int bg, int fg) {
        TextView b = UiHelper.text(ctx, label, 13, fg, Fonts.bold(ctx));
        b.setGravity(Gravity.CENTER);
        b.setBackground(host.theme().round(bg, UiHelper.dp(ctx, 11)));
        b.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11));
        return b;
    }

    public void loadAvatarInto(ImageView iv, String photoUrl, int sizeDp) {
        int px = UiHelper.dp(ctx, sizeDp);
        Bitmap fallback = UiHelper.loadAssetBitmap(ctx, "images/default-avatar.png");
        if (fallback != null) iv.setImageBitmap(UiHelper.toCircularBitmap(fallback, px));
        if (photoUrl == null || photoUrl.isEmpty()) return;
        if (photoUrl.startsWith("data:")) {
            Bitmap b = UiHelper.decodeBase64Bitmap(photoUrl);
            if (b != null) iv.setImageBitmap(UiHelper.toCircularBitmap(b, px));
        } else if (photoUrl.startsWith("http")) {
            new Thread(() -> {
                Bitmap b = UiHelper.downloadBitmap(photoUrl);
                if (b != null) iv.post(() -> iv.setImageBitmap(UiHelper.toCircularBitmap(b, px)));
            }).start();
        }
    }

    private void loadRectPhotoInto(ImageView iv, String photoUrl) {
        Bitmap fallback = UiHelper.loadAssetBitmap(ctx, "images/default-avatar.png");
        if (fallback != null) iv.setImageBitmap(fallback);
        if (photoUrl == null || photoUrl.isEmpty()) return;
        if (photoUrl.startsWith("data:")) {
            Bitmap b = UiHelper.decodeBase64Bitmap(photoUrl);
            if (b != null) iv.setImageBitmap(b);
        } else if (photoUrl.startsWith("http")) {
            new Thread(() -> {
                Bitmap b = UiHelper.downloadBitmap(photoUrl);
                if (b != null) iv.post(() -> iv.setImageBitmap(b));
            }).start();
        }
    }

    // ---------- 1. PROFILE MODAL (Exact index1.html Student Digital ID Card) ----------
    public void showProfile() {
        final ThemeManager tm = host.theme();
        final UserProfile p = host.profile();
        final AppState s = host.state();
        final boolean loggedIn = host.firebase().isLoggedIn();

        final Dialog d = makeDialog();
        if (d.getWindow() != null) d.getWindow().setGravity(Gravity.BOTTOM);

        LinearLayout outer = UiHelper.vBox(ctx);
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(tm.surface);
        float topR = UiHelper.dp(ctx, 28);
        sheetBg.setCornerRadii(new float[]{topR, topR, topR, topR, 0, 0, 0, 0});
        outer.setBackground(sheetBg);
        outer.setPadding(UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 20));

        // sheet header: title + round close
        LinearLayout head = UiHelper.hBox(ctx);
        head.addView(UiHelper.text(ctx, "স্টুডেন্ট আইডি", 20, tm.txt, Fonts.bold(ctx)),
                UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView closeBtn = Icons.view(ctx, "xmark", 13, tm.txt2);
        closeBtn.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 19)));
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setOnClickListener(v -> d.dismiss());
        head.addView(closeBtn, UiHelper.lp(UiHelper.dp(ctx, 38), UiHelper.dp(ctx, 38)));
        outer.addView(head);
        outer.addView(UiHelper.spacer(ctx, 14));

        // ---- ID card ----
        FrameLayout cardFrame = new FrameLayout(ctx);
        cardFrame.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
        cardFrame.setClipToOutline(true);
        LinearLayout cardInner = UiHelper.vBox(ctx);
        cardFrame.addView(cardInner, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout banner = UiHelper.hBox(ctx);
        GradientDrawable bgGrad = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{tm.heroStart, tm.heroEnd});
        banner.setBackground(bgGrad);
        banner.setPadding(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 13), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 13));
        banner.addView(UiHelper.text(ctx, "Study Master", 16.5f, Color.WHITE, Fonts.numExtra(ctx)),
                UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView bannerSub = UiHelper.text(ctx, "স্টুডেন্ট কার্ড", 12, Color.argb(220, 255, 255, 255), Fonts.bold(ctx));
        banner.addView(bannerSub);
        cardInner.addView(banner);

        LinearLayout body = UiHelper.vBox(ctx);
        body.setPadding(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 18));
        cardInner.addView(body);

        LinearLayout topRow = UiHelper.hBox(ctx);
        FrameLayout photoBox = new FrameLayout(ctx);
        photoBox.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 14)));
        photoBox.setClipToOutline(true);
        final int prad = UiHelper.dp(ctx, 14);
        photoBox.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), prad);
            }
        });
        LinearLayout.LayoutParams photoLp = UiHelper.lp(UiHelper.dp(ctx, 94), UiHelper.dp(ctx, 116));
        photoLp.setMargins(0, 0, UiHelper.dp(ctx, 15), 0);
        photoBox.setLayoutParams(photoLp);
        ImageView photoIv = new ImageView(ctx);
        photoIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photoIv.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        photoBox.addView(photoIv);
        loadRectPhotoInto(photoIv, p.photoUrl);
        photoBox.setClickable(true);
        photoBox.setOnClickListener(v -> { d.dismiss(); photoCb.onPickPhoto(1); });
        topRow.addView(photoBox);

        LinearLayout infoCol = UiHelper.vBox(ctx);
        infoCol.setLayoutParams(UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        String displayName = (p.fullName == null || p.fullName.isEmpty()) ? "গেস্ট শিক্ষার্থী" : p.fullName;
        TextView nameTv = UiHelper.text(ctx, displayName.toUpperCase(Locale.US), 20, tm.txt, Fonts.bold(ctx));
        nameTv.setMaxLines(1);
        nameTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        infoCol.addView(nameTv);
        infoCol.addView(UiHelper.spacer(ctx, 3));
        TextView colTv = UiHelper.text(ctx, p.college == null || p.college.isEmpty() ? "শিক্ষা প্রতিষ্ঠানের নাম নেই" : p.college,
                12.5f, tm.txt2, Fonts.reg(ctx));
        colTv.setMaxLines(2);
        infoCol.addView(colTv);
        infoCol.addView(UiHelper.spacer(ctx, 7));

        com.studymaster.hsc.data.AcademicProfile ap = s.academic;
        String clsLbl = com.studymaster.hsc.data.CurriculumRepository.getClassBnName(ap != null ? ap.classLevel : "hsc");
        if (ap != null && com.studymaster.hsc.data.CurriculumRepository.classHasGroups(ap.classLevel)) {
            clsLbl += " • " + com.studymaster.hsc.data.CurriculumRepository.getGroupLabel(ap.group);
        }
        TextView classTv = UiHelper.text(ctx, clsLbl, 13.5f, tm.brand, Fonts.bold(ctx));
        classTv.setClickable(true);
        final String finalClsLbl = clsLbl;
        classTv.setOnClickListener(v -> { d.dismiss(); host.openOnboardingWizard(); });
        infoCol.addView(classTv);
        topRow.addView(infoCol);
        body.addView(topRow);

        View div = UiHelper.divider(ctx, tm.line);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 1));
        divLp.setMargins(0, UiHelper.dp(ctx, 16), 0, UiHelper.dp(ctx, 14));
        div.setLayoutParams(divLp);
        body.addView(div);

        String emailVal = loggedIn ? emptyDash(host.firebase().getCurrentEmail()) : emptyDash(p.email);
        body.addView(kvRow("রোল", emptyDash(p.roll), tm.txt, "রেজিস্ট্রেশন", emptyDash(p.reg), tm.txt));
        body.addView(UiHelper.spacer(ctx, 12));
        body.addView(kvRow("ব্যাচ", emptyDash(p.batch), tm.txt, "ইমেইল", emailVal, tm.txt));
        outer.addView(cardFrame);

        // live stats strip
        int done = 0, steps = 0;
        if (host.activeSyllabus() != null) {
            for (SyllabusData.Subject sub : host.activeSyllabus()) {
                for (SyllabusData.Chapter c : sub.chapters) {
                    AppState.ChapterProgress pr = s.progress.get(c.id);
                    if (pr != null) {
                        if (pr.isDone()) done++;
                        steps += pr.stepsDone();
                    }
                }
            }
        }
        int pct = host.totalSteps() > 0 ? Math.round(steps * 100f / host.totalSteps()) : 0;
        double hrs = s.totalStudySeconds() / 3600.0;

        LinearLayout stats = UiHelper.hBox(ctx);
        stats.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 16)));
        stats.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14));
        stats.addView(statChip("অধ্যায় শেষ", SyllabusData.bn(done), tm.brand), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(statChip("পড়ার ঘণ্টা", SyllabusData.bn(String.format(Locale.US, "%.1f", hrs)), tm.brand), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(statChip("অগ্রগতি", SyllabusData.bn(pct) + "%", tm.brand), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statsLp.setMargins(0, UiHelper.dp(ctx, 14), 0, 0);
        stats.setLayoutParams(statsLp);
        outer.addView(stats);

        // PDF download (indigo CTA, like the reference)
        LinearLayout pdfBtn = UiHelper.hBox(ctx);
        pdfBtn.setGravity(Gravity.CENTER);
        GradientDrawable pdfBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{tm.heroStart, tm.heroEnd});
        pdfBg.setCornerRadius(UiHelper.dp(ctx, 16));
        pdfBtn.setBackground(pdfBg);
        pdfBtn.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 16));
        pdfBtn.addView(UiHelper.text(ctx, "আইডি কার্ড ডাউনলোড করুন (PDF)", 15, Color.WHITE, Fonts.bold(ctx)));
        LinearLayout.LayoutParams pdfLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pdfLp.setMargins(0, UiHelper.dp(ctx, 14), 0, 0);
        pdfBtn.setLayoutParams(pdfLp);
        pdfBtn.setClickable(true);
        pdfBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); downloadIdCardPdf(d); });
        outer.addView(pdfBtn);

        // edit / logout row
        LinearLayout btns = UiHelper.hBox(ctx);
        LinearLayout.LayoutParams btnsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnsLp.setMargins(0, UiHelper.dp(ctx, 12), 0, 0);
        btns.setLayoutParams(btnsLp);
        TextView editBtn = UiHelper.text(ctx, "তথ্য এডিট", 14, tm.txt, Fonts.bold(ctx));
        editBtn.setGravity(Gravity.CENTER);
        editBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
        editBtn.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 14));
        editBtn.setClickable(true);
        editBtn.setOnClickListener(v -> { d.dismiss(); showEditProfile(); });
        LinearLayout.LayoutParams eLp = UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        eLp.setMargins(0, 0, UiHelper.dp(ctx, 6), 0);
        editBtn.setLayoutParams(eLp);
        btns.addView(editBtn);
        TextView authBtn = UiHelper.text(ctx, loggedIn ? "লগআউট" : "লগইন", 14, loggedIn ? tm.rose : tm.txt, Fonts.bold(ctx));
        authBtn.setGravity(Gravity.CENTER);
        authBtn.setBackground(tm.roundBorder(tm.surface, loggedIn ? tm.rose : tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
        authBtn.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 14));
        authBtn.setClickable(true);
        authBtn.setOnClickListener(v -> {
            d.dismiss();
            if (loggedIn) host.handleLogout();
            else showAuth();
        });
        LinearLayout.LayoutParams aLp = UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        aLp.setMargins(UiHelper.dp(ctx, 6), 0, 0, 0);
        authBtn.setLayoutParams(aLp);
        btns.addView(authBtn);
        outer.addView(btns);

        ScrollView sv = new ScrollView(ctx);
        sv.addView(outer);
        d.setContentView(sv);
        if (d.getWindow() != null) {
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            d.getWindow().setGravity(Gravity.BOTTOM);
        }
        d.show();
    }

    private Paint fitTextPaint(Paint src, String text, float maxW) {
        Paint p = new Paint(src);
        while (p.measureText(text) > maxW && p.getTextSize() > 10f) {
            p.setTextSize(p.getTextSize() * 0.92f);
        }
        return p;
    }

    private void downloadIdCardPdf(Dialog fromDialog) {
        final ThemeManager tm = host.theme();
        final UserProfile p = host.profile();
        final AppState s = host.state();
        final boolean loggedIn = host.firebase().isLoggedIn();
        final String emailVal = loggedIn ? emptyDash(host.firebase().getCurrentEmail()) : emptyDash(p.email);
        com.studymaster.hsc.data.AcademicProfile ap = s.academic;
        String clsLbl = com.studymaster.hsc.data.CurriculumRepository.getClassBnName(ap != null ? ap.classLevel : "hsc");
        if (ap != null && com.studymaster.hsc.data.CurriculumRepository.classHasGroups(ap.classLevel)) {
            clsLbl += " • " + com.studymaster.hsc.data.CurriculumRepository.getGroupLabel(ap.group);
        }
        final String fClsLbl = clsLbl;
        int done = 0, steps = 0;
        if (host.activeSyllabus() != null) {
            for (SyllabusData.Subject sub : host.activeSyllabus()) {
                for (SyllabusData.Chapter c : sub.chapters) {
                    AppState.ChapterProgress pr = s.progress.get(c.id);
                    if (pr != null) {
                        if (pr.isDone()) done++;
                        steps += pr.stepsDone();
                    }
                }
            }
        }
        final int pct = host.totalSteps() > 0 ? Math.round(steps * 100f / host.totalSteps()) : 0;
        final double hrs = s.totalStudySeconds() / 3600.0;
        final int fDone = done;
        host.toast("আইডি কার্ড PDF তৈরি হচ্ছে…", "ok");

        new Thread(() -> {
            byte[] bytes = null;
            try {
                Bitmap photo = null;
                String url = p.photoUrl;
                if (url != null && url.startsWith("data:")) photo = UiHelper.decodeBase64Bitmap(url);
                else if (url != null && url.startsWith("http")) photo = UiHelper.downloadBitmap(url);
                if (photo == null) photo = UiHelper.loadAssetBitmap(ctx, "images/default-avatar.png");

                PdfDocument doc = new PdfDocument();
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(842, 595, 1).create();
                PdfDocument.Page page = doc.startPage(info);
                Canvas canvas = page.getCanvas();

                Paint whiteFill = new Paint();
                whiteFill.setColor(Color.WHITE);
                canvas.drawRect(0, 0, 842, 595, whiteFill);

                float cardX = 56, cardY = 36, cardW = 730, cardH = 470;
                RectF cardRect = new RectF(cardX, cardY, cardX + cardW, cardY + cardH);
                Paint cardFill = new Paint();
                cardFill.setColor(Color.WHITE);
                canvas.drawRoundRect(cardRect, 20, 20, cardFill);
                Paint border = new Paint();
                border.setStyle(Paint.Style.STROKE);
                border.setColor(Color.parseColor("#D8DDEA"));
                border.setStrokeWidth(2.5f);
                canvas.drawRoundRect(cardRect, 20, 20, border);

                // header (clipped to card top)
                canvas.save();
                Path clip = new Path();
                clip.addRoundRect(cardRect, 20, 20, Path.Direction.CW);
                canvas.clipPath(clip);
                Paint grad = new Paint();
                grad.setShader(new LinearGradient(cardX, cardY, cardX + cardW, cardY,
                        Color.parseColor("#5E4FDD"), Color.parseColor("#3D39AC"), Shader.TileMode.CLAMP));
                canvas.drawRect(cardX, cardY, cardX + cardW, cardY + 58, grad);
                canvas.restore();

                Paint pTitle = new Paint();
                pTitle.setColor(Color.WHITE);
                pTitle.setTypeface(Fonts.numExtra(ctx));
                pTitle.setTextSize(29);
                canvas.drawText("Study Master", cardX + 24, cardY + 38, pTitle);
                Paint pSub = new Paint();
                pSub.setColor(Color.argb(220, 255, 255, 255));
                pSub.setTypeface(Fonts.bold(ctx));
                pSub.setTextSize(19);
                pSub.setTextAlign(Paint.Align.RIGHT);
                canvas.drawText("স্টুডেন্ট কার্ড", cardX + cardW - 24, cardY + 38, pSub);

                if (photo != null) {
                    RectF photoR = new RectF(cardX + 30, cardY + 88, cardX + 180, cardY + 278);
                    canvas.save();
                    Path pclip = new Path();
                    pclip.addRoundRect(photoR, 16, 16, Path.Direction.CW);
                    canvas.clipPath(pclip);
                    float scale = Math.max(photoR.width() / photo.getWidth(), photoR.height() / photo.getHeight());
                    float sw = photoR.width() / scale, sh = photoR.height() / scale;
                    float left = (photo.getWidth() - sw) / 2f, top = (photo.getHeight() - sh) / 2f;
                    canvas.drawBitmap(photo, new Rect((int) left, (int) top, (int) (left + sw), (int) (top + sh)), photoR, null);
                    canvas.restore();
                }

                float textX = cardX + 210;
                Paint pName = new Paint();
                pName.setColor(Color.parseColor("#14213D"));
                pName.setTypeface(Fonts.bold(ctx));
                pName.setTextSize(32);
                String nm = (p.fullName == null || p.fullName.isEmpty() ? "গেস্ট শিক্ষার্থী" : p.fullName).toUpperCase(Locale.US);
                canvas.drawText(nm, textX, cardY + 132, fitTextPaint(pName, nm, cardW - (textX - cardX) - 30));

                Paint pCollege = new Paint();
                pCollege.setColor(Color.parseColor("#5D6B8C"));
                pCollege.setTypeface(Fonts.reg(ctx));
                pCollege.setTextSize(20);
                String collegeTxt = p.college == null || p.college.isEmpty() ? "শিক্ষা প্রতিষ্ঠানের নাম নেই" : p.college;
                canvas.drawText(collegeTxt, textX, cardY + 166, fitTextPaint(pCollege, collegeTxt, cardW - (textX - cardX) - 30));

                Paint pClass = new Paint();
                pClass.setColor(Color.parseColor("#2B3FE0"));
                pClass.setTypeface(Fonts.bold(ctx));
                pClass.setTextSize(22);
                canvas.drawText(fClsLbl, textX, cardY + 200, fitTextPaint(pClass, fClsLbl, cardW - (textX - cardX) - 30));

                Paint pLine = new Paint();
                pLine.setColor(Color.parseColor("#E4E7F1"));
                pLine.setStrokeWidth(2f);
                canvas.drawLine(cardX + 30, cardY + 292, cardX + cardW - 30, cardY + 292, pLine);

                Paint pLabel = new Paint();
                pLabel.setColor(Color.parseColor("#8B94AB"));
                pLabel.setTypeface(Fonts.reg(ctx));
                pLabel.setTextSize(17);
                Paint pValue = new Paint();
                pValue.setColor(Color.parseColor("#14213D"));
                pValue.setTypeface(Fonts.numBold(ctx));
                pValue.setTextSize(25);
                String[][] fields = {
                        {"রোল", emptyDash(p.roll), "রেজিস্ট্রেশন", emptyDash(p.reg)},
                        {"ব্যাচ", emptyDash(p.batch), "ইমেইল", emailVal},
                };
                float[] colX = {cardX + 30, cardX + cardW / 2f + 6};
                for (int r = 0; r < fields.length; r++) {
                    float y = cardY + 330 + r * 86;
                    for (int cIdx = 0; cIdx < 2; cIdx++) {
                        String lab = fields[r][cIdx * 2];
                        String val = fields[r][cIdx * 2 + 1];
                        canvas.drawText(lab, colX[cIdx], y, pLabel);
                        canvas.drawText(val, colX[cIdx], y + 32, fitTextPaint(pValue, val, cardW / 2f - 50));
                    }
                }

                Paint pStats = new Paint();
                pStats.setColor(Color.parseColor("#4F46E5"));
                pStats.setTypeface(Fonts.bold(ctx));
                pStats.setTextSize(20);
                String statsLine = "অধ্যায় শেষ " + SyllabusData.bn(fDone)
                        + "  •  পড়ার ঘণ্টা " + SyllabusData.bn(String.format(Locale.US, "%.1f", hrs))
                        + "  •  অগ্রগতি " + SyllabusData.bn(pct) + "%";
                float sx = (842 - pStats.measureText(statsLine)) / 2f;
                canvas.drawText(statsLine, sx, cardY + cardH + 46, pStats);

                doc.finishPage(page);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                doc.writeTo(baos);
                doc.close();
                bytes = baos.toByteArray();
            } catch (Exception ignored) {}
            final byte[] pdfBytes = bytes;
            ((Activity) ctx).runOnUiThread(() -> {
                if (pdfBytes == null) {
                    host.toast("PDF তৈরি ব্যর্থ হয়েছে", "warn");
                    return;
                }
                pendingIdPdf = pdfBytes;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/pdf");
                i.putExtra(Intent.EXTRA_TITLE, "StudyMaster-Student-ID.pdf");
                try {
                    ((Activity) ctx).startActivityForResult(i, 4715);
                } catch (Exception e) {
                    host.toast("ফাইল সেভার পাওয়া যায়নি", "warn");
                }
            });
        }).start();
    }

    // ---------- 2. EDIT PROFILE MODAL ----------
    public void showEditProfile() {
        ThemeManager tm = host.theme();
        UserProfile p = host.profile();
        Dialog d = makeDialog();
        LinearLayout card = cardWrap(d);
        card.addView(modalHeader(d, "user-pen", "প্রোফাইল সম্পাদনা"));
        card.addView(UiHelper.spacer(ctx, 12));

        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout form = UiHelper.vBox(ctx);

        EditText fn = input("প্রথম নাম", p.firstName, InputType.TYPE_CLASS_TEXT);
        EditText ln = input("শেষ নাম", p.lastName, InputType.TYPE_CLASS_TEXT);
        EditText col = input("কলেজের নাম", "শিক্ষা প্রতিষ্ঠান দেওয়া হয়নি".equals(p.college) ? "" : p.college, InputType.TYPE_CLASS_TEXT);
        EditText roll = input("রোল নম্বর", "—".equals(p.roll) ? "" : p.roll, InputType.TYPE_CLASS_TEXT);
        EditText reg = input("রেজিস্ট্রেশন নম্বর (কলেজ হলে / যদি থাকে)", "—".equals(p.reg) ? "" : p.reg, InputType.TYPE_CLASS_TEXT);
        EditText batch = input("ব্যাচ / পরীক্ষাবর্ষ (যেমন: SSC 2026 / HSC 2026)", p.batch, InputType.TYPE_CLASS_TEXT);

        form.addView(fn); form.addView(UiHelper.spacer(ctx, 8));
        form.addView(ln); form.addView(UiHelper.spacer(ctx, 8));
        form.addView(col); form.addView(UiHelper.spacer(ctx, 8));
        form.addView(roll); form.addView(UiHelper.spacer(ctx, 8));
        form.addView(reg); form.addView(UiHelper.spacer(ctx, 8));
        form.addView(batch);
        sv.addView(form);
        card.addView(sv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(UiHelper.spacer(ctx, 14));

        TextView saveBtn = primaryBtn("পরিবর্তন সংরক্ষণ করুন", tm.brand, Color.WHITE);
        saveBtn.setOnClickListener(v -> {
            String f = fn.getText().toString().trim();
            String l = ln.getText().toString().trim();
            if (f.isEmpty()) { host.toast("প্রথম নাম দিন", "warn"); return; }
            p.firstName = f;
            p.lastName = l;
            p.fullName = (f + " " + l).trim();
            p.college = col.getText().toString().trim().isEmpty() ? "শিক্ষা প্রতিষ্ঠান দেওয়া হয়নি" : col.getText().toString().trim();
            p.roll = roll.getText().toString().trim().isEmpty() ? "—" : roll.getText().toString().trim();
            p.reg = reg.getText().toString().trim().isEmpty() ? "—" : reg.getText().toString().trim();
            p.batch = batch.getText().toString().trim().isEmpty() ? "HSC 2026" : batch.getText().toString().trim();
            String uid = host.firebase().isLoggedIn() ? host.firebase().getCurrentUid() : null;
            host.storage().saveProfile(uid, p);
            if (uid != null && host.firebase().isOnline()) {
                host.firebase().saveProfile(uid, p, true, null);
            }
            d.dismiss();
            host.refreshAll();
            host.toast("প্রোফাইল তথ্য আপডেট হয়েছে!", "ok");
        });
        card.addView(saveBtn);
        d.show();
    }

    // ---------- 3. AUTH MODAL (LOGIN + 4-STEP REGISTRATION) ----------
    public void showAuth() {
        ThemeManager tm = host.theme();
        Dialog d = makeDialog();
        LinearLayout card = cardWrap(d);
        card.addView(modalHeader(d, "user-shield", "Study Master অ্যাকাউন্ট"));
        card.addView(UiHelper.spacer(ctx, 4));
        TextView subTxt = UiHelper.text(ctx, "আপনার অ্যাকাউন্টে লগইন করুন", 12, tm.txt2, Fonts.reg(ctx));
        card.addView(subTxt);
        card.addView(UiHelper.spacer(ctx, 12));

        // Tabs
        LinearLayout tabs = UiHelper.hBox(ctx);
        TextView tabLogin = primaryBtn("লগইন", tm.brand, Color.WHITE);
        TextView tabReg = primaryBtn("রেজিস্ট্রেশন", tm.surface2, tm.txt2);
        tabs.addView(tabLogin, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        tabs.addView(UiHelper.hSpacer(ctx, 8));
        tabs.addView(tabReg, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(tabs);
        card.addView(UiHelper.spacer(ctx, 14));

        // Login View
        LinearLayout loginView = UiHelper.vBox(ctx);
        EditText loginEmail = input("ইমেইল অ্যাড্রেস", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText loginPass = input("পাসওয়ার্ড", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        TextView loginBtn = primaryBtn("লগইন করুন", tm.brand, Color.WHITE);
        loginBtn.setOnClickListener(v -> {
            String em = loginEmail.getText().toString().trim();
            String pw = loginPass.getText().toString().trim();
            if (em.isEmpty() || pw.isEmpty()) { host.toast("ইমেইল ও পাসওয়ার্ড দিন", "warn"); return; }
            loginBtn.setEnabled(false);
            loginBtn.setText("লগইন হচ্ছে...");
            host.firebase().signIn(em, pw, new FirebaseClient.Callback<FirebaseClient.AuthResult>() {
                @Override public void onSuccess(FirebaseClient.AuthResult res) {
                    host.toast("সফলভাবে লগইন হয়েছে!", "ok");
                    d.dismiss();
                    authCb.onAuthSuccess(res, null);
                }
                @Override public void onError(String message) {
                    loginBtn.setEnabled(true);
                    loginBtn.setText("লগইন করুন");
                    host.toast(message, "warn");
                }
            });
        });
        loginView.addView(loginEmail);
        loginView.addView(UiHelper.spacer(ctx, 9));
        loginView.addView(loginPass);
        loginView.addView(UiHelper.spacer(ctx, 13));
        loginView.addView(loginBtn);
        loginView.addView(UiHelper.spacer(ctx, 9));
        TextView guestBtn = primaryBtn("গেস্ট হিসেবে চালিয়ে যান (অফলাইন)", tm.surface2, tm.txt2);
        guestBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 11)));
        guestBtn.setOnClickListener(v -> {
            d.dismiss();
            host.toast("গেস্ট মোডে শুরু হয়েছে — পরে লগইন করতে পারবেন।", "info");
        });
        loginView.addView(guestBtn);
        card.addView(loginView);

        // 4-Step Register View
        pendingRegPhotoBase64 = "";
        LinearLayout regView = UiHelper.vBox(ctx);
        regView.setVisibility(View.GONE);
        int[] curStep = { 1 };
        View[] dots = new View[4];
        LinearLayout dotsRow = UiHelper.hBox(ctx);
        dotsRow.setGravity(Gravity.CENTER);
        for (int i = 0; i < 4; i++) {
            dots[i] = new View(ctx);
            dots[i].setBackground(tm.round(i == 0 ? tm.brand : tm.line, UiHelper.dp(ctx, 99)));
            dotsRow.addView(dots[i], UiHelper.lp(UiHelper.dp(ctx, 26), UiHelper.dp(ctx, 5)));
            if (i < 3) dotsRow.addView(UiHelper.hSpacer(ctx, 6));
        }
        regView.addView(dotsRow);
        regView.addView(UiHelper.spacer(ctx, 12));

        LinearLayout s1 = UiHelper.vBox(ctx);
        EditText rEmail = input("ইমেইল অ্যাড্রেস", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText rPass = input("পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText rPass2 = input("পাসওয়ার্ড নিশ্চিত করুন", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        s1.addView(rEmail); s1.addView(UiHelper.spacer(ctx, 8));
        s1.addView(rPass); s1.addView(UiHelper.spacer(ctx, 8));
        s1.addView(rPass2);

        LinearLayout s2 = UiHelper.vBox(ctx);
        EditText rFn = input("প্রথম নাম", "", InputType.TYPE_CLASS_TEXT);
        EditText rLn = input("শেষ নাম", "", InputType.TYPE_CLASS_TEXT);
        EditText rCol = input("কলেজের নাম", "", InputType.TYPE_CLASS_TEXT);
        s2.addView(rFn); s2.addView(UiHelper.spacer(ctx, 8));
        s2.addView(rLn); s2.addView(UiHelper.spacer(ctx, 8));
        s2.addView(rCol);

        LinearLayout s3 = UiHelper.vBox(ctx);
        EditText rRoll = input("রোল নম্বর (ঐচ্ছিক)", "", InputType.TYPE_CLASS_TEXT);
        EditText rReg = input("রেজিস্ট্রেশন নম্বর (কলেজ হলে / যদি থাকে)", "", InputType.TYPE_CLASS_TEXT);
        EditText rBatch = input("ব্যাচ / পরীক্ষাবর্ষ", "HSC 2026", InputType.TYPE_CLASS_TEXT);
        s3.addView(rRoll); s3.addView(UiHelper.spacer(ctx, 8));
        s3.addView(rReg); s3.addView(UiHelper.spacer(ctx, 8));
        s3.addView(rBatch);

        LinearLayout s4 = UiHelper.vBox(ctx);
        s4.setGravity(Gravity.CENTER);
        activeRegPhotoPreview = new ImageView(ctx);
        loadAvatarInto(activeRegPhotoPreview, "", 84);
        s4.addView(activeRegPhotoPreview, UiHelper.lp(UiHelper.dp(ctx, 84), UiHelper.dp(ctx, 84)));
        s4.addView(UiHelper.spacer(ctx, 8));
        activeRegPhotoStatus = UiHelper.text(ctx, "প্রোফাইল ছবি নির্বাচন করুন (ঐচ্ছিক)", 11.5f, tm.txt2, Fonts.reg(ctx));
        activeRegPhotoStatus.setGravity(Gravity.CENTER);
        s4.addView(activeRegPhotoStatus, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        s4.addView(UiHelper.spacer(ctx, 8));
        TextView pickBtn = primaryBtn("ছবি বাছাই করুন", tm.surface2, tm.brand);
        pickBtn.setBackground(tm.roundBorder(tm.surface2, tm.brand, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        pickBtn.setOnClickListener(v -> photoCb.onPickPhoto(2));
        s4.addView(pickBtn);

        LinearLayout[] steps = { s1, s2, s3, s4 };
        for (int i = 0; i < 4; i++) {
            steps[i].setVisibility(i == 0 ? View.VISIBLE : View.GONE);
            regView.addView(steps[i]);
        }
        regView.addView(UiHelper.spacer(ctx, 13));

        LinearLayout regBtns = UiHelper.hBox(ctx);
        TextView prevBtn = primaryBtn("পূর্ববর্তী", tm.surface2, tm.txt2);
        prevBtn.setVisibility(View.GONE);
        TextView nextBtn = primaryBtn("পরবর্তী", tm.brand, Color.WHITE);
        regBtns.addView(prevBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        regBtns.addView(UiHelper.hSpacer(ctx, 8));
        regBtns.addView(nextBtn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        regView.addView(regBtns);
        card.addView(regView);

        Runnable syncStep = () -> {
            for (int i = 0; i < 4; i++) {
                steps[i].setVisibility(i + 1 == curStep[0] ? View.VISIBLE : View.GONE);
                dots[i].setBackground(tm.round(i + 1 <= curStep[0] ? tm.brand : tm.line, UiHelper.dp(ctx, 99)));
            }
            prevBtn.setVisibility(curStep[0] > 1 ? View.VISIBLE : View.GONE);
            nextBtn.setText(curStep[0] == 4 ? "একাউন্ট সম্পন্ন করুন" : "পরবর্তী");
        };

        prevBtn.setOnClickListener(v -> {
            if (curStep[0] > 1) { curStep[0]--; syncStep.run(); }
        });
        nextBtn.setOnClickListener(v -> {
            if (curStep[0] == 1) {
                String em = rEmail.getText().toString().trim();
                String pw = rPass.getText().toString();
                String c2 = rPass2.getText().toString();
                if (em.isEmpty()) { host.toast("ইমেইল অ্যাড্রেস লিখুন", "warn"); return; }
                if (pw.length() < 6) { host.toast("পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে", "warn"); return; }
                if (!pw.equals(c2)) { host.toast("পাসওয়ার্ড দুটি মেলেনি!", "warn"); return; }
                curStep[0] = 2; syncStep.run();
            } else if (curStep[0] == 2) {
                if (rFn.getText().toString().trim().isEmpty() || rLn.getText().toString().trim().isEmpty()) {
                    host.toast("আপনার প্রথম ও শেষ নাম লিখুন", "warn"); return;
                }
                curStep[0] = 3; syncStep.run();
            } else if (curStep[0] == 3) {
                curStep[0] = 4; syncStep.run();
            } else {
                String em = rEmail.getText().toString().trim();
                String pw = rPass.getText().toString();
                nextBtn.setEnabled(false);
                nextBtn.setText("তৈরি হচ্ছে...");
                host.firebase().signUp(em, pw, new FirebaseClient.Callback<FirebaseClient.AuthResult>() {
                    @Override public void onSuccess(FirebaseClient.AuthResult res) {
                        UserProfile prof = new UserProfile();
                        prof.firstName = rFn.getText().toString().trim();
                        prof.lastName = rLn.getText().toString().trim();
                        prof.fullName = (prof.firstName + " " + prof.lastName).trim();
                        String cl = rCol.getText().toString().trim();
                        prof.college = cl.isEmpty() ? "শিক্ষা প্রতিষ্ঠান দেওয়া হয়নি" : cl;
                        String rl = rRoll.getText().toString().trim();
                        prof.roll = rl.isEmpty() ? "—" : rl;
                        String rg = rReg.getText().toString().trim();
                        prof.reg = rg.isEmpty() ? "—" : rg;
                        String bt = rBatch.getText().toString().trim();
                        prof.batch = bt.isEmpty() ? "HSC 2026" : bt;
                        prof.photoUrl = pendingRegPhotoBase64 != null ? pendingRegPhotoBase64 : "";
                        prof.email = em;
                        d.dismiss();
                        host.toast("🎉 স্বাগতম " + prof.fullName + "!", "ok");
                        authCb.onAuthSuccess(res, prof);
                    }
                    @Override public void onError(String message) {
                        nextBtn.setEnabled(true);
                        nextBtn.setText("একাউন্ট সম্পন্ন করুন");
                        host.toast(message, "warn");
                    }
                });
            }
        });

        tabLogin.setOnClickListener(v -> {
            loginView.setVisibility(View.VISIBLE);
            regView.setVisibility(View.GONE);
            tabLogin.setBackground(tm.round(tm.brand, UiHelper.dp(ctx, 11)));
            tabLogin.setTextColor(Color.WHITE);
            tabReg.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 11)));
            tabReg.setTextColor(tm.txt2);
            subTxt.setText("আপনার অ্যাকাউন্টে লগইন করুন");
        });
        tabReg.setOnClickListener(v -> {
            loginView.setVisibility(View.GONE);
            regView.setVisibility(View.VISIBLE);
            tabReg.setBackground(tm.round(tm.brand, UiHelper.dp(ctx, 11)));
            tabReg.setTextColor(Color.WHITE);
            tabLogin.setBackground(tm.round(tm.surface2, UiHelper.dp(ctx, 11)));
            tabLogin.setTextColor(tm.txt2);
            subTxt.setText("নতুন স্টুডেন্ট প্রোফাইল তৈরি করুন");
            curStep[0] = 1; syncStep.run();
        });

        d.show();
    }

    // ---------- 4. CHAPTER PICKER MODAL ----------
    public void showChapterPicker() {
        ThemeManager tm = host.theme();
        Dialog d = makeDialog();
        LinearLayout card = cardWrap(d);
        card.addView(modalHeader(d, "bullseye", "ফোকাস অধ্যায় নির্বাচন করুন"));
        card.addView(UiHelper.spacer(ctx, 10));

        EditText search = input("অধ্যায় বা বিষয় খুঁজুন...", "", InputType.TYPE_CLASS_TEXT);
        card.addView(search);
        card.addView(UiHelper.spacer(ctx, 10));

        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout listBox = UiHelper.vBox(ctx);
        sv.addView(listBox);
        card.addView(sv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 360)));

        Set<String> expanded = new HashSet<>();
        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            listBox.removeAllViews();
            String q = search.getText().toString().trim().toLowerCase();

            LinearLayout noneRow = UiHelper.hBox(ctx);
            noneRow.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
            noneRow.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
            noneRow.addView(Icons.view(ctx, "ban", 12, tm.txt2));
            noneRow.addView(UiHelper.hSpacer(ctx, 8));
            noneRow.addView(UiHelper.text(ctx, "কোনো নির্দিষ্ট অধ্যায় নির্বাচন ছাড়া পড়ুন", 12, tm.txt2, Fonts.med(ctx)));
            noneRow.setOnClickListener(v -> {
                host.state().focusChapterId = "";
                host.save(true);
                host.updateChapterPickerTrigger();
                d.dismiss();
                host.toast("অধ্যায় নির্বাচন তুলে নেওয়া হয়েছে", "info");
            });
            listBox.addView(noneRow);
            listBox.addView(UiHelper.spacer(ctx, 8));

            for (SyllabusData.Subject s : host.activeSyllabus()) {
                List<SyllabusData.Chapter> matched = new ArrayList<>();
                for (SyllabusData.Chapter c : s.chapters) {
                    if (q.isEmpty() || c.name.toLowerCase().contains(q) || s.subject.toLowerCase().contains(q)) {
                        matched.add(c);
                    }
                }
                if (matched.isEmpty()) continue;
                boolean isOpen = !q.isEmpty() || expanded.contains(s.id);

                LinearLayout box = UiHelper.vBox(ctx);
                box.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));

                LinearLayout sh = UiHelper.hBox(ctx);
                sh.setPadding(UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 10));
                sh.addView(Icons.view(ctx, s.icon, 12, tm.brand));
                sh.addView(UiHelper.hSpacer(ctx, 8));
                sh.addView(UiHelper.text(ctx, s.subject, 12.5f, tm.txt, Fonts.bold(ctx)),
                    UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                sh.addView(UiHelper.text(ctx, SyllabusData.bn(matched.size()) + "টি", 10.5f, tm.txt3, Fonts.med(ctx)));
                sh.addView(UiHelper.hSpacer(ctx, 6));
                sh.addView(Icons.view(ctx, isOpen ? "chevron-down" : "chevron-right", 10, tm.txt3));
                sh.setOnClickListener(v -> {
                    if (expanded.contains(s.id)) expanded.remove(s.id); else expanded.add(s.id);
                    rebuild[0].run();
                });
                box.addView(sh);

                if (isOpen) {
                    box.addView(UiHelper.divider(ctx, tm.line));
                    LinearLayout chWrap = UiHelper.vBox(ctx);
                    chWrap.setPadding(UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 7), UiHelper.dp(ctx, 7));
                    for (int i = 0; i < matched.size(); i++) {
                        SyllabusData.Chapter c = matched.get(i);
                        boolean cur = c.id.equals(host.state().focusChapterId);
                        int stDone = host.state().prog(c.id).stepsDone();
                        LinearLayout row = UiHelper.hBox(ctx);
                        row.setBackground(tm.roundBorder(cur ? tm.brandSoft : tm.surface, cur ? tm.brand : tm.line,
                            UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 8)));
                        row.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 8));
                        row.addView(UiHelper.text(ctx, c.name, 12, cur ? tm.brand : tm.txt, Fonts.semi(ctx)),
                            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        row.addView(UiHelper.text(ctx, SyllabusData.bn(stDone) + "/৬", 10.5f, tm.txt2, Fonts.numBold(ctx)));
                        row.setOnClickListener(v -> {
                            host.state().focusChapterId = c.id;
                            host.save(true);
                            host.updateChapterPickerTrigger();
                            d.dismiss();
                            host.toast("🎯 নির্বাচিত: " + c.name, "ok");
                        });
                        chWrap.addView(row);
                        if (i < matched.size() - 1) chWrap.addView(UiHelper.spacer(ctx, 5));
                    }
                    box.addView(chWrap);
                }
                listBox.addView(box);
                listBox.addView(UiHelper.spacer(ctx, 7));
            }
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { rebuild[0].run(); }
        });
        rebuild[0].run();
        d.show();
    }

    // ---------- 5. MANUAL STUDY TIME MODAL ----------
    public void showManualTime() {
        ThemeManager tm = host.theme();
        Dialog d = makeDialog();
        LinearLayout card = cardWrap(d);
        card.addView(modalHeader(d, "stopwatch", "পড়ার সময় যোগ করুন"));
        card.addView(UiHelper.spacer(ctx, 10));

        String[] selectedDate = { SyllabusData.todayStr() };
        TextView dateBtn = UiHelper.text(ctx, "তারিখ: " + selectedDate[0], 13, tm.txt, Fonts.numSemi(ctx));
        dateBtn.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        dateBtn.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
        dateBtn.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(ctx, (dp, y, m, day) -> {
                selectedDate[0] = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, day);
                dateBtn.setText("তারিখ: " + selectedDate[0]);
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });
        card.addView(dateBtn);
        card.addView(UiHelper.spacer(ctx, 9));

        LinearLayout hm = UiHelper.hBox(ctx);
        EditText hInput = input("ঘণ্টা (যেমন: 1)", "", InputType.TYPE_CLASS_NUMBER);
        EditText mInput = input("মিনিট (যেমন: 30)", "", InputType.TYPE_CLASS_NUMBER);
        hm.addView(hInput, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        hm.addView(UiHelper.hSpacer(ctx, 8));
        hm.addView(mInput, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(hm);
        card.addView(UiHelper.spacer(ctx, 13));

        TextView saveBtn = primaryBtn("সময় যোগ করুন", tm.brand, Color.WHITE);
        saveBtn.setOnClickListener(v -> {
            int h = parseIntSafe(hInput.getText().toString());
            int m = parseIntSafe(mInput.getText().toString());
            long sec = h * 3600L + m * 60L;
            if (sec <= 0) { host.toast("অন্তত কিছু পড়ার মিনিট বা ঘণ্টা দিন", "warn"); return; }
            host.state().addStudySeconds(selectedDate[0], sec);
            host.state().markActivity();
            host.save(true);
            host.refreshAll();
            d.dismiss();
            host.toast("⏱️ সফলভাবে " + (h > 0 ? SyllabusData.bn(h) + " ঘণ্টা " : "") + (m > 0 ? SyllabusData.bn(m) + " মিনিট " : "") + "যোগ হয়েছে!", "ok");
        });
        card.addView(saveBtn);
        d.show();
    }

    // ---------- 6. CONFIRM RESET MODAL ----------
    public void showConfirmReset() {
        ThemeManager tm = host.theme();
        boolean loggedIn = host.firebase().isLoggedIn();
        Dialog d = makeDialog();
        LinearLayout card = cardWrap(d);
        card.addView(modalHeader(d, "triangle-exclamation", "সব প্রগ্রেস রিসেট"));
        card.addView(UiHelper.spacer(ctx, 8));
        card.addView(UiHelper.text(ctx,
            loggedIn ? "নিরাপত্তার জন্য আপনার অ্যাকাউন্টের পাসওয়ার্ড নিশ্চিত করুন। এটি মুছে ফেললে আর ফেরানো যাবে না।"
                     : "আপনি গেস্ট মোডে আছেন। নিশ্চিত করলে আপনার এই ডিভাইসের সব প্রগ্রেস ও পড়ার সময় মুছে যাবে।",
            12.5f, tm.txt2, Fonts.reg(ctx)));
        card.addView(UiHelper.spacer(ctx, 10));

        EditText pwInput = input("আপনার পাসওয়ার্ড লিখুন", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        if (loggedIn) {
            card.addView(pwInput);
            card.addView(UiHelper.spacer(ctx, 12));
        }

        LinearLayout btns = UiHelper.hBox(ctx);
        TextView cancel = primaryBtn("বাতিল", tm.surface2, tm.txt);
        cancel.setOnClickListener(v -> d.dismiss());
        btns.addView(cancel, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        btns.addView(UiHelper.hSpacer(ctx, 8));

        TextView confirm = primaryBtn("নিশ্চিত ও রিসেট", tm.rose, Color.WHITE);
        confirm.setOnClickListener(v -> {
            if (loggedIn) {
                String pw = pwInput.getText().toString().trim();
                if (pw.isEmpty()) { host.toast("পাসওয়ার্ড প্রদান করুন", "warn"); return; }
                confirm.setEnabled(false);
                confirm.setText("যাচাই হচ্ছে...");
                host.firebase().reauthenticate(host.firebase().getCurrentEmail(), pw, new FirebaseClient.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean ok) {
                        d.dismiss();
                        resetCb.onConfirmWipe();
                        host.toast("সব প্রগ্রেস সফলভাবে মুছে ফেলা হয়েছে!", "info");
                    }
                    @Override public void onError(String message) {
                        confirm.setEnabled(true);
                        confirm.setText("নিশ্চিত ও রিসেট");
                        host.toast(message, "warn");
                    }
                });
            } else {
                d.dismiss();
                resetCb.onConfirmWipe();
                host.toast("গেস্ট প্রগ্রেস মুছে ফেলা হয়েছে!", "info");
            }
        });
        btns.addView(confirm, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(btns);
        d.show();
    }

    // ---------- 7. MANUAL BACKUP JSON COPY MODAL ----------
    public void showBackupText() {
        ThemeManager tm = host.theme();
        String json = host.state().toPrettyJson();
        Dialog d = makeDialog();
        LinearLayout card = cardWrap(d);
        card.addView(modalHeader(d, "file-code", "ব্যাকআপ JSON কোড"));
        card.addView(UiHelper.spacer(ctx, 10));

        EditText ta = new EditText(ctx);
        ta.setText(json);
        ta.setTextColor(tm.txt);
        ta.setTextSize(10.5f);
        ta.setGravity(Gravity.TOP | Gravity.START);
        ta.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 10)));
        ta.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 10));
        ta.setKeyListener(null);
        ta.setTextIsSelectable(true);
        card.addView(ta, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 260)));
        card.addView(UiHelper.spacer(ctx, 12));

        TextView copyBtn = primaryBtn("ক্লিপবোর্ডে কপি করুন", tm.brand, Color.WHITE);
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("StudyMaster Backup", json));
            d.dismiss();
            host.toast("📋 ব্যাকআপ কোড কপি হয়েছে!", "ok");
        });
        card.addView(copyBtn);
        d.show();
    }

    private View vDivider(int color) {
        View v = new View(ctx);
        v.setBackgroundColor(color);
        return v;
    }

    private LinearLayout.LayoutParams vDividerLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 36));
        lp.gravity = Gravity.CENTER_VERTICAL;
        return lp;
    }

    private LinearLayout kvRow(String k1, String v1, int v1Col, String k2, String v2, int v2Col) {
        ThemeManager tm = host.theme();
        LinearLayout r = UiHelper.hBox(ctx);
        r.setGravity(Gravity.TOP);
        LinearLayout c1 = UiHelper.vBox(ctx);
        c1.addView(UiHelper.text(ctx, k1, 10.5f, tm.txt3, Fonts.reg(ctx)));
        c1.addView(UiHelper.spacer(ctx, 2));
        c1.addView(UiHelper.text(ctx, v1, 12.5f, v1Col, Fonts.bold(ctx)));
        LinearLayout c2 = UiHelper.vBox(ctx);
        c2.addView(UiHelper.text(ctx, k2, 10.5f, tm.txt3, Fonts.reg(ctx)));
        c2.addView(UiHelper.spacer(ctx, 2));
        c2.addView(UiHelper.text(ctx, v2, 11.8f, v2Col, Fonts.bold(ctx)));
        r.addView(c1, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        r.addView(UiHelper.hSpacer(ctx, 10));
        r.addView(c2, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return r;
    }

    private LinearLayout statChip(String lbl, String val, int col) {
        ThemeManager tm = host.theme();
        LinearLayout c = UiHelper.vBox(ctx);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 4), UiHelper.dp(ctx, 2));
        TextView valTv = UiHelper.text(ctx, val, 18.5f, col, Fonts.numExtra(ctx));
        valTv.setGravity(Gravity.CENTER);
        c.addView(valTv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        c.addView(UiHelper.spacer(ctx, 2));
        TextView lblTv = UiHelper.text(ctx, lbl, 11f, tm.txt2, Fonts.semi(ctx));
        lblTv.setGravity(Gravity.CENTER);
        c.addView(lblTv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return c;
    }

    private String emptyDash(String s) {
        return (s == null || s.isEmpty()) ? "—" : s;
    }

    private int parseIntSafe(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }
}
