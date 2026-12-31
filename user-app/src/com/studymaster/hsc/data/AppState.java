package com.studymaster.hsc.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AppState {
    public static class ChapterProgress {
        public boolean theory, notes, cq, mcq, rev1, rev2;
        public String diff = "med";
        public String note = "";
        public Map<String, String> dates = new HashMap<>();

        public boolean getStep(String key) {
            switch (key) {
                case "theory": return theory;
                case "notes":  return notes;
                case "cq":     return cq;
                case "mcq":    return mcq;
                case "rev1":   return rev1;
                case "rev2":   return rev2;
                default:       return false;
            }
        }

        public void setStep(String key, boolean val) {
            switch (key) {
                case "theory": theory = val; break;
                case "notes":  notes = val; break;
                case "cq":     cq = val; break;
                case "mcq":    mcq = val; break;
                case "rev1":   rev1 = val; break;
                case "rev2":   rev2 = val; break;
            }
            if (val) dates.put(key, SyllabusData.todayStr());
            else dates.remove(key);
        }

        public boolean isDone() {
            return theory || notes || cq || mcq || rev1 || rev2;
        }

        public int stepsDone() {
            int n = 0;
            if (theory) n++;
            if (notes)  n++;
            if (cq)     n++;
            if (mcq)    n++;
            if (rev1)   n++;
            if (rev2)   n++;
            return n;
        }

        public int weightedPoints() {
            int pts = 0;
            if (theory) pts += 20;
            if (notes)  pts += 10;
            if (cq)     pts += 25;
            if (mcq)    pts += 25;
            if (rev1)   pts += 10;
            if (rev2)   pts += 10;
            return pts;
        }

        public boolean hasContent() {
            return isDone() || (note != null && !note.trim().isEmpty());
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("theory", theory);
            o.put("notes", notes);
            o.put("cq", cq);
            o.put("mcq", mcq);
            o.put("rev1", rev1);
            o.put("rev2", rev2);
            o.put("diff", diff == null || diff.isEmpty() ? "med" : diff);
            o.put("note", note == null ? "" : note);
            JSONObject ds = new JSONObject();
            for (Map.Entry<String, String> e : dates.entrySet()) {
                if (e.getValue() != null && !e.getValue().isEmpty()) {
                    ds.put(e.getKey(), e.getValue());
                }
            }
            o.put("dates", ds);
            return o;
        }

        public static ChapterProgress fromJson(JSONObject o) {
            ChapterProgress p = new ChapterProgress();
            if (o == null) return p;
            p.theory = o.optBoolean("theory", false);
            p.notes  = o.optBoolean("notes", false);
            p.cq     = o.optBoolean("cq", false);
            p.mcq    = o.optBoolean("mcq", false);
            p.rev1   = o.optBoolean("rev1", false);
            p.rev2   = o.optBoolean("rev2", false);
            p.diff   = o.optString("diff", "med");
            if (p.diff == null || p.diff.isEmpty()) p.diff = "med";
            p.note   = o.optString("note", "");
            JSONObject ds = o.optJSONObject("dates");
            if (ds != null) {
                Iterator<String> it = ds.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    if (!ds.isNull(k)) {
                        String v = ds.optString(k, null);
                        if (v != null && !v.isEmpty() && !"null".equals(v)) p.dates.put(k, v);
                    }
                }
            }
            return p;
        }
    }

    public static class GoalItem {
        public String id;
        public String text;
        public boolean done;

        public GoalItem(String id, String text, boolean done) {
            this.id = id; this.text = text; this.done = done;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("text", text);
            o.put("done", done);
            return o;
        }

        public static GoalItem fromJson(JSONObject o) {
            return new GoalItem(
                o.optString("id", "g" + System.currentTimeMillis()),
                o.optString("text", ""),
                o.optBoolean("done", false)
            );
        }
    }

    public Map<String, ChapterProgress> progress = new LinkedHashMap<>();
    public List<GoalItem> goals = new ArrayList<>();
    public Map<String, Long> studyLog = new LinkedHashMap<>();
    public int streak = 0;
    public String streakDate = null;
    public String targetDate = "2026-06-30";
    public int revGapDays = 7;
    public int dailyGoalMinutes = 120;
    public String theme = "dark";
    public boolean mergeEnabled = false;
    public String focusChapterId = "";
    public long rev = 0;
    public AcademicProfile academic = null;

    public static AppState blank() {
        return new AppState();
    }

    public ChapterProgress prog(String chapterId) {
        ChapterProgress p = progress.get(chapterId);
        if (p == null) {
            p = new ChapterProgress();
            progress.put(chapterId, p);
        }
        return p;
    }

    public boolean isFinalRevDue(String chapterId) {
        ChapterProgress p = progress.get(chapterId);
        if (p == null) return false;
        boolean first5 = p.theory && p.notes && p.cq && p.mcq && p.rev1;
        if (!first5 || p.rev2) return false;
        String baseDate = p.dates.get("rev1");
        if (baseDate == null || baseDate.isEmpty()) baseDate = p.dates.get("theory");
        if (baseDate == null || baseDate.isEmpty()) return true;
        int gap = revGapDays > 0 ? revGapDays : 7;
        String dueOn = SyllabusData.dayShift(baseDate, gap);
        return SyllabusData.todayStr().compareTo(dueOn) >= 0;
    }

    public void markActivity() {
        String today = SyllabusData.todayStr();
        if (!today.equals(streakDate)) {
            if (streakDate != null && SyllabusData.daysBetween(streakDate, today) == 1) {
                streak = Math.max(0, streak) + 1;
            } else {
                streak = 1;
            }
            streakDate = today;
        }
    }

    public void checkStreakExpiry() {
        if (streakDate != null && SyllabusData.daysBetween(streakDate, SyllabusData.todayStr()) > 1) {
            streak = 0;
        }
    }

    public long totalStudySeconds() {
        long total = 0;
        for (Long v : studyLog.values()) {
            if (v != null && v > 0) total += v;
        }
        return total;
    }

    public long todayStudySeconds() {
        Long v = studyLog.get(SyllabusData.todayStr());
        return v != null ? v : 0L;
    }

    public void addStudySeconds(String dateStr, long seconds) {
        if (seconds <= 0) return;
        Long prev = studyLog.get(dateStr);
        studyLog.put(dateStr, (prev != null ? prev : 0L) + seconds);
    }

    public int dataScore() {
        int n = 0;
        for (ChapterProgress p : progress.values()) {
            if (p != null && p.hasContent()) n++;
        }
        n += goals.size();
        n += studyLog.size();
        if (streak > 0) n++;
        return n;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        JSONObject pr = new JSONObject();
        for (Map.Entry<String, ChapterProgress> e : progress.entrySet()) {
            pr.put(e.getKey(), e.getValue().toJson());
        }
        o.put("progress", pr);

        JSONArray gs = new JSONArray();
        for (GoalItem g : goals) gs.put(g.toJson());
        o.put("goals", gs);

        JSONObject sl = new JSONObject();
        for (Map.Entry<String, Long> e : studyLog.entrySet()) {
            sl.put(e.getKey(), e.getValue());
        }
        o.put("studyLog", sl);

        o.put("streak", streak);
        o.put("streakDate", streakDate == null ? JSONObject.NULL : streakDate);
        o.put("targetDate", targetDate == null ? "2026-06-30" : targetDate);
        o.put("revGapDays", revGapDays > 0 ? revGapDays : 7);
        o.put("dailyGoalMinutes", dailyGoalMinutes > 0 ? dailyGoalMinutes : 120);
        o.put("theme", theme == null ? "dark" : theme);
        o.put("mergeEnabled", mergeEnabled);
        o.put("focusChapterId", focusChapterId == null ? "" : focusChapterId);
        o.put("rev", rev);
        if (academic != null) {
            o.put("academic", academic.toJson());
        }
        return o;
    }

    public String toPrettyJson() {
        try {
            return toJson().toString(2);
        } catch (JSONException e) {
            return "{}";
        }
    }

    public static AppState fromJson(JSONObject o) {
        AppState s = new AppState();
        if (o == null) return s;

        JSONObject pr = o.optJSONObject("progress");
        if (pr != null) {
            Iterator<String> it = pr.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONObject po = pr.optJSONObject(k);
                if (po != null) s.progress.put(k, ChapterProgress.fromJson(po));
            }
        }

        JSONArray gs = o.optJSONArray("goals");
        if (gs != null) {
            for (int i = 0; i < gs.length(); i++) {
                JSONObject go = gs.optJSONObject(i);
                if (go != null) s.goals.add(GoalItem.fromJson(go));
            }
        }

        JSONObject sl = o.optJSONObject("studyLog");
        if (sl != null) {
            Iterator<String> it = sl.keys();
            while (it.hasNext()) {
                String k = it.next();
                s.studyLog.put(k, sl.optLong(k, 0L));
            }
        }

        s.streak = o.optInt("streak", 0);
        if (!o.isNull("streakDate")) {
            String sd = o.optString("streakDate", null);
            s.streakDate = (sd != null && !sd.isEmpty() && !"null".equals(sd)) ? sd : null;
        }
        String td = o.optString("targetDate", "2026-06-30");
        s.targetDate = (td == null || td.isEmpty() || "null".equals(td)) ? "2026-06-30" : td;
        s.revGapDays = o.optInt("revGapDays", 7);
        if (s.revGapDays <= 0) s.revGapDays = 7;
        s.dailyGoalMinutes = o.optInt("dailyGoalMinutes", 120);
        if (s.dailyGoalMinutes <= 0) s.dailyGoalMinutes = 120;
        String th = o.optString("theme", "dark");
        s.theme = ("light".equals(th)) ? "light" : "dark";
        s.mergeEnabled = o.optBoolean("mergeEnabled", false);
        s.focusChapterId = o.optString("focusChapterId", "");
        if ("null".equals(s.focusChapterId)) s.focusChapterId = "";
        s.rev = o.optLong("rev", 0L);
        JSONObject ao = o.optJSONObject("academic");
        if (ao != null) s.academic = AcademicProfile.fromJson(ao);
        return s;
    }

    /**
     * Ironclad non-destructive union merge between local offline work and remote cloud data.
     * Guarantees ZERO accidental data wipe: completed steps & study time are NEVER shrunk.
     */
    public void mergeFromRemote(AppState remote) {
        if (remote == null) return;
        boolean localNewer = this.rev >= remote.rev;

        // 1. Merge ChapterProgress non-destructively (union of completed steps!)
        for (Map.Entry<String, ChapterProgress> e : remote.progress.entrySet()) {
            String cid = e.getKey();
            ChapterProgress rp = e.getValue();
            if (rp == null) continue;
            ChapterProgress lp = this.progress.get(cid);
            if (lp == null) {
                ChapterProgress copy = new ChapterProgress();
                copy.theory = rp.theory; copy.notes = rp.notes; copy.cq = rp.cq;
                copy.mcq = rp.mcq; copy.rev1 = rp.rev1; copy.rev2 = rp.rev2;
                copy.diff = rp.diff; copy.note = rp.note;
                copy.dates.putAll(rp.dates);
                this.progress.put(cid, copy);
            } else {
                lp.theory = lp.theory || rp.theory;
                lp.notes  = lp.notes  || rp.notes;
                lp.cq     = lp.cq     || rp.cq;
                lp.mcq    = lp.mcq    || rp.mcq;
                lp.rev1   = lp.rev1   || rp.rev1;
                lp.rev2   = lp.rev2   || rp.rev2;
                for (Map.Entry<String, String> de : rp.dates.entrySet()) {
                    if (!lp.dates.containsKey(de.getKey()) && de.getValue() != null) {
                        lp.dates.put(de.getKey(), de.getValue());
                    }
                }
                if ((lp.note == null || lp.note.trim().isEmpty()) && rp.note != null && !rp.note.trim().isEmpty()) {
                    lp.note = rp.note;
                } else if (!localNewer && rp.note != null && !rp.note.trim().isEmpty()) {
                    lp.note = rp.note;
                }
                if (!localNewer && rp.diff != null && !rp.diff.isEmpty()) {
                    lp.diff = rp.diff;
                }
            }
        }

        // 2. Merge StudyLog (keep maximum seconds per day!)
        for (Map.Entry<String, Long> e : remote.studyLog.entrySet()) {
            String day = e.getKey();
            long rs = e.getValue() != null ? e.getValue() : 0L;
            Long lsObj = this.studyLog.get(day);
            long ls = lsObj != null ? lsObj : 0L;
            this.studyLog.put(day, Math.max(ls, rs));
        }

        // 3. Merge Goals (union by id)
        Map<String, GoalItem> goalMap = new LinkedHashMap<>();
        for (GoalItem g : remote.goals) {
            if (g != null && g.id != null) goalMap.put(g.id, new GoalItem(g.id, g.text, g.done));
        }
        for (GoalItem g : this.goals) {
            if (g == null || g.id == null) continue;
            GoalItem existing = goalMap.get(g.id);
            if (existing != null) {
                existing.done = existing.done || g.done;
                if (g.text != null && !g.text.isEmpty() && localNewer) existing.text = g.text;
            } else {
                goalMap.put(g.id, g);
            }
        }
        this.goals = new ArrayList<>(goalMap.values());

        // 4. Merge Streak (keep newer streakDate, or higher streak on same date)
        if (remote.streakDate != null && !remote.streakDate.isEmpty()) {
            if (this.streakDate == null || this.streakDate.isEmpty()
                || remote.streakDate.compareTo(this.streakDate) > 0) {
                this.streakDate = remote.streakDate;
                this.streak = remote.streak;
            } else if (remote.streakDate.equals(this.streakDate)) {
                this.streak = Math.max(this.streak, remote.streak);
            }
        } else if (this.streak == 0 && remote.streak > 0) {
            this.streak = remote.streak;
        }

        // 5. Merge Academic profile (prefer onboarded & newer updatedAt)
        if (remote.academic != null) {
            if (this.academic == null) {
                this.academic = remote.academic.copy();
            } else if (remote.academic.onboarded && !this.academic.onboarded) {
                this.academic = remote.academic.copy();
            } else if (remote.academic.onboarded == this.academic.onboarded
                && remote.academic.updatedAt > this.academic.updatedAt
                && !remote.academic.selectedSubjectIds.isEmpty()) {
                this.academic = remote.academic.copy();
            }
        }

        // 6. Merge scalar preferences (prefer newer rev)
        if (!localNewer) {
            if (remote.targetDate != null && !remote.targetDate.isEmpty()) this.targetDate = remote.targetDate;
            if (remote.revGapDays > 0) this.revGapDays = remote.revGapDays;
            if (remote.dailyGoalMinutes > 0) this.dailyGoalMinutes = remote.dailyGoalMinutes;
            if (remote.focusChapterId != null && !remote.focusChapterId.isEmpty()) this.focusChapterId = remote.focusChapterId;
        }
        this.rev = Math.max(this.rev, remote.rev) + 1;
    }

    public static AppState fromJsonString(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return fromJson(new JSONObject(raw));
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean isValidBackupJson(String raw) {
        if (raw == null || raw.trim().isEmpty()) return false;
        try {
            JSONObject o = new JSONObject(raw);
            return o.has("progress") || o.has("goals") || o.has("studyLog");
        } catch (Exception e) {
            return false;
        }
    }
}
