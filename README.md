# SensorGuard: Android Permission & Tracker Auditor

<img src="docs/screenshots/icon.png" width="120" alt="SensorGuard icon">

SensorGuard is an Android app (Java) that audits the apps installed on a phone: which dangerous and sensor-related permissions they hold, which known tracker SDK signatures they contain, and how much privacy exposure that adds up to — expressed as an explainable risk score from 0 to 100.

Built by Md. Mursalin Ahmmed Zamzam, a 5th-semester B.Sc. CSE student at Northern University of Business and Technology, Khulna (NUBTK), as a learning and research project in smartphone sensor privacy.

## What it does
- Scans all user-installed apps on the device (no root required)
- For each app: total/granted permissions, dangerous permissions requested vs granted, sensor-related permissions (camera, microphone, location, body sensors, activity recognition, Bluetooth, nearby Wi-Fi)
- Detects 20 known tracker/analytics/ad SDK signatures (e.g. Facebook SDK, Google Measurement, AdMob, AppsFlyer, Adjust, OneSignal, Amplitude, Mixpanel) from service, receiver, provider and metadata component names
- Computes an explainable weighted risk score and level (Low / Medium / High / Critical)
- Sorts apps by risk, shows device-level summary (average risk, level counts, total tracker signatures)
- Detail screen per app with every permission marked dangerous (⚠), sensor-related (◉), granted/not granted, plus tracker signatures found (◆)
- Exports the full audit dataset as a real `.csv` file for analysis (Excel/Sheets)
- Dark premium UI: app icons, colour-coded risk chips, search, risk/tracker filters, background scan with loading, scroll-hide header

## Risk score methodology
The score measures **privacy exposure, not maliciousness**. A high score means an app holds powerful access; it does not mean the app misuses it.

- Granted dangerous permission: background location 12, microphone 10, camera / fine location / SMS / body sensors 8, contacts / call log 6, other dangerous 4
- Dangerous permission requested but not granted: 1
- Granted sensor-related permission: +2 extra
- Each known tracker signature: +3, capped at +15
- Total capped at 100. Levels: Low 0–24, Medium 25–49, High 50–74, Critical 75–100

Calibration check on one device: a notes app scored 2 (Low), Instagram 53 (High), WhatsApp 89 (Critical) — a spread that matches intuition without saturating the scale.

## First dataset (single device, 39 apps, Dec 2026)
- Average risk 29.4/100; 8 of 39 apps (20.5%) High or Critical
- 23 of 39 apps (59%) contain at least one known tracker signature; 54 signatures in total
- Most common: Facebook SDK in 17 apps (6 are Meta's own apps, where it is first-party; 11 are non-Meta), Google Measurement in 16, AdMob in 10
- Permission exposure and tracking are different risks: Telegram scored 60 with zero known tracker signatures, while a photo editor scored 28 with 6 tracker signatures
- Small utilities can be tracker-heavy: a keyboard app with 0 dangerous permissions granted contained 5 tracker signatures
- Total permission count is misleading: the app requesting the most permissions (109) scored only 27, because just 1 dangerous permission was granted

## Limitations
- Single-device case study; granted permissions reflect one user's choices
- Signature matching misses obfuscated SDKs and cannot prove that data is transmitted
- First-party SDKs (e.g. Facebook SDK inside Meta apps) must not be counted as third-party tracking
- Risk weights are a designed heuristic, calibrated on a few apps, not validated against ground-truth harm
- Without root, Android does not expose which servers an app contacts in the background, so network behaviour is out of scope

## Tech
- Java, Android SDK (min API 26), `QUERY_ALL_PACKAGES` for installed-app visibility
- Architecture: `AuditEngine` holds all audit logic (permission classification, tracker signatures, scoring) as a reusable static engine; `MainActivity` (device scan + summary + CSV export) and `AppDetailActivity` (per-app detail) are display-only

## Status
v1.0 released: scan, scoring, tracker detection, detail view, search/filter, background scanning and CSV file export are functional and tested on a real device. Download the signed APK from [Releases](https://github.com/mursalin-decen/SensorGuard/releases). Planned: first-party vs third-party tracker separation and a short research report.

## Screenshots
| Main dashboard | App detail |
|---|---|
| ![Main dashboard](docs/screenshots/main.png) | ![App detail](docs/screenshots/detail.png) |
