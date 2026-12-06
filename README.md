# FamilySync

An Android app that keeps a family organised in one place:

- **Today dashboard**: a greeting, family avatars, the next 7 days of events, to-dos assigned to you
  (tick them off right there), progress bars for every list, and the latest messages.
- **Shared calendar**: a month view. Swipe it to change month, and each event shows the colour and avatar of
  whoever added it. Add all-day or timed events, and tap **Today** to jump back.
- **Shopping & to-do lists**: shared lists with live progress bars. Swipe an item right to tick it off or
  left to remove it (with **Undo**). Assign an item to a family member, filter to "Assigned to me", and add
  several items at once ("milk, eggs, bread").
- **Family chat**: double-tap a message to ❤️ it, long-press for more emoji reactions (or to delete your own),
  with sender avatars.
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

## How it's organised

```
app/src/main/java/com/familyhub/app/
├── MainActivity.kt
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
users/{uid}                         name, email, familyId
invites/{code}                      familyId
families/{fid}                      name, inviteCode, ownerId, createdAt
  members/{uid}                     name, role, colorIndex, joinedAt, inviteCode?
  events/{id}                       title, notes, startMillis, allDay, createdBy, createdByName
  lists/{id}                        name, type (SHOPPING|TODO), createdAt
    items/{id}                      text, done, createdByName, createdAt, assigneeId?, assigneeName
  messages/{id}                     text, senderId, senderName, sentAt, reactions {emoji: [uid]}
```

The security rules let only family members read or write a family's data. People can only add
themselves to a family when they present its invite code.

## Ideas for next steps

- Push notifications for new messages and upcoming events (Firebase Cloud Messaging + Cloud Functions)
- Pinned notes in chat, and photo sharing (Firebase Storage)
- Due dates and repeating chores
- Recurring events and reminders
- Google sign-in
