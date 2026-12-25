package com.studymaster.hsc.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class AcademicProfile {
    public boolean onboarded = false;
    public boolean skipped = false;
    public String classLevel = "hsc";     // c6, c7, c8, ssc, hsc
    public String group = "science";      // general, science, humanities, business
    public String religion = "islam";     // islam, hindu, buddhist, christian
    public String board = "সাধারণ (NCTB)";
    public String examYear = "2026";
    public List<String> selectedSubjectIds = new ArrayList<>();
    public long updatedAt = 0L;

    public static AcademicProfile defaultHsc(String optionalSubject) {
        AcademicProfile ap = new AcademicProfile();
        ap.classLevel = "hsc";
        ap.group = "science";
        ap.religion = "islam";
        ap.board = "সাধারণ (NCTB)";
        ap.examYear = "2026";
        ap.onboarded = false;
        ap.skipped = false;
        boolean econ = "econ".equals(optionalSubject);
        String[] base = { "phy1", "phy2", "chem1", "chem2", "math1", "math2", "ban1", "ban2", "eng1", "eng2", "ict" };
        for (String id : base) ap.selectedSubjectIds.add(id);
        if (econ) { ap.selectedSubjectIds.add("econ1"); ap.selectedSubjectIds.add("econ2"); }
        else { ap.selectedSubjectIds.add("bio1"); ap.selectedSubjectIds.add("bio2"); }
        return ap;
    }

    public AcademicProfile copy() {
        AcademicProfile c = new AcademicProfile();
        c.onboarded = onboarded;
        c.skipped = skipped;
        c.classLevel = classLevel;
        c.group = group;
        c.religion = religion;
        c.board = board;
        c.examYear = examYear;
        c.selectedSubjectIds = new ArrayList<>(selectedSubjectIds);
        c.updatedAt = updatedAt;
        return c;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("onboarded", onboarded);
        o.put("skipped", skipped);
        o.put("classLevel", classLevel == null ? "hsc" : classLevel);
        o.put("group", group == null ? "science" : group);
        o.put("religion", religion == null ? "islam" : religion);
        o.put("board", board == null ? "সাধারণ (NCTB)" : board);
        o.put("examYear", examYear == null ? "2026" : examYear);
        o.put("updatedAt", updatedAt);
        JSONArray arr = new JSONArray();
        for (String sid : selectedSubjectIds) arr.put(sid);
        o.put("selectedSubjectIds", arr);
        return o;
    }

    public static AcademicProfile fromJson(JSONObject o) {
        if (o == null) return null;
        AcademicProfile ap = new AcademicProfile();
        ap.onboarded = o.optBoolean("onboarded", false);
        ap.skipped = o.optBoolean("skipped", false);
        ap.classLevel = o.optString("classLevel", "hsc");
        ap.group = o.optString("group", "science");
        ap.religion = o.optString("religion", "islam");
        ap.board = o.optString("board", "সাধারণ (NCTB)");
        ap.examYear = o.optString("examYear", "2026");
        ap.updatedAt = o.optLong("updatedAt", 0L);
        JSONArray arr = o.optJSONArray("selectedSubjectIds");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                String id = arr.optString(i, "");
                if (!id.isEmpty() && !ap.selectedSubjectIds.contains(id)) {
                    ap.selectedSubjectIds.add(id);
                }
            }
        }
        return ap;
    }
}
