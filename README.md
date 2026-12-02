# Discuss

See [CHANGELOG.md](CHANGELOG.md) for features, fixes, and verification status.

Discuss uses Firebase Authentication for sign-in and NewsAPI for article browsing. The original contacts, ratings, saved articles, groups, messages and blocks are stored in SQLite on the current installation. An account becomes discoverable in local Contacts after it opens the app on that installation.

## Scanning and synced groups

The app uses the bundled Latin-script ML Kit model to extract text from a camera photo or an imported image. In **News → Scan article**, review the editable title and text, add more pages if needed, then share the scan to a synced group. The device retains a draft. Only the reviewed text and title are shared.

**Groups → Synced groups** uses Firebase Realtime Database. These groups have their own member directory and chat history. The Firebase project configured for the app must have Realtime Database enabled, and the rules in [database.rules.json](database.rules.json) must be published to that database. If the project has existing database rules, merge the two feature paths into them and verify that broader ancestor rules do not grant access to those paths.

1. Sign in on two devices. On device B, open **Synced groups → Copy my user ID**. On device A, create a synced group and paste B's ID into **Invite member**. The group should appear on B.
2. Share a printed article scan from A. On B, open **Scanned articles**, press and hold the article text, select a passage, then choose **Annotate**. On A, check that the highlighted passage and note appear. Open **Passage discussion** and reply.
3. Open the synced group and the passage discussion on A while online to cache them. Disconnect A, send a group message and a passage reply, then edit one of A's annotations. Hold one of A's messages to edit it. Close and reopen A before reconnecting. Confirm B receives the new messages and edits when A reconnects. Separate posts keep separate IDs. If two devices edit the same text, the last accepted write wins.
4. Sign in with an account that has not been invited and confirm that the group does not appear. Members can edit their own posts and notes.

## Recommendations

Open **News → Interests** to select topics. Opening articles contributes recent reading signals. In an article, **Recommendation feedback** lets you request more or less similar news, or clear that article's feedback. Return to News to see its current results re-ranked. Interests and history are kept on-device per account.

Live news requires a NewsAPI key at build time. Set `DISCUSS_NEWS_API_KEY` as an environment or Gradle property, or add `DISCUSS_NEWS_API_KEY=your_key_here` to the untracked `local.properties` file beside `settings.gradle.kts`. Keep the key out of Git.

## Local verification

With the Android SDK configured, run the following commands from the project directory:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug
```

On macOS or Linux, use `./gradlew` in place of `.\gradlew.bat`. With one emulator or device connected and `adb` on your path, install the APKs in place and run the tests. This preserves the installed app's data and sign-in session.

```text
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner
```

1. On **Sign Up**, try a password that misses one of the listed requirements and confirm that the form identifies it. Sign in with two Firebase test accounts on the same installation, signing out between accounts via **Profile → Sign out**.
2. As the first account, open **Contacts**, add the second account by username, and tap its row to submit a rating. Change your rating and verify that the average updates.
3. Open an article from **News** and tap **Save to library**. Confirm it appears in **Profile → Saved articles**.
4. Open **Groups → New local group**, enter a name, select the contact and an optional saved article, and create the group. Send a message, reopen the group, and confirm that the history persists.
5. Open a news article and tap **Share to group**. Pick the group, open the shared article from its card, and use Back to return to the group. Tap **Discuss article**, send a reply, then reopen the discussion and confirm that the reply is still there.
6. Sign in as the second account on that installation. Open the group and reply in the same discussion. From the first account, block the second account from its profile and check that its messages are hidden. Open **Contacts → Blocked users** to unblock it.
7. Remove the second account from **Contacts** and confirm the row disappears.
