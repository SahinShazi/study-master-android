package com.studymaster.admin.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AdminModels {
    public static final String[] DAY_NAMES = {
        "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার"
    };
    private static final String[] BN_DIGITS = {"০","১","২","৩","৪","৫","৬","৭","৮","৯"};

    public static String bn(Object obj) {
        if (obj == null) return "";
        String src = String.valueOf(obj);
        StringBuilder sb = new StringBuilder(src.length());
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (c >= '0' && c <= '9') sb.append(BN_DIGITS[c - '0']);
            else sb.append(c);
        }
        return sb.toString();
    }

    public static String sanitizeKey(String raw) {
        if (raw == null) return "";
        return raw.trim().toLowerCase().replaceAll("[^a-z0-9]", "_");
    }

    public static class RoutineItem {
        public String time, subject, teacher;
        public boolean isBreak;
        public RoutineItem(String time, String subject, String teacher, boolean isBreak) {
            this.time = time; this.subject = subject; this.teacher = teacher; this.isBreak = isBreak;
        }
    }

    public static class RoutineData {
        public String title = "ডিফল্ট ক্লাস রুটিন";
        public String subtitle = "";
        public String room = "";
        public String timeRange = "";
        public boolean isCustom = true;
        public long updatedAt = 0L;
        public Map<Integer, List<RoutineItem>> days = new LinkedHashMap<>();

        public RoutineData() {
            for (int i = 0; i < 7; i++) days.put(i, new ArrayList<>());
        }

        public boolean hasAnyClass() {
            for (List<RoutineItem> l : days.values()) if (l != null && !l.isEmpty()) return true;
            return false;
        }

        public int totalPeriods() {
            int n = 0;
            for (List<RoutineItem> l : days.values()) {
                if (l != null) for (RoutineItem it : l) if (!it.isBreak) n++;
            }
            return n;
        }

        public RoutineData copy() {
            RoutineData c = new RoutineData();
            c.title = title; c.subtitle = subtitle; c.room = room;
            c.timeRange = timeRange; c.isCustom = isCustom; c.updatedAt = updatedAt;
            for (int i = 0; i < 7; i++) {
                List<RoutineItem> src = days.get(i);
                List<RoutineItem> dst = new ArrayList<>();
                if (src != null) for (RoutineItem it : src)
                    dst.add(new RoutineItem(it.time, it.subject, it.teacher, it.isBreak));
                c.days.put(i, dst);
            }
            return c;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("title", title == null ? "" : title);
            o.put("subtitle", subtitle == null ? "" : subtitle);
            o.put("room", room == null ? "" : room);
            o.put("timeRange", timeRange == null ? "" : timeRange);
            o.put("isCustom", isCustom);
            o.put("updatedAt", updatedAt);
            JSONObject dObj = new JSONObject();
            for (int i = 0; i < 7; i++) {
                JSONArray arr = new JSONArray();
                List<RoutineItem> list = days.get(i);
                if (list != null) {
                    for (RoutineItem it : list) {
                        JSONObject io = new JSONObject();
                        io.put("time", it.time == null ? "" : it.time);
                        io.put("sub", it.subject == null ? "" : it.subject);
                        io.put("teacher", it.teacher == null ? "" : it.teacher);
                        io.put("isBreak", it.isBreak);
                        arr.put(io);
                    }
                }
                dObj.put(String.valueOf(i), arr);
            }
            o.put("days", dObj);
            return o;
        }

        public static RoutineData fromJson(JSONObject o) {
            if (o == null) return new RoutineData();
            RoutineData m = new RoutineData();
            m.title = o.optString("title", "ক্লাস রুটিন");
            m.subtitle = o.optString("subtitle", "");
            m.room = o.optString("room", "");
            m.timeRange = o.optString("timeRange", "");
            m.isCustom = o.optBoolean("isCustom", true);
            m.updatedAt = o.optLong("updatedAt", 0L);
            JSONObject dObj = o.optJSONObject("days");
            if (dObj != null) {
                for (int i = 0; i < 7; i++) {
                    List<RoutineItem> list = new ArrayList<>();
                    JSONArray arr = dObj.optJSONArray(String.valueOf(i));
                    if (arr != null) {
                        for (int j = 0; j < arr.length(); j++) {
                            JSONObject io = arr.optJSONObject(j);
                            if (io != null) {
                                list.add(new RoutineItem(
                                    io.optString("time", ""),
                                    io.optString("sub", ""),
                                    io.optString("teacher", "—"),
                                    io.optBoolean("isBreak", false)
                                ));
                            }
                        }
                    }
                    m.days.put(i, list);
                }
            }
            return m;
        }
    }

    public static class UserRecord {
        public String uid = "";
        public String fullName = "নাম নেই";
        public String email = "";
        public String college = "";
        public String roll = "—";
        public String reg = "—";
        public String batch = "";
        public String photoUrl = "";
        public String classLevel = "hsc";
        public String group = "science";
        public String board = "";
        public int subjectCount = 0;
        public int completedChapters = 0;
        public int completedSteps = 0;
        public long totalStudySeconds = 0L;
        public long todayStudySeconds = 0L;
        public int streak = 0;
        public String targetDate = "";
        public long lastRev = 0L;
        public boolean banned = false;
        public boolean hasCustomRoutine = false;
        public RoutineData routine = null;
        public JSONObject rawProfile = new JSONObject();
        public JSONObject rawAcademic = new JSONObject();
        public JSONObject rawData = new JSONObject();
    }

    public static class AdminAccount {
        public String key = "";
        public String name = "Admin";
        public String email = "";
        public String passwordHash = "";
        public String role = "admin"; // super | admin
        public long createdAt = 0L;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("name", name == null ? "Admin" : name);
            o.put("email", email == null ? "" : email.toLowerCase());
            o.put("passwordHash", passwordHash == null ? "" : passwordHash);
            o.put("role", role == null ? "admin" : role);
            o.put("createdAt", createdAt);
            return o;
        }

        public static AdminAccount fromJson(String key, JSONObject o) {
            AdminAccount a = new AdminAccount();
            a.key = key;
            a.name = o.optString("name", "Admin");
            a.email = o.optString("email", "").toLowerCase();
            a.passwordHash = o.optString("passwordHash", "");
            a.role = o.optString("role", "admin");
            a.createdAt = o.optLong("createdAt", 0L);
            return a;
        }
    }

    /** One contact/support link row (mirrors user-app /app_config/support). */
    public static class SupportLink {
        public String id = "", title = "", subtitle = "", url = "", icon = "", kind = "";
        public boolean enabled = true;
    }

    public static class Support {
        public boolean enabled = true;
        public String heroKicker = "কোনো সমস্যা বা পরামর্শ?";
        public String heroTitle = "আমাদের সাথে কথা বলুন";
        public String heroSubtitle = "যে মাধ্যমটি সহজ, সেটিতেই লিখুন";
        public String noteTitle = "লেখার সময় জানান";
        public String noteText = "কোন পেজে সমস্যা হচ্ছে, কী করছিলেন, আর সম্ভব হলে একটি স্ক্রিনশট দিন।";
        public java.util.List<SupportLink> links = new java.util.ArrayList<>();
    }

    /** Live study-room presence entry (/study_room/{uid}). */
    public static class RoomPresence {
        public String uid = "", name = "", subject = "", chapter = "", state = "";
        public long since = 0, updatedAt = 0;
    }

    // ---------- support chat ----------
    public static class SupportMsg {
        public String id = "", from = "user", text = "", image = "";
        public long ts = 0;
        public boolean seen = false;
    }

    public static class SupportThread {
        public String id = "";
        public String userName = "", userEmail = "", lastText = "";
        public long updatedAt = 0, userSeenUpTo = 0;
        public boolean unreadAdmin = false;
        public final java.util.List<SupportMsg> messages = new java.util.ArrayList<>();
        public int unreadCount() {
            int n = 0;
            for (SupportMsg m : messages) if ("user".equals(m.from) && m.ts > userSeenUpTo) n++;
            return n;
        }
    }

    public static class AppConfig {
        public boolean annActive = false;
        public String annId = "ann_1";
        public String annTitle = "ঘোষণা";
        public String annMessage = "";
        public String annType = "info";
        public String annActionUrl = "";

        public boolean maintActive = false;
        public String maintTitle = "রক্ষণাবেক্ষণ চলছে";
        public String maintMessage = "অ্যাপটি আপডেট করা হচ্ছে। কিছুক্ষণ পরে আবার চেষ্টা করুন।";

        public int updateCode = 9;
        public String updateName = "2.5.0";
        public String updateMessage = "";
        public String updateUrl = "";
        public boolean updateForce = false;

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
        public RoutineData defaultRoutine = null;
        public Support support = new Support();

        public JSONObject toJson() throws JSONException {
            JSONObject root = new JSONObject();

            JSONObject an = new JSONObject();
            an.put("active", annActive);
            an.put("id", annId);
            an.put("title", annTitle);
            an.put("message", annMessage);
            an.put("type", annType);
            an.put("actionUrl", annActionUrl);
            root.put("announcement", an);

            JSONObject mn = new JSONObject();
            mn.put("active", maintActive);
            mn.put("title", maintTitle);
            mn.put("message", maintMessage);
            root.put("maintenance", mn);

            JSONObject up = new JSONObject();
            up.put("latestVersionCode", updateCode);
            up.put("latestVersionName", updateName);
            up.put("message", updateMessage);
            up.put("downloadUrl", updateUrl);
            up.put("forceUpdate", updateForce);
            root.put("appUpdate", up);

            JSONObject br = new JSONObject();
            br.put("appName", appName);
            br.put("authorName", authorName);
            br.put("authorPhoto", authorPhoto == null ? "" : authorPhoto);
            br.put("authorQuote", authorQuote == null ? "" : authorQuote);
            br.put("tagline", tagline);
            root.put("branding", br);

            JSONObject ff = new JSONObject();
            ff.put("routineEnabled", routineEnabled);
            ff.put("timerEnabled", timerEnabled);
            ff.put("cloudSyncEnabled", cloudSyncEnabled);
            root.put("featureFlags", ff);

            JSONObject cu = new JSONObject();
            cu.put("version", curriculumVersion);
            cu.put("jsonUrl", curriculumJsonUrl);
            root.put("curriculum", cu);

            JSONObject sup = new JSONObject();
            sup.put("enabled", support != null && support.enabled);
            sup.put("heroKicker", support == null || support.heroKicker == null ? "" : support.heroKicker);
            sup.put("heroTitle", support == null || support.heroTitle == null ? "" : support.heroTitle);
            sup.put("heroSubtitle", support == null || support.heroSubtitle == null ? "" : support.heroSubtitle);
            sup.put("noteTitle", support == null || support.noteTitle == null ? "" : support.noteTitle);
            sup.put("noteText", support == null || support.noteText == null ? "" : support.noteText);
            JSONArray sarr = new JSONArray();
            if (support != null && support.links != null) {
                for (SupportLink l : support.links) {
                    JSONObject lo = new JSONObject();
                    lo.put("id", l.id == null ? "" : l.id);
                    lo.put("title", l.title == null ? "" : l.title);
                    lo.put("subtitle", l.subtitle == null ? "" : l.subtitle);
                    lo.put("url", l.url == null ? "" : l.url);
                    lo.put("icon", l.icon == null ? "" : l.icon);
                    lo.put("kind", l.kind == null ? "" : l.kind);
                    lo.put("enabled", l.enabled);
                    sarr.put(lo);
                }
            }
            sup.put("links", sarr);
            root.put("support", sup);

            if (defaultRoutine != null && defaultRoutine.hasAnyClass()) {
                root.put("defaultRoutine", defaultRoutine.toJson());
            } else {
                root.put("defaultRoutine", JSONObject.NULL);
            }
            return root;
        }

        private static SupportLink parseSupportLink(String id, JSONObject lo) {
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

        public static AppConfig fromJson(JSONObject o) {
            AppConfig c = new AppConfig();
            if (o == null) return c;
            JSONObject an = o.optJSONObject("announcement");
            if (an != null) {
                c.annActive = an.optBoolean("active", false);
                c.annId = an.optString("id", "ann_1");
                c.annTitle = an.optString("title", "ঘোষণা");
                c.annMessage = an.optString("message", "");
                c.annType = an.optString("type", "info");
                c.annActionUrl = an.optString("actionUrl", "");
            }
            JSONObject mn = o.optJSONObject("maintenance");
            if (mn != null) {
                c.maintActive = mn.optBoolean("active", false);
                c.maintTitle = mn.optString("title", c.maintTitle);
                c.maintMessage = mn.optString("message", c.maintMessage);
            }
            JSONObject up = o.optJSONObject("appUpdate");
            if (up != null) {
                c.updateCode = up.optInt("latestVersionCode", 7);
                c.updateName = up.optString("latestVersionName", "2.3.0");
                c.updateMessage = up.optString("message", "");
                c.updateUrl = up.optString("downloadUrl", "");
                c.updateForce = up.optBoolean("forceUpdate", false);
            }
            JSONObject br = o.optJSONObject("branding");
            if (br != null) {
                c.appName = br.optString("appName", "Study Master");
                c.authorName = br.optString("authorName", "শাহিন শাজী (Sahin Shazi)");
                c.authorPhoto = br.optString("authorPhoto", "");
                String aq2 = br.optString("authorQuote", "");
                if (!aq2.isEmpty()) c.authorQuote = aq2;
                c.tagline = br.optString("tagline", "");
            }
            JSONObject ff = o.optJSONObject("featureFlags");
            if (ff != null) {
                c.routineEnabled = ff.optBoolean("routineEnabled", true);
                c.timerEnabled = ff.optBoolean("timerEnabled", true);
                c.cloudSyncEnabled = ff.optBoolean("cloudSyncEnabled", true);
            }
            JSONObject cu = o.optJSONObject("curriculum");
            if (cu != null) {
                c.curriculumVersion = cu.optInt("version", 1);
                c.curriculumJsonUrl = cu.optString("jsonUrl", "");
            }
            JSONObject supo = o.optJSONObject("support");
            if (supo != null) {
                c.support.enabled = supo.optBoolean("enabled", true);
                c.support.heroKicker = supo.optString("heroKicker", c.support.heroKicker);
                c.support.heroTitle = supo.optString("heroTitle", c.support.heroTitle);
                c.support.heroSubtitle = supo.optString("heroSubtitle", c.support.heroSubtitle);
                c.support.noteTitle = supo.optString("noteTitle", c.support.noteTitle);
                c.support.noteText = supo.optString("noteText", c.support.noteText);
                java.util.List<SupportLink> links = new java.util.ArrayList<>();
                Object rawLinks = supo.opt("links");
                if (rawLinks instanceof JSONArray) {
                    JSONArray arr = (JSONArray) rawLinks;
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject lo = arr.optJSONObject(i);
                        if (lo != null) links.add(parseSupportLink(lo.optString("id", "link" + i), lo));
                    }
                } else if (rawLinks instanceof JSONObject) {
                    JSONObject map = (JSONObject) rawLinks;
                    java.util.Iterator<String> keys = map.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        JSONObject lo = map.optJSONObject(key);
                        if (lo != null) links.add(parseSupportLink(key, lo));
                    }
                }
                c.support.links = links;
            }
            JSONObject dr = o.optJSONObject("defaultRoutine");
            if (dr != null && dr.has("days")) {
                c.defaultRoutine = RoutineData.fromJson(dr);
            }
            return c;
        }
    }
}
