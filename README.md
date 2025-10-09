# 🚦 Mobile Traffic Violation App

[![Made with Kotlin](https://img.shields.io/badge/Kotlin-1.9-blue?logo=kotlin&logoColor=white)](https://kotlinlang.org/)  
[![Android Studio](https://img.shields.io/badge/Android%20Studio-IDE-green?logo=androidstudio&logoColor=white)](https://developer.android.com/studio)  
[![Firebase](https://img.shields.io/badge/Firebase-Backend-orange?logo=firebase&logoColor=white)](https://firebase.google.com/)  
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-UI-blueviolet?logo=android&logoColor=white)](https://developer.android.com/jetpack/compose)  
[![License](https://img.shields.io/badge/License-Academic-lightgrey)](#license)

---

## 📱 Project Summary

**Mobile Traffic Violation App** is an Android application built with **Kotlin** and **Jetpack Compose** that lets citizens and authorized officers report traffic violations using photos or videos. The app detects license plates using ML Kit OCR and stores reports in Firestore. Authorized officers (admin role) can review, verify, or reject reports from a dedicated dashboard.

This project was developed as part of a **B.E. Final Year Mini-Project** under the subject *Mobile Computing*.

---

## ✨ Key Features (Current / Implemented)

- ✅ **User Authentication**: Email/password sign up and login using Firebase Authentication.
- ✅ **Role-based access**: Users have roles (`user` or `admin`). Admins get additional functionality in a dedicated dashboard.
- ✅ **Report Violations (Users & Admins)**: Both citizens and admins/police can capture or upload images/videos and submit reports.
- ✅ **OCR Integration**: ML Kit Text Recognition extracts license plate candidates from images to pre-fill the plate field.
- ✅ **Media handling**:
  - Images: read, Base64-encoded and stored with the violation.
  - Videos: a thumbnail is extracted, Base64-encoded and stored (video duration extraction logic available in utilities).
  - (Note: large binary uploads are currently stored as Base64 in Firestore — see Known Limitations / Recommended Improvements below.)
- ✅ **Admin dashboard**:
  - View all violations
  - Filter by status: `all`, `pending`, `verified`, `rejected`
  - Verify / Reject reports (updates `status`, `verifiedBy`, timestamps)
  - Admins can upload/submit violations as well.
- ✅ **Refresh & Logout**: Refresh and Logout buttons are available for both normal users and admins (top app bar).
- ✅ **Offline persistence**: Firestore offline persistence enabled in `MainApplication.kt`.
- ✅ **Simple, modern UI** using Jetpack Compose Material 3.

---

## How it works (high level)

1. **Auth** — Users register/login with email & password. A `users` Firestore document with `role` is created (default role = `user`).
2. **Report** — From the Report screen, user picks an image or video. If image, OCR runs and extracts likely license plate text candidates. User taps **Upload** → the app encodes media (Base64) and saves a `Violation` document in Firestore.
3. **Admin review** — An admin can open the Admin Dashboard to view, filter, verify, or reject reports. Verified/rejected updates are recorded with timestamps and `verifiedBy`.
4. **Storage** — Each `Violation` document stores metadata and media (images or thumbnails for videos) in Base64 format. This can be migrated to Firebase Storage if you want to handle larger videos or better performance.

---

## Tech stack

- **Language**: Kotlin  
- **UI**: Jetpack Compose (Material 3)  
- **Backend / Services**: Firebase — Auth, Firestore, (ML Kit for OCR)  
- **Architecture**: Clean Kotlin + modular code (activities / utils / repository)  
- **Build**: Gradle, Android Studio

---

## Project structure (do not change)

```bash
MobileTrafficViolationApp/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/atharva/trafficviolationapp/
│   │   │   │   ├── activities/       → Contains MainActivity.kt, AdminActivity.kt, AuthActivity.kt
│   │   │   │   ├── adapters/         → Contains AdminViolationAdapter.kt, ViolationAdapter.kt
│   │   │   │   ├── ui.theme/         → Contains Color.kt, Theme.kt, Type.kt
│   │   │   │   ├── models/           → Contains Violation.kt, User.kt
│   │   │   │   ├── utils/            → Contains FirebaseHelper.kt, OCRProcessor.kt, VideoUtils.kt
│   │   │   │   ├── firebase/         → Contains ViolationRepository.kt
│   │   │   │   └── MainApplication.kt
│   │   │   ├── res/
│   │   │   │   └── drawable/         → Contains ic_launcher_background, ic_launcher_foreground, ic_video
│   │   │   ├── AndroidManifest.xml
│   ├── build.gradle(app)
├── google-services.json              → (from Firebase Console)
├── build.gradle(root)
├── README.md                         → (Project overview)
├── .gitignore
├── LICENSE                           → (Optional)
├── screenshots/                      → (Add UI screenshots for final report)
├── docs/                             → (Blueprint PDF, Final report, Source code explanation)
