package com.studymaster.hsc.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public class StorageManager {
    private static final String PREFS = "study_master_prefs";
    private static final String KEY_THEME = "study_os_theme";
    private static final String KEY_OPT = "hsc_optional_subject";
    private static final String KEY_PENDING = "hsc_pending_sync";
    private static final String KEY_LAST_UID = "hsc_last_uid";
    private static final String KEY_AUTH_EMAIL = "auth_email";
    private static final String KEY_AUTH_UID = "auth_uid";
    private static final String KEY_AUTH_ID_TOKEN = "auth_id_token";
    private static final String KEY_AUTH_REFRESH_TOKEN = "auth_refresh_token";
    private static final String KEY_AUTH_EXPIRES_AT = "auth_expires_at";
    private static final String KEY_WELCOME_SEEN = "has_seen_welcome_v2";

    private final SharedPreferences prefs;
    private final File filesDir;

    public StorageManager(Context ctx) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.filesDir = ctx.getApplicationContext().getFilesDir();
    }

    public String getTheme() {
        return "light".equals(prefs.getString(KEY_THEME, "dark")) ? "light" : "dark";
    }

    public void setTheme(String theme) {
        prefs.edit().putString(KEY_THEME, "light".equals(theme) ? "light" : "dark").apply();
    }

    public String getOptionalSubject() {
        String v = prefs.getString(KEY_OPT, "bio");
        return "econ".equals(v) ? "econ" : "bio";
    }

    public void setOptionalSubject(String opt) {
        prefs.edit().putString(KEY_OPT, "econ".equals(opt) ? "econ" : "bio").apply();
    }

    public boolean isPendingSync() {
        return prefs.getBoolean(KEY_PENDING, false);
    }

    public void setPendingSync(boolean v) {
        prefs.edit().putBoolean(KEY_PENDING, v).apply();
    }

    public String getLastUid() {
        return prefs.getString(KEY_LAST_UID, null);
    }

    public void setLastUid(String uid) {
        if (uid == null || uid.isEmpty()) prefs.edit().remove(KEY_LAST_UID).apply();
        else prefs.edit().putString(KEY_LAST_UID, uid).apply();
    }

    public void saveAuthSession(String uid, String email, String idToken, String refreshToken, long expiresAtMs) {
        prefs.edit()
            .putString(KEY_AUTH_UID, uid)
            .putString(KEY_AUTH_EMAIL, email)
            .putString(KEY_AUTH_ID_TOKEN, idToken)
            .putString(KEY_AUTH_REFRESH_TOKEN, refreshToken)
            .putLong(KEY_AUTH_EXPIRES_AT, expiresAtMs)
            .putString(KEY_LAST_UID, uid)
            .apply();
    }

    public void clearAuthSession() {
        prefs.edit()
            .remove(KEY_AUTH_UID)
            .remove(KEY_AUTH_EMAIL)
            .remove(KEY_AUTH_ID_TOKEN)
            .remove(KEY_AUTH_REFRESH_TOKEN)
            .remove(KEY_AUTH_EXPIRES_AT)
            .remove(KEY_LAST_UID)
            .apply();
    }

    public String getAuthUid() { return prefs.getString(KEY_AUTH_UID, null); }
    public String getAuthEmail() { return prefs.getString(KEY_AUTH_EMAIL, null); }
    public String getAuthIdToken() { return prefs.getString(KEY_AUTH_ID_TOKEN, null); }
    public String getAuthRefreshToken() { return prefs.getString(KEY_AUTH_REFRESH_TOKEN, null); }
    public long getAuthExpiresAt() { return prefs.getLong(KEY_AUTH_EXPIRES_AT, 0L); }

    // Generic local prefs (redesigned screens: exams, results, attendance, reminders)
    public String getPrefString(String key, String def) { return prefs.getString(key, def); }
    public void putPrefString(String key, String v) { prefs.edit().putString(key, v).apply(); }
    public boolean getPrefBoolean(String key, boolean def) { return prefs.getBoolean(key, def); }
    public void putPrefBoolean(String key, boolean v) { prefs.edit().putBoolean(key, v).apply(); }
    public int getPrefInt(String key, int def) { return prefs.getInt(key, def); }
    public void putPrefInt(String key, int v) { prefs.edit().putInt(key, v).apply(); }

    public boolean hasSeenWelcome() { return prefs.getBoolean(KEY_WELCOME_SEEN, false); }
    public void setSeenWelcome(boolean seen) { prefs.edit().putBoolean(KEY_WELCOME_SEEN, seen).apply(); }

    private String stateFileName(String uid) {
        return (uid != null && !uid.isEmpty())
            ? "hsc_study_user_" + sanitize(uid) + ".json"
            : "hsc_study_guest.json";
    }

    private String profileFileName(String uid) {
        return (uid != null && !uid.isEmpty())
            ? "study_os_profile_" + sanitize(uid) + ".json"
            : "study_os_profile_guest.json";
    }

    private String sanitize(String s) {
        return s.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    public AppState loadState(String uid) {
        String raw = readFile(stateFileName(uid));
        if (raw == null) return null;
        return AppState.fromJsonString(raw);
    }

    public void saveState(String uid, AppState state) {
        try {
            writeFile(stateFileName(uid), state.toJson().toString());
        } catch (Exception ignored) {}
    }

    public void saveSafetyBackup(String uid, AppState state) {
        if (state == null || state.dataScore() == 0) return;
        try {
            writeFile("safety_backup_" + sanitize(uid == null ? "guest" : uid) + ".json", state.toJson().toString());
        } catch (Exception ignored) {}
    }

    public UserProfile loadProfile(String uid) {
        String raw = readFile(profileFileName(uid));
        if (raw == null) return null;
        try {
            return UserProfile.fromJson(new JSONObject(raw));
        } catch (Exception e) {
            return null;
        }
    }

    public void saveProfile(String uid, UserProfile profile) {
        try {
            writeFile(profileFileName(uid), profile.toJson().toString());
        } catch (Exception ignored) {}
    }

    private String readFile(String name) {
        File f = new File(filesDir, name);
        if (!f.exists()) return null;
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int r;
            while ((r = fis.read(buf)) != -1) bos.write(buf, 0, r);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private void writeFile(String name, String content) {
        File tmp = new File(filesDir, name + ".tmp");
        File target = new File(filesDir, name);
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            fos.flush();
            fos.getFD().sync();
        } catch (Exception e) {
            return;
        }
        // Atomic rename
        if (!tmp.renameTo(target)) {
            try (FileOutputStream fos = new FileOutputStream(target)) {
                fos.write(content.getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) {}
            tmp.delete();
        }
    }
}
