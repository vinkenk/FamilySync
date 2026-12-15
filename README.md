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
- **Quick add ➕**: the big plus in the middle of the bottom bar adds an event, puts things on a list
  ("milk, eggs, bread"), starts **Say it!** or opens the chat, from any screen.
- **Family chat**: double-tap a message to ❤️ it, long-press for more emoji reactions (or to delete your own),
  with sender avatars.
- **Video calls** 📹: calls happen in an app the family already uses. A parent pastes the family's
  Messenger group invite link (or a WhatsApp, Google Meet, Zoom or Teams link) under Family → Video calls,
  and the 📹 button in the chat opens it for everyone. Each person can also add their Messenger username,
  so the others get a 📹 button next to their name that opens a Messenger chat with them, ready to call.
- **Notifications**: event reminders (10 min to 1 day before), a morning summary of your day, and
  family alerts for new messages, events, list items and to-dos assigned to you. Each person chooses
  which they get (Family tab → Notifications) and can hide details on the lock screen.
- **Say it!** 🎤: tap the mic and talk. "I have a math test on March 11, log it", "Dentist next Tuesday at 3pm",
  "US trip December 25 to January 2, tell our friends we're away" or "We need milk and eggs". The app fills in the
  event (or shopping items) for you to check, then saves it. Uses the phone's own speech recognition: free, no
  extra account. Understands English sentences.
- **Talk back** 🔊: after hearing you, the app says what it understood ("Okay! Math test, on Thursday, March 11")
  and "Okay, I'm logging it!" when saved. Uses the phone's own text-to-speech; turn it off under Family.
- **My theme** 🎨: everyone picks their own look: 💜 Lavender (the default), 🌈 Rainbow, 🦄 Unicorn, 🦖 Dino, 🐠 Ocean, 🚀 Space, ⚽ Sports or
  🍭 Candy. Each changes the colours, banners, floating pictures and the cheers ("Roar-some!", "Blast off!").
  Your theme follows you to other phones.
- **Friend families** 🤝: parents link with other families using a friend code. For each event you choose
  🔒 *Just us*, 👀 *Friends see "Away"* (dates only, e.g. "Garcias are away 25 Dec – 2 Jan") or
  🤝 *Friends see everything*. Events can last several days, which is handy for trips.
