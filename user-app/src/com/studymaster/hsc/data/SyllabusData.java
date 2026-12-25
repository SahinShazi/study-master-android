package com.studymaster.hsc.data;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public final class SyllabusData {
    public static class Chapter {
        public final String id;
        public final String name;
        public final String subject;
        public final String subId;
        public final String icon;
        public Chapter(String id, String name, String subject, String subId, String icon) {
            this.id = id; this.name = name; this.subject = subject; this.subId = subId; this.icon = icon;
        }
    }

    public static class Subject {
        public final String id;
        public final String subject;
        public final String icon;
        public final List<Chapter> chapters;
        public Subject(String id, String subject, String icon, List<Chapter> chapters) {
            this.id = id; this.subject = subject; this.icon = icon; this.chapters = chapters;
        }
    }

    public static class StepDef {
        public final String key;
        public final String title;
        public final int weight;
        public StepDef(String key, String title, int weight) {
            this.key = key; this.title = title; this.weight = weight;
        }
    }

    public static class RoutineItem {
        public final String time;
        public final String subject;
        public final String teacher;
        public final boolean isBreak;
        public RoutineItem(String time, String subject, String teacher, boolean isBreak) {
            this.time = time; this.subject = subject; this.teacher = teacher; this.isBreak = isBreak;
        }
    }

    public static class DayRoutine {
        public final int dayIdx;
        public final String dayName;
        public final List<RoutineItem> classes;
        public DayRoutine(int dayIdx, String dayName, List<RoutineItem> classes) {
            this.dayIdx = dayIdx; this.dayName = dayName; this.classes = classes;
        }
    }

    public static final StepDef[] STEPS = new StepDef[] {
        new StepDef("theory", "থিওরি/ক্লাস", 20),
        new StepDef("notes",  "সূত্র ও নোট", 10),
        new StepDef("cq",     "CQ প্র্যাকটিস", 25),
        new StepDef("mcq",    "MCQ প্র্যাকটিস", 25),
        new StepDef("rev1",   "১ম রিভিশন", 10),
        new StepDef("rev2",   "ফাইনাল রিভিশন", 10)
    };

    private static final String[] BN_DIGITS = {"০","১","২","৩","৪","৫","৬","৭","৮","৯"};
    public static final String[] WD = {"রবি","সোম","মঙ্গল","বুধ","বৃহঃ","শুক্র","শনি"};
    public static final List<Subject> FULL_SYLLABUS = new ArrayList<>();
    public static final Map<Integer, DayRoutine> COLLEGE_ROUTINE = new LinkedHashMap<>();

    static {
        FULL_SYLLABUS.add(new Subject("phy1", "পদার্থবিজ্ঞান ১ম পত্র", "atom", Arrays.asList(
            new Chapter("phy1_1", "অধ্যায় ১ : ভৌতজগত ও পরিমাপ", "পদার্থবিজ্ঞান ১ম পত্র", "phy1", "atom"),
            new Chapter("phy1_2", "অধ্যায় ২ : ভেক্টর", "পদার্থবিজ্ঞান ১ম পত্র", "phy1", "atom"),
            new Chapter("phy1_3", "অধ্যায় ৩ : গতিবিদ্যা", "পদার্থবিজ্ঞান ১ম পত্র", "phy1", "atom"),
            new Chapter("phy1_4", "অধ্যায় ৪ : নিউটনীয় বলবিদ্যা", "পদার্থবিজ্ঞান ১ম পত্র", "phy1", "atom"),
            new Chapter("phy1_5", "অধ্যায় ৫ : কাজ, শক্তি ও ক্ষমতা", "পদার্থবিজ্ঞান ১ম পত্র", "phy1", "atom"),
            new Chapter("phy1_6", "অধ্যায় ৬ : মহাকর্ষ ও অভিকর্ষ", "পদার্থবিজ্ঞান ১ম পত্র", "phy1", "atom"),
            new Chapter("phy1_7", "অধ্যায় ৭ : পদার্থের গাঠনিক ধর্ম", "পদার্থবিজ্ঞান ১ম পত্র", "phy1", "atom"),
            new Chapter("phy1_8", "অধ্যায় ৮ : পর্যাবৃত্ত গতি", "পদার্থবিজ্ঞান ১ম পত্র", "phy1", "atom"),
            new Chapter("phy1_9", "অধ্যায় ৯ : তরঙ্গ", "পদার্থবিজ্ঞান ১ম পত্র", "phy1", "atom"),
            new Chapter("phy1_10", "অধ্যায় ১০ : আদর্শ গ্যাস ও গ্যাসের গতিতত্ত্ব", "পদার্থবিজ্ঞান ১ম পত্র", "phy1", "atom")
        )));
        FULL_SYLLABUS.add(new Subject("phy2", "পদার্থবিজ্ঞান ২য় পত্র", "bolt", Arrays.asList(
            new Chapter("phy2_1", "অধ্যায় ১ : তাপগতিবিদ্যা", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt"),
            new Chapter("phy2_2", "অধ্যায় ২ : স্থির তড়িৎ", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt"),
            new Chapter("phy2_3", "অধ্যায় ৩ : চল তড়িৎ", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt"),
            new Chapter("phy2_4", "অধ্যায় ৪ : তড়িৎ প্রবাহের চৌম্বক ক্রিয়া", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt"),
            new Chapter("phy2_5", "অধ্যায় ৫ : তাড়িতচৌম্বকীয় আবেশ ও পরিবর্তী প্রবাহ", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt"),
            new Chapter("phy2_6", "অধ্যায় ৬ : জ্যামিতিক আলোকবিজ্ঞান", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt"),
            new Chapter("phy2_7", "অধ্যায় ৭ : ভৌত আলোকবিজ্ঞান", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt"),
            new Chapter("phy2_8", "অধ্যায় ৮ : আধুনিক পদার্থবিজ্ঞানের সূচনা", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt"),
            new Chapter("phy2_9", "অধ্যায় ৯ : পরমাণুর মডেল ও নিউক্লিয়ার পদার্থবিজ্ঞান", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt"),
            new Chapter("phy2_10", "অধ্যায় ১০ : সেমিকন্ডাক্টর ও ইলেক্ট্রনিক্স", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt"),
            new Chapter("phy2_11", "অধ্যায় ১১ : জ্যোতির্বিজ্ঞান", "পদার্থবিজ্ঞান ২য় পত্র", "phy2", "bolt")
        )));
        FULL_SYLLABUS.add(new Subject("chem1", "রসায়ন ১ম পত্র", "flask", Arrays.asList(
            new Chapter("chem1_1", "অধ্যায় ১ : ল্যাবরেটরীর নিরাপদ ব্যবহার", "রসায়ন ১ম পত্র", "chem1", "flask"),
            new Chapter("chem1_2", "অধ্যায় ২ : গুণগত রসায়ন", "রসায়ন ১ম পত্র", "chem1", "flask"),
            new Chapter("chem1_3", "অধ্যায় ৩ : মৌলের পর্যায়বৃত্ত ধর্ম ও বন্ধন", "রসায়ন ১ম পত্র", "chem1", "flask"),
            new Chapter("chem1_4", "অধ্যায় ৪ : রাসায়নিক পরিবর্তন", "রসায়ন ১ম পত্র", "chem1", "flask"),
            new Chapter("chem1_5", "অধ্যায় ৫ : কর্মমুখী রসায়ন", "রসায়ন ১ম পত্র", "chem1", "flask")
        )));
        FULL_SYLLABUS.add(new Subject("chem2", "রসায়ন ২য় পত্র", "vial", Arrays.asList(
            new Chapter("chem2_1", "অধ্যায় ১ : পরিবেশ রসায়ন", "রসায়ন ২য় পত্র", "chem2", "vial"),
            new Chapter("chem2_2", "অধ্যায় ২ : জৈব রসায়ন", "রসায়ন ২য় পত্র", "chem2", "vial"),
            new Chapter("chem2_3", "অধ্যায় ৩ : পরিমাণগত রসায়ন", "রসায়ন ২য় পত্র", "chem2", "vial"),
            new Chapter("chem2_4", "অধ্যায় ৪ : তড়িৎ রসায়ন", "রসায়ন ২য় পত্র", "chem2", "vial"),
            new Chapter("chem2_5", "অধ্যায় ৫ : অর্থনৈতিক রসায়ন", "রসায়ন ২য় পত্র", "chem2", "vial")
        )));
        FULL_SYLLABUS.add(new Subject("bio1", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "seedling", Arrays.asList(
            new Chapter("bio1_1", "অধ্যায় ১ : কোষ ও এর গঠন", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_2", "অধ্যায় ২ : কোষ বিভাজন", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_3", "অধ্যায় ৩ : কোষ রসায়ন", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_4", "অধ্যায় ৪ : অণুজীব", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_5", "অধ্যায় ৫ : শৈবাল ও ছত্রাক", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_6", "অধ্যায় ৬ : ব্রায়োফাইটা ও টেরিডোফাইটা", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_7", "অধ্যায় ৭ : নগ্নবীজী ও আবৃতবীজী উদ্ভিদ", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_8", "অধ্যায় ৮ : টিস্যু ও টিস্যুতন্ত্র", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_9", "অধ্যায় ৯ : উদ্ভিদ শারীরতত্ত্ব", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_10", "অধ্যায় ১০ : উদ্ভিদ প্রজনন", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_11", "অধ্যায় ১১ : জীবপ্রযুক্তি", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling"),
            new Chapter("bio1_12", "অধ্যায় ১২ : জীবের পরিবেশ, বিস্তার ও সংরক্ষণ", "জীববিজ্ঞান ১ম পত্র (উদ্ভিদবিজ্ঞান)", "bio1", "seedling")
        )));
        FULL_SYLLABUS.add(new Subject("bio2", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "dna", Arrays.asList(
            new Chapter("bio2_1", "অধ্যায় ১ : প্রাণীর বিভিন্নতা ও শ্রেণিবিন্যাস", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_2", "অধ্যায় ২ : প্রাণীর পরিচিতি", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_3", "অধ্যায় ৩ : মানব শারীরতত্ত্ব - পরিপাক ও শোষণ", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_4", "অধ্যায় ৪ : মানব শারীরতত্ত্ব - রক্ত ও সংবহন", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_5", "অধ্যায় ৫ : মানব শারীরতত্ত্ব - শ্বসন ও শ্বাসক্রিয়া", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_6", "অধ্যায় ৬ : মানব শারীরতত্ত্ব - বর্জ্য ও নিষ্কাশন", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_7", "অধ্যায় ৭ : চলন ও অঙ্গচালনা", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_8", "অধ্যায় ৮ : সমন্বয় ও নিয়ন্ত্রণ", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_9", "অধ্যায় ৯ : মানবজীবনের ধারাবাহিকতা", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_10", "অধ্যায় ১০ : মানবদেহের প্রতিরক্ষা", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_11", "অধ্যায় ১১ : জিনতত্ত্ব ও বিবর্তন", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna"),
            new Chapter("bio2_12", "অধ্যায় ১২ : প্রাণীর আচরণ", "জীববিজ্ঞান ২য় পত্র (প্রাণিবিজ্ঞান)", "bio2", "dna")
        )));
        FULL_SYLLABUS.add(new Subject("math1", "উচ্চতর গণিত ১ম পত্র", "square-root-variable", Arrays.asList(
            new Chapter("math1_1", "অধ্যায় ১ : ম্যাট্রিক্স ও নির্ণায়ক", "উচ্চতর গণিত ১ম পত্র", "math1", "square-root-variable"),
            new Chapter("math1_2", "অধ্যায় ২ : ভেক্টর", "উচ্চতর গণিত ১ম পত্র", "math1", "square-root-variable"),
            new Chapter("math1_3", "অধ্যায় ৩ : সরলরেখা", "উচ্চতর গণিত ১ম পত্র", "math1", "square-root-variable"),
            new Chapter("math1_4", "অধ্যায় ৪ : বৃত্ত", "উচ্চতর গণিত ১ম পত্র", "math1", "square-root-variable"),
            new Chapter("math1_5", "অধ্যায় ৫ : বিন্যাস ও সমাবেশ", "উচ্চতর গণিত ১ম পত্র", "math1", "square-root-variable"),
            new Chapter("math1_6", "অধ্যায় ৬ : ত্রিকোণমিতিক অনুপাত", "উচ্চতর গণিত ১ম পত্র", "math1", "square-root-variable"),
            new Chapter("math1_7", "অধ্যায় ৭ : সংযুক্ত কোণের ত্রিকোণমিতিক অনুপাত", "উচ্চতর গণিত ১ম পত্র", "math1", "square-root-variable"),
            new Chapter("math1_8", "অধ্যায় ৮ : ফাংশন ও ফাংশনের লেখচিত্র", "উচ্চতর গণিত ১ম পত্র", "math1", "square-root-variable"),
            new Chapter("math1_9", "অধ্যায় ৯ : অন্তরীকরণ", "উচ্চতর গণিত ১ম পত্র", "math1", "square-root-variable"),
            new Chapter("math1_10", "অধ্যায় ১০ : যোগজীকরণ", "উচ্চতর গণিত ১ম পত্র", "math1", "square-root-variable")
        )));
        FULL_SYLLABUS.add(new Subject("math2", "উচ্চতর গণিত ২য় পত্র", "infinity", Arrays.asList(
            new Chapter("math2_1", "অধ্যায় ১ : বাস্তব সংখ্যা ও অসমতা", "উচ্চতর গণিত ২য় পত্র", "math2", "infinity"),
            new Chapter("math2_2", "অধ্যায় ২ : যোগাশ্রয়ী প্রোগ্রাম", "উচ্চতর গণিত ২য় পত্র", "math2", "infinity"),
            new Chapter("math2_3", "অধ্যায় ৩ : জটিল সংখ্যা", "উচ্চতর গণিত ২য় পত্র", "math2", "infinity"),
            new Chapter("math2_4", "অধ্যায় ৪ : বহুপদী ও বহুপদী সমীকরণ", "উচ্চতর গণিত ২য় পত্র", "math2", "infinity"),
            new Chapter("math2_5", "অধ্যায় ৫ : দ্বিপদী বিস্তৃতি", "উচ্চতর গণিত ২য় পত্র", "math2", "infinity"),
            new Chapter("math2_6", "অধ্যায় ৬ : কনিক", "উচ্চতর গণিত ২য় পত্র", "math2", "infinity"),
            new Chapter("math2_7", "অধ্যায় ৭ : বিপরীত ত্রিকোণমিতিক ফাংশন ও সমীকরণ", "উচ্চতর গণিত ২য় পত্র", "math2", "infinity"),
            new Chapter("math2_8", "অধ্যায় ৮ : স্থিতিবিদ্যা", "উচ্চতর গণিত ২য় পত্র", "math2", "infinity"),
            new Chapter("math2_9", "অধ্যায় ৯ : সমতলে বস্তু কণার গতি", "উচ্চতর গণিত ২য় পত্র", "math2", "infinity"),
            new Chapter("math2_10", "অধ্যায় ১০ : বিস্তার পরিমাপ ও সম্ভাবনা", "উচ্চতর গণিত ২য় পত্র", "math2", "infinity")
        )));
        FULL_SYLLABUS.add(new Subject("ban1", "বাংলা ১ম পত্র", "book-open", Arrays.asList(
            new Chapter("ban1_1", "অধ্যায় ১ : অপরিচিতা", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_2", "অধ্যায় ২ : সোনার তরী", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_3", "অধ্যায় ৩ : বিলাসী ও বিদ্রোহী", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_4", "অধ্যায় ৪ : আমার পথ ও তাহারেই পড়ে মনে", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_5", "অধ্যায় ৫ : মানব কল্যাণ ও আঠারো বছর বয়স", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_6", "অধ্যায় ৬ : মাসি-পিসি ও প্রতিদান", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_7", "অধ্যায় ৭ : বায়ান্নর দিনগুলি ও ফেব্রুয়ারি ১৯৬৯", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_8", "অধ্যায় ৮ : রেইনকোট ও আমি কিংবদন্তির কথা বলছি", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_9", "অধ্যায় ৯ : সহপাঠ (লালসালু ও সিরাজউদ্দৌলা)", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_10", "অধ্যায় ১০ : বাঙ্গালার নব্য লেখকদের প্রতি নিবেদন", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_11", "অধ্যায় ১১ : গৃহ ও পদ্মা", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_12", "অধ্যায় ১২ : মহাজাগতিক কিউরেটর ও নুরুলদীন", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_13", "অধ্যায় ১৩ : নেকলেস ও ছবি", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_14", "অধ্যায় ১৪ : সুচেতনা ও আহ্বান", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_15", "অধ্যায় ১৫ : যৌবনের গান ও অর্ধাঙ্গী", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_16", "অধ্যায় ১৬ : সাহিত্যের খেলা ও কপিলদাস মুর্মু", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_17", "অধ্যায় ১৭ : জীবন ও বৃক্ষ ও ঋতু-বর্ণন", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_18", "অধ্যায় ১৮ : গন্তব্য কাবুল ও প্রত্যাবর্তনের লজ্জা", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_19", "অধ্যায় ১৯ : কারবালা-প্রান্তর ও সুখ", "বাংলা ১ম পত্র", "ban1", "book-open"),
            new Chapter("ban1_20", "অধ্যায় ২০ : বোর্ড প্রশ্ন ও মডেল সলভিং", "বাংলা ১ম পত্র", "ban1", "book-open")
        )));
        FULL_SYLLABUS.add(new Subject("ban2", "বাংলা ২য় পত্র", "feather", Arrays.asList(
            new Chapter("ban2_1", "অধ্যায় ১ : বাংলা ব্যাকরণের আলোচ্য বিষয়", "বাংলা ২য় পত্র", "ban2", "feather"),
            new Chapter("ban2_2", "অধ্যায় ২ : উচ্চারণ রীতি", "বাংলা ২য় পত্র", "ban2", "feather"),
            new Chapter("ban2_3", "অধ্যায় ৩ : বাংলা বানানের নিয়ম", "বাংলা ২য় পত্র", "ban2", "feather"),
            new Chapter("ban2_4", "অধ্যায় ৪ : শব্দশ্রেণি ও উপসর্গ", "বাংলা ২য় পত্র", "ban2", "feather"),
            new Chapter("ban2_5", "অধ্যায় ৫ : প্রকৃতি ও প্রত্যয়", "বাংলা ২য় পত্র", "ban2", "feather"),
            new Chapter("ban2_6", "অধ্যায় ৬ : সমাস", "বাংলা ২য় পত্র", "ban2", "feather"),
            new Chapter("ban2_7", "অধ্যায় ৭ : বাক্যতত্ত্ব", "বাংলা ২য় পত্র", "ban2", "feather"),
            new Chapter("ban2_8", "অধ্যায় ৮ : বাংলা ভাষার অপপ্রয়োগ ও শুদ্ধপ্রয়োগ", "বাংলা ২য় পত্র", "ban2", "feather"),
            new Chapter("ban2_9", "অধ্যায় ৯ : নির্মিতি অংশ - ১", "বাংলা ২য় পত্র", "ban2", "feather"),
            new Chapter("ban2_10", "অধ্যায় ১০ : নির্মিতি অংশ - ২", "বাংলা ২য় পত্র", "ban2", "feather"),
            new Chapter("ban2_11", "অধ্যায় ১১ : বোর্ড প্রশ্ন সলভিং ক্লাস", "বাংলা ২য় পত্র", "ban2", "feather")
        )));
        FULL_SYLLABUS.add(new Subject("eng1", "ইংরেজি ১ম পত্র", "globe", Arrays.asList(
            new Chapter("eng1_1", "অধ্যায় ১ : Reading Skills & Strategies", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_2", "অধ্যায় ২ : Guided & Free Writing", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_3", "অধ্যায় ৩ : Unit One (People or Personalities)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_4", "অধ্যায় ৪ : Unit Two (Dreams)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_5", "অধ্যায় ৫ : Unit Three (Lifestyle)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_6", "অধ্যায় ৬ : Unit Four & Five (Youth & Culture)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_7", "অধ্যায় ৭ : Unit Six (Relationships)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_8", "অধ্যায় ৮ : Unit Seven (Tours & Travels)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_9", "অধ্যায় ৯ : Unit Eight (Environment)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_10", "অধ্যায় ১০ : Unit Nine (Myths & Literature)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_11", "অধ্যায় ১১ : Unit Ten (Peace & Conflict)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_12", "অধ্যায় ১২ : Unit Eleven (Human Rights)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_13", "অধ্যায় ১৩ : Unit Twelve (Education)", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_14", "অধ্যায় ১৪ : Flowchart & Summary Writing", "ইংরেজি ১ম পত্র", "eng1", "globe"),
            new Chapter("eng1_15", "অধ্যায় ১৫ : Theme Writing & Cloze Test", "ইংরেজি ১ম পত্র", "eng1", "globe")
        )));
        FULL_SYLLABUS.add(new Subject("eng2", "ইংরেজি ২য় পত্র", "pen-nib", Arrays.asList(
            new Chapter("eng2_1", "অধ্যায় ১ : Parts of Speech & Gap Filling", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_2", "অধ্যায় ২ : Tense & Sequence of Tenses", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_3", "অধ্যায় ৩ : Phrases and Clauses", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_4", "অধ্যায় ৪ : Changing Sentences (Transformation)", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_5", "অধ্যায় ৫ : Direct & Indirect Narration", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_6", "অধ্যায় ৬ : Sentence Connectors", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_7", "অধ্যায় ৭ : Use of Modifiers", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_8", "অধ্যায় ৮ : Right Form of Verbs", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_9", "অধ্যায় ৯ : Use of Articles", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_10", "অধ্যায় ১০ : Appropriate Prepositions", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_11", "অধ্যায় ১১ : Completing Sentences", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_12", "অধ্যায় ১২ : Synonym & Antonym / Punctuation", "ইংরেজি ২য় পত্র", "eng2", "pen-nib"),
            new Chapter("eng2_13", "অধ্যায় ১৩ : Composition & Formal Letters", "ইংরেজি ২য় পত্র", "eng2", "pen-nib")
        )));
        FULL_SYLLABUS.add(new Subject("ict", "তথ্য ও যোগাযোগ প্রযুক্তি", "microchip", Arrays.asList(
            new Chapter("ict_1", "অধ্যায় ১ : তথ্য ও যোগাযোগ প্রযুক্তি বিশ্ব ও বাংলাদেশ", "তথ্য ও যোগাযোগ প্রযুক্তি", "ict", "microchip"),
            new Chapter("ict_2", "অধ্যায় ২ : কমিউনিকেশন সিস্টেমস ও নেটওয়ার্কিং", "তথ্য ও যোগাযোগ প্রযুক্তি", "ict", "microchip"),
            new Chapter("ict_3", "অধ্যায় ৩ : সংখ্যা পদ্ধতি ও ডিজিটাল ডিভাইস", "তথ্য ও যোগাযোগ প্রযুক্তি", "ict", "microchip"),
            new Chapter("ict_4", "অধ্যায় ৪ : ওয়েব ডিজাইন পরিচিতি এবং HTML", "তথ্য ও যোগাযোগ প্রযুক্তি", "ict", "microchip"),
            new Chapter("ict_5", "অধ্যায় ৫ : সি প্রোগ্রামিং ভাষা (C Language)", "তথ্য ও যোগাযোগ প্রযুক্তি", "ict", "microchip"),
            new Chapter("ict_6", "অধ্যায় ৬ : ডেটাবেজ ম্যানেজমেন্ট সিস্টেম (DBMS)", "তথ্য ও যোগাযোগ প্রযুক্তি", "ict", "microchip")
        )));
        FULL_SYLLABUS.add(new Subject("econ1", "অর্থনীতি ১ম পত্র", "chart-line", Arrays.asList(
            new Chapter("econ1_1", "অধ্যায় ১ : মৌলিক অর্থনৈতিক সমস্যা এবং এর সমাধান", "অর্থনীতি ১ম পত্র", "econ1", "chart-line"),
            new Chapter("econ1_2", "অধ্যায় ২ : ভোক্তা ও উৎপাদকের আচরণ", "অর্থনীতি ১ম পত্র", "econ1", "chart-line"),
            new Chapter("econ1_3", "অধ্যায় ৩ : উৎপাদন, উৎপাদন ব্যয় ও আয়", "অর্থনীতি ১ম পত্র", "econ1", "chart-line"),
            new Chapter("econ1_4", "অধ্যায় ৪ : বাজার", "অর্থনীতি ১ম পত্র", "econ1", "chart-line"),
            new Chapter("econ1_5", "অধ্যায় ৫ : শ্রমবাজার", "অর্থনীতি ১ম পত্র", "econ1", "chart-line"),
            new Chapter("econ1_6", "অধ্যায় ৬ : মূলধন", "অর্থনীতি ১ম পত্র", "econ1", "chart-line"),
            new Chapter("econ1_7", "অধ্যায় ৭ : সংগঠন", "অর্থনীতি ১ম পত্র", "econ1", "chart-line"),
            new Chapter("econ1_8", "অধ্যায় ৮ : খাজনা", "অর্থনীতি ১ম পত্র", "econ1", "chart-line"),
            new Chapter("econ1_9", "অধ্যায় ৯ : সামগ্রিক আয় ও ব্যয়", "অর্থনীতি ১ম পত্র", "econ1", "chart-line"),
            new Chapter("econ1_10", "অধ্যায় ১০ : মুদ্রা ও ব্যাংক", "অর্থনীতি ১ম পত্র", "econ1", "chart-line")
        )));
        FULL_SYLLABUS.add(new Subject("econ2", "অর্থনীতি ২য় পত্র", "coins", Arrays.asList(
            new Chapter("econ2_1", "অধ্যায় ১ : বাংলাদেশের অর্থনীতি পরিচয়", "অর্থনীতি ২য় পত্র", "econ2", "coins"),
            new Chapter("econ2_2", "অধ্যায় ২ : বাংলাদেশের কৃষি", "অর্থনীতি ২য় পত্র", "econ2", "coins"),
            new Chapter("econ2_3", "অধ্যায় ৩ : বাংলাদেশের শিল্প", "অর্থনীতি ২য় পত্র", "econ2", "coins"),
            new Chapter("econ2_4", "অধ্যায় ৪ : জনসংখ্যা, মানবসম্পদ এবং আত্মকর্মসংস্থান", "অর্থনীতি ২য় পত্র", "econ2", "coins"),
            new Chapter("econ2_5", "অধ্যায় ৫ : খাদ্য নিরাপত্তা", "অর্থনীতি ২য় পত্র", "econ2", "coins"),
            new Chapter("econ2_6", "অধ্যায় ৬ : অর্থায়ন", "অর্থনীতি ২য় পত্র", "econ2", "coins"),
            new Chapter("econ2_7", "অধ্যায় ৭ : মুদ্রাস্ফীতি", "অর্থনীতি ২য় পত্র", "econ2", "coins"),
            new Chapter("econ2_8", "অধ্যায় ৮ : আন্তর্জাতিক বাণিজ্য", "অর্থনীতি ২য় পত্র", "econ2", "coins"),
            new Chapter("econ2_9", "অধ্যায় ৯ : সরকারি অর্থব্যবস্থা", "অর্থনীতি ২য় পত্র", "econ2", "coins"),
            new Chapter("econ2_10", "অধ্যায় ১০ : উন্নয়ন পরিকল্পনা", "অর্থনীতি ২য় পত্র", "econ2", "coins")
        )));
        COLLEGE_ROUTINE.put(0, new DayRoutine(0, "রবিবার", Arrays.asList(
            new RoutineItem("৯.০০–৯.৪৫", "ইংরেজি-৫৪", "বিমান", false),
            new RoutineItem("৯.৪৫–১০.৩০", "গণিত-৫৪", "মিজান", false),
            new RoutineItem("১০.৩০–১১.১৫", "রসায়ন-৫৪", "শাহ মোশাররফ", false),
            new RoutineItem("১১.১৫–১১.৩৫", "বিরতি", "—", true),
            new RoutineItem("১১.৩৫–১২.২০", "জীববিজ্ঞান-৫৪", "তাসলিমা", false),
            new RoutineItem("১২.২০–১.০৫", "বাংলা-৫৪", "সেলিনা", false),
            new RoutineItem("১.০৫–১.৫০", "পদার্থ-৫৪", "সৈকত", false)
        )));
        COLLEGE_ROUTINE.put(1, new DayRoutine(1, "সোমবার", Arrays.asList(
            new RoutineItem("৯.০০–৯.৪৫", "জীববিজ্ঞান-৫৪", "তাসলিমা", false),
            new RoutineItem("৯.৪৫–১০.৩০", "পদার্থ-৫৪", "সৈকত", false),
            new RoutineItem("১০.৩০–১১.১৫", "ইংরেজি-৫৪", "বিমান", false),
            new RoutineItem("১১.১৫–১১.৩৫", "বিরতি", "—", true),
            new RoutineItem("১১.৩৫–১২.২০", "বাংলা-৫৪", "মোহাম্মদ উল্ল্যাহ", false),
            new RoutineItem("১২.২০–১.০৫", "গণিত-৫৪", "মিজান", false),
            new RoutineItem("১.০৫–১.৫০", "রসায়ন-৫৪", "শাহ মোশাররফ", false)
        )));
        COLLEGE_ROUTINE.put(2, new DayRoutine(2, "মঙ্গলবার", Arrays.asList(
            new RoutineItem("৯.০০–৯.৪৫", "রসায়ন-৫৪", "শাহ মোশাররফ", false),
            new RoutineItem("৯.৪৫–১০.৩০", "ICT-৫৪", "সাইফুল", false),
            new RoutineItem("১০.৩০–১১.১৫", "পদার্থ-৫৪", "সৈকত", false),
            new RoutineItem("১১.১৫–১১.৩৫", "বিরতি", "—", true),
            new RoutineItem("১১.৩৫–১২.২০", "গণিত-৫৪", "মিজান", false),
            new RoutineItem("১২.২০–১.০৫", "জীববিজ্ঞান-৫৪", "কামরুজ্জামান", false),
            new RoutineItem("১.০৫–১.৫০", "ইংরেজি-৫৪", "বিমান", false)
        )));
        COLLEGE_ROUTINE.put(3, new DayRoutine(3, "বুধবার", Arrays.asList(
            new RoutineItem("৯.০০–৯.৪৫", "পদার্থ-৫৪", "আশরাফুল", false),
            new RoutineItem("৯.৪৫–১০.৩০", "রসায়ন-৫৪", "শাহ মোশাররফ", false),
            new RoutineItem("১০.৩০–১১.১৫", "গণিত-৫৪", "মিজান", false),
            new RoutineItem("১১.১৫–১১.৩৫", "বিরতি", "—", true),
            new RoutineItem("১১.৩৫–১২.২০", "জীববিজ্ঞান-৫৪", "কামরুজ্জামান", false),
            new RoutineItem("১২.২০–১.০৫", "ইংরেজি-৫৪", "বিমান", false),
            new RoutineItem("১.০৫–১.৫০", "ICT-৫৪", "সাইফুল", false)
        )));
        COLLEGE_ROUTINE.put(4, new DayRoutine(4, "বৃহস্পতিবার", Arrays.asList(
            new RoutineItem("৯.০০–৯.৪৫", "গণিত-৫৪", "মিজান", false),
            new RoutineItem("৯.৪৫–১০.৩০", "ICT-৫৪", "ইঞ্জি, ফুয়াদ", false),
            new RoutineItem("১০.৩০–১১.১৫", "জীববিজ্ঞান-৫৪", "কামরুজ্জামান", false),
            new RoutineItem("১১.১৫–১১.৩৫", "বিরতি", "—", true),
            new RoutineItem("১১.৩৫–১২.২০", "রসায়ন-৫৪", "শাহ মোশাররফ", false),
            new RoutineItem("১২.২০–১.০৫", "বাংলা-৫৪", "কামাল উদ্দিন", false),
            new RoutineItem("১.০৫–১.৫০", "পদার্থ-৫৪", "আশরাফুল", false)
        )));
    }

    public static List<Subject> getActiveSyllabus(String optionalSubject) {
        boolean isEcon = "econ".equals(optionalSubject);
        List<Subject> out = new ArrayList<>();
        for (Subject s : FULL_SYLLABUS) {
            if (isEcon && (s.id.equals("bio1") || s.id.equals("bio2"))) continue;
            if (!isEcon && (s.id.equals("econ1") || s.id.equals("econ2"))) continue;
            out.add(s);
        }
        return out;
    }

    public static Map<String, Chapter> buildChapterIndex(List<Subject> list) {
        Map<String, Chapter> idx = new LinkedHashMap<>();
        for (Subject s : list) {
            for (Chapter c : s.chapters) idx.put(c.id, c);
        }
        return idx;
    }

    public static int countChapters(List<Subject> list) {
        int n = 0; for (Subject s : list) n += s.chapters.size(); return n;
    }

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

    public static String formatSeconds(long sec) {
        if (sec <= 0) return "০ সে.";
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        StringBuilder sb = new StringBuilder();
        if (h > 0) sb.append(bn(h)).append(" ঘণ্টা ");
        if (m > 0 || h > 0) sb.append(bn(m)).append(" মি. ");
        sb.append(bn(s)).append(" সে.");
        return sb.toString();
    }

    public static String todayStr() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static int todayJsDayOfWeek() {
        // Java Calendar: SUNDAY=1..SATURDAY=7 -> JS: 0..6
        return Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1;
    }

    public static int jsDayOfWeek(String dateStr) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr);
            Calendar c = Calendar.getInstance(); c.setTime(d);
            return c.get(Calendar.DAY_OF_WEEK) - 1;
        } catch (Exception e) { return 0; }
    }

    public static String dayShift(String dateStr, int deltaDays) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date d = sdf.parse(dateStr);
            Calendar c = Calendar.getInstance(); c.setTime(d);
            c.add(Calendar.DAY_OF_MONTH, deltaDays);
            return sdf.format(c.getTime());
        } catch (Exception e) { return dateStr; }
    }

    public static int daysBetween(String a, String b) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date da = sdf.parse(a); Date db = sdf.parse(b);
            long diff = db.getTime() - da.getTime();
            return (int) Math.round(diff / 86400000.0);
        } catch (Exception e) { return 0; }
    }

    public static String diffLabel(String diff) {
        if ("easy".equals(diff)) return "🟢 সহজ";
        if ("hard".equals(diff)) return "🔴 কঠিন";
        return "🟡 মাঝারি";
    }
}
