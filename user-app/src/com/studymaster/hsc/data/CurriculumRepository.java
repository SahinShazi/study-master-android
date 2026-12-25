package com.studymaster.hsc.data;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads the complete offline NCTB Bangladesh curriculum database (Class 6 -> HSC).
 * 101 subjects, 976 chapters. 100% ID-compatible with original HSC Science/Econ tracker.
 */
public final class CurriculumRepository {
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

    private static boolean loaded = false;
    private static final List<ClassDef> CLASSES = new ArrayList<>();
    private static final List<GroupDef> GROUPS = new ArrayList<>();
    private static final List<ReligionDef> RELIGIONS = new ArrayList<>();
    private static final List<String> BOARDS = new ArrayList<>();
    private static final List<SubjectDef> ALL_SUBJECTS = new ArrayList<>();
    private static final Map<String, SubjectDef> SUBJECT_MAP = new HashMap<>();

    public static synchronized void init(Context ctx) {
        if (loaded) return;
        try (InputStream is = ctx.getAssets().open("curriculum/nctb_curriculum.json");
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = is.read(buf)) != -1) bos.write(buf, 0, r);
            JSONObject root = new JSONObject(new String(bos.toByteArray(), StandardCharsets.UTF_8));

            JSONArray ca = root.optJSONArray("classes");
            if (ca != null) {
                for (int i = 0; i < ca.length(); i++) {
                    JSONObject o = ca.getJSONObject(i);
                    CLASSES.add(new ClassDef(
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
                    GROUPS.add(new GroupDef(o.getString("id"), o.getString("name"), o.optString("icon", "book-open")));
                }
            }
            JSONArray ra = root.optJSONArray("religions");
            if (ra != null) {
                for (int i = 0; i < ra.length(); i++) {
                    JSONObject o = ra.getJSONObject(i);
                    RELIGIONS.add(new ReligionDef(o.getString("id"), o.getString("name")));
                }
            }
            JSONArray ba = root.optJSONArray("boards");
            if (ba != null) {
                for (int i = 0; i < ba.length(); i++) BOARDS.add(ba.getString(i));
            }
            JSONArray sa = root.optJSONArray("subjects");
            if (sa != null) {
                for (int i = 0; i < sa.length(); i++) {
                    JSONObject o = sa.getJSONObject(i);
                    String sid = o.getString("id");
                    String sname = o.getString("subject");
                    String icon = o.optString("icon", "book-open");
                    String group = o.optString("group", "common");
                    String religion = o.has("religion") && !o.isNull("religion") ? o.optString("religion", null) : null;
                    String tag = o.optString("tag", "");
                    boolean defaultOn = o.optBoolean("defaultOn", false);

                    Set<String> clsSet = new HashSet<>();
                    JSONArray clArr = o.optJSONArray("classes");
                    if (clArr != null) {
                        for (int j = 0; j < clArr.length(); j++) clsSet.add(clArr.getString(j));
                    }

                    List<SyllabusData.Chapter> chapters = new ArrayList<>();
                    JSONArray chArr = o.optJSONArray("chapters");
                    if (chArr != null) {
                        for (int j = 0; j < chArr.length(); j++) {
                            JSONObject co = chArr.getJSONObject(j);
                            chapters.add(new SyllabusData.Chapter(
                                co.getString("id"), co.getString("name"), sname, sid, icon
                            ));
                        }
                    }
                    SubjectDef def = new SubjectDef(
                        new SyllabusData.Subject(sid, sname, icon, chapters),
                        group, religion, tag, defaultOn, clsSet
                    );
                    ALL_SUBJECTS.add(def);
                    SUBJECT_MAP.put(sid, def);
                }
            }
            loaded = true;
        } catch (Exception e) {
            // Fallback to built-in HSC syllabus if JSON load ever fails
            loaded = false;
        }
    }

