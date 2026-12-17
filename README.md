# YogiFlight

A cross-platform (Android and iPhone) companion to FlightLoop. It follows a flight and prepares
text updates for your family; you tap Send for each one. iPhone does not let an app send texts by
itself, so this version works the same way on both phones.

Status: the Android app works (tested in the Android emulator and on a Samsung phone). The iPhone
app shares the same screens and rules, but has not been built or run yet; see
[Build for iPhone](#build-for-iphone-on-a-mac). Expect a few errors to fix on its first build.

## How it works

1. In Settings, add the people who should get the texts: choose them from your contacts or type
   a name and number. Each person has a switch to leave them out for a while.
2. Add a flight: choose the airline from the list and type just the number (Delta and 1006 looks
   up DL1006), or choose "Other airline" and type the full number. The list starts with United,
   American, Delta and Southwest, then opens by country. Choose the date too. Or tap "From
   calendar" on the main page (or "Find in my calendar" inside Add flight) to pick from the flights
   in the phone's calendar (Gmail adds them from booking emails as
   "Flight to Denver (UA 486)"); the first time, allow the Calendar permission. Android only for now.
3. The flight card shows the flight like a boarding pass: the two airports with their times and
   gates, a badge (On time, Delayed, In the air, Landed and so on), a greeting ("Have a safe trip!",
   then "Have a safe flight!" after departure and a welcome after landing; shown in the app only),
   and a line of dots for the
   stages: Flight, At gate, Boarded, Departed, Landed, Left airport. A solid dot with a tick is
   sent, a ringed dot is ready to send, and a plain dot comes later.
4. Tap a button under "Tap to send:". YogiFlight shows the text, then opens your messaging app with
   the text and the people filled in. You tap Send there.
5. Back in YogiFlight, confirm that you sent it and the stage is ticked off.

Under "What to text" in Settings, each kind of text has a switch: flight details, delays, gate
changes, cancellations, at the gate, boarded, departed, landed and left the airport. A kind that
is switched off is no longer offered under a flight. The flight details are offered about 2 hours
before departure (at once for a cancelled flight or one already under way).

Flight details refresh when you open the app or tap Refresh. Nothing runs in the background, and
the app never asks you to allow anything (no SMS, location or contacts access). The app opens on
a short screen with the Aviamitech logo (about three seconds, or tap to skip). The main page,
Settings and that screen share one light brown colour.

What changed in each version is listed in [CHANGELOG.md](CHANGELOG.md). The version number is set
in two files that must be changed together: `appVersion` in `shared/build.gradle.kts` (shown in
About) and `versionName` and `versionCode` in `androidApp/build.gradle.kts`.

The app is built with Kotlin Multiplatform and Compose Multiplatform. [docs/DESIGN.md](docs/DESIGN.md)
describes the framework, has flow charts of how a flight and a text move through the app, and
lists where each part of the code lives.

## Layout

| Folder | Contents |
|---|---|
| `shared/` | Code used by both phones: screens, flight rules, text wording. |
| `androidApp/` | The Android app, a thin wrapper around `shared/`. |
| `iosApp/` | The iPhone app (an Xcode project), a thin wrapper around `shared/`. |
| `docs/` | The design document. |

## Build for Android

On Windows, macOS or Linux. Requires JDK 17 or newer and the Android SDK. Create
`local.properties` in this folder with two lines (the file is not shared or committed):

```
sdk.dir=<path to the Android SDK>
AIRLABS_API_KEY=<your AirLabs key>
```

Without the key the app builds, but cannot look up flights.

```
gradlew.bat :androidApp:assembleDebug    # build the Android app
gradlew.bat :shared:jvmTest              # run the shared tests
```

