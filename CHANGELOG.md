# Changelog

## 2026-12-01

### New features

- Added on-device text recognition for printed articles. Users can take a photo or import an image, review and edit the extracted text, append more pages, and reopen their draft.
- Added synced groups with user ID invitations, editable messages, shared article scans, and passage discussions. Readers can highlight a passage, annotate it, and reply in a dedicated thread.
- Added persistent offline writes for synced groups. The app queues supported changes while disconnected and sends them when it reconnects.
- Added personalized news ranking based on selected interests, recent reading history, and article feedback.
- Added a **Shared Articles** page to local groups. Each shared article has a separate discussion and a reply count that respects block settings.

### Improvements

- Added bottom navigation for News, Groups, Contacts, and Profile, plus accessible Back actions on secondary screens.
- Updated the light and dark themes, article cards, group controls, and empty states. The scanner keeps the share action visible while users review long text.
- Added signup password requirements and validation feedback.
- Improved news loading, refresh recovery, and duplicate filtering. Article pages offer a browser fallback when the publisher page fails to load in the app.
- Moved the NewsAPI key from source code to local build configuration.
- Preserved existing local group data while adding article discussion storage. Adjusted the Android Gradle Plugin to 9.3.0 for the installed Android Studio version.

### Verification

- Built and installed the debug APK on a Pixel 8 emulator. One JVM test and ten device tests passed.
- Verified Firebase signup, live news loading, article feedback, saving articles, OCR from an imported image, draft persistence, and launching and cancelling the camera.
- Confirmed that the app connected to Firebase Realtime Database. Synced group creation, cross-device annotations, and offline delivery still need end-to-end verification against a database with the project rules deployed.
