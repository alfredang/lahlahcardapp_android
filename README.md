<div align="center">

# LahLah Card — Digital Business Card

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://www.android.com/)
[![Language](https://img.shields.io/badge/Kotlin-2.1.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![ML Kit](https://img.shields.io/badge/ML%20Kit-On--device%20OCR-FF6F00?logo=google&logoColor=white)](https://developers.google.com/ml-kit/vision/text-recognition)
[![minSdk](https://img.shields.io/badge/minSdk-26-blue)](https://developer.android.com/about/versions)
[![License](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

**Scan paper business cards, turn them into shareable digital cards with a QR code — all on-device.**

<p><a href="https://play.google.com/store/apps/details?id=com.tertiaryinfotech.tapcardapp"><img alt="Get it on Google Play" src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="80"></a></p>

[![Get it on Google Play](https://img.shields.io/badge/Get%20it%20on-Google%20Play-414141?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=com.tertiaryinfotech.tapcardapp)

**[Get it on Google Play →](https://play.google.com/store/apps/details?id=com.tertiaryinfotech.tapcardapp)**

[Website](https://tapcard.tertiaryinfotech.com) · [Report Bug](https://github.com/alfredang/lahlahcardapp_android/issues) · [Request Feature](https://github.com/alfredang/lahlahcardapp_android/issues)

</div>

## Screenshot

![Screenshot](screenshot.png)

<div align="center">

| Welcome | My card | Share by QR | Contacts | Designs |
|:---:|:---:|:---:|:---:|:---:|
| <img src="store/assets/screenshots/01-welcome.png" width="180"/> | <img src="store/assets/screenshots/02-my-card.png" width="180"/> | <img src="store/assets/screenshots/03-share-qr.png" width="180"/> | <img src="store/assets/screenshots/04-contacts.png" width="180"/> | <img src="store/assets/screenshots/05-designs.png" width="180"/> |

</div>

## About

**LahLah Card** turns the paper business cards piling up in your drawer into clean, shareable digital
cards — and lets you hand out your own with a single QR code. Point your camera at a card, LahLah Card
reads the details **on-device**, you confirm them, and you get a polished digital card you can share,
save, or beam straight into anyone's address book.

It's a native Android companion to the [LahLah Card](https://tapcard.tertiaryinfotech.com) digital
business-card platform, built with Jetpack Compose and Material 3.

### Key Features

- 📷 **On-device card scanning** — Google ML Kit text recognition, no network and no API keys
- 🧠 **Automatic field detection** — name, job title, company, phone, email, website, address
- ✏️ **Review & edit** — fix anything before you save; nothing is locked in
- 🔳 **Smart QR code** — switch between **WhatsApp** (scanning opens a chat with you, pre-filled with *"Hi Alfred, I have added your contact to my WhatsApp."* — or, with your own WhatsApp QR added in Settings, saves you as a WhatsApp contact), **LinkedIn**, your **card link**, or an offline **vCard**; pick the default in Settings
- 🪪 **Scan other people's cards into Contacts** — the camera button asks whose card it is; someone else's opens a pre-filled contact to check, correct and save, synced with the web CRM. Contacts has its own scan button, and saved contacts can be edited
- 🖼️ **Card photo on the contact** — the scanned card is stored with your LahLah Card account, so it shows on a new phone, on iOS and on the website
- 🏷️ **Categories** — Work, Personal, Business, Clients, Investors or your own; filter, rename and reorder them, synced with your account
- 🔁 **No duplicates** — scanning someone you already have updates that contact (or lead) and keeps the replaced details in its notes
- 🏢 **Company & Notes** — Company name, Office no. and Website, notes, and Call / WhatsApp / Email buttons; WhatsApp defaults to the mobile (never a landline)
- 📸 **Contacts from a signature or screenshot** — Contacts → the top bar's camera menu → **Photo of an email signature** (an email signature on a computer screen or paper), **Choose a screenshot** or **Paste a screenshot** (beside **Scan a business card**); the same two options sit in Cards' "Whose business card is this?" dialog, or share a screenshot of an email signature to LahLah Card: the signature is read on-device (the message around it is dropped), labelled numbers (Main, DID, M, HP, Fax) land in the right fields, and a business-card banner drawn from the details becomes the contact's card photo. Capture the email's header too and the sender's address ("from: Name <addr>") goes on the contact; your own To/Cc addresses are never used, and a contact already saved is updated, not duplicated
- 📇 **Saved to phone contacts** — everyone you save in LahLah Card (and every existing contact) is added to your phone's contacts, so WhatsApp and the Phone app show their names; tapping WhatsApp adds the person first, and someone already there only gets the missing details. Settings → Contacts turns it off or adds everyone again
- ✂️ **Crop before it's read** — after a camera shot (business card or email signature), drag the frame's corners to keep just the contact details, **Crop** to zoom in, **Rotate** a photo taken with the phone sideways, **Undo**, or **Retake**; **Use photo** applies the frame
- 🎙️ **Opportunities & appointments by voice** — the Planner's mic (or long-press the app icon → *Add opportunity* / *Set appointment*) opens a form already listening: say "Explore Copilot training with Natalie Oh by next Friday, high priority" or "Meet Natalie next Tuesday at 3pm for 45 minutes about Copilot training", and the contact, priority, tags, dates and duration are filled in. Opportunities have priorities, tags and a tag filter; both are linked to contacts and listed on each contact's form, synced with the web CRM. Swipe a row left to delete it; ✕ clears a wrong dictation so you can say it again
- 📊 **Analytics** — views, taps, leads and contacts, all time and the last 30 days, matching the website
- ℹ️ **About tab** — version, links and feedback sent by WhatsApp or email; Settings is the gear on every tab
- 💼 **Use my LinkedIn photo** — signs in to LinkedIn in a Custom Tab and returns to the app (`tapcard://linkedin`)
- 🌏 **Country code** — local numbers like `9698 3731` get your dialling code, so WhatsApp and calls connect instead of failing with "invalid number"
- 🎨 **20 card designs** — choose a style and colour scheme straight from Settings with a live preview; a picked colour also restyles the card's icons and Share button, "Auto" matches the design
- 👤 **One-tap contact export** — add the card straight to your address book as a vCard
- ⚡ **Quick actions** — call, WhatsApp, email, or open the website right from the card
- 🗂️ **My Cards** — every card you create, stored privately on your device
- ⌨️ **Add by hand** — no card? Type the details in and still get a QR
- 🌗 **Light, dark or system theme** — Settings → Appearance; follows the phone by default. The welcome and sign-in screens are light unless you pick Dark
- 🔐 **Biometric lock** — optionally unlock LahLah Card with your fingerprint or face
- 🔑 **Stay signed in** — every launch, 3, 7 (default) or 30 days; the session renews on open, and if it expires nothing you were saving is lost
- ☁️ **Synced with the web** — sign in and your cards, contacts and Settings (country code, default QR, design) stay in sync with [tapcard.tertiaryinfotech.com](https://tapcard.tertiaryinfotech.com)
- 🔒 **On-device scanning** — card photos are read on the phone; works offline without an account

## Tech Stack

| Category | Technology |
|----------|------------|
| **Language** | Kotlin 2.1 |
| **UI** | Jetpack Compose · Material 3 |
| **Architecture** | MVVM (`AndroidViewModel` + Compose state) |
| **OCR** | Google ML Kit Text Recognition (on-device) |
| **Camera** | CameraX (preview + still capture) |
| **QR codes** | ZXing core |
| **Persistence** | kotlinx.serialization → SharedPreferences |
| **Build** | Gradle 8.11 · AGP 8.10 · compileSdk 36 |

## Architecture

```
┌──────────────────────────────────────────────────────────┐
│                      MainActivity                          │
│                 (Compose + TapcardTheme)                   │
└───────────────────────────┬──────────────────────────────┘
                            │
                  ┌─────────▼─────────┐
                  │    RootScreen     │  Crossfade router
                  └─────────┬─────────┘
        ┌──────────┬────────┼─────────┬───────────┐
        ▼          ▼        ▼          ▼           ▼
     Home       Scan     Review    CardDetail   (alerts)
   (My Cards)  (CameraX)  (edit)   (QR + share)
        │          │        │          │
        └──────────┴────┬───┴──────────┘
                        ▼
              ┌───────────────────┐
              │   CardViewModel   │  single source of truth
              └─────────┬─────────┘
        ┌───────────────┼────────────────┐
        ▼               ▼                ▼
   CardScanner      CardParser        CardStore
  (ML Kit OCR)   (text → fields)   (local JSON)
                                        │
                                   VCard (vCard + QR + share)
```

## Project Structure

```
lahlahcardapp/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/tertiaryinfotech/tapcard/
│       │   ├── MainActivity.kt
│       │   ├── TapcardApplication.kt
│       │   ├── model/         # DigitalCard, Contact, Task (opportunities), Appointment, ContactMerge/Notes/Tags, SessionPolicy
│       │   ├── net/           # TapcardApi, AuthStore
│       │   ├── ocr/           # CardScanner (ML Kit)
│       │   ├── util/          # CardParser, CropMath, PhoneContacts, SignatureReader, ContactBanner, VoiceCommandParser, CardStore, CardImageStore, SettingsStore, VCard
│       │   ├── vm/            # CardViewModel
│       │   └── ui/            # Home, Contacts, Planner, Analytics, About, Settings (gear), Review, PhotoCrop, theme
│       └── res/               # icons, themes, strings
├── scripts/
│   ├── make_keystore.sh       # release signing helper
│   └── play_release.py        # Google Play release (Publisher API, notes from CHANGELOG)
├── store/                     # Play Store listing, privacy policy, assets
├── PLAY_STORE_SETUP.md
└── README.md
```

## Getting Started

### Prerequisites

- Android Studio (Ladybug or newer) with Android SDK 36
- JDK 17 (Android Studio's bundled JBR works)
- An Android device or emulator running Android 8.0 (API 26)+

### Build & Run

```bash
git clone https://github.com/alfredang/lahlahcardapp_android.git
cd lahlahcardapp_android

# Debug build + install on a connected device
./gradlew :app:installDebug
```

Or open the project in Android Studio and press **Run**.

### Release build

```bash
# 1. Create your upload keystore (once)
./scripts/make_keystore.sh

# 2. Build the signed App Bundle for Play
./gradlew :app:bundleRelease
# → app/build/outputs/bundle/release/app-release.aab

# 3. Release to Google Play production (shared service account; notes from the
#    top CHANGELOG entry's "What's new")
python3 scripts/play_release.py --track production --skip-listing --dry-run
python3 scripts/play_release.py --track production --skip-listing
```

See [PLAY_STORE_SETUP.md](PLAY_STORE_SETUP.md) for the full Play Store submission guide.

## Privacy

The camera is used only to photograph a business card, and the text is read entirely
on-device by ML Kit. Signing in (email/password, email OTP or Google) links the app to your
LahLah Card account at [tapcard.tertiaryinfotech.com](https://tapcard.tertiaryinfotech.com), which
hosts your public card page and syncs your cards, contacts (with their scanned card photos),
categories and settings with the web app.
See [store/privacy-policy.md](store/privacy-policy.md).

## Contributing

Contributions are welcome! Fork the repo, create a feature branch, and open a pull request.

1. Fork the project
2. Create your branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

## Developed By

**Tertiary Infotech Academy Pte. Ltd.**
Singapore · [tertiaryinfotech.com](https://www.tertiaryinfotech.com)

## Acknowledgements

- [Jetpack Compose](https://developer.android.com/jetpack/compose) & [Material 3](https://m3.material.io/)
- [Google ML Kit](https://developers.google.com/ml-kit) — on-device text recognition
- [CameraX](https://developer.android.com/training/camerax)
- [ZXing](https://github.com/zxing/zxing) — QR generation
- Inspired by the [LahLah Card](https://tapcard.tertiaryinfotech.com) platform

---

<div align="center">

⭐ If you find this project useful, please consider giving it a star!

</div>
