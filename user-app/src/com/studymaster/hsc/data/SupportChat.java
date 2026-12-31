package com.studymaster.hsc.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Support chat stored in Firebase RTDB at /support_threads/{threadId}.
 * threadId = uid when logged in, otherwise a persistent guest id.
 * Messages are push-keyed under /messages; admin replies set userSeenUpTo,
 * and the admin inbox badge uses unreadAdmin.
 */
public class SupportChat {

    public static class Msg {
        public String id = "", from = "user", text = "", image = "";
        public long ts = 0;
        public boolean seen = false;
    }

    public static class ThreadData {
        public String id = "";
        public String userName = "", userEmail = "", lastText = "";
        public long updatedAt = 0, userSeenUpTo = 0;
        public boolean unreadAdmin = false;
        public final List<Msg> messages = new ArrayList<>();
    }

    public interface Callback<T> {
        void onSuccess(T value);
        void onError(String message);
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static String threadId(StorageManager st) {
        if (st != null) {
            String uid = st.getAuthUid();
            if (uid != null && !uid.isEmpty()) return uid;
            String gid = st.getPrefString("support_guest_id", "");
            if (gid != null && !gid.isEmpty()) return gid;
            gid = "guest_" + UUID.randomUUID().toString().replace("-", "");
            st.putPrefString("support_guest_id", gid);
            return gid;
        }
        return "guest_anon";
    }

    public static void load(final StorageManager st, final Callback<ThreadData> cb) {
        final String tid = threadId(st);
        EXEC.execute(() -> {
            try {
                String raw = http("GET", base() + "/support_threads/" + tid + ".json", null);
                ThreadData td = parseThread(tid, raw);
                MAIN.post(() -> { if (cb != null) cb.onSuccess(td); });
            } catch (Exception e) {
                MAIN.post(() -> { if (cb != null) cb.onError(e.getMessage()); });
            }
        });
    }

    public static void send(final StorageManager st, final String text, final String image,
                            final String userName, final String userEmail, final Callback<Boolean> cb) {
        final String tid = threadId(st);
        EXEC.execute(() -> {
            try {
                long ts = System.currentTimeMillis();
                JSONObject m = new JSONObject();
                m.put("from", "user");
                m.put("text", text == null ? "" : text);
                if (image != null && !image.isEmpty()) m.put("image", image);
                m.put("ts", ts);
                m.put("seen", false);
                http("POST", base() + "/support_threads/" + tid + "/messages.json", m.toString());

                JSONObject meta = new JSONObject();
                meta.put("userName", (userName == null || userName.isEmpty()) ? "শিক্ষার্থী" : userName);
                meta.put("userEmail", userEmail == null ? "" : userEmail);
                meta.put("updatedAt", ts);
                meta.put("lastText", (text != null && !text.trim().isEmpty()) ? text.trim() : "[ছবি]");
                meta.put("unreadAdmin", true);
                http("PATCH", base() + "/support_threads/" + tid + ".json", meta.toString());

                MAIN.post(() -> { if (cb != null) cb.onSuccess(true); });
            } catch (Exception e) {
                MAIN.post(() -> { if (cb != null) cb.onError(e.getMessage()); });
            }
        });
    }

    static ThreadData parseThread(String tid, String raw) throws Exception {
        ThreadData td = new ThreadData();
        td.id = tid;
        if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) return td;
        JSONObject o = new JSONObject(raw);
        td.userName = o.optString("userName", "");
        td.userEmail = o.optString("userEmail", "");
        td.lastText = o.optString("lastText", "");
        td.updatedAt = o.optLong("updatedAt", 0);
        td.userSeenUpTo = o.optLong("userSeenUpTo", 0);
        td.unreadAdmin = o.optBoolean("unreadAdmin", false);
        Object mObj = o.opt("messages");
        if (mObj instanceof JSONObject) {
            JSONObject msgs = (JSONObject) mObj;
            Iterator<String> it = msgs.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONObject mo = msgs.optJSONObject(k);
                if (mo != null) td.messages.add(parseMsg(k, mo));
            }
        } else if (mObj instanceof JSONArray) {
            JSONArray arr = (JSONArray) mObj;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject mo = arr.optJSONObject(i);
                if (mo != null) td.messages.add(parseMsg(String.valueOf(i), mo));
            }
        }
        Collections.sort(td.messages, new Comparator<Msg>() {
            @Override public int compare(Msg a, Msg b) { return Long.compare(a.ts, b.ts); }
        });
        return td;
    }

    static Msg parseMsg(String key, JSONObject mo) {
        Msg m = new Msg();
        m.id = key;
        m.from = mo.optString("from", "user");
        m.text = mo.optString("text", "");
        m.image = mo.optString("image", "");
        m.ts = mo.optLong("ts", 0);
        m.seen = mo.optBoolean("seen", false);
        return m;
    }

    private static String base() { return Secrets.FIREBASE_RTDB_URL; }

    static String http(String method, String urlStr, String body) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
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
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (is != null) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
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
}
