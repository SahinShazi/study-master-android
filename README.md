# Study Master — Native Android Suite (User App + Admin Panel)

<p align="center">
  <img src="web-assets/logo.png" alt="Study Master Logo" width="96" />
</p>

<p align="center">
  <strong>Personalized NCTB Syllabus Tracker & Pomodoro Study Companion for Bangladesh (Class 6 – HSC)</strong><br/>
  100% Pure Native Android (Java + Custom Canvas Views + Zero WebView) • Offline-First • Firebase Real-Time Sync
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android%207.0%2B-34D399?style=flat-square" />
  <img alt="Language" src="https://img.shields.io/badge/Language-Java%20(Zero%20WebView)-0D7A5F?style=flat-square" />
  <img alt="Curriculum" src="https://img.shields.io/badge/Curriculum-NCTB%20101%20Subjects%20%7C%20976%20Chapters-2563EB?style=flat-square" />
  <img alt="License" src="https://img.shields.io/badge/License-MIT-F59E0B?style=flat-square" />
</p>

---

## Overview

**Study Master** is a two-app native Android ecosystem crafted for Bangladeshi students from **Class 6 to HSC** across Science, Humanities, and Business Studies:

1. **Study Master (Student App — `user-app/`)**: Lightweight (2.4 MB), zero-WebView native tracker featuring personalized academic onboarding, dynamic class routines, a 6-step chapter mastery system, a background Pomodoro foreground service with live notifications, and bulletproof offline-first Firebase sync.
2. **SM Admin (Control Panel App — `admin-app/`)**: Dedicated native management console for real-time analytics, student management, remote routine editing, global notices (high-priority system notifications with sound), remote app updates, maintenance mode lock, feature flags, multi-admin accounts, and live cloud curriculum publishing.

---

## Key Features

### Student App (`com.studymaster.hsc`)
- **Complete NCTB Database (Offline Bundled):** 101 subjects & 976 chapters across Class 6, 7, 8, SSC (Science/Humanities/Business), and HSC (Science/Humanities/Business).
- **Guided Onboarding Wizard:** Welcome slides, auth-first launch flow, class/group/religion/board selection, subject multi-select, and automatic exam-year countdown calculation (1-year cycle for Class 6–10, 2-year cycle for HSC).
- **6-Step Mastery System:** Weighted progress across *Theory/Class*, *Formulas & Notes*, *CQ Practice*, *MCQ Practice*, *1st Revision*, and *Final Revision* — plus difficulty tags, note editor, and auto-detected clickable resource link pills (YouTube, Facebook, Google Drive, Instagram, TikTok).
- **Background Pomodoro Timer:** Foreground service (`TimerService`) with ongoing notification (`MM:SS`, progress bar, Pause/Resume/Stop), audio chime, haptic feedback, and daily goal tracking.
- **Dynamic Class Routine:** 7-day customizable routine editor synced with Firebase, falling back to admin global default or built-in routine.
- **Non-Destructive Cloud Sync:** Union-merge strategy (`mergeFromRemote`) ensures offline progress and study logs can **never** wipe cloud data.
- **High-Priority System Notifications:** Background `JobService` checks Firebase remote config every 15 min (and every 20s while open) to deliver announcements, app update alerts, and curriculum updates with default device sound.
- **Polished Dark & Light Themes:** Material-inspired custom palette, local `Hind Siliguri`, `Outfit`, and `Font Awesome` TTF fonts with proper Bengali metric handling.

### Admin Panel (`com.studymaster.admin`)
- **Live Analytics Dashboard:** Total registered students, active today, custom routine users, suspended count, class/group breakdown charts, total study hours, and streak leaderboard.
- **User Management:** Search/filter students, edit profiles, inspect/edit/reset individual routines, send password reset emails, suspend/unblock accounts, reset progress, or delete records.
- **Remote App Control:** Live heads-up notifications, remote app update push (with Force Update), blocking maintenance mode overlay, branding control, and live feature flags (`routine`, `timer`, `cloudSync`).
- **Live Curriculum Editor & Publisher:** Add/edit/remove subjects and chapters and publish new JSON versions directly to Firebase for instant over-the-air student updates.
- **Multi-Admin Accounts:** Update credentials and add/remove additional admins securely (SHA-256 salted password hashes).

---

## Repository Structure

```text
.
├── user-app/                  # Native Android Student App (com.studymaster.hsc)
│   ├── AndroidManifest.xml
│   ├── build.sh               # Pure CLI build (aapt2 + javac + d8 + apksigner)
│   ├── assets/                # Fonts (Hind Siliguri, Outfit, FA), images, NCTB JSON
│   ├── res/                   # Launcher icon, splash, colors, styles
│   └── src/com/studymaster/hsc/
├── admin-app/                 # Native Android Admin Panel (com.studymaster.admin)
│   ├── AndroidManifest.xml
│   ├── build.sh
│   ├── assets/
│   ├── res/
│   └── src/com/studymaster/admin/
├── web-assets/                # Logo, author portrait, splash for landing page
├── index.html                 # Marketing & download landing page
├── secrets.env.example        # Safe configuration template (copy to secrets.env)
├── ARCHITECTURE.md            # Technical architecture & Firebase RTDB schema
├── LICENSE
└── README.md
```

---

## Security & Credentials Setup

No real API keys, database URLs, admin passwords, or signing keystores are committed to this repository.

1. Copy the template:
   ```bash
   cp secrets.env.example secrets.env
   ```
2. Fill in your Firebase Web API key, RTDB URL, default admin email/password, and keystore passwords inside `secrets.env`.
3. Build either app using pure Android CLI tools (`aapt2`, `javac`, `d8`, `apksigner` — works directly on Termux or Linux):
   ```bash
   cd user-app && bash build.sh
   cd ../admin-app && bash build.sh
   ```
   Both scripts dynamically generate a temporary `Secrets.java` inside `$TMPDIR` and clean it up immediately after signing.

---

## Author

<p align="left">
  <img src="web-assets/author.jpg" width="64" style="border-radius:50%" alt="Sahin Shazi" /><br/>
  <strong>Sahin Shazi (শাহিন শাজী)</strong><br/>
  Creator & Android Developer — Study Master
</p>
