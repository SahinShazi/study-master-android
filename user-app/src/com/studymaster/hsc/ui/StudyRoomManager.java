package com.studymaster.hsc.ui;

import com.studymaster.hsc.data.FirebaseClient;
import com.studymaster.hsc.data.SyllabusData;
import com.studymaster.hsc.data.UserProfile;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * Study-room presence over Firebase RTDB:
 *  /study_room/{uid}      {name, subject, chapter, state, since, updatedAt}
 *  /friend_codes/{CODE}   {uid, name, updatedAt}
 *  /users/{uid}/friends/{friendUid} {name, code, addedAt}
 * Peers go stale after 3 minutes without heartbeat.
 */
public final class StudyRoomManager {
    public static final String STATE_STUDYING = "studying";
    public static final String STATE_PRESENT = "present";
    private static final long STALE_MS = 3 * 60 * 1000L;

    public static class Peer {
        public String uid = "", name = "", subject = "", chapter = "", state = "", code = "";
        public long since = 0, updatedAt = 0;
    }

    public static class FriendInfo {
        public String uid = "", name = "", code = "", photoUrl = "";
    }

    private StudyRoomManager() {}

    /** Stable 6-character friend code derived from the Firebase uid. */
    public static String myCode(String uid) {
        if (uid == null || uid.isEmpty()) return "";
        String clean = uid.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
        if (clean.length() >= 10) return clean.substring(4, 10);
        while (clean.length() < 6) clean = clean + clean;
        return clean.substring(0, 6);
    }

    public static String myName(AppHost host) {
        UserProfile p = host.profile();
        if (p == null) return "শিক্ষার্থী";
        if (p.fullName != null && !p.fullName.trim().isEmpty()) return p.fullName.trim();
        if (p.firstName != null && !p.firstName.trim().isEmpty()) return p.firstName.trim();
        return "শিক্ষার্থী";
    }

    private static final FirebaseClient.Callback<Boolean> IGNORE_BOOL = new FirebaseClient.Callback<Boolean>() {
        @Override public void onSuccess(Boolean r) {}
        @Override public void onError(String m) {}
    };

    /** Publish/refresh my friend-code registry entry (fire-and-forget). */
    public static String ensureMyCode(AppHost host) {
        String uid = host.firebase().getCurrentUid();
        if (uid == null || uid.isEmpty()) return "";
        String code = myCode(uid);
        try {
            JSONObject body = new JSONObject();
            body.put("uid", uid);
            body.put("name", myName(host));
            body.put("updatedAt", System.currentTimeMillis());
            host.firebase().putJson("friend_codes/" + code, body, IGNORE_BOOL);
        } catch (Exception ignored) {}
        return code;
    }

    /** Publish my presence. state: studying | present. */
    public static void registerPresence(AppHost host, String state, long sinceMs) {
        String uid = host.firebase().getCurrentUid();
        if (uid == null || uid.isEmpty() || !host.firebase().isOnline()) return;
        try {
            JSONObject body = new JSONObject();
            body.put("name", myName(host));
            String cid = host.state().focusChapterId;
            SyllabusData.Chapter c = (cid != null && !cid.isEmpty()) ? host.chapterIndex().get(cid) : null;
            body.put("subject", c != null ? UiKit.baseSubject(c.subject) : "");
            body.put("chapter", c != null ? UiKit.chapterShortName(c.name) : "");
            body.put("state", state);
            body.put("since", sinceMs > 0 ? sinceMs : System.currentTimeMillis());
            body.put("updatedAt", System.currentTimeMillis());
            host.firebase().putJson("study_room/" + uid, body, IGNORE_BOOL);
        } catch (Exception ignored) {}
    }

    public static void leave(AppHost host) {
        String uid = host.firebase().getCurrentUid();
        if (uid == null || uid.isEmpty()) return;
        host.firebase().deleteJson("study_room/" + uid, IGNORE_BOOL);
    }

    /** Live peers (fresh heartbeats only), excluding me, studying first. */
    public static void fetchPeers(final AppHost host, final FirebaseClient.Callback<List<Peer>> cb) {
        host.firebase().fetchJson("study_room", new FirebaseClient.Callback<JSONObject>() {
            @Override public void onSuccess(JSONObject root) {
                List<Peer> out = new ArrayList<>();
                String myUid = host.firebase().getCurrentUid();
                if (root != null) {
                    long now = System.currentTimeMillis();
                    Iterator<String> keys = root.keys();
                    while (keys.hasNext()) {
                        String uid = keys.next();
                        if (uid.equals(myUid)) continue;
                        JSONObject o = root.optJSONObject(uid);
                        if (o == null) continue;
                        long upd = o.optLong("updatedAt", 0);
                        if (upd <= 0 || now - upd > STALE_MS) continue;
                        Peer p = new Peer();
                        p.uid = uid;
                        p.name = o.optString("name", "শিক্ষার্থী");
                        p.subject = o.optString("subject", "");
                        p.chapter = o.optString("chapter", "");
                        p.state = o.optString("state", STATE_PRESENT);
                        p.since = o.optLong("since", upd);
                        p.updatedAt = upd;
                        out.add(p);
                    }
                }
                Collections.sort(out, new Comparator<Peer>() {
                    @Override public int compare(Peer a, Peer b) {
                        boolean as = STATE_STUDYING.equals(a.state);
                        boolean bs = STATE_STUDYING.equals(b.state);
                        if (as != bs) return as ? -1 : 1;
                        return Long.compare(a.since, b.since);
                    }
                });
                if (cb != null) cb.onSuccess(out);
            }
            @Override public void onError(String message) {
                if (cb != null) cb.onError(message);
            }
        });
    }