- **Face & fingerprint unlock** 🙂👆: sign in once with email and password, then open the app with your face
  or fingerprint (the phone's PIN works as a backup). Turn it on or off under Family. The app locks again after
  a minute in the background.
- **Member profiles**: names, roles (parent / child / other), coloured avatars and an invite code for adding people.

Built with Kotlin, Jetpack Compose (Material 3) and [Supabase](https://supabase.com) (Postgres, Auth and
Realtime), so every family member sees the same data on their own phone in real time. Supabase's free plan
is enough for a family, and no credit card is needed.

## Getting started

### 1. Create a Supabase project

1. Sign up at [supabase.com](https://supabase.com) and create a **New project** (Free plan, any region).
   Keep the database password somewhere safe.
2. Open **SQL Editor** → **New query**, paste all of [`supabase/schema.sql`](supabase/schema.sql) and press
   **Run**. This creates the tables, the security policies and the functions the app calls.
   If you ran an older `schema.sql` before, run [`supabase/upgrade-security.sql`](supabase/upgrade-security.sql)
   once instead, then [`supabase/upgrade-video-calls.sql`](supabase/upgrade-video-calls.sql).
3. **Authentication** → **Emails** → **Templates**: the app asks for the code from the email, so
   replace the **Confirm signup** and **Reset Password** emails with the ones in
   [`supabase/email-templates/`](supabase/email-templates) (subjects: *Your FamilySync code ⭐* and
   *Your FamilySync password code 🔑*). To have the emails come from "FamilySync" instead of Supabase,
   add your own email sender under **Authentication** → **Emails** → **SMTP Settings**.
4. **Project Settings** → **API**: copy the **Project URL** and the **anon public** key. The anon key is
   meant to be in the app. The security policies decide what each signed-in person may see. Never put
   the **service_role** key in the app.

### 2. Connect the app to your project

For builds on your computer, add the two values to `local.properties` in the project folder (it's
git-ignored):

```properties
supabase.url=https://YOUR-PROJECT.supabase.co
supabase.anonKey=eyJhbGciOi...
```

For the APK that GitHub builds, add them as repository secrets named `SUPABASE_URL` and
`SUPABASE_ANON_KEY` (**Settings** → **Secrets and variables** → **Actions** → **New repository secret**).
Without them the app still builds, but the sign-in screen says it isn't connected.

### Optional: Google sign-in

The sign-in screen shows **Continue with Google** once the app has a Google client ID. Without one
the button is hidden and email sign-in works as before.

1. In [Google Cloud Console](https://console.cloud.google.com/) → **APIs & Services** → **OAuth consent
   screen**, set up the consent screen (app name "FamilySync", your support email).
2. **Credentials** → **Create credentials** → **OAuth client ID** → **Web application**. Name it
   "FamilySync (Supabase)". Copy its **Client ID** and **Client secret**.
3. Create a second OAuth client ID of type **Android**: package name `com.familyhub.app`, and the
   SHA-1 of the key that signs your APK (`./gradlew signingReport` shows it). Add one Android client
   per signing key you use, for example your debug key and your release key.
4. In Supabase → **Authentication** → **Sign In / Providers** → **Google**: turn it on and paste the
   Web client's **Client ID** and **Client secret**.
5. Give the app the **Web** client ID (not the Android one): `google.webClientId=...apps.googleusercontent.com`
   in `local.properties`, or a repository secret named `GOOGLE_WEB_CLIENT_ID` for GitHub builds.

A Google account's name becomes the member's name, and the email is already confirmed by Google,
so no code is needed.

### 3. Build and run

Open the project folder in **Android Studio** (Ladybug or newer), let Gradle sync, then run the `app`
configuration on an emulator or a phone (Android 8.0 / API 26 or newer).

From the command line:

```bash
./gradlew assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew installDebug           # install on a connected device
```

### 4. Use it

1. The first family member creates an account and chooses **Create** to name the family.
2. The **Family** tab shows a 6-character **invite code**. Share it with the others.
3. Everyone else creates an account, chooses **Join** and enters the code.

## Notifications

Everything runs on each phone, so there is nothing to deploy or pay for. Each person sets them under
**Family → Notifications**.

- **Reminders**: event reminders and the morning summary are scheduled with WorkManager for the next
  14 days whenever the app is open, and refreshed every 6 hours in the background.
- **Family alerts**: about every 15 minutes the phone checks for new messages, events, list items and
  to-dos assigned to you, and shows a notification for anything new. Android may wait longer when the
  battery is low.

## How it's organised

```
app/src/main/java/com/familyhub/app/
├── MainActivity.kt
├── notifications/        reminders, morning summary, family alerts (FamilyAlerts)
├── security/             face & fingerprint lock
├── voice/                speech parsing and spoken replies
├── data/                 Supabase client, rows, models and repositories
│   ├── Supabase.kt         client setup, live() / polling() flows
│   ├── Rows.kt             table rows as @Serializable classes
│   ├── Models.kt
│   ├── AuthRepository.kt
│   ├── FamilyRepository.kt families, invites, members, profiles
│   ├── CalendarRepository.kt  ListsRepository.kt  ChatRepository.kt
│   ├── SharedEventsRepository.kt  FriendsRepository.kt
│   └── ServiceLocator.kt
└── ui/
    ├── SessionViewModel.kt signed out / needs a family / ready
    ├── FamilyHubRoot.kt
    ├── auth/ setup/ home/ today/ calendar/ lists/ chat/ family/ friends/ shared/ voice/ settings/ lock/ look/
    ├── components/       Avatar, scaffold, shared bits
    └── theme/            kid themes
supabase/schema.sql       tables, row level security, functions
tests/db/                 database security tests (Node + Postgres)
```

### Database

| Table | What it holds |
|---|---|
| `profiles` | one per account: name, email, family, theme |
| `families`, `members` | a family, its invite code and call link, and who belongs (role, emoji, stars, Messenger username) |
| `events`, `lists`, `list_items`, `messages`, `rewards` | the family's calendar, lists, chat and reward shop |
| `shared_events` + `shared_*` | plans shared between families, with their own items and chat |
| `friendships` | two linked families; friends read events through `friend_events()` |

Row level security lets only a family's members read or write its data. Anything that needs extra
checks — joining with a code, ticking off a to-do for stars, buying a reward, linking a friend family —
goes through a database function in `schema.sql`, so a modified app can't skip the rules. For events
marked 👀 *Away*, `friend_events()` returns only the dates, never the title or notes.
Invite, shared-plan and friend codes are made from a secure random source, and each person gets
10 wrong codes an hour, so codes can't be found by guessing.
The family call link must be an `https://` link and only a parent can set it (`set_call_link()`);
each person sets only their own Messenger username (`set_my_messenger()`), which only their family can see.
Every text has a size limit. Anyone can delete their account under **Family → Delete my account**:
their sign-in, profile, stars and chat messages are removed (`delete_my_account()`).

To run the database tests you need Postgres 16 and Node 20:

```bash
supabase/tests/reset.sh postgres://postgres@localhost:5432/familysync   # wipes that database!
cd tests/db && npm ci && DATABASE_URL=postgres://postgres@localhost:5432/familysync npm test
```

## Ideas for next steps

- Pinned notes in chat, and photo sharing (Supabase Storage)
- Due dates and repeating chores
- Recurring events and reminders

## Credits

The [Fredoka](https://github.com/hafontia/Fredoka-One) font is used under the SIL Open Font License
(see [`licenses/Fredoka-OFL.txt`](licenses/Fredoka-OFL.txt)).
