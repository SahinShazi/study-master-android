package com.studymaster.hsc.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dynamic Class Routine Engine:
 * Priority order:
 *   1. User's own custom routine (local cache + Firebase `/users/{uid}/routine`)
 *   2. Admin global default routine (cached from Firebase `/app_config/defaultRoutine`)
 *   3. Built-in Charfashion Govt College Room 54 default routine (SyllabusData.COLLEGE_ROUTINE)
 */
public class RoutineManager {
    public static final String[] DAY_NAMES = {
        "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার"
    };

    private static final String PREFS = "study_master_routine_prefs";
    private static final String KEY_PROMPTED = "routine_prompted_";
    private static final String ADMIN_DEFAULT_FILE = "admin_default_routine.json";

    public static class CustomMeta {
        public String title = "আমার ক্লাস রুটিন";
        public String subtitle = "ব্যক্তিগত সময়সূচি";
        public String room = "";
        public String timeRange = "";
        public boolean isCustom = false;
        public long updatedAt = 0L;
        public Map<Integer, List<SyllabusData.RoutineItem>> days = new LinkedHashMap<>();

        public CustomMeta() {
            for (int i = 0; i < 7; i++) days.put(i, new ArrayList<>());
        }

        public boolean hasAnyClass() {
            for (List<SyllabusData.RoutineItem> list : days.values()) {
                if (list != null && !list.isEmpty()) return true;
            }
            return false;
        }