    /**
     * Reloads curriculum seamlessly if Firebase Remote Config pushed an updated NCTB JSON file.
     */
    public static synchronized void reloadWithRemoteIfPresent(Context ctx) {
        java.io.File remote = new java.io.File(ctx.getFilesDir(), RemoteConfigManager.REMOTE_CURR_FILE);
        if (!remote.exists()) return;
        try (java.io.FileInputStream fis = new java.io.FileInputStream(remote);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = fis.read(buf)) != -1) bos.write(buf, 0, r);
            JSONObject root = new JSONObject(new String(bos.toByteArray(), StandardCharsets.UTF_8));
            if (!root.has("subjects")) return;
            CLASSES.clear(); GROUPS.clear(); RELIGIONS.clear(); BOARDS.clear();
            ALL_SUBJECTS.clear(); SUBJECT_MAP.clear();
            loaded = false;

            JSONArray ca = root.optJSONArray("classes");
            if (ca != null) {
                for (int i = 0; i < ca.length(); i++) {
                    JSONObject o = ca.getJSONObject(i);
                    CLASSES.add(new ClassDef(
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
                    GROUPS.add(new GroupDef(o.getString("id"), o.getString("name"), o.optString("icon", "book-open")));
                }
            }
            JSONArray ra = root.optJSONArray("religions");
            if (ra != null) {
                for (int i = 0; i < ra.length(); i++) {
                    JSONObject o = ra.getJSONObject(i);
                    RELIGIONS.add(new ReligionDef(o.getString("id"), o.getString("name")));
                }
            }
            JSONArray ba = root.optJSONArray("boards");
            if (ba != null) {
                for (int i = 0; i < ba.length(); i++) BOARDS.add(ba.getString(i));
            }
            JSONArray sa = root.optJSONArray("subjects");
            if (sa != null) {
                for (int i = 0; i < sa.length(); i++) {
                    JSONObject o = sa.getJSONObject(i);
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
                            JSONObject co = chArr.getJSONObject(j);
                            chapters.add(new SyllabusData.Chapter(co.getString("id"), co.getString("name"), sname, sid, icon));
                        }
                    }
                    SubjectDef def = new SubjectDef(new SyllabusData.Subject(sid, sname, icon, chapters), group, religion, tag, defaultOn, clsSet);
                    ALL_SUBJECTS.add(def);
                    SUBJECT_MAP.put(sid, def);
                }
            }
            loaded = true;
        } catch (Exception ignored) {
            loaded = false;
            init(ctx);
        }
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
        List<SubjectDef> out = new ArrayList<>();
        boolean hasGrp = classHasGroups(classId);
        for (SubjectDef s : ALL_SUBJECTS) {
            if (!s.classes.contains(classId)) continue;
            if ("common".equals(s.group) || "optional".equals(s.group)) {
                out.add(s);
            } else if ("religion".equals(s.group)) {
                if (religionId == null || religionId.isEmpty() || religionId.equals(s.religion)) {
                    out.add(s);
                }
            } else if (hasGrp) {
                if (s.group.equals(groupId)) out.add(s);
            }
        }
        return out;
    }

    public static List<String> getDefaultSubjectIds(String classId, String groupId, String religionId) {
        List<String> ids = new ArrayList<>();
        for (SubjectDef s : getAvailableSubjects(classId, groupId, religionId)) {
            if ("common".equals(s.group) || "religion".equals(s.group)) {
                if ("religion".equals(s.group)) {
                    if (religionId != null && religionId.equals(s.religion)) ids.add(s.subject.id);
                } else if (s.defaultOn) {
                    ids.add(s.subject.id);
                }
            } else if (s.defaultOn) {
                ids.add(s.subject.id);
            }
        }
        return ids;
    }

    public static List<SyllabusData.Subject> getSelectedSubjects(AcademicProfile ap, String legacyOpt) {
        if (!loaded || ALL_SUBJECTS.isEmpty()) {
            return SyllabusData.getActiveSyllabus(legacyOpt);
        }
        if (ap == null || ap.selectedSubjectIds == null || ap.selectedSubjectIds.isEmpty()) {
            return SyllabusData.getActiveSyllabus(legacyOpt);
        }
        Set<String> chosen = new HashSet<>(ap.selectedSubjectIds);
        List<SyllabusData.Subject> out = new ArrayList<>();
        // Preserve curriculum order
        for (SubjectDef def : ALL_SUBJECTS) {
            if (chosen.contains(def.subject.id)) {
                out.add(def.subject);
            }
        }
        if (out.isEmpty()) return SyllabusData.getActiveSyllabus(legacyOpt);
        return out;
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
