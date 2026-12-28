package com.studymaster.hsc.data;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pure Java Firebase Auth & Realtime Database REST client.
 * Matches the exact Firebase project & paths used in index1.html.
 */
public class FirebaseClient {
    private static final String API_KEY = Secrets.FIREBASE_API_KEY;
    private static final String RTDB_URL = Secrets.FIREBASE_RTDB_URL;
    private static final String AUTH_BASE = "https://identitytoolkit.googleapis.com/v1/accounts:";
    private static final String TOKEN_URL = "https://securetoken.googleapis.com/v1/token?key=" + API_KEY;

    private final Context ctx;
    private final StorageManager storage;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public static class AuthResult {
        public final String uid;
        public final String email;
        public final String idToken;
        public final String refreshToken;
        public final long expiresAtMs;
        public AuthResult(String uid, String email, String idToken, String refreshToken, long expiresAtMs) {
            this.uid = uid; this.email = email; this.idToken = idToken;
            this.refreshToken = refreshToken; this.expiresAtMs = expiresAtMs;
        }
    }

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(String message);
    }

    public FirebaseClient(Context ctx, StorageManager storage) {
        this.ctx = ctx.getApplicationContext();
        this.storage = storage;
    }

    public boolean isOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return true;
        }
    }

    public boolean isLoggedIn() {
        String uid = storage.getAuthUid();
        String rt = storage.getAuthRefreshToken();
        return uid != null && !uid.isEmpty() && rt != null && !rt.isEmpty();
    }

    public String getCurrentUid() { return storage.getAuthUid(); }
    public String getCurrentEmail() { return storage.getAuthEmail(); }

    public void signIn(String email, String password, Callback<AuthResult> cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("email", email);
                body.put("password", password);
                body.put("returnSecureToken", true);
                JSONObject res = httpJson("POST", AUTH_BASE + "signInWithPassword?key=" + API_KEY, body.toString());
                AuthResult ar = parseAuthResult(res, email);
                storage.saveAuthSession(ar.uid, ar.email, ar.idToken, ar.refreshToken, ar.expiresAtMs);
                postSuccess(cb, ar);
            } catch (Exception e) {
                postError(cb, friendlyError(e.getMessage()));
            }
        });
    }

    public void signUp(String email, String password, Callback<AuthResult> cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("email", email);
                body.put("password", password);
                body.put("returnSecureToken", true);
                JSONObject res = httpJson("POST", AUTH_BASE + "signUp?key=" + API_KEY, body.toString());
                AuthResult ar = parseAuthResult(res, email);
                storage.saveAuthSession(ar.uid, ar.email, ar.idToken, ar.refreshToken, ar.expiresAtMs);
                postSuccess(cb, ar);
            } catch (Exception e) {
                postError(cb, friendlyError(e.getMessage()));
            }
        });
    }

    public void reauthenticate(String email, String password, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("email", email);
                body.put("password", password);
                body.put("returnSecureToken", true);
                JSONObject res = httpJson("POST", AUTH_BASE + "signInWithPassword?key=" + API_KEY, body.toString());
                AuthResult ar = parseAuthResult(res, email);
                storage.saveAuthSession(ar.uid, ar.email, ar.idToken, ar.refreshToken, ar.expiresAtMs);
                postSuccess(cb, true);
            } catch (Exception e) {
                postError(cb, "পাসওয়ার্ড ভুল হয়েছে!");
            }
        });
    }

    public void updatePassword(String newPassword, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                JSONObject body = new JSONObject();
                body.put("idToken", token);
                body.put("password", newPassword);
                body.put("returnSecureToken", true);
                JSONObject res = httpJson("POST", AUTH_BASE + "update?key=" + API_KEY, body.toString());
                String newId = res.optString("idToken", token);
                String newRt = res.optString("refreshToken", storage.getAuthRefreshToken());
                long expSec = res.optLong("expiresIn", 3600L);
                storage.saveAuthSession(
                    storage.getAuthUid(),
                    storage.getAuthEmail(),
                    newId, newRt,
                    System.currentTimeMillis() + (expSec - 60) * 1000L
                );
                postSuccess(cb, true);
            } catch (Exception e) {
                postError(cb, friendlyError(e.getMessage()));
            }
        });
    }

    public void signOut() {
        storage.clearAuthSession();
    }

    public void pullUserData(String uid, Callback<AppState> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/users/" + enc(uid) + "/data.json?auth=" + enc(token);
                String raw = httpRaw("GET", url, null);
                if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
                    postSuccess(cb, null);
                } else {
                    postSuccess(cb, AppState.fromJsonString(raw));
                }
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    public void pushUserData(String uid, AppState state, boolean alsoBackup, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String payload = state.toJson().toString();
                String url = RTDB_URL + "/users/" + enc(uid) + "/data.json?auth=" + enc(token);
                httpRaw("PUT", url, payload);
                if (alsoBackup && state.dataScore() > 0) {
                    try {
                        JSONObject bk = state.toJson();
                        bk.put("savedAt", System.currentTimeMillis());
                        String bkUrl = RTDB_URL + "/users/" + enc(uid) + "/backup.json?auth=" + enc(token);
                        httpRaw("PUT", bkUrl, bk.toString());
                    } catch (Exception ignored) {}
                }
                postSuccess(cb, true);
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    public void fetchProfile(String uid, Callback<UserProfile> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/users/" + enc(uid) + "/profile.json?auth=" + enc(token);
                String raw = httpRaw("GET", url, null);
                if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
                    postSuccess(cb, null);
                } else {
                    postSuccess(cb, UserProfile.fromJson(new JSONObject(raw)));
                }
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    public void saveProfile(String uid, UserProfile profile, boolean patchOnly, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/users/" + enc(uid) + "/profile.json?auth=" + enc(token);
                if (patchOnly) {
                    httpRaw("PATCH", url, profile.toEditableJson().toString());
                } else {
                    httpRaw("PUT", url, profile.toJson().toString());
                }
                postSuccess(cb, true);
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    public void patchProfilePhoto(String uid, String photoBase64, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                JSONObject o = new JSONObject();
                o.put("photoUrl", photoBase64);
                String url = RTDB_URL + "/users/" + enc(uid) + "/profile.json?auth=" + enc(token);
                httpRaw("PATCH", url, o.toString());
                postSuccess(cb, true);
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    public void saveAcademicProfile(String uid, AcademicProfile ap, Callback<Boolean> cb) {
        if (ap == null) return;
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/users/" + enc(uid) + "/academic.json?auth=" + enc(token);
                httpRaw("PUT", url, ap.toJson().toString());
                postSuccess(cb, true);
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    public void fetchAcademicProfile(String uid, Callback<AcademicProfile> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/users/" + enc(uid) + "/academic.json?auth=" + enc(token);
                String raw = httpRaw("GET", url, null);
                if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
                    postSuccess(cb, null);
                } else {
                    postSuccess(cb, AcademicProfile.fromJson(new JSONObject(raw)));
                }
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    public void saveUserRoutine(String uid, RoutineManager.CustomMeta meta, Callback<Boolean> cb) {
        if (meta == null) return;
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/users/" + enc(uid) + "/routine.json?auth=" + enc(token);
                httpRaw("PUT", url, meta.toJson().toString());
                postSuccess(cb, true);
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    public void deleteUserRoutine(String uid, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/users/" + enc(uid) + "/routine.json?auth=" + enc(token);
                httpRaw("DELETE", url, null);
                postSuccess(cb, true);
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    public void fetchUserRoutine(String uid, Callback<RoutineManager.CustomMeta> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/users/" + enc(uid) + "/routine.json?auth=" + enc(token);
                String raw = httpRaw("GET", url, null);
                if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
                    postSuccess(cb, null);
                } else {
                    postSuccess(cb, RoutineManager.CustomMeta.fromJson(new JSONObject(raw)));
                }
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    public void checkUserBanned(String uid, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/users/" + enc(uid) + "/status/banned.json?auth=" + enc(token);
                String raw = httpRaw("GET", url, null);
                postSuccess(cb, raw != null && "true".equalsIgnoreCase(raw.trim()));
            } catch (Exception e) {
                postSuccess(cb, false);
            }
        });
    }

    /** Generic RTDB GET for a path like "study_room" or "friend_codes/ABC123". */
    public void fetchJson(String path, Callback<JSONObject> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/" + path + ".json?auth=" + enc(token);
                String raw = httpRaw("GET", url, null);
                if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
                    postSuccess(cb, null);
                } else {
                    postSuccess(cb, new JSONObject(raw));
                }
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    /** Generic RTDB PUT of a JSON body at path. */
    public void putJson(String path, JSONObject body, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/" + path + ".json?auth=" + enc(token);
                httpRaw("PUT", url, body.toString());
                postSuccess(cb, true);
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    /** Generic RTDB DELETE at path. */
    public void deleteJson(String path, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                String token = ensureFreshTokenSync();
                String url = RTDB_URL + "/" + path + ".json?auth=" + enc(token);
                httpRaw("DELETE", url, null);
                postSuccess(cb, true);
            } catch (Exception e) {
                postError(cb, e.getMessage());
            }
        });
    }

    private String ensureFreshTokenSync() throws Exception {
        String idToken = storage.getAuthIdToken();
        long exp = storage.getAuthExpiresAt();
        if (idToken != null && !idToken.isEmpty() && System.currentTimeMillis() < exp) {
            return idToken;
        }
        String refreshToken = storage.getAuthRefreshToken();
        if (refreshToken == null || refreshToken.isEmpty()) {
            throw new Exception("NOT_LOGGED_IN");
        }
        JSONObject body = new JSONObject();
        body.put("grant_type", "refresh_token");
        body.put("refresh_token", refreshToken);
        JSONObject res = httpJson("POST", TOKEN_URL, body.toString());
        String newId = res.getString("id_token");
        String newRt = res.optString("refresh_token", refreshToken);
        long expSec = res.optLong("expires_in", 3600L);
        String uid = res.optString("user_id", storage.getAuthUid());
        storage.saveAuthSession(uid, storage.getAuthEmail(), newId, newRt,
            System.currentTimeMillis() + (expSec - 60) * 1000L);
        return newId;
    }

    private AuthResult parseAuthResult(JSONObject res, String fallbackEmail) throws Exception {
        String uid = res.getString("localId");
        String email = res.optString("email", fallbackEmail);
        String idToken = res.getString("idToken");
        String refreshToken = res.getString("refreshToken");
        long expSec = res.optLong("expiresIn", 3600L);
        return new AuthResult(uid, email, idToken, refreshToken,
            System.currentTimeMillis() + (expSec - 60) * 1000L);
    }

    private JSONObject httpJson(String method, String urlStr, String body) throws Exception {
        String raw = httpRaw(method, urlStr, body);
        return new JSONObject(raw);
    }

    private String httpRaw(String method, String urlStr, String body) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(15000);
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
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            String text = readAll(is);
            if (code >= 200 && code < 300) return text;
            try {
                JSONObject err = new JSONObject(text);
                JSONObject eo = err.optJSONObject("error");
                if (eo != null) throw new Exception(eo.optString("message", "HTTP_" + code));
                String em = err.optString("error", "");
                if (!em.isEmpty()) throw new Exception(em);
            } catch (org.json.JSONException ignored) {}
            throw new Exception("HTTP_" + code);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        }
    }

    private String enc(String s) throws Exception {
        return URLEncoder.encode(s == null ? "" : s, "UTF-8");
    }

    private String friendlyError(String code) {
        if (code == null) return "অথেনটিকেশন ব্যর্থ হয়েছে।";
        String c = code.toUpperCase();
        if (c.contains("INVALID_PASSWORD") || c.contains("INVALID_LOGIN_CREDENTIALS") || c.contains("WRONG_PASSWORD"))
            return "ভুল ইমেইল বা পাসওয়ার্ড প্রদান করা হয়েছে।";
        if (c.contains("EMAIL_NOT_FOUND") || c.contains("USER_NOT_FOUND"))
            return "এই ইমেইলে কোনো একাউন্ট নেই। সাইন আপ করুন।";
        if (c.contains("EMAIL_EXISTS"))
            return "এই ইমেইলটি ইতিপূর্বে নিবন্ধিত হয়েছে। লগইন করুন।";
        if (c.contains("WEAK_PASSWORD"))
            return "পাসওয়ার্ডটি কমপক্ষে ৬ অক্ষরের হতে হবে।";
        if (c.contains("INVALID_EMAIL"))
            return "সঠিক ইমেইল অ্যাড্রেস লিখুন।";
        if (c.contains("TOO_MANY_ATTEMPTS"))
            return "অনেকবার ভুল চেষ্টা হয়েছে। কিছুক্ষণ পরে আবার চেষ্টা করুন।";
        if (c.contains("UNABLETO RESOLVE") || c.contains("UNKNOWNHOST") || c.contains("TIMEOUT"))
            return "ইন্টারনেট সংযোগ পরীক্ষা করুন।";
        return "ত্রুটি: " + code;
    }

    private <T> void postSuccess(Callback<T> cb, T result) {
        if (cb != null) main.post(() -> cb.onSuccess(result));
    }

    private <T> void postError(Callback<T> cb, String msg) {
        if (cb != null) main.post(() -> cb.onError(msg));
    }
}
