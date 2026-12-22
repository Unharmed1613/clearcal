# Travel time comes from an online routing service, only after opt-in

Extends ADR 0005, which let only the sync go online.

clearcal will remind the user when to leave for an event with a location. That needs a travel time, and so an online routing service that learns start and destination. Timo accepts this for convenience as long as it is off by default and explained during setup (2026-12-22). The start is the home address the user enters, or, as a second opt-in, the current approximate location. The promise becomes: online only to your own calendar server, and to the routing service if you turn travel time on.

## Considered options

- The user types a travel time per place: no service needed, but not automatic.
- Home address only: no location permission, but wrong when the user is elsewhere.
- Public OSRM and Nominatim servers: not meant for a published app.

## Consequences

- Only the location of the event and the start are sent, never title, description or guests.
- The provider is Geoapify's free plan (Timo, 2026-12-22). TomTom and Mapbox forbid storing travel times, HERE needs a payment card and written permission. Geoapify has no live traffic, so a configurable margin is added.
- The free quota is shared by all users of the app and can run out. clearcal then estimates from the straight-line distance and says so. The provider sits behind an interface so it can be replaced, also by a server of our own.
- Background location needs Google Play's approval, which may be refused. It ships separately, after the home address version.
- The feature comes after 1.0; version 1.0 keeps the promise of ADR 0005.
