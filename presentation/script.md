# Discuss — Presentation Script (two presenters)

Presenter **A** = [name A], presenter **B** = [name B]. Total about 9.5 minutes plus questions. Lines marked **DEMO** are live actions on the emulator.

## Slide 1 — Discuss (0:30)

**A:** Hi everyone, I'm [name A].

**B:** And I'm [name B]. Today we're showing Discuss, an Android app for reading the news and talking about it with friends.

**A:** In about ten minutes we'll walk through it the way a real user would: find a story, scan a printed page, share it to a group, and discuss it.

## Slide 2 — News is a solitary habit (0:45)

**A:** Most of us read the news alone. A story shows up in a feed, we read it, and that's the end of it.

**B:** When we do want to talk about it, the conversation moves to a chat app, far away from the article. And if the article is on paper, there's nothing to share at all.

**A:** Discuss puts reading and talking in one place.

## Slide 3 — Discuss at a glance (0:45)

**B:** Here is the app at a glance. There are four tabs: News, Groups, Contacts and Profile.

**B:** News is the front page. Groups holds your conversations. Contacts holds the friends you can invite.

**A:** Every screenshot in this deck comes from a real run of the app on the emulator, so what you see is what the app does today.

## Slide 4 — A feed that never runs dry (1:00)

**A:** Starting with News. The feed pulls headlines from news services, and free plans have daily limits. So we connected six: NewsAPI, GNews, The Guardian, NewsData, Currents and TheNewsAPI.

**B:** In Auto mode, if one service fails or runs out of quota, the app quietly moves on to the next one. You can also pin a single service with the Source button.

**B:** This screenshot was taken with only one key configured, so only NewsAPI is listed.

## Slide 5 — Read it, then teach the feed (0:50)

**B:** Tap a story and it opens inside the app. Under the headline you can say Interested or Not interested, and at the top of the feed you can pick topic chips like Technology or Health.

**A:** Those choices shape how the feed is ranked, so it fits you a little better every time you refresh.

## Slide 6 — From printed page to text (1:15)

> **DEMO:** Tap Scan article, then Import image, pick the printed page, wait for the text, then fix the title.

**A:** Now the feature we're most proud of: scanning. Say you're holding a printed article, like this page.

**B:** You take a photo, or import an image. The app reads the text on the phone itself, using Google ML Kit. There is no server involved. Then it shows you the text to review.

**A:** You can fix the title and the text before you share anything. [DEMO: Scan article, Import image, choose the page, edit the title.]

## Slide 7 — Share to a group in two taps (1:00)

> **DEMO:** Tap Share to group, pick the group called share, and show the new card in the chat.

**B:** When you're happy with it, tap Share to group. The list shows your existing groups. Local groups are marked, and synced groups appear below them.

**A:** Pick one, and the article lands in the group chat as a card: who shared it, the title, a short preview, and a prompt to read and annotate. [DEMO: Share to group, pick "share", show the card.]

## Slide 8 — Read together, passage by passage (1:00)

**A:** Tap the card and everyone sees the same full text.

**A:** Press and hold to select a passage, tap Annotate, and write your note.

**B:** Each annotation opens its own discussion thread, so the conversation stays attached to the exact sentence instead of getting lost in a long chat.

## Slide 9 — Groups built from your friends (0:50)

**B:** Groups are built from your friends. When you create a synced group, you tick friends from your contact list and they are invited straight away. Invite member adds more people later.

**A:** Your older local groups still work. When you share a scan to one of them, the app mirrors it to a synced group with the same people.

## Slide 10 — Under the hood (0:45)

**A:** Under the hood: Java on Android. Firebase for sign-in and the synced groups. SQLite for local accounts, contacts and groups. ML Kit for text recognition. And six news APIs behind one switchable hub.

**B:** What's next: we have built an AI digest that summarizes the day's headlines. The code is written, but it isn't connected to the app yet.

## Slide 11 — Read. Scan. Share. Discuss. (0:30)

**B:** To recap: read the news, scan what's on paper, share it with a group, and discuss it passage by passage.

**A:** Thank you for listening. We're happy to take questions, and we can run any part of the demo again.

