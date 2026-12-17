# YogiFlight design

YogiFlight follows a flight and prepares a text for the traveller's family at each stage. The
traveller taps to send each one from their own messaging app. There is no server and nothing runs
in the background: the phone asks AirLabs for the flight's status when the app is opened, and
works out which texts are ready.

It is the cross-platform sibling of FlightLoop, which is Android-only and sends its texts by
itself. An iPhone does not let an app send a text without a tap, so YogiFlight works the same
way on both phones.

## The framework

The app is written once in Kotlin and built for both phones with **Kotlin Multiplatform**. The
screens are drawn with **Compose Multiplatform**, so Android and iPhone show the same screens
from the same code.

| Part | What is used | Version |
|---|---|---|
| Language and sharing code between phones | Kotlin Multiplatform | 2.4.10 |
| Screens | Compose Multiplatform, Material 3 | 1.11.1 |
| Talking to AirLabs over the internet | Ktor client | 3.5.1 |
| Reading AirLabs' answers and saving the app's state | kotlinx.serialization (JSON) | 1.11.0 |
| Dates, times and time zones | kotlinx-datetime | 0.7.1 |
| Work that must not freeze the screen | kotlinx.coroutines | 1.11.0 |
| Build tool | Gradle, with the Android Gradle Plugin | 9.6.1, 9.1.1 |
| iPhone packaging | Xcode project in `iosApp/` | Xcode on a Mac |
| Flight data | AirLabs web service | API v9 |

Android phones need Android 8.0 or later. iPhones need iOS 15.3 or later. The project started
from JetBrains' KMP App Template.

### How the code is shared

```mermaid
%%{init: {"theme": "base", "themeVariables": {"primaryColor": "#eaf2ff", "primaryTextColor": "#111111", "primaryBorderColor": "#1f6feb", "lineColor": "#1f6feb", "textColor": "#111111", "edgeLabelBackground": "#ffffff", "clusterBkg": "#f6f8fa", "clusterBorder": "#8b949e"}}}%%
flowchart TD
    subgraph shared["shared/ : written once, used by both phones"]
        direction TB
        screens["Screens<br/>opening screen, main page, Settings"]
        model["App model<br/>people, flights, what has been sent"]
        rules["Rules and wording<br/>which stage is ready, what each text says"]
        airlabs["AirLabs lookup"]
        screens --> model
        model --> rules
        model --> airlabs
    end

    subgraph android["Android only"]
        direction TB
        aApp["androidApp/<br/>starts the shared app, icon, signing"]
        aGlue["Android glue<br/>save file, open Messages, contact chooser"]
    end

    subgraph ios["iPhone only"]
        direction TB
        iApp["iosApp/<br/>Xcode project, starts the shared app, icon"]
        iGlue["iPhone glue<br/>saved settings, open Messages, contact chooser"]
    end

    aApp --> screens
    iApp --> screens
    model --> aGlue
    model --> iGlue

    classDef phone fill:#e6f6ea,stroke:#2f9e44,color:#111111,stroke-width:2px
    classDef default fill:#eaf2ff,stroke:#1f6feb,color:#111111,stroke-width:1.5px
    class aApp,aGlue,iApp,iGlue phone
    style shared fill:#f6f8fa,stroke:#8b949e,color:#111111
    style android fill:#f6f8fa,stroke:#8b949e,color:#111111
    style ios fill:#f6f8fa,stroke:#8b949e,color:#111111
    linkStyle default stroke:#1f6feb,stroke-width:2.5px
```

Only four things differ between the phones, and each has a small piece of code per phone:

| Job | Android | iPhone |
|---|---|---|
| Save people, flights and what has been sent | A file, `state.json`, in the app's private storage | The app's saved settings (`NSUserDefaults`) |
| Open the messaging app with the text and people filled in | An `smsto:` request with the text attached | An `sms:` link |
| Choose a person from contacts | Android's contact chooser | iPhone's contact chooser |
| Show times as 2:30 PM or 14:30 | The phone's time setting | The phone's time setting |

Neither chooser gives the app access to the contact list: the phone hands back only the number
that was tapped, so the app asks for no permissions.

The iPhone pieces have been written but not yet built or run.

## The journey of one flight

Green rounded boxes are texts. Each one can be switched off in Settings, and nothing is sent
without a tap.

