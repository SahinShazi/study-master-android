# Technical Architecture — Study Master Suite

## 1. Zero-WebView Pure Native Stack
Both APKs are built directly with Android SDK Platform 34 CLI tooling without Gradle overhead or WebView:
- **UI:** Programmatic Android Views + custom `Canvas` components (`ProgressRingView`, `TimerDialView`, `WeeklyChartView`, `HeatmapView`, `ConfettiView`, `WelcomeArtView`).
- **Fonts:** Embedded `Hind Siliguri` (Bengali with `includeFontPadding=true`), `Outfit` (tabular numerals), and `Font Awesome 6` TTF glyph rendering via `Icons.java`.
- **Background Work:**
  - `TimerService` (`foregroundServiceType="specialUse"`) handles reliable background countdown & ongoing progress notification.
  - `RemoteCheckJobService` + `BootReceiver` poll remote config every 15 minutes even when the app is closed.

## 2. Offline-First Non-Destructive Sync
All state lives in atomic JSON files inside app-private storage (`filesDir`). On cloud reconnect, `AppState.mergeFromRemote()` performs a union merge:
- **Chapter steps:** `local OR remote` (completed work is never erased)
- **Study log seconds:** `Math.max(local, remote)` per ISO date
- **Goals:** Union merged by goal ID
- **Academic profile:** Prefers onboarded & newer `updatedAt`
- **Safety backups:** Local `safety_backup_<uid>.json` + remote `/users/{uid}/backup`

## 3. Firebase Realtime Database Schema
```text
/
├── app_config/
│   ├── announcement/     { active, id, title, message, type, actionUrl }
│   ├── maintenance/      { active, title, message }
│   ├── appUpdate/        { latestVersionCode, latestVersionName, message, downloadUrl, forceUpdate }
│   ├── branding/         { appName, authorName, tagline }
│   ├── featureFlags/     { routineEnabled, timerEnabled, cloudSyncEnabled }
│   ├── curriculum/       { version, jsonUrl }
│   └── defaultRoutine/   { title, room, timeRange, days: { "0": [...], ... } }
├── curriculum_data/      { version, classes, groups, religions, boards, subjects }
├── admin_accounts/
│   └── {sanitized_email}/ { name, email, passwordHash, role, createdAt }
└── users/
    └── {uid}/
        ├── profile/      { firstName, lastName, fullName, college, roll, reg, batch, photoUrl, email }
        ├── academic/     { onboarded, skipped, classLevel, group, religion, board, examYear, selectedSubjectIds, updatedAt }
        ├── routine/      { title, room, timeRange, isCustom, updatedAt, days }
        ├── status/       { banned, updatedAt }
        ├── data/         { progress, goals, studyLog, streak, streakDate, targetDate, revGapDays, theme, focusChapterId, rev }
        └── backup/       { ...snapshot, savedAt }
```
