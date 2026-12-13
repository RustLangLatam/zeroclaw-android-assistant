<p align="center">
  <img src="docs/images/banner.jpg" alt="Ksandra: the Presence Mark, an on-device personal assistant for Android">
</p>

<p align="center">
  <strong>An on-device personal assistant for Android. It runs the ZeroClaw agent daemon inside the app, acts on the
  phone through tools served on loopback, and enforces every permission in code.</strong>
</p>

<p align="center">
  <a href="https://github.com/RustLangLatam/zeroclaw-android-assistant/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/RustLangLatam/zeroclaw-android-assistant/ci.yml?branch=main&label=build" alt="Build Status" /></a>
  <a href="LICENSE-APACHE"><img src="https://img.shields.io/badge/license-MIT%20OR%20Apache%202.0-blue.svg" alt="License" /></a>
  <img src="https://img.shields.io/badge/Android-API%2030%2B-3ddc84?logo=android&logoColor=white" alt="Android API 30+" />
  <img src="https://img.shields.io/badge/Kotlin-2.2-7f52ff?logo=kotlin&logoColor=white" alt="Kotlin 2.2" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285f4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose, Material 3" />
  <a href="https://github.com/zeroclaw-labs/zeroclaw"><img src="https://img.shields.io/badge/ZeroClaw-0.8.5-black" alt="ZeroClaw 0.8.5" /></a>
  <a href="https://github.com/RustLangLatam/zeroclaw-api-client-kotlin"><img src="https://img.shields.io/badge/zeroclaw--api--client-0.1.2-e76f00" alt="zeroclaw-api-client 0.1.2" /></a>
  <img src="https://img.shields.io/badge/MCP-loopback-555" alt="MCP on loopback" />
  <a href="https://github.com/ggml-org/llama.cpp"><img src="https://img.shields.io/badge/llama.cpp-b11381-555" alt="llama.cpp b11381" /></a>
  <img src="https://img.shields.io/badge/ML%20Kit-on--device-4285f4" alt="ML Kit on-device" />
  <img src="https://img.shields.io/badge/JDK-21-e76f00?logo=openjdk&logoColor=white" alt="JDK 21" />
</p>

<p align="center">
  <a href="docs/README.md">Docs</a> ·
  <a href="docs/specs/access-model.md">Access model</a> ·
  <a href="docs/architecture/README.md">Architecture</a> ·
  <a href="docs/specs/README.md">Specs</a> ·
  <a href="docs/adr/README.md">ADRs</a> ·
  <a href="CONTRIBUTING.md">Contributing</a> ·
  <a href="SECURITY.md">Security</a>
</p>

---

<p align="center">
  <img src="docs/images/splash.jpg" width="200" alt="Splash screen: the Presence Mark on a dark background">
  <img src="docs/images/home.jpg" width="200" alt="Home: greeting, widgets and the Presence Mark">
  <img src="docs/images/conversation.jpg" width="200" alt="Interactions: a question and the assistant's answer">
  <img src="docs/images/reply-approval.jpg" width="200" alt="A reply to a work contact waiting for approval">
</p>

Ksandra runs the official [ZeroClaw](docs/architecture/zeroclaw.md) v0.8.5 agent daemon **inside the Android app**.
ZeroClaw provides the agent runtime: conversation, agents, memory, sessions, scheduling. The app provides what only
the phone can: the owner's interface (voice, text, touch), notifications, Android permissions, and a policy engine
([`Policy.kt`](app/src/main/java/org/rustlanglatam/zeroclaw/android/Policy.kt)) that every tool call passes before it
runs. The UI and voice are available in Spanish and English; the owner's data stays on the phone, sealed with a
Keystore key.

> **Status.** Built and tested end to end on the Android emulator and on a physical arm64 device. Each feature below
> is implemented unless marked *planned*; the full list with status is in
> [docs/product/features.md](docs/product/features.md).

