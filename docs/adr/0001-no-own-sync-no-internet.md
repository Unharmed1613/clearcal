# No sync of our own, no internet permission

Superseded in part by ADR 0005 (own CalDAV sync, INTERNET permission). Reading the calendars Android already holds still applies.

clearcal reads and writes only the calendars Android already holds (CalendarContract): Google through the Google account, CalDAV servers such as Nextcloud through DAVx⁵, and a local calendar for "no account". It has no sync of its own and does not request the INTERNET permission. Android already offers every sync choice the owner wants. A sync of our own would bring sign-in, stored passwords, conflict handling and background work, and it would delay the first release a great deal. "No internet" is also a promise of the clear apps.

## Consequences

- Events in the local calendar have no copy anywhere. A daily ICS backup into a folder the user picks is therefore part of the MVP.
- Features that need a server (invitations by link) must work without clearcal itself going online (see ADR 0004).