        public CustomMeta copy() {
            CustomMeta c = new CustomMeta();
            c.title = title; c.subtitle = subtitle; c.room = room;
            c.timeRange = timeRange; c.isCustom = isCustom; c.updatedAt = updatedAt;
            for (int i = 0; i < 7; i++) {
                List<SyllabusData.RoutineItem> src = days.get(i);
                List<SyllabusData.RoutineItem> dst = new ArrayList<>();
                if (src != null) {
                    for (SyllabusData.RoutineItem it : src) {
                        dst.add(new SyllabusData.RoutineItem(it.time, it.subject, it.teacher, it.isBreak));
                    }
                }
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
                List<SyllabusData.RoutineItem> list = days.get(i);
                JSONArray arr = new JSONArray();
                if (list != null) {
                    for (SyllabusData.RoutineItem it : list) {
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

        public static CustomMeta fromJson(JSONObject o) {
            if (o == null) return null;
            CustomMeta m = new CustomMeta();
            m.title = o.optString("title", "আমার ক্লাস রুটিন");
            m.subtitle = o.optString("subtitle", "ব্যক্তিগত সময়সূচি");
            m.room = o.optString("room", "");
            m.timeRange = o.optString("timeRange", "");
            m.isCustom = o.optBoolean("isCustom", true);
            m.updatedAt = o.optLong("updatedAt", 0L);
            JSONObject dObj = o.optJSONObject("days");
            if (dObj != null) {
                for (int i = 0; i < 7; i++) {
                    List<SyllabusData.RoutineItem> list = new ArrayList<>();
                    JSONArray arr = dObj.optJSONArray(String.valueOf(i));
                    if (arr != null) {
                        for (int j = 0; j < arr.length(); j++) {
                            JSONObject io = arr.optJSONObject(j);
                            if (io != null) {
                                list.add(new SyllabusData.RoutineItem(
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

    private final Context ctx;
    private final SharedPreferences prefs;
    private final StorageManager storage;

    public RoutineManager(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.prefs = this.ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.storage = new StorageManager(this.ctx);
    }

    public boolean wasPrompted(String uid) {
        return prefs.getBoolean(KEY_PROMPTED + sanitize(uid), false);
    }

    public void setPrompted(String uid, boolean v) {
        prefs.edit().putBoolean(KEY_PROMPTED + sanitize(uid), v).apply();
    }

    public CustomMeta loadUserRoutine(String uid) {
        String raw = readFile("routine_" + sanitize(uid) + ".json");
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return CustomMeta.fromJson(new JSONObject(raw));
        } catch (Exception e) {
            return null;
        }
    }

    public void saveUserRoutine(String uid, CustomMeta meta) {
        if (meta == null) return;
        try {
            writeFile("routine_" + sanitize(uid) + ".json", meta.toJson().toString());
        } catch (Exception ignored) {}
    }

    public void clearUserRoutine(String uid) {
        File f = new File(ctx.getFilesDir(), "routine_" + sanitize(uid) + ".json");
        if (f.exists()) f.delete();
    }

    public CustomMeta loadAdminDefault() {
        String raw = readFile(ADMIN_DEFAULT_FILE);
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return CustomMeta.fromJson(new JSONObject(raw));
        } catch (Exception e) {
            return null;
        }
    }

    public void saveAdminDefault(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty() || "null".equals(rawJson.trim())) {
            File f = new File(ctx.getFilesDir(), ADMIN_DEFAULT_FILE);
            if (f.exists()) f.delete();
            return;
        }
        writeFile(ADMIN_DEFAULT_FILE, rawJson);
    }

    public static CustomMeta builtInDefault() {
        CustomMeta m = new CustomMeta();
        m.title = "বিজ্ঞান বিভাগ • একাদশ শ্রেণি";
        m.subtitle = "ক্লাস রুটিন • চরফ্যাশন সরকারি কলেজ";
        m.room = "রুম নং ৫৪";
        m.timeRange = "৯:০০ – ১:৫০";
        m.isCustom = false;
        for (Map.Entry<Integer, SyllabusData.DayRoutine> e : SyllabusData.COLLEGE_ROUTINE.entrySet()) {
            List<SyllabusData.RoutineItem> copy = new ArrayList<>();
            for (SyllabusData.RoutineItem it : e.getValue().classes) {
                copy.add(new SyllabusData.RoutineItem(it.time, it.subject, it.teacher, it.isBreak));
            }
            m.days.put(e.getKey(), copy);
        }
        return m;
    }

    /**
     * Dynamic routine generated from the student's selected subjects/group:
     * 6 classes/day (Sun–Thu), rotating through the selected subject list.
     * Teachers are reused from existing routine data when the subject matches.
     */
    public CustomMeta dynamicRoutineFor(String uid) {
        try {
            AppState st = storage.loadState(uid);
            if (st == null) st = storage.loadState(null);
            AcademicProfile ap = (st != null && st.academic != null)
                ? st.academic : AcademicProfile.defaultHsc(storage.getOptionalSubject());
            List<SyllabusData.Subject> subjects =
                CurriculumRepository.getSelectedSubjects(ap, storage.getOptionalSubject());
            if (subjects == null || subjects.isEmpty()) return null;

            CustomMeta m = new CustomMeta();
            String cls = CurriculumRepository.getClassBnName(ap.classLevel);
            String grp = CurriculumRepository.classHasGroups(ap.classLevel)
                ? CurriculumRepository.getGroupLabel(ap.group) : "";
            m.title = grp.isEmpty() ? cls : cls + " • " + grp;
            m.subtitle = "আমার সাবজেক্ট অনুযায়ী তৈরি";
            m.room = "";
            m.timeRange = "৯:০০ – ১:৫০";
            m.isCustom = false;

            String[] times = {"৯.০০–৯.৪৫", "৯.৪৫–১০.৩০", "১০.৩০–১১.১৫",
                              "১১.৩৫–১২.২০", "১২.২০–১.০৫", "১.০৫–১.৫০"};
            int n = subjects.size();
            for (int day = 0; day < 5; day++) { // Sun–Thu; Fri/Sat weekly off
                List<SyllabusData.RoutineItem> items = new ArrayList<>();
                int start = (day * 3) % n;
                for (int p = 0; p < 6; p++) {
                    SyllabusData.Subject sub = subjects.get((start + p) % n);
                    items.add(new SyllabusData.RoutineItem(
                        times[p], sub.subject, teacherFor(sub.subject), false));
                    if (p == 2) {
                        items.add(new SyllabusData.RoutineItem("১১.১৫–১১.৩৫", "বিরতি", "—", true));
                    }
                }
                m.days.put(day, items);
            }
            return m;
        } catch (Exception e) {
            return null;
        }
    }

    private String teacherFor(String subjectName) {
        try {
            CustomMeta[] sources = new CustomMeta[] { loadAdminDefault(), builtInDefault() };
            for (CustomMeta src : sources) {
                if (src == null) continue;
                for (List<SyllabusData.RoutineItem> list : src.days.values()) {
                    if (list == null) continue;
                    for (SyllabusData.RoutineItem it : list) {
                        if (it.isBreak || it.teacher == null || it.teacher.trim().isEmpty()
                            || "—".equals(it.teacher.trim())) continue;
                        String key = it.subject == null ? "" : it.subject.replaceAll("-.*$", "").trim();
                        if (!key.isEmpty() && (subjectName.startsWith(key) || key.startsWith(subjectName))) {
                            return it.teacher;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return "—";
    }

    /**
     * Returns the effective routine for the given user
     * (Custom -> Dynamic from selected subjects -> Admin Default -> Built-in Default).
     */
    public CustomMeta getEffectiveRoutine(String uid) {
        CustomMeta user = loadUserRoutine(uid);
        if (user != null && user.isCustom && user.hasAnyClass()) return user;
        CustomMeta dynamic = dynamicRoutineFor(uid);
        if (dynamic != null && dynamic.hasAnyClass()) return dynamic;
        CustomMeta admin = loadAdminDefault();
        if (admin != null && admin.hasAnyClass()) return admin;
        return builtInDefault();
    }

    public List<SyllabusData.RoutineItem> getClassesForDay(String uid, int dayIdx) {
        CustomMeta m = getEffectiveRoutine(uid);
        List<SyllabusData.RoutineItem> list = m.days.get(dayIdx);
        return list != null ? list : new ArrayList<>();
    }

    private String sanitize(String uid) {
        return (uid == null || uid.trim().isEmpty()) ? "guest" : uid.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    private String readFile(String name) {
        File f = new File(ctx.getFilesDir(), name);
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
        try (FileOutputStream fos = new FileOutputStream(new File(ctx.getFilesDir(), name))) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }
}
