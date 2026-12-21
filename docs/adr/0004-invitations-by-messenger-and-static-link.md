# Invitations go through messengers and a static link page, not email

Calendar invitations by email often never arrive (iCloud diverts them to an unused account on the recipient's side, Outlook filters them as spam), and an app on the sender's phone cannot fix that. Google's "invite by link" works but needs a server to store responses, which clearcal does not have (ADR 0001). clearcal will instead share an event through any messenger as text plus an ICS file and a link to a static page on clearapps.eu. The event data sits after the `#` in the link, so it never reaches the server. The page shows the event, offers "add to calendar" and has yes / maybe / no buttons that open a ready-made reply to the organiser. Guests need no account and no app. The organiser takes the reply into clearcal. Comes after the MVP.

## Considered options

- Attendees through Google or CalDAV scheduling (the server sends emails): inherits the delivery problems above. Still to be tested whether Google sends invitations when another app adds attendees.
- A clearapps server that stores responses: breaks "no account, data on the device" and adds load on the shared hosting.
