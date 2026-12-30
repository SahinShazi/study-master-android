package com.studymaster.hsc.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Firebase-first NCTB Bangladesh curriculum repository (no hardcoded bundled JSON).
 * - Full curriculum is loaded from Firebase RTDB (`/curriculum_data.json`) and cached locally
 *   in `filesDir/remote_nctb_curriculum.json`.
 * - The user's selected subjects + chapters are persisted independently in local storage
 *   (`filesDir/user_selected_syllabus.json`) so they always load instantaneously offline.
 */
public final class CurriculumRepository {
    public static final String SELECTED_SNAPSHOT_FILE = "user_selected_syllabus.json";

    public static class ClassDef {
        public final String id, name, shortName, badge;
        public final boolean hasGroups, hasReligion;
        public ClassDef(String id, String name, String shortName, String badge, boolean hasGroups, boolean hasReligion) {
            this.id = id; this.name = name; this.shortName = shortName; this.badge = badge;
            this.hasGroups = hasGroups; this.hasReligion = hasReligion;
        }
    }

    public static class GroupDef {
        public final String id, name, icon;
        public GroupDef(String id, String name, String icon) {
            this.id = id; this.name = name; this.icon = icon;
        }
    }

    public static class ReligionDef {
        public final String id, name;
        public ReligionDef(String id, String name) {
            this.id = id; this.name = name;
        }
    }

    public static class SubjectDef {
        public final SyllabusData.Subject subject;
        public final String group;      // common | science | humanities | business | religion | optional
        public final String religion;   // null or islam/hindu/buddhist/christian
        public final String tag;        // optional label e.g. "ঐচ্ছিক"
        public final boolean defaultOn;
        public final Set<String> classes;

        public SubjectDef(SyllabusData.Subject s, String group, String religion, String tag,
                          boolean defaultOn, Set<String> classes) {
            this.subject = s; this.group = group; this.religion = religion;
            this.tag = tag; this.defaultOn = defaultOn; this.classes = classes;
        }
    }

    public interface LoadCallback {
        void onDone(boolean success);
    }

    private static boolean loaded = false;
    private static final List<ClassDef> CLASSES = new ArrayList<>();
    private static final List<GroupDef> GROUPS = new ArrayList<>();
    private static final List<ReligionDef> RELIGIONS = new ArrayList<>();
    private static final List<String> BOARDS = new ArrayList<>();
    private static final List<SubjectDef> ALL_SUBJECTS = new ArrayList<>();
    private static final Map<String, SubjectDef> SUBJECT_MAP = new HashMap<>();
    private static final List<SyllabusData.Subject> LOCAL_SELECTED_SUBJECTS = new ArrayList<>();
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static synchronized boolean isLoaded() {
        return loaded && !ALL_SUBJECTS.isEmpty();
    }

    public static synchronized void init(Context ctx) {
        if (CLASSES.isEmpty()) seedMetaDefaults();
        loadSelectedSyllabusSnapshot(ctx);
        reloadWithRemoteIfPresent(ctx);
    }

    private static void seedMetaDefaults() {
        CLASSES.add(new ClassDef("c6", "ষষ্ঠ শ্রেণি", "Class 6", "৬ষ্ঠ", false, true));
        CLASSES.add(new ClassDef("c7", "সপ্তম শ্রেণি", "Class 7", "৭ম", false, true));
        CLASSES.add(new ClassDef("c8", "অষ্টম শ্রেণি", "Class 8", "৮ম", false, true));
        CLASSES.add(new ClassDef("ssc", "নবম-দশম (SSC)", "SSC", "SSC", true, true));
        CLASSES.add(new ClassDef("hsc", "একাদশ-দ্বাদশ (HSC)", "HSC", "HSC", true, false));
        GROUPS.add(new GroupDef("science", "বিজ্ঞান (Science)", "atom"));
        GROUPS.add(new GroupDef("humanities", "মানবিক (Humanities)", "book-open"));
        GROUPS.add(new GroupDef("business", "ব্যবসায় শিক্ষা (Business)", "coins"));
        RELIGIONS.add(new ReligionDef("islam", "ইসলাম ও নৈতিক শিক্ষা"));
        RELIGIONS.add(new ReligionDef("hindu", "হিন্দুধর্ম ও নৈতিক শিক্ষা"));
        RELIGIONS.add(new ReligionDef("buddhist", "বৌদ্ধধর্ম ও নৈতিক শিক্ষা"));
        RELIGIONS.add(new ReligionDef("christian", "খ্রিষ্টধর্ম ও নৈতিক শিক্ষা"));
        BOARDS.add("সাধারণ (NCTB)");
    }

