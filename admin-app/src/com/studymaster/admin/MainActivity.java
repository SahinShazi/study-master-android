package com.studymaster.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.MediaStore;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.format.DateUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.studymaster.admin.data.AdminFirebaseApi;
import com.studymaster.admin.data.AdminModels;
import com.studymaster.admin.ui.AdminRoutineEditor;
import com.studymaster.admin.ui.Fonts;
import com.studymaster.admin.ui.Icons;
import com.studymaster.admin.ui.ThemeManager;
import com.studymaster.admin.ui.UiKit;
import com.studymaster.admin.ui.UiHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private AdminFirebaseApi api;
    private ThemeManager tm;
    private final Handler main = new Handler(Looper.getMainLooper());

    private List<AdminModels.UserRecord> users = new ArrayList<>();
    private List<AdminModels.AdminAccount> admins = new ArrayList<>();
    private AdminModels.AppConfig appConfig = new AdminModels.AppConfig();
    private static final String CURR_CACHE_FILE = "admin_curriculum_cache.json";
    private JSONObject curriculumJson = null;
    private JSONObject editingSubject = null;

    private int currentTab = 0;
    private String userFilter = "all";
    private String userQuery = "";
    private String currClassFilter = "all";
    private String currQuery = "";
    private int userMode = 0;
    private AdminModels.UserRecord detailUser = null;
    private int contentMode = 0;
    private int controlMode = 0;
    private String currGroup = "all";
    private int routineDay = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) - 1;
    private long lastBackMs = 0;
    private boolean annOn, maintOn, forceOn, featRtOn, featTmOn, featClOn, supOn = true, rePushOn = false;
    private String annTypeS = "info";
    private EditText annTitleIn, annMsgIn, annUrlIn, mnTitleIn, mnMsgIn, upCodeIn, upNameIn, upMsgIn, upUrlIn, brandNameIn, brandAuthIn, brandTagIn, brandPhotoIn, brandQuoteIn, supKickIn, supHTitleIn, supHSubIn, supNoteTIn, supNoteIn;
    private TextView annPrevTitle, annPrevMsg;
    private final List<EditText[]> supLinkFields = new ArrayList<>();
    private final List<String> supLinkIcons = new ArrayList<>();
    private static final String[][] SUPPORT_ICON_OPTIONS = {
        {"telegram", "টেলিগ্রাম (Telegram)"},
        {"whatsapp", "হোয়াটসঅ্যাপ (WhatsApp)"},
        {"website", "ওয়েবসাইট (Website)"},
        {"email", "ইমেইল (Email)"},
        {"phone", "ফোন (Phone)"},
        {"link", "সাধারণ লিংক"}
    };
    private final boolean[] featRtHolder = {false}, featTmHolder = {false}, featClHolder = {false};
    private final List<AdminModels.RoomPresence> roomPeers = new ArrayList<>();
    private TextView roomSubTv;
    private LinearLayout roomListBox;
    private EditText roomSearchIn;
    private String roomCodeUid = "";
    private int roomSearchToken = 0;
    private final Handler roomHandler = new Handler(Looper.getMainLooper());
    private Runnable roomPoll;
    private String supportOpenId = null;
    private long supportLastUpdated = -1;
    private LinearLayout supportListBox, supportBubblesBox;
    private ScrollView supportChatScroll;
    private TextView supportStatusTv, supportTitleTv;
    private EditText supportInput;
    private String pendingSupportImage = null;
    private String brandPhotoPicked = "";
    private ImageView brandPhotoPreview;
    private Runnable supportPoll;

    private FrameLayout rootFrame;
    private LinearLayout shell;
    private LinearLayout header;
    private LinearLayout contentHost;
    private LinearLayout navBar;
    private LinearLayout toastBanner;
    private TextView toastText;
    private Runnable hideToast;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        api = new AdminFirebaseApi(this);
        tm = new ThemeManager(api.getTheme());
        loadCachedCurriculum();

        if (!api.isLoggedIn()) {
            showLoginScreen();
        } else {
            initMainUI();
            refreshCloudData();
        }
    }

    private void loadCachedCurriculum() {
        java.io.File f = new java.io.File(getFilesDir(), CURR_CACHE_FILE);
        if (!f.exists()) return;
        try (java.io.FileInputStream fis = new java.io.FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = fis.read(buf)) != -1) bos.write(buf, 0, r);
            JSONObject obj = new JSONObject(new String(bos.toByteArray(), StandardCharsets.UTF_8));
            if (obj.has("subjects")) curriculumJson = obj;
        } catch (Exception ignored) {}
    }

    private void saveCachedCurriculum() {
        if (curriculumJson == null) return;
        try (java.io.FileOutputStream fos = new java.io.FileOutputStream(new java.io.File(getFilesDir(), CURR_CACHE_FILE))) {
            fos.write(curriculumJson.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // ================= SUPPORT INBOX / CHAT (admin replies) =================
    private void stopSupportPoll() {
        if (supportPoll != null && roomHandler != null) roomHandler.removeCallbacks(supportPoll);
        supportPoll = null;
    }

    private void startSupportPoll() {
        stopSupportPoll();
        supportPoll = () -> {
            if (currentTab == 3 && controlMode == 9) {
                if (supportOpenId == null) loadInboxInto(true);
                else loadAdminChat(false);
                roomHandler.postDelayed(supportPoll, 6000);
            }
        };
        roomHandler.postDelayed(supportPoll, 6000);
    }

    private void renderSupportInboxPage(LinearLayout body) {
        stopSupportPoll();
        body.addView(UiKit.screenHeader(this, tm, "অ্যাডমিন ইনবক্স", "শিক্ষার্থীদের মেসেজ"));
        body.addView(UiHelper.spacer(this, 14));
        supportStatusTv = UiHelper.text(this, "লোড হচ্ছে...", 12.5f, tm.txt2, Fonts.reg(this));
        body.addView(supportStatusTv);
        body.addView(UiHelper.spacer(this, 10));
        supportListBox = UiHelper.vBox(this);
        body.addView(supportListBox);
        loadInboxInto(false);
        startSupportPoll();
    }

    private void loadInboxInto(final boolean silent) {
        if (supportListBox == null) return;
        final android.content.Context actx = this;
        api.fetchSupportThreads(new AdminFirebaseApi.Callback<java.util.List<AdminModels.SupportThread>>() {
            @Override public void onSuccess(java.util.List<AdminModels.SupportThread> list) {
                if (controlMode != 9 || supportOpenId != null || supportListBox == null) return;
                supportListBox.removeAllViews();
                if (supportStatusTv != null) {
                    supportStatusTv.setText(list.isEmpty() ? "এখনো কোনো মেসেজ নেই"
                        : AdminModels.bn(list.size()) + "টি কথোপকথন");
                }
                for (final AdminModels.SupportThread t : list) {
                    String name = t.userName != null && !t.userName.trim().isEmpty() ? t.userName.trim()
                        : (t.userEmail != null && t.userEmail.contains("@") ? t.userEmail.split("@")[0] : "শিক্ষার্থী");
                    String preview = t.lastText != null && !t.lastText.trim().isEmpty() ? t.lastText.trim()
                        : (!t.messages.isEmpty() ? (t.messages.get(t.messages.size() - 1).text != null
                            && !t.messages.get(t.messages.size() - 1).text.isEmpty()
                            ? t.messages.get(t.messages.size() - 1).text : "[ছবি]") : "");
                    LinearLayout row = UiHelper.hBox(actx);
                    row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(actx, 1), UiHelper.dp(actx, 18)));
                    int rp = UiHelper.dp(actx, 12);
                    row.setPadding(rp, UiHelper.dp(actx, 11), rp, UiHelper.dp(actx, 11));
                    FrameLayout av = new FrameLayout(actx);
                    av.setBackground(tm.circle(tm.heroStart, 0, 0));
                    TextView initial = UiHelper.text(actx, name.isEmpty() ? "শ" : name.substring(0, 1), 17, Color.WHITE, Fonts.bold(actx));
                    initial.setGravity(Gravity.CENTER);
                    av.addView(initial, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
                    row.addView(av, UiHelper.lp(UiHelper.dp(actx, 48), UiHelper.dp(actx, 48)));
                    row.addView(UiHelper.hSpacer(actx, 12));
                    LinearLayout col = UiHelper.vBox(actx);
                    col.addView(UiHelper.text(actx, name, 15f, tm.txt, Fonts.bold(actx)));
                    col.addView(UiHelper.spacer(actx, 2));
                    TextView prev = UiHelper.text(actx, preview, 12.5f, tm.txt2, Fonts.reg(actx));
                    prev.setMaxLines(1);
                    prev.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    col.addView(prev);
                    row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    LinearLayout right = UiHelper.vBox(actx);
                    right.setGravity(Gravity.END);
                    TextView timeTv = UiHelper.text(actx, fmtInboxTime(t.updatedAt), 11f, tm.txt3, Fonts.reg(actx));
                    timeTv.setGravity(Gravity.END);
                    right.addView(timeTv);
                    int unread = t.unreadCount();
                    if (unread > 0) {
                        right.addView(UiHelper.spacer(actx, 5));
                        FrameLayout badge = new FrameLayout(actx);
                        badge.setBackground(tm.circle(0xFFFFC94D, 0, 0));
                        TextView bc = UiHelper.text(actx, AdminModels.bn(unread), 11f, 0xFF14213D, Fonts.bold(actx));
                        bc.setGravity(Gravity.CENTER);
                        badge.addView(bc, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
                        LinearLayout.LayoutParams blp = UiHelper.lp(UiHelper.dp(actx, 22), UiHelper.dp(actx, 22));
                        blp.gravity = Gravity.END;
                        badge.setLayoutParams(blp);
                        right.addView(badge);
                    }
                    row.addView(right);
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.setMargins(0, 0, 0, UiHelper.dp(actx, 10));
                    row.setLayoutParams(rlp);
                    row.setOnClickListener(v -> {
                        UiHelper.buzz(actx, 8);
                        supportOpenId = t.id;
                        supportLastUpdated = -1;
                        api.markSupportSeen(t.id, new AdminFirebaseApi.Callback<Boolean>() {
                            @Override public void onSuccess(Boolean ok) {}
                            @Override public void onError(String m) {}
                        });
                        renderCurrentTab();
                    });
                    supportListBox.addView(row);
                }
            }
            @Override public void onError(String m) {
                if (!silent && supportStatusTv != null) supportStatusTv.setText("লোড ব্যর্থ: " + m);
            }
        });
    }

    private void renderSupportChatPage(LinearLayout body) {
        stopSupportPoll();
        LinearLayout head = UiHelper.hBox(this);
        FrameLayout backWrap = new FrameLayout(this);
        int bs = UiHelper.dp(this, 44);
        backWrap.setLayoutParams(UiHelper.lp(bs, bs));
        backWrap.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 14)));
        TextView backIc = Icons.view(this, "arrow-left", 17, tm.txt);
        backWrap.addView(backIc, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        backWrap.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            supportOpenId = null;
            supportLastUpdated = -1;
            stopSupportPoll();
            renderCurrentTab();
        });
        head.addView(backWrap);
        head.addView(UiHelper.hSpacer(this, 12));
        supportTitleTv = UiHelper.text(this, "মেসেজ", 20, tm.txt, Fonts.bold(this));
        head.addView(supportTitleTv, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(head);
        body.addView(UiHelper.spacer(this, 12));

        supportChatScroll = new ScrollView(this);
        supportChatScroll.setVerticalScrollBarEnabled(false);
        supportBubblesBox = UiHelper.vBox(this);
        supportBubblesBox.setPadding(0, UiHelper.dp(this, 4), 0, UiHelper.dp(this, 6));
        supportChatScroll.addView(supportBubblesBox);
        supportChatScroll.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 430)));
        body.addView(supportChatScroll);
        body.addView(UiHelper.spacer(this, 12));

        LinearLayout composer = UiHelper.hBox(this);
        composer.setGravity(Gravity.BOTTOM);
        FrameLayout attachBtn = new FrameLayout(this);
        attachBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 14)));
        TextView attachIc = Icons.view(this, "image", 20, tm.txt);
        attachIc.setGravity(Gravity.CENTER);
        attachBtn.addView(attachIc, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        attachBtn.setOnClickListener(v -> { UiHelper.buzz(this, 8); pickSupportImageAdmin(); });
        composer.addView(attachBtn, UiHelper.lp(UiHelper.dp(this, 48), UiHelper.dp(this, 48)));
        composer.addView(UiHelper.hSpacer(this, 8));
        supportInput = new EditText(this);
        supportInput.setHint("রিপ্লাই লিখুন...");
        supportInput.setHintTextColor(tm.txt3);
        supportInput.setTextColor(tm.txt);
        supportInput.setTextSize(14f);
        supportInput.setTypeface(Fonts.reg(this));
        supportInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        supportInput.setSingleLine(false);
        supportInput.setMaxLines(4);
        supportInput.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 24)));
        int ip = UiHelper.dp(this, 16);
        supportInput.setPadding(ip, UiHelper.dp(this, 11), ip, UiHelper.dp(this, 11));
        composer.addView(supportInput, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        composer.addView(UiHelper.hSpacer(this, 8));
        FrameLayout sendBtn = new FrameLayout(this);
        sendBtn.setBackground(tm.amberBtnBg(UiHelper.dp(this, 14)));
        TextView sendIc = Icons.view(this, "paper-plane", 20, tm.onAmber);
        sendIc.setGravity(Gravity.CENTER);
        sendBtn.addView(sendIc, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        sendBtn.setOnClickListener(v -> { UiHelper.buzz(this, 8); sendAdminReply(); });
        composer.addView(sendBtn, UiHelper.lp(UiHelper.dp(this, 48), UiHelper.dp(this, 48)));
        body.addView(composer);

        loadAdminChat(true);
        startSupportPoll();
    }

    private void loadAdminChat(final boolean force) {
        if (supportOpenId == null) return;
        api.fetchSupportThread(supportOpenId, new AdminFirebaseApi.Callback<AdminModels.SupportThread>() {
            @Override public void onSuccess(AdminModels.SupportThread t) {
                if (!t.id.equals(supportOpenId)) return;
                String name = t.userName != null && !t.userName.trim().isEmpty() ? t.userName.trim()
                    : (t.userEmail != null && t.userEmail.contains("@") ? t.userEmail.split("@")[0] : "শিক্ষার্থী");
                if (supportTitleTv != null) supportTitleTv.setText(name);
                if (!force && t.updatedAt == supportLastUpdated && supportLastUpdated != 0) return;
                supportLastUpdated = t.updatedAt;
                if (supportBubblesBox == null) return;
                supportBubblesBox.removeAllViews();
                for (AdminModels.SupportMsg m : t.messages) addAdminBubble(m);
                if (supportChatScroll != null) supportChatScroll.post(() -> supportChatScroll.fullScroll(View.FOCUS_DOWN));
            }
            @Override public void onError(String m) {
                if (force) toast(m);
            }
        });
    }

    private void addAdminBubble(AdminModels.SupportMsg m) {
        boolean mine = "admin".equals(m.from);
        FrameLayout wrap = new FrameLayout(this);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.setMargins(0, 0, 0, UiHelper.dp(this, 10));
        wrap.setLayoutParams(wlp);
        LinearLayout bubble = UiHelper.vBox(this);
        bubble.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 9), UiHelper.dp(this, 12), UiHelper.dp(this, 9));
        bubble.setBackground(mine
            ? tm.round(tm.heroStart, UiHelper.dp(this, 16))
            : tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            mine ? Gravity.END : Gravity.START);
        if (mine) blp.leftMargin = UiHelper.dp(this, 52);
        else blp.rightMargin = UiHelper.dp(this, 52);
        bubble.setLayoutParams(blp);
        if (m.image != null && !m.image.isEmpty()) {
            Bitmap b = UiHelper.decodeBase64Bitmap(m.image);
            if (b != null) {
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setImageBitmap(b);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    UiHelper.dp(this, 210), UiHelper.dp(this, 150));
                ilp.setMargins(0, 0, 0, (m.text != null && !m.text.isEmpty()) ? UiHelper.dp(this, 6) : 0);
                iv.setLayoutParams(ilp);
                bubble.addView(iv);
            }
        }
        if (m.text != null && !m.text.isEmpty()) {
            bubble.addView(UiHelper.text(this, m.text, 14f, mine ? Color.WHITE : tm.txt, Fonts.reg(this)));
        }
        if (m.ts > 0) {
            TextView tt = UiHelper.text(this, fmtChatTime(m.ts), 10.5f,
                mine ? Color.argb(190, 255, 255, 255) : tm.txt3, Fonts.reg(this));
            tt.setGravity(Gravity.END);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.setMargins(0, UiHelper.dp(this, 4), 0, 0);
            tt.setLayoutParams(tlp);
            bubble.addView(tt);
        }
        wrap.addView(bubble);
        supportBubblesBox.addView(wrap);
    }

    private void sendAdminReply() {
        if (supportInput == null || supportOpenId == null) return;
        final String text = supportInput.getText().toString().trim();
        final String img = pendingSupportImage;
        if (text.isEmpty() && (img == null || img.isEmpty())) return;
        supportInput.setText("");
        pendingSupportImage = null;
        supportInput.setHint("রিপ্লাই লিখুন...");
        api.sendSupportReply(supportOpenId, text, img, new AdminFirebaseApi.Callback<Boolean>() {
            @Override public void onSuccess(Boolean ok) {
                supportLastUpdated = -1;
                loadAdminChat(true);
            }
            @Override public void onError(String m) {
                toast(m);
                if (supportInput != null && supportInput.getText().length() == 0) supportInput.setText(text);
            }
        });
    }

    private static String fmtChatTime(long ts) {
        try { return new SimpleDateFormat("h:mm a", java.util.Locale.US).format(new Date(ts)); }
        catch (Exception e) { return ""; }
    }

    private static String fmtInboxTime(long ts) {
        if (ts <= 0) return "";
        try {
            if (DateUtils.isToday(ts)) return new SimpleDateFormat("h:mm a", java.util.Locale.US).format(new Date(ts));
            if (DateUtils.isToday(ts + 86400000L)) return "গতকাল";
            return new SimpleDateFormat("d MMM", java.util.Locale.US).format(new Date(ts));
        } catch (Exception e) { return ""; }
    }

    private void pickBrandPhoto() {
        try {
            Intent pick = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            pick.setType("image/*");
            startActivityForResult(pick, 4822);
        } catch (Exception e) {
            try {
                Intent get = new Intent(Intent.ACTION_GET_CONTENT);
                get.setType("image/*");
                startActivityForResult(Intent.createChooser(get, "ছবি নির্বাচন করুন"), 4822);
            } catch (Exception ignored) {}
        }
    }

    private void pickSupportImageAdmin() {
        try {
            Intent pick = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            pick.setType("image/*");
            startActivityForResult(pick, 4823);
        } catch (Exception e) {
            try {
                Intent get = new Intent(Intent.ACTION_GET_CONTENT);
                get.setType("image/*");
                startActivityForResult(Intent.createChooser(get, "ছবি নির্বাচন করুন"), 4823);
            } catch (Exception ignored) {}
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        if (req == 4822) {
            new Thread(() -> {
                final String b64 = UiHelper.compressUriToBase64(this, uri, 512, 70);
                runOnUiThread(() -> {
                    if (b64 != null) {
                        brandPhotoPicked = b64;
                        if (brandPhotoIn != null) brandPhotoIn.setText("");
                        setBrandPhotoPreview(b64);
                        toast("ছবি বাছা হয়েছে — সেভ করলে আপডেট হবে");
                    } else {
                        toast("ছবি নেওয়া যায়নি");
                    }
                });
            }).start();
        } else if (req == 4823) {
            new Thread(() -> {
                final String b64 = UiHelper.compressUriToBase64(this, uri, 640, 60);
                runOnUiThread(() -> {
                    if (b64 != null) {
                        pendingSupportImage = b64;
                        if (supportInput != null) supportInput.setHint("ছবি যোগ হয়েছে — উত্তর পাঠান");
                        toast("ছবি যোগ হয়েছে");
                    } else {
                        toast("ছবি নেওয়া যায়নি");
                    }
                });
            }).start();
        }
    }

    private void setBrandPhotoPreview(String photo) {
        if (brandPhotoPreview == null || photo == null || photo.trim().isEmpty()) return;
        final String p = photo.trim();
        Bitmap b = null;
        if (p.startsWith("data:") || p.indexOf("base64,") > 0) {
            b = UiHelper.decodeBase64Bitmap(p);
        }
        if (b != null) {
            brandPhotoPreview.setImageBitmap(b);
            return;
        }
        if (p.startsWith("http")) {
            new Thread(() -> {
                final Bitmap fb = UiHelper.downloadBitmap(p);
                if (fb != null) runOnUiThread(() -> {
                    try { if (brandPhotoPreview != null) brandPhotoPreview.setImageBitmap(fb); } catch (Exception ignored) {}
                });
            }).start();
        }
    }

    // LOGIN SCREEN
    // =========================================================================
    private void showLoginScreen() {
        tm.applySystemBars(this);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(tm.bgDrawable());

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout outer = UiHelper.vBox(this);
        outer.setGravity(Gravity.CENTER);
        outer.setPadding(UiHelper.dp(this, 22), UiHelper.dp(this, 24), UiHelper.dp(this, 22), UiHelper.dp(this, 24));

        LinearLayout card = UiHelper.card(this, tm, 22);
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        int avSize = UiHelper.dp(this, 78);
        FrameLayout avRing = new FrameLayout(this);
        avRing.setBackground(tm.circle(tm.surface, tm.brand, UiHelper.dp(this, 3)));
        ImageView av = new ImageView(this);
        Bitmap ab = UiHelper.loadAssetBitmap(this, "images/author.jpg");
        if (ab != null) av.setImageBitmap(UiHelper.toCircularBitmap(ab, avSize));
        avRing.addView(av, new FrameLayout.LayoutParams(UiHelper.dp(this, 72), UiHelper.dp(this, 72), Gravity.CENTER));
        card.addView(avRing, UiHelper.lp(avSize, avSize));
        card.addView(UiHelper.spacer(this, 12));

        TextView title = UiHelper.text(this, "Study Master Admin", 20, tm.txt, Fonts.bold(this));
        title.setGravity(Gravity.CENTER);
        card.addView(title, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView sub = UiHelper.text(this, "সম্পূর্ণ অ্যাপ কন্ট্রোল প্যানেল • শুধু অ্যাডমিনদের জন্য", 11.5f, tm.brand, Fonts.semi(this));
        sub.setGravity(Gravity.CENTER);
        card.addView(sub, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(UiHelper.spacer(this, 18));

        EditText emailIn = input("অ্যাডমিন ইমেইল", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText passIn = input("পাসওয়ার্ড", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        card.addView(emailIn);
        card.addView(UiHelper.spacer(this, 10));
        card.addView(passIn);
        card.addView(UiHelper.spacer(this, 16));

        TextView status = UiHelper.text(this, "", 11.5f, tm.rose, Fonts.med(this));
        status.setGravity(Gravity.CENTER);
        status.setVisibility(View.GONE);
        card.addView(status, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(UiHelper.spacer(this, 6));

        TextView loginBtn = UiHelper.text(this, "অ্যাডমিন লগইন", 14, tm.onAmber, Fonts.bold(this));
        loginBtn.setGravity(Gravity.CENTER);
        loginBtn.setBackground(tm.amberBtnBg(UiHelper.dp(this, 14)));
        loginBtn.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 13), UiHelper.dp(this, 16), UiHelper.dp(this, 13));
        loginBtn.setOnClickListener(v -> {
            String em = emailIn.getText().toString().trim();
            String pw = passIn.getText().toString();
            if (em.isEmpty() || pw.isEmpty()) {
                status.setText("ইমেইল ও পাসওয়ার্ড লিখুন");
                status.setVisibility(View.VISIBLE);
                return;
            }
            loginBtn.setEnabled(false);
            loginBtn.setText("যাচাই হচ্ছে...");
            status.setVisibility(View.GONE);
            api.loginAdmin(em, pw, new AdminFirebaseApi.Callback<AdminModels.AdminAccount>() {
                @Override public void onSuccess(AdminModels.AdminAccount acc) {
                    UiHelper.buzz(MainActivity.this, 12);
                    initMainUI();
                    refreshCloudData();
                    toast("স্বাগতম " + acc.name + "!");
                }
                @Override public void onError(String message) {
                    loginBtn.setEnabled(true);
                    loginBtn.setText("অ্যাডমিন লগইন");
                    status.setText(message);
                    status.setVisibility(View.VISIBLE);
                }
            });
        });
        card.addView(loginBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(UiHelper.spacer(this, 12));

        TextView hint = UiHelper.text(this, "লগইনের পর সেটিংস থেকে ইমেইল, পাসওয়ার্ড ও নতুন অ্যাডমিন যুক্ত করতে পারবেন।", 10.8f, tm.txt3, Fonts.reg(this));
        hint.setGravity(Gravity.CENTER);
        card.addView(hint, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        outer.addView(card, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        sv.addView(outer);
        frame.addView(sv);
        setContentView(frame);
    }

    // =========================================================================
    // MAIN ADMIN UI
    // =========================================================================
    private void initMainUI() {
        rootFrame = new FrameLayout(this);
        rootFrame.setBackground(tm.bgDrawable());

        shell = UiHelper.vBox(this);
        rootFrame.addView(shell, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        header = UiHelper.hBox(this);
        header.setVisibility(View.GONE);
        shell.addView(header);
        View hd = UiHelper.divider(this, tm.line); hd.setTag("hd");
        hd.setVisibility(View.GONE);
        shell.addView(hd);

        contentHost = UiHelper.vBox(this);
        shell.addView(contentHost, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        View nd = UiHelper.divider(this, tm.line); nd.setTag("nd");
        FrameLayout.LayoutParams ndlp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 1), Gravity.BOTTOM);
        ndlp.bottomMargin = UiHelper.dp(this, 68);
        rootFrame.addView(nd, ndlp);

        navBar = UiHelper.hBox(this);
        rootFrame.addView(navBar, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 68), Gravity.BOTTOM));

        toastBanner = UiHelper.hBox(this);
        toastBanner.setElevation(UiHelper.dp(this, 10));
        toastBanner.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 10), UiHelper.dp(this, 16), UiHelper.dp(this, 10));
        toastText = UiHelper.text(this, "", 12.2f, tm.txt, Fonts.bold(this));
        toastBanner.addView(toastText);
        toastBanner.setVisibility(View.GONE);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        tlp.bottomMargin = UiHelper.dp(this, 80);
        rootFrame.addView(toastBanner, tlp);

        setContentView(rootFrame);
        paintChrome();
        renderCurrentTab();
    }

    private void paintChrome() {
        tm.applySystemBars(this);
        rootFrame.setBackgroundColor(tm.bg2);
        View hd = shell.findViewWithTag("hd"); if (hd != null) hd.setBackgroundColor(tm.line);
        View nd = rootFrame.findViewWithTag("nd"); if (nd != null) nd.setBackgroundColor(tm.line);

        header.removeAllViews();
        header.setBackgroundColor(tm.isDark ? tm.bg2 : tm.surface);
        header.setElevation(tm.isDark ? 0 : UiHelper.dp(this, 2));
        header.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 12), UiHelper.dp(this, 14), UiHelper.dp(this, 12));

        FrameLayout logoBox = new FrameLayout(this);
        logoBox.setBackground(tm.gradientBtn(Color.parseColor("#12664f"), Color.parseColor("#287986"), UiHelper.dp(this, 10)));
        TextView lg = Icons.view(this, "user-shield", 16, Color.WHITE);
        logoBox.addView(lg, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        header.addView(logoBox, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        header.addView(UiHelper.hSpacer(this, 10));

        LinearLayout tCol = UiHelper.vBox(this);
        tCol.addView(UiHelper.text(this, "SM Admin Panel", 15.5f, tm.txt, Fonts.bold(this)));
        tCol.addView(UiHelper.text(this, api.getSessionEmail(), 10.5f, tm.brand, Fonts.semi(this)));
        header.addView(tCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView refBtn = Icons.view(this, "arrows-rotate", 13.5f, tm.brand);
        refBtn.setBackground(tm.roundBorder(tm.brandSoft, ThemeManager.withAlpha(tm.brand, 120), UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        refBtn.setOnClickListener(v -> { UiHelper.buzz(this, 8); refreshCloudData(); toast("রিফ্রেশ হচ্ছে..."); });
        header.addView(refBtn, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
        header.addView(UiHelper.hSpacer(this, 7));

        TextView thBtn = Icons.view(this, tm.isDark ? "sun" : "moon", 14, tm.txt);
        thBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        thBtn.setOnClickListener(v -> {
            String next = tm.isDark ? "light" : "dark";
            api.setTheme(next);
            tm.apply(next);
            UiHelper.buzz(this, 8);
            paintChrome();
            renderCurrentTab();
        });
        header.addView(thBtn, UiHelper.lp(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));

        toastBanner.setBackground(tm.roundBorder(tm.surface, tm.brand, UiHelper.dp(this, 1), UiHelper.dp(this, 99)));
        toastText.setTextColor(tm.txt);

        navBar.removeAllViews();
        navBar.setBackgroundColor(tm.surface);
        navBar.setElevation(tm.isDark ? 0 : UiHelper.dp(this, 6));
        navBar.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 8), UiHelper.dp(this, 6), UiHelper.dp(this, 8));
        String[][] defs = {
            { "grid", "ড্যাশবোর্ড" },
            { "users", "ইউজার" },
            { "book-open", "কন্টেন্ট" },
            { "sliders", "কন্ট্রোল" }
        };
        for (int i = 0; i < defs.length; i++) {
            final int idx = i;
            boolean on = i == currentTab;
            LinearLayout item = UiHelper.vBox(this);
            item.setGravity(Gravity.CENTER);
            TextView ic = Icons.view(this, defs[i][0], 19f, on ? tm.navActive : tm.txt3);
            ic.setGravity(Gravity.CENTER);
            item.addView(ic, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            item.addView(UiHelper.spacer(this, 3));
            TextView lb = UiHelper.text(this, defs[i][1], 11f, on ? tm.navActive : tm.txt3, on ? Fonts.bold(this) : Fonts.med(this));
            lb.setGravity(Gravity.CENTER);
            lb.setSingleLine(true);
            item.addView(lb, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            item.setOnClickListener(v -> {
                captureAllControlFields();
                stopRoomPoll();
                if (idx == currentTab) { userMode = 0; contentMode = 0; controlMode = 0; }
                currentTab = idx;
                UiHelper.buzz(this, 6);
                paintChrome();
                renderCurrentTab();
            });
            LinearLayout.LayoutParams ilp = UiHelper.lp(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
            ilp.leftMargin = UiHelper.dp(this, 2); ilp.rightMargin = UiHelper.dp(this, 2);
            navBar.addView(item, ilp);
        }
    }

    private void refreshCloudData() {
        api.fetchAllUsers(new AdminFirebaseApi.Callback<List<AdminModels.UserRecord>>() {
            @Override public void onSuccess(List<AdminModels.UserRecord> r) {
                users = r;
                if (currentTab == 0 || currentTab == 1) renderCurrentTab();
            }
            @Override public void onError(String m) { toast(m); }
        });
        api.fetchAppConfig(new AdminFirebaseApi.Callback<AdminModels.AppConfig>() {
            @Override public void onSuccess(AdminModels.AppConfig cfg) {
                appConfig = cfg;
                if (currentTab == 0 || currentTab == 2 || currentTab == 3) renderCurrentTab();
            }
            @Override public void onError(String m) { toast(m); }
        });
        api.fetchAdmins(new AdminFirebaseApi.Callback<List<AdminModels.AdminAccount>>() {
            @Override public void onSuccess(List<AdminModels.AdminAccount> list) {
                admins = list;
                if (currentTab == 3 && controlMode == 8) renderCurrentTab();
            }
            @Override public void onError(String m) {}
        });
        api.fetchCloudCurriculum(new AdminFirebaseApi.Callback<JSONObject>() {
            @Override public void onSuccess(JSONObject obj) {
                if (obj != null && obj.has("subjects")) {
                    curriculumJson = obj;
                    saveCachedCurriculum();
                    if (currentTab == 2) renderCurrentTab();
                }
            }
            @Override public void onError(String m) {}
        });
    }

    private void renderCurrentTab() {
        contentHost.removeAllViews();
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setVerticalFadingEdgeEnabled(false);
        sv.setClipChildren(true);
        sv.setClipToPadding(true);
        LinearLayout body = UiHelper.vBox(this);
        body.setClipChildren(false);
        int p = UiHelper.dp(this, 16);
        body.setPadding(p, UiHelper.dp(this, 14), p, UiHelper.dp(this, 96));

        if (currentTab == 0) renderDashboard(body);
        else if (currentTab == 1) {
            if (userMode == 1 && detailUser != null) renderUserDetailPage(body, detailUser);
            else renderUsers(body);
        } else if (currentTab == 2) {
            if (contentMode == 1) renderRoutinePage(body);
            else if (contentMode == 2 && editingSubject != null) renderSubjectEditorPage(body, editingSubject);
            else renderSyllabusPage(body);
        } else {
            switch (controlMode) {
                case 1: renderNoticePage(body); break;
                case 2: renderMaintenancePage(body); break;
                case 3: renderUpdatePage(body); break;
                case 4: renderBrandingPage(body); break;
                case 5: renderFeaturesPage(body); break;
                case 6: renderSupportPage(body); break;
                case 7: renderRoomPage(body); break;
                case 8: renderAdminsPage(body); break;
                case 9: if (supportOpenId != null) renderSupportChatPage(body); else renderSupportInboxPage(body); break;
                default: renderControlMenu(body); break;
            }
        }

        sv.addView(body);
        contentHost.addView(sv, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        UiKit.applyEnterAnimations(body);
    }

    // =========================================================================
    // TAB 1: ANALYTICS DASHBOARD
    // =========================================================================
    private void renderDashboard(LinearLayout body) {
        int total = users.size(), activeToday = 0, banned = 0, customRt = 0;
        long totalSec = 0;
        int gSci = 0, gHum = 0, gBus = 0;

        for (AdminModels.UserRecord u : users) {
            if (u.todayStudySeconds > 0) activeToday++;
            if (u.banned) banned++;
            if (u.hasCustomRoutine) customRt++;
            totalSec += u.totalStudySeconds;
            if ("humanities".equals(u.group)) gHum++;
            else if ("business".equals(u.group)) gBus++;
            else gSci++;
        }

        // Title row + refresh/theme actions
        LinearLayout head = UiHelper.hBox(this);
        LinearLayout hCol = UiHelper.vBox(this);
        hCol.addView(UiHelper.text(this, "অ্যাডমিন প্যানেল", 26, tm.txt, Fonts.bold(this)));
        hCol.addView(UiHelper.spacer(this, 3));
        hCol.addView(UiHelper.text(this, "সর্বশেষ হালনাগাদকৃত তথ্য", 13, tm.txt2, Fonts.reg(this)));
        head.addView(hCol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView refBtn = Icons.view(this, "arrows-rotate", 14, tm.tileIndigoIcon);
        refBtn.setBackground(tm.round(tm.tileIndigoBg, UiHelper.dp(this, 12)));
        refBtn.setOnClickListener(v -> { UiHelper.buzz(this, 8); refreshCloudData(); toast("রিফ্রেশ হচ্ছে..."); });
        head.addView(refBtn, UiHelper.lp(UiHelper.dp(this, 40), UiHelper.dp(this, 40)));
        head.addView(UiHelper.hSpacer(this, 8));
        TextView thBtn = Icons.view(this, tm.isDark ? "sun" : "moon", 15, tm.txt);
        thBtn.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 12)));
        thBtn.setOnClickListener(v -> {
            String next = tm.isDark ? "light" : "dark";
            api.setTheme(next);
            tm.apply(next);
            UiHelper.buzz(this, 8);
            paintChrome();
            renderCurrentTab();
        });
        head.addView(thBtn, UiHelper.lp(UiHelper.dp(this, 40), UiHelper.dp(this, 40)));
        body.addView(head);
        body.addView(UiHelper.spacer(this, 14));

        // 2x2 KPI stat cards (mockup)
        LinearLayout r1 = UiHelper.hBox(this);
        r1.addView(statCard(AdminModels.bn(total), "রেজিস্ট্রাড"), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        r1.addView(UiHelper.hSpacer(this, 12));
        r1.addView(statCard(AdminModels.bn(activeToday), "আজ সক্রিয়"), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(r1);
        body.addView(UiHelper.spacer(this, 12));
        LinearLayout r2 = UiHelper.hBox(this);
        r2.addView(statCard(AdminModels.bn(customRt), "কাস্টম রুটিন"), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        r2.addView(UiHelper.hSpacer(this, 12));
        r2.addView(statCard(AdminModels.bn(banned), "সাসপেন্ড"), UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(r2);
        body.addView(UiHelper.spacer(this, 12));

        // Total study time card
        LinearLayout timeCard = UiKit.cardBox(this, tm, 16);
        timeCard.addView(UiHelper.text(this, "মোট পড়ার সময়", 15.5f, tm.txt, Fonts.bold(this)));
        timeCard.addView(UiHelper.spacer(this, 3));
        long totalHours = Math.round(totalSec / 3600.0);
        timeCard.addView(UiHelper.text(this,
            AdminModels.bn(String.format(Locale.US, "%,d", totalHours)) + " ঘণ্টা",
            12.5f, tm.txt2, Fonts.reg(this)));
        body.addView(timeCard);
        body.addView(UiHelper.spacer(this, 12));

        // Class & group breakdown card
        LinearLayout gCard = UiKit.cardBox(this, tm, 16);
        gCard.addView(UiHelper.text(this, "ক্লাস ও গ্রুপ", 15.5f, tm.txt, Fonts.bold(this)));
        gCard.addView(UiHelper.spacer(this, 10));
        Object[][] gDefs = {
            {"বিজ্ঞান", gSci},
            {"ব্যবসায়", gBus},
            {"মানবিক", gHum}
        };
        for (int i = 0; i < gDefs.length; i++) {
            int cnt = (Integer) gDefs[i][1];
            int pct = total > 0 ? Math.round(cnt * 100f / total) : 0;
            gCard.addView(UiHelper.text(this, gDefs[i][0] + ": " + AdminModels.bn(pct) + "%", 12.5f, tm.txt2, Fonts.reg(this)));
            gCard.addView(UiHelper.spacer(this, 6));
            gCard.addView(UiKit.progressBar(this, tm, pct / 100f));
            if (i < gDefs.length - 1) gCard.addView(UiHelper.spacer(this, 12));
        }
        body.addView(gCard);

        // Streak leaderboard
        body.addView(UiKit.sectionTitle(this, tm, "স্ট্রিক লিডারবোর্ড"));
        List<AdminModels.UserRecord> sorted = new ArrayList<>(users);
        sorted.sort((a, b) -> Integer.compare(b.streak, a.streak));
        int show = Math.min(3, sorted.size());
        if (show == 0) {
            LinearLayout emp = UiKit.cardBox(this, tm, 16);
            emp.addView(UiHelper.text(this, "এখনো কোনো ইউজার ডেটা লোড হয়নি।", 12.5f, tm.txt2, Fonts.reg(this)));
            body.addView(emp);
        }
        for (int i = 0; i < show; i++) {
            final AdminModels.UserRecord u = sorted.get(i);
            LinearLayout row = UiKit.rowCard(this, tm,
                i == 0 ? "amber" : "indigo",
                i == 0 ? "trophy" : "medal",
                AdminModels.bn(i + 1) + ". " + u.fullName,
                AdminModels.bn(u.streak) + " দিন", null);
            row.setOnClickListener(v -> { UiHelper.buzz(this, 8); openUserDetail(u); });
            body.addView(row);
            body.addView(UiHelper.spacer(this, 12));
        }
    }

    private LinearLayout statCard(String value, String label) {
        LinearLayout c = UiKit.cardBox(this, tm, 16);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView v = UiHelper.text(this, value, 22, tm.txt, Fonts.numBold(this));
        v.setGravity(Gravity.CENTER);
        c.addView(v);
        c.addView(UiHelper.spacer(this, 3));
        TextView l = UiHelper.text(this, label, 12, tm.txt2, Fonts.reg(this));
        l.setGravity(Gravity.CENTER);
        c.addView(l);
        return c;
    }

    private void openUserDetail(AdminModels.UserRecord u) {
        detailUser = u;
        userMode = 1;
        if (currentTab != 1) {
            currentTab = 1;
            paintChrome();
        }
        renderCurrentTab();
    }

    // =========================================================================
    // TAB 2: USERS MANAGEMENT (Search, Filter, Profile, Routine, Suspend, Reset, Delete)
    // =========================================================================
    private String groupBn(String group) {
        if ("humanities".equals(group)) return "মানবিক";
        if ("business".equals(group)) return "ব্যবসায়";
        if ("science".equals(group)) return "বিজ্ঞান";
        return "সাধারণ";
    }

    private void renderUsers(LinearLayout body) {
        body.addView(UiKit.screenHeader(this, tm, "স্টুডেন্ট", AdminModels.bn(users.size()) + " জন"));
        body.addView(UiHelper.spacer(this, 14));

        // Search pill
        LinearLayout searchWrap = UiHelper.hBox(this);
        searchWrap.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 99)));
        searchWrap.setClipChildren(false);
        searchWrap.setPadding(UiHelper.dp(this, 16), 0, UiHelper.dp(this, 12), 0);
        searchWrap.addView(Icons.view(this, "magnifying-glass", 15, tm.txt3));
        searchWrap.addView(UiHelper.hSpacer(this, 9));
        EditText search = new EditText(this);
        search.setHint("নাম বা ইমেইল খুঁজুন");
        search.setHintTextColor(tm.txt3);
        search.setTextColor(tm.txt);
        search.setTextSize(14f);
        search.setTypeface(Fonts.reg(this));
        search.setBackgroundColor(Color.TRANSPARENT);
        search.setSingleLine(true);
        search.setPadding(0, UiHelper.dp(this, 13), 0, UiHelper.dp(this, 13));
        if (userQuery != null && !userQuery.isEmpty()) search.setText(userQuery);
        searchWrap.addView(search, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(searchWrap);
        body.addView(UiHelper.spacer(this, 12));

        // Filter chips: সব / বিজ্ঞান / ব্যবসায় / মানবিক / সাসপেন্ড
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipChildren(false);
        LinearLayout chips = UiHelper.hBox(this);
        String[][] fDefs = {
            {"all", "সব"},
            {"science", "বিজ্ঞান"},
            {"business", "ব্যবসায়"},
            {"humanities", "মানবিক"},
            {"banned", "সাসপেন্ড"}
        };
        for (int i = 0; i < fDefs.length; i++) {
            final String fk = fDefs[i][0];
            boolean on = fk.equals(userFilter);
            TextView ch = UiKit.chip(this, tm, fDefs[i][1], on);
            ch.setOnClickListener(v -> { userFilter = fk; UiHelper.buzz(this, 8); renderCurrentTab(); });
            chips.addView(ch);
            if (i < fDefs.length - 1) chips.addView(UiHelper.hSpacer(this, 8));
        }
        hsv.addView(chips);
        body.addView(hsv);
        body.addView(UiHelper.spacer(this, 14));

        LinearLayout listBox = UiHelper.vBox(this);
        listBox.setClipChildren(false);
        body.addView(listBox);

        Runnable paintList = () -> {
            listBox.removeAllViews();
            String q = userQuery.trim().toLowerCase();
            int count = 0;
            for (AdminModels.UserRecord u : users) {
                boolean ok = true;
                if ("science".equals(userFilter)) ok = "science".equals(u.group);
                else if ("business".equals(userFilter)) ok = "business".equals(u.group);
                else if ("humanities".equals(userFilter)) ok = "humanities".equals(u.group);
                else if ("banned".equals(userFilter)) ok = u.banned;
                if (ok && !q.isEmpty()) {
                    String hay = (u.fullName + " " + u.email + " " + u.college + " " + u.roll + " " + u.reg).toLowerCase();
                    ok = hay.contains(q);
                }
                if (!ok) continue;
                count++;
                String sub = u.banned ? "সাসপেন্ড করা"
                    : groupBn(u.group) + ", "
                        + AdminModels.bn(String.format(Locale.US, "%.1f", u.totalStudySeconds / 3600.0)) + " ঘণ্টা পড়া";
                LinearLayout row = UiKit.rowCard(this, tm,
                    u.banned ? "amber" : "indigo",
                    u.banned ? "user-xmark" : "user",
                    u.fullName, sub, "chevron");
                row.setOnClickListener(v -> { UiHelper.buzz(this, 8); openUserDetail(u); });
                listBox.addView(row);
                listBox.addView(UiHelper.spacer(this, 12));
            }
            if (count == 0) {
                TextView emp = UiHelper.text(this, "কোনো শিক্ষার্থী পাওয়া যায়নি।", 12.5f, tm.txt3, Fonts.med(this));
                emp.setGravity(Gravity.CENTER);
                emp.setPadding(0, UiHelper.dp(this, 24), 0, UiHelper.dp(this, 24));
                listBox.addView(emp, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            }
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { userQuery = s.toString(); paintList.run(); }
        });
        paintList.run();
    }

    private void renderUserDetailPage(LinearLayout body, AdminModels.UserRecord u) {
        body.addView(UiKit.screenHeader(this, tm, u.fullName,
            u.email != null && !u.email.isEmpty() ? u.email : u.college));
        body.addView(UiHelper.spacer(this, 14));

        // Profile form card
        LinearLayout form = UiKit.cardBox(this, tm, 16);
        form.addView(formLabel("নাম"));
        EditText nmIn = input("", u.fullName, InputType.TYPE_CLASS_TEXT);
        form.addView(nmIn);
        form.addView(UiHelper.spacer(this, 12));
        form.addView(formLabel("কলেজ/স্কুল"));
        EditText colIn = input("", u.college, InputType.TYPE_CLASS_TEXT);
        form.addView(colIn);
        form.addView(UiHelper.spacer(this, 12));
        form.addView(formLabel("রোল"));
        EditText rlIn = input("", u.roll, InputType.TYPE_CLASS_TEXT);
        form.addView(rlIn);
        form.addView(UiHelper.spacer(this, 12));
        form.addView(formLabel("রেজিস্ট্রেশন"));
        EditText rgIn = input("", u.reg, InputType.TYPE_CLASS_TEXT);
        form.addView(rgIn);
        form.addView(UiHelper.spacer(this, 12));
        form.addView(formLabel("ব্যাচ"));
        EditText btIn = input("", u.batch, InputType.TYPE_CLASS_TEXT);
        form.addView(btIn);
        form.addView(UiHelper.spacer(this, 12));
        form.addView(UiHelper.text(this,
            "শ্রেণি: " + u.classLevel.toUpperCase() + " (" + groupBn(u.group) + ") • বোর্ড: " + u.board,
            11.5f, tm.txt2, Fonts.reg(this)));
        form.addView(UiHelper.spacer(this, 4));
        form.addView(UiHelper.text(this,
            "অধ্যায় সম্পন্ন: " + AdminModels.bn(u.completedChapters) + " • স্টেপ: " + AdminModels.bn(u.completedSteps)
                + " • মোট পড়া: " + AdminModels.bn(String.format(Locale.US, "%.1f", u.totalStudySeconds / 3600.0)) + " ঘণ্টা • স্ট্রিক: "
                + AdminModels.bn(u.streak) + " দিন",
            11.5f, tm.txt2, Fonts.reg(this)));
        form.addView(UiHelper.spacer(this, 14));
        LinearLayout saveBtn = UiKit.amberButton(this, tm, "প্রোফাইল সেভ করুন");
        saveBtn.setOnClickListener(v -> {
            try {
                JSONObject patch = new JSONObject();
                patch.put("fullName", nmIn.getText().toString().trim());
                patch.put("college", colIn.getText().toString().trim());
                patch.put("roll", rlIn.getText().toString().trim());
                patch.put("reg", rgIn.getText().toString().trim());
                patch.put("batch", btIn.getText().toString().trim());
                api.updateUserProfile(u.uid, patch, new AdminFirebaseApi.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean ok) {
                        u.fullName = nmIn.getText().toString().trim();
                        u.college = colIn.getText().toString().trim();
                        u.roll = rlIn.getText().toString().trim();
                        u.reg = rgIn.getText().toString().trim();
                        u.batch = btIn.getText().toString().trim();
                        toast("প্রোফাইল আপডেট হয়েছে!");
                        refreshCloudData();
                    }
                    @Override public void onError(String m) { toast(m); }
                });
            } catch (Exception ignored) {}
        });
        form.addView(saveBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 52)));
        body.addView(form);
        body.addView(UiHelper.spacer(this, 12));

        LinearLayout rtRow = UiKit.rowCard(this, tm, "indigo", "calendar-day",
            "রুটিন দেখুন ও বদলান", u.hasCustomRoutine ? "কাস্টম রুটিন" : "ডিফল্ট রুটিন", "chevron");
        rtRow.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            new AdminRoutineEditor(this, tm, new AdminRoutineEditor.Listener() {
                @Override public void onSave(AdminModels.RoutineData updated) {
                    api.saveUserRoutine(u.uid, updated, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) { toast("ইউজারের রুটিন আপডেট হয়েছে!"); refreshCloudData(); }
                        @Override public void onError(String m) { toast(m); }
                    });
                }
                @Override public void onClear() {
                    api.deleteUserRoutine(u.uid, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) { toast("ইউজারের রুটিন ডিফল্টে রিসেট হয়েছে!"); refreshCloudData(); }
                        @Override public void onError(String m) { toast(m); }
                    });
                }
            }).show(u.routine, u.fullName + " - রুটিন", "ডিফল্ট করুন");
        });
        body.addView(rtRow);
        body.addView(UiHelper.spacer(this, 12));

        LinearLayout rtReset = UiKit.rowCard(this, tm, "amber", "rotate-left",
            "রুটিন রিসেট", "ডিফল্টে ফিরে যাবে", "chevron");
        rtReset.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            new AlertDialog.Builder(this)
                .setTitle("রুটিন রিসেট নিশ্চিত করুন")
                .setMessage(u.fullName + "-এর কাস্টম রুটিন সরিয়ে ডিফল্ট রুটিন ব্যবহার হবে।")
                .setPositiveButton("রিসেট করুন", (dlg, w) -> api.deleteUserRoutine(u.uid, new AdminFirebaseApi.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean ok) { toast("ইউজারের রুটিন ডিফল্টে রিসেট হয়েছে!"); refreshCloudData(); }
                    @Override public void onError(String m) { toast(m); }
                })).setNegativeButton("বাতিল", null).show();
        });
        body.addView(rtReset);
        body.addView(UiHelper.spacer(this, 12));

        LinearLayout progReset = UiKit.rowCard(this, tm, "amber", "eraser",
            "অগ্রগতি রিসেট", "আগে নিশ্চিত করতে বলবে", "chevron");
        progReset.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            new AlertDialog.Builder(this)
                .setTitle("প্রগ্রেস রিসেট নিশ্চিত করুন")
                .setMessage(u.fullName + "-এর সব প্রগ্রেস ও স্টাডি লগ মুছে যাবে!")
                .setPositiveButton("হ্যাঁ, রিসেট", (dlg, w) -> api.resetUserProgress(u.uid, new AdminFirebaseApi.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean ok) { toast("প্রগ্রেস রিসেট সম্পন্ন"); refreshCloudData(); }
                    @Override public void onError(String m) { toast(m); }
                })).setNegativeButton("বাতিল", null).show();
        });
        body.addView(progReset);
        body.addView(UiHelper.spacer(this, 12));

        if (u.email != null && !u.email.isEmpty()) {
            LinearLayout pwRow = UiKit.rowCard(this, tm, "indigo", "envelope",
                "পাসওয়ার্ড রিসেট ইমেইল", "লিংক পাঠান", "chevron");
            pwRow.setOnClickListener(v -> {
                UiHelper.buzz(this, 8);
                api.sendPasswordResetEmail(u.email, new AdminFirebaseApi.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean ok) { toast("রিসেট লিংক পাঠানো হয়েছে: " + u.email); }
                    @Override public void onError(String m) { toast(m); }
                });
            });
            body.addView(pwRow);
            body.addView(UiHelper.spacer(this, 12));
        }

        TextView suspendBtn = dangerOutlineBtn(u.banned ? "সাসপেন্ড তুলে নিন" : "সাসপেন্ড করুন");
        suspendBtn.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            boolean next = !u.banned;
            api.setUserBanned(u.uid, next, new AdminFirebaseApi.Callback<Boolean>() {
                @Override public void onSuccess(Boolean ok) {
                    u.banned = next;
                    toast(next ? "অ্যাকাউন্ট স্থগিত করা হয়েছে" : "অ্যাকাউন্ট আনব্লক করা হয়েছে");
                    renderCurrentTab();
                }
                @Override public void onError(String m) { toast(m); }
            });
        });
        body.addView(suspendBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 52)));
        body.addView(UiHelper.spacer(this, 12));

        TextView deleteBtn = dangerOutlineBtn("স্থায়ীভাবে ডিলিট করুন");
        deleteBtn.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            EditText confirmIn = input("স্টুডেন্টের ইমেইল লিখুন", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            LinearLayout f = UiHelper.vBox(this);
            int fp = UiHelper.dp(this, 16);
            f.setPadding(fp, fp, fp, UiHelper.dp(this, 4));
            f.addView(UiHelper.text(this, u.fullName + "-এর সব ডেটা স্থায়ীভাবে মুছে যাবে। নিশ্চিত করতে ইমেইল লিখুন।",
                12.5f, tm.txt2, Fonts.reg(this)));
            f.addView(UiHelper.spacer(this, 10));
            f.addView(confirmIn);
            new AlertDialog.Builder(this)
                .setTitle("সতর্কতা: সম্পূর্ণ ডিলিট!")
                .setView(f)
                .setPositiveButton("ডিলিট", (dlg, w) -> {
                    String typed = confirmIn.getText().toString().trim();
                    if (!typed.equalsIgnoreCase(u.email == null ? "" : u.email.trim())) {
                        toast("ইমেইল মিলছে না — ডিলিট হয়নি");
                        return;
                    }
                    api.deleteUserCompletely(u.uid, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) {
                            userMode = 0;
                            detailUser = null;
                            toast("ইউজার ডিলিট করা হয়েছে");
                            refreshCloudData();
                        }
                        @Override public void onError(String m) { toast(m); }
                    });
                }).setNegativeButton("বাতিল", null).show();
        });
        body.addView(deleteBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 52)));
        body.addView(UiHelper.spacer(this, 10));
        body.addView(UiHelper.text(this, "ডিলিটের আগে স্টুডেন্টের ইমেইল লিখে নিশ্চিত করতে হবে।",
            12, tm.txt2, Fonts.reg(this)));
    }

    private TextView dangerOutlineBtn(String label) {
        TextView b = UiHelper.text(this, label, 14.5f, tm.rose, Fonts.bold(this));
        b.setGravity(Gravity.CENTER);
        b.setBackground(tm.roundBorder(Color.TRANSPARENT, ThemeManager.withAlpha(tm.rose, 140), UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
        b.setClipToOutline(true);
        UiKit.pressScale(b);
        return b;
    }

    private TextView formLabel(String text) {
        TextView tv = UiHelper.text(this, text, 12.5f, tm.txt2, Fonts.semi(this));
        tv.setPadding(0, 0, 0, UiHelper.dp(this, 6));
        return tv;
    }

    private void showEditUserDialog(AdminModels.UserRecord u) {
        LinearLayout f = UiHelper.vBox(this);
        int p = UiHelper.dp(this, 16); f.setPadding(p, p, p, UiHelper.dp(this, 6));
        EditText nm = input("নাম", u.fullName, InputType.TYPE_CLASS_TEXT);
        EditText col = input("কলেজ/স্কুল", u.college, InputType.TYPE_CLASS_TEXT);
        EditText rl = input("রোল", u.roll, InputType.TYPE_CLASS_TEXT);
        EditText rg = input("রেজিস্ট্রেশন", u.reg, InputType.TYPE_CLASS_TEXT);
        EditText bt = input("ব্যাচ", u.batch, InputType.TYPE_CLASS_TEXT);
        f.addView(nm); f.addView(UiHelper.spacer(this, 8));
        f.addView(col); f.addView(UiHelper.spacer(this, 8));
        f.addView(rl); f.addView(UiHelper.spacer(this, 8));
        f.addView(rg); f.addView(UiHelper.spacer(this, 8));
        f.addView(bt);
        new AlertDialog.Builder(this)
            .setTitle("ইউজার প্রোফাইল এডিট")
            .setView(f)
            .setPositiveButton("সেভ করুন", (dlg, w) -> {
                try {
                    JSONObject patch = new JSONObject();
                    patch.put("fullName", nm.getText().toString().trim());
                    patch.put("college", col.getText().toString().trim());
                    patch.put("roll", rl.getText().toString().trim());
                    patch.put("reg", rg.getText().toString().trim());
                    patch.put("batch", bt.getText().toString().trim());
                    api.updateUserProfile(u.uid, patch, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) { toast("প্রোফাইল আপডেট হয়েছে!"); refreshCloudData(); }
                        @Override public void onError(String m) { toast(m); }
                    });
                } catch (Exception ignored) {}
            })
            .setNegativeButton("বাতিল", null)
            .show();
    }

    // =========================================================================
    // TAB 3: LIVE APP CONTROL (Notice, Update, Maintenance, Flags, Global Default Routine)
    // =========================================================================
    // =========================================================================
    // CONTROL TAB: menu + sub-pages (notice / maintenance / update / branding / features / support / room / admins)
    // =========================================================================
    private void captureAllControlFields() {
        try {
            AdminModels.AppConfig c = appConfig;
            c.annActive = annOn;
            if (annTitleIn != null) c.annTitle = annTitleIn.getText().toString().trim();
            if (annMsgIn != null) c.annMessage = annMsgIn.getText().toString().trim();
            if (annUrlIn != null) c.annActionUrl = annUrlIn.getText().toString().trim();
            c.annType = annTypeS;
            if (rePushOn) c.annId = "ann_" + System.currentTimeMillis();

            c.maintActive = maintOn;
            if (mnTitleIn != null) c.maintTitle = mnTitleIn.getText().toString().trim();
            if (mnMsgIn != null) c.maintMessage = mnMsgIn.getText().toString().trim();

            if (upCodeIn != null) {
                try { c.updateCode = Integer.parseInt(upCodeIn.getText().toString().trim()); } catch (Exception ignored) {}
            }
            if (upNameIn != null) c.updateName = upNameIn.getText().toString().trim();
            if (upMsgIn != null) c.updateMessage = upMsgIn.getText().toString().trim();
            if (upUrlIn != null) c.updateUrl = upUrlIn.getText().toString().trim();
            c.updateForce = forceOn;

            if (brandNameIn != null) c.appName = brandNameIn.getText().toString().trim();
            if (brandAuthIn != null) c.authorName = brandAuthIn.getText().toString().trim();
            if (brandTagIn != null) c.tagline = brandTagIn.getText().toString().trim();
            if (brandPhotoIn != null) {
                String pv = brandPhotoIn.getText().toString().trim();
                if (!pv.isEmpty()) c.authorPhoto = pv;
                else if (brandPhotoPicked != null && !brandPhotoPicked.isEmpty()) c.authorPhoto = brandPhotoPicked;
            }
            if (brandQuoteIn != null) c.authorQuote = brandQuoteIn.getText().toString().trim();

            c.routineEnabled = featRtOn;
            c.timerEnabled = featTmOn;
            c.cloudSyncEnabled = featClOn;

            if (c.support != null) {
                c.support.enabled = supOn;
                if (supKickIn != null) c.support.heroKicker = supKickIn.getText().toString().trim();
                if (supHTitleIn != null) c.support.heroTitle = supHTitleIn.getText().toString().trim();
                if (supHSubIn != null) c.support.heroSubtitle = supHSubIn.getText().toString().trim();
                if (supNoteTIn != null) c.support.noteTitle = supNoteTIn.getText().toString().trim();
                if (supNoteIn != null) c.support.noteText = supNoteIn.getText().toString().trim();
                if (c.support.links != null) {
                    int n = Math.min(supLinkFields.size(), c.support.links.size());
                    for (int i = 0; i < n; i++) {
                        EditText[] f = supLinkFields.get(i);
                        AdminModels.SupportLink l = c.support.links.get(i);
                        if (f[0] != null) l.title = f[0].getText().toString().trim();
                        if (f[1] != null) l.subtitle = f[1].getText().toString().trim();
                        if (f[2] != null) l.url = f[2].getText().toString().trim();
                        if (i < supLinkIcons.size()) l.icon = supLinkIcons.get(i);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private void publishAllConfig() {
        captureAllControlFields();
        api.saveAppConfig(appConfig, new AdminFirebaseApi.Callback<Boolean>() {
            @Override public void onSuccess(Boolean ok) {
                UiHelper.buzz(MainActivity.this, 15);
                toast("✅ লাইভ কনফিগারেশন আপডেট হয়েছে!");
            }
            @Override public void onError(String m) { toast(m); }
        });
    }

    private LinearLayout publishBtnView() {
        LinearLayout b = UiKit.publishButton(this, tm);
        b.setOnClickListener(v -> { UiHelper.buzz(this, 8); publishAllConfig(); });
        return b;
    }

    private LinearLayout switchRow(ThemeManager tm2, String title, String sub, FrameLayout sw) {
        LinearLayout row = UiHelper.hBox(this);
        LinearLayout col = UiHelper.vBox(this);
        col.addView(UiHelper.text(this, title, 15, tm2.txt, Fonts.bold(this)));
        if (sub != null && !sub.isEmpty()) {
            col.addView(UiHelper.spacer(this, 2));
            col.addView(UiHelper.text(this, sub, 12, tm2.txt2, Fonts.reg(this)));
        }
        row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(sw);
        return row;
    }

    private void gotoControlMode(int m) {
        captureAllControlFields();
        stopRoomPoll();
        stopSupportPoll();
        controlMode = m;
        renderCurrentTab();
    }

    private void renderControlMenu(LinearLayout body) {
        body.addView(UiKit.screenHeader(this, tm, "কন্ট্রোল", "অ্যাপের আচরণ এখান থেকে বদলান"));
        body.addView(UiHelper.spacer(this, 14));
        Object[][] rows = {
            {1, "লাইভ নোটিশ", "ঘোষণা পাঠান", "megaphone"},
            {2, "মেইনটেন্যান্স", "অ্যাপ সাময়িক বন্ধ", "wrench"},
            {3, "অ্যাপ আপডেট", "ভার্সন ও Force Update", "download"},
            {4, "ব্র্যান্ডিং", "নাম ও tagline", "tag"},
            {5, "ফিচার ফ্ল্যাগ", "রুটিন, টাইমার, সিঙ্ক", "eye"},
            {6, "যোগাযোগ সাপোর্ট", "লিংক ও লেখা", "headset"},
            {7, "স্টাডি রুম", "লাইভ মডারেশন", "tower-broadcast"},
            {8, "অ্যাডমিন অ্যাকাউন্ট", "অ্যাডমিন যোগ বা সরান", "shield-halved"},
            {9, "সাপোর্ট ইনবক্স", "শিক্ষার্থীদের মেসেজ ও উত্তর", "headset"}
        };
        for (Object[] r : rows) {
            final int mode = (Integer) r[0];
            LinearLayout row = UiKit.rowCard(this, tm, "indigo", (String) r[3],
                (String) r[1], (String) r[2], "chevron");
            row.setOnClickListener(v -> { UiHelper.buzz(this, 8); gotoControlMode(mode); });
            body.addView(row);
            body.addView(UiHelper.spacer(this, 12));
        }
    }

    private void renderNoticePage(LinearLayout body) {
        AdminModels.AppConfig c = appConfig;
        annOn = c.annActive;
        annTypeS = (c.annType == null || c.annType.isEmpty()) ? "info" : c.annType;

        body.addView(UiKit.screenHeader(this, tm, "লাইভ নোটিশ", "সাউন্ডসহ high-priority নোটিফিকেশন"));
        body.addView(UiHelper.spacer(this, 14));

        LinearLayout card = UiKit.cardBox(this, tm, 16);
        FrameLayout annSw = UiKit.switchUi(this, tm, annOn);
        annSw.setOnClickListener(v -> {
            annOn = !annOn;
            UiKit.setSwitchUi(annSw, tm, annOn);
            UiHelper.buzz(this, 8);
        });
        card.addView(switchRow(tm, "নোটিশ চালু", "স্টুডেন্টরা দেখতে পাবে", annSw));
        card.addView(UiHelper.spacer(this, 14));

        card.addView(formLabel("শিরোনাম"));
        annTitleIn = input("", c.annTitle, InputType.TYPE_CLASS_TEXT);
        card.addView(annTitleIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("বার্তা"));
        annMsgIn = input("", c.annMessage, InputType.TYPE_CLASS_TEXT);
        card.addView(annMsgIn);
        card.addView(UiHelper.spacer(this, 12));

        LinearLayout typeRow = UiHelper.hBox(this);
        String[][] types = {{"info", "info"}, {"warn", "warn"}, {"success", "success"}};
        for (String[] tp : types) {
            final String key = tp[0];
            TextView chip = UiKit.chip(this, tm, tp[1], key.equals(annTypeS));
            chip.setOnClickListener(v -> {
                annTypeS = key;
                captureAllControlFields();
                renderCurrentTab();
                UiHelper.buzz(this, 8);
            });
            typeRow.addView(chip);
            typeRow.addView(UiHelper.hSpacer(this, 8));
        }
        card.addView(typeRow);
        card.addView(UiHelper.spacer(this, 12));

        card.addView(formLabel("অ্যাকশন URL"));
        annUrlIn = input("", c.annActionUrl, InputType.TYPE_TEXT_VARIATION_URI);
        card.addView(annUrlIn);
        card.addView(UiHelper.spacer(this, 10));

        LinearLayout rePushRow = UiHelper.hBox(this);
        rePushRow.setBackground(tm.round(tm.surface2, UiHelper.dp(this, 12)));
        rePushRow.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 11), UiHelper.dp(this, 12), UiHelper.dp(this, 11));
        TextView reBox = UiHelper.text(this, rePushOn ? "✓" : "", 12,
            rePushOn ? Color.WHITE : tm.txt3, Fonts.bold(this));
        reBox.setGravity(Gravity.CENTER);
        reBox.setBackground(rePushOn
            ? tm.round(tm.green, UiHelper.dp(this, 7))
            : tm.roundBorder(Color.TRANSPARENT, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 7)));
        rePushRow.addView(reBox, UiHelper.lp(UiHelper.dp(this, 24), UiHelper.dp(this, 24)));
        rePushRow.addView(UiHelper.hSpacer(this, 10));
        rePushRow.addView(UiHelper.text(this, "নতুন আইডি দিয়ে সবার ফোনে আবার দেখান", 12.5f, tm.txt, Fonts.semi(this)),
            UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        rePushRow.setOnClickListener(v -> {
            rePushOn = !rePushOn;
            captureAllControlFields();
            renderCurrentTab();
            UiHelper.buzz(this, 8);
        });
        card.addView(rePushRow);
        body.addView(card);

        body.addView(UiKit.sectionTitle(this, tm, "প্রিভিউ"));
        LinearLayout prev = UiKit.cardBox(this, tm, 14);
        LinearLayout prow = UiHelper.hBox(this);
        prow.addView(UiKit.iconTile(this, tm, "indigo", "bell", 19, 48));
        prow.addView(UiHelper.hSpacer(this, 12));
        LinearLayout pcol = UiHelper.vBox(this);
        annPrevTitle = UiHelper.text(this, c.annTitle == null || c.annTitle.isEmpty() ? "ঘোষণা" : c.annTitle,
            15.5f, tm.txt, Fonts.bold(this));
        pcol.addView(annPrevTitle);
        pcol.addView(UiHelper.spacer(this, 2));
        annPrevMsg = UiHelper.text(this, c.annMessage == null ? "" : c.annMessage, 12, tm.txt2, Fonts.reg(this));
        pcol.addView(annPrevMsg);
        prow.addView(pcol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        prev.addView(prow);
        body.addView(prev);
        body.addView(UiHelper.spacer(this, 14));

        annTitleIn.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c2, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c2) {}
            @Override public void afterTextChanged(Editable s) {
                if (annPrevTitle != null) {
                    String v = s.toString().trim();
                    annPrevTitle.setText(v.isEmpty() ? "ঘোষণা" : v);
                }
            }
        });
        annMsgIn.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c2, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c2) {}
            @Override public void afterTextChanged(Editable s) {
                if (annPrevMsg != null) annPrevMsg.setText(s.toString().trim());
            }
        });

        body.addView(publishBtnView());
    }

    private void renderMaintenancePage(LinearLayout body) {
        AdminModels.AppConfig c = appConfig;
        maintOn = c.maintActive;

        body.addView(UiKit.screenHeader(this, tm, "মেইনটেন্যান্স মোড", "চালু করলে পুরো অ্যাপ আটকে যাবে"));
        body.addView(UiHelper.spacer(this, 14));

        LinearLayout card = UiKit.cardBox(this, tm, 16);
        TextView maintSub = UiHelper.text(this, maintOn ? "এখন চালু আছে" : "এখন বন্ধ আছে", 12, tm.txt2, Fonts.reg(this));
        FrameLayout mnSw = UiKit.switchUi(this, tm, maintOn);
        mnSw.setOnClickListener(v -> {
            maintOn = !maintOn;
            UiKit.setSwitchUi(mnSw, tm, maintOn);
            maintSub.setText(maintOn ? "এখন চালু আছে" : "এখন বন্ধ আছে");
            UiHelper.buzz(this, 8);
        });
        LinearLayout srow = UiHelper.hBox(this);
        LinearLayout scol = UiHelper.vBox(this);
        scol.addView(UiHelper.text(this, "মেইনটেন্যান্স চালু", 15, tm.txt, Fonts.bold(this)));
        scol.addView(UiHelper.spacer(this, 2));
        scol.addView(maintSub);
        srow.addView(scol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        srow.addView(mnSw);
        card.addView(srow);
        card.addView(UiHelper.spacer(this, 14));

        card.addView(formLabel("শিরোনাম"));
        mnTitleIn = input("", c.maintTitle, InputType.TYPE_CLASS_TEXT);
        card.addView(mnTitleIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("বার্তা"));
        mnMsgIn = input("", c.maintMessage, InputType.TYPE_CLASS_TEXT);
        card.addView(mnMsgIn);
        body.addView(card);
        body.addView(UiHelper.spacer(this, 12));

        LinearLayout warn = UiHelper.vBox(this);
        warn.setBackground(tm.round(tm.tileAmberBg, UiHelper.dp(this, 18)));
        warn.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 14), UiHelper.dp(this, 16), UiHelper.dp(this, 14));
        warn.addView(UiHelper.text(this, "সতর্কতা", 14.5f, tm.tileAmberIcon, Fonts.bold(this)));
        warn.addView(UiHelper.spacer(this, 3));
        warn.addView(UiHelper.text(this, "স্টুডেন্টরা এই স্ক্রিন বন্ধ করতে পারবে না।", 12.5f, tm.txt, Fonts.reg(this)));
        body.addView(warn);
        body.addView(UiHelper.spacer(this, 14));

        body.addView(publishBtnView());
    }

    private void renderUpdatePage(LinearLayout body) {
        AdminModels.AppConfig c = appConfig;
        forceOn = c.updateForce;

        body.addView(UiKit.screenHeader(this, tm, "অ্যাপ আপডেট পুশ", "নতুন ভার্সনের তথ্য"));
        body.addView(UiHelper.spacer(this, 14));

        LinearLayout card = UiKit.cardBox(this, tm, 16);
        card.addView(formLabel("versionCode"));
        upCodeIn = input("", String.valueOf(c.updateCode), InputType.TYPE_CLASS_NUMBER);
        card.addView(upCodeIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("versionName"));
        upNameIn = input("", c.updateName, InputType.TYPE_CLASS_TEXT);
        card.addView(upNameIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("আপডেট মেসেজ"));
        upMsgIn = input("", c.updateMessage, InputType.TYPE_CLASS_TEXT);
        card.addView(upMsgIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("downloadUrl"));
        upUrlIn = input("", c.updateUrl, InputType.TYPE_TEXT_VARIATION_URI);
        card.addView(upUrlIn);
        card.addView(UiHelper.spacer(this, 14));

        FrameLayout fSw = UiKit.switchUi(this, tm, forceOn);
        fSw.setOnClickListener(v -> {
            forceOn = !forceOn;
            UiKit.setSwitchUi(fSw, tm, forceOn);
            UiHelper.buzz(this, 8);
        });
        card.addView(switchRow(tm, "Force Update", "চালু হলে dialog বন্ধ করা যাবে না", fSw));
        body.addView(card);
        body.addView(UiHelper.spacer(this, 14));

        body.addView(publishBtnView());
    }

    private void renderBrandingPage(LinearLayout body) {
        AdminModels.AppConfig c = appConfig;
        body.addView(UiKit.screenHeader(this, tm, "ব্র্যান্ডিং", "অ্যাপের পরিচয়"));
        body.addView(UiHelper.spacer(this, 14));

        LinearLayout card = UiKit.cardBox(this, tm, 16);
        card.addView(formLabel("অ্যাপের নাম"));
        brandNameIn = input("", c.appName, InputType.TYPE_CLASS_TEXT);
        card.addView(brandNameIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("অথরের নাম"));
        brandAuthIn = input("", c.authorName, InputType.TYPE_CLASS_TEXT);
        card.addView(brandAuthIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("Tagline"));
        brandTagIn = input("", c.tagline, InputType.TYPE_CLASS_TEXT);
        card.addView(brandTagIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("লেখকের ছবি — URL দিন অথবা ছবি বাছুন"));
        brandPhotoIn = input("", (c.authorPhoto != null && !c.authorPhoto.startsWith("data:")) ? c.authorPhoto : "", InputType.TYPE_CLASS_TEXT);
        brandPhotoIn.setHint(c.authorPhoto != null && c.authorPhoto.startsWith("data:") ? "ছবি বাছা আছে — বদলাতে বোতাম চাপুন" : "https://... (খালি রাখলে বাছা ছবি ব্যবহৃত হবে)");
        card.addView(brandPhotoIn);
        card.addView(UiHelper.spacer(this, 8));
        LinearLayout pickBtn = UiHelper.hBox(this);
        pickBtn.setGravity(Gravity.CENTER);
        pickBtn.setBackground(tm.amberBtnBg(UiHelper.dp(this, 14)));
        int pbp = UiHelper.dp(this, 12);
        pickBtn.setPadding(pbp, UiHelper.dp(this, 13), pbp, UiHelper.dp(this, 13));
        pickBtn.addView(UiHelper.text(this, "ছবি বাছুন", 14, tm.onAmber, Fonts.bold(this)));
        pickBtn.setOnClickListener(v -> { UiHelper.buzz(this, 8); pickBrandPhoto(); });
        card.addView(pickBtn);
        card.addView(UiHelper.spacer(this, 8));
        brandPhotoPreview = new ImageView(this);
        brandPhotoPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(brandPhotoPreview, UiHelper.lp(UiHelper.dp(this, 96), UiHelper.dp(this, 96)));
        setBrandPhotoPreview(c.authorPhoto);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("লেখকের কথা (quote)"));
        brandQuoteIn = input("", c.authorQuote, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        brandQuoteIn.setSingleLine(false);
        brandQuoteIn.setMinLines(3);
        card.addView(brandQuoteIn);
        body.addView(card);
        body.addView(UiHelper.spacer(this, 14));

        body.addView(publishBtnView());
    }

    private LinearLayout featureSwitchCard(String title, String sub, boolean[] holder, java.util.function.Consumer<Boolean> onToggle) {
        LinearLayout card = UiKit.cardBox(this, tm, 16);
        FrameLayout sw = UiKit.switchUi(this, tm, holder[0]);
        sw.setOnClickListener(v -> {
            holder[0] = !holder[0];
            UiKit.setSwitchUi(sw, tm, holder[0]);
            if (onToggle != null) onToggle.accept(holder[0]);
            UiHelper.buzz(this, 8);
        });
        card.addView(switchRow(tm, title, sub, sw));
        return card;
    }

    private void renderFeaturesPage(LinearLayout body) {
        AdminModels.AppConfig c = appConfig;
        featRtOn = c.routineEnabled;
        featTmOn = c.timerEnabled;
        featClOn = c.cloudSyncEnabled;
        featRtHolder[0] = featRtOn;
        featTmHolder[0] = featTmOn;
        featClHolder[0] = featClOn;

        body.addView(UiKit.screenHeader(this, tm, "ফিচার ফ্ল্যাগ", "বন্ধ করলে সাথে সাথে কার্যকর"));
        body.addView(UiHelper.spacer(this, 14));

        body.addView(featureSwitchCard("ক্লাস রুটিন", "রুটিন পেজ", featRtHolder, nv -> featRtOn = nv));
        body.addView(UiHelper.spacer(this, 12));
        body.addView(featureSwitchCard("টাইমার", "ফোকাস টাইমার", featTmHolder, nv -> featTmOn = nv));
        body.addView(UiHelper.spacer(this, 12));
        body.addView(featureSwitchCard("ক্লাউড সিঙ্ক", "অগ্রগতি সংরক্ষণ", featClHolder, nv -> featClOn = nv));
        body.addView(UiHelper.spacer(this, 14));

        body.addView(publishBtnView());
    }

    private String detectSupportIconKey(AdminModels.SupportLink l) {
        String byIcon = supportKeyFromToken(l.icon == null ? "" : l.icon.toLowerCase().trim());
        if (byIcon != null) return byIcon;
        String src = ((l.id == null ? "" : l.id) + " " + (l.title == null ? "" : l.title)).toLowerCase();
        if (src.contains("telegram") || src.contains("tg") || src.contains("paper-plane")) return "telegram";
        if (src.contains("whats")) return "whatsapp";
        if (src.contains("mail") || src.contains("email")) return "email";
        if (src.contains("phone") || src.contains("call")) return "phone";
        if (src.contains("web") || src.contains("site") || src.contains("blog")) return "website";
        return "link";
    }

    private String supportKeyFromToken(String t) {
        if (t == null || t.isEmpty()) return null;
        if (t.contains("telegram") || t.contains("paper-plane")) return "telegram";
        if (t.contains("whats") || t.equals("comment")) return "whatsapp";
        if (t.contains("mail") || t.contains("envelope")) return "email";
        if (t.contains("phone")) return "phone";
        if (t.contains("web") || t.contains("site") || t.contains("globe")) return "website";
        if (t.contains("link")) return "link";
        return null;
    }

    private TextView supportIconPreview(String key) {
        if ("telegram".equals(key)) return Icons.brand(this, "telegram", 18, tm.txt2);
        if ("whatsapp".equals(key)) return Icons.brand(this, "whatsapp", 18, tm.txt2);
        String g = "email".equals(key) ? "envelope" : "phone".equals(key) ? "phone" : "website".equals(key) ? "globe" : "link";
        return Icons.view(this, g, 18, tm.txt2);
    }

    private void renderSupportPage(LinearLayout body) {
        AdminModels.AppConfig c = appConfig;
        if (c.support == null) c.support = new AdminModels.Support();
        AdminModels.Support sup = c.support;
        supOn = sup.enabled;

        body.addView(UiKit.screenHeader(this, tm, "যোগাযোগ সাপোর্ট", "বন্ধ করলে অ্যাপের বাটন লুকাবে"));
        body.addView(UiHelper.spacer(this, 14));

        LinearLayout card = UiKit.cardBox(this, tm, 16);
        FrameLayout supSw = UiKit.switchUi(this, tm, supOn);
        supSw.setOnClickListener(v -> {
            supOn = !supOn;
            UiKit.setSwitchUi(supSw, tm, supOn);
            UiHelper.buzz(this, 8);
        });
        card.addView(switchRow(tm, "সাপোর্ট চালু", "Settings-এ বাটন দেখাবে", supSw));
        card.addView(UiHelper.spacer(this, 14));

        card.addView(formLabel("Hero kicker"));
        supKickIn = input("", sup.heroKicker, InputType.TYPE_CLASS_TEXT);
        card.addView(supKickIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("Hero title"));
        supHTitleIn = input("", sup.heroTitle, InputType.TYPE_CLASS_TEXT);
        card.addView(supHTitleIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("Hero subtitle"));
        supHSubIn = input("", sup.heroSubtitle, InputType.TYPE_CLASS_TEXT);
        card.addView(supHSubIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("Note title"));
        supNoteTIn = input("", sup.noteTitle, InputType.TYPE_CLASS_TEXT);
        card.addView(supNoteTIn);
        card.addView(UiHelper.spacer(this, 12));
        card.addView(formLabel("Note text"));
        supNoteIn = input("", sup.noteText, InputType.TYPE_CLASS_TEXT);
        card.addView(supNoteIn);
        body.addView(card);

        body.addView(UiKit.sectionTitle(this, tm, "Contact links"));

        supLinkFields.clear();
        supLinkIcons.clear();
        if (sup.links != null) {
            for (int i = 0; i < sup.links.size(); i++) {
                final int idx = i;
                final AdminModels.SupportLink l = sup.links.get(i);
                LinearLayout lc = UiKit.cardBox(this, tm, 14);

                FrameLayout lSw = UiKit.switchUi(this, tm, l.enabled);
                lSw.setOnClickListener(v -> {
                    l.enabled = !l.enabled;
                    UiKit.setSwitchUi(lSw, tm, l.enabled);
                    UiHelper.buzz(this, 8);
                });
                LinearLayout lhead = UiHelper.hBox(this);
                LinearLayout lcol = UiHelper.vBox(this);
                lcol.addView(UiHelper.text(this, l.title == null || l.title.isEmpty() ? l.id : l.title,
                    15, tm.txt, Fonts.bold(this)));
                lcol.addView(UiHelper.spacer(this, 2));
                lcol.addView(UiHelper.text(this, "subtitle ও url", 12, tm.txt2, Fonts.reg(this)));
                lhead.addView(lcol, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                lhead.addView(lSw);
                lc.addView(lhead);
                lc.addView(UiHelper.spacer(this, 12));

                lc.addView(formLabel("Title"));
                EditText tIn = input("", l.title, InputType.TYPE_CLASS_TEXT);
                lc.addView(tIn);
                lc.addView(UiHelper.spacer(this, 10));
                lc.addView(formLabel("Subtitle"));
                EditText sIn = input("", l.subtitle, InputType.TYPE_CLASS_TEXT);
                lc.addView(sIn);
                lc.addView(UiHelper.spacer(this, 10));
                lc.addView(formLabel("URL"));
                EditText uIn = input("", l.url, InputType.TYPE_TEXT_VARIATION_URI);
                lc.addView(uIn);
                lc.addView(UiHelper.spacer(this, 10));
                lc.addView(formLabel("আইকন"));
                supLinkIcons.add(detectSupportIconKey(l));
                LinearLayout icoRow = UiHelper.hBox(this);
                icoRow.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 12)));
                icoRow.setPadding(UiHelper.dp(this, 13), UiHelper.dp(this, 11), UiHelper.dp(this, 12), UiHelper.dp(this, 11));
                icoRow.addView(supportIconPreview(supLinkIcons.get(idx)),
                    UiHelper.lp(UiHelper.dp(this, 26), LinearLayout.LayoutParams.WRAP_CONTENT));
                icoRow.addView(UiHelper.hSpacer(this, 8));
                final TextView icoLabel = UiHelper.text(this,
                    lookupLabel(SUPPORT_ICON_OPTIONS, supLinkIcons.get(idx), "সাধারণ লিংক"), 13.5f, tm.txt, Fonts.reg(this));
                icoRow.addView(icoLabel,UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                icoRow.addView(Icons.view(this, "chevron-down", 14, tm.txt3));
                icoRow.setOnClickListener(v -> pickOption("আইকন নির্বাচন করুন", SUPPORT_ICON_OPTIONS,
                    supLinkIcons.get(idx), picked -> {
                        supLinkIcons.set(idx, picked[0]);
                        icoLabel.setText(picked[1]);
                        icoRow.removeViewAt(0);
                        icoRow.addView(supportIconPreview(picked[0]), 0,
                            UiHelper.lp(UiHelper.dp(this, 26), LinearLayout.LayoutParams.WRAP_CONTENT));
                    }));
                lc.addView(icoRow);
                lc.addView(UiHelper.spacer(this, 12));

                TextView rmBtn = UiHelper.text(this, "লিংক সরান", 13.5f, tm.rose, Fonts.bold(this));
                rmBtn.setGravity(Gravity.CENTER);
                rmBtn.setBackground(tm.roundBorder(Color.TRANSPARENT,
                    ThemeManager.withAlpha(tm.rose, 140), UiHelper.dp(this, 1), UiHelper.dp(this, 14)));
                rmBtn.setClipToOutline(true);
                UiKit.pressScale(rmBtn);
                rmBtn.setOnClickListener(v -> {
                    captureAllControlFields();
                    if (idx >= 0 && idx < appConfig.support.links.size()) {
                        appConfig.support.links.remove(idx);
                    }
                    toast("লিংক সরানো হয়েছে — পাবলিশ করুন");
                    renderCurrentTab();
                    UiHelper.buzz(this, 8);
                });
                lc.addView(rmBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 48)));
                supLinkFields.add(new EditText[]{tIn, sIn, uIn});
                body.addView(lc);
                body.addView(UiHelper.spacer(this, 12));
            }
        }

        LinearLayout addRow = UiKit.rowCard(this, tm, "indigo", "plus",
            "নতুন লিংক যোগ করুন", "যেকোনো লিংক", null);
        addRow.setOnClickListener(v -> {
            captureAllControlFields();
            AdminModels.SupportLink nl = new AdminModels.SupportLink();
            nl.id = "link" + (System.currentTimeMillis() % 100000);
            nl.title = "নতুন লিংক";
            nl.subtitle = "";
            nl.url = "";
            nl.enabled = true;
            if (appConfig.support.links == null) appConfig.support.links = new ArrayList<>();
            appConfig.support.links.add(nl);
            renderCurrentTab();
            UiHelper.buzz(this, 8);
        });
        body.addView(addRow);
        body.addView(UiHelper.spacer(this, 14));

        body.addView(publishBtnView());
    }

    private void stopRoomPoll() {
        if (roomPoll != null) roomHandler.removeCallbacks(roomPoll);
    }

    private void fetchRoomPeers() {
        api.fetchStudyRoom(new AdminFirebaseApi.Callback<List<AdminModels.RoomPresence>>() {
            @Override public void onSuccess(List<AdminModels.RoomPresence> peers) {
                if (currentTab != 3 || controlMode != 7) return;
                roomPeers.clear();
                if (peers != null) roomPeers.addAll(peers);
                paintRoomList();
            }
            @Override public void onError(String m) {}
        });
    }

    private void renderRoomPage(LinearLayout body) {
        body.addView(UiKit.screenHeader(this, tm, "স্টাডি রুম মডারেশন", "এখন লাইভ প্রেজেন্স"));
        body.addView(UiHelper.spacer(this, 6));
        roomSubTv = UiHelper.text(this, "", 12.5f, tm.txt2, Fonts.reg(this));
        body.addView(roomSubTv);
        body.addView(UiHelper.spacer(this, 12));

        LinearLayout searchWrap = UiHelper.hBox(this);
        searchWrap.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 99)));
        searchWrap.setClipChildren(false);
        searchWrap.setPadding(UiHelper.dp(this, 16), 0, UiHelper.dp(this, 12), 0);
        searchWrap.addView(Icons.view(this, "magnifying-glass", 15, tm.txt3));
        searchWrap.addView(UiHelper.hSpacer(this, 9));
        roomSearchIn = new EditText(this);
        roomSearchIn.setHint("বন্ধু কোড দিয়ে খুঁজুন");
        roomSearchIn.setHintTextColor(tm.txt3);
        roomSearchIn.setTextColor(tm.txt);
        roomSearchIn.setTextSize(14f);
        roomSearchIn.setTypeface(Fonts.reg(this));
        roomSearchIn.setBackgroundColor(Color.TRANSPARENT);
        roomSearchIn.setSingleLine(true);
        roomSearchIn.setPadding(0, UiHelper.dp(this, 13), 0, UiHelper.dp(this, 13));
        searchWrap.addView(roomSearchIn, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(searchWrap);
        body.addView(UiHelper.spacer(this, 14));

        roomSearchIn.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                final int token = ++roomSearchToken;
                final String q = s.toString().trim();
                if (q.length() < 4) {
                    roomCodeUid = "";
                    paintRoomList();
                    return;
                }
                roomHandler.postDelayed(() -> {
                    if (token != roomSearchToken) return;
                    api.lookupFriendCode(q, new AdminFirebaseApi.Callback<String>() {
                        @Override public void onSuccess(String uid) {
                            if (token != roomSearchToken) return;
                            roomCodeUid = uid == null ? "" : uid;
                            paintRoomList();
                        }
                        @Override public void onError(String m) {
                            if (token != roomSearchToken) return;
                            roomCodeUid = "";
                            paintRoomList();
                        }
                    });
                }, 600);
            }
        });

        roomListBox = UiHelper.vBox(this);
        roomListBox.setClipChildren(false);
        body.addView(roomListBox);
        paintRoomList();

        body.addView(UiHelper.spacer(this, 4));
        body.addView(UiHelper.text(this, "Kick করলে রুমের presence সরে যাবে।", 12, tm.txt2, Fonts.reg(this)));

        stopRoomPoll();
        roomPoll = new Runnable() {
            @Override public void run() {
                if (currentTab != 3 || controlMode != 7) return;
                fetchRoomPeers();
                roomHandler.postDelayed(this, 30000);
            }
        };
        roomHandler.post(roomPoll);
        fetchRoomPeers();
    }

    private void paintRoomList() {
        if (roomListBox == null) return;
        roomListBox.removeAllViews();
        String q = roomSearchIn != null ? roomSearchIn.getText().toString().trim().toLowerCase() : "";
        int shown = 0;
        for (final AdminModels.RoomPresence pr : roomPeers) {
            if (roomCodeUid != null && !roomCodeUid.isEmpty()) {
                if (!pr.uid.equals(roomCodeUid)) continue;
            } else if (q.length() >= 2 && !pr.name.toLowerCase().contains(q)) {
                continue;
            }
            shown++;
            long mins = pr.since > 0 ? Math.max(0, (System.currentTimeMillis() - pr.since) / 60000) : 0;
            LinearLayout row = UiHelper.hBox(this);
            row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 18)));
            row.setClipToOutline(true);
            row.setClipChildren(false);
            int px = UiHelper.dp(this, 14);
            row.setPadding(px, UiHelper.dp(this, 13), px, UiHelper.dp(this, 13));
            row.addView(UiKit.iconTile(this, tm, "green", "user", 19, 48));
            row.addView(UiHelper.hSpacer(this, 12));
            LinearLayout col = UiHelper.vBox(this);
            col.addView(UiHelper.text(this, pr.name, 15.5f, tm.txt, Fonts.bold(this)));
            col.addView(UiHelper.spacer(this, 2));
            col.addView(UiHelper.text(this, AdminModels.bn(mins) + " মিনিট ধরে", 12, tm.txt2, Fonts.reg(this)));
            row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView kick = UiHelper.text(this, "Kick", 14.5f, tm.rose, Fonts.bold(this));
            kick.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8));
            kick.setOnClickListener(v -> {
                UiHelper.buzz(this, 8);
                new AlertDialog.Builder(this)
                    .setTitle("Kick করুন")
                    .setMessage(pr.name + "-কে স্টাডি রুম থেকে সরাতে চান?")
                    .setPositiveButton("Kick", (dlg, w) -> api.deletePresence(pr.uid, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) {
                            roomPeers.remove(pr);
                            paintRoomList();
                            toast("রুম থেকে সরানো হয়েছে");
                        }
                        @Override public void onError(String m) { toast(m); }
                    })).setNegativeButton("বাতিল", null).show();
            });
            row.addView(kick);
            roomListBox.addView(row);
            roomListBox.addView(UiHelper.spacer(this, 12));
        }
        if (shown == 0) {
            String msg;
            if (roomCodeUid != null && !roomCodeUid.isEmpty()) {
                AdminModels.UserRecord found = null;
                for (AdminModels.UserRecord u : users) if (u.uid.equals(roomCodeUid)) { found = u; break; }
                msg = found != null ? found.fullName + " এখন রুমে নেই।" : "এই কোডের শিক্ষার্থী এখন রুমে নেই।";
            } else {
                msg = "এখন রুমে কেউ নেই।";
            }
            LinearLayout emp = UiKit.cardBox(this, tm, 16);
            emp.addView(UiHelper.text(this, msg, 13, tm.txt2, Fonts.reg(this)));
            roomListBox.addView(emp);
            roomListBox.addView(UiHelper.spacer(this, 12));
        }
        UiKit.applyEnterAnimations(roomListBox);
        if (roomSubTv != null) {
            int studying = 0;
            for (AdminModels.RoomPresence pr : roomPeers) {
                if ("studying".equals(pr.state)) studying++;
            }
            roomSubTv.setText(studying > 0
                ? "এখন " + AdminModels.bn(studying) + " জন পড়ছে"
                : "এখন কেউ পড়ছে না");
        }
    }

    private void renderAdminsPage(LinearLayout body) {
        body.addView(UiKit.screenHeader(this, tm, "অ্যাডমিন অ্যাকাউন্ট", "নিজের তথ্য ও অন্য অ্যাডমিন"));
        body.addView(UiHelper.spacer(this, 14));

        LinearLayout own = UiKit.cardBox(this, tm, 16);
        own.addView(formLabel("আমার ইমেইল"));
        EditText ownEmailIn = input("", api.getSessionEmail(), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        own.addView(ownEmailIn);
        own.addView(UiHelper.spacer(this, 12));
        own.addView(formLabel("নতুন পাসওয়ার্ড"));
        EditText ownPassIn = input("", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        own.addView(ownPassIn);
        own.addView(UiHelper.spacer(this, 14));
        LinearLayout updBtn = UiKit.amberButton(this, tm, "আপডেট করুন");
        updBtn.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            AdminModels.AdminAccount self = null;
            for (AdminModels.AdminAccount a : admins) {
                if (a.key.equals(api.getSessionKey())) { self = a; break; }
            }
            if (self == null) { toast("অ্যাডমিন তালিকা লোড হয়নি — একটু পরে আবার চেষ্টা করুন"); return; }
            String email = ownEmailIn.getText().toString().trim().toLowerCase();
            String pass = ownPassIn.getText().toString();
            if (email.isEmpty() || !email.contains("@")) { toast("সঠিক ইমেইল লিখুন"); return; }
            if (!pass.isEmpty() && pass.length() < 6) { toast("কমপক্ষে ৬ অক্ষরের পাসওয়ার্ড দিন"); return; }
            AdminModels.AdminAccount acc = new AdminModels.AdminAccount();
            acc.key = AdminModels.sanitizeKey(email);
            acc.name = self.name;
            acc.email = email;
            acc.role = self.role;
            acc.createdAt = self.createdAt;
            acc.passwordHash = !pass.isEmpty() ? AdminFirebaseApi.sha256(pass) : self.passwordHash;
            api.upsertAdmin(acc, self.key, new AdminFirebaseApi.Callback<Boolean>() {
                @Override public void onSuccess(Boolean ok) { toast("অ্যাডমিন তথ্য আপডেট হয়েছে!"); refreshCloudData(); }
                @Override public void onError(String m) { toast(m); }
            });
        });
        own.addView(updBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 52)));
        body.addView(own);

        body.addView(UiKit.sectionTitle(this, tm, "অন্য অ্যাডমিন"));

        boolean anyOther = false;
        for (final AdminModels.AdminAccount a : admins) {
            if (a.key.equals(api.getSessionKey())) continue;
            anyOther = true;
            LinearLayout row = UiHelper.hBox(this);
            row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 18)));
            row.setClipToOutline(true);
            row.setClipChildren(false);
            int px = UiHelper.dp(this, 14);
            row.setPadding(px, UiHelper.dp(this, 13), px, UiHelper.dp(this, 13));
            row.addView(UiKit.iconTile(this, tm, "indigo", "shield-halved", 19, 48));
            row.addView(UiHelper.hSpacer(this, 12));
            LinearLayout col = UiHelper.vBox(this);
            col.addView(UiHelper.text(this, a.email, 15.5f, tm.txt, Fonts.bold(this)));
            col.addView(UiHelper.spacer(this, 2));
            col.addView(UiHelper.text(this, (a.name == null || a.name.isEmpty()) ? "অ্যাডমিন" : a.name,
                12, tm.txt2, Fonts.reg(this)));
            row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            if (admins.size() > 1) {
                TextView rm = UiHelper.text(this, "সরান", 14, tm.rose, Fonts.bold(this));
                rm.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8));
                rm.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("অ্যাডমিন সরান")
                    .setMessage(a.email + " কে অ্যাডমিন তালিকা থেকে সরাতে চান?")
                    .setPositiveButton("সরান", (dlg, w) -> api.deleteAdmin(a.key, new AdminFirebaseApi.Callback<Boolean>() {
                        @Override public void onSuccess(Boolean ok) { toast("অ্যাডমিন সরানো হয়েছে"); refreshCloudData(); }
                        @Override public void onError(String m) { toast(m); }
                    })).setNegativeButton("বাতিল", null).show());
                row.addView(rm);
            }
            row.setOnClickListener(v -> showAdminDialog(a));
            body.addView(row);
            body.addView(UiHelper.spacer(this, 12));
        }
        if (!anyOther) {
            LinearLayout emp = UiKit.cardBox(this, tm, 16);
            emp.addView(UiHelper.text(this, "এখনো অন্য কোনো অ্যাডমিন নেই।", 13, tm.txt2, Fonts.reg(this)));
            body.addView(emp);
            body.addView(UiHelper.spacer(this, 12));
        }

        LinearLayout addCard = UiKit.cardBox(this, tm, 16);
        addCard.addView(formLabel("নতুন অ্যাডমিনের ইমেইল"));
        EditText newEmIn = input("", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        addCard.addView(newEmIn);
        addCard.addView(UiHelper.spacer(this, 12));
        addCard.addView(formLabel("নতুন পাসওয়ার্ড"));
        EditText newPwIn = input("", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        addCard.addView(newPwIn);
        addCard.addView(UiHelper.spacer(this, 14));
        LinearLayout addBtn = UiKit.amberButton(this, tm, "অ্যাডমিন যোগ করুন");
        addBtn.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            String email = newEmIn.getText().toString().trim().toLowerCase();
            String pass = newPwIn.getText().toString();
            if (email.isEmpty() || !email.contains("@")) { toast("সঠিক ইমেইল লিখুন"); return; }
            if (pass.length() < 6) { toast("কমপক্ষে ৬ অক্ষরের পাসওয়ার্ড দিন"); return; }
            AdminModels.AdminAccount acc = new AdminModels.AdminAccount();
            acc.key = AdminModels.sanitizeKey(email);
            acc.name = email.substring(0, email.indexOf('@'));
            acc.email = email;
            acc.role = "admin";
            acc.createdAt = System.currentTimeMillis();
            acc.passwordHash = AdminFirebaseApi.sha256(pass);
            api.upsertAdmin(acc, null, new AdminFirebaseApi.Callback<Boolean>() {
                @Override public void onSuccess(Boolean ok) { toast("অ্যাডমিন যোগ করা হয়েছে!"); refreshCloudData(); }
                @Override public void onError(String m) { toast(m); }
            });
        });
        addCard.addView(addBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 52)));
        body.addView(addCard);
        body.addView(UiHelper.spacer(this, 12));

        LinearLayout logoutRow = UiKit.rowCard(this, tm, "rose", "arrow-right-from-bracket",
            "লগআউট", "অ্যাডমিন প্যানেল থেকে বের হন", "chevron");
        logoutRow.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            captureAllControlFields();
            stopRoomPoll();
            api.logout();
            showLoginScreen();
        });
        body.addView(logoutRow);
    }

    // =========================================================================
    // CONTENT TAB: syllabus publish + global default routine
    // =========================================================================
    private boolean currGroupMatches(JSONObject s) {
        String g = s.optString("group", "");
        String id = s.optString("id", "");
        if ("all".equals(currGroup)) return true;
        if ("optional".equals(currGroup)) return "optional".equals(g);
        if ("religion".equals(currGroup)) return "religion".equals(g);
        if ("common".equals(g)) return true;
        if ("science".equals(currGroup)) return "science".equals(g) || "optional".equals(g) || id.startsWith("bio");
        if ("business".equals(currGroup)) return "business".equals(g) || "optional".equals(g) || id.startsWith("econ");
        if ("humanities".equals(currGroup)) return "humanities".equals(g) || "optional".equals(g) || "religion".equals(g);
        return true;
    }

    private String subjectClassBadge(JSONObject s) {
        JSONArray cl = s.optJSONArray("classes");
        if (cl == null || cl.length() == 0) return "";
        String c = cl.optString(0, "");
        if ("c6".equals(c)) return "৬ষ্ঠ";
        if ("c7".equals(c)) return "৭ম";
        if ("c8".equals(c)) return "৮ম";
        if ("ssc".equals(c)) return "SSC";
        if ("hsc".equals(c)) return "HSC";
        return c;
    }

    private String toLatinDigits(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '০' && c <= '৯') sb.append((char) ('0' + (c - '০')));
            else sb.append(c);
        }
        return sb.toString();
    }

    private void renderSyllabusPage(LinearLayout body) {
        body.addView(UiKit.screenHeader(this, tm, "সিলেবাস পাবলিশ", "বিষয় ও অধ্যায় সম্পাদনা"));
        body.addView(UiHelper.spacer(this, 14));

        android.widget.HorizontalScrollView chipScroll = new android.widget.HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = UiHelper.hBox(this);
        String[][] gDefs = {
            {"all", "সব"},
            {"science", "বিজ্ঞান"},
            {"business", "ব্যবসায়"},
            {"humanities", "মানবিক"},
            {"optional", "ঐচ্ছিক"},
            {"religion", "ধর্ম"}
        };
        for (String[] gd : gDefs) {
            final String gk = gd[0];
            TextView ch = UiKit.chip(this, tm, gd[1], gk.equals(currGroup));
            ch.setOnClickListener(v -> { currGroup = gk; UiHelper.buzz(this, 8); renderCurrentTab(); });
            chips.addView(ch);
            chips.addView(UiHelper.hSpacer(this, 8));
        }
        chipScroll.addView(chips);
        body.addView(chipScroll);
        body.addView(UiHelper.spacer(this, 14));

        JSONArray subjects = curriculumJson != null ? curriculumJson.optJSONArray("subjects") : null;

        LinearLayout searchWrap = UiHelper.hBox(this);
        searchWrap.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 99)));
        searchWrap.setClipChildren(false);
        searchWrap.setPadding(UiHelper.dp(this, 16), 0, UiHelper.dp(this, 12), 0);
        searchWrap.addView(Icons.view(this, "magnifying-glass", 15, tm.txt3));
        searchWrap.addView(UiHelper.hSpacer(this, 9));
        EditText cSearch = new EditText(this);
        cSearch.setHint("বিষয় খুঁজুন");
        cSearch.setHintTextColor(tm.txt3);
        cSearch.setTextColor(tm.txt);
        cSearch.setTextSize(14f);
        cSearch.setTypeface(Fonts.reg(this));
        cSearch.setBackgroundColor(Color.TRANSPARENT);
        cSearch.setSingleLine(true);
        cSearch.setPadding(0, UiHelper.dp(this, 13), 0, UiHelper.dp(this, 13));
        if (currQuery != null && !currQuery.isEmpty()) cSearch.setText(currQuery);
        searchWrap.addView(cSearch, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(searchWrap);
        body.addView(UiHelper.spacer(this, 14));

        LinearLayout subListBox = UiHelper.vBox(this);
        subListBox.setClipChildren(false);
        body.addView(subListBox);

        Runnable paintSubs = () -> {
            subListBox.removeAllViews();
            if (subjects == null) return;
            String q = currQuery.trim().toLowerCase();
            int shown = 0;
            for (int i = 0; i < subjects.length() && shown < 200; i++) {
                final int idx = i;
                final JSONObject s = subjects.optJSONObject(i);
                if (s == null) continue;
                if (!currGroupMatches(s)) continue;
                String sname = s.optString("subject", "");
                String cBadge = subjectClassBadge(s);
                String tagStr = s.optString("tag", "");
                if (!q.isEmpty() && !sname.toLowerCase().contains(q)
                        && !cBadge.toLowerCase().contains(q)
                        && !tagStr.toLowerCase().contains(q)) continue;
                shown++;
                JSONArray chs = s.optJSONArray("chapters");
                LinearLayout row = UiHelper.hBox(this);
                row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 18)));
                row.setClipToOutline(true);
                row.setClipChildren(false);
                int px = UiHelper.dp(this, 14);
                row.setPadding(px, UiHelper.dp(this, 13), px, UiHelper.dp(this, 13));
                row.addView(UiKit.iconTile(this, tm, "indigo", s.optString("icon", "book-open"), 19, 48));
                row.addView(UiHelper.hSpacer(this, 12));
                LinearLayout inf = UiHelper.vBox(this);
                inf.addView(UiHelper.text(this, sname, 15.5f, tm.txt, Fonts.bold(this)));
                inf.addView(UiHelper.spacer(this, 2));
                String subMeta = (cBadge.isEmpty() ? "" : cBadge + " • ")
                    + AdminModels.bn(chs != null ? chs.length() : 0) + "টি অধ্যায়"
                    + (tagStr.isEmpty() ? "" : " • " + tagStr);
                inf.addView(UiHelper.text(this, subMeta, 12, tm.txt2, Fonts.reg(this)));
                row.addView(inf, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

                TextView ed = Icons.view(this, "pencil", 15, tm.txt);
                ed.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10));
                ed.setOnClickListener(v -> { editingSubject = s; contentMode = 2; renderCurrentTab(); });
                row.addView(ed);

                TextView del = Icons.view(this, "trash", 15, tm.txt);
                del.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 4), UiHelper.dp(this, 10));
                del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("বিষয় সরান")
                    .setMessage(s.optString("subject", "") + " ও এর সব অধ্যায় সরাতে চান? পাবলিশ করার পর স্টুডেন্টরা এটি আর দেখবে না।")
                    .setPositiveButton("সরান", (dlg, w) -> {
                        try {
                            subjects.remove(idx);
                            saveCachedCurriculum();
                        } catch (Exception ignored) {}
                        toast("বিষয় সরানো হয়েছে — পাবলিশ চাপুন");
                        renderCurrentTab();
                        UiHelper.buzz(this, 8);
                    }).setNegativeButton("বাতিল", null).show());
                row.addView(del);

                UiKit.pressScale(row);
                row.setOnClickListener(v -> { editingSubject = s; contentMode = 2; renderCurrentTab(); });
                subListBox.addView(row);
                subListBox.addView(UiHelper.spacer(this, 12));
            }
            if (shown == 0) {
                LinearLayout emp = UiKit.cardBox(this, tm, 16);
                emp.addView(UiHelper.text(this, "কোনো বিষয় পাওয়া যায়নি।", 13, tm.txt2, Fonts.reg(this)));
                subListBox.addView(emp);
                subListBox.addView(UiHelper.spacer(this, 12));
            }
            if (q.isEmpty() && subjects.length() > 200) {
                subListBox.addView(UiHelper.text(this, "আরও বিষয় দেখতে উপরে নাম লিখে খুঁজুন।", 11.5f, tm.txt3, Fonts.reg(this)));
                subListBox.addView(UiHelper.spacer(this, 12));
            }
        };
        cSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { currQuery = s.toString(); paintSubs.run(); }
        });
        paintSubs.run();
        body.addView(UiHelper.spacer(this, 2));

        LinearLayout addRow = UiKit.rowCard(this, tm, "indigo", "plus",
            "নতুন বিষয় বা অধ্যায়", "যোগ করে ভেতরে অধ্যায় সাজান", null);
        addRow.setOnClickListener(v -> { UiHelper.buzz(this, 8); showAddSubjectDialog(); });
        body.addView(addRow);
        body.addView(UiHelper.spacer(this, 12));

        LinearLayout reloadRow = UiKit.rowCard(this, tm, "indigo", "arrows-rotate",
            "ফায়ারবেস থেকে রিলোড", "ক্লাউডের সর্বশেষ সিলেবাস আনুন", null);
        reloadRow.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            toast("ফায়ারবেস থেকে সিলেবাস লোড হচ্ছে...");
            api.fetchCloudCurriculum(new AdminFirebaseApi.Callback<JSONObject>() {
                @Override public void onSuccess(JSONObject obj) {
                    if (obj != null && obj.has("subjects")) {
                        curriculumJson = obj;
                        saveCachedCurriculum();
                        toast("✅ ফায়ারবেস থেকে সিলেবাস লোড হয়েছে!");
                        renderCurrentTab();
                    } else {
                        toast("ফায়ারবেসে কোনো সিলেবাস পাওয়া যায়নি");
                    }
                }
                @Override public void onError(String m) { toast(m); }
            });
        });
        body.addView(reloadRow);
        body.addView(UiHelper.spacer(this, 12));

        LinearLayout routineEntry = UiKit.rowCard(this, tm, "indigo", "calendar-day",
            "গ্লোবাল রুটিন", "ডিফল্ট ক্লাস রুটিন সম্পাদনা", "chevron");
        routineEntry.setOnClickListener(v -> {
            UiHelper.buzz(this, 8);
            contentMode = 1;
            renderCurrentTab();
        });
        body.addView(routineEntry);
        body.addView(UiHelper.spacer(this, 12));

        // Publish card
        int nextVer = appConfig.curriculumVersion + 1;
        LinearLayout pubCard = UiKit.cardBox(this, tm, 16);
        pubCard.addView(formLabel("পরের ভার্সন"));
        EditText verIn = input("", AdminModels.bn(nextVer), InputType.TYPE_CLASS_TEXT);
        pubCard.addView(verIn);
        pubCard.addView(UiHelper.spacer(this, 10));
        pubCard.addView(UiHelper.text(this,
            "পাবলিশ করলে স্টুডেন্টদের অ্যাপ অটো-ডাউনলোড করে popup দেখাবে।",
            12.5f, tm.txt2, Fonts.reg(this)));
        pubCard.addView(UiHelper.spacer(this, 14));
        LinearLayout pubBtn = UiKit.amberButtonIcon(this, tm, "নতুন সিলেবাস পাবলিশ করুন", "cloud-arrow-up");
        pubBtn.setOnClickListener(v -> {
            if (curriculumJson == null) { toast("সিলেবাস লোড হয়নি"); return; }
            int ver = nextVer;
            try {
                String parsed = toLatinDigits(verIn.getText().toString().trim());
                int p2 = Integer.parseInt(parsed.replaceAll("[^0-9]", ""));
                if (p2 > 0) ver = p2;
            } catch (Exception ignored) {}
            final int fVer = ver;
            api.publishCurriculum(curriculumJson, fVer, new AdminFirebaseApi.Callback<Boolean>() {
                @Override public void onSuccess(Boolean ok) {
                    appConfig.curriculumVersion = fVer;
                    toast("🎉 সিলেবাস v" + AdminModels.bn(fVer) + " সব ইউজারের জন্য প্রকাশিত!");
                    renderCurrentTab();
                }
                @Override public void onError(String m) { toast(m); }
            });
            UiHelper.buzz(this, 10);
        });
        pubCard.addView(pubBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 52)));
        body.addView(pubCard);
    }

    private AdminModels.RoutineData workingRoutine() {
        if (appConfig.defaultRoutine == null) {
            AdminModels.RoutineData rd = new AdminModels.RoutineData();
            rd.title = "গ্লোবাল ডিফল্ট রুটিন";
            rd.isCustom = false;
            appConfig.defaultRoutine = rd;
        }
        return appConfig.defaultRoutine;
    }

    private void renderRoutinePage(LinearLayout body) {
        AdminModels.RoutineData rd = workingRoutine();
        String[] dayShort = {"রবি", "সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র", "শনি"};

        body.addView(UiKit.screenHeader(this, tm, "গ্লোবাল রুটিন", "অন্য রুটিন না থাকলে এটি দেখাবে"));
        body.addView(UiHelper.spacer(this, 14));

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipChildren(false);
        LinearLayout dayNav = UiHelper.hBox(this);
        for (int i = 0; i < 7; i++) {
            final int day = i;
            TextView ch = UiKit.chip(this, tm, dayShort[i], day == routineDay);
            ch.setOnClickListener(v -> { routineDay = day; UiHelper.buzz(this, 8); renderCurrentTab(); });
            dayNav.addView(ch);
            if (i < 6) dayNav.addView(UiHelper.hSpacer(this, 8));
        }
        hsv.addView(dayNav);
        body.addView(hsv);
        body.addView(UiHelper.spacer(this, 14));

        List<AdminModels.RoutineItem> items = rd.days.get(routineDay);
        if (items == null) items = new ArrayList<>();
        if (items.isEmpty()) {
            LinearLayout emp = UiKit.cardBox(this, tm, 16);
            emp.addView(UiHelper.text(this, "এই দিনে কোনো ক্লাস নেই। নিচে থেকে ক্লাস যোগ করুন।",
                13, tm.txt2, Fonts.reg(this)));
            body.addView(emp);
            body.addView(UiHelper.spacer(this, 12));
        }
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            final AdminModels.RoutineItem it = items.get(i);
            if (it.isBreak) {
                LinearLayout brk = UiHelper.hBox(this);
                brk.setGravity(Gravity.CENTER);
                brk.setBackground(tm.round(tm.tileAmberBg, UiHelper.dp(this, 14)));
                brk.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 11), UiHelper.dp(this, 12), UiHelper.dp(this, 11));
                brk.addView(Icons.view(this, "mug-saucer", 13, tm.tileAmberIcon));
                brk.addView(UiHelper.hSpacer(this, 7));
                brk.addView(UiHelper.text(this, "টিফিন বিরতি (" + it.time + ")", 12.5f, tm.tileAmberIcon, Fonts.bold(this)));
                UiKit.pressScale(brk);
                brk.setOnClickListener(v -> showPeriodDialog(routineDay, idx));
                body.addView(brk);
            } else {
                LinearLayout row = UiHelper.hBox(this);
                row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 18)));
                row.setClipToOutline(true);
                row.setClipChildren(false);
                int px = UiHelper.dp(this, 14);
                row.setPadding(px, UiHelper.dp(this, 13), px, UiHelper.dp(this, 13));
                row.addView(UiKit.iconTile(this, tm, "indigo", "clock", 19, 48));
                row.addView(UiHelper.hSpacer(this, 12));
                LinearLayout col = UiHelper.vBox(this);
                col.addView(UiHelper.text(this, it.subject == null ? "" : it.subject, 15.5f, tm.txt, Fonts.bold(this)));
                col.addView(UiHelper.spacer(this, 2));
                col.addView(UiHelper.text(this, it.time == null ? "" : it.time, 12, tm.txt2, Fonts.reg(this)));
                row.addView(col, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                TextView ed = Icons.view(this, "pencil", 15, tm.txt);
                ed.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 4), UiHelper.dp(this, 10));
                ed.setOnClickListener(v -> showPeriodDialog(routineDay, idx));
                row.addView(ed);
                UiKit.pressScale(row);
                row.setOnClickListener(v -> showPeriodDialog(routineDay, idx));
                body.addView(row);
            }
            body.addView(UiHelper.spacer(this, 12));
        }

        LinearLayout addRow = UiKit.rowCard(this, tm, "indigo", "plus",
            "ক্লাস যোগ করুন", "এই দিনের জন্য", null);
        addRow.setOnClickListener(v -> { UiHelper.buzz(this, 8); showPeriodDialog(routineDay, -1); });
        body.addView(addRow);
        body.addView(UiHelper.spacer(this, 12));

        TextView resetBtn = UiHelper.text(this, "রুটিন রিসেট করুন", 14.5f, tm.rose, Fonts.bold(this));
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setBackground(tm.roundBorder(Color.TRANSPARENT,
            ThemeManager.withAlpha(tm.rose, 140), UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
        resetBtn.setClipToOutline(true);
        UiKit.pressScale(resetBtn);
        resetBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("রুটিন রিসেট করুন")
            .setMessage("গ্লোবাল ডিফল্ট রুটিন সরিয়ে দেওয়া হবে। পাবলিশ করার পর স্টুডেন্টরা ডাইনামিক/বিল্ট-ইন রুটিন দেখবে।")
            .setPositiveButton("রিসেট করুন", (dlg, w) -> {
                appConfig.defaultRoutine = null;
                toast("রুটিন রিসেট হয়েছে — পাবলিশ করুন");
                renderCurrentTab();
                UiHelper.buzz(this, 8);
            }).setNegativeButton("বাতিল", null).show());
        body.addView(resetBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 52)));
        body.addView(UiHelper.spacer(this, 10));

        body.addView(UiHelper.text(this,
            "অগ্রাধিকার: স্টুডেন্টের কাস্টম, তারপর বিষয় অনুযায়ী, শেষে এই ডিফল্ট।",
            12.5f, tm.txt2, Fonts.reg(this)));
        body.addView(UiHelper.spacer(this, 14));

        body.addView(publishBtnView());
    }

    private void showPeriodDialog(int day, int index) {
        AdminModels.RoutineData rd = workingRoutine();
        List<AdminModels.RoutineItem> items0 = rd.days.get(day);
        if (items0 == null) {
            items0 = new ArrayList<>();
            rd.days.put(day, items0);
        }
        final List<AdminModels.RoutineItem> items = items0;
        boolean existing = index >= 0 && index < items.size();
        AdminModels.RoutineItem cur = existing ? items.get(index) : null;

        LinearLayout f = UiHelper.vBox(this);
        int fp = UiHelper.dp(this, 16);
        f.setPadding(fp, fp, fp, UiHelper.dp(this, 6));
        f.addView(formLabel("সময়"));
        EditText timeIn = input("যেমন: ৯.০০–৯.৪৫", cur != null ? cur.time : "", InputType.TYPE_CLASS_TEXT);
        f.addView(timeIn);
        f.addView(UiHelper.spacer(this, 10));
        f.addView(formLabel("বিষয়"));
        EditText subjIn = input("বিষয়ের নাম", cur != null ? cur.subject : "", InputType.TYPE_CLASS_TEXT);
        f.addView(subjIn);
        f.addView(UiHelper.spacer(this, 10));
        f.addView(formLabel("শিক্ষক"));
        EditText teachIn = input("শিক্ষকের নাম (ঐচ্ছিক)", cur != null ? cur.teacher : "", InputType.TYPE_CLASS_TEXT);
        f.addView(teachIn);
        f.addView(UiHelper.spacer(this, 8));
        CheckBox breakBox = new CheckBox(this);
        breakBox.setText("টিফিন বিরতি");
        breakBox.setTextColor(tm.txt);
        breakBox.setChecked(cur != null && cur.isBreak);
        f.addView(breakBox);

        AlertDialog.Builder b = new AlertDialog.Builder(this)
            .setTitle(existing ? "ক্লাস সম্পাদনা" : "নতুন ক্লাস")
            .setView(f)
            .setPositiveButton("সেভ করুন", (dlg, w) -> {
                String time = timeIn.getText().toString().trim();
                String subj = subjIn.getText().toString().trim();
                String teach = teachIn.getText().toString().trim();
                if (time.isEmpty()) { toast("সময় লিখুন"); return; }
                if (!breakBox.isChecked() && subj.isEmpty()) { toast("বিষয় লিখুন"); return; }
                AdminModels.RoutineItem it = new AdminModels.RoutineItem(
                    time, breakBox.isChecked() ? "বিরতি" : subj,
                    teach.isEmpty() ? "—" : teach, breakBox.isChecked());
                if (existing) items.set(index, it);
                else items.add(it);
                rd.isCustom = false;
                toast("সেভ হয়েছে — পাবলিশ চাপুন");
                renderCurrentTab();
            })
            .setNegativeButton("বাতিল", null);
        if (existing) {
            b.setNeutralButton("মুছে ফেলুন", (dlg, w) -> {
                items.remove(index);
                toast("ক্লাস সরানো হয়েছে — পাবলিশ চাপুন");
                renderCurrentTab();
            });
        }
        b.show();
    }

    private void showAdminDialog(AdminModels.AdminAccount existing) {
        LinearLayout f = UiHelper.vBox(this);
        int p = UiHelper.dp(this, 16); f.setPadding(p, p, p, UiHelper.dp(this, 6));
        EditText nm = input("অ্যাডমিনের নাম", existing != null ? existing.name : "", InputType.TYPE_CLASS_TEXT);
        EditText em = input("ইমেইল", existing != null ? existing.email : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText pw = input(existing != null ? "নতুন পাসওয়ার্ড (বদলাতে চাইলে)" : "পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        f.addView(nm); f.addView(UiHelper.spacer(this, 8));
        f.addView(em); f.addView(UiHelper.spacer(this, 8));
        f.addView(pw);

        new AlertDialog.Builder(this)
            .setTitle(existing != null ? "অ্যাডমিন আপডেট করুন" : "নতুন অ্যাডমিন যুক্ত করুন")
            .setView(f)
            .setPositiveButton("সেভ করুন", (dlg, w) -> {
                String name = nm.getText().toString().trim();
                String email = em.getText().toString().trim().toLowerCase();
                String pass = pw.getText().toString();
                if (email.isEmpty()) { toast("ইমেইল লিখুন"); return; }
                if (existing == null && pass.length() < 6) { toast("কমপক্ষে ৬ অক্ষরের পাসওয়ার্ড দিন"); return; }
                if (!pass.isEmpty() && pass.length() < 6) { toast("কমপক্ষে ৬ অক্ষরের পাসওয়ার্ড দিন"); return; }

                AdminModels.AdminAccount acc = new AdminModels.AdminAccount();
                acc.key = AdminModels.sanitizeKey(email);
                acc.name = name.isEmpty() ? "Admin" : name;
                acc.email = email;
                acc.role = existing != null ? existing.role : "admin";
                acc.createdAt = existing != null ? existing.createdAt : System.currentTimeMillis();
                acc.passwordHash = !pass.isEmpty() ? AdminFirebaseApi.sha256(pass) : (existing != null ? existing.passwordHash : "");

                api.upsertAdmin(acc, existing != null ? existing.key : null, new AdminFirebaseApi.Callback<Boolean>() {
                    @Override public void onSuccess(Boolean ok) { toast("অ্যাডমিন সেভ হয়েছে!"); paintChrome(); refreshCloudData(); }
                    @Override public void onError(String m) { toast(m); paintChrome(); refreshCloudData(); }
                });
            })
            .setNegativeButton("বাতিল", null)
            .show();
    }

    private static final String[][] CLASS_OPTIONS = {
        {"c6", "ষষ্ঠ শ্রেণি (Class 6)"},
        {"c7", "সপ্তম শ্রেণি (Class 7)"},
        {"c8", "অষ্টম শ্রেণি (Class 8)"},
        {"ssc", "নবম-দশম (SSC)"},
        {"hsc", "একাদশ-দ্বাদশ (HSC)"}
    };
    private static final String[][] GROUP_OPTIONS = {
        {"common", "আবশ্যিক (সব বিভাগ)"},
        {"science", "বিজ্ঞান (Science)"},
        {"humanities", "মানবিক (Humanities)"},
        {"business", "ব্যবসায় শিক্ষা (Business)"},
        {"optional", "ঐচ্ছিক / ৪র্থ বিষয়"},
        {"religion", "ধর্ম শিক্ষা"}
    };
    private static final String[][] TAG_OPTIONS = {
        {"", "কোনোটি নয়"},
        {"ঐচ্ছিক", "ঐচ্ছিক"},
        {"ঐচ্ছিক / ৪র্থ", "ঐচ্ছিক / ৪র্থ"},
        {"সহায়ক", "সহায়ক"},
        {"দ্রুতপঠন", "দ্রুতপঠন"},
        {"বিশেষ ঐচ্ছিক", "বিশেষ ঐচ্ছিক"}
    };
    private static final String[][] ICON_OPTIONS = {
        {"book-open", "বই (সাধারণ)"},
        {"book", "পাঠ্যবই"},
        {"feather", "সাহিত্য / ব্যাকরণ"},
        {"globe", "ইংরেজি / ভূগোল"},
        {"pen-nib", "লেখা / কম্পোজিশন"},
        {"atom", "পদার্থবিজ্ঞান"},
        {"flask", "রসায়ন"},
        {"seedling", "জীববিজ্ঞান"},
        {"square-root-variable", "গণিত"},
        {"microchip", "আইসিটি / প্রযুক্তি"},
        {"wheat-awn", "কৃষিশিক্ষা"},
        {"chart-line", "অর্থনীতি"},
        {"chart-column", "পরিসংখ্যান"},
        {"coins", "হিসাব / ফিন্যান্স"},
        {"briefcase", "ব্যবসায় / ক্যারিয়ার"},
        {"brain", "মনোবিজ্ঞান"},
        {"people-group", "সমাজকর্ম / সমাজবিজ্ঞান"},
        {"house", "গার্হস্থ্যবিজ্ঞান"},
        {"heart-pulse", "শারীরিক শিক্ষা / স্বাস্থ্য"},
        {"palette", "চারু ও কারুকলা"},
        {"music", "সংগীত"},
        {"scroll", "সংস্কৃত / পালি / ইতিহাস"},
        {"mosque", "ইসলামের ইতিহাস"},
        {"moon", "ইসলাম শিক্ষা"},
        {"om", "হিন্দুধর্ম শিক্ষা"},
        {"dharmachakra", "বৌদ্ধধর্ম শিক্ষা"},
        {"cross", "খ্রিষ্টধর্ম শিক্ষা"},
        {"child", "শিশুর বিকাশ"},
        {"utensils", "খাদ্য ও পুষ্টি"},
        {"compass-drafting", "প্রকৌশল অঙ্কন"}
    };

    private String lookupLabel(String[][] opts, String key, String fallback) {
        for (String[] o : opts) if (o[0].equals(key)) return o[1];
        return fallback;
    }

    private LinearLayout dropdownField(String labelText, String displayText, String iconName, Runnable onClick) {
        LinearLayout row = UiHelper.hBox(this);
        row.setBackground(tm.roundBorder(tm.surface2, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 12)));
        row.setPadding(UiHelper.dp(this, 13), UiHelper.dp(this, 11), UiHelper.dp(this, 12), UiHelper.dp(this, 11));
        if (iconName != null && !iconName.isEmpty()) {
            row.addView(Icons.view(this, iconName, 14, tm.brand), UiHelper.lp(UiHelper.dp(this, 22), LinearLayout.LayoutParams.WRAP_CONTENT));
            row.addView(UiHelper.hSpacer(this, 8));
        }
        TextView tv = UiHelper.text(this, displayText, 13.5f, tm.txt, Fonts.semi(this));
        row.addView(tv, UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(Icons.view(this, "chevron-down", 12, tm.txt3));
        row.setOnClickListener(v -> { UiHelper.buzz(this, 6); onClick.run(); });
        row.setTag(tv);
        return row;
    }

    private void pickOption(String title, String[][] opts, String currentKey, java.util.function.Consumer<String[]> onPicked) {
        String[] labels = new String[opts.length];
        int checked = 0;
        for (int i = 0; i < opts.length; i++) {
            labels[i] = opts[i][1];
            if (opts[i][0].equals(currentKey)) checked = i;
        }
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(labels, checked, (dlg, which) -> {
                dlg.dismiss();
                onPicked.accept(opts[which]);
            })
            .setNegativeButton("বাতিল", null)
            .show();
    }

    private void showAddSubjectDialog() {
        if (curriculumJson == null) {
            try {
                curriculumJson = new JSONObject();
                curriculumJson.put("version", Math.max(1, appConfig.curriculumVersion));
                curriculumJson.put("subjects", new JSONArray());
            } catch (Exception ignored) {}
        }
        final String[] selCls = { "hsc" };
        final String[] selGrp = { "optional" };
        final String[] selTag = { "ঐচ্ছিক" };
        final String[] selIcon = { "book-open" };

        ScrollView sv = new ScrollView(this);
        LinearLayout f = UiHelper.vBox(this);
        int p = UiHelper.dp(this, 16); f.setPadding(p, p, p, UiHelper.dp(this, 8));
        sv.addView(f);

        EditText nameIn = input("বিষয়ের নাম (বাংলায়)*", "", InputType.TYPE_CLASS_TEXT);
        f.addView(formLabel("বিষয়ের নাম *"));
        f.addView(nameIn);
        f.addView(UiHelper.spacer(this, 10));

        f.addView(formLabel("শ্রেণি নির্বাচন করুন"));
        LinearLayout clsDd = dropdownField("শ্রেণি", lookupLabel(CLASS_OPTIONS, selCls[0], selCls[0]), "graduation-cap", () -> {});
        clsDd.setOnClickListener(v -> pickOption("শ্রেণি নির্বাচন করুন", CLASS_OPTIONS, selCls[0], picked -> {
            selCls[0] = picked[0];
            ((TextView) clsDd.getTag()).setText(picked[1]);
        }));
        f.addView(clsDd);
        f.addView(UiHelper.spacer(this, 10));

        f.addView(formLabel("গ্রুপ নির্বাচন করুন"));
        LinearLayout grpDd = dropdownField("গ্রুপ", lookupLabel(GROUP_OPTIONS, selGrp[0], selGrp[0]), "layer-group", () -> {});
        grpDd.setOnClickListener(v -> pickOption("গ্রুপ নির্বাচন করুন", GROUP_OPTIONS, selGrp[0], picked -> {
            selGrp[0] = picked[0];
            ((TextView) grpDd.getTag()).setText(picked[1]);
        }));
        f.addView(grpDd);
        f.addView(UiHelper.spacer(this, 10));

        f.addView(formLabel("ট্যাগ (ঐচ্ছিক)"));
        LinearLayout tagDd = dropdownField("ট্যাগ", lookupLabel(TAG_OPTIONS, selTag[0], "কোনোটি নয়"), "tag", () -> {});
        tagDd.setOnClickListener(v -> pickOption("ট্যাগ নির্বাচন করুন", TAG_OPTIONS, selTag[0], picked -> {
            selTag[0] = picked[0];
            ((TextView) tagDd.getTag()).setText(picked[1]);
        }));
        f.addView(tagDd);
        f.addView(UiHelper.spacer(this, 10));

        f.addView(formLabel("আইকন নির্বাচন করুন"));
        LinearLayout icoDd = dropdownField("আইকন", lookupLabel(ICON_OPTIONS, selIcon[0], selIcon[0]), selIcon[0], () -> {});
        icoDd.setOnClickListener(v -> pickOption("আইকন নির্বাচন করুন", ICON_OPTIONS, selIcon[0], picked -> {
            selIcon[0] = picked[0];
            ((TextView) icoDd.getTag()).setText(picked[1]);
            if (icoDd.getChildAt(0) instanceof TextView) {
                ((TextView) icoDd.getChildAt(0)).setText(Icons.s(picked[0]));
            }
        }));
        f.addView(icoDd);

        new AlertDialog.Builder(this)
            .setTitle("নতুন বিষয় যোগ করুন")
            .setView(sv)
            .setPositiveButton("তৈরি করুন ও অধ্যায় যোগ করুন", (dlg, w) -> {
                try {
                    String sname = nameIn.getText().toString().trim();
                    if (sname.isEmpty()) { toast("বিষয়ের নাম লিখুন"); return; }
                    String sid = "custom_" + (System.currentTimeMillis() / 1000);
                    JSONObject ns = new JSONObject();
                    ns.put("id", sid);
                    ns.put("subject", sname);
                    ns.put("icon", selIcon[0]);
                    ns.put("group", selGrp[0]);
                    ns.put("religion", JSONObject.NULL);
                    ns.put("tag", selTag[0]);
                    ns.put("defaultOn", false);
                    JSONArray cl = new JSONArray(); cl.put(selCls[0]);
                    ns.put("classes", cl);
                    ns.put("chapters", new JSONArray());
                    curriculumJson.getJSONArray("subjects").put(ns);
                    saveCachedCurriculum();
                    toast("নতুন বিষয় তৈরি হয়েছে — এখন অধ্যায় যোগ করুন!");
                    editingSubject = ns;
                    contentMode = 2;
                    renderCurrentTab();
                } catch (Exception e) { toast(e.getMessage()); }
            }).setNegativeButton("বাতিল", null).show();
    }

    private void renderSubjectEditorPage(LinearLayout body, final JSONObject subj) {
        LinearLayout backRow = UiHelper.hBox(this);
        TextView backBtn = Icons.view(this, "arrow-left", 15, tm.txt);
        backBtn.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 8), UiHelper.dp(this, 12), UiHelper.dp(this, 8));
        backRow.addView(backBtn);
        backRow.addView(UiHelper.text(this, "সিলেবাস তালিকায় ফিরুন", 13.5f, tm.txt2, Fonts.semi(this)));
        backRow.setOnClickListener(v -> { editingSubject = null; contentMode = 0; renderCurrentTab(); });
        body.addView(backRow);
        body.addView(UiHelper.spacer(this, 10));

        body.addView(UiKit.screenHeader(this, tm,
            subj.optString("subject", "বিষয় সম্পাদনা"),
            subjectClassBadge(subj) + " • " + lookupLabel(GROUP_OPTIONS, subj.optString("group", "optional"), subj.optString("group", ""))));
        body.addView(UiHelper.spacer(this, 14));

        // 1. Editable Metadata Card with Dropdown Selectors
        LinearLayout metaCard = UiKit.cardBox(this, tm, 16);
        metaCard.addView(formLabel("বিষয়ের নাম"));
        EditText nameIn = input("", subj.optString("subject", ""), InputType.TYPE_CLASS_TEXT);
        metaCard.addView(nameIn);
        metaCard.addView(UiHelper.spacer(this, 10));

        JSONArray clsArr = subj.optJSONArray("classes");
        final String[] selCls = { (clsArr != null && clsArr.length() > 0) ? clsArr.optString(0, "hsc") : "hsc" };
        final String[] selGrp = { subj.optString("group", "optional") };
        final String[] selTag = { subj.optString("tag", "") };
        final String[] selIcon = { subj.optString("icon", "book-open") };

        metaCard.addView(formLabel("শ্রেণি"));
        LinearLayout clsDd = dropdownField("শ্রেণি", lookupLabel(CLASS_OPTIONS, selCls[0], selCls[0]), "graduation-cap", () -> {});
        clsDd.setOnClickListener(v -> pickOption("শ্রেণি নির্বাচন করুন", CLASS_OPTIONS, selCls[0], picked -> {
            selCls[0] = picked[0];
            ((TextView) clsDd.getTag()).setText(picked[1]);
        }));
        metaCard.addView(clsDd);
        metaCard.addView(UiHelper.spacer(this, 10));

        metaCard.addView(formLabel("গ্রুপ"));
        LinearLayout grpDd = dropdownField("গ্রুপ", lookupLabel(GROUP_OPTIONS, selGrp[0], selGrp[0]), "layer-group", () -> {});
        grpDd.setOnClickListener(v -> pickOption("গ্রুপ নির্বাচন করুন", GROUP_OPTIONS, selGrp[0], picked -> {
            selGrp[0] = picked[0];
            ((TextView) grpDd.getTag()).setText(picked[1]);
        }));
        metaCard.addView(grpDd);
        metaCard.addView(UiHelper.spacer(this, 10));

        metaCard.addView(formLabel("ট্যাগ"));
        LinearLayout tagDd = dropdownField("ট্যাগ", lookupLabel(TAG_OPTIONS, selTag[0], "কোনোটি নয়"), "tag", () -> {});
        tagDd.setOnClickListener(v -> pickOption("ট্যাগ নির্বাচন করুন", TAG_OPTIONS, selTag[0], picked -> {
            selTag[0] = picked[0];
            ((TextView) tagDd.getTag()).setText(picked[1]);
        }));
        metaCard.addView(tagDd);
        metaCard.addView(UiHelper.spacer(this, 10));

        metaCard.addView(formLabel("আইকন"));
        LinearLayout icoDd = dropdownField("আইকন", lookupLabel(ICON_OPTIONS, selIcon[0], selIcon[0]), selIcon[0], () -> {});
        icoDd.setOnClickListener(v -> pickOption("আইকন নির্বাচন করুন", ICON_OPTIONS, selIcon[0], picked -> {
            selIcon[0] = picked[0];
            ((TextView) icoDd.getTag()).setText(picked[1]);
            if (icoDd.getChildAt(0) instanceof TextView) {
                ((TextView) icoDd.getChildAt(0)).setText(Icons.s(picked[0]));
            }
        }));
        metaCard.addView(icoDd);
        metaCard.addView(UiHelper.spacer(this, 14));

        LinearLayout saveMetaBtn = actionBtn("floppy-disk", "তথ্য আপডেট করুন", Color.WHITE, tm.brand, tm.brand, () -> {
            try {
                String nm = nameIn.getText().toString().trim();
                if (nm.isEmpty()) { toast("বিষয়ের নাম খালি রাখা যাবে না"); return; }
                subj.put("subject", nm);
                JSONArray newCl = new JSONArray();
                newCl.put(selCls[0]);
                subj.put("classes", newCl);
                subj.put("group", selGrp[0]);
                subj.put("tag", selTag[0]);
                subj.put("icon", selIcon[0]);
                saveCachedCurriculum();
                toast("✅ বিষয়ের তথ্য আপডেট হয়েছে! ক্লাউডে সেভ করতে নিচের পাবলিশ বাটন চাপুন।");
                renderCurrentTab();
            } catch (Exception e) { toast(e.getMessage()); }
        });
        metaCard.addView(saveMetaBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 46)));
        body.addView(metaCard);
        body.addView(UiHelper.spacer(this, 14));

        // 2. Chapters Section
        JSONArray chs = subj.optJSONArray("chapters");
        if (chs == null) {
            chs = new JSONArray();
            try { subj.put("chapters", chs); } catch (Exception ignored) {}
        }
        final JSONArray fChs = chs;

        body.addView(UiHelper.text(this,
            "অধ্যায়সমূহ (" + AdminModels.bn(fChs.length()) + "টি)",
            14.5f, tm.txt, Fonts.bold(this)));
        body.addView(UiHelper.spacer(this, 10));

        LinearLayout addChBtn = UiKit.rowCard(this, tm, "indigo", "plus",
            "নতুন অধ্যায় যোগ করুন", "ট্যাপ করে নতুন অধ্যায়ের নাম লিখুন", null);
        addChBtn.setOnClickListener(v -> {
            String prefill = "অধ্যায় " + AdminModels.bn(fChs.length() + 1) + " : ";
            EditText et = input("অধ্যায়ের নাম লিখুন", prefill, InputType.TYPE_CLASS_TEXT);
            et.setSelection(prefill.length());
            new AlertDialog.Builder(this).setTitle("নতুন অধ্যায় যোগ করুন").setView(et)
                .setPositiveButton("যোগ করুন", (d2, w2) -> {
                    String cname = et.getText().toString().trim();
                    if (cname.isEmpty()) return;
                    try {
                        JSONObject ch = new JSONObject();
                        ch.put("id", subj.optString("id") + "_" + (System.currentTimeMillis() % 100000) + "_" + (fChs.length() + 1));
                        ch.put("name", cname);
                        fChs.put(ch);
                        subj.put("chapters", fChs);
                        saveCachedCurriculum();
                        toast("✅ অধ্যায় যোগ হয়েছে!");
                        renderCurrentTab();
                    } catch (Exception ignored) {}
                }).setNegativeButton("বাতিল", null).show();
        });
        body.addView(addChBtn);
        body.addView(UiHelper.spacer(this, 10));

        if (fChs.length() == 0) {
            LinearLayout emp = UiKit.cardBox(this, tm, 16);
            emp.addView(UiHelper.text(this, "এই বিষয়ে এখনো কোনো অধ্যায় নেই। উপরের বাটন চেপে অধ্যায় যোগ করুন।",
                12.5f, tm.txt2, Fonts.reg(this)));
            body.addView(emp);
            body.addView(UiHelper.spacer(this, 12));
        } else {
            for (int i = 0; i < fChs.length(); i++) {
                final int idx = i;
                final JSONObject cObj = fChs.optJSONObject(i);
                if (cObj == null) continue;
                LinearLayout row = UiHelper.hBox(this);
                row.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 14)));
                row.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 11), UiHelper.dp(this, 10), UiHelper.dp(this, 11));

                TextView num = UiHelper.text(this, AdminModels.bn(i + 1), 12, tm.brand, Fonts.bold(this));
                num.setGravity(Gravity.CENTER);
                num.setBackground(tm.round(tm.brandSoft, UiHelper.dp(this, 8)));
                row.addView(num, UiHelper.lp(UiHelper.dp(this, 28), UiHelper.dp(this, 28)));
                row.addView(UiHelper.hSpacer(this, 10));

                row.addView(UiHelper.text(this, cObj.optString("name", ""), 13.5f, tm.txt, Fonts.semi(this)),
                    UiHelper.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

                Runnable openEdit = () -> {
                    EditText et = input("অধ্যায়ের নাম", cObj.optString("name", ""), InputType.TYPE_CLASS_TEXT);
                    new AlertDialog.Builder(this).setTitle("অধ্যায় সম্পাদনা").setView(et)
                        .setPositiveButton("আপডেট", (d2, w2) -> {
                            String nv = et.getText().toString().trim();
                            if (nv.isEmpty()) return;
                            try {
                                cObj.put("name", nv);
                                saveCachedCurriculum();
                                toast("✅ অধ্যায় আপডেট হয়েছে!");
                                renderCurrentTab();
                            } catch (Exception ignored) {}
                        }).setNegativeButton("বাতিল", null).show();
                };

                row.setOnClickListener(v -> openEdit.run());

                TextView ed = Icons.view(this, "pencil", 14, tm.txt2);
                ed.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 8), UiHelper.dp(this, 8), UiHelper.dp(this, 8));
                ed.setOnClickListener(v -> openEdit.run());
                row.addView(ed);

                TextView del = Icons.view(this, "trash", 14, tm.txt2);
                del.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 8), UiHelper.dp(this, 6), UiHelper.dp(this, 8));
                del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("অধ্যায় মুছে ফেলুন")
                    .setMessage("“" + cObj.optString("name", "") + "” বাদ দিতে চান?")
                    .setPositiveButton("মুছুন", (d2, w2) -> {
                        fChs.remove(idx);
                        saveCachedCurriculum();
                        toast("অধ্যায় বাদ দেওয়া হয়েছে");
                        renderCurrentTab();
                    }).setNegativeButton("বাতিল", null).show());
                row.addView(del);

                body.addView(row);
                body.addView(UiHelper.spacer(this, 8));
            }
        }

        body.addView(UiHelper.spacer(this, 10));
        // 3. Direct Publish to Firebase
        final int nextVer = appConfig.curriculumVersion + 1;
        LinearLayout pubBtn = UiKit.amberButtonIcon(this, tm,
            "ফায়ারবেসে সেভ ও পাবলিশ (v" + AdminModels.bn(nextVer) + ")", "cloud-arrow-up");
        pubBtn.setOnClickListener(v -> {
            if (curriculumJson == null) return;
            try { curriculumJson.put("version", nextVer); } catch (Exception ignored) {}
            saveCachedCurriculum();
            api.publishCurriculum(curriculumJson, nextVer, new AdminFirebaseApi.Callback<Boolean>() {
                @Override public void onSuccess(Boolean ok) {
                    appConfig.curriculumVersion = nextVer;
                    toast("🎉 ফায়ারবেসে সিলেবাস v" + AdminModels.bn(nextVer) + " সেভ ও পাবলিশ হয়েছে!");
                    renderCurrentTab();
                }
                @Override public void onError(String m) { toast(m); }
            });
            UiHelper.buzz(this, 10);
        });
        body.addView(pubBtn, UiHelper.lp(LinearLayout.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 52)));
    }

    @Override
    public void onBackPressed() {
        if (currentTab == 1 && userMode == 1) {
            userMode = 0;
            detailUser = null;
            renderCurrentTab();
            return;
        }
        if (currentTab == 2 && (contentMode == 1 || contentMode == 2)) {
            editingSubject = null;
            contentMode = 0;
            renderCurrentTab();
            return;
        }
        if (currentTab == 3 && controlMode != 0) {
            captureAllControlFields();
            stopRoomPoll();
            controlMode = 0;
            renderCurrentTab();
            return;
        }
        if (currentTab != 0) {
            captureAllControlFields();
            stopRoomPoll();
            currentTab = 0;
            userMode = 0;
            contentMode = 0;
            controlMode = 0;
            paintChrome();
            renderCurrentTab();
            return;
        }
        if (System.currentTimeMillis() - lastBackMs < 2000) {
            super.onBackPressed();
        } else {
            lastBackMs = System.currentTimeMillis();
            toast("অ্যাপ বন্ধ করতে আবার ব্যাক চাপুন");
        }
    }

    // =========================================================================
    // UI HELPERS
    // =========================================================================
    private LinearLayout actionBtn(String icon, String lbl, int fg, int bg, int border, Runnable onClick) {
        LinearLayout b = UiHelper.hBox(this);
        b.setGravity(Gravity.CENTER);
        b.setBackground(tm.roundBorder(bg, border, UiHelper.dp(this, 1), UiHelper.dp(this, 10)));
        b.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
        b.addView(Icons.view(this, icon, 12.5f, fg));
        b.addView(UiHelper.hSpacer(this, 7));
        b.addView(UiHelper.text(this, lbl, 12.2f, fg, Fonts.bold(this)));
        b.setOnClickListener(v -> { UiHelper.buzz(this, 8); onClick.run(); });
        return b;
    }

    private Switch makeSwitch(String label, boolean checked) {
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setChecked(checked);
        sw.setTextColor(tm.txt);
        sw.setTypeface(Fonts.semi(this));
        sw.setTextSize(12.5f);
        sw.setPadding(0, UiHelper.dp(this, 4), 0, UiHelper.dp(this, 4));
        return sw;
    }

    private EditText input(String hint, String val, int type) {
        EditText et = new EditText(this);
        et.setHint(hint); et.setHintTextColor(tm.txt3);
        if (val != null) et.setText(val);
        et.setTextColor(tm.txt); et.setTextSize(12.8f);
        et.setTypeface(Fonts.reg(this)); et.setIncludeFontPadding(true);
        et.setSingleLine(true); et.setInputType(type);
        et.setBackground(tm.roundBorder(tm.surface, tm.line, UiHelper.dp(this, 1), UiHelper.dp(this, 12)));
        et.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
        return et;
    }

    private void toast(String msg) {
        main.post(() -> {
            if (toastBanner == null || toastText == null) return;
            toastText.setText(msg);
            toastBanner.setVisibility(View.VISIBLE);
            toastBanner.setAlpha(0f);
            toastBanner.animate().alpha(1f).setDuration(180).start();
            if (hideToast != null) main.removeCallbacks(hideToast);
            hideToast = () -> toastBanner.animate().alpha(0f).setDuration(200)
                .withEndAction(() -> toastBanner.setVisibility(View.GONE)).start();
            main.postDelayed(hideToast, 2600);
        });
    }
}
