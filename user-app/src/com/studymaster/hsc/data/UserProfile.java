package com.studymaster.hsc.data;

import org.json.JSONException;
import org.json.JSONObject;

public class UserProfile {
    public String firstName = "";
    public String lastName = "";
    public String fullName = "গেস্ট শিক্ষার্থী";
    public String college = "";
    public String roll = "";
    public String reg = "";
    public String batch = "HSC 2026";
    public String photoUrl = "";
    public String email = "";

    public static UserProfile guest() {
        return new UserProfile();
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("firstName", firstName == null ? "" : firstName);
        o.put("lastName", lastName == null ? "" : lastName);
        o.put("fullName", fullName == null || fullName.isEmpty() ? "গেস্ট শিক্ষার্থী" : fullName);
        o.put("college", college == null ? "" : college);
        o.put("roll", roll == null ? "" : roll);
        o.put("reg", reg == null ? "" : reg);
        o.put("batch", batch == null || batch.isEmpty() ? "HSC 2026" : batch);
        o.put("photoUrl", photoUrl == null ? "" : photoUrl);
        if (email != null && !email.isEmpty()) o.put("email", email);
        return o;
    }

    public JSONObject toEditableJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("firstName", firstName == null ? "" : firstName);
        o.put("lastName", lastName == null ? "" : lastName);
        o.put("fullName", fullName == null ? "" : fullName);
        o.put("college", college == null ? "" : college);
        o.put("roll", roll == null ? "" : roll);
        o.put("reg", reg == null ? "" : reg);
        o.put("batch", batch == null ? "HSC 2026" : batch);
        return o;
    }

    public static UserProfile fromJson(JSONObject o) {
        UserProfile p = new UserProfile();
        if (o == null) return p;
        p.firstName = clean(o.optString("firstName", ""));
        p.lastName  = clean(o.optString("lastName", ""));
        String fn   = clean(o.optString("fullName", ""));
        p.fullName  = fn.isEmpty() ? "গেস্ট শিক্ষার্থী" : fn;
        p.college   = clean(o.optString("college", ""));
        p.roll      = clean(o.optString("roll", ""));
        p.reg       = clean(o.optString("reg", ""));
        String b    = clean(o.optString("batch", "HSC 2026"));
        p.batch     = b.isEmpty() ? "HSC 2026" : b;
        p.photoUrl  = clean(o.optString("photoUrl", ""));
        p.email     = clean(o.optString("email", ""));
        return p;
    }

    private static String clean(String s) {
        return (s == null || "null".equals(s)) ? "" : s;
    }
}