    /**
     * Reloads full curriculum from local Firebase cache (`filesDir/remote_nctb_curriculum.json`).
     */
    public static synchronized void reloadWithRemoteIfPresent(Context ctx) {
        File remote = new File(ctx.getFilesDir(), RemoteConfigManager.REMOTE_CURR_FILE);
        if (!remote.exists()) return;
        try (FileInputStream fis = new FileInputStream(remote);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = fis.read(buf)) != -1) bos.write(buf, 0, r);
            JSONObject root = new JSONObject(new String(bos.toByteArray(), StandardCharsets.UTF_8));
            parseRoot(root);
        } catch (Exception ignored) {
            loaded = false;
        }
    }

    private static synchronized void parseRoot(JSONObject root) throws Exception {
        if (root == null || !root.has("subjects")) return;
        List<ClassDef> newClasses = new ArrayList<>();
        List<GroupDef> newGroups = new ArrayList<>();
        List<ReligionDef> newRels = new ArrayList<>();
        List<String> newBoards = new ArrayList<>();
        List<SubjectDef> newSubs = new ArrayList<>();
        Map<String, SubjectDef> newMap = new HashMap<>();

        JSONArray ca = root.optJSONArray("classes");
        if (ca != null) {
            for (int i = 0; i < ca.length(); i++) {
                JSONObject o = ca.getJSONObject(i);
                newClasses.add(new ClassDef(
                    o.getString("id"), o.getString("name"),
                    o.getString("shortName"), o.getString("badge"),
                    o.optBoolean("hasGroups", false), o.optBoolean("hasReligion", false)
                ));
            }
        }
        JSONArray ga = root.optJSONArray("groups");
        if (ga != null) {
            for (int i = 0; i < ga.length(); i++) {
                JSONObject o = ga.getJSONObject(i);
                newGroups.add(new GroupDef(o.getString("id"), o.getString("name"), o.optString("icon", "book-open")));
            }
        }
        JSONArray ra = root.optJSONArray("religions");
        if (ra != null) {
            for (int i = 0; i < ra.length(); i++) {
                JSONObject o = ra.getJSONObject(i);
                newRels.add(new ReligionDef(o.getString("id"), o.getString("name")));
            }
        }
        JSONArray ba = root.optJSONArray("boards");
        if (ba != null) {
            for (int i = 0; i < ba.length(); i++) newBoards.add(ba.getString(i));
        }
        JSONArray sa = root.optJSONArray("subjects");
        if (sa != null) {
            for (int i = 0; i < sa.length(); i++) {
                JSONObject o = sa.optJSONObject(i);
                if (o == null) continue;
                String sid = o.getString("id");
                String sname = o.getString("subject");
                String icon = o.optString("icon", "book-open");
                String group = o.optString("group", "common");
                String religion = o.has("religion") && !o.isNull("religion") ? o.optString("religion", null) : null;
                String tag = o.optString("tag", "");
                boolean defaultOn = o.optBoolean("defaultOn", false);
                Set<String> clsSet = new HashSet<>();
                JSONArray clArr = o.optJSONArray("classes");
                if (clArr != null) for (int j = 0; j < clArr.length(); j++) clsSet.add(clArr.getString(j));
                List<SyllabusData.Chapter> chapters = new ArrayList<>();
                JSONArray chArr = o.optJSONArray("chapters");
                if (chArr != null) {
                    for (int j = 0; j < chArr.length(); j++) {
                        JSONObject co = chArr.optJSONObject(j);
                        if (co == null) continue;
                        chapters.add(new SyllabusData.Chapter(co.getString("id"), co.getString("name"), sname, sid, icon));
                    }
                }
                SubjectDef def = new SubjectDef(new SyllabusData.Subject(sid, sname, icon, chapters), group, religion, tag, defaultOn, clsSet);
                newSubs.add(def);
                newMap.put(sid, def);
            }
        }

        if (!newClasses.isEmpty()) { CLASSES.clear(); CLASSES.addAll(newClasses); }
        if (!newGroups.isEmpty()) { GROUPS.clear(); GROUPS.addAll(newGroups); }
        if (!newRels.isEmpty()) { RELIGIONS.clear(); RELIGIONS.addAll(newRels); }
        if (!newBoards.isEmpty()) { BOARDS.clear(); BOARDS.addAll(newBoards); }
        ALL_SUBJECTS.clear(); ALL_SUBJECTS.addAll(newSubs);
        SUBJECT_MAP.clear(); SUBJECT_MAP.putAll(newMap);
        loaded = !ALL_SUBJECTS.isEmpty();
    }

    /**
     * Fetches the latest curriculum directly from Firebase RTDB, caches it locally,
     * and updates memory immediately.
     */
    public static void fetchFromFirebaseAsync(Context ctx, LoadCallback cb) {
        final Context appCtx = ctx.getApplicationContext();
        EXEC.execute(() -> {
            HttpURLConnection conn = null;
            boolean ok = false;
            try {
                URL url = new URL(Secrets.FIREBASE_RTDB_URL + "/curriculum_data.json");
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(20000);
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Accept", "application/json");
                if (conn.getResponseCode() >= 200 && conn.getResponseCode() < 300) {
                    try (InputStream is = conn.getInputStream();
                         BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                        String raw = sb.toString();
                        if (raw.contains("\"subjects\"")) {
                            JSONObject root = new JSONObject(raw);
                            try (FileOutputStream fos = new FileOutputStream(new File(appCtx.getFilesDir(), RemoteConfigManager.REMOTE_CURR_FILE))) {
                                fos.write(raw.getBytes(StandardCharsets.UTF_8));
                            }
                            parseRoot(root);
                            int ver = root.optInt("version", 0);
                            if (ver > 0) {
                                appCtx.getSharedPreferences("study_master_remote_cfg", Context.MODE_PRIVATE)
                                    .edit().putInt("remote_curr_ver", ver).apply();
                            }
                            ok = true;
                        }
                    }
                }
            } catch (Exception ignored) {
                ok = false;
            } finally {
                if (conn != null) conn.disconnect();
            }
            final boolean fOk = ok;
            if (cb != null) MAIN.post(() -> cb.onDone(fOk));
        });
    }

    /**
     * Persists the user's selected subjects and full chapters list to local storage
     * (`filesDir/user_selected_syllabus.json`) for instant offline-first access.
     */
    public static synchronized void saveSelectedSyllabusSnapshot(Context ctx, List<SyllabusData.Subject> subjects) {
        if (ctx == null || subjects == null || subjects.isEmpty()) return;
        try {
            JSONArray arr = new JSONArray();
            for (SyllabusData.Subject s : subjects) {
                JSONObject so = new JSONObject();
                so.put("id", s.id);
                so.put("subject", s.subject);
                so.put("icon", s.icon);
                JSONArray chArr = new JSONArray();
                for (SyllabusData.Chapter c : s.chapters) {
                    JSONObject co = new JSONObject();
                    co.put("id", c.id);
                    co.put("name", c.name);
                    chArr.put(co);
                }
                so.put("chapters", chArr);
                arr.put(so);
            }
            JSONObject root = new JSONObject();
            root.put("savedAt", System.currentTimeMillis());
            root.put("subjects", arr);
            try (FileOutputStream fos = new FileOutputStream(new File(ctx.getFilesDir(), SELECTED_SNAPSHOT_FILE))) {
                fos.write(root.toString().getBytes(StandardCharsets.UTF_8));
            }
            LOCAL_SELECTED_SUBJECTS.clear();
            LOCAL_SELECTED_SUBJECTS.addAll(subjects);
        } catch (Exception ignored) {}
    }

    private static synchronized void loadSelectedSyllabusSnapshot(Context ctx) {
        File f = new File(ctx.getFilesDir(), SELECTED_SNAPSHOT_FILE);
        if (!f.exists()) return;
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = fis.read(buf)) != -1) bos.write(buf, 0, r);
            JSONObject root = new JSONObject(new String(bos.toByteArray(), StandardCharsets.UTF_8));
            JSONArray sa = root.optJSONArray("subjects");
            if (sa == null || sa.length() == 0) return;
            List<SyllabusData.Subject> list = new ArrayList<>();
            for (int i = 0; i < sa.length(); i++) {
                JSONObject o = sa.optJSONObject(i);
                if (o == null) continue;
                String sid = o.getString("id");
                String sname = o.getString("subject");
                String icon = o.optString("icon", "book-open");
                List<SyllabusData.Chapter> chs = new ArrayList<>();
                JSONArray chArr = o.optJSONArray("chapters");
                if (chArr != null) {
                    for (int j = 0; j < chArr.length(); j++) {
                        JSONObject co = chArr.optJSONObject(j);
                        if (co == null) continue;
                        chs.add(new SyllabusData.Chapter(co.getString("id"), co.getString("name"), sname, sid, icon));
                    }
                }
                list.add(new SyllabusData.Subject(sid, sname, icon, chs));
            }
            if (!list.isEmpty()) {
                LOCAL_SELECTED_SUBJECTS.clear();
                LOCAL_SELECTED_SUBJECTS.addAll(list);
            }
        } catch (Exception ignored) {}
    }

    public static List<ClassDef> getClasses() { return CLASSES; }
    public static List<GroupDef> getGroups() { return GROUPS; }
    public static List<ReligionDef> getReligions() { return RELIGIONS; }
    public static List<String> getBoards() { return BOARDS; }

    public static ClassDef findClass(String classId) {
        for (ClassDef c : CLASSES) if (c.id.equals(classId)) return c;
        return CLASSES.isEmpty() ? null : CLASSES.get(CLASSES.size() - 1);
    }

    public static String getClassLabel(String classId) {
        ClassDef c = findClass(classId);
        return c != null ? c.shortName : "HSC";
    }

    public static String getClassBnName(String classId) {
        ClassDef c = findClass(classId);
        return c != null ? c.name : "একাদশ-দ্বাদশ (HSC)";
    }

    public static String getGroupLabel(String groupId) {
        for (GroupDef g : GROUPS) if (g.id.equals(groupId)) return g.name.split(" ")[0];
        return "";
    }

    public static boolean classHasGroups(String classId) {
        ClassDef c = findClass(classId);
        return c != null && c.hasGroups;
    }

    public static boolean classHasReligion(String classId) {
        ClassDef c = findClass(classId);
        return c != null && c.hasReligion;
    }

    public static List<SubjectDef> getAvailableSubjects(String classId, String groupId, String religionId) {
        List<SubjectDef> common = new ArrayList<>();
        List<SubjectDef> ownGroup = new ArrayList<>();
        List<SubjectDef> optional = new ArrayList<>();
        List<SubjectDef> otherGroups = new ArrayList<>();
        List<SubjectDef> religions = new ArrayList<>();
        boolean hasGrp = classHasGroups(classId);
        boolean hasSscGsci = false;
        for (SubjectDef s : ALL_SUBJECTS) {
            if (!s.classes.contains(classId)) continue;
            if ("ssc_gsci".equals(s.subject.id)) {
                hasSscGsci = true;
                break;
            }
        }
        for (SubjectDef s : ALL_SUBJECTS) {
            if (!s.classes.contains(classId)) continue;
            if (hasSscGsci && "ssc_gsci_b".equals(s.subject.id)) continue;

            if ("common".equals(s.group)) {
                common.add(s);
            } else if ("optional".equals(s.group)) {
                optional.add(s);
            } else if ("religion".equals(s.group)) {
                if (religionId != null && !religionId.isEmpty() && religionId.equals(s.religion)) {
                    religions.add(0, s);
                } else {
                    religions.add(s);
                }
            } else if (hasGrp && s.group.equals(groupId)) {
                ownGroup.add(s);
            } else {
                otherGroups.add(s);
            }
        }
        List<SubjectDef> out = new ArrayList<>();
        out.addAll(common);
        out.addAll(ownGroup);
        out.addAll(optional);
        out.addAll(otherGroups);
        out.addAll(religions);
        return out;
    }

    public static List<String> getDefaultSubjectIds(String classId, String groupId, String religionId) {
        List<String> ids = new ArrayList<>();
        boolean hasGrp = classHasGroups(classId);
        for (SubjectDef s : getAvailableSubjects(classId, groupId, religionId)) {
            if ("common".equals(s.group)) {
                if (s.defaultOn) ids.add(s.subject.id);
            } else if ("religion".equals(s.group)) {
                if (religionId != null && religionId.equals(s.religion)) ids.add(s.subject.id);
            } else if (hasGrp && s.group.equals(groupId) && s.defaultOn) {
                ids.add(s.subject.id);
            }
        }
        return ids;
    }

    public static synchronized List<SyllabusData.Subject> getSelectedSubjects(AcademicProfile ap, String legacyOpt) {
        if (ap != null && ap.selectedSubjectIds != null && !ap.selectedSubjectIds.isEmpty()) {
            if (loaded && !ALL_SUBJECTS.isEmpty()) {
                Set<String> chosen = new HashSet<>(ap.selectedSubjectIds);
                List<SyllabusData.Subject> out = new ArrayList<>();
                for (SubjectDef def : ALL_SUBJECTS) {
                    if (chosen.contains(def.subject.id)) {
                        out.add(def.subject);
                    }
                }
                if (!out.isEmpty()) return out;
            }
        }
        if (!LOCAL_SELECTED_SUBJECTS.isEmpty()) {
            return new ArrayList<>(LOCAL_SELECTED_SUBJECTS);
        }
        return SyllabusData.getActiveSyllabus(legacyOpt);
    }

    public static int countChaptersForIds(Set<String> ids) {
        int tot = 0;
        for (String id : ids) {
            SubjectDef d = SUBJECT_MAP.get(id);
            if (d != null) tot += d.subject.chapters.size();
        }
        return tot;
    }

    public static String buildHeaderSubtitle(AcademicProfile ap, int totalChapters) {
        if (ap == null) return "HSC " + SyllabusData.bn(totalChapters) + " অধ্যায় ট্র্যাকার";
        String cls = getClassLabel(ap.classLevel);
        String grp = classHasGroups(ap.classLevel) ? (" • " + getGroupLabel(ap.group)) : "";
        return cls + grp + " • " + SyllabusData.bn(totalChapters) + " অধ্যায়";
    }
}
