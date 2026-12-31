package com.studymaster.hsc.classes;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

public class ClassesModels {
    public static String uid() { return UUID.randomUUID().toString().replace("-", "").substring(0, 16); }

    public static class Subject {
        public String id = uid(), name = "", desc = "", icon = "book", linkedSubjectId = "";
        public int color = ClsTheme.BLUE;
        public long createdAt = System.currentTimeMillis();
        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id); o.put("name", name); o.put("desc", desc); o.put("icon", icon);
                o.put("color", color); o.put("linkedSubjectId", linkedSubjectId); o.put("createdAt", createdAt);
            } catch (JSONException ignored) {}
            return o;
        }
        static Subject fromJson(JSONObject o) {
            Subject s = new Subject();
            s.id = o.optString("id", uid()); s.name = o.optString("name");
            s.desc = o.optString("desc"); s.icon = o.optString("icon", "book");
            s.color = o.optInt("color", ClsTheme.BLUE); s.createdAt = o.optLong("createdAt", System.currentTimeMillis());
            return s;
        }
    }

    public static class Topic {
        public String id = uid(), subjectId = "", name = "", desc = "", icon = "", linkedChapterId = "";
        public int serial = 1;
        public long createdAt = System.currentTimeMillis();
        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id); o.put("subjectId", subjectId); o.put("name", name);
                o.put("desc", desc); o.put("icon", icon); o.put("linkedChapterId", linkedChapterId); o.put("serial", serial); o.put("createdAt", createdAt);
            } catch (JSONException ignored) {}
            return o;
        }
        static Topic fromJson(JSONObject o) {
            Topic t = new Topic();
            t.id = o.optString("id", uid()); t.subjectId = o.optString("subjectId");
            t.name = o.optString("name"); t.desc = o.optString("desc"); t.icon = o.optString("icon", "");
            t.linkedChapterId = o.optString("linkedChapterId", ""); t.icon = o.optString("icon", "");
            t.serial = o.optInt("serial", 1); t.createdAt = o.optLong("createdAt", System.currentTimeMillis());
            return t;
        }
    }

    public static class Cls {
        public String id = uid(), subjectId = "", topicId = "", title = "", url = "", videoId = "";
        public String syllabusSubjectId = "", syllabusChapterId = "";
        public long durationSec = 0, positionSec = 0, watchedSec = 0;
        public boolean completed = false;
        public long completedAt = 0, lastWatchedAt = 0, createdAt = System.currentTimeMillis();
        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id); o.put("subjectId", subjectId); o.put("topicId", topicId);
                o.put("title", title); o.put("url", url); o.put("videoId", videoId);
                o.put("durationSec", durationSec); o.put("positionSec", positionSec);
                o.put("watchedSec", watchedSec); o.put("completed", completed);
                o.put("completedAt", completedAt); o.put("lastWatchedAt", lastWatchedAt);
                o.put("syllabusSubjectId", syllabusSubjectId); o.put("syllabusChapterId", syllabusChapterId);
                o.put("createdAt", createdAt);
            } catch (JSONException ignored) {}
            return o;
        }
        static Cls fromJson(JSONObject o) {
            Cls c = new Cls();
            c.id = o.optString("id", uid()); c.subjectId = o.optString("subjectId");
            c.topicId = o.optString("topicId"); c.title = o.optString("title");
            c.url = o.optString("url"); c.videoId = o.optString("videoId");
            c.durationSec = o.optLong("durationSec"); c.positionSec = o.optLong("positionSec");
            c.watchedSec = o.optLong("watchedSec"); c.completed = o.optBoolean("completed");
            c.completedAt = o.optLong("completedAt"); c.lastWatchedAt = o.optLong("lastWatchedAt");
            c.syllabusSubjectId = o.optString("syllabusSubjectId", "");
            c.syllabusChapterId = o.optString("syllabusChapterId", "");
            c.createdAt = o.optLong("createdAt", System.currentTimeMillis());
            return c;
        }
    }

    public static class Note {
        public String id = uid(), classId = "", title = "", body = "";
        public long timestampSec = -1;
        public long createdAt = System.currentTimeMillis();
        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id); o.put("classId", classId); o.put("title", title);
                o.put("body", body); o.put("timestampSec", timestampSec); o.put("createdAt", createdAt);
            } catch (JSONException ignored) {}
            return o;
        }
        static Note fromJson(JSONObject o) {
            Note n = new Note();
            n.id = o.optString("id", uid()); n.classId = o.optString("classId");
            n.title = o.optString("title"); n.body = o.optString("body");
            n.timestampSec = o.optLong("timestampSec", -1);
            n.createdAt = o.optLong("createdAt", System.currentTimeMillis());
            return n;
        }
    }

    public static class Session {
        public String id = uid(), classId = "";
        public long startedAt = System.currentTimeMillis(), watchedSec = 0;
        public String dayKey = ClassesStore.dayKey(System.currentTimeMillis());
        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id); o.put("classId", classId); o.put("startedAt", startedAt);
                o.put("watchedSec", watchedSec); o.put("dayKey", dayKey);
            } catch (JSONException ignored) {}
            return o;
        }
        static Session fromJson(JSONObject o) {
            Session s = new Session();
            s.id = o.optString("id", uid()); s.classId = o.optString("classId");
            s.startedAt = o.optLong("startedAt", System.currentTimeMillis());
            s.watchedSec = o.optLong("watchedSec"); s.dayKey = o.optString("dayKey", ClassesStore.dayKey(s.startedAt));
            return s;
        }
    }
}