To build a signed copy for installing on phones, also add `RELEASE_STORE_PASSWORD=<password>` to
`local.properties` and keep the signing key file `aviamitech-release.jks` in this folder (it is
the same key as FlightLoop's and is not committed). Then:

```
gradlew.bat :androidApp:assembleRelease  # androidApp/build/outputs/apk/release/androidApp-release.apk
```

Raise `versionCode` by one for every release (a phone refuses an update whose `versionCode` is
not higher), set the version in both files named under "How it works" above, and add the change
to [CHANGELOG.md](CHANGELOG.md).

## Load it onto an Android phone

Either over a USB cable from the PC, or by sending the APK file to the phone.

### Over USB

1. On the phone, turn on Developer options (Settings, About phone, Software information, then tap
   "Build number" seven times). In Developer options, turn on **USB debugging**. On Samsung
   phones, also turn off Auto Blocker (Settings, Security and privacy), which blocks USB
   debugging.
2. Connect the phone, unlock it, and choose **File transfer** in the USB notification. Accept
   "Allow USB debugging?" and tick "Always allow".
3. In a terminal, from the project folder, check that the phone is listed, then install:

```
%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe devices
%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe install -r androidApp\build\outputs\apk\release\androidApp-release.apk
```

`-r` replaces the installed copy and keeps its people and flights. If `devices` shows nothing,
unplug and reconnect, try another USB port or cable (some cables only charge), and check the two
phone settings above. If the install says the signatures do not match, the phone has a build
signed with a different key (for example a debug build): uninstall YogiFlight on the phone first,
which loses its saved data.

### By file

Send `androidApp-release.apk` to the phone (Dropbox, email, a cable copy) and open it there.
Allow installs from that source when asked. An APK installed this way is updated the same way, as
long as it is signed with the same key.

## Build for iPhone (on a Mac)

The iPhone app can only be built on a Mac. It uses this same folder; nothing is rewritten.

What you need:

- A Mac with Xcode, and an iPhone on iOS 15.3 or later with its cable.
- An Apple ID. A free one works, with the limit described under step 7.
- This folder and your AirLabs key. The Android SDK, the signing key file and its password are
  not needed on the Mac.

### 1. Install Xcode and Java (once)

1. Install **Xcode** from the App Store. It is a large download. Open it once, accept the
   licence, and let it install the iOS parts it offers.
2. Install **Java**: download "Temurin 21 (LTS)" for macOS from https://adoptium.net and run the
   installer. Xcode uses it to build the shared code.

### 2. Put this folder on the Mac

Open the **Terminal** app and run this line. It downloads the project into a `YogiFlight` folder
in your home folder, next to Documents and Downloads:

```
git clone https://github.com/avitansh/YogiFlight.git ~/YogiFlight
```

If the Mac offers to install "command line developer tools", accept, wait for it to finish and
run the line again.

To fetch later changes, run `cd ~/YogiFlight` and then `git pull`.

Do not copy the folder straight from the Windows PC instead: the build script is saved there in
Windows form, which a Mac cannot run, and `local.properties` points at a Windows folder.

### 3. Prepare the folder (once)

In Terminal, run these three lines, putting your own AirLabs key in the last one:

```
cd ~/YogiFlight
chmod +x gradlew
echo "AIRLABS_API_KEY=your-key-here" > local.properties
```

The key is not on GitHub, so the last line creates the file that holds it. That file stays on
the Mac and is never uploaded.

### 4. Open the project

In Finder, open `YogiFlight/iosApp` and double-click `iosApp.xcodeproj`. It opens in Xcode.

### 5. Choose your Apple ID for signing (once)

1. In Xcode's left-hand list, click the blue **iosApp** at the very top.
2. In the middle, under TARGETS, click **iosApp**, then the **Signing & Capabilities** tab.
3. Leave "Automatically manage signing" ticked. Under **Team**, choose "Add an Account...",
   sign in with your Apple ID, then pick your name (it says "Personal Team").

### 6. Try it in the simulator (Macs with an Apple chip only)

In the bar at the top of Xcode, choose an iPhone simulator, such as "iPhone 16", and press the
Run button (the triangle). The first build downloads a lot and can take 10 to 20 minutes; later
builds take a minute or two.

The simulator shows the screens and looks up flights, but it has no Messages app, so sending can
only be tried on a real iPhone. On an older Mac with an Intel chip, skip this step: this project
is set up for real iPhones and for the simulator on Apple-chip Macs. To see which Mac you have,
choose About This Mac from the Apple menu.

### 7. Install on the iPhone

1. Connect the iPhone by cable, unlock it and tap **Trust** when it asks.
2. On the iPhone, turn on Settings > Privacy & Security > **Developer Mode**. The phone restarts.
3. In the bar at the top of Xcode, choose your iPhone instead of a simulator and press Run.
4. The first time, the app installs but will not open. On the iPhone, go to Settings > General >
   **VPN & Device Management**, tap your Apple ID and tap **Trust**. Then open YogiFlight.

With a free Apple ID the app stops opening after 7 days. Connect the iPhone and press Run again
to renew it; your people and flights are kept. A paid Apple Developer membership (99 US dollars
a year) extends that to a year.

### If something goes wrong

| Message | What to do |
|---|---|
| `./gradlew: Permission denied` | Run the `chmod +x gradlew` line from step 3. |
| `Unable to locate a Java Runtime` | Install Java (step 1), then quit and reopen Xcode. |
| "Failed to register bundle identifier" | Someone else uses that name. In `iosApp/Configuration/Config.xcconfig`, change `BUNDLE_ID` to something of your own, such as `com.aviamitech.yogiflight.vijay`. |
| Xcode says the iPhone's iOS version is not supported | Update Xcode from the App Store (it may need a macOS update first). |
| The app says it has no AirLabs API key | `local.properties` is missing or misspelt. Redo the last line of step 3, then Run again. |
| Red errors that mention a `.kt` file | The iPhone code has not been compiled before, so some are expected. Copy the error text; it says exactly what to fix. |

After code changes are pushed to GitHub from the Windows PC, run `git pull` in `~/YogiFlight` on
the Mac and press Run.

## Credits

Started from JetBrains' [KMP App Template](https://github.com/Kotlin/KMP-App-Template)
(Apache License 2.0; see `LICENSE`).
