# VitalSense AI

A complete native Android health monitoring app built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, **WorkManager**, **Health Connect**, **Firebase Auth (Google Sign-In)**, **Cloud Firestore**, and **Gemini via Firebase AI Logic**.

> **Medical Disclaimer:** VitalSense AI is designed for educational wellness tracking only. It is not a medical device and does not provide diagnosis, treatment, or medication advice. Rule-based risk estimates are clearly labeled *"Rule-based estimate, not a diagnosis"*.

---

## Architecture Overview

VitalSense AI follows **MVVM + Repository** architecture with unidirectional data flow (`StateFlow` / `collectAsStateWithLifecycle`) and offline-first local storage.

```
UI Layer (Jetpack Compose + Material 3)
  ├── Splash, Onboarding (3 pages + disclaimer), Welcome Auth (Google / Guest)
  ├── Home, Metric Detail, Trends, Insights, AI Assistant, History, Profile & Settings
  └── Reminders/Goals/Badges, Guided Breathing Exercise
            │
            ▼
ViewModel Layer
  ├── MainViewModel (Room + DataStore + Health Connect + Reminders + Alerts + Cloud Sync)
  └── HealthAssistantViewModel (Firebase AI Logic streaming chat + model failover)
            │
            ▼
Repository & Domain Layer
  ├── ProfileRepository / HealthRepository / ReminderRepository (Room + Flow)
  ├── FirestoreSyncRepository (owner-isolated cloud backup; DEMO excluded)
  ├── RiskPredictor interface -> RuleBasedRiskPredictor (swappable for TFLite)
  ├── VitalValidation (strict input bounds; never invents missing values)
  └── ConsecutiveAlertTracker (2-in-a-row rule + >180/120 crisis rule)
            │
            ▼
Platform Integrations
  ├── Room SQLite (offline-first local database) & DataStore Preferences
  ├── WorkManager + BootReceiver (restart-surviving medication/water reminders)
  ├── Health Connect SDK (read Heart Rate, BP, aggregated Steps, Sleep)
  ├── Android PdfDocument + FileProvider (weekly chart PDF & CSV export)
  ├── AppWidgetProvider (Home Screen widget for Steps & Heart Rate)
  └── Firebase Auth (Credential Manager), Cloud Firestore, App Check, Gemini AI Logic
```

---

## Key Features Implemented

### Stage 1 — Foundation & Dashboard
- Material 3 teal clinical palette with Light, Dark, and System themes, edge-to-edge layout, and adaptive `NavigationBar` / `NavigationRail`
- Splash screen, 3-page Onboarding with custom illustrations and required medical disclaimer
- Profile setup/edit with validation and automatic BMI calculation
- **Demo Mode** (enabled by default): emits realistic readings every 5s, seeds 30 days of sample history, supports Normal / Stressed / High Risk scenarios, and clearly labels data as local-only
- Home dashboard with 4 clickable vital cards, risk gauge, stress score, daily goal rings, SOS dialog (pre-filled SMS & dialler — nothing sent silently)

### Stage 2 — Tracking, Risk Engine & Alerts
- Manual reading entry & editing with strict bounds (`HR 30–220`, `Sys 70–250`, `Dia 40–150`, `Dia < Sys`, `Sleep 0–16`, `Steps 0–100,000`); blank fields remain `null` (`"No data"`)
- `RiskPredictor` interface + `RuleBasedRiskPredictor` (weighted BP, HR, sleep, steps, BMI, age; stress score from 7-day HR delta and short sleep)
- Metric Detail charts (min/max/avg + readings list), Day/Week/Month **Trends** comparing against previous period, ranked **Insights**, filterable/editable **History**
- Consecutive abnormal alert notifications (2 readings in a row) + immediate hypertensive crisis (`>180/120 mmHg`) warning banner
- Unit tests (`VitalValidationTest` & `RuleBasedRiskPredictorTest`)

### Stage 3 — Cloud Security & Gemini AI Assistant
- **Google Sign-In** via Jetpack Credential Manager (`GetSignInWithGoogleOption` + silent startup restore) alongside **Continue as Guest**
- Offline-first **Cloud Firestore** sync on a single named database with owner-only security rules (`firestore.rules`) that **strictly block `DEMO` uploads**
- Delete Account & Data clears both cloud records and local Room tables
- **Gemini AI Health Assistant** powered by Firebase AI Logic (`gemini-4-hydrogen` primary + `gemini-3.5-flash-lite` fallback) with App Check attestation, 7-day context summary, streaming replies, suggested questions, and non-diagnosis guardrails

### Stage 4 — Device Integrations, Reports & Localization
- **Health Connect** integration reading Heart Rate, Blood Pressure, aggregated daily Steps, and Sleep Session duration with graceful unavailable/denied handling
- **Reminders** (Medication, Water, Vitals Check) persisted in Room and scheduled with **WorkManager** + `BOOT_COMPLETED` receiver to survive device restarts
- **Streaks & Badges** calculated from tracking history and daily goal progress
- **Guided Breathing Exercise** with smooth animated 4-7-8 Calm and Box 4-4-4 cycles
- **Weekly PDF Report** (with drawn Heart Rate, Systolic BP, and Steps charts) & **CSV Export** shared through `FileProvider` and the Android share sheet
- **Home Screen Widget** (`VitalSenseWidgetProvider`) showing latest heart rate, steps, and risk label
- **English / Tamil (`தமிழ்`)** instant in-app language switcher (`res/values-ta/strings.xml`)

---

## Project Structure

```
app/src/main/java/com/example/
  ├── ai/              # HealthAssistantViewModel (Firebase AI Logic streaming)
  ├── alerts/          # ConsecutiveAlertTracker & VitalsAlertNotifier
  ├── data/
  │   ├── demo/        # DemoDataGenerator (30-day seed + live 5s ticker)
  │   ├── local/       # Room entities, DAOs, VitalSenseDatabase
  │   ├── preferences/ # DataStore AppPreferences
  │   ├── remote/      # FirestoreSyncRepository
  │   └── repository/  # Profile, Health, and Reminder repositories
  ├── domain/
  │   ├── model/       # HealthModels, WellnessModels, VitalValidation, BadgeEvaluator
  │   └── predictor/   # RiskPredictor interface & RuleBasedRiskPredictor
  ├── firebase/        # AppCheckInit, GoogleAuthHelper, FirestoreErrorHandler
  ├── healthconnect/   # HealthConnectManager
  ├── reminders/       # ReminderScheduler, ReminderWorker, BootReceiver
  ├── reports/         # ReportExporter (PdfDocument charts + CSV)
  ├── ui/              # Theme, Navigation, Components, Screens, MainViewModel
  └── widget/          # VitalSenseWidgetProvider
```

---

## Running Unit Tests

```bash
./gradlew :app:testDebugUnitTest --tests "com.example.VitalValidationTest" --tests "com.example.RuleBasedRiskPredictorTest"
```

## Swapping in a TensorFlow Lite Model Later

Implement the `RiskPredictor` interface (`app/src/main/java/com/example/domain/predictor/RiskPredictor.kt`) with your TFLite interpreter and swap the instance inside `VitalSenseContainer.riskPredictor` in `VitalSenseApplication.kt`.

## Firebase Setup & Rules

- Firebase configuration is stored in `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`.
- Security rules live in `firestore.rules` and strictly enforce per-user ownership and block `DEMO` data uploads.
- Firestore rules test cases are provided in `firestore.test.js` (run locally against the Firestore emulator when Node.js is available: `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`).
