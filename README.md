# 🚦 Mobile Traffic Violation Detection App  

[![Made with Kotlin](https://img.shields.io/badge/Kotlin-1.9-blue?logo=kotlin&logoColor=white)](https://kotlinlang.org/)  
[![Android Studio](https://img.shields.io/badge/Android%20Studio-IDE-green?logo=androidstudio&logoColor=white)](https://developer.android.com/studio)  
[![Firebase](https://img.shields.io/badge/Firebase-Backend-orange?logo=firebase&logoColor=white)](https://firebase.google.com/)  
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-UI-blueviolet?logo=android&logoColor=white)](https://developer.android.com/jetpack/compose)  
[![License](https://img.shields.io/badge/License-Academic-lightgrey)](#license)  

---

### 📱 Overview  
The **Mobile Traffic Violation Detection App** is a professional Android application built with **Kotlin** and **Jetpack Compose**.  
It allows citizens to report traffic violations by capturing/uploading media and automatically detecting license plates using **OCR (ML Kit)**. Reports are securely stored in **Firebase**, where traffic officers can review, verify, and notify users.  

This project was developed as part of my **B.E. Final Year Mini-Project** under the subject *Mobile Computing*.  

---

### ✨ Features  
- 📸 **Capture or Upload Media**: Report violations with photo/video evidence.  
- 🗺️ **Location Tracking**: Auto-capture GPS location of the violation.  
- 🔤 **OCR Integration**: Detect and extract license plate numbers using ML Kit.  
- ☁️ **Cloud Storage**: Store evidence securely on **Firebase Storage**.  
- 📂 **Firestore Database**: Manage structured violation records.  
- 👮 **Admin Panel**: Officers can review reports, verify, and update status.  
- 🔔 **Notifications**: Users get notified once their report is reviewed.  

---

### 🛠️ Tech Stack  
- **Language**: Kotlin  
- **UI Framework**: Jetpack Compose + Material Design 3  
- **Backend**: Firebase (Firestore, Storage, Auth, ML Kit OCR)  
- **Architecture**: MVVM (Model–View–ViewModel)  
- **Tools**: Android Studio, Git, Gradle  

---

### 📂 Project Structure  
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
