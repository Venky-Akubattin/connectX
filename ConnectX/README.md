# ConnectX 📱
Nearby contact sharing for Android. Bring two phones together, approve the connection, choose what to share, and exchange digital contact cards — no internet needed.

## Features
- Digital profile (name, college, course, phone, email, LinkedIn, GitHub, portfolio), stored only on the device
- Nearby discovery and connection via Google Nearby Connections
- Consent first: both users must accept the connection (matching code), and you pick exactly which fields to send
- Received cards are previewed; you decide whether to save them
- Save to the phone's Contacts (via the system "add contact" screen)
- QR fallback: show your vCard QR, or scan someone else's
- Saved cards list with search

## Build
1. Open this folder in Android Studio (Hedgehog or newer) and let Gradle sync.
2. Run on **two physical Android phones** (Android 8.0+). Nearby sharing can't be tested on one emulator.
3. On both phones, open the Nearby tab → Start → Connect → Accept → Share Contact.

## Structure
- `Profile.kt` – data model, local storage, vCard/QR helpers, save-to-contacts
- `NearbyManager.kt` – Nearby Connections wrapper (advertise, discover, consent, payloads)
- `Screens.kt` – Compose screens
- `MainActivity.kt` – theme, navigation

## Roadmap
Profile photo, per-contact sharing presets, Room database, connection history, custom QR themes.
