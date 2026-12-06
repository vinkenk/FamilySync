# FamilySync

An Android app that keeps a family organised in one place, and is fun enough that kids want to use it:
bright colours, a rounded friendly font, animal avatars, emoji everywhere, confetti and stars.

- **Stars & rewards** ⭐: tick off a job and earn stars (with confetti!). A star chart shows who's on top 👑,
  and parents add rewards (🍦 ice cream, 🎮 game time…) that kids swap their stars for.

- **Today dashboard**: a greeting, family avatars, the next 7 days of events, to-dos assigned to you
  (tick them off right there), progress bars for every list, and the latest messages.
- **Shared calendar**: a month view. Swipe it to change month, and each event shows the colour and avatar of
  whoever added it. Add all-day or timed events, and tap **Today** to jump back.
- **Shopping & to-do lists**: shared lists with live progress bars. Swipe an item right to tick it off or
  left to remove it (with **Undo**). Assign an item to a family member, filter to "Assigned to me", and add
  several items at once ("milk, eggs, bread").
- **Family chat**: double-tap a message to ❤️ it, long-press for more emoji reactions (or to delete your own),
  with sender avatars.
- **Notifications**: event reminders (10 min to 1 day before), a morning summary of your day, and
  family alerts for new messages, events, list items and to-dos assigned to you. Each person chooses
  which they get (Family tab → Notifications) and can hide details on the lock screen.
- **Say it!** 🎤: tap the mic and talk. "I have a math test on March 11, log it", "Dentist next Tuesday at 3pm",
  "US trip December 25 to January 2, tell our friends we're away" or "We need milk and eggs". The app fills in the
  event (or shopping items) for you to check, then saves it. Uses the phone's own speech recognition: free, no
  extra account. Understands English sentences.
- **Talk back** 🔊: after hearing you, the app says what it understood ("Okay! Math test, on Thursday, March 11")
  and "Okay, I'm logging it!" when saved. Uses the phone's own text-to-speech; turn it off under Family.
- **My theme** 🎨: everyone picks their own look: 🌈 Rainbow, 🦄 Unicorn, 🦖 Dino, 🐠 Ocean, 🚀 Space, ⚽ Sports or
  🍭 Candy. Each changes the colours, banners, floating pictures and the cheers ("Roar-some!", "Blast off!").
  Your theme follows you to other phones.
- **Friend families** 🤝: parents link with other families using a friend code. For each event you choose
  🔒 *Just us*, 👀 *Friends see "Away"* (dates only, e.g. "Garcias are away 25 Dec – 2 Jan") or
  🤝 *Friends see everything*. Events can last several days, which is handy for trips.
