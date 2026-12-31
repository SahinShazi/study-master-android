package com.studymaster.hsc.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Firebase Remote Config / Admin Panel Readiness Engine.
 * Reads `/app_config.json` from Firebase Realtime Database (with local offline cache).
 *
 * Future Admin Panel JSON Schema at Firebase path `/app_config`:
 * {
 *   "announcement": { "active": true, "id": "ann_1", "title": "...", "message": "...", "type": "info|warn|success", "actionUrl": "" },
 *   "maintenance":  { "active": false, "title": "...", "message": "..." },
 *   "appUpdate":    { "latestVersionCode": 6, "latestVersionName": "2.2.0", "message": "...", "downloadUrl": "", "forceUpdate": false },
 *   "branding":     { "appName": "Study Master", "authorName": "শাহিন শাজী", "tagline": "..." },
 *   "featureFlags": { "routineEnabled": true, "timerEnabled": true, "cloudSyncEnabled": true },
 *   "curriculum":   { "version": 1, "jsonUrl": "" },
 *   "support":      { "enabled": true, "heroKicker": "...", "heroTitle": "...", "heroSubtitle": "...",
 *                    "noteTitle": "...", "noteText": "...",
 *                    "links": [ { "id": "telegram", "title": "টেলিগ্রাম", "subtitle": "@name",
 *                                 "url": "https://t.me/name", "icon": "paper-plane", "kind": "indigo", "enabled": true } ] }
 * }
 */
public class RemoteConfigManager {
    private static final String CONFIG_URL = Secrets.FIREBASE_RTDB_URL + "/app_config.json";
    private static final String CACHE_FILE = "remote_app_config.json";
    private static final String PREFS = "study_master_remote_cfg";
    private static final String KEY_DISMISSED_ANN = "dismissed_ann_id";
    private static final String KEY_REMOTE_CURR_VER = "remote_curr_ver";
    public static final String REMOTE_CURR_FILE = "remote_nctb_curriculum.json";

    public static class Announcement {
        public boolean active;
        public String id = "", title = "", message = "", type = "info", actionUrl = "";
    }

    public static class Maintenance {
        public boolean active;
        public String title = "রক্ষণাবেক্ষণ চলছে", message = "অ্যাপটি আপডেট করা হচ্ছে। কিছুক্ষণ পরে আবার চেষ্টা করুন।";
    }

    public static class AppUpdate {
        public int latestVersionCode = 0;
        public String latestVersionName = "", message = "", downloadUrl = "";
        public boolean forceUpdate = false;
    }

    /** One contact/support link row (admin-controlled via /app_config/support/links). */
    public static class SupportLink {
        public String id = "", title = "", subtitle = "", url = "", icon = "", kind = "";
        public boolean enabled = true;
    }

    /** Help & support screen content (admin-controlled via /app_config/support). */
    public static class Support {
        public boolean enabled = true;
        public String heroKicker = "কোনো সমস্যা বা পরামর্শ?";
        public String heroTitle = "আমাদের সাথে কথা বলুন";
        public String heroSubtitle = "যে মাধ্যমটি সহজ, সেটিতেই লিখুন";
        public String noteTitle = "লেখার সময় জানান";
        public String noteText = "কোন পেজে সমস্যা হচ্ছে, কী করছিলেন, আর সম্ভব হলে একটি স্ক্রিনশট দিন।";
        public java.util.List<SupportLink> links = new java.util.ArrayList<>();
    }

    public static class Config {
        public Announcement announcement = new Announcement();
        public Maintenance maintenance = new Maintenance();
        public AppUpdate appUpdate = new AppUpdate();
        public String appName = "Study Master";
        public String authorName = "শাহিন শাজী (Sahin Shazi)";
        public String authorPhoto = "";
        public String authorQuote = "\"প্রতিটি শিক্ষার্থীর পড়াশোনা হোক পরিষ্কার, ছোট ছোট লক্ষ্যে ভরা আর আনন্দের। প্রতিদিন একটু করে এগোলেই সাফল্য একদিন ধরা দেবে।\"";
        public String tagline = "";
        public boolean routineEnabled = true;
        public boolean timerEnabled = true;
        public boolean cloudSyncEnabled = true;
        public int curriculumVersion = 1;
        public String curriculumJsonUrl = "";
        public Support support = new Support();
    }

