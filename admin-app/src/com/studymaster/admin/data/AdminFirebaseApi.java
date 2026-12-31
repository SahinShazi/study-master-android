package com.studymaster.admin.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Comparator;
import java.util.Collections;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Firebase RTDB Admin REST API + Built-in Multi-Admin Auth Engine.
 * Default super-admin is loaded securely from Secrets (generated from gitignored secrets.env).
 */
public class AdminFirebaseApi {
    public static final String RTDB_URL = Secrets.FIREBASE_RTDB_URL;
    private static final String PREFS = "sm_admin_prefs";
    private static final String KEY_THEME = "admin_theme";
    private static final String KEY_SESSION_EMAIL = "session_email";
    private static final String KEY_SESSION_KEY = "session_key";
    private static final String KEY_SESSION_NAME = "session_name";
    private static final String KEY_SESSION_ROLE = "session_role";
    private static final String KEY_ADMINS_CACHE = "admins_cache_json";

    public static final String DEFAULT_ADMIN_EMAIL = Secrets.DEFAULT_ADMIN_EMAIL;
    private static final String DEFAULT_ADMIN_PASS_HASH = sha256(Secrets.DEFAULT_ADMIN_PASSWORD);

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(String message);
    }

    private final Context ctx;
    private final SharedPreferences prefs;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public AdminFirebaseApi(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.prefs = this.ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        ensureLocalDefaultAdmin();
    }

    public String getTheme() {
        return "light".equals(prefs.getString(KEY_THEME, "dark")) ? "light" : "dark";
    }
    public void setTheme(String t) { prefs.edit().putString(KEY_THEME, t).apply(); }

    public boolean isLoggedIn() {
        String em = prefs.getString(KEY_SESSION_EMAIL, "");
        return em != null && !em.isEmpty();
    }
    public String getSessionEmail() { return prefs.getString(KEY_SESSION_EMAIL, ""); }
    public String getSessionKey() { return prefs.getString(KEY_SESSION_KEY, ""); }
    public String getSessionName() { return prefs.getString(KEY_SESSION_NAME, "Admin"); }
    public String getSessionRole() { return prefs.getString(KEY_SESSION_ROLE, "super"); }

    public void logout() {
        prefs.edit()
            .remove(KEY_SESSION_EMAIL)
            .remove(KEY_SESSION_KEY)
            .remove(KEY_SESSION_NAME)
            .remove(KEY_SESSION_ROLE)
            .apply();
    }

    private void saveSession(AdminModels.AdminAccount a) {
        prefs.edit()
            .putString(KEY_SESSION_EMAIL, a.email)
            .putString(KEY_SESSION_KEY, a.key)
            .putString(KEY_SESSION_NAME, a.name)
            .putString(KEY_SESSION_ROLE, a.role)
            .apply();
    }

    public static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(("SM_ADMIN_SALT::" + (input == null ? "" : input)).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : dig) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private void ensureLocalDefaultAdmin() {
        if (prefs.getString(KEY_ADMINS_CACHE, "").isEmpty()) {
            try {
                AdminModels.AdminAccount def = new AdminModels.AdminAccount();
                def.key = AdminModels.sanitizeKey(DEFAULT_ADMIN_EMAIL);
                def.name = "শাহিন শাজী";
                def.email = DEFAULT_ADMIN_EMAIL;
                def.passwordHash = DEFAULT_ADMIN_PASS_HASH;
                def.role = "super";
                def.createdAt = System.currentTimeMillis();
                JSONObject o = new JSONObject();
                o.put(def.key, def.toJson());
                prefs.edit().putString(KEY_ADMINS_CACHE, o.toString()).apply();
            } catch (Exception ignored) {}
        }
    }

    private List<AdminModels.AdminAccount> readCachedAdmins() {
        List<AdminModels.AdminAccount> out = new ArrayList<>();
        try {
            JSONObject o = new JSONObject(prefs.getString(KEY_ADMINS_CACHE, "{}"));
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONObject ao = o.optJSONObject(k);
                if (ao != null) out.add(AdminModels.AdminAccount.fromJson(k, ao));
            }
        } catch (Exception ignored) {}
        return out;
    }

    private void saveCachedAdmins(List<AdminModels.AdminAccount> list) {
        try {
            JSONObject o = new JSONObject();
            for (AdminModels.AdminAccount a : list) o.put(a.key, a.toJson());
            prefs.edit().putString(KEY_ADMINS_CACHE, o.toString()).apply();
        } catch (Exception ignored) {}
    }

    /**
     * Authenticates against Firebase `/admin_accounts` (synced) with local cache fallback.
     * Automatically seeds default super-admin on Firebase if `/admin_accounts` is empty.
     */
    public void loginAdmin(String emailRaw, String passRaw, Callback<AdminModels.AdminAccount> cb) {
        final String email = emailRaw == null ? "" : emailRaw.trim().toLowerCase();
        final String hash = sha256(passRaw);
        executor.execute(() -> {
            List<AdminModels.AdminAccount> admins = null;
            try {
                String raw = httpRaw("GET", RTDB_URL + "/admin_accounts.json", null);
                if (raw != null && !raw.trim().isEmpty() && !"null".equals(raw.trim())) {
                    JSONObject o = new JSONObject(raw);
                    admins = new ArrayList<>();
                    Iterator<String> it = o.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        JSONObject ao = o.optJSONObject(k);
                        if (ao != null) admins.add(AdminModels.AdminAccount.fromJson(k, ao));
                    }
                    if (!admins.isEmpty()) saveCachedAdmins(admins);
                } else {
                    // Seed default admin into Firebase `/admin_accounts`
                    List<AdminModels.AdminAccount> seed = readCachedAdmins();
                    if (!seed.isEmpty()) {
                        AdminModels.AdminAccount first = seed.get(0);
                        httpRaw("PUT", RTDB_URL + "/admin_accounts/" + first.key + ".json", first.toJson().toString());
                    }
                    admins = seed;
                }
            } catch (Exception e) {
                admins = readCachedAdmins();
            }

            if (admins == null || admins.isEmpty()) {
                admins = readCachedAdmins();
            }

            for (AdminModels.AdminAccount a : admins) {
                if (a.email.equalsIgnoreCase(email) && a.passwordHash.equals(hash)) {
                    saveSession(a);
                    postOk(cb, a);
                    return;
                }
            }
            postErr(cb, "ভুল অ্যাডমিন ইমেইল বা পাসওয়ার্ড!");
        });
    }

    public void fetchAdmins(Callback<List<AdminModels.AdminAccount>> cb) {
        executor.execute(() -> {
            try {
                String raw = httpRaw("GET", RTDB_URL + "/admin_accounts.json", null);
                List<AdminModels.AdminAccount> list = new ArrayList<>();
                if (raw != null && !raw.trim().isEmpty() && !"null".equals(raw.trim())) {
                    JSONObject o = new JSONObject(raw);
                    Iterator<String> it = o.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        JSONObject ao = o.optJSONObject(k);
                        if (ao != null) list.add(AdminModels.AdminAccount.fromJson(k, ao));
                    }
                    saveCachedAdmins(list);
                    postOk(cb, list);
                    return;
                }
                postOk(cb, readCachedAdmins());
            } catch (Exception e) {
                postOk(cb, readCachedAdmins());
            }
        });
    }

    public void upsertAdmin(AdminModels.AdminAccount acc, String oldKeyToDelete, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                if (oldKeyToDelete != null && !oldKeyToDelete.isEmpty() && !oldKeyToDelete.equals(acc.key)) {
                    try { httpRaw("DELETE", RTDB_URL + "/admin_accounts/" + oldKeyToDelete + ".json", null); }
                    catch (Exception ignored) {}
                }
                httpRaw("PUT", RTDB_URL + "/admin_accounts/" + acc.key + ".json", acc.toJson().toString());
                // Refresh local cache
                List<AdminModels.AdminAccount> cache = readCachedAdmins();
                cache.removeIf(a -> a.key.equals(acc.key) || (oldKeyToDelete != null && a.key.equals(oldKeyToDelete)));
                cache.add(acc);
                saveCachedAdmins(cache);
                if (oldKeyToDelete != null && oldKeyToDelete.equals(getSessionKey())) {
                    saveSession(acc);
                }
                postOk(cb, true);
            } catch (Exception e) {
                // Still save locally so offline edit isn't lost
                List<AdminModels.AdminAccount> cache = readCachedAdmins();
                cache.removeIf(a -> a.key.equals(acc.key) || (oldKeyToDelete != null && a.key.equals(oldKeyToDelete)));
                cache.add(acc);
                saveCachedAdmins(cache);
                if (oldKeyToDelete != null && oldKeyToDelete.equals(getSessionKey())) saveSession(acc);
                postErr(cb, "লোকালি সেভ হয়েছে, তবে Firebase-এ আপডেট ব্যর্থ: " + e.getMessage());
            }
        });
    }

    public void deleteAdmin(String key, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                httpRaw("DELETE", RTDB_URL + "/admin_accounts/" + key + ".json", null);
                List<AdminModels.AdminAccount> cache = readCachedAdmins();
                cache.removeIf(a -> a.key.equals(key));
                saveCachedAdmins(cache);
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, "ডিলিট ব্যর্থ: " + e.getMessage());
            }
        });
    }

    // ---------- USERS ----------
    public void fetchAllUsers(Callback<List<AdminModels.UserRecord>> cb) {
        executor.execute(() -> {
            try {
                String raw = httpRaw("GET", RTDB_URL + "/users.json", null);
                List<AdminModels.UserRecord> out = new ArrayList<>();
                if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
                    postOk(cb, out);
                    return;
                }
                String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
                JSONObject root = new JSONObject(raw);
                Iterator<String> it = root.keys();
                while (it.hasNext()) {
                    String uid = it.next();
                    JSONObject uo = root.optJSONObject(uid);
                    if (uo == null) continue;
                    AdminModels.UserRecord ur = new AdminModels.UserRecord();
                    ur.uid = uid;

                    JSONObject prof = uo.optJSONObject("profile");
                    if (prof != null) {
                        ur.rawProfile = prof;
                        ur.fullName = prof.optString("fullName", "নাম নেই");
                        ur.email = prof.optString("email", "");
                        ur.college = prof.optString("college", "");
                        ur.roll = prof.optString("roll", "—");
                        ur.reg = prof.optString("reg", "—");
                        ur.batch = prof.optString("batch", "");
                        ur.photoUrl = prof.optString("photoUrl", "");
                    }

                    JSONObject data = uo.optJSONObject("data");
                    if (data != null) {
                        ur.rawData = data;
                        ur.streak = data.optInt("streak", 0);
                        ur.targetDate = data.optString("targetDate", "");
                        ur.lastRev = data.optLong("rev", 0L);

                        JSONObject pr = data.optJSONObject("progress");
                        if (pr != null) {
                            Iterator<String> pi = pr.keys();
                            while (pi.hasNext()) {
                                JSONObject cp = pr.optJSONObject(pi.next());
                                if (cp == null) continue;
                                int s = 0;
                                if (cp.optBoolean("theory")) s++;
                                if (cp.optBoolean("notes")) s++;
                                if (cp.optBoolean("cq")) s++;
                                if (cp.optBoolean("mcq")) s++;
                                if (cp.optBoolean("rev1")) s++;
                                if (cp.optBoolean("rev2")) s++;
                                if (s > 0) ur.completedChapters++;
                                ur.completedSteps += s;
                            }
                        }
                        JSONObject sl = data.optJSONObject("studyLog");
                        if (sl != null) {
                            Iterator<String> si = sl.keys();
                            while (si.hasNext()) {
                                String dk = si.next();
                                long sec = sl.optLong(dk, 0L);
                                ur.totalStudySeconds += sec;
                                if (today.equals(dk)) ur.todayStudySeconds = sec;
                            }
                        }
                        if (data.optJSONObject("academic") != null) {
                            ur.rawAcademic = data.optJSONObject("academic");
                        }
                    }

                    JSONObject acad = uo.optJSONObject("academic");
                    if (acad != null) ur.rawAcademic = acad;
                    if (ur.rawAcademic != null) {
                        ur.classLevel = ur.rawAcademic.optString("classLevel", "hsc");
                        ur.group = ur.rawAcademic.optString("group", "science");
                        ur.board = ur.rawAcademic.optString("board", "");
                        JSONArray sids = ur.rawAcademic.optJSONArray("selectedSubjectIds");
                        ur.subjectCount = sids != null ? sids.length() : 0;
                    }

                    JSONObject status = uo.optJSONObject("status");
                    if (status != null) ur.banned = status.optBoolean("banned", false);

                    JSONObject rt = uo.optJSONObject("routine");
                    if (rt != null && rt.has("days")) {
                        ur.hasCustomRoutine = true;
                        ur.routine = AdminModels.RoutineData.fromJson(rt);
                    }
                    out.add(ur);
                }
                out.sort((a, b) -> Long.compare(b.lastRev, a.lastRev));
                postOk(cb, out);
            } catch (Exception e) {
                postErr(cb, "ইউজার লোড ব্যর্থ: " + e.getMessage());
            }
        });
    }

    public void setUserBanned(String uid, boolean banned, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                JSONObject o = new JSONObject();
                o.put("banned", banned);
                o.put("updatedAt", System.currentTimeMillis());
                httpRaw("PUT", RTDB_URL + "/users/" + uid + "/status.json", o.toString());
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, e.getMessage());
            }
        });
    }

    public void updateUserProfile(String uid, JSONObject patch, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                httpRaw("PATCH", RTDB_URL + "/users/" + uid + "/profile.json", patch.toString());
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, e.getMessage());
            }
        });
    }

    public void saveUserRoutine(String uid, AdminModels.RoutineData rd, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                httpRaw("PUT", RTDB_URL + "/users/" + uid + "/routine.json", rd.toJson().toString());
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, e.getMessage());
            }
        });
    }

    public void deleteUserRoutine(String uid, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                httpRaw("DELETE", RTDB_URL + "/users/" + uid + "/routine.json", null);
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, e.getMessage());
            }
        });
    }

    public void resetUserProgress(String uid, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                httpRaw("DELETE", RTDB_URL + "/users/" + uid + "/data/progress.json", null);
                httpRaw("DELETE", RTDB_URL + "/users/" + uid + "/data/studyLog.json", null);
                httpRaw("DELETE", RTDB_URL + "/users/" + uid + "/data/goals.json", null);
                httpRaw("PUT", RTDB_URL + "/users/" + uid + "/data/streak.json", "0");
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, e.getMessage());
            }
        });
    }

    public void deleteUserCompletely(String uid, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                httpRaw("DELETE", RTDB_URL + "/users/" + uid + ".json", null);
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, e.getMessage());
            }
        });
    }

    public void sendPasswordResetEmail(String email, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("requestType", "PASSWORD_RESET");
                body.put("email", email);
                httpRaw("POST", "https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=" + Secrets.FIREBASE_API_KEY, body.toString());
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, "রিসেট ইমেইল পাঠাতে ব্যর্থ: " + e.getMessage());
            }
        });
    }

    // ---------- APP CONFIG ----------
    public void fetchAppConfig(Callback<AdminModels.AppConfig> cb) {
        executor.execute(() -> {
            try {
                String raw = httpRaw("GET", RTDB_URL + "/app_config.json", null);
                if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
                    postOk(cb, new AdminModels.AppConfig());
                } else {
                    postOk(cb, AdminModels.AppConfig.fromJson(new JSONObject(raw)));
                }
            } catch (Exception e) {
                postErr(cb, "কনফিগ লোড ব্যর্থ: " + e.getMessage());
            }
        });
    }

    public void saveAppConfig(AdminModels.AppConfig cfg, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                httpRaw("PUT", RTDB_URL + "/app_config.json", cfg.toJson().toString());
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, "সেভ ব্যর্থ: " + e.getMessage());
            }
        });
    }

    // ---------- SUPPORT CHAT ----------
    public void fetchSupportThreads(Callback<List<AdminModels.SupportThread>> cb) {
        executor.execute(() -> {
            try {
                String raw = httpRaw("GET", RTDB_URL + "/support_threads.json", null);
                List<AdminModels.SupportThread> out = new ArrayList<>();
                if (raw != null && !raw.trim().isEmpty() && !"null".equals(raw.trim())) {
                    JSONObject all = new JSONObject(raw);
                    Iterator<String> it = all.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        JSONObject o = all.optJSONObject(k);
                        if (o != null) out.add(parseSupportThread(k, o));
                    }
                }
                Collections.sort(out, new Comparator<AdminModels.SupportThread>() {
                    @Override public int compare(AdminModels.SupportThread a, AdminModels.SupportThread b) {
                        return Long.compare(b.updatedAt, a.updatedAt);
                    }
                });
                postOk(cb, out);
            } catch (Exception e) {
                postErr(cb, "সাপোর্ট ইনবক্স লোড ব্যর্থ: " + e.getMessage());
            }
        });
    }

    public void fetchSupportThread(final String tid, Callback<AdminModels.SupportThread> cb) {
        executor.execute(() -> {
            try {
                String raw = httpRaw("GET", RTDB_URL + "/support_threads/" + tid + ".json", null);
                postOk(cb, parseSupportThread(tid, (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) ? new JSONObject() : new JSONObject(raw)));
            } catch (Exception e) {
                postErr(cb, "মেসেজ লোড ব্যর্থ: " + e.getMessage());
            }
        });
    }

    public void sendSupportReply(final String tid, final String text, final String image, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                long ts = System.currentTimeMillis();
                JSONObject m = new JSONObject();
                m.put("from", "admin");
                m.put("text", text == null ? "" : text);
                if (image != null && !image.isEmpty()) m.put("image", image);
                m.put("ts", ts);
                m.put("seen", false);
                httpRaw("POST", RTDB_URL + "/support_threads/" + tid + "/messages.json", m.toString());
                JSONObject meta = new JSONObject();
                meta.put("updatedAt", ts);
                meta.put("lastText", (text != null && !text.trim().isEmpty()) ? text.trim() : "[ছবি]");
                meta.put("unreadAdmin", false);
                httpRaw("PATCH", RTDB_URL + "/support_threads/" + tid + ".json", meta.toString());
                JSONObject seenPatch = new JSONObject();
                seenPatch.put("userSeenUpTo", ts);
                httpRaw("PATCH", RTDB_URL + "/support_threads/" + tid + ".json", seenPatch.toString());
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, "উত্তর পাঠানো যায়নি: " + e.getMessage());
            }
        });
    }

    public void markSupportSeen(final String tid, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                JSONObject p = new JSONObject();
                p.put("unreadAdmin", false);
                p.put("userSeenUpTo", System.currentTimeMillis());
                httpRaw("PATCH", RTDB_URL + "/support_threads/" + tid + ".json", p.toString());
                postOk(cb, true);
            } catch (Exception ignored) {
                if (cb != null) postOk(cb, false);
            }
        });
    }

    private AdminModels.SupportThread parseSupportThread(String tid, JSONObject o) {
        AdminModels.SupportThread t = new AdminModels.SupportThread();
        t.id = tid;
        t.userName = o.optString("userName", "");
        t.userEmail = o.optString("userEmail", "");
        t.lastText = o.optString("lastText", "");
        t.updatedAt = o.optLong("updatedAt", 0);
        t.userSeenUpTo = o.optLong("userSeenUpTo", 0);
        t.unreadAdmin = o.optBoolean("unreadAdmin", false);
        Object mObj = o.opt("messages");
        if (mObj instanceof JSONObject) {
            JSONObject msgs = (JSONObject) mObj;
            Iterator<String> it = msgs.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONObject mo = msgs.optJSONObject(k);
                if (mo != null) t.messages.add(parseSupportMsg(k, mo));
            }
        } else if (mObj instanceof JSONArray) {
            JSONArray arr = (JSONArray) mObj;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject mo = arr.optJSONObject(i);
                if (mo != null) t.messages.add(parseSupportMsg(String.valueOf(i), mo));
            }
        }
        Collections.sort(t.messages, new Comparator<AdminModels.SupportMsg>() {
            @Override public int compare(AdminModels.SupportMsg a, AdminModels.SupportMsg b) {
                return Long.compare(a.ts, b.ts);
            }
        });
        return t;
    }

    private AdminModels.SupportMsg parseSupportMsg(String key, JSONObject mo) {
        AdminModels.SupportMsg m = new AdminModels.SupportMsg();
        m.id = key;
        m.from = mo.optString("from", "user");
        m.text = mo.optString("text", "");
        m.image = mo.optString("image", "");
        m.ts = mo.optLong("ts", 0);
        m.seen = mo.optBoolean("seen", false);
        return m;
    }

    // ---------- CURRICULUM ----------
    public void fetchCloudCurriculum(Callback<JSONObject> cb) {
        executor.execute(() -> {
            try {
                String raw = httpRaw("GET", RTDB_URL + "/curriculum_data.json", null);
                if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
                    postOk(cb, null);
                } else {
                    postOk(cb, new JSONObject(raw));
                }
            } catch (Exception e) {
                postOk(cb, null);
            }
        });
    }

    public void publishCurriculum(JSONObject curriculumRoot, int newVersion, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                httpRaw("PUT", RTDB_URL + "/curriculum_data.json", curriculumRoot.toString());
                JSONObject cu = new JSONObject();
                cu.put("version", newVersion);
                cu.put("jsonUrl", "");
                httpRaw("PUT", RTDB_URL + "/app_config/curriculum.json", cu.toString());
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, "পাবলিশ ব্যর্থ: " + e.getMessage());
            }
        });
    }

    // ---------- STUDY ROOM MODERATION ----------
    public void fetchStudyRoom(Callback<java.util.List<AdminModels.RoomPresence>> cb) {
        executor.execute(() -> {
            try {
                String raw = httpRaw("GET", RTDB_URL + "/study_room.json", null);
                java.util.List<AdminModels.RoomPresence> out = new java.util.ArrayList<>();
                if (raw != null && !raw.trim().isEmpty() && !"null".equals(raw.trim())) {
                    JSONObject root = new JSONObject(raw);
                    long now = System.currentTimeMillis();
                    java.util.Iterator<String> keys = root.keys();
                    while (keys.hasNext()) {
                        String uid = keys.next();
                        JSONObject o = root.optJSONObject(uid);
                        if (o == null) continue;
                        long upd = o.optLong("updatedAt", 0);
                        if (upd > 0 && now - upd > 3 * 60 * 1000L) continue;
                        AdminModels.RoomPresence pr = new AdminModels.RoomPresence();
                        pr.uid = uid;
                        pr.name = o.optString("name", "শিক্ষার্থী");
                        pr.subject = o.optString("subject", "");
                        pr.chapter = o.optString("chapter", "");
                        pr.state = o.optString("state", "");
                        pr.since = o.optLong("since", upd);
                        pr.updatedAt = upd;
                        out.add(pr);
                    }
                }
                java.util.Collections.sort(out, (x, y) -> Long.compare(x.since, y.since));
                postOk(cb, out);
            } catch (Exception e) {
                postOk(cb, new java.util.ArrayList<>());
            }
        });
    }

    public void deletePresence(String uid, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                httpRaw("DELETE", RTDB_URL + "/study_room/" + uid + ".json", null);
                postOk(cb, true);
            } catch (Exception e) {
                postErr(cb, "Kick ব্যর্থ: " + e.getMessage());
            }
        });
    }

    public void lookupFriendCode(String codeRaw, Callback<String> cb) {
        executor.execute(() -> {
            try {
                String code = codeRaw == null ? "" : codeRaw.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
                if (code.length() < 4) { postErr(cb, "সঠিক কোড দিন"); return; }
                String raw = httpRaw("GET", RTDB_URL + "/friend_codes/" + code + ".json", null);
                if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
                    postErr(cb, "এই কোডের কোনো শিক্ষার্থী পাওয়া যায়নি");
                    return;
                }
                String uid = new JSONObject(raw).optString("uid", "");
                if (uid.isEmpty()) postErr(cb, "এই কোডের কোনো শিক্ষার্থী পাওয়া যায়নি");
                else postOk(cb, uid);
            } catch (Exception e) {
                postErr(cb, "এই কোডের কোনো শিক্ষার্থী পাওয়া যায়নি");
            }
        });
    }

    // ---------- HTTP ----------
    private String httpRaw(String method, String urlStr, String body) throws Exception {
        java.net.HttpURLConnection conn = null;
        try {
            conn = (java.net.HttpURLConnection) new java.net.URL(urlStr).openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(20000);
            if ("PATCH".equals(method)) {
                conn.setRequestMethod("POST");
                conn.setRequestProperty("X-HTTP-Method-Override", "PATCH");
            } else {
                conn.setRequestMethod(method);
            }
            conn.setRequestProperty("Accept", "application/json");
            if (body != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                try (java.io.OutputStream os = conn.getOutputStream()) {
                    os.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            java.io.InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (is != null) {
                try (java.io.BufferedReader br = new java.io.BufferedReader(
                    new java.io.InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
            }
            if (code >= 200 && code < 300) return sb.toString();
            throw new Exception("HTTP " + code + (sb.length() > 0 ? " : " + sb.toString() : ""));
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private <T> void postOk(Callback<T> cb, T r) { if (cb != null) main.post(() -> cb.onSuccess(r)); }
    private <T> void postErr(Callback<T> cb, String m) { if (cb != null) main.post(() -> cb.onError(m)); }
}
