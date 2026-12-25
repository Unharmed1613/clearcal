# Resetting a synced series makes a new one

When the time or the rule of a whole series changes, occurrences that were changed or deleted on their own are reset. In a calendar with an account clearcal then writes a new series and deletes the old one.

Measured on 2026-12-24 with a Google calendar: when the exceptions are deleted and the series is updated, Google takes each deleted exception as a canceled date. All dates were there after the upload, and those at the same time of day were gone after a later sync. With a new series all dates stayed, also on Google's website.

## Consequences

- The series gets a new id at the server, like after a change of the calendar.
- A new series would lose guests and extra dates. Such a series is only updated in place, and only when its time of day changes. Otherwise clearcal does not save the change.
- Local calendars and series without exceptions are still updated in place.
