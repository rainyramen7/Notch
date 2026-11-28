# Notch

A private, local-first Android app (Kotlin, Jetpack Compose, Material 3) to track children's growth, approximate percentiles, auto-recommended clothing sizes, shoe sizes, and next-purchase gear specs — designed with a calm **Warm Editorial / Paper** aesthetic.

- **Local-first & offline**: Room/SQLite on-device is the source of truth. No proprietary backend, no Firebase/Supabase, no analytics, no ads, and no hardcoded personal data.
- **Under-10-second logging**: Sparse entries (fill only what changed), previous values shown as hints, live approximate WHO/CDC percentiles, and auto-generated US clothing size recommendations as you enter height or weight.
- **Human-readable Google Drive sync (`notch.json`)**: Syncs a single pretty-printed `Notch/notch.json` file using only Google's least-privilege `drive.file` scope. Open `notch.json` directly in Google Drive, macOS TextEdit, or a future Mac app anytime — no proprietary database or lock-in.

---

## Core Features

1. **Profiles & Quick Logging**
   - Create one profile per child in-app (name, birthdate, and optional percentile reference curve: Combined / Girl / Boy).
   - Log any subset of: **date**, **height**, **weight**, **inseam**, **clothing size**, **shoe size**, **next purchase spec** (e.g., `rain boots size 11C, max $35`), and **free-text note**.
   - **Imperial by default** (`in` / `ft-in`, `lb`), with a Settings toggle to display **Metric** (`cm`, `kg`) anytime.
2. **Auto-Recommended Clothing Size**
   - Automatically approximates US kids clothing sizes (`NB` → `18-24M` → `2T–5T` → `S (6-7)` → `XL (14-16)`) from height and/or weight.
   - When height and weight fall in different bands, picks the larger band for comfortable fit and explains why (e.g., *"By height (5T; weight fits 4T)"*). You can always override with an exact brand size.
3. **Approximate Percentiles & Growth Chart**
   - Offline **WHO (0–24 months)** and **CDC (2–18 years)** LMS Box-Cox percentile approximation for height-for-age and weight-for-age.
   - Growth chart displays subtle dashed **10th, 50th, and 90th percentile** reference curves behind your child's measurements.
   - *Note: Percentiles are approximate reference values for casual family tracking only, not medical advice.*
4. **At-a-Glance Home Screen & Fit Alerts**
   - Pulls the latest recorded reading per metric independently with recency (`2w ago`), pinned **Next to buy** card (with 1-tap *Bought*), and **"Likely outgrown soon"** flags based on recommended size vs. logged size, height/inseam growth deltas, and age-adjusted cadence (with 1-tap *Still fits* snooze).
5. **Private Sync & Local Backups**
   - **Per-record Last-Write-Wins (LWW) merge** with soft-delete tombstones so two parents logging offline merge cleanly inside the single `notch.json` file.
   - Automatic rolling **local pre-sync backups** (last 15 snapshots) saved on-device before any remote merge or manual JSON import.
   - Manual **Export / Import `notch.json`** via Android's system file picker.

---

## Public GitHub Safety

This repository is structured so **no sensitive data or credentials are ever committed**:
- `.gitignore` excludes `local.properties`, `secrets.properties`, `google-services.json`, `*.jks`, `*.keystore`, `client_secret*.json`, and exported `notch.json` / backup files.
- Notch uses Google Play Services `Identity.getAuthorizationClient` with an **Android OAuth Client ID** (matched by package name + signing certificate SHA-1), so **no OAuth client secret is ever embedded in the app or repository**.
- Copy `local.properties.example` to `local.properties` locally and set `sdk.dir`.

---

## Building in Android Studio

1. Clone this repository and open the `Notch` folder in **Android Studio** (Meerkat / Ladybug or newer, JDK 17–21, Android SDK 36).
2. Copy `local.properties.example` → `local.properties` and verify `sdk.dir` points to your Android SDK.
3. Build & run on a device or emulator (works 100% offline immediately without configuring Google Cloud).
4. Run unit tests from terminal:
   ```bash
   ./gradlew testDebugUnitTest
   ```

---

## Google Cloud & Shared Drive Sync Setup

To enable two-phone sync via a single shared `Notch/notch.json` file in Google Drive:

