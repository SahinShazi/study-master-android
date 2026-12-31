package com.studymaster.hsc.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.ViewGroup;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.CurriculumRepository;
import com.studymaster.hsc.data.RemoteConfigManager;
import com.studymaster.hsc.data.SupportChat;
import com.studymaster.hsc.data.SyllabusData;
import com.studymaster.hsc.data.UserProfile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** "আমি" tab — profile, weekly report, and hosts Settings. */
public class ProfileTab {
    private static final int MODE_PROFILE = 0, MODE_REPORT = 1, MODE_SETTINGS = 3, MODE_SUPPORT = 4;
    public static final int REQ_SUPPORT_IMAGE = 4821;

    private final Context ctx;
    private final AppHost host;
    private final FrameLayout frame;
    private final ScrollView profileScroll;
    private final LinearLayout root;
    private final SettingsTab settingsTab;
    private int mode = MODE_PROFILE;
    private LinearLayout supportHost;
    private ScrollView chatScroll;
    private LinearLayout chatListBox;
    private EditText chatInput;
    private final Handler supportHandler = new Handler(Looper.getMainLooper());
    private Runnable supportPoll;
    private String pendingChatImage = null;
    private long lastChatUpdated = 0;
    private SupportChat.ThreadData chatData;

    public ProfileTab(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        this.frame = new FrameLayout(ctx);
        this.profileScroll = new ScrollView(ctx);
        profileScroll.setVerticalScrollBarEnabled(false);
        profileScroll.setClipChildren(true);
        profileScroll.setClipToPadding(true);
        profileScroll.setVerticalFadingEdgeEnabled(false);
        this.root = UiHelper.vBox(ctx);
        root.setClipChildren(false);
        root.setClipToPadding(false);
        int p = UiHelper.dp(ctx, 16);
        root.setPadding(p, UiHelper.dp(ctx, 14), p, UiHelper.dp(ctx, 96));
        profileScroll.addView(root);
        frame.addView(profileScroll, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        this.settingsTab = new SettingsTab(ctx, host);
        settingsTab.onBack = () -> { mode = MODE_PROFILE; render(); };
        frame.addView(settingsTab.view(), new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        settingsTab.view().setVisibility(View.GONE);
        this.supportHost = UiHelper.vBox(ctx);
        supportHost.setVisibility(View.GONE);
        frame.addView(supportHost, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    public View view() { return frame; }

    public void openReport() { mode = MODE_REPORT; render(); profileScroll.scrollTo(0, 0); }
    public void openSupport() { mode = MODE_SUPPORT; render(); }
    public void openSettings() { mode = MODE_SETTINGS; render(); }

    public void resetToProfile() { mode = MODE_PROFILE; render(); }

    public boolean handleBack() {
        if (mode != MODE_PROFILE) {
            mode = MODE_PROFILE;
            render();
            return true;
        }
        return false;
    }

    public void render() {
        ThemeManager tm = host.theme();
        if (mode == MODE_SETTINGS) {
            stopSupportPoll();
            supportHost.setVisibility(View.GONE);
            profileScroll.setVisibility(View.GONE);
            settingsTab.view().setVisibility(View.VISIBLE);
            settingsTab.render();
            return;
        }
        settingsTab.view().setVisibility(View.GONE);
        if (mode == MODE_SUPPORT) {
            profileScroll.setVisibility(View.GONE);
            supportHost.setVisibility(View.VISIBLE);
            renderSupport(tm);
            return;
        }
        stopSupportPoll();
        supportHost.setVisibility(View.GONE);
        profileScroll.setVisibility(View.VISIBLE);
        root.removeAllViews();
        profileScroll.setBackground(tm.bgDrawable());
        switch (mode) {
            case MODE_REPORT: renderReport(tm); break;
            case MODE_SUPPORT: renderSupport(tm); break;
            default: renderProfile(tm); break;
        }
        UiKit.applyEnterAnimations(root);
    }


    // ================= HELP & SUPPORT (admin-controlled via /app_config/support) =================
    private void renderSupport(ThemeManager tm) {
        stopSupportPoll();
        chatData = null;
        lastChatUpdated = 0;
        pendingChatImage = null;
        supportHost.removeAllViews();
        supportHost.setBackground(tm.bgDrawable());
        int hp = UiHelper.dp(ctx, 16);
        supportHost.setPadding(hp, UiHelper.dp(ctx, 14), hp, UiHelper.dp(ctx, 80));

        // Header: back + title
        LinearLayout head = UiHelper.hBox(ctx);
        FrameLayout backWrap = new FrameLayout(ctx);
        int bs = UiHelper.dp(ctx, 44);
        backWrap.setLayoutParams(UiHelper.lp(bs, bs));
        backWrap.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
        backWrap.setElevation(0);
        TextView backIc = Icons.view(ctx, "arrow-left", 17, tm.txt);
        backWrap.addView(backIc, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        backWrap.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); mode = MODE_PROFILE; render(); });
        head.addView(backWrap);
        head.addView(UiHelper.hSpacer(ctx, 12));
        head.addView(UiHelper.text(ctx, "সাহায্য ও সাপোর্ট", 22, tm.txt, Fonts.bold(ctx)));
        supportHost.addView(head);
        supportHost.addView(UiHelper.spacer(ctx, 16));

        // Contact cards (Telegram / WhatsApp / Website) from admin links
        RemoteConfigManager.Config cfg = host.remoteConfig() != null ? host.remoteConfig().get() : null;
        RemoteConfigManager.Support sup = cfg != null && cfg.support != null
            ? cfg.support : new RemoteConfigManager.Support();
        java.util.List<RemoteConfigManager.SupportLink> visible = new ArrayList<>();
        if (sup.links != null) {
            for (RemoteConfigManager.SupportLink l : sup.links) {
                if (l.enabled && l.url != null && !l.url.trim().isEmpty()) visible.add(l);
            }
        }
        if (!visible.isEmpty()) {
            LinearLayout row = UiHelper.hBox(ctx);
            int shown = 0;
            for (final RemoteConfigManager.SupportLink l : visible) {
                if (shown >= 3) break;
                String key = supportIconKey(l);
                int bg;
                String label;
                TextView ic;
                if ("telegram".equals(key)) { bg = 0xFF229ED9; ic = Icons.brand(ctx, "telegram", 20, Color.WHITE); label = "Telegram"; }
                else if ("whatsapp".equals(key)) { bg = 0xFF25D366; ic = Icons.brand(ctx, "whatsapp", 21, Color.WHITE); label = "WhatsApp"; }
                else if ("email".equals(key)) { bg = 0xFFF5B93F; ic = Icons.view(ctx, "envelope", 20, Color.WHITE); label = "Email"; }
                else if ("phone".equals(key)) { bg = 0xFF2BD47E; ic = Icons.view(ctx, "phone", 19, Color.WHITE); label = "Phone"; }
                else { bg = tm.heroStart; ic = Icons.view(ctx, "globe", 20, Color.WHITE); label = "Website"; }
                if (l.title != null && !l.title.trim().isEmpty()) label = l.title.trim();
                LinearLayout card = UiHelper.vBox(ctx);
                card.setGravity(Gravity.CENTER_HORIZONTAL);
                card.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 18)));
                card.setPadding(UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 13));
                FrameLayout tile = new FrameLayout(ctx);
                tile.setBackground(tm.circle(bg, 0, 0));
                ic.setGravity(Gravity.CENTER);
                tile.addView(ic, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
                card.addView(tile, UiHelper.lp(UiHelper.dp(ctx, 48), UiHelper.dp(ctx, 48)));
                card.addView(UiHelper.spacer(ctx, 8));
                TextView lab = UiHelper.text(ctx, label, 13f, tm.txt, Fonts.bold(ctx));
                lab.setGravity(Gravity.CENTER);
                card.addView(lab);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (shown > 0) clp.leftMargin = UiHelper.dp(ctx, 10);
                card.setLayoutParams(clp);
                card.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); openSupportUrl(l); });
                row.addView(card);
                shown++;
            }
            supportHost.addView(row);
            supportHost.addView(UiHelper.spacer(ctx, 16));
        }

        // Direct-message section
        supportHost.addView(UiHelper.text(ctx, "সরাসরি মেসেজ করুন", 17, tm.txt, Fonts.bold(ctx)));
        supportHost.addView(UiHelper.spacer(ctx, 3));
        supportHost.addView(UiHelper.text(ctx, "উত্তর এখানেই দেখতে পাবেন", 12.5f, tm.txt2, Fonts.reg(ctx)));
        supportHost.addView(UiHelper.spacer(ctx, 10));
        View div = new View(ctx);
        div.setBackgroundColor(tm.line);
        supportHost.addView(div, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 1)));

        // Chat thread (scrollable middle)
        chatScroll = new ScrollView(ctx);
        chatScroll.setVerticalScrollBarEnabled(false);
        chatScroll.setClipChildren(true);
        chatScroll.setClipToPadding(true);
        chatListBox = UiHelper.vBox(ctx);
        chatListBox.setPadding(0, UiHelper.dp(ctx, 14), 0, UiHelper.dp(ctx, 8));
        chatScroll.addView(chatListBox);
        supportHost.addView(chatScroll, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        // Composer (pinned at bottom)
        supportHost.addView(UiHelper.spacer(ctx, 10));
        LinearLayout composer = UiHelper.hBox(ctx);
        composer.setGravity(Gravity.BOTTOM);
        FrameLayout attachBtn = new FrameLayout(ctx);
        attachBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
        TextView attachIc = Icons.view(ctx, "image", 20, tm.txt);
        attachIc.setGravity(Gravity.CENTER);
        attachBtn.addView(attachIc, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        attachBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); pickSupportImage(); });
        composer.addView(attachBtn, UiHelper.lp(UiHelper.dp(ctx, 48), UiHelper.dp(ctx, 48)));
        composer.addView(UiHelper.hSpacer(ctx, 8));
        chatInput = new EditText(ctx);
        chatInput.setHint("আপনার মেসেজ লিখুন...");
        chatInput.setHintTextColor(tm.txt3);
        chatInput.setTextColor(tm.txt);
        chatInput.setTextSize(14f);
        chatInput.setTypeface(Fonts.reg(ctx));
        chatInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        chatInput.setSingleLine(false);
        chatInput.setMaxLines(4);
        chatInput.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 24)));
        int ip = UiHelper.dp(ctx, 16);
        chatInput.setPadding(ip, UiHelper.dp(ctx, 11), ip, UiHelper.dp(ctx, 11));
        composer.addView(chatInput, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        composer.addView(UiHelper.hSpacer(ctx, 8));
        FrameLayout sendBtn = new FrameLayout(ctx);
        sendBtn.setBackground(tm.amberBtnBg(UiHelper.dp(ctx, 14)));
        TextView sendIc = Icons.view(ctx, "paper-plane", 20, tm.onAmber);
        sendIc.setGravity(Gravity.CENTER);
        sendBtn.addView(sendIc, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        sendBtn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); sendChatMessage(tm); });
        composer.addView(sendBtn, UiHelper.lp(UiHelper.dp(ctx, 48), UiHelper.dp(ctx, 48)));
        supportHost.addView(composer);

        rebuildChatBubbles(tm, null);
        loadChat(tm, true);
        supportPoll = () -> {
            if (mode == MODE_SUPPORT) {
                loadChat(tm, false);
                supportHandler.postDelayed(supportPoll, 6000);
            }
        };
        supportHandler.postDelayed(supportPoll, 6000);
    }

    private void stopSupportPoll() {
        if (supportPoll != null) supportHandler.removeCallbacks(supportPoll);
        supportPoll = null;
    }

    private void loadChat(final ThemeManager tm, final boolean force) {
        SupportChat.load(host.storage(), new SupportChat.Callback<SupportChat.ThreadData>() {
            @Override public void onSuccess(SupportChat.ThreadData data) {
                if (mode != MODE_SUPPORT) return;
                chatData = data;
                if (!force && data.updatedAt == lastChatUpdated && lastChatUpdated != 0) return;
                lastChatUpdated = data.updatedAt;
                rebuildChatBubbles(tm, data);
            }
            @Override public void onError(String message) {
                if (mode == MODE_SUPPORT && chatData == null && chatListBox != null && chatListBox.getChildCount() <= 1) {
                    chatListBox.addView(UiHelper.text(ctx,
                        "মেসেজ লোড করা যায়নি। ইন্টারনেট সংযোগ থাকলে আবার খুলুন।", 12.5f, tm.txt2, Fonts.reg(ctx)));
                }
            }
        });
    }

    private void rebuildChatBubbles(ThemeManager tm, SupportChat.ThreadData data) {
        if (chatListBox == null) return;
        chatListBox.removeAllViews();
        RemoteConfigManager.Config cfg = host.remoteConfig() != null ? host.remoteConfig().get() : null;
        String intro = (cfg != null && cfg.support != null && cfg.support.noteText != null
                && !cfg.support.noteText.trim().isEmpty())
            ? cfg.support.noteText.trim()
            : "কোন পেজে সমস্যা হচ্ছে আর কী করছিলেন লিখুন। সম্ভব হলে স্ক্রিনশট দিন।";
        addChatBubble(tm, false, intro, null, 0, false, "সাপোর্ট টিম");
        if (data != null) {
            for (SupportChat.Msg m : data.messages) {
                boolean mine = !"admin".equals(m.from);
                boolean seen = mine && (m.seen || (data.userSeenUpTo > 0 && m.ts <= data.userSeenUpTo));
                addChatBubble(tm, mine, m.text, m.image, m.ts, seen, null);
            }
        }
        if (chatScroll != null) chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void addChatBubble(ThemeManager tm, boolean mine, String text, String image,
                                long ts, boolean seen, String senderLabel) {
        FrameLayout wrap = new FrameLayout(ctx);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.setMargins(0, 0, 0, UiHelper.dp(ctx, 10));
        wrap.setLayoutParams(wlp);
        LinearLayout bubble = UiHelper.vBox(ctx);
        bubble.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9));
        bubble.setBackground(mine
            ? tm.round(tm.heroStart, UiHelper.dp(ctx, 16))
            : tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 16)));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            mine ? Gravity.END : Gravity.START);
        if (mine) blp.leftMargin = UiHelper.dp(ctx, 52);
        else blp.rightMargin = UiHelper.dp(ctx, 52);
        bubble.setLayoutParams(blp);
        if (image != null && !image.isEmpty()) {
            Bitmap b = UiHelper.decodeBase64Bitmap(image);
            if (b != null) {
                ImageView iv = new ImageView(ctx);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setImageBitmap(b);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    UiHelper.dp(ctx, 210), UiHelper.dp(ctx, 150));
                ilp.setMargins(0, 0, 0, (text != null && !text.isEmpty()) ? UiHelper.dp(ctx, 6) : 0);
                iv.setLayoutParams(ilp);
                bubble.addView(iv);
            }
        }
        if (text != null && !text.isEmpty()) {
            bubble.addView(UiHelper.text(ctx, text, 14f, mine ? Color.WHITE : tm.txt, Fonts.reg(ctx)));
        }
        String timeText = "";
        if (senderLabel != null && !senderLabel.isEmpty()) timeText = senderLabel;
        else if (ts > 0) timeText = fmtChatTime(ts) + (mine && seen ? " · দেখা হয়েছে ✓✓" : "");
        if (!timeText.isEmpty()) {
            TextView tt = UiHelper.text(ctx, timeText, 10.5f,
                mine ? Color.argb(190, 255, 255, 255) : tm.txt3, Fonts.reg(ctx));
            tt.setGravity(Gravity.END);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.setMargins(0, UiHelper.dp(ctx, 4), 0, 0);
            tt.setLayoutParams(tlp);
            bubble.addView(tt);
        }
        wrap.addView(bubble);
        chatListBox.addView(wrap);
    }

    private static String fmtChatTime(long ts) {
        try { return new SimpleDateFormat("h:mm a", Locale.US).format(new Date(ts)); }
        catch (Exception e) { return ""; }
    }

    private void pickSupportImage() {
        try {
            Intent pick = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            pick.setType("image/*");
            if (ctx instanceof android.app.Activity) {
                ((android.app.Activity) ctx).startActivityForResult(pick, REQ_SUPPORT_IMAGE);
            }
        } catch (Exception e) {
            try {
                Intent get = new Intent(Intent.ACTION_GET_CONTENT);
                get.setType("image/*");
                if (ctx instanceof android.app.Activity) {
                    ((android.app.Activity) ctx).startActivityForResult(
                        Intent.createChooser(get, "ছবি নির্বাচন করুন"), REQ_SUPPORT_IMAGE);
                }
            } catch (Exception ignored) {}
        }
    }

    public void onSupportImageResult(Intent data) {
        if (data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        new Thread(() -> {
            final String b64 = UiHelper.compressUriToBase64(ctx, uri, 640, 60);
            supportHandler.post(() -> {
                if (b64 != null) {
                    pendingChatImage = b64;
                    if (chatInput != null) chatInput.setHint("ছবি যোগ হয়েছে — মেসেজ পাঠান");
                    host.toast("ছবি যোগ হয়েছে", "ok");
                } else {
                    host.toast("ছবি নেওয়া যায়নি", "warn");
                }
            });
        }).start();
    }

    private void sendChatMessage(final ThemeManager tm) {
        if (chatInput == null) return;
        final String text = chatInput.getText().toString().trim();
        final String img = pendingChatImage;
        if (text.isEmpty() && (img == null || img.isEmpty())) return;
        String name = "";
        try {
            if (host.profile() != null && host.profile().fullName != null) name = host.profile().fullName;
        } catch (Exception ignored) {}
        String email = "";
        try {
            email = host.firebase() != null ? host.firebase().getCurrentEmail() : "";
        } catch (Exception ignored) {}
        if (email == null) email = "";
        chatInput.setText("");
        pendingChatImage = null;
        chatInput.setHint("আপনার মেসেজ লিখুন...");
        SupportChat.send(host.storage(), text, img, name, email, new SupportChat.Callback<Boolean>() {
            @Override public void onSuccess(Boolean ok) {
                lastChatUpdated = -1;
                loadChat(tm, true);
            }
            @Override public void onError(String message) {
                host.toast("মেসেজ পাঠানো যায়নি। আবার চেষ্টা করুন।", "warn");
                if (chatInput != null && chatInput.getText().length() == 0) chatInput.setText(text);
            }
        });
    }

    private String supportKind(RemoteConfigManager.SupportLink l) {
        String key = supportIconKey(l);
        if ("whatsapp".equals(key) || "phone".equals(key)) return "green";
        if ("email".equals(key) || "website".equals(key)) return "amber";
        return "indigo";
    }

    private String supportIcon(RemoteConfigManager.SupportLink l) {
        String key = supportIconKey(l);
        if ("telegram".equals(key)) return "telegram";
        if ("whatsapp".equals(key)) return "whatsapp";
        if ("email".equals(key)) return "envelope";
        if ("phone".equals(key)) return "phone";
        if ("website".equals(key)) return "globe";
        return "link";
    }

    private String supportIconKey(RemoteConfigManager.SupportLink l) {
        String byIcon = keyFromToken(l.icon == null ? "" : l.icon.toLowerCase().trim());
        if (byIcon != null) return byIcon;
        String src = ((l.id == null ? "" : l.id) + " " + (l.title == null ? "" : l.title)).toLowerCase();
        if (src.contains("telegram") || src.contains("tg") || src.contains("paper-plane")) return "telegram";
        if (src.contains("whats")) return "whatsapp";
        if (src.contains("mail") || src.contains("email")) return "email";
        if (src.contains("phone") || src.contains("call")) return "phone";
        if (src.contains("web") || src.contains("site") || src.contains("blog")) return "website";
        return "link";
    }

    private String keyFromToken(String t) {
        if (t == null || t.isEmpty()) return null;
        if (t.contains("telegram") || t.contains("paper-plane")) return "telegram";
        if (t.contains("whats") || t.equals("comment")) return "whatsapp";
        if (t.contains("mail") || t.contains("envelope")) return "email";
        if (t.contains("phone")) return "phone";
        if (t.contains("web") || t.contains("site") || t.contains("globe")) return "website";
        if (t.contains("link")) return "link";
        return null;
    }

    private void openSupportUrl(RemoteConfigManager.SupportLink l) {
        String url = l.url == null ? "" : l.url.trim();
        if (url.isEmpty()) return;
        String key = supportIconKey(l);
        String resolved;
        if ("telegram".equals(key)) {
            resolved = url.startsWith("http") ? url : "https://t.me/" + url.replace("@", "").trim();
        } else if ("whatsapp".equals(key)) {
            resolved = url.startsWith("http") ? url : "https://wa.me/" + url.replaceAll("[^0-9]", "");
        } else if ("email".equals(key)) {
            resolved = url.startsWith("mailto:") ? url : "mailto:" + url;
        } else if ("phone".equals(key)) {
            resolved = url.startsWith("tel:") ? url : "tel:" + url.replaceAll("[^0-9+]", "");
        } else {
            resolved = (url.startsWith("http://") || url.startsWith("https://")) ? url : "https://" + url;
        }
        try {
            ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(resolved)));
        } catch (Exception e) {
            host.toast("লিংক খোলা যায়নি", "warn");
        }
    }

    // ================= PROFILE =================
    private static class Ach {
        String icon, kind, title, shortName, sub;
        float prog;
        boolean unlocked;
    }

    private void renderProfile(ThemeManager tm) {
        AppState s = host.state();
        UserProfile prof = host.profile();
        int totalChaps = host.totalChapters();
        int doneChaps = 0, stepsDoneAll = 0;
        for (SyllabusData.Subject sub : host.activeSyllabus()) {
            for (SyllabusData.Chapter c : sub.chapters) {
                AppState.ChapterProgress p = s.prog(c.id);
                stepsDoneAll += p.stepsDone();
                if (p.isDone()) doneChaps++;
            }
        }
        int pctSteps = host.totalSteps() > 0 ? Math.round(stepsDoneAll * 100f / host.totalSteps()) : 0;
        long totalSec = s.totalStudySeconds();

        // Purple identity card -> digital ID / edit profile
        LinearLayout hero = UiKit.heroBox(ctx, tm);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 24), UiHelper.dp(ctx, 20), UiHelper.dp(ctx, 22));
        FrameLayout avWrap = new FrameLayout(ctx);
        int avOuter = UiHelper.dp(ctx, 90);
        avWrap.setLayoutParams(UiHelper.lp(avOuter, avOuter));
        avWrap.setBackground(tm.circle(Color.WHITE, 0, 0));
        ImageView av = UiKit.avatar(ctx, prof != null ? prof.photoUrl : "", 82);
        av.setLayoutParams(new FrameLayout.LayoutParams(
            UiHelper.dp(ctx, 82), UiHelper.dp(ctx, 82), Gravity.CENTER));
        avWrap.addView(av);
        hero.addView(avWrap);
        hero.addView(UiHelper.spacer(ctx, 12));
        String fullName = prof != null && prof.fullName != null && !prof.fullName.isEmpty()
            ? prof.fullName : "শিক্ষার্থী";
        String displayName = UiHelper.containsBengali(fullName) ? fullName : fullName.toUpperCase(Locale.US);
        TextView nameTv = UiHelper.text(ctx, displayName, 20, Color.WHITE, Fonts.bold(ctx));
        nameTv.setGravity(Gravity.CENTER);
        hero.addView(nameTv);
        hero.addView(UiHelper.spacer(ctx, 4));
        String college = prof != null && prof.college != null && !prof.college.isEmpty()
            ? prof.college : "কলেজের নাম সেট করুন";
        TextView colTv = UiHelper.text(ctx, college, 13, Color.argb(215, 255, 255, 255), Fonts.reg(ctx));
        colTv.setGravity(Gravity.CENTER);
        hero.addView(colTv);
        hero.addView(UiHelper.spacer(ctx, 2));
        String classShort = s.academic != null ? CurriculumRepository.getClassLabel(s.academic.classLevel) : "HSC";
        int year = 0;
        try {
            if (s.academic != null && s.academic.examYear != null) {
                String yd = s.academic.examYear.replaceAll("[^0-9]", "");
                if (!yd.isEmpty()) year = Integer.parseInt(yd);
            }
        } catch (Exception ignored) {}
        if (year <= 0 && prof != null && prof.batch != null) {
            String digits = prof.batch.replaceAll("[^0-9]", "");
            if (digits.length() >= 4) year = Integer.parseInt(digits.substring(0, 4));
        }
        String grp = (s.academic != null && CurriculumRepository.classHasGroups(s.academic.classLevel))
            ? CurriculumRepository.getGroupLabel(s.academic.group) : "";
        String line2 = classShort
            + (year > 0 ? " " + SyllabusData.bn(year) : "")
            + (!grp.isEmpty() ? ", " + grp : "");
        TextView line2Tv = UiHelper.text(ctx, line2, 13, Color.argb(215, 255, 255, 255), Fonts.reg(ctx));
        line2Tv.setGravity(Gravity.CENTER);
        hero.addView(line2Tv);
        hero.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openProfileModal(); });
        root.addView(hero);
        root.addView(UiHelper.spacer(ctx, 12));

        // Stats row
        String hoursTxt = SyllabusData.bn(String.format(Locale.US, "%.1f", totalSec / 3600.0));
        LinearLayout stats = UiHelper.hBox(ctx);
        stats.addView(statCard(tm, SyllabusData.bn(doneChaps), "অধ্যায় শেষ"), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(UiHelper.hSpacer(ctx, 10));
        stats.addView(statCard(tm, hoursTxt, "ঘণ্টা পড়া"), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(UiHelper.hSpacer(ctx, 10));
        stats.addView(statCard(tm, SyllabusData.bn(pctSteps) + "%", "অগ্রগতি"), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        root.addView(stats);
        root.addView(UiHelper.spacer(ctx, 12));
        root.addView(paceCard(tm, s, doneChaps, totalChaps, pctSteps));

        // Achievements
        List<Ach> achs = buildAchievements(s, doneChaps, stepsDoneAll, totalChaps, totalSec);

        root.addView(UiKit.sectionTitle(ctx, tm, "পরের অর্জন"));
        List<Ach> nextLocked = new ArrayList<>();
        String[] nextOrder = {"৭ দিনের ধারা", "আর্ধেক সিলেবাস", "২৫ অধ্যায় শেষ", "১০ ঘণ্টা পড়া", "পুরো সিলেবাস শেষ", "প্রথম অধ্যায় শেষ"};
        for (String t : nextOrder) {
            for (Ach a : achs) if (a.title.equals(t) && !a.unlocked) nextLocked.add(a);
        }
        if (nextLocked.isEmpty()) {
            LinearLayout row = UiKit.rowCard(ctx, tm, "green", "trophy",
                "সব অর্জন পেয়েছেন!", "অভিনন্দন — এগিয়ে যান", null);
            root.addView(row);
        } else {
            for (int i = 0; i < Math.min(2, nextLocked.size()); i++) {
                Ach a = nextLocked.get(i);
                root.addView(achRow(tm, a));
                if (i < Math.min(2, nextLocked.size()) - 1) root.addView(UiHelper.spacer(ctx, 12));
            }
        }

        root.addView(UiKit.sectionTitle(ctx, tm, "অর্জিত"));
        List<String> earnedNames = new ArrayList<>();
        for (Ach a : achs) if (a.unlocked) earnedNames.add(a.shortName);
        LinearLayout earnedRow;
        if (earnedNames.isEmpty()) {
            earnedRow = UiKit.rowCard(ctx, tm, "green", "trophy",
                "এখনো কোনো ব্যাজ নেই", "পড়া শুরু করলেই প্রথম ব্যাজ মিলবে", null);
        } else {
            String joined = String.join(", ", earnedNames);
            earnedRow = UiKit.rowCard(ctx, tm, "green", "trophy",
                joined, SyllabusData.bn(earnedNames.size()) + "টি ব্যাজ পেয়েছেন", null);
        }
        root.addView(earnedRow);
        root.addView(UiHelper.spacer(ctx, 12));

        LinearLayout idRow = UiKit.rowCard(ctx, tm, "indigo", "id-card",
            "ডিজিটাল আইডি কার্ড", "রোল ও রেজিস্ট্রেশন দেখুন", "chevron");
        idRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openProfileModal(); });
        root.addView(idRow);
        root.addView(UiHelper.spacer(ctx, 12));

        LinearLayout reportRow = UiKit.rowCard(ctx, tm, "green", "chart-column",
            "সাপ্তাহিক রিপোর্ট", "গত ৭ দিনের পড়া", "chevron");
        reportRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); openReport(); });
        root.addView(reportRow);
        root.addView(UiHelper.spacer(ctx, 12));

        LinearLayout settingsRow = UiKit.rowCard(ctx, tm, "indigo", "gear",
            "সেটিংস", "রিমাইন্ডার, থিম, অ্যাকাউন্ট", "chevron");
        settingsRow.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); openSettings(); });
        root.addView(settingsRow);
    }


    /** Required study pace from the exam target date (styled like the other profile rows). */
    private LinearLayout paceCard(ThemeManager tm, AppState s, int doneChaps, int totalChaps, int pctSteps) {
        LinearLayout card = UiKit.cardBox(ctx, tm, 14);
        int left = Math.max(0, totalChaps - doneChaps);
        int daysLeft = SyllabusData.daysBetween(SyllabusData.todayStr(), s.targetDate);

        String value;
        String sub;
        if (left <= 0) {
            value = "সব অধ্যায় শেষ!";
            sub = "এখন শুধু রিভিশন আর মডেল টেস্ট করুন।";
        } else if (daysLeft <= 0) {
            value = "সময় শেষ";
            sub = "সেটিংসে নতুন পরীক্ষার তারিখ দিন — তাহলে প্রয়োজনীয় গতি হিসাব হবে।";
        } else {
            double avgDays = daysLeft / (double) left;
            String avgTxt = SyllabusData.bn(String.format(Locale.US, "%.1f", avgDays));
            value = avgTxt + " দিনে ১টি অধ্যায়";
            sub = "পরীক্ষার বাকি " + SyllabusData.bn(daysLeft) + " দিনে বাকি " + SyllabusData.bn(left)
                + "টি অধ্যায় শেষ করতে হবে";
        }

        card.addView(UiHelper.text(ctx, "প্রয়োজনীয় পড়ার গতি", 12, tm.txt2, Fonts.semi(ctx)));
        card.addView(UiHelper.spacer(ctx, 10));

        LinearLayout head = UiHelper.hBox(ctx);
        head.addView(UiKit.iconTile(ctx, tm, "amber", "gauge-high", 19, 48));
        head.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(UiHelper.text(ctx, value, 15.5f, tm.txt, Fonts.bold(ctx)));
        col.addView(UiHelper.spacer(ctx, 2));
        col.addView(UiHelper.text(ctx, sub, 12, tm.txt2, Fonts.reg(ctx)));
        col.addView(UiHelper.spacer(ctx, 7));
        col.addView(UiKit.progressBar(ctx, tm, pctSteps / 100f));
        head.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(head);

        if (left > 0 && daysLeft > 0) {
            class WP { SyllabusData.Subject sub; int rem; }
            java.util.List<WP> worst = new ArrayList<>();
            for (SyllabusData.Subject subj : host.activeSyllabus()) {
                int rem = subj.chapters.size() - UiKit.subjectDoneCount(s, subj);
                if (rem <= 0) continue;
                WP w = new WP(); w.sub = subj; w.rem = rem;
                worst.add(w);
            }
            java.util.Collections.sort(worst, (a, b) -> Integer.compare(b.rem, a.rem));
            if (!worst.isEmpty()) {
                card.addView(UiHelper.spacer(ctx, 12));
                card.addView(UiHelper.divider(ctx, tm.line));
                card.addView(UiHelper.spacer(ctx, 6));
                for (int i = 0; i < Math.min(3, worst.size()); i++) {
                    WP w = worst.get(i);
                    LinearLayout r = UiHelper.hBox(ctx);
                    r.setPadding(0, UiHelper.dp(ctx, 5), 0, UiHelper.dp(ctx, 5));
                    TextView nm = UiHelper.text(ctx, w.sub.subject, 13, tm.txt, Fonts.bold(ctx));
                    nm.setSingleLine(true);
                    nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    r.addView(nm, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    double per = daysLeft / (double) w.rem;
                    r.addView(UiHelper.text(ctx,
                        "বাকি " + SyllabusData.bn(w.rem) + "টি • গড়ে "
                            + SyllabusData.bn(String.format(Locale.US, "%.1f", per)) + " দিন/অধ্যায়",
                        12, tm.txt2, Fonts.reg(ctx)));
                    card.addView(r);
                }
            }
        }
        return card;
    }

    private List<Ach> buildAchievements(AppState s, int doneChaps, int stepsDoneAll, int totalChaps, long totalSec) {
        List<Ach> out = new ArrayList<>();
        Ach a1 = new Ach();
        a1.icon = "shoe-prints"; a1.kind = "indigo"; a1.title = "প্রথম অধ্যায় শেষ"; a1.shortName = "প্রথম অধ্যায়";
        a1.unlocked = doneChaps >= 1; a1.prog = Math.min(1f, doneChaps / 1f);
        a1.sub = SyllabusData.bn(doneChaps) + "টি অধ্যায় শুরু করেছেন";
        out.add(a1);

        Ach a2 = new Ach();
        a2.icon = "fire"; a2.kind = "amber"; a2.title = "৭ দিনের ধারা"; a2.shortName = "৭ দিনের ধারা";
        a2.unlocked = s.streak >= 7; a2.prog = Math.min(1f, s.streak / 7f);
        a2.sub = SyllabusData.bn(7) + " দিনের মধ্যে " + SyllabusData.bn(Math.min(s.streak, 7)) + " দিন হয়েছে";
        out.add(a2);

        Ach a3 = new Ach();
        a3.icon = "book-open"; a3.kind = "indigo"; a3.title = "২৫ অধ্যায় শেষ"; a3.shortName = "২৫ অধ্যায়";
        a3.unlocked = doneChaps >= 25; a3.prog = Math.min(1f, doneChaps / 25f);
        a3.sub = SyllabusData.bn(25) + "টির মধ্যে " + SyllabusData.bn(doneChaps) + "টি অধ্যায়";
        out.add(a3);

        Ach a4 = new Ach();
        a4.icon = "medal"; a4.kind = "indigo"; a4.title = "আর্ধেক সিলেবাস"; a4.shortName = "আর্ধেক সিলেবাস";
        a4.unlocked = host.totalSteps() > 0 && stepsDoneAll >= host.totalSteps() / 2.0;
        a4.prog = host.totalSteps() > 0 ? Math.min(1f, stepsDoneAll / (host.totalSteps() / 2f)) : 0f;
        a4.sub = SyllabusData.bn(totalChaps) + "টির মধ্যে " + SyllabusData.bn(doneChaps) + "টি অধ্যায়";
        out.add(a4);

        Ach a5 = new Ach();
        a5.icon = "clock"; a5.kind = "green"; a5.title = "১০ ঘণ্টা পড়া"; a5.shortName = "১০ ঘণ্টা";
        a5.unlocked = totalSec >= 36000; a5.prog = Math.min(1f, totalSec / 36000f);
        a5.sub = UiKit.bnDuration(totalSec) + " পড়েছেন";
        out.add(a5);

        Ach a6 = new Ach();
        a6.icon = "crown"; a6.kind = "amber"; a6.title = "পুরো সিলেবাস শেষ"; a6.shortName = "পুরো সিলেবাস";
        a6.unlocked = totalChaps > 0 && doneChaps >= totalChaps;
        a6.prog = totalChaps > 0 ? Math.min(1f, doneChaps / (float) totalChaps) : 0f;
        a6.sub = SyllabusData.bn(totalChaps) + "টির মধ্যে " + SyllabusData.bn(doneChaps) + "টি অধ্যায়";
        out.add(a6);
        return out;
    }

    private LinearLayout achRow(ThemeManager tm, Ach a) {
        LinearLayout row = UiHelper.hBox(ctx);
        row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 22)));
        row.setElevation(0);
        int px = UiHelper.dp(ctx, 14);
        row.setPadding(px, UiHelper.dp(ctx, 13), px, UiHelper.dp(ctx, 13));
        row.addView(UiKit.iconTile(ctx, tm, a.kind, a.icon, 19, 48));
        row.addView(UiHelper.hSpacer(ctx, 12));
        LinearLayout col = UiHelper.vBox(ctx);
        col.addView(UiHelper.text(ctx, a.title, 15.5f, tm.txt, Fonts.bold(ctx)));
        col.addView(UiHelper.spacer(ctx, 2));
        col.addView(UiHelper.text(ctx, a.sub, 12, tm.txt2, Fonts.reg(ctx)));
        col.addView(UiHelper.spacer(ctx, 7));
        col.addView(UiKit.progressBar(ctx, tm, a.prog));
        row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return row;
    }

    private LinearLayout statCard(ThemeManager tm, String value, String label) {
        LinearLayout c = UiKit.cardBox(ctx, tm, 14);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView v = UiHelper.text(ctx, value, 20, tm.txt, Fonts.numBold(ctx));
        v.setGravity(Gravity.CENTER);
        c.addView(v);
        c.addView(UiHelper.spacer(ctx, 3));
        TextView l = UiHelper.text(ctx, label, 11.5f, tm.txt2, Fonts.reg(ctx));
        l.setGravity(Gravity.CENTER);
        c.addView(l);
        return c;
    }

    // ================= WEEKLY REPORT =================
    private void renderReport(ThemeManager tm) {
        AppState s = host.state();
        root.addView(UiKit.screenHeader(ctx, tm, "সাপ্তাহিক রিপোর্ট", "গত ৭ দিনে আপনি যা করেছেন"));
        root.addView(UiHelper.spacer(ctx, 16));

        String today = SyllabusData.todayStr();
        long weekSec = 0;
        long bestSec = 0;
        String bestDate = null;
        for (int i = 0; i < 7; i++) {
            String d = SyllabusData.dayShift(today, -i);
            Long v = s.studyLog.get(d);
            long sec = v != null ? v : 0L;
            weekSec += sec;
            if (sec > bestSec) { bestSec = sec; bestDate = d; }
        }

        LinearLayout hero = UiKit.heroBox(ctx, tm);
        hero.addView(UiHelper.text(ctx, "মোট পড়া", 12.5f, Color.argb(215, 255, 255, 255), Fonts.reg(ctx)));
        hero.addView(UiHelper.spacer(ctx, 5));
        hero.addView(UiHelper.text(ctx, UiKit.bnDuration(weekSec), 22, Color.WHITE, Fonts.bold(ctx)));
        root.addView(hero);
        root.addView(UiHelper.spacer(ctx, 14));

        LinearLayout chartCard = UiKit.cardBox(ctx, tm, 16);
        WeeklyChartView chart = new WeeklyChartView(ctx);
        chart.update(s, tm);
        chartCard.addView(chart, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 176)));
        root.addView(chartCard);
        root.addView(UiHelper.spacer(ctx, 12));

        if (bestSec <= 0) {
            root.addView(UiKit.rowCard(ctx, tm, "green", "trophy",
                "এখনো পড়া শুরু হয়নি", "আজ ২৫ মিনিট পড়ে শুরু করুন", null));
        } else {
            String dayName = today.equals(bestDate) ? "আজ" : SyllabusData.WD[SyllabusData.jsDayOfWeek(bestDate)];
            root.addView(UiKit.rowCard(ctx, tm, "green", "trophy",
                "সেরা দিন: " + dayName,
                SyllabusData.bn(Math.round(bestSec / 60.0)) + " মিনিট পড়েছেন", null));
        }
        root.addView(UiHelper.spacer(ctx, 12));

        // Weakest subject (lowest progress, prefer below 100%)
        SyllabusData.Subject weak = null;
        int weakPct = 101;
        for (SyllabusData.Subject sub : host.activeSyllabus()) {
            int p = UiKit.subjectPct(s, sub);
            if (p < weakPct) { weakPct = p; weak = sub; }
        }
        if (weak == null || weakPct >= 100) {
            LinearLayout row = UiKit.rowCard(ctx, tm, "green", "check",
                "সব বিষয়ে এগিয়ে আছেন", "সব পত্রে অগ্রগতি আছে", "chevron");
            row.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.goTab(1); });
            root.addView(row);
        } else {
            final SyllabusData.Subject weakF = weak;
            LinearLayout row = UiKit.rowCard(ctx, tm, "amber", "circle-exclamation",
                UiKit.baseSubject(weak.subject) + " এখনও " + SyllabusData.bn(weakPct) + "%",
                "পরের সপ্তাহে প্রথম অধ্যায় দিয়ে শুরু করুন", "chevron");
            row.setOnClickListener(v -> {
                UiHelper.buzz(ctx, 8);
                if (!weakF.chapters.isEmpty()) host.jumpToChapter(weakF.chapters.get(0).id);
            });
            root.addView(row);
        }
        root.addView(UiHelper.spacer(ctx, 14));

        LinearLayout btn = UiKit.amberButton(ctx, tm, "পরের সপ্তাহের প্ল্যান করুন");
        btn.setOnClickListener(v -> { UiHelper.buzz(ctx, 8); host.openScreen("plan"); });
        root.addView(btn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 52)));
    }
}