    /** My saved friends from /users/{uid}/friends. */
    public static void fetchFriends(final AppHost host, final FirebaseClient.Callback<List<Peer>> cb) {
        String uid = host.firebase().getCurrentUid();
        if (uid == null || uid.isEmpty()) {
            if (cb != null) cb.onSuccess(new ArrayList<Peer>());
            return;
        }
        host.firebase().fetchJson("users/" + uid + "/friends", new FirebaseClient.Callback<JSONObject>() {
            @Override public void onSuccess(JSONObject root) {
                List<Peer> out = new ArrayList<>();
                if (root != null) {
                    Iterator<String> keys = root.keys();
                    while (keys.hasNext()) {
                        String fuid = keys.next();
                        JSONObject o = root.optJSONObject(fuid);
                        Peer p = new Peer();
                        p.uid = fuid;
                        p.name = o != null ? o.optString("name", "বন্ধু") : "বন্ধু";
                        p.code = o != null ? o.optString("code", "") : "";
                        p.state = "";
                        out.add(p);
                    }
                }
                Collections.sort(out, Comparator.comparing(p -> p.name));
                if (cb != null) cb.onSuccess(out);
            }
            @Override public void onError(String message) {
                if (cb != null) cb.onError(message);
            }
        });
    }

    /** Look up a friend by their 6-character code, then load their profile. */
    public static void lookupCode(final AppHost host, String rawCode, final FirebaseClient.Callback<FriendInfo> cb) {
        final String code = rawCode == null ? "" : rawCode.trim().toUpperCase()
            .replaceAll("[^A-Z0-9]", "");
        if (code.length() < 4) {
            if (cb != null) cb.onError("সঠিক কোড দিন");
            return;
        }
        host.firebase().fetchJson("friend_codes/" + code, new FirebaseClient.Callback<JSONObject>() {
            @Override public void onSuccess(JSONObject node) {
                String uid = node != null ? node.optString("uid", "") : "";
                if (uid.isEmpty()) {
                    if (cb != null) cb.onError("এই কোডের কোনো শিক্ষার্থী পাওয়া যায়নি");
                    return;
                }
                host.firebase().fetchProfile(uid, new FirebaseClient.Callback<UserProfile>() {
                    @Override public void onSuccess(UserProfile prof) {
                        FriendInfo info = new FriendInfo();
                        info.uid = uid;
                        info.code = code;
                        info.name = prof != null && prof.fullName != null && !prof.fullName.isEmpty()
                            ? prof.fullName : (node != null ? node.optString("name", "বন্ধু") : "বন্ধু");
                        info.photoUrl = prof != null && prof.photoUrl != null ? prof.photoUrl : "";
                        if (cb != null) cb.onSuccess(info);
                    }
                    @Override public void onError(String message) {
                        FriendInfo info = new FriendInfo();
                        info.uid = uid;
                        info.code = code;
                        info.name = node != null ? node.optString("name", "বন্ধু") : "বন্ধু";
                        if (cb != null) cb.onSuccess(info);
                    }
                });
            }
            @Override public void onError(String message) {
                if (cb != null) cb.onError("এই কোডের কোনো শিক্ষার্থী পাওয়া যায়নি");
            }
        });
    }

    public static void addFriend(final AppHost host, FriendInfo info, final FirebaseClient.Callback<Boolean> cb) {
        String uid = host.firebase().getCurrentUid();
        if (uid == null || uid.isEmpty() || info == null || info.uid.isEmpty()) {
            if (cb != null) cb.onError("লগইন করে বন্ধু যোগ করুন");
            return;
        }
        try {
            JSONObject body = new JSONObject();
            body.put("name", info.name);
            body.put("code", info.code);
            body.put("addedAt", System.currentTimeMillis());
            host.firebase().putJson("users/" + uid + "/friends/" + info.uid, body, cb);
        } catch (Exception e) {
            if (cb != null) cb.onError(e.getMessage());
        }
    }
}
