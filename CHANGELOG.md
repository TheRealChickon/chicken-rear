# Changelog

Versions are the upstream release this fork is based on plus the fork's own count.

## Unreleased

### Fixed

- Removed the waiting message from the foreground service. Empty polls no longer repost
  the notification, and polling respects dismissal until the service starts again.

## 1.2.1-cr4

### Added

- In-app updates from public GitHub releases. Chicken Rear verifies the download’s SHA-256 and
  signing certificate, then opens Android’s installer for confirmation.
- The README includes a rear-display demo with music that follows the beat.

### Changed

- The setup guide recommends the thedjchi Shizuku fork, which can start after boot when Wi-Fi connects.
- Circle to Search uses on-device PaddleOCR with downloadable script packs. Choose **Only my languages**
  or **Everything**, or download the larger **Accurate** OCR models separately.
- In-place translation follows scrolling text and preserves paragraph layout and styling.
- Face-down mode waits for the phone to rest and ends when the phone is lifted.
- Android version code is now 4.

### Fixed

- The charging page reads the current battery level each time it is shown and slides right on dismissal.

## 1.2.1-cr3

### Added

- Optional Circle to Search under Idle, with text selection, Google and Lens search, and on-device
  translation. Text recognition models are bundled. The Shizuku trigger and shared accessibility
  service stay inactive for this feature while the standalone Circle Search app is installed.
- A four-step setup guide for Shizuku, notifications, optional permissions and battery settings.
  Open it again from Advanced.

### Changed

- Fresh installs start with Dust in Light, with updated defaults for rear power, weather and music.
  Existing saved configurations carry over.
- The in-app privacy notice explains Circle to Search, Google search and the on-device ML Kit features.
- Android version code is now 3.

### Fixed

- Place notes leave the rear display when you leave the place or a visit can no longer be confirmed.
  The saved note remains available for the next visit.

## 1.2.1-cr2

### Added

- Rear face picker for installed Xiaomi themes, local clips and the built-in Dust in Light
  face, with an optional motion response.
- Rear navigation from ongoing navigation notifications, plus an optional rear camera for
  photo, video and Portrait where supported.
- Two message-island styles, swipe-to-snooze, and actions from rear notifications.
- Image pins, note reordering, place search with a map, and notes that appear on arrival.
- Earbud connection effects and configurable three-finger actions for rear capture or sleep.
- The installed ChatGPT app icon on the usage page. The optional Dots animation uses artwork
  from the installed app when available.

### Changed

- Weekly usage bars are shown by default. The five-hour bars can be enabled separately.
- Music can respond to audio with fluid peaks and an adjustable minimum fluid size.
- Rear layers use hardware composition where available. Frame pacing and resource use were
  improved during idle and screen transitions.
- Improved recovery after a restart, notification and camera transitions, and browser sign-in.
- Added the Shizuku setup guide and updated the install steps.

## 1.2.1-cr1

The first release of Chicken Rear, a fork of Magic Rear 1.2.1 for the Xiaomi 17 Pro Max.

### Changed from Magic Rear 1.2.1

- Runs alongside Xiaomi's rear screen and covers it ("companion mode"). The mode that replaced
  Xiaomi's rear app, and the old tabbed settings, are removed. A stored "replace" setting is read
  as companion mode.
- Application id `dev.chicken.rear` (debug builds: `dev.chicken.rear.dev`), label "Chicken Rear".
- Rear layout designed around the 17 Pro Max’s 976×596 display.

### Added

- The face: one video clip looping over the whole rear panel, drawn in one OpenGL pass, with an
  optional clock, a glitch effect and lightning when the weather storms.
- A cover over Xiaomi's rear launcher whenever a page of the app is wanted, kept by two shell
  processes so it survives one of them dying.
- Full-screen pages in the style of Xiaomi's rear pages: music (with a wide layout for video),
  calls, timers, charging (leaves at full after a short moment), and a pop-up for a new message.
- Notifications pulled down from the top edge as a pile of pages, dismissed by a sideways throw.
- Pinned notes: "Pin to back" from text selection and share, a notes page, notes tied to a place,
  and a pin animation that is either Xiaomi's own or the app's.
- The Claude usage page: limits as filling vessels with reset times and an animated mascot, for up
  to two accounts; ChatGPT's Codex limits as an optional account.
- One navigation model for every page of the back, with pages that follow the finger, slide in and
  out, and take the display's rounded corners while they move.
- Always-on rules: lit in use and face down, off in a pocket, on its back and after a double tap
  and hold; a night rule that lets the phone sleep; optional home detection by Wi-Fi.
- Brightness that follows the rear light sensor, a double tap to dim, and a dimmed front screen
  while the phone lies face down.
- A new settings page with a live preview of the back and settings filtered by the selected page.
- Release builds keep the guard service's classes, and can be signed from a `keystore.properties`.
- The APK carries its licence notices in `assets/licenses/`: `LICENSE`, `THIRD_PARTY_NOTICES.md`
  and the SIL Open Font License texts of Departure Mono and Outfit.
- The first-run privacy note and the texts shown before each permission describe what this fork
  does (the Claude token exchange, the ChatGPT sign-in, the weather position, notes tied to a
  place, the message text on the back, the sound level, the pin's one screenshot), and the note is
  shown again after the update.

### Removed

- Upstream's demo video, its Chinese README, and artwork that the fork does not draw.
- The photograph of a record and the ACRNM mark that upstream's dashboard drew: neither came with
  a licence to pass it on. The dashboard's record is a plain disc, and its corner mark shows only
  an image of your own.
- The project's Gradle name is `chicken-rear` (it was upstream's `claude-status`).

### Not included

- No video clip for the face, and nothing from Xiaomi's apps: see the README.
