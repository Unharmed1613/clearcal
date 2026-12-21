# clearcal

A plain Android calendar that shows events clearly and creates new ones fast. It works only on the calendars already set up on the phone and never goes online.

## Calendars

**Phone calendar**:
A calendar that Android already holds, whoever syncs it (Google account, DAVx⁵, another sync app). clearcal reads and writes it but never syncs it itself.
_Avoid_: account calendar, system calendar

**Local calendar**:
A **Phone calendar** that lives only on the device, with no account and no sync. This is the "without account" choice.
_Avoid_: offline calendar, device calendar

**Holiday calendar**:
A **Local calendar** that clearcal fills with the public holidays of one country and region, computed from fixed rules.
_Avoid_: feiertage list

**School holiday calendar**:
A **Local calendar** that clearcal fills with school holidays from data shipped in the app.
_Avoid_: vacation calendar, Ferien

**Birthday calendar**:
The birthdays read from the phone's contacts, shown like a calendar.

## Events

**Event**:
One entry in a calendar with a start, an end or all-day flag, and a title.
_Avoid_: appointment, Termin (in code), entry

**Series**:
An **Event** that repeats by a rule. A **Series** has many **Occurrences**.
_Avoid_: recurring event, Serientermin

**Occurrence**:
One dated appearance of an **Event** or of a **Series** in a view.
_Avoid_: instance

**Reminder**:
A notification an **Event** asks for at a set time before it starts. An **Event** can have several.
_Avoid_: alarm, alert

**Quick entry**:
Typing one line of text ("Zahnarzt Dienstag 15 Uhr") that clearcal turns into an **Event**.
_Avoid_: natural language input, smart add, Texterkennung (in code)

## Views

**Agenda**:
A continuous list of upcoming **Occurrences**, grouped by day.
_Avoid_: list view, schedule

## Data

**Backup**:
The ICS file clearcal writes every day into a folder the user picked, keeping the last three.
_Avoid_: export (an export is a one-off the user triggers)

## Later

**Task**:
A to-do with a due date from cleartasks or another task app, shown next to **Events**. It is never an **Event**.
_Avoid_: todo, Aufgabe (in code)

**Invitation**:
An **Event** shared with guests through a messenger, as an ICS file plus a link to a static page.
_Avoid_: invite email, meeting request

**Response**:
A guest's yes, maybe or no to an **Invitation**, which comes back as a message and is taken into clearcal.
_Avoid_: RSVP, reply
