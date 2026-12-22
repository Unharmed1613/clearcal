# Sync conflicts: the server wins, but an edit beats a delete

When an event was changed on the phone and on the server since the last sync, clearcal takes the server's version and posts a notification with "use my version" (Timo, 22.12.2026). When one side deleted the event and the other changed it, the change survives, whichever side it came from. The two rules look inconsistent on purpose: an event too many is quickly deleted, while a vanished one is often noticed only after it was missed.

## Considered options

- Keep both versions as separate events: loses nothing, but leaves duplicates for the user to clean up.
- Latest change wins: silently drops the other change and depends on correct clocks.

## Consequences

- The replaced phone version has to be kept until the user decides, outside CalendarContract.