    public interface Callback {
        void onUpdated(Config cfg, boolean curriculumUpdated);
    }

    private final Context ctx;
    private final SharedPreferences prefs;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Config current = new Config();

    public RemoteConfigManager(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.prefs = this.ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        loadCache();
    }

    public Config get() { return current; }

    public boolean isAnnouncementDismissed(String id) {
        if (id == null || id.isEmpty()) return false;
        return id.equals(prefs.getString(KEY_DISMISSED_ANN, ""));
    }

    public void dismissAnnouncement(String id) {
        if (id != null && !id.isEmpty()) prefs.edit().putString(KEY_DISMISSED_ANN, id).apply();
    }

    public void fetchAsync(Callback cb) {
        executor.execute(() -> {
            try {
                String raw = httpGet(CONFIG_URL);
                if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
                    return;
                }
                JSONObject o = new JSONObject(raw);
                writeFile(CACHE_FILE, raw);
                Config parsed = parse(o);
                current = parsed;

                boolean currUpdated = false;
                int cachedCurrVer = prefs.getInt(KEY_REMOTE_CURR_VER, 0);
                File cachedCurrFile = new File(ctx.getFilesDir(), REMOTE_CURR_FILE);
                if (!cachedCurrFile.exists() || parsed.curriculumVersion > cachedCurrVer) {
                    String currRaw = null;
                    if (parsed.curriculumJsonUrl != null && parsed.curriculumJsonUrl.startsWith("https://")) {
                        currRaw = httpGet(parsed.curriculumJsonUrl);
                    } else {
                        // Direct Firebase RTDB node fallback published by Admin Panel!
                        currRaw = httpGet(Secrets.FIREBASE_RTDB_URL + "/curriculum_data.json");
                    }
                    if (currRaw != null && currRaw.contains("\"subjects\"")) {
                        JSONObject currObj = new JSONObject(currRaw); // validate JSON
                        writeFile(REMOTE_CURR_FILE, currRaw);
                        int newVer = Math.max(parsed.curriculumVersion, currObj.optInt("version", 1));
                        prefs.edit().putInt(KEY_REMOTE_CURR_VER, newVer).apply();
                        currUpdated = true;
                    }
                }
                // Sync admin global default routine if published
                JSONObject defRt = o.optJSONObject("defaultRoutine");
                if (defRt != null && defRt.has("days")) {
                    new RoutineManager(ctx).saveAdminDefault(defRt.toString());
                } else if (o.has("defaultRoutine") && o.isNull("defaultRoutine")) {
                    new RoutineManager(ctx).saveAdminDefault(null);
                }
                final boolean cu = currUpdated;
                if (cb != null) main.post(() -> cb.onUpdated(parsed, cu));
            } catch (Exception ignored) {
                // Gracefully stay on offline cache
            }
        });
    }

    private void loadCache() {
        String raw = readFile(CACHE_FILE);
        if (raw == null || raw.trim().isEmpty()) return;
        try {
            current = parse(new JSONObject(raw));
        } catch (Exception ignored) {}
    }

    private Config parse(JSONObject o) {
        Config cfg = new Config();
        JSONObject an = o.optJSONObject("announcement");
        if (an != null) {
            cfg.announcement.active = an.optBoolean("active", false);
            cfg.announcement.id = an.optString("id", an.optString("message", ""));
            cfg.announcement.title = an.optString("title", "ঘোষণা");
            cfg.announcement.message = an.optString("message", "");
            cfg.announcement.type = an.optString("type", "info");
            cfg.announcement.actionUrl = an.optString("actionUrl", "");
        }
        JSONObject mn = o.optJSONObject("maintenance");
        if (mn != null) {
            cfg.maintenance.active = mn.optBoolean("active", false);
            cfg.maintenance.title = mn.optString("title", cfg.maintenance.title);
            cfg.maintenance.message = mn.optString("message", cfg.maintenance.message);
        }
        JSONObject up = o.optJSONObject("appUpdate");
        if (up != null) {
            cfg.appUpdate.latestVersionCode = up.optInt("latestVersionCode", 0);
            cfg.appUpdate.latestVersionName = up.optString("latestVersionName", "");
            cfg.appUpdate.message = up.optString("message", "");
            cfg.appUpdate.downloadUrl = up.optString("downloadUrl", "");
            cfg.appUpdate.forceUpdate = up.optBoolean("forceUpdate", false);
        }
        JSONObject br = o.optJSONObject("branding");
        if (br != null) {
            String anm = br.optString("appName", "");
            if (!anm.isEmpty()) cfg.appName = anm;
            String auth = br.optString("authorName", "");
            if (!auth.isEmpty()) cfg.authorName = auth;
            cfg.authorPhoto = br.optString("authorPhoto", "");
            String aq = br.optString("authorQuote", "");
            if (!aq.isEmpty()) cfg.authorQuote = aq;
            cfg.tagline = br.optString("tagline", "");
        }
        JSONObject ff = o.optJSONObject("featureFlags");
        if (ff != null) {
            cfg.routineEnabled = ff.optBoolean("routineEnabled", true);
            cfg.timerEnabled = ff.optBoolean("timerEnabled", true);
            cfg.cloudSyncEnabled = ff.optBoolean("cloudSyncEnabled", true);
        }
        JSONObject sup = o.optJSONObject("support");
        if (sup != null) {
            cfg.support.enabled = sup.optBoolean("enabled", true);
            cfg.support.heroKicker = sup.optString("heroKicker", cfg.support.heroKicker);
            cfg.support.heroTitle = sup.optString("heroTitle", cfg.support.heroTitle);
            cfg.support.heroSubtitle = sup.optString("heroSubtitle", cfg.support.heroSubtitle);
            cfg.support.noteTitle = sup.optString("noteTitle", cfg.support.noteTitle);
            cfg.support.noteText = sup.optString("noteText", cfg.support.noteText);
            java.util.List<SupportLink> links = new java.util.ArrayList<>();
            Object rawLinks = sup.opt("links");
            if (rawLinks instanceof JSONArray) {
                JSONArray arr = (JSONArray) rawLinks;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject lo = arr.optJSONObject(i);
                    if (lo == null) continue;
                    links.add(parseSupportLink(lo.optString("id", "link" + i), lo));
                }
            } else if (rawLinks instanceof JSONObject) {
                JSONObject map = (JSONObject) rawLinks;
                java.util.Iterator<String> keys = map.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    JSONObject lo = map.optJSONObject(key);
                    if (lo == null) continue;
                    links.add(parseSupportLink(key, lo));
                }
            }
            cfg.support.links = links;
        }
        JSONObject cu = o.optJSONObject("curriculum");
        if (cu != null) {
            cfg.curriculumVersion = cu.optInt("version", 1);
            cfg.curriculumJsonUrl = cu.optString("jsonUrl", "");
        }
        return cfg;
    }

    private SupportLink parseSupportLink(String id, JSONObject lo) {
        SupportLink l = new SupportLink();
        l.id = id;
        l.title = lo.optString("title", "");
        l.subtitle = lo.optString("subtitle", "");
        l.url = lo.optString("url", "");
        l.icon = lo.optString("icon", "");
        l.kind = lo.optString("kind", "");
        l.enabled = lo.optBoolean("enabled", true);
        return l;
    }

    private String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            if (conn.getResponseCode() < 200 || conn.getResponseCode() >= 300) return null;
            try (InputStream is = conn.getInputStream();
                 BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                return sb.toString();
            }
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private String readFile(String name) {
        File f = new File(ctx.getFilesDir(), name);
        if (!f.exists()) return null;
        try (FileInputStream fis = new FileInputStream(f);
             BufferedReader br = new BufferedReader(new InputStreamReader(fis, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private void writeFile(String name, String content) {
        try (FileOutputStream fos = new FileOutputStream(new File(ctx.getFilesDir(), name))) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }
}
