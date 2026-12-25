# Changelog

All notable changes to LahLah Card (Android, called Tapcard before 1.9.0) are documented here.
Format: [Keep a Changelog](https://keepachangelog.com).

## [1.9.1] — 2026-12-26 · versionCode 13

### What's new
- A new welcome screen: a banner that shows a personal business card and what the app does.
- The welcome and sign-in screens are now light by default. Choose Dark in Settings > Appearance to keep them dark.
- About now links to the Terms of Service.

### Changed
- `HeroBanner` (twin of iOS) replaces the headline and card fan on `WelcomeScreen`, with the feature rows from iOS; scrolls on small phones, 680 dp column on tablets.
- `Appearance.shown(signedOut)`: System shows light while signed out and follows the phone once signed in.

## [1.9.0] — 2026-12-24 · versionCode 12

### What's new
- Tapcard is now LahLah Card, with a new name and a new icon.
- Your cards, contacts, links and sign-in stay the same. QR codes you have already shared or printed keep working.

### Changed
- App name, icon and all in-app text. Package name, domain, URL scheme and storage names are unchanged.
- Icon PNGs come from the iOS repo's `scripts/icon/make_icon.swift`; themed (monochrome) icon added.
- Play listing text is now `store/listing.json`; it no longer says the app has no account or cloud storage.

## [1.8.3] — 2026-12-23 · versionCode 11

### What's new
- People you save in Tapcard are added to your phone's contacts, so WhatsApp and the Phone app show their names.
- Tapping WhatsApp on a contact adds them first. Your existing Tapcard contacts are added too; anyone already there only gets the missing details.
- Turn it off, or add everyone again, in Settings > Contacts.

### Added
- `util/PhoneContacts` (ContactsContract, READ/WRITE_CONTACTS): on save (`upsertContact`), on WhatsApp taps (`rememberWhatsAppOpener`), at sign-in (`PhoneContactsLaunchSync`) and after the contacts list loads. Matches by the stored Tapcard id → raw contact, then PhoneLookup, then email.

## [1.8.2] — 2026-12-23 · versionCode 10

### What's new
- Crop a photo before it's read: drag the frame's corners to keep just the contact details, then Crop to zoom in or Use photo.
- Rotate a photo taken with the phone sideways, Undo to go back, or Retake.
- Works when scanning a business card and when photographing an email signature.

Brings the Android app level with iOS 1.8.2.

### Added
- **Crop and rotate after the shot** (`PhotoCropDialog`): the live card
  scanner's shutter and the signature camera (new contact, and "Update from a
  photo or screenshot") now show the photo with a crop frame before it is read.
  Drag a corner or edge to frame the contact details, drag inside to move the
  frame; **Crop** zooms in, **Rotate** turns a quarter turn left, **Undo**
  goes back to the photo as taken, **Retake** returns to the camera. **Use
  photo** applies any pending frame. The photo is loaded upright (EXIF), at
  most 4000 px. The side handles are excluded from the system Back gesture.

## [1.8.1] — 2026-12-08 · versionCode 9

### What's new
- Update a contact from a photo or screenshot: a new email, phone or other details fill the open form.
- A misread number no longer replaces a contact's phone.
- Signature, screenshot and card capture are in the camera menu at the top of Contacts.

### Added
- **Update from a photo or screenshot** on the contact form (new and saved
  contacts), under the title: **Take a photo** (full frame, as for a signature
  photo), **Choose a screenshot**, or **Paste** when the clipboard holds an
  image. The picture is read by the signature reader (your own emails left
  out) and merged into the open form: new values win, replaced ones go to the
  notes' history, the contact keeps its name and card photo, and nothing is
  saved until **Save**. A line says what changed ("Updated Email, Mobile from
  the photo — check and Save.") or "Nothing new found in the picture."

### Changed
- Contacts' ways to capture someone moved into the top bar's camera menu
  ("Capture a contact"): **Scan a business card**, **Photo of an email
  signature**, **Choose a screenshot** and **Paste a screenshot** (when the
  clipboard holds an image). The "Scan a card" button and the "Add from a
  signature or screenshot" row are gone from the list.

### Fixed
- A fragment of a number ("21300") replaced a contact's phone ("6422 1300").
  The signature reader now drops a mobile, office or WhatsApp number with
  fewer than 7 digits or whose digits aren't in the picture's text, and a
  merge never replaces a number with one under 7 digits or with just the end
  of the old one.

## [1.8.0] — 2026-12-08 · versionCode 8

### What's new
- Add a contact from a photo of an email signature, or from a screenshot. It is read on your phone and saved with a business card drawn from the details.
- Opportunities replace Tasks in the Planner: contact, priority, tags and due date.
- Appointments are linked to your contacts.
- Voice: say an opportunity or an appointment and the form fills itself in.
- The sender's email is read from an email header.
- Swipe left to delete an opportunity or appointment; tap X to redo a wrong dictation.

Brings the Android app level with the iOS screenshot and voice features.

### Added
- **Contacts from a screenshot.** Contacts has **Scan a card** and **Add from a
  signature or screenshot** (Photograph an email signature, or pick a
  screenshot), and Tapcard accepts images shared from other apps. Cards' "Whose
  business card is this?" also offers **Someone else's — photo of an email
  signature** and **Someone else's — from a screenshot**.
- **Photograph an email signature.** **Take a photo of a signature** (first in
  the menu) opens the camera: photograph a signature shown on a computer screen
  or on paper and it is read exactly like a screenshot (signature reader, drawn
  card banner as the card photo), full frame, with no business-card crop. Asks
  for camera access the first time.
  The screenshot or photo is read on-device (ML Kit) in signature mode: the message
  around the signature (greetings, sentences, sign-offs, To/Cc lines,
  disclaimers, "Facebook | Instagram") and slogans are dropped, and repeats in a
  line are removed. Labelled numbers go where they belong (Main, DID, Tel, M,
  HP, Fax; an unlabelled Singapore 8/9 number is a mobile, 6 a landline): the
  direct line is the phone and the main line the Office no.
- **The sender's email address from the email header.** When the From/To/Cc
  header is in the screenshot or photo ("from: Natalie Oh
  <Natalie_Oh@kwsh.org.sg>", Gmail's details, Outlook's "From:", or a "from:"
  label with the address on a later line), the sender's address becomes the
  contact's email (lower-cased), and their name when no signature shows. Your
  own addresses (the signed-in account and your cards) and the To/Cc lines
  never count. The header lines, "to me, …" and the sent time are kept out of
  the signature, and a line said twice (the name in the header and in the
  signature) is read once, where it last appears. The capture merges into the
  saved contact (email > phone > full name), filling in the email: no duplicate.
- **A business-card banner** for a screenshot contact: a coloured band with the
  company's initials and name, the person's details beside it (same design as
  iOS). It updates as you edit the form and is saved as the contact's card
  photo; a matched contact's existing card photo is never replaced.
- **Opportunities** in the Planner (Tasks renamed): a title, a contact, a
  priority (High / Medium / Low), tags and a due date; a tag filter; open ones
  first, then by priority and due date.
- **Appointments linked to contacts**, with one-tap durations (30 min – 2 h) and
  a status.
- **Voice first.** The Planner's mic, and the new **Say an opportunity** /
  **Set an appointment** buttons on a contact's form, open the form already
  listening (Android speech recognition, partial results, stops when you stop
  talking). What's said fills the contact, priority, tags, due date or start
  time, duration and topic ("next Tuesday at 3pm", "20 December", "in 3 days",
  "noon"...). Long-press the app icon for **Add opportunity** and **Set
  appointment**.
- **Each contact's form lists its opportunities and appointments.** The old
  free-text "Opportunities" field is now **Notes**.
- **Swipe left to delete** an opportunity or appointment, on a contact's form and in
  the Planner (a refused delete puts the row back and says why); a **✕** clears the
  opportunity title or appointment topic, and the transcript, to dictate it again.

### Changed
- WhatsApp is never filled from a landline (Singapore 6xxx, Malaysian
  non-01 numbers).
- Needs the microphone permission (asked the first time you speak).

## [1.7.0] — 2026-12-04 · versionCode 7

Brings the Android app level with iOS 1.7.0 (and the 1.6.9 fix).

### Added
- **About tab** in place of the Settings tab: the app icon, name, version, what
  Tapcard does, the developer (Tertiary Infotech Academy Pte Ltd), the website and
  the privacy policy. Its **Feedback** form takes a Title ("A short subject") and a
  Message, then **Send via WhatsApp** (+65 8866 6375) or **Send via Email**
  (enquiry@tertiaryinfotech.com, subject "Tapcard feedback: <title>"); the app
  version is added to the note. About and Feedback are no longer in Settings.
- **Settings gear on every tab** (Cards, Contacts, Planner, Analytics, About).
  Tabs are now Cards, Contacts, Planner, Analytics and About, as on iOS; scanning
  opens from the camera buttons on Cards and Contacts.
- **The scanned business card is shown on the contact**: at the top of the
  contact's form (tap for full screen, pinch to zoom) and as a thumbnail in the
  Contacts list. It is stored with your Tapcard account
  (`/api/mobile/contacts/{id}/card-image`), so it is there on a new phone, on iOS
  and on the website; this phone keeps a copy. A failed upload is retried on the
  next Contacts refresh.
- **Stay signed in** (Settings → Security): every time you open the app, or 3,
  7 (default) or 30 days. When it runs out you unlock with your fingerprint or
  face, or sign in again. With biometric unlock on, the app now asks only when the
  time is up; people who already used it start on "Every time" until they choose.
- **Categories for contacts**: Work, Personal, Business, Clients and Investors, or
  your own. Tap categories on a contact's form ("New" adds one), filter Contacts
  with the category bar, and add, rename, reorder or delete them (the slider
  button). Renaming or deleting updates every contact in it. The list syncs with
  your account (`contactTags`), so the web and iOS show the same.
- **The contact form** has Person (Name, Position), Company (Company name, Office
  no., Website with an open button), Reach them (Email, Mobile, WhatsApp with "Same
  as mobile", LinkedIn, Address), Categories and **Opportunities** (the notes;
  details a re-scan replaced are listed under it). It replaces the old add/edit
  dialogs.
- **Call, WhatsApp and Email buttons** at the top of a contact; long-press a
  contact in the list for the same. Call asks mobile or office when both are set;
  WhatsApp opens a chat with the WhatsApp number, or the mobile.
- **WhatsApp fills itself in from the mobile** (never the office line): on scanned
  cards, new and edited contacts, and once on your own card (clearing it afterwards
  is respected).
- **Profile photo button on your card** (Cards tab): Use my LinkedIn photo, Choose
  photo, Paste image URL or Remove, saved straight to the card. "Use my LinkedIn
  photo" signs in to LinkedIn inside the app (a Custom Tab) the first time and
  comes straight back (`tapcard://linkedin`); after that it works in one tap. If
  LinkedIn isn't switched on yet, the app says so and offers Choose photo. A card
  with no photo tries the LinkedIn photo quietly, at most once a day.
- **Custom designs are shown as Custom**: a card with its own banner reads
  "Custom" (with a thumbnail) in Settings → Card design, and the design grid leads
  with a selected "Custom" tile. Picking a template switches back to its artwork in
  one save.

### Changed
- **Scanning someone you already have updates them instead of adding a
  duplicate.** A capture is matched against your contacts and leads by email, then
  phone, then full name (a saved contact beats a lead). The match opens with the
  new details filled in and the replaced values kept under Opportunities; "Save as
  a new contact instead" is there when the match is wrong. A matched lead moves into
  Contacts. QR scans and "Save" on a lead check for duplicates too.
- **Analytics is a tab**: Views, Taps, Leads and Contacts tiles, a "Last 30 days"
  row with the same four, views/taps/leads per card, and events by the server's
  names.

### Fixed
- **A card save no longer blanks fields it did not touch** (iOS 1.6.9). Saves sent
  the whole card, so a copy missing the photo or LinkedIn link erased them on the
  server. A save now sends only the fields that changed, and two saves in a row keep
  each other's result.
- A degree or abbreviation on a card ("Grad.Dip", "B.Sc", "Pte.Ltd") is no longer
  read as the website; a website needs http, www. or a real domain ending. Websites
  such as abc.com.sg are read whole.
- Removing a contact's last category now clears it on the server.

## [1.6.8] — 2026-11-19 · versionCode 6

Brings the Android app level with iOS 1.6.8. The version number jumps from 1.4
so both apps share one.

### Fixed
- **Saving a contact no longer fails with "Unauthorized".** Sign-in tokens last
  30 days and the app never noticed when one ran out, so every save was refused.
  The app now renews the session each time it opens (`POST /api/mobile/token/refresh`)
  and, if the session has ended anyway, returns to sign-in with "Your session has
  expired. Please sign in again." A contact being saved at that moment — scanned or
  typed — is kept and its form reopens after you sign in.
- **WhatsApp QR now scans.** It encodes `wa.me/<number>` with a short intro
  ("Hi Alfred, I have added your contact to my WhatsApp.") instead of the card page
  with `?wa=1`, which WhatsApp's own scanner rejected.

### Added
- **Appearance**: Settings → Appearance → System / Light / Dark. System is the
  default; the dark palette matches the web's.
- **Editable scanned contacts**: a scanned business card opens a pre-filled contact
  form to check and correct before saving, instead of a read-only summary. Office
  line, website and socials go into the notes.
- Scan buttons where iOS has them: the camera button on My Card asks whose card it
  is (someone else's → Contacts, yours → a digital card), and Contacts has its own
  **Scan a business card** button.
- **Edit a saved contact** (name, position, company, email, phone, WhatsApp, address,
  notes, tags), synced with the web CRM.
- **Your own WhatsApp QR**: Settings → WhatsApp QR reads your WhatsApp contact code
  from a screenshot or a pasted `wa.me/qr/…` link. The WhatsApp QR on your card is
  then the same code WhatsApp shows, so scanning adds you as a contact. Synced with
  the account, the web and iOS.
- The WhatsApp QR carries WhatsApp's mark, and WhatsApp / LinkedIn are always
  offered: if the card has no number or profile yet, the panel asks for it inline.
- **Biometric lock**: Settings → Security → unlock with fingerprint or face. Tapcard
  locks after a minute away and on every fresh start.
- Settings → **Send feedback** (WhatsApp support line), the developer link, and the
  build number beside the version.
- Card design: **Use the design's banner instead** removes a custom banner.

### Changed
- A colour scheme picked for a card also colours the contact icons and the
  **Share card** button on the card screen. "Match design" keeps them neutral.
- Deleting a published card warns that its public link stops working.

### Not on Android
- Sign in with Apple, and the Apple Intelligence features (Image Playground banner /
  photo, on-device model parsing of scanned cards) are Apple-only. Android reads
  cards with on-device ML Kit and a rule-based parser.

## [1.4] — 2026-10-15 · versionCode 5

### Added
- QR switcher on the card and share sheet: **WhatsApp** (opens a chat with you,
  routed through your card page), **LinkedIn**, **Card** link or offline **Contact**.
- Settings → **Your card**: card design picker (all 20 designs in a grid with a live
  preview), default QR code, and default country code — all synced with the web's
  /settings via `/api/mobile/settings`.
- Accent colour "Auto" swatch — follows the card design (sent to the web as "").
- Unit tests for phone-number internationalisation.

### Fixed
- WhatsApp QR / button no longer fails with "phone number shared via url is
  invalid": local numbers now get the account's country code (`96983731` →
  `6596983731`), mirroring the web's `internationalDigits`.
- vCards carry international numbers (`+65…`) so contacts saved abroad still dial.
- Saving a card no longer overrides the web design's accent with a default blue.

## [1.3] — 2026-07-28 · versionCode 4

### Added
- 20 card themes matching the web and iOS designs, including a new light "Modern"
  theme in the violet→coral brand look.
- Google sign-in, alongside email password and passwordless OTP.

### Changed
- Refreshed brand palette (vivid violet, coral and teal) across the whole app,
  matching the web redesign.
- New launcher icon and Play listing artwork on the violet→coral brand gradient.

### Fixed
- Card parsing now detects honorific-first person names, so titles like
  "Dr. Alfred Ang" are no longer mistaken for the company name.

### Play submission
- 2026-08-05: submitted 1.3 (4) to **Production**.

## [1.2] — 2026-07-28 · versionCode 3

### Changed
- Version bump for Play submission.

## [1.1] — 2026-07-21 · versionCode 2

### Added
- Sign in / sign up with email (passwordless OTP or password) to sync your cards across devices.
- Contacts hub: save scanned business cards as leads and contacts, with review/edit before saving.
- Planner: tasks and appointments to follow up with the people you meet.
- Analytics: card views, taps and lead counts for your digital card.
- NFC tap-to-share: share your card by tapping phones (host card emulation).
- QR scanning of vCard/MECARD/URL codes, in addition to OCR card capture.
- Home-screen widget showing your card's QR code.
- Email signature and virtual meeting background generators from your card.
- Settings screen with account management and app info.

### Changed
- Refreshed visual theme with new fonts (Plus Jakarta Sans, Space Grotesk) and card themes.
- Redesigned home, card detail, review and scan screens.

### Play submission
- 2026-07-21: uploaded 1.1 (2) to the existing Closed testing track (All Testers list,
  countries unchanged) and submitted for review. App access declaration updated with
  reviewer demo credentials (login now available in-app).

## [1.0] — 2026-06 · versionCode 1

### Added
- Initial release: scan a paper business card with on-device OCR, build your digital
  business card, and share it as a QR vCard.

### Play submission
- Initial closed-testing submission (All Testers, Singapore).
