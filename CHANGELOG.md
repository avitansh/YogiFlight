# Changelog

What changed in each version of YogiFlight, newest first. The version on a phone is shown in
Settings, under About.

YogiFlight is up to date with FlightLoop 0.5.1 (as of YogiFlight 0.8.0).

## 0.8.0 (17 December 2026)

Brings over what FlightLoop 0.5.0 and 0.5.1 changed, as far as it applies to an app where you tap
to send. The rest of 0.5.1 (one text when already at the airport, connections waiting for the first
flight to land, faster landing checks, shorter group-text timeout) is about FlightLoop sending
texts by itself in the background, which YogiFlight does not do.

- "Flight details" is now shown as coming later until about 2 hours before departure, so the text
  carries the times as they stand on the day. A cancelled flight, or one already under way, can be
  texted at once. The switch in Settings is now "Flight details, 2 hours before departure".

## 0.7.2 (16 December 2026)

- "From calendar" and "Add flight" now sit side by side, in the same colour.

## 0.7.1 (16 December 2026)

- A "From calendar" button sits next to "Add flight" on the main page. It opens the list of calendar
  flights straight away; tapping one goes on to Add flight with everything filled in.

## 0.7.0 (16 December 2026)

- "Find in my calendar" in Add flight lists the flights in the phone's calendar that are not added
  yet, such as the "Flight to Denver (UA 486)" events Gmail adds from booking emails. Tapping one
  fills in the airline, number, airport and date and looks the flight up. It asks for the
  Calendar permission the first time, and only reads events whose title starts "Flight to".
  Android only for now: on iPhone the button says the calendar is not available.

## 0.6.0 (15 December 2026)

- Each flight's card shows a short greeting: "Have a safe trip!" once the flight is added, "Have a
  safe flight!" after it departs, and "Welcome to <city>! Hope you enjoyed the trip." after it
  lands. The greetings are shown in the app only; nothing is sent for them.
- The note at the bottom of the main page is gone (it is still under About in Settings), and the
  "Add flight" button now sits in the bottom right corner with more room for the flights above it.
- The airline list starts with the most used airlines: United, American, Delta and Southwest.
  They are still under United States too.

## 0.5.0 (14 December 2026)

- Add flight now has an Airline drop-down, as in FlightLoop, so only the number has to be typed:
  pick Delta, type 1006, and it looks up DL1006. The list opens by country (United States, India
  and Other countries); "Other airline" is first, for any airline not on it, and there the full
  number is typed as before. The airline last used is chosen again the next time.

## 0.4.1 (14 December 2026)

- The opening screen shows the version number at the bottom.

## 0.4.0 (14 December 2026)

A new look for the main page, matching FlightLoop 0.2.0, in brown.

- The opening screen now shows the Aviamitech logo.
- One light brown page colour for the main page, Settings and the opening screen, running to the
  edges of the screen.
- The flight card is laid out like a boarding pass: the two airports with their times and gates,
  and a coloured badge for the flight's state (On time, Delayed, In the air, Landed and so on).
- A line of dots replaces the row of stage chips. Each text that is ready has a button under
  "Tap to send:".

## 0.3.1 (11 December 2026)

- The app icon is the dog from the Aviamitech logo instead of the template's robot.
- Added the design document, `docs/DESIGN.md`.

## 0.3.0 (11 December 2026)

- A light brown opening screen with the line "This app is designed and developed by Yogi and team
  and published by Aviamitech."
- The main page and Settings use a brown colour set.

## 0.2.0 (11 December 2026)

- Choose people from the phone's contacts, without any permission.
- A "What to text" list in Settings, with a switch for each kind of text.

## 0.1.0 (11 December 2026)

First version, for Android and iPhone from one code base. The iPhone version has not been built
yet.

- Follows a flight using AirLabs and prepares a text for each stage; you tap to send it from your
  own messaging app.
- Stages for flight details, delays, gate changes, cancellations, at the gate, boarded, departed,
  landed and left the airport.
- People are typed in, and each can be switched off without being deleted.
