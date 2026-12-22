# Birthdays are written as a local calendar, and clearcal reminds of them itself

clearcal reads birthdays from the contacts and writes them into a local calendar on the phone, so that clearlauncher, widgets and other calendar apps see them (Timo, 2026-12-22). They are not written to an online calendar. Each birthday is one all-day event per year, not a series, because the title carries the age.

The events carry no calendar reminder. clearcal sets its own alarm and shows the notification (Timo, 2026-12-22). With a reminder on the event, every installed calendar app could announce the same birthday.

## Consequences

- clearcal has to set its alarm again after a restart, an update and a change of time or time zone.
- The alarm is inexact, so no exact alarm permission is needed. A reminder may come some minutes late.
- Reminders are computed from the written events, not from the contacts. They keep working when contact access is taken away.
- Apps with calendar access can read names and ages.
- A local calendar stays on the phone when clearcal is uninstalled. Turning birthdays off in clearcal removes it.