```mermaid
%%{init: {"theme": "base", "themeVariables": {"primaryColor": "#eaf2ff", "primaryTextColor": "#111111", "primaryBorderColor": "#1f6feb", "lineColor": "#1f6feb", "textColor": "#111111", "edgeLabelBackground": "#ffffff", "clusterBkg": "#f6f8fa", "clusterBorder": "#8b949e"}}}%%
flowchart TD
    add["Add flight<br/>number, date, optional airport code"] --> listed{"Listed by AirLabs yet?<br/>about 10 hours ahead"}
    listed -- "No" --> saved["Saved for later<br/>looked up again when the app is opened"]
    saved --> listed
    listed -- "Yes" --> wait["Flight details wait until<br/>2 hours before departure"]
    wait --> details(["Text: Flight details<br/>ready from then on"])
    details --> before

    subgraph before["Before departure"]
        direction LR
        delay(["Text: Delay<br/>15 minutes or more"])
        gate(["Text: Gate<br/>assigned or changed"])
        atGate(["Text: At the gate<br/>when you get there"])
        boarded(["Text: Boarded<br/>when you are on board"])
    end

    before --> cancelled{"Cancelled?"}
    cancelled -- "Yes" --> cancelText(["Text: Cancelled"])
    cancelText --> done
    cancelled -- "No" --> departed(["Text: Departed<br/>once AirLabs reports the departure"])
    departed --> air["In the air"]
    air --> landed(["Text: Landed<br/>once AirLabs reports the landing"])
    landed --> left(["Text: Left the airport<br/>when you are on your way"])
    left --> done["Flight finished<br/>card greyed out"]

    classDef text fill:#e6f6ea,stroke:#2f9e44,color:#111111,stroke-width:2px
    classDef ask fill:#fff4d6,stroke:#b7791f,color:#111111,stroke-width:2px
    classDef default fill:#eaf2ff,stroke:#1f6feb,color:#111111,stroke-width:1.5px
    class details,delay,gate,atGate,boarded,cancelText,departed,landed,left text
    class listed,cancelled ask
    style before fill:#f6f8fa,stroke:#8b949e,color:#111111
    linkStyle default stroke:#1f6feb,stroke-width:2.5px
```

Under each flight is a line of dots for the journey, and a button for every text that is ready.
Each stage is in one of three states:

| Looks like | Meaning |
|---|---|
| Solid dot with a tick | Sent. |
| Ringed dot, and a button under "Tap to send:" | Its text is ready. Tap the button to send. |
| Plain dot | Not yet. It is shown so the traveller knows it is coming. |

The card also shows the flight's state in a coloured badge (On time, Delayed 40 min, Early, Left
the gate, In the air, Landed, Arrived or Cancelled), and the two airports like a boarding pass.
Actual times replace the planned ones as they become known, and a moved departure also shows
"was 2:30 PM".

Notes:

- The dots show only the six stages along the journey. "Delay", "Gate" and "Cancelled" appear only
  as buttons, and only when there is news.
- A delay or gate change is measured against what the family was last told, and can be offered
  again if the flight changes again. With "Flight details" switched off, it is measured against
  the schedule.
- A delay text names the gate, so a gate change at the same moment gets no text of its own.
- Sending "Boarded" also ticks off "At the gate", and sending "Landed" ticks off "Departed".
- A "Departed" that was never sent is dropped once the flight has landed: it is old news.
- A flight added while it is already in the air has that said in its "Flight details" text.
- "Flight details" is shown as coming later until 2 hours before departure, so it carries the
  times as they stand on the day, as in FlightLoop. A cancellation, or a flight already under way,
  is offered at once. The stage turns ready the next time the screen is refreshed after that.
- The app cannot tell when the traveller reaches the gate, boards or leaves the airport, so
  those three are ready whenever the traveller wants them. YogiFlight does not use location.
- AirLabs does not flag diversions, so there is no "diverted" text.

## Sending one text

```mermaid
%%{init: {"theme": "base", "themeVariables": {"primaryColor": "#eaf2ff", "primaryTextColor": "#111111", "primaryBorderColor": "#1f6feb", "lineColor": "#1f6feb", "textColor": "#111111", "edgeLabelBackground": "#ffffff"}}}%%
flowchart TD
    tap["Tap a filled-in stage"] --> anyone{"Anyone switched on<br/>in Settings?"}
    anyone -- "No" --> ask["Asks you to add people first"]
    anyone -- "Yes" --> show["Shows the text and how many people it goes to"]
    show --> open["Tap Open Messages"]
    open --> messages["Your messaging app opens<br/>with the text and people filled in"]
    messages --> send(["You tap Send there"])
    send --> back["Return to YogiFlight"]
    back --> sent{"Did you send it?"}
    sent -- "Yes, mark as sent" --> tick["Stage turns grey with a tick"]
    sent -- "Not yet" --> ready["Stage stays ready"]

    classDef text fill:#e6f6ea,stroke:#2f9e44,color:#111111,stroke-width:2px
    classDef ask fill:#fff4d6,stroke:#b7791f,color:#111111,stroke-width:2px
    classDef default fill:#eaf2ff,stroke:#1f6feb,color:#111111,stroke-width:1.5px
    class send text
    class anyone,sent ask
    linkStyle default stroke:#1f6feb,stroke-width:2.5px
```

