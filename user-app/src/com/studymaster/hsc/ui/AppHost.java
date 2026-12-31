package com.studymaster.hsc.ui;

import com.studymaster.hsc.data.AppState;
import com.studymaster.hsc.data.FirebaseClient;
import com.studymaster.hsc.data.StorageManager;
import com.studymaster.hsc.data.SyllabusData;
import com.studymaster.hsc.data.UserProfile;

import java.util.List;
import java.util.Map;

public interface AppHost {
    AppState state();
    ThemeManager theme();
    StorageManager storage();
    FirebaseClient firebase();
    UserProfile profile();
    String optionalSubject();
    List<SyllabusData.Subject> activeSyllabus();
    Map<String, SyllabusData.Chapter> chapterIndex();
    int totalChapters();
    int totalSteps();

    void save(boolean instant);
    void refreshAll();
    void refreshStatsOnly();
    void toast(String msg, String kind);
    void celebrate();
    void goTab(int idx);
    void openScreen(String key);
    void toggleTheme();
    void startStudyWith(String chapterId, int minutes);
    void jumpToChapter(String chapterId);
    void openChapterVideos(String chapterId);
    void setMergeClassesEnabled(boolean enabled);
    void openAddVideoForChapter(String chapterId);
    void openRoutine();
    void openAuthModal();
    void openProfileModal();
    void openChapterPickerModal();
    void openManualTimeModal();
    void openManualBackupModal();
    void openResetConfirmModal();
    void openOnboardingWizard();
    void openWelcomeGuide();
    void openRoutineEditor();
    void exportBackupFile();
    void ensureNotificationPermission();
    com.studymaster.hsc.data.RemoteConfigManager remoteConfig();
    com.studymaster.hsc.data.RoutineManager routineManager();
    void triggerImportBackup();
    void switchOptionalSubject(String opt);
    void handleLogout();
    void handleChangePassword(String newPass);
    void onLiveStudyTimeChanged();
    void updateChapterPickerTrigger();
}
