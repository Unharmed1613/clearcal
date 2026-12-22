# clearcal

A plain Android calendar that shows events clearly and creates new ones fast. It works on the calendars set up on the phone and can sync a CalDAV calendar itself; it goes online only to that server.

## Calendars

**Phone calendar**:
A calendar that Android holds, whoever syncs it (Google account, DAVx⁵, another sync app, or clearcal's own **CalDAV account**). clearcal reads and writes every one of them.
_Avoid_: account calendar, system calendar

**CalDAV account**:
clearcal's own Android account for one CalDAV server (for example the user's mail provider). clearcal syncs its calendars into **Phone calendars**, so other apps see them too.
_Avoid_: sync account, server account, DAV account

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
A **Local calendar** that clearcal fills with the birthdays read from the phone's contacts. clearcal reminds of them itself; its **Events** carry no **Reminder**.

**Default calendar**:
The one **Phone calendar** the user picked for new **Events**. Each **Event** can still go to another.
_Avoid_: standard calendar, main calendar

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

## Sync

**Conflict**:
An **Event** in a **CalDAV account** that changed on the phone and on the server since the last sync. A change on one side and a deletion on the other is not a **Conflict**: the change stands.
_Avoid_: collision, merge

## Data

**Backup**:
The ICS files clearcal writes every day into a folder the user picked, one per **Phone calendar** except the **Holiday calendar** and the **Birthday calendar**, keeping the last three of each.
_Avoid_: export (an export is a one-off the user triggers)

## Later

**Leave reminder**:
A notification clearcal shows itself shortly before the user has to leave for an **Event** with a location, timed by the **Travel time**. It is not a **Reminder** and is never written to the **Event**.
_Avoid_: departure alarm, travel reminder

**Travel time**:
The estimated drive to an **Event**'s location, from **Home** or from the current location. Shown in clearcal only, never written to the **Event**.
_Avoid_: commute, ETA

**Home**:
The address the user entered as the usual start for **Travel time**. It stays on the phone, apart from being sent to the routing service as a start.
_Avoid_: base, default location

**Task**:
A to-do with a due date from cleartasks or another task app, shown next to **Events**. It is never an **Event**.
_Avoid_: todo, Aufgabe (in code)

**Invitation**:
An **Event** shared with guests through a messenger, as an ICS file plus a link to a static page.
_Avoid_: invite email, meeting request

**Response**:
A guest's yes, maybe or no to an **Invitation**, which comes back as a message and is taken into clearcal.
_Avoid_: RSVP, reply