- **Face & fingerprint unlock** 🙂👆: sign in once with email and password, then open the app with your face
  or fingerprint (the phone's PIN works as a backup). Turn it on or off under Family. The app locks again after
  a minute in the background.
- **Member profiles**: names, roles (parent / child / other), coloured avatars and an invite code for adding people.

Built with Kotlin, Jetpack Compose (Material 3) and Firebase (Authentication + Cloud Firestore), so every
family member sees the same data on their own phone in real time.

## Getting started

### 1. Create a Firebase project

1. Go to the [Firebase console](https://console.firebase.google.com/) and create a project (Analytics is optional).
2. **Add an Android app** with package name `com.familyhub.app`.
3. Download **`google-services.json`** and put it in the `app/` folder. It's git-ignored, so each
   developer uses their own.
4. **Authentication** > Sign-in method: enable **Email/Password**.
5. **Firestore Database** > Create database (production mode, any region).
6. **Firestore Database** > Rules: replace them with the contents of [`firestore.rules`](firestore.rules) and
   publish. If you use the Firebase CLI, run `firebase deploy --only firestore:rules` instead.

### 2. Build and run

Open the project folder in **Android Studio** (Ladybug or newer), let Gradle sync, then run the `app`
configuration on an emulator or a phone (Android 8.0 / API 26 or newer).

From the command line:

```bash
./gradlew assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew installDebug           # install on a connected device
```

### 3. Use it

1. The first family member creates an account and chooses **Create** to name the family.
2. The **Family** tab shows a 6-character **invite code**. Share it with the others.
3. Everyone else creates an account, chooses **Join** and enters the code.

## Notifications

There are two kinds, and both are set per person under **Family → Notifications**.

**Reminders on the phone (free, nothing to set up).** Event reminders and the morning summary are scheduled
by each phone with WorkManager. The phone schedules reminders for the next 14 days whenever the app is open,
and refreshes them every 6 hours in the background.

**Family alerts by push (optional, needs the Blaze plan).** Alerts for new messages, events, list items and
assigned to-dos come from Cloud Functions in [`functions/`](functions/index.js). They need Firebase's
**Blaze (pay-as-you-go)** plan. A family normally stays in the free allowance, but a card is required.
Set a budget alert to be safe.

1. Firebase console → ⚙️ **Usage and billing** → **Details & settings** → **Modify plan** → **Blaze**.
   Then **Budgets & alerts** → add a budget of, say, $1.
2. Install the Firebase CLI (`npm install -g firebase-tools`), run `firebase login`, then in this folder
   `firebase use --add` and pick your project.
3. `cd functions && npm install && cd ..`
4. `firebase deploy --only functions,firestore:rules`

Until you deploy, the app still works. Family alerts just aren't sent.

## How it's organised

Friend families: `friendships/{familyA_familyB}` links two families (ids sorted), and
`friendships/{id}/events/{familyId_eventId}` holds each family's copies of its 👀/🤝 events.
"Away" copies hold only dates; the security rules refuse a title or notes in them.
Friend codes live in `friendInvites/{code}` and are separate from the codes for joining a family.

```
app/src/main/java/com/familyhub/app/
├── MainActivity.kt
├── notifications/        reminders, morning summary, push (PushService)
├── data/                 Firestore models and repositories
│   ├── Models.kt
│   ├── FirestoreFlows.kt   snapshot listeners as Kotlin Flows
│   ├── AuthRepository.kt
│   ├── FamilyRepository.kt families, invites, members, profiles
│   ├── CalendarRepository.kt
│   ├── ListsRepository.kt
│   ├── ChatRepository.kt
│   └── ServiceLocator.kt
└── ui/
    ├── SessionViewModel.kt signed out / needs a family / ready
    ├── FamilyHubRoot.kt
    ├── auth/ setup/ home/ today/ calendar/ lists/ chat/ family/
    ├── components/       Avatar, scaffold, shared bits
    └── theme/
```

### Firestore data model

```
users/{uid}                         name, email, familyId, fcmTokens[], notify{messages,events,lists,assigned}
invites/{code}                      familyId
families/{fid}                      name, inviteCode, ownerId, createdAt
  members/{uid}                     name, role, emoji, stars, colorIndex, joinedAt, inviteCode?
  rewards/{id}                      title, emoji, cost
  events/{id}                       title, notes, emoji, startMillis, allDay, createdBy, createdByName
  lists/{id}                        name, type (SHOPPING|TODO), emoji, createdAt
    items/{id}                      text, done, createdBy, createdByName, createdAt,
                                    assigneeId?, assigneeName, assignedBy?, assignedByName?, stars, doneBy?
  messages/{id}                     text, senderId, senderName, sentAt, reactions {emoji: [uid]}
```

The security rules let only family members read or write a family's data. People can only add
themselves to a family when they present its invite code.

## Ideas for next steps

- Pinned notes in chat, and photo sharing (Firebase Storage)
- Due dates and repeating chores
- Recurring events and reminders
- Google sign-in

## Credits

The [Fredoka](https://github.com/hafontia/Fredoka-One) font is used under the SIL Open Font License
(see [`licenses/Fredoka-OFL.txt`](licenses/Fredoka-OFL.txt)).
