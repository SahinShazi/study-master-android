package com.studymaster.hsc.classes;

import android.content.Context;

import com.studymaster.hsc.data.SyllabusData;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ClassesStore {
    public final List<ClassesModels.Subject> subjects = new ArrayList<>();
    public final List<ClassesModels.Topic> topics = new ArrayList<>();
    public final List<ClassesModels.Cls> classes = new ArrayList<>();
    public final List<ClassesModels.Note> notes = new ArrayList<>();
    public final List<ClassesModels.Session> sessions = new ArrayList<>();
    public long lastBackupAt = 0;
    private final File file;
    public interface SyncSink { void push(JSONObject data); }
    private volatile SyncSink syncSink;
    private volatile int syncGen = 0;
    private static ClassesStore instance;

    public static synchronized ClassesStore get(Context c) {
        if (instance == null) instance = new ClassesStore(c);
        return instance;
    }
    public void setSyncSink(SyncSink s) { syncSink = s; }

    public ClassesStore(Context c) {
        file = new File(c.getFilesDir(), "classes_data.json");
        load();
    }
    private void notifySync() {
        final SyncSink s = syncSink;
        if (s == null) return;
        final int g = ++syncGen;
        new Thread(() -> {
            try { Thread.sleep(2500); } catch (InterruptedException ignored) {}
            if (g != syncGen) return;
            synchronized (ClassesStore.this) { s.push(toJsonObj()); }
        }).start();
    }
    public void resetEmpty() {
        subjects.clear(); topics.clear(); classes.clear(); notes.clear(); sessions.clear();
        lastBackupAt = 0;
        save();
    }

    public void pushNow() {
        final SyncSink s = syncSink;
        if (s != null) new Thread(() -> s.push(toJsonObj())).start();
    }

    public static final int HISTORY_KEEP_DAYS = 3;

    public static long startOfDayMs(int daysAgo) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (daysAgo != 0) cal.add(Calendar.DAY_OF_YEAR, -daysAgo);
        return cal.getTimeInMillis();
    }

    public static long historyCutoffMs() {
        return startOfDayMs(HISTORY_KEEP_DAYS - 1);
    }

    /** Keep only the last 3 calendar days of watch history. Returns true if any old entries were deleted. */
    public boolean pruneOldSessions() {
        long cutoff = historyCutoffMs();
        int before = sessions.size();
        for (int i = sessions.size() - 1; i >= 0; i--) {
            ClassesModels.Session s = sessions.get(i);
            if (s == null || s.startedAt < cutoff) {
                sessions.remove(i);
            }
        }
        return sessions.size() != before;
    }

    // ---------- persistence ----------
    public JSONObject toJsonObj() {
        pruneOldSessions();
        JSONObject root = new JSONObject();
        try {
            root.put("version", 1);
            root.put("lastBackupAt", lastBackupAt);
            root.put("updatedAt", System.currentTimeMillis());
            JSONArray a = new JSONArray();
            for (ClassesModels.Subject s : subjects) a.put(s.toJson());
            root.put("subjects", a);
            a = new JSONArray();
            for (ClassesModels.Topic t : topics) a.put(t.toJson());
            root.put("topics", a);
            a = new JSONArray();
            for (ClassesModels.Cls c : classes) a.put(c.toJson());
            root.put("classes", a);
            a = new JSONArray();
            for (ClassesModels.Note n : notes) a.put(n.toJson());
            root.put("notes", a);
            a = new JSONArray();
            for (ClassesModels.Session s : sessions) a.put(s.toJson());
            root.put("sessions", a);
        } catch (Exception ignored) {}
        return root;
    }

    public boolean fromJsonObj(JSONObject root) {
        try {
            subjects.clear(); topics.clear(); classes.clear(); notes.clear(); sessions.clear();
            lastBackupAt = root.optLong("lastBackupAt");
            JSONArray a = root.optJSONArray("subjects");
            if (a != null) for (int i = 0; i < a.length(); i++) subjects.add(ClassesModels.Subject.fromJson(a.getJSONObject(i)));
            a = root.optJSONArray("topics");
            if (a != null) for (int i = 0; i < a.length(); i++) topics.add(ClassesModels.Topic.fromJson(a.getJSONObject(i)));
            a = root.optJSONArray("classes");
            if (a != null) for (int i = 0; i < a.length(); i++) classes.add(ClassesModels.Cls.fromJson(a.getJSONObject(i)));
            a = root.optJSONArray("notes");
            if (a != null) for (int i = 0; i < a.length(); i++) notes.add(ClassesModels.Note.fromJson(a.getJSONObject(i)));
            a = root.optJSONArray("sessions");
            if (a != null) for (int i = 0; i < a.length(); i++) sessions.add(ClassesModels.Session.fromJson(a.getJSONObject(i)));
            dedupeSubjects();
            pruneOldSessions();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void load() {
        if (!file.exists()) return;
        try {
            FileInputStream in = new FileInputStream(file);
            byte[] buf = new byte[(int) file.length()];
            int off = 0;
            while (off < buf.length) { int r = in.read(buf, off, buf.length - off); if (r < 0) break; off += r; }
            in.close();
            JSONObject obj = new JSONObject(new String(buf, StandardCharsets.UTF_8));
            int rawSessions = obj.optJSONArray("sessions") != null ? obj.optJSONArray("sessions").length() : 0;
            fromJsonObj(obj);
            if (sessions.size() < rawSessions) {
                // Persist pruning locally and push cleaned history to Firebase
                save();
            }
        } catch (Exception ignored) {}
    }

    public void save() {
        pruneOldSessions();
        try {
            String s = toJsonObj().toString();
            FileOutputStream out = new FileOutputStream(file);
            out.write(s.getBytes(StandardCharsets.UTF_8));
            out.close();
        } catch (Exception ignored) {}
        notifySync();
    }

    // ---------- lookups ----------
    public ClassesModels.Subject subject(String id) {
        if (id == null) return null;
        for (ClassesModels.Subject s : subjects) if (s.id.equals(id)) return s;
        return null;
    }
    public ClassesModels.Topic topic(String id) {
        if (id == null) return null;
        for (ClassesModels.Topic t : topics) if (t.id.equals(id)) return t;
        return null;
    }
    public ClassesModels.Cls cls(String id) {
        if (id == null) return null;
        for (ClassesModels.Cls c : classes) if (c.id.equals(id)) return c;
        return null;
    }
    public List<ClassesModels.Topic> topicsOf(String subjectId) {
        List<ClassesModels.Topic> out = new ArrayList<>();
        for (ClassesModels.Topic t : topics) if (t.subjectId.equals(subjectId)) out.add(t);
        Collections.sort(out, new Comparator<ClassesModels.Topic>() {
            public int compare(ClassesModels.Topic a, ClassesModels.Topic b) {
                if (a.serial != b.serial) return a.serial - b.serial;
                return Long.compare(a.createdAt, b.createdAt);
            }
        });
        return out;
    }
    public List<ClassesModels.Cls> classesOfSubject(String subjectId) {
        List<ClassesModels.Cls> out = new ArrayList<>();
        for (ClassesModels.Cls c : classes) if (subjectId == null || subjectId.equals(c.subjectId)) out.add(c);
        return out;
    }
    public List<ClassesModels.Cls> classesOfTopic(String topicId) {
        List<ClassesModels.Cls> out = new ArrayList<>();
        for (ClassesModels.Cls c : classes) if (topicId != null && topicId.equals(c.topicId)) out.add(c);
        Collections.sort(out, new Comparator<ClassesModels.Cls>() {
            public int compare(ClassesModels.Cls a, ClassesModels.Cls b) { return Long.compare(a.createdAt, b.createdAt); }
        });
        return out;
    }
    public List<ClassesModels.Note> notesOf(String classId) {
        List<ClassesModels.Note> out = new ArrayList<>();
        for (ClassesModels.Note n : notes) if (n.classId.equals(classId)) out.add(n);
        Collections.sort(out, new Comparator<ClassesModels.Note>() {
            public int compare(ClassesModels.Note a, ClassesModels.Note b) { return Long.compare(a.createdAt, b.createdAt); }
        });
        return out;
    }
    public List<ClassesModels.Session> sessionsOf(String classId) {
        List<ClassesModels.Session> out = new ArrayList<>();
        for (ClassesModels.Session s : sessions) if (s.classId.equals(classId)) out.add(s);
        Collections.sort(out, new Comparator<ClassesModels.Session>() {
            public int compare(ClassesModels.Session a, ClassesModels.Session b) { return Long.compare(b.startedAt, a.startedAt); }
        });
        return out;
    }

    // ---------- progress ----------
    public static int percent(ClassesModels.Cls c) {
        if (c.completed) return 100;
        if (c.durationSec > 0) return (int) Math.min(100, c.positionSec * 100 / c.durationSec);
        return 0;
    }
    public static String status(ClassesModels.Cls c) {
        if (c.completed || percent(c) >= 92) return "Completed";
        if (c.positionSec > 0 || c.watchedSec > 0) return "In progress";
        return "Not started";
    }
    public int subjectCompleted(String subjectId) {
        int n = 0;
        for (ClassesModels.Cls c : classes) if (c.subjectId.equals(subjectId) && "Completed".equals(status(c))) n++;
        return n;
    }
    public int subjectPercent(String subjectId) {
        List<ClassesModels.Cls> l = classesOfSubject(subjectId);
        if (l.isEmpty()) return 0;
        return subjectCompleted(subjectId) * 100 / l.size();
    }
    public int topicPercent(String topicId) {
        List<ClassesModels.Cls> l = classesOfTopic(topicId);
        if (l.isEmpty()) return 0;
        int done = 0;
        for (ClassesModels.Cls c : l) if ("Completed".equals(status(c))) done++;
        return done * 100 / l.size();
    }
    public int topicCompleted(String topicId) {
        int n = 0;
        for (ClassesModels.Cls c : classesOfTopic(topicId)) if ("Completed".equals(status(c))) n++;
        return n;
    }
    public int completedCount() {
        int n = 0;
        for (ClassesModels.Cls c : classes) if ("Completed".equals(status(c))) n++;
        return n;
    }
    public long totalWatchedSec() {
        long t = 0;
        for (ClassesModels.Cls c : classes) t += c.watchedSec;
        return t;
    }
    public ClassesModels.Cls continueClass() {
        ClassesModels.Cls best = null;
        for (ClassesModels.Cls c : classes) {
            if ("In progress".equals(status(c))) {
                if (best == null || c.lastWatchedAt > best.lastWatchedAt) best = c;
            }
        }
        return best;
    }
    public List<ClassesModels.Cls> recentClasses(int limit) {
        List<ClassesModels.Cls> out = new ArrayList<>(classes);
        Collections.sort(out, new Comparator<ClassesModels.Cls>() {
            public int compare(ClassesModels.Cls a, ClassesModels.Cls b) {
                long ta = Math.max(a.lastWatchedAt, a.createdAt), tb = Math.max(b.lastWatchedAt, b.createdAt);
                return Long.compare(tb, ta);
            }
        });
        while (out.size() > limit) out.remove(out.size() - 1);
        return out;
    }
    public List<ClassesModels.Cls> nextInTopic(ClassesModels.Cls cur, int limit) {
        List<ClassesModels.Cls> out = new ArrayList<>();
        if (cur != null && cur.topicId != null && !cur.topicId.isEmpty()) {
            for (ClassesModels.Cls c : classesOfTopic(cur.topicId)) if (!c.id.equals(cur.id)) out.add(c);
        }
        if (out.isEmpty() && cur != null) {
            for (ClassesModels.Cls c : classesOfSubject(cur.subjectId)) if (!c.id.equals(cur.id)) out.add(c);
        }
        while (out.size() > limit) out.remove(out.size() - 1);
        return out;
    }

    // ---------- deletes ----------
    public void deleteSubject(String id) {
        List<String> topicIds = new ArrayList<>();
        for (ClassesModels.Topic t : topics) if (t.subjectId.equals(id)) topicIds.add(t.id);
        List<String> classIds = new ArrayList<>();
        for (ClassesModels.Cls c : classes) if (c.subjectId.equals(id)) classIds.add(c.id);
        notes.removeAll(new ArrayList<ClassesModels.Note>() {{ for (ClassesModels.Note n : notes) if (classIds.contains(n.classId)) add(n); }});
        sessions.removeAll(new ArrayList<ClassesModels.Session>() {{ for (ClassesModels.Session s : sessions) if (classIds.contains(s.classId)) add(s); }});
        classes.removeAll(new ArrayList<ClassesModels.Cls>() {{ for (ClassesModels.Cls c : classes) if (c.subjectId.equals(id)) add(c); }});
        topics.removeAll(new ArrayList<ClassesModels.Topic>() {{ for (ClassesModels.Topic t : topics) if (topicIds.contains(t.id)) add(t); }});
        subjects.removeAll(new ArrayList<ClassesModels.Subject>() {{ for (ClassesModels.Subject s : subjects) if (s.id.equals(id)) add(s); }});
        save();
    }
    public void deleteTopic(String id) {
        List<String> classIds = new ArrayList<>();
        for (ClassesModels.Cls c : classes) if (id.equals(c.topicId)) classIds.add(c.id);
        notes.removeAll(new ArrayList<ClassesModels.Note>() {{ for (ClassesModels.Note n : notes) if (classIds.contains(n.classId)) add(n); }});
        sessions.removeAll(new ArrayList<ClassesModels.Session>() {{ for (ClassesModels.Session s : sessions) if (classIds.contains(s.classId)) add(s); }});
        classes.removeAll(new ArrayList<ClassesModels.Cls>() {{ for (ClassesModels.Cls c : classes) if (id.equals(c.topicId)) add(c); }});
        topics.removeAll(new ArrayList<ClassesModels.Topic>() {{ for (ClassesModels.Topic t : topics) if (t.id.equals(id)) add(t); }});
        save();
    }
    public void deleteClass(String id) {
        notes.removeAll(new ArrayList<ClassesModels.Note>() {{ for (ClassesModels.Note n : notes) if (n.classId.equals(id)) add(n); }});
        sessions.removeAll(new ArrayList<ClassesModels.Session>() {{ for (ClassesModels.Session s : sessions) if (s.classId.equals(id)) add(s); }});
        classes.removeAll(new ArrayList<ClassesModels.Cls>() {{ for (ClassesModels.Cls c : classes) if (c.id.equals(id)) add(c); }});
        save();
    }

    // ---------- statistics ----------
    public static String dayKey(long time) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(time));
    }
    public long watchedOnDay(String key) {
        long t = 0;
        for (ClassesModels.Session s : sessions) if (s.dayKey.equals(key)) t += s.watchedSec;
        return t;
    }
    public long watchedBetween(long fromMs, long toMs, String subjectId) {
        long t = 0;
        for (ClassesModels.Session s : sessions) {
            if (s.startedAt >= fromMs && s.startedAt < toMs) {
                if (subjectId != null) {
                    ClassesModels.Cls c = cls(s.classId);
                    if (c == null || !subjectId.equals(c.subjectId)) continue;
                }
                t += s.watchedSec;
            }
        }
        return t;
    }
    public int completedBetween(long fromMs, long toMs) {
        int n = 0;
        for (ClassesModels.Cls c : classes) if (c.completedAt >= fromMs && c.completedAt < toMs) n++;
        return n;
    }
    public int streakDays() {
        int streak = 0;
        Calendar cal = Calendar.getInstance();
        // start today; if nothing today yet, start yesterday (streak still alive)
        if (watchedOnDay(dayKey(cal.getTimeInMillis())) == 0) cal.add(Calendar.DAY_OF_YEAR, -1);
        while (true) {
            if (watchedOnDay(dayKey(cal.getTimeInMillis())) > 0) { streak++; cal.add(Calendar.DAY_OF_YEAR, -1); }
            else break;
            if (streak > 3650) break;
        }
        return streak;
    }

    // ---------- youtube helpers ----------
    public static String extractVideoId(String url) {
        if (url == null) return null;
        String s = url.trim();
        if (s.isEmpty()) return null;
        Pattern[] patterns = {
                Pattern.compile("(?:youtube\\.com/(?:watch\\?[^#]*v=|shorts/|embed/|live/|v/))([\\w-]{11})"),
                Pattern.compile("youtu\\.be/([\\w-]{11})"),
                Pattern.compile("^([\\w-]{11})$")
        };
        for (Pattern p : patterns) {
            Matcher m = p.matcher(s);
            if (m.find()) return m.group(1);
        }
        return null;
    }
    public static boolean isValidYouTube(String url) { return extractVideoId(url) != null; }

    public static String fmtDuration(long sec) {
        if (sec <= 0) return "—";
        long h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m";
        return s + "s";
    }
    public static String fmtClock(long sec) {
        if (sec < 0) sec = 0;
        long h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%02d:%02d", m, s);
    }
    public static long parseClock(String text) {
        if (text == null) return -1;
        String s = text.trim();
        if (s.isEmpty()) return -1;
        try {
            String[] p = s.split(":");
            if (p.length == 1) return Long.parseLong(p[0]);
            if (p.length == 2) return Long.parseLong(p[0]) * 60 + Long.parseLong(p[1]);
            if (p.length == 3) return Long.parseLong(p[0]) * 3600 + Long.parseLong(p[1]) * 60 + Long.parseLong(p[2]);
        } catch (Exception ignored) {}
        return -1;
    }
    // ---------- duplicate subject cleanup ----------
    private static String normName(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ").toLowerCase(java.util.Locale.US);
    }

    private void renumberTopicsOf(String subjectId) {
        List<ClassesModels.Topic> list = topicsOf(subjectId);
        for (int i = 0; i < list.size(); i++) list.get(i).serial = i + 1;
    }

    /**
     * Merge subjects that share the same (normalized) name — or the same linked
     * syllabus subject — into the one with most classes. Topics with the same
     * name are merged too and their classes remapped. Nothing is deleted
     * except the duplicate subject shells; all classes/topics are preserved.
     */
    public void dedupeSubjects() {
        java.util.Map<String, List<ClassesModels.Subject>> groups = new java.util.LinkedHashMap<>();
        for (ClassesModels.Subject s : subjects) {
            String key;
            if (s.linkedSubjectId != null && !s.linkedSubjectId.isEmpty()) key = "L:" + s.linkedSubjectId;
            else {
                String nn = normName(s.name);
                if (nn.isEmpty()) continue;
                key = "N:" + nn;
            }
            List<ClassesModels.Subject> g = groups.get(key);
            if (g == null) { g = new ArrayList<>(); groups.put(key, g); }
            g.add(s);
        }
        boolean changed = false;
        for (List<ClassesModels.Subject> group : groups.values()) {
            if (group.size() < 2) continue;
            // primary = most classes, then earliest created
            Collections.sort(group, (x, y) -> {
                int cx = classesOfSubject(x.id).size(), cy = classesOfSubject(y.id).size();
                if (cx != cy) return cy - cx;
                return Long.compare(x.createdAt, y.createdAt);
            });
            ClassesModels.Subject primary = group.get(0);
            for (int gi = 1; gi < group.size(); gi++) {
                ClassesModels.Subject dup = group.get(gi);
                changed = true;
                // move / merge topics
                for (ClassesModels.Topic tp : new ArrayList<>(topicsOf(dup.id))) {
                    ClassesModels.Topic existing = null;
                    for (ClassesModels.Topic cand : topicsOf(primary.id)) {
                        boolean sameName = normName(cand.name).equals(normName(tp.name));
                        boolean sameChapter = tp.linkedChapterId != null && !tp.linkedChapterId.isEmpty()
                                && tp.linkedChapterId.equals(cand.linkedChapterId);
                        if (sameName || sameChapter) { existing = cand; break; }
                    }
                    if (existing != null) {
                        for (ClassesModels.Cls c : classesOfTopic(tp.id)) {
                            c.topicId = existing.id;
                            c.subjectId = primary.id;
                        }
                        topics.remove(tp);
                    } else {
                        tp.subjectId = primary.id;
                        tp.serial = topicsOf(primary.id).size() + 1;
                    }
                }
                // any remaining classes of dup (no topic) -> primary
                for (ClassesModels.Cls c : classesOfSubject(dup.id)) {
                    c.subjectId = primary.id;
                }
                subjects.remove(dup);
            }
            renumberTopicsOf(primary.id);
        }
        if (changed) save();
    }

    // ---------- syllabus linking (Study Master curriculum) ----------
    public ClassesModels.Subject ensureLinkedSubject(SyllabusData.Subject sms) {
        if (sms == null) return null;
        for (ClassesModels.Subject s : subjects) {
            if (sms.id.equals(s.linkedSubjectId)) {
                s.name = sms.subject;
                if (sms.icon != null && !sms.icon.isEmpty()) s.icon = sms.icon;
                return s;
            }
        }
        ClassesModels.Subject ns = new ClassesModels.Subject();
        ns.name = sms.subject;
        ns.icon = sms.icon == null ? "book" : sms.icon;
        ns.linkedSubjectId = sms.id;
        ns.color = ClsTheme.SUBJECT_COLORS[Math.abs(subjects.size()) % ClsTheme.SUBJECT_COLORS.length];
        subjects.add(ns);
        return ns;
    }

    public ClassesModels.Topic ensureLinkedTopic(ClassesModels.Subject subj, SyllabusData.Chapter ch, int serial) {
        if (subj == null || ch == null) return null;
        for (ClassesModels.Topic tp : topics) {
            if (ch.id.equals(tp.linkedChapterId) && subj.id.equals(tp.subjectId)) {
                tp.name = ch.name;
                tp.serial = Math.max(1, serial);
                return tp;
            }
        }
        ClassesModels.Topic nt = new ClassesModels.Topic();
        nt.subjectId = subj.id;
        nt.name = ch.name;
        nt.serial = Math.max(1, serial);
        nt.linkedChapterId = ch.id;
        topics.add(nt);
        return nt;
    }

    public List<ClassesModels.Cls> classesForChapter(String chapterId) {
        List<ClassesModels.Cls> out = new ArrayList<>();
        if (chapterId == null) return out;
        for (ClassesModels.Cls c : classes) {
            if (chapterId.equals(c.syllabusChapterId)) { out.add(c); continue; }
            ClassesModels.Topic tp = topic(c.topicId);
            if (tp != null && chapterId.equals(tp.linkedChapterId)) out.add(c);
        }
        Collections.sort(out, (a, b) -> Long.compare(a.createdAt, b.createdAt));
        return out;
    }

    public int videoCountForChapter(String chapterId) { return classesForChapter(chapterId).size(); }

    /** Keep mirror subject/topic names in sync with the latest curriculum. */
    public void syncSyllabusNames(List<SyllabusData.Subject> active) {
        if (active == null) return;
        boolean changed = false;
        for (SyllabusData.Subject sms : active) {
            for (ClassesModels.Subject s : subjects) {
                if (sms.id.equals(s.linkedSubjectId)) {
                    if (!sms.subject.equals(s.name)) { s.name = sms.subject; changed = true; }
                    if (sms.icon != null && !sms.icon.isEmpty() && !sms.icon.equals(s.icon)) { s.icon = sms.icon; changed = true; }
                }
            }
            // topics mirror chapter names/serials for the linked subject
            ClassesModels.Subject linked = null;
            for (ClassesModels.Subject s : subjects) if (sms.id.equals(s.linkedSubjectId)) { linked = s; break; }
            if (linked == null) continue;
            for (int i = 0; i < sms.chapters.size(); i++) {
                SyllabusData.Chapter ch = sms.chapters.get(i);
                for (ClassesModels.Topic tp : topics) {
                    if (ch.id.equals(tp.linkedChapterId) && linked.id.equals(tp.subjectId)) {
                        if (!ch.name.equals(tp.name)) { tp.name = ch.name; changed = true; }
                        if (tp.serial != i + 1) { tp.serial = i + 1; changed = true; }
                    }
                }
            }
        }
        if (changed) save();
    }

}
