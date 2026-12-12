# Notch

A private, local-first Android app (Kotlin, Jetpack Compose, Material 3) to track children's growth, approximate percentiles, auto-recommended clothing sizes, shoe sizes, and next-purchase gear specs — designed with a calm **Warm Editorial / Paper** aesthetic.

- **Local-first & offline**: Room/SQLite on-device is the source of truth. No proprietary backend, no Firebase/Supabase, no analytics, no ads, and no hardcoded personal data.
- **Under-10-second logging**: Sparse entries (fill only what changed), previous values shown as hints, live approximate WHO/CDC percentiles, and auto-generated US clothing size recommendations as you enter height or weight.
- **2-minute Google Sheets sync**: Syncs both parents' phones with one normal shared Google Sheet via a tiny Apps Script (`google-apps-script/Code.gs`) — **zero Google Cloud Console, zero OAuth, zero SHA-1 setup**, instantly readable and bulk-editable in Google Sheets!

---

## Core Features

1. **Profiles & Quick Logging**
   - Create one profile per child in-app (name, birthdate, and optional percentile reference curve: Combined / Girl / Boy).
   - Log any subset of: **date**, **height**, **weight**, **inseam**, **clothing size**, **shoe size**, **next purchase spec** (e.g., `rain boots size 11C, max $35`), and **free-text note**.
   - **Imperial by default** (`in` / `ft-in`, `lb`), with a Settings toggle to display **Metric** (`cm`, `kg`) anytime.
2. **Auto-Recommended Clothing Size**
   - Automatically approximates US kids clothing sizes (`NB` → `18-24M` → `2T–5T` → `S (6-7)` → `XL (14-16)`) from height and/or weight.
   - When height and weight fall in different bands, picks the larger band for comfortable fit and explains why (e.g., *"By height (5T; weight fits 4T)"*). Override with an exact brand size anytime.
3. **Approximate Percentiles & Growth Chart**
   - Offline **WHO (0–24 months)** and **CDC (2–18 years)** LMS Box-Cox percentile approximation for height-for-age and weight-for-age.
   - Growth chart displays subtle dashed **10th, 50th, and 90th percentile** reference curves behind your child's measurements.
   - *Note: Percentiles are approximate reference values for casual family tracking only, not medical advice.*
4. **At-a-Glance Home Screen & Fit Alerts**
   - Pulls the latest recorded reading per metric independently with recency (`2w ago`), pinned **Next to buy** card (with 1-tap *Bought*), and **"Likely outgrown soon"** flags based on recommended size vs. logged size, height/inseam growth deltas, and age-adjusted cadence (with 1-tap *Still fits* snooze).
5. **Private Sync & Local Backups**
   - **Per-record Last-Write-Wins (LWW) merge** with soft-delete tombstones so two parents logging offline merge cleanly without clobbering each other.
   - **3-second Phone 2 pairing**: Scan a QR code from Phone 1 using Phone 2's normal Camera app (or paste a `notch://pair` link).
   - Automatic rolling **local pre-sync backups** (last 15 snapshots) saved on-device before every remote merge or manual JSON import, plus manual **Export / Import `notch.json`**.

---

## 2-Minute Google Sheets Sync Setup (No Google Cloud Console!)

Your data lives in a single normal Google Sheet in Google Drive with three formatted tabs: **`Summary`** (live overview), **`Children`**, and **`Entries`**.

