# CalDAV without valid encryption is allowed after a warning

clearcal connects to a CalDAV server without valid HTTPS once the user has accepted a clear warning (Timo, 22.12.2026). This is for servers in a home network, such as Nextcloud without a public certificate. The recommendation was HTTPS only, because without it the password can be read on the network. The app therefore has to permit cleartext traffic in its manifest, and its own code guards it.

## Consequences

- `http://` is used only when the user typed it. clearcal never falls back to it, including on redirects.
- A self-signed certificate is pinned by its fingerprint after the user confirms it. If it changes, sync stops and asks again.
- No credentials are sent before the confirmation, and the account stays marked as not encrypted.
