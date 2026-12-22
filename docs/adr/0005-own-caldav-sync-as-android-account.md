# Own CalDAV sync as an Android account

Supersedes ADR 0001 where that ADR rules out a sync of our own and the INTERNET permission.

clearcal brings its own CalDAV sync, so the owner can use the calendar of their mail provider (for example Hetzner, Nextcloud, mailbox.org) without installing DAVx⁵. clearcal registers its own Android account type with a sync adapter and writes the synced calendars into CalendarContract, the same way DAVx⁵ does. That way widgets, other calendar apps, clearlauncher and system reminders see these calendars too, not only clearcal. Google through the Google account and the local calendar stay as in ADR 0001, and DAVx⁵ stays a supported option: calendars set up through DAVx⁵ (or any other sync app) show up in clearcal as before. The sync is part of the MVP (Timo, 21.12.2026).

## Consequences

- clearcal requests the INTERNET permission. Only the sync goes online, and only to the server the user entered. No analytics, no server of our own. The promise "no internet access" is replaced by "online only to your own calendar server".
- Sign-in asks for server address, user name and password. The server address is found through `/.well-known/caldav` where possible, but not for every provider: Hetzner documents no discovery, so its address is built in (DAVx⁵ lists `https://webmail.your-server.de/rpc.php/`). Credentials live in Android's AccountManager, never in logs or backups.
- The sync runs in the background (sync adapter, periodic and on change) and needs a conflict rule. The rule is in ADR 0006.
- DAVx⁵ is GPL-3 and cannot be copied into clearcal, whose licence is source-available, not open source. Only libraries whose licence allows this are used, checked before use (candidates: dav4jvm, ical4j).
- Tasks (VTODO) are not synced by clearcal. Whether cleartasks gets a sync of its own is decided there (see ADR 0003).
- Development and tests run against a local CalDAV server (for example Radicale in a container). Tests against Hetzner stay few and spaced out, because too many requests get the shared IP blocked.
- The MVP becomes considerably larger.