The app cannot see whether a text was really sent, because the sending happens in another app.
That is why it asks. What has been ticked off is saved with the flight, so it is remembered
after the app is closed.

With two or more people, the messaging app decides whether they get one group conversation or
separate texts. YogiFlight only hands over the list of numbers.

## When a flight is checked

Every check uses one request from the monthly AirLabs quota.

| When | What happens |
|---|---|
| The app is opened or brought back to the front | Every flight that can still change is checked, at most once a minute |
| Refresh is tapped | Checked straight away |
| The flight has landed or been cancelled | Not checked again |
| The app is closed or in the background | Nothing. There are no reminders |

A flight added before AirLabs lists it is saved by its number and date, and looked up on each
check until it is found.

## How it differs from FlightLoop

| | FlightLoop | YogiFlight |
|---|---|---|
| Phones | Android | Android and iPhone |
| Sending | By itself, in the background | You tap Send for each text |
| Permissions | SMS, location, notifications | None |
| Checks the flight | On a timer, even when closed | Only while the app is open |
| "At the airport" and "Left the airport" | From the phone's location | "Left the airport" by tap; no "At the airport" |
| Group text | Built by the app as an MMS | Left to the messaging app |

The rules and wording were carried over from FlightLoop's code, so the two apps describe a
flight the same way. The one difference is the end of the first text: FlightLoop's says
"FlightLoop will text updates." and YogiFlight's says "Updates to follow."

## The look

The colours are one fixed brown set, the same on every phone, with a darker version for phones
in dark mode. One light brown page colour fills the main page, Settings and the opening screen,
right to the edges of the screen. A flight's card is the same colour with a thin outline. The app
starts with the opening screen, which shows the Aviamitech logo for three seconds or until
tapped. The icon is the dog from the Aviamitech logo. The look follows FlightLoop's, in brown
instead of blue.

## Where the code lives

Paths under `shared/src/` are relative to `commonMain/kotlin/com/aviamitech/yogiflight/` unless
they name another folder.

| Part | File | Role |
|---|---|---|
| Stage rules | `logic/Stages.kt` | Which stages to show under a flight, and their state |
| Card summary | `logic/FlightSummary.kt` | The status badge, delay measure, and actual or planned times |
| Airline list | `logic/Airlines.kt` | The airlines in the Add flight drop-down, and how an airline and a number make a flight number |
| Wording | `logic/Messages.kt` | The text of every message, and time formatting |
| Finding a flight | `logic/FlightMatcher.kt` | Picks the flights for a number and date |
| Flight data | `api/AirLabs.kt` | AirLabs requests and JSON parsing |
| Data shapes | `model/Models.kt` | Flight, person, what has been sent, saved state |
| App model | `AppModel.kt` | Holds the state, saves it, runs lookups and checks |
| Start of the app | `App.kt` | Chooses between opening screen, main page and Settings |
| Main page | `ui/HomeScreen.kt` | The flight card (badge, route, dots, buttons), and the send and add-flight dialogs |
| Settings | `ui/SettingsScreen.kt` | People, the "What to text" switches, About |
| Opening screen | `ui/SplashScreen.kt` | The logo screen shown at start |
| Colours and fixed wording | `ui/Theme.kt` | The brown colour set, the page colour and the credit lines |
| Per-phone jobs | `Platform.kt`, `ContactPicker.kt` | What each phone must supply |
| Android glue | `androidMain/.../AndroidPlatform.kt`, `ContactPicker.android.kt` | Android's way of doing those jobs |
| iPhone glue | `iosMain/.../IosPlatform.kt`, `ContactPicker.ios.kt`, `MainViewController.kt` | iPhone's way of doing those jobs |
| Tests | `commonTest/` | Check the wording, stage rules and flight lookup |
| Build settings | `shared/build.gradle.kts` | Targets, libraries, and building in the AirLabs key and version |