### Step 1: Create Your Shared Google Sheet
1. Open [Google Sheets](https://sheets.google.com) and create a new spreadsheet (e.g., `Notch — Kids Growth & Gear`).
2. Click **Share** and share it with the other parent/guardian so both of you can read/edit it anytime.

### Step 2: Deploy the Sync Script (Done Once)
1. Inside the spreadsheet, click **Extensions → Apps Script**.
2. Delete the placeholder `myFunction()` code and paste the contents of [`google-apps-script/Code.gs`](google-apps-script/Code.gs). Click **Save**.
3. Choose a private passphrase (anything memorable/strong) and set it in Apps Script:
   - Click **Project Settings** (gear icon on the left) → **Script Properties** → **Add script property**:
     - **Property**: `NOTCH_SECRET`
     - **Value**: `<your-chosen-passphrase>`
   - *(Alternatively, replace `CHANGE_ME_BEFORE_DEPLOYING` at the top of `Code.gs`.)*
4. Click **Deploy → New deployment**:
   - Click the gear icon next to *Select type* → **Web app**
   - **Execute as**: `Me`
   - **Who has access**: `Anyone` *(required so Notch can sync without OAuth; every request is verified against your `NOTCH_SECRET` passphrase)*
5. Click **Deploy**, approve Google's one-time authorization prompt, and copy the **Web app URL** (ends in `/exec`).

### Step 3: Connect Phone 1 & Pair Phone 2
1. **Phone 1**: Open Notch → **Settings (gear icon)** → paste your **Web App URL** and **Sync passphrase** → tap **Connect & sync Sheet**.
2. **Phone 2**: On Phone 1, tap **Pair second phone (QR / link)**. Point Phone 2's normal Camera app at the QR code and tap the `notch://pair` link (or copy/send the link and tap **Paste pairing link from Phone 1** in Settings). Phone 2 connects and syncs automatically!

---

## Bulk-Loading Your Kids' Existing History

With Google Sheets sync, loading historical doctor visits and measurements takes seconds:

1. In the Apps Script editor toolbar, pick **`initializeTabs`** from the function dropdown and click **Run** (or tap **Sync now** once in Notch) to create the `Summary`, `Children`, and `Entries` tabs.
2. In the **`Children`** tab, add one row per child — you only need to fill:
   - `name` (e.g., `Maya`)
   - `birthDateIso` (`YYYY-MM-DD`, e.g., `2022-05-10`)
   - `sex` (optional: `FEMALE`, `MALE`, or leave blank for combined)
   - *Leave `id` and timestamp columns blank — Notch fills them automatically on sync!*
3. In the **`Entries`** tab, paste your historical rows — you only need to fill:
   - `childName` (matching `Children.name` — no need to copy UUIDs!)
   - `dateIso` (`YYYY-MM-DD`)
   - Any combination of `heightIn`, `weightLb`, `inseamIn`, `clothingSize`, `shoeSize`, `nextPurchaseSpec`, `note`
   - *Leave `id`, `childId`, and timestamp columns blank — `Code.gs` resolves `childName` → `childId` and generates UUIDs automatically on the next sync!*
4. Tap **Sync now** in Notch → all profiles & history load into the app, percentiles & recommended sizes calculate automatically, and the **`Summary`** tab in Google Sheets populates!

---

## Public GitHub Safety

This repository never commits personal data, secrets, or signing keys:
- `.gitignore` excludes `local.properties`, `keystore.properties`, `secrets.properties`, `google-services.json`, `*.jks`, `*.keystore`, `client_secret*.json`, and exported `notch.json` / backup files.
- Your Google Sheet Web App URL and passphrase are stored strictly on-device in private app DataStore (`android:allowBackup="false"`), never in source control or exported `notch.json`.

---

## Building in Android Studio

1. Clone this repository and open `Notch` in **Android Studio** (JDK 17–21, Android SDK 36).
2. Copy `local.properties.example` → `local.properties` and set `sdk.dir`.
3. Run unit tests & build:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```

---

## `notch.json` Schema (v1 — Mac Companion Ready)

Manual exports (**Settings → Export JSON**) and the internal sync payload share the same pretty-printed UTF-8 JSON format (`schemaVersion = 1`) with canonical Imperial fields (`heightIn`, `weightLb`, `inseamIn`) for easy reading and Mac companion compatibility:

```json
{
  "schemaVersion": 1,
  "app": "Notch",
  "canonicalUnits": "imperial",
  "updatedAtIso": "2026-12-12T07:30:00Z",
  "updatedAtEpochMs": 1797060600000,
  "exportedByDeviceId": "uuid-string",
  "latestSummary": [ ... ],
  "children": [ ... ],
  "entries": [ ... ]
}
```

Merge rules for companion clients: ignore `latestSummary` on read (regenerate on write), merge `children` and `entries` independently by `id` using `updatedAtEpochMs` (**Last-Write-Wins**), and represent deletions with `deletedAtEpochMs` tombstones.

---

## Two-Phone Sync Test Plan

1. **Initial Setup & Bulk Sheet Load**
   - Deploy `Code.gs` in a shared Google Sheet and run `initializeTabs`.
   - Paste 1 child in `Children` and 2 historical rows in `Entries` (leaving `id` and `childId` blank).
   - Connect Phone 1 in **Settings → Connect & sync Sheet** → confirm the profiles, history, approximate percentiles, and growth chart appear in Notch and the `Summary` tab updates in Google Sheets.
2. **QR Pairing to Phone 2**
   - On Phone 1, tap **Pair second phone (QR / link)**.
   - Scan the QR code with Phone 2's Camera app → verify Notch opens, connects, and pulls all profiles & entries automatically.
3. **Concurrent Offline Merge (LWW)**
   - Turn on Airplane Mode on both phones.
   - On Phone 1, log a new **height** entry. On Phone 2, log a new **shoe size + next purchase** entry.
   - Reconnect Phone 1 and sync → reconnect Phone 2 and sync → verify **both** entries are preserved on both phones and in Google Sheets, and local pre-sync backup count increments.
4. **Edit & Delete Tombstone Propagation**
   - Edit an entry's note and delete a test entry on Phone 1 → sync → sync Phone 2 → verify the edit and deletion propagate cleanly.
5. **Offline JSON Export / Import**
   - Export `notch.json` in Settings, clear app data on a test device, and **Import JSON** → confirm full offline restore without network access.