### 1. Create a Google Cloud Project & Enable Drive API
1. Open [Google Cloud Console](https://console.cloud.google.com/) and create a project (e.g., `Notch Personal Sync`).
2. Go to **APIs & Services → Library**, search for **Google Drive API**, and click **Enable**.

### 2. Configure the OAuth Consent Screen
1. Go to **APIs & Services → OAuth consent screen** (or **Google Auth Platform → Branding / Audience**).
2. Choose **External** user type (for standard `@gmail.com` accounts).
3. Fill in the app name (`Notch`) and support email.
4. Under **Scopes**, add **only**:
   ```
   https://www.googleapis.com/auth/drive.file
   ```
   *(Do not add full `drive` scope — Notch only ever requests `drive.file`.)*
5. Under **Test users**, add the shared Google account email that both phones will use to sync.

### 3. Create an Android OAuth Client ID
1. Get the SHA-1 fingerprint of your debug (or release) signing keystore:
   ```bash
   ./gradlew signingReport
   ```
   Copy the `SHA1` value under `Variant: debug` (and repeat for your release keystore when building release APKs).
2. In Google Cloud Console, go to **APIs & Services → Credentials → Create Credentials → OAuth client ID**.
3. Application type: **Android**.
4. Package name: `com.notch.app`
5. Paste your **SHA-1 certificate fingerprint** and click **Create**.
   - *No `google-services.json` or client secret file needs to be added to the repo — Google Play Services verifies your app automatically via package name + SHA-1.*
   - **Important**: If you install debug builds from two different computers, both debug keystores have different SHA-1s. Either build the APK from one machine (or shared release keystore) or add both SHA-1 fingerprints as Android OAuth clients in the same Google Cloud project.

### 4. Connect Both Phones to the Same `Notch/notch.json`
1. **Shared Google account**: Add the shared Google account (the one both parents have access to) in Android system settings on **Phone A** and **Phone B** (or choose it when prompted by Google Sign-In inside Notch).
2. **Phone A**:
   - Open Notch → **Settings (gear icon)** → **Connect Google Drive & sync**.
   - Choose your shared Google account and approve access to files created by Notch (`drive.file`).
   - Notch creates `Notch/notch.json` inside that Drive account and uploads your current records.
3. **Phone B**:
   - Open Notch → **Settings** → **Connect Google Drive & sync** → choose the **same shared Google account**.
   - Because `drive.file` authorizes files created by Notch for that account, Phone B automatically discovers `Notch/notch.json` and merges it locally.
4. **Reading outside the app**:
   - Open Google Drive on web, iOS, Android, or macOS → open `Notch/notch.json`.
   - The top `latestSummary` section gives a human-readable snapshot of every child's current height, weight, approximate percentiles, clothing size, recommended size, shoe size, and next purchase.

---

## `notch.json` Schema (v1 — Mac Companion Ready)

`notch.json` is pretty-printed UTF-8 JSON. Canonical measurement fields are stored in Imperial (`heightIn`, `weightLb`, `inseamIn`) so the file is immediately human-readable in Google Drive while trivial to convert to Metric (`× 2.54` cm, `× 0.45359237` kg).

```json
{
  "schemaVersion": 1,
  "app": "Notch",
  "canonicalUnits": "imperial",
  "updatedAtIso": "2026-11-28T07:30:00Z",
  "updatedAtEpochMs": 1795851000000,
  "exportedByDeviceId": "uuid-string",
  "latestSummary": [
    {
      "name": "Example Child",
      "birthDate": "2022-05-10",
      "age": "4y 6m",
      "height": "3' 6.5\" (42.5 in)",
      "approxHeightPercentile": "~68th %ile",
      "weight": "38.5 lb",
      "approxWeightPercentile": "~54th %ile",
      "inseam": "17 in",
      "clothingSize": "5T",
      "recommendedClothingSize": "5T",
      "shoeSize": "11C",
      "nextPurchase": "Rain boots size 12C, max $35",
      "alerts": []
    }
  ],
  "children": [
    {
      "id": "uuid-string",
      "name": "Example Child",
      "birthDateIso": "2022-05-10",
      "sex": "UNSPECIFIED",
      "snoozedClothingUntilIso": null,
      "snoozedShoeUntilIso": null,
      "createdAtEpochMs": 1795850000000,
      "updatedAtEpochMs": 1795850000000,
      "updatedAtIso": "2026-11-28T07:13:20Z",
      "deletedAtEpochMs": null
    }
  ],
  "entries": [
    {
      "id": "uuid-string",
      "childId": "uuid-string",
      "dateIso": "2026-11-28",
      "heightIn": 42.5,
      "weightLb": 38.5,
      "inseamIn": 17.0,
      "clothingSize": "5T",
      "clothingSizeAuto": true,
      "shoeSize": "11C",
      "note": "Well-child visit",
      "nextPurchaseSpec": "Rain boots size 12C, max $35",
      "nextPurchaseCompleted": false,
      "createdAtEpochMs": 1795850500000,
      "updatedAtEpochMs": 1795850500000,
      "updatedAtIso": "2026-11-28T07:21:40Z",
      "deletedAtEpochMs": null
    }
  ]
}
```

### Merge Rules for Any Companion Client (e.g., macOS)
- Ignore `latestSummary` when reading (regenerate it when writing).
- Merge `children` and `entries` independently by `id` using `updatedAtEpochMs` (**Last-Write-Wins**).
- Never hard-remove deleted rows immediately — set `deletedAtEpochMs` and bump `updatedAtEpochMs` so deletions sync cleanly across devices.

---

## Two-Phone Sync Test Plan

1. **Initial Setup & Readability**
   - Install Notch on Phone A (fresh install → verify zero pre-populated profiles).
   - Add 1 child profile and 1 measurement entry (height + weight → confirm approximate percentile and auto-recommended clothing size populate).
   - Connect Google Drive on Phone A and tap **Sync now**.
   - Open Google Drive in a browser or on Mac → verify `Notch/notch.json` exists, opens cleanly as readable JSON, and shows accurate `latestSummary`.
2. **Second Phone Pull**
   - Install Notch on Phone B → Settings → **Connect Google Drive & sync** using the same shared Google account.
   - Verify Phone B automatically discovers `Notch/notch.json` and displays the child profile, growth chart, and entry.
3. **Concurrent Offline Merge (LWW)**
   - Turn on Airplane Mode on both Phone A and Phone B.
   - On Phone A, log a new **height** entry for the child.
   - On Phone B, log a new **shoe size + next purchase** entry for the same child.
   - Reconnect Phone A to the internet and tap **Sync now** (uploads Phone A's entry).
   - Reconnect Phone B to the internet and tap **Sync now** → verify Phone B merges **both** entries (neither parent's entry is lost) and increments its local pre-sync backup count.
   - Tap **Sync now** on Phone A → verify Phone A now has both entries too.
4. **Edit & Delete Tombstone Propagation**
   - On Phone A, edit an entry's note and delete a test entry → sync.
   - Launch Phone B (or tap **Sync now**) → verify the edited note updates and the deleted entry disappears.
5. **Manual JSON Export / Import**
   - Export `notch.json` via Settings → **Export JSON**, clear app data (or test on a fresh emulator), and use **Import JSON** → confirm full offline restoration without Google Drive.