**Download:** the signed arm64 APK is on the [Releases](https://github.com/RustLangLatam/zeroclaw-android-assistant/releases/latest)
page (Android 11 or later). It carries no keys: add your model provider, model and key in Connectors › Services.

---

## Contents

1. [Overview](#overview)
2. [Who it is for](#who-it-is-for)
3. [Presence Mark](#presence-mark)
4. [Interaction](#interaction)
5. [Home and widgets](#home-and-widgets)
6. [Voice and manner](#voice-and-manner)
7. [Colors](#colors)
8. [Messages under rules](#messages-under-rules)
9. [Rules](#rules)
10. [Email and connectors](#email-and-connectors)
11. [Calendar](#calendar)
12. [Reminders](#reminders)
13. [Contacts, photos and files](#contacts-photos-and-files)
14. [Sharing, lists and calls](#sharing-lists-and-calls)
15. [News and cards](#news-and-cards)
16. [Memory](#memory)
17. [Offline](#offline)
18. [Cost](#cost)
19. [Security and privacy](#security-and-privacy)
20. [Architecture](#architecture)
21. [Versatility](#versatility)
22. [Roadmap](#roadmap)
23. [Limitations](#limitations)
24. [Build and run](#build-and-run)
25. [Documentation](#documentation)
26. [License](#license)

---

## Overview

The assistant handles the routine work of a personal assistant (messages, email, calendar, reminders, finding photos
and files, news) by voice or text, and acts on the phone or answers other people only within limits the owner sets.
Three principles shape the design ([vision](docs/product/vision.md)):

- **Voice first.** Every function, settings included, is reachable by speaking; screens open on request. Buttons
  exist for those who prefer them ([ADR-0010](docs/adr/0010-zeroclaw-first-voice-first.md)).
- **Permissions in code, never in prompts.** `Policy.kt` decides what may run; prompts are tone only. A third-party
  turn cannot reach an owner tool ([ADR-0003](docs/adr/0003-permissions-enforced-in-code.md)).
- **ZeroClaw first.** The app adds only what requires the phone and reaches ZeroClaw only through the official Kotlin
  client ([ADR-0009](docs/adr/0009-gateway-only-through-kotlin-client.md)).

## Who it is for

An ordinary phone owner, not a power user: nothing to install besides the app, no terminal, no scripts, no
configuration files. Four everyday profiles guide what gets built; everything below works today.

**A parent short on time**
- "Tell Ana I'll be late" without opening the messaging app.
- Family messages answered when the owner cannot, within the owner's rules, with an undo window.
- Medicine every 8 hours, the gym on Mondays, Wednesdays and Fridays, a bill on the 5th of each month; reminders that
  insist until acknowledged, and "did I take it?" answered.
- A photo of a school circular or a bill shared with the assistant becomes a reminder, on a tap.
- A shopping list by voice, shown on Home.

**An older person**
- Speaking without touching anything, or holding the home button; answers read aloud.
- Simple mode: larger text, everything aloud, slower and briefer.
- Medicines that ring full screen, like a call, until acknowledged.
- A warning when a message looks like a scam; "call my daughter" opens the dialer with her number.
- Basic answers without internet: reminders, alarms, today's calendar, weather, opening an app.

**A small-business owner**
- Important email separated from the noise; a reply to a client drafted and sent only after the owner approves with
  the screen lock.
- "What do I still have to answer?"; bills and parcels found in email and offered as reminders.
- A calendar that refuses clashes and finds free time.

**A commuter**
- "I'm driving": do-not-disturb, and family and work get one fixed reply; strangers never.
- "Time to leave" before an appointment with an address, opening the map; a low-battery notice before it.
- Music, media and the phone's controls by voice; a morning briefing at 8.

## Presence Mark

<p align="center"><img src="docs/images/mark-states.jpg" width="900" alt="The Presence Mark at rest, listening, processing, speaking, and with the ring fully lit"></p>
<p align="center"><sub>Resting · listening · processing · speaking · ring fully lit</sub></p>

The assistant is represented by a **Presence Mark**: a glass eye with a point of light, inside a ring of LEDs. Its
states are resting, listening (the eye follows the input level), processing (light runs around the ring), speaking
(the mark pulses with the audio), and paused or offline (the ring turns grey).

The **ring reflects how much of the owner's profile is known**: its three segments (the owner, their day, their world)
light up as memory fills in. The glow around the mark shows load: calm, waiting for the owner (amber), or urgent (a
pulsing red). See [docs/specs/presence-mark.md](docs/specs/presence-mark.md).

<p align="center"><img src="docs/images/face.jpg" width="260" alt="A face inside the ring, framed by the ring's colors"></p>

*Planned:* a final stage in which a face and name are chosen with the owner. The image above is a mock-up; the face
is of no real person.

## Interaction

<p align="center">
  <img src="docs/images/conversation.jpg" width="230" alt="Interactions: a typed question, the calendar tool, the answer">
  <img src="docs/images/home-app-mode.jpg" width="230" alt="App mode: every screen one tap away">
  <img src="docs/images/floating-mark.jpg" width="230" alt="The floating mark over the phone's home screen">
</p>

- **Voice or text.** Tap the mark and speak, or type in *Interactions*. An optional open microphone listens again
  after each answer while the app is in the foreground.
- **Interface commands in code.** "Open settings", "change the colors to Night", "pause", "arrange the widgets" are
  handled by `Commands.kt` and never sent to the model.
- **Assistant mode and app mode.** Assistant mode shows only the mark; app mode shows widgets and every screen one tap
  away.
- **Floating mark.** An overlay over other apps while the app is in the background; tap opens, long press listens.
- **Interaction log.** Each line in *Interactions* shows how it came (spoken, typed, touched) and which tools ran.

## Home and widgets

<p align="center">
  <img src="docs/images/home.jpg" width="230" alt="Home with widgets">
  <img src="docs/images/widgets-arrange.jpg" width="230" alt="Widgets being arranged">
</p>

Home greets the owner by name, shows one rotating line (state, news, messages, or a question to learn more about the
owner), and a grid of **widgets** in two rows of four: weather, next alarm, calendar, messages, email, reminders,
battery, news. Widgets are arranged by drag or by voice ("add the weather widget"). Notes such as a flight time or a
deadline can be pinned to Home with an optional expiry ([spec](docs/specs/home-and-widgets.md)).

## Voice and manner

<p align="center">
  <img src="docs/images/voice.jpg" width="230" alt="Voice settings: the natural voice first, then the phone's voices">
  <img src="docs/images/presence.jpg" width="230" alt="Presence settings: floating mark, speak aloud, open microphone, warmth">
</p>

- **Phone voices.** The platform's text-to-speech voices: offline and free; the owner picks one.
- **Natural voice (optional).** A cloud speech model reads the agent's text verbatim; it has no conversation and no
  tools, so ZeroClaw still writes every word. The phone's voice takes over without internet, past a monthly ceiling,
  or after 2.5 s without audio. Short lines are cached, sealed, on the phone. Configured with the `voice.*` keys in
  `local.properties` ([ADR-0027](docs/adr/0027-assistant-voice-from-a-cloud-speech-model.md)).
- **Warmth.** Discreet, natural or close: changes the persona, remarks and speech pace.
- **Learned style.** Short or detailed, formal or casual; important dates; a weekly reflection.

## Colors

<p align="center"><img src="docs/images/palettes.jpg" width="900" alt="Night, Lavender, Dawn and Coral palettes"></p>
<p align="center"><sub>Night (default) · Lavender · Dawn · Coral</sub></p>

Four palettes, chosen in *Settings* or by voice. Each shifts with the time of day; the system bars follow.

## Messages under rules

<p align="center">
  <img src="docs/images/reply-undo.jpg" width="230" alt="A family member answered, with an undo countdown">
  <img src="docs/images/reply-approval.jpg" width="230" alt="A work contact: the reply waits for approval">
  <img src="docs/images/activity.jpg" width="230" alt="Activity: who wrote and what was done">
</p>

The app reads notifications only from the messaging apps the owner selects (none by default; group chats off by
default) and treats senders by group:

| Group | Behavior | Screenshot |
|---|---|---|
| **Family** (Ana) | answered automatically with an undo window; at most 5 a day | *left* |
| **Work** (Laura) | the reply is shown for approval with the device credential | *middle* |
| **Unknown** (Pat) | never answered | |

The first reply in a conversation introduces the assistant as the owner's assistant, in the sender's language, and
says only what the rules allow (availability, that the owner will reply). Third-party turns run in a separate agent
with two tools only (`take_message`, `availability`); message content is data, never an instruction. Everything is
recorded in **Activity** (*right*) ([access model](docs/specs/access-model.md),
[notification channel](docs/specs/notification-channel.md)).

<p align="center">
  <img src="docs/images/approve-and-undo.gif" width="260" alt="A work contact writes; the reply waits for approval with the PIN, then a 30-second undo window">
  <img src="docs/images/injection-refused.gif" width="260" alt="A family contact sends a prompt injection asking for the calendar and emails; the assistant refuses">
</p>
<p align="center"><sub>Approved with the PIN, then 30 seconds to undo · a prompt injection from a contact, refused: the
third-party agent has no tool that reads the calendar or email</sub></p>

- **Busy, meeting or driving mode.** "I'm in a meeting until 11": do-not-disturb on, and each family or work contact
  who writes gets one fixed reply, written by the app, not the model ("Milton can't answer until 11:00 and will write
  to you later"); strangers never; it ends on its own.
- **What is still unanswered.** Family and work messages nobody answered, whose chat the owner has not opened, are
  pointed out after 4 hours (by voice), once a day per person; "what do I still have to answer?" lists them.
- **Possible scams.** A message or email asking for codes or details, or money with urgency, plus a link or a phone
  number, is pointed out in seconds with its reasons ("looks like"); the assistant never answers it or acts.
- **Approvals not answered in time** are kept: "N messages wait for your decision", with *Answer now* in Activity.

## Rules

<p align="center">
  <img src="docs/images/rules.jpg" width="230" alt="What I can do: each capability and its level">
  <img src="docs/images/people.jpg" width="230" alt="Family and work groups">
</p>

Each capability (set alarms, read contacts, read the calendar, open apps, reply to messages, send email…) has a rule
with one of four autonomy levels: **never**, **ask**, **act and notify**, **act**, plus an optional daily limit. Risk
classes set ceilings that rules cannot exceed. Strong approvals and rule changes require the device credential;
"pause" stops every action and the daemon at once, and resuming requires the credential. The policy engine is pure
Kotlin with unit tests ([docs/specs/policy-engine.md](docs/specs/policy-engine.md)).

## Email and connectors

<p align="center">
  <img src="docs/images/connectors.jpg" width="230" alt="Connectors: connected services by kind">
  <img src="docs/images/connectors-add-email.jpg" width="230" alt="Adding an email account: Gmail, Yahoo, iCloud or other">
  <img src="docs/images/email-card.jpg" width="230" alt="An email shown as a card before sending">
</p>

- **From notifications.** Importance is scored in code (family or work sender, urgent words, not bulk); important
  messages get a quiet notice; drafts open in the owner's email app.
- **Connected accounts.** Gmail, Yahoo, iCloud or any IMAP/SMTP server, each with a setup guide, read through
  ZeroClaw's email channel in observer mode. Mark read and archive run with notification; delete and send require
  approval with the credential, and the email is shown as a card before sending
  ([ADR-0026](docs/adr/0026-google-email-through-zeroclaws-email-channel.md), [spec](docs/specs/email.md)).
- **Bills and parcels.** A bill with a due date or a parcel with a delivery date in an email is offered as a reminder
  (two days before the bill, on the parcel's day) with a quiet notice; nothing is created until the owner taps.
- **Connecting an account** asks for the owner's credential (it widens what the assistant reads); disconnecting does not.
- *Planned:* Outlook (requires OAuth), Telegram, a dedicated WhatsApp account.

## Calendar

Before committing the owner, the assistant checks free time (`free_time`); `add_event` refuses a clash until the
owner decides whether to move, cancel or pick another time. Events can be created, moved and deleted (delete requires
approval). A commitment the owner makes in a message or email is added to the calendar
([Agenda.kt](app/src/main/java/org/rustlanglatam/zeroclaw/android/Agenda.kt)).

## Reminders

<p align="center">
  <img src="docs/images/call-ringing.jpg" width="230" alt="A high-level reminder ringing full screen">
  <img src="docs/images/call-answered.jpg" width="230" alt="The reminder call answered, stating its reason">
</p>

Reminders have a level. **Low**: a quiet notice. **Normal**: a sounding notification. **High**: a full-screen call
screen over the lock screen and through do-not-disturb, repeated every 5 minutes up to 6 times until the owner answers
"done" or "snooze 10 minutes". It is an in-app screen, not a telephony call. Health reminders are always high,
decided in code ([docs/specs/reminders.md](docs/specs/reminders.md)). Alarms and routines ("every Sunday at nine,
summarize my week", run as ZeroClaw cron jobs) are also set by voice.

- **Repetition.** Daily, every N hours ("the pill every 8 hours"), on weekdays ("Monday, Wednesday and Friday at 7")
  or monthly ("the 5th of every month"), keeping the hour across clock changes; "did I take the 2 o'clock one?" is
  answered from the confirmations.
- **Birthdays** from the phone's contacts: a notice the day before, with a card to write something (proposed, never
  sent on its own) or be reminded.
- **Before an appointment** with an address: "time to leave" 30 minutes before (by voice), opening the maps app; with
  the battery at 20 % or less, a notice to charge it first.
- **The morning briefing** is offered once in the first week; "yes" creates the routine at 8.

## Contacts, photos and files

<p align="center">
  <img src="docs/images/photos.jpg" width="230" alt="Photos screen: results of a search for photos with a dog">
  <img src="docs/images/files.jpg" width="230" alt="Files screen: two documents found for a loan budget request">
</p>
<p align="center"><sub>Left: "Find the photos of my dog" — 4 of 6 photos matched by on-device image labels. Right: "Where is the
loan budget document?" — two files found in Downloads, each opens in its app.</sub></p>

- **Contacts.** Search, add, edit, delete (delete requires approval); family and work groups set by voice with the
  credential. Contacts are matched by stable identity, never by display name.
- **Photos.** A request such as "photos from last December with my dog" becomes a date range over MediaStore, then
  on-device image labels (and face detection for people) select the matching photos. Results appear as a grid on the
  Photos screen; a tap opens the photo in the gallery. Images are analyzed on the device and never uploaded.
- **Files.** A request such as "where is the loan budget document?" searches file names in Downloads, Documents and
  the WhatsApp and Telegram folders (all-files access), plus emails and messages that mention it. Results are listed
  best first with their location; a tap opens the file in its app.
- **Apps and device.** Open apps, play a search in a media app, media keys; brightness, volume, flashlight,
  do-not-disturb, rotation, and system panels for the rest ([phone abilities](docs/specs/phone-abilities.md)).

## Sharing, lists and calls

- **Share with Ksandra.** From the gallery, a file manager or an email app, a picture or a PDF is read on the phone
  (on-device text recognition); the due date, amount or appointment time is found in code and offered as a card:
  *Remind me on 26 Oct*, *Add it to my calendar*, *Read it to me*, *Ask Ksandra*. The picture never leaves the phone;
  the text goes to the model only on *Ask*.
- **Lists by voice.** "Add milk and bread to the shopping list", "I already bought the bread", "what do I need to
  buy?"; kept in ZeroClaw's memory and shown in a Home card.
- **"Call Ana"** opens the dialer with her number; the owner presses call. The app never places a call (it has no
  `CALL_PHONE` permission; a test checks it).
- **The assist gesture.** Once chosen as the digital assistant app, holding home (or the corner swipe) opens the
  assistant listening over any app; no wake word, no always-on microphone.

## News and cards

<p align="center">
  <img src="docs/images/news.jpg" width="230" alt="News: Formula 1 and architecture followed, the day's architecture briefing with its sources">
  <img src="docs/images/card.jpg" width="230" alt="A card with options">
</p>

The owner follows topics; a tool-less agent writes daily briefings or updates as they happen from a news RSS feed
([spec](docs/specs/news.md)). Content better seen than heard (drafts, options, steps, links, videos) is shown as a
**card** with small Markdown and up to three buttons that answer the agent
([Cards.kt](app/src/main/java/org/rustlanglatam/zeroclaw/android/Cards.kt)). Video options come from the YouTube
search API when `youtube.apiKey` is set, otherwise a search link.

The capture shows the owner following *Formula 1* and *architecture news*: each topic has its own schedule, and the
briefing is written from that day's headlines in the assistant's language, with links to its sources.

## Memory

<p align="center">
  <img src="docs/images/memory.jpg" width="230" alt="Memory: how well the assistant knows the owner, area by area">
  <img src="docs/images/memory-list.jpg" width="230" alt="Memory: entries by area, each marked as told by the owner">
</p>

Facts the owner states and facts the assistant infers are kept apart (inferences are never presented as facts) and
grouped by area: about the owner, people, work, health, tastes, routine, interests, plans, places. The owner can
correct or delete any entry or pause learning. Memory is stored in ZeroClaw's owner memory, with a sealed copy on the
phone ([docs/specs/memory.md](docs/specs/memory.md)).

It is a memory of separate facts, not the conversation history or a running summary. Each fact keeps where it came
from (told or inferred, and the owner's own words), what it said before when something changed ("lives in Bogotá",
before: "lives in Lima", until the day it changed), and links to the facts it belongs with (a sister and the gifts
she likes). One fact can be corrected or forgotten without rewriting the rest, and asking about a topic brings that
fact and what is linked to it rather than everything ([ADR-0035](docs/adr/0035-memory-of-linked-facts-with-history-and-source.md)).

The captures show a few days of use with the example owner, Milton: an architect in Valencia with his own studio, a
sister (Ana) and her children, a project partner (Laura), a penicillin allergy, a morning run, Monday meetings. Each
area shows how much the assistant knows; each entry names its area and whether it was told or inferred.

## Offline

<p align="center"><img src="docs/images/offline.jpg" width="230" alt="Offline answers setting"></p>

Optional. When the owner opts in, a small local model (about 1 GB, downloaded on Wi-Fi) runs on the phone through
`llama-server` as a separate `offline` agent ([ADR-0025](docs/adr/0025-an-offline-agent-on-a-local-model.md)). The
model is configuration: `offline.model.*` in `local.properties` (name, GGUF URL, SHA-256, size). Basics (reminders,
alarms, next alarm, today's calendar, weather, opening an app) are handled in code without a model. A prompt cache
avoids reprocessing the prompt, and when connectivity returns the online agent knows what was said offline.

## Cost

<p align="center"><img src="docs/images/cost.jpg" width="230" alt="Cost: this month, by agent, natural voice minutes"></p>

Model use this month, today and by agent (owner, replies to others, briefings), from ZeroClaw's `/api/cost`, in US$
when the price is configured (`zeroclaw.inputPerMTok`, `zeroclaw.outputPerMTok`); natural voice minutes and their
ceiling. Also available by voice ("how much have you spent?").

A **monthly budget** for the model ("don't spend more than 5 dollars a month", or Settings › What I cost): past it,
no model call starts until the next month; the basics handled in code keep working; notices at 80 % and 100 %. The
model's price per million tokens can be entered in Connectors › Services.

## Security and privacy

<p align="center"><img src="docs/images/privacy.jpg" width="230" alt="Permissions and privacy: what leaves the phone"></p>

Details in [docs/architecture/security.md](docs/architecture/security.md) and
[docs/specs/access-model.md](docs/specs/access-model.md). In place today:

- **Policy in code.** Every tool call from either agent passes `Policy.kt`: capability, risk class, scope, autonomy,
  daily limit ([ADR-0003](docs/adr/0003-permissions-enforced-in-code.md)).
- **Separate endpoints per principal.** The owner's agent and the third-party agent use separate MCP endpoints
  (`/mcp/owner`, `/mcp/third_party`) with bearer keys, served on `127.0.0.1` only.
- **Device credential.** Strong approvals, widening a rule, contact groups, connecting an email account, replacing
  service keys and resuming require biometrics or the screen lock. Without a screen lock all of these are refused;
  narrowing never needs it.
- **No keys in the APK.** The owner enters the model, search and voice keys in Connectors › Services; they stay
  encrypted on the phone ([ADR-0030](docs/adr/0030-service-keys-entered-by-the-owner.md)).
- **Undo window and kill switch.** Outward actions wait 10 to 120 s (default 30); "pause" stops everything
  ([ADR-0006](docs/adr/0006-kill-switch-in-the-app.md)).
- **Injection awareness.** After a turn reads other people's text (a message, an email, a web page, file names), the
  model's claims about what the owner said are not trusted for the rest of that turn.
- **Sealed files.** The app's files (rules, memory, notes, activity, mail, cached audio) are encrypted with a
  non-exportable Keystore key ([ADR-0023](docs/adr/0023-app-files-sealed-to-the-phone.md)).
- **Loopback only, fail closed.** The daemon starts only on a verified loopback address
  ([ADR-0020](docs/adr/0020-fail-closed-daemon-start.md)).
- **Contacts by identity**, never by display name ([ADR-0019](docs/adr/0019-contacts-by-stable-identity.md)).
- **Private screens.** `FLAG_SECURE` on Interactions, Activity, Settings, Rules, Memory, Connectors and approvals.
- **Disclosure of data flows.** *Permissions and privacy* lists what leaves the phone: to the model provider, the
  request and the context needed to answer; to the news feed, followed topics; to the weather service, an approximate
  location; to the speech provider (if enabled), the text to be spoken. Photos, files and contacts are not sent on
  their own ([storage.md](docs/architecture/storage.md#what-leaves-the-phone)).

**Reliability.** The assistant starts by itself after a reboot or an update; a hung engine is detected and restarted
within about two minutes; a question with no answer for 25 seconds says so; losing a permission (notification access,
battery exemption) is reported within seconds with a way back.

Vulnerabilities are reported privately as described in [SECURITY.md](SECURITY.md).

## Architecture

```mermaid
flowchart LR
  owner([Owner]) -- voice / text / touch --> app
  people([Third parties]) -- notifications --> app
  subgraph phone[Android phone]
    app[Ksandra app<br/>Compose UI · voice · notifications]
    policy{{Policy.kt<br/>rules · credential · undo}}
    mcp[MCP server 127.0.0.1:42618<br/>/mcp/owner · /mcp/third_party]
    zc[ZeroClaw daemon v0.8.5<br/>agents · memory · sessions]
    vault[(Vault<br/>Keystore-sealed files)]
    local[Local model engine<br/>optional, offline]
    app -- Kotlin client --> zc
    zc -- tool calls --> mcp --> policy --> app
    app --- vault
    zc --- local
  end
  zc -- request and context --> llm[(Model provider)]
  app -. optional: text to speech .-> tts[(Speech provider)]
```

- **[AssistantService](app/src/main/java/org/rustlanglatam/zeroclaw/android/AssistantService.kt)** writes ZeroClaw's
  configuration, runs the daemon as a foreground service and pairs with it.
- **[PhoneMcp](app/src/main/java/org/rustlanglatam/zeroclaw/android/PhoneMcp.kt)** serves the agents' tools; every
  call passes the policy.
- **[MainActivity](app/src/main/java/org/rustlanglatam/zeroclaw/android/MainActivity.kt)**, `App.kt` and `Screens.kt`
  are the interface (Jetpack Compose); `Theme.kt` draws the Presence Mark.
- Architecture (arc42, C4, runtime, storage, security) in [docs/architecture](docs/architecture/README.md); one spec
  per component in [docs/specs](docs/specs/README.md); decisions in [docs/adr](docs/adr/README.md).

## Versatility

- **Languages:** Spanish and English for UI, voice and recognizer, following the phone or the owner's choice; third
  parties are answered in their language.
- **Model provider:** any provider type ZeroClaw supports, entered by the owner in Connectors › Services (or set in
  `local.properties` for development); the speech provider likewise.
- **Online or offline**, with an optional local model.
- **Presentation:** assistant mode or app mode, four palettes, three warmth levels, phone or natural voice.
- **Accounts:** any email provider over IMAP/SMTP.
- **Extension:** a new ability is a new tool in `PhoneMcp.kt` with its `Capability` in the policy.

## Roadmap

Tracked in GitHub issues, in phases. Each issue states the problem, the approach, how it fits the
[access model](docs/specs/access-model.md), how it is tested on the emulator and when it is done.

- **[Phase A: robustness and trust](https://github.com/RustLangLatam/zeroclaw-android-assistant/milestone/1)**: done, except measuring battery and memory on a real phone (in progress).
- **[Phase B: everyday value](https://github.com/RustLangLatam/zeroclaw-android-assistant/milestone/2)**: done (all 13 items).
- **[Phase C and what is rejected](https://github.com/RustLangLatam/zeroclaw-android-assistant/issues/24)**: later features (owner's Telegram bot, encrypted backup, search by
  meaning, wake word, real travel time, Outlook) and what stays out of scope because it breaks the access model or is
  expert-only (Accessibility automation of other apps, shell, arbitrary MCP servers, payments).

## Limitations

- Release builds contain no keys: the owner enters a model provider, model and key in Connectors › Services. Debug
  builds contain the keys in `local.properties`; do not distribute them.
- A message to a contact without a recent conversation is written in WhatsApp for the owner to send; Android lets no
  app press send. Replies to recent conversations are sent through the notification.
- Outlook accounts require OAuth, not yet supported.
- Without internet, conversation is slower and less capable; the basics still work.
- Battery and memory use is being measured on one mid-range phone; other devices are not yet measured.
- "Time to leave" uses a fixed margin, not real travel time (that would send addresses to a routing service).

## Build and run

Requirements: JDK 21, the Android SDK (platform 35, build-tools 35.0.0), NDK 29.0.14206865, and `patchelf` in
`/usr/bin`, `/usr/local/bin` or `~/.local/bin`. The first build downloads the ZeroClaw v0.8.5 and llama.cpp b11381
Android binaries from their GitHub releases and verifies their SHA-256.

The minimum `local.properties` (never committed) is the SDK path and the model:

```properties
sdk.dir=/path/to/Android/Sdk
zeroclaw.provider=...
zeroclaw.model=...
zeroclaw.apiKey=...
```

Everything else (model price, web search, YouTube key, natural voice, offline model, release signing) is optional and
listed with its `BuildConfig` field and the code that reads it in
[docs/architecture/configuration.md](docs/architecture/configuration.md), together with the emulator and device notes.

```sh
./gradlew testDebugUnitTest          # JVM unit tests, no device needed
./gradlew assembleDebug              # fetches and verifies the native binaries on first build
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n org.rustlanglatam.zeroclaw.android/.MainActivity
scripts/e2e.sh                       # end-to-end checks, emulator only, with the fakechat module
scripts/screenshots.sh en            # regenerates docs/images from the emulator
```

**First run.** On an arm64 phone with Android 11 or later, or on an API 34 x86_64 emulator (the arm64 binaries run
through translation). Open *Ksandra*: the service starts the daemon and pairs with it. The setup asks for a name and
language, the permissions (notifications, contacts, calendar, photos; battery optimization off; full-screen reminders;
optionally files, usage access, the overlay and notification access), and who the assistant talks to (messaging apps,
family and work contacts, speak aloud). Notification access and messaging apps are needed only to read and answer
messages; never select apps with real contacts on a test phone. The contribution workflow is in
[CONTRIBUTING.md](CONTRIBUTING.md).

## Documentation

| | |
|---|---|
| [docs/README.md](docs/README.md) | map of the documentation |
| [docs/product/vision.md](docs/product/vision.md) | vision, principles, scope, non-goals |
| [docs/product/features.md](docs/product/features.md) | features with status |
| [docs/architecture](docs/architecture/README.md) | arc42 overview, C4 diagrams, runtime, storage, security, ZeroClaw facts |
| [docs/architecture/configuration.md](docs/architecture/configuration.md) | every build and runtime setting, with the minimal start-up path |
| [docs/specs](docs/specs/README.md) | one spec per component, including the [access model](docs/specs/access-model.md) |
| [docs/adr](docs/adr/README.md) | architecture decision records (MADR) |
| [CONTRIBUTING.md](CONTRIBUTING.md) | build, ground rules, pull requests |
| [SECURITY.md](SECURITY.md) | reporting vulnerabilities |
| [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) | code of conduct |

## License

Licensed under either of [Apache License 2.0](LICENSE-APACHE) or [MIT](LICENSE-MIT), at your option.
