# clearcal 1.0 – Hauptbauplan

> **For agentic workers:** This is the master plan for the whole MVP. Do not build sections 2 to 5 from it directly: write the detailed plan of a section with superpowers:writing-plans first, right before building it, against the code that exists by then. Then use superpowers:executing-plans or superpowers:subagent-driven-development.

**Goal:** clearcal 1.0: ein schlichter Android-Kalender mit vier Ansichten, schneller Eingabe, Erinnerungen, eigenem CalDAV-Sync, Feiertagen, Geburtstagen, ICS-Sicherung, Suche und Widget.

**Architecture:** Termine liegen nur im Kalenderspeicher von Android (`CalendarContract`). `core/` ist reines Kotlin ohne Android und rechnet; `data/` liest und schreibt; `ui/` zeigt an. Sync, Sicherung, Feiertage und Geburtstage schreiben in denselben Kalenderspeicher und kennen die Oberfläche nicht.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, DataStore, `java.time`; ab Abschnitt 3 WorkManager und ical4j, ab Abschnitt 4 Room und OkHttp, in Abschnitt 5 Glance. Versionen aus den Schwester-Apps.

**Spec:** `docs/superpowers/specs/2026-12-22-mvp-design.md` und `2026-12-22-geburtstage-design.md`, dazu ADR 0001 bis 0008

**Status:** freigegeben von Timo am 22.12.2026, samt der Vorschläge darin. Gebaut wird erst auf Timos Ansage.

## Reihenfolge und Stand

| Abschnitt | Danach kann man … | Einzelplan | Stand |
| --- | --- | --- | --- |
| 1 Ansichten | alle Termine des Handys sehen | [`abschnitt-1-ansichten`](2026-12-22-abschnitt-1-ansichten.md) | gebaut am 23.12.2026 |
| 2 Termine | anlegen, ändern, erinnert werden: im Alltag mit Google und DAVx⁵ nutzbar | [`abschnitt-2-termine`](2026-12-23-abschnitt-2-termine.md) | gebaut am 23.12.2026, mit Google geprüft am 25.12.2026; offen: Erinnerung nach einem Neustart |
| 3 Eigene Kalender | ohne Konto arbeiten, Feiertage und Geburtstage sehen, sichern | [`abschnitt-3-eigene-kalender`](2026-12-23-abschnitt-3-eigene-kalender.md), danach Geburtstage: [`geburtstage`](2026-12-22-geburtstage.md) | Plan freigegeben am 24.12.2026, noch nicht gebaut; Geburtstage freigegeben |
| 4 CalDAV-Sync | das Hetzner-Postfach direkt verbinden | entsteht vor dem Bau | hier festgelegt |
| 5 Abschluss | suchen, Widget nutzen, geführt starten | entsteht vor dem Bau | hier festgelegt |
| Veröffentlichung | 1.0 aus dem Play Store laden | Checkliste unten | hier festgelegt |

**Warum nicht jetzt schon alle Einzelpläne?** Jeder baut auf dem Code des vorigen Abschnitts auf. Heute geschrieben, nennten sie Namen und Dateien, die beim Bauen anders ausfallen. Dieser Plan legt fest, was dazwischen gleich bleiben muss: Reihenfolge, Schnittstellen, Regeln, Prüfungen.

Die Reihenfolge ist fest. Abschnitt 4 braucht das Schreiben aus Abschnitt 2 und das ICS-Format aus Abschnitt 3.

## Ablauf je Abschnitt

1. Einzelplan schreiben, Timo gibt ihn frei.
2. Zweig `abschnitt-N` (Geburtstage: `geburtstage`). Zuerst die Nachweise des Abschnitts, denn sie können den Plan ändern.
3. Aufgabe für Aufgabe: Test schreiben, scheitern sehen, umsetzen, Test grün, Commit.
4. Unabhängige Prüfung des ganzen Zweigs, Abnahme im Emulator.
5. Unterlagen im Projektordner nachführen. Zusammenführen und Push nach Timos Ja.

## Global Constraints

- Es gelten die Vorgaben aus dem Plan für Abschnitt 1 zu Paket, Namen, Farben, Begriffen, Emulator und Testdaten.
- Texte Englisch und Deutsch, nie fest im Code. Layout mit start/end.
- Echte Kalender und Kontakte auf `emulator-5582` nie ändern oder löschen. Testtermine nur in eigenen Kalendern, die mit `clearcal-test` beginnen.
- Das Repo ist öffentlich: keine Passwörter, Mail-Adressen, echten Termine oder Screenshots damit.
- Kein Schreibzugriff ohne Test, der belegt, dass nichts anderes am Termin verändert wurde.
- Die Android-Sicherung nimmt nur Einstellungen mit, nie Passwörter, Konfliktfassungen oder Kalender-IDs. Jeder neue Speicher wird in den Sicherungsregeln eingetragen.
- Kein DAVx⁵-Code (GPL-3). Neue Bibliotheken nur nach Blick in die Lizenz.

Berechtigungen kommen erst mit dem Abschnitt, der sie braucht:

| Abschnitt | Neu im Manifest |
| --- | --- |
| 1 | `READ_CALENDAR` |
| 2 | `WRITE_CALENDAR`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED` |
| 3 | `READ_CONTACTS` |
| 4 | `INTERNET`, `ACCESS_NETWORK_STATE`, `READ_SYNC_SETTINGS`, `WRITE_SYNC_SETTINGS`, `READ_SYNC_STATS`, Rechte für das eigene Konto |
| 5 | keine |

Nie: `WRITE_CONTACTS`, genaue Wecker (die kommen erst mit der Losfahr-Erinnerung), Standort.

## Review Focus

Hier tut ein Fehler am meisten weh. Jede Zeile bekommt ihren Test in der genannten Aufgabe.

1. Der Server antwortet mit Fehler, leer oder abgeschnitten: clearcal hält das nicht für „alles gelöscht“ (4.4).
2. „Dieser und alle folgenden“ bei einer Serie: Vergangene Termine bleiben, wie sie waren (2.2).
3. Während das Formular offen ist, ändert der Sync denselben Termin: Beim Sichern geht keine der beiden Änderungen unbemerkt verloren (2.2).
4. Kalenderzugriff fehlt während der Sicherung: Gute alte Sicherungen werden nicht durch leere verdrängt (3.6).
5. Eine Erinnerung wird fällig, während das Handy schläft oder neu startet: Sie kommt, und nur einmal (2.6).

---

## Abschnitt 1: Kalender lesen und vier Ansichten

Vollständig im Einzelplan, 11 Aufgaben. Liefert, worauf alles Weitere baut: `Occurrence`, `Span`, `PhoneCalendar`, `CalendarSource`, `SettingsStore`, `CalendarViewModel`, `AppScreen`.

## Abschnitt 2: Termine ansehen, anlegen, ändern, erinnern

> Gebaut nach dem [Einzelplan](2026-12-23-abschnitt-2-termine.md). Wo die Schnittstellen unten davon abweichen, gilt der Code. Mit Google geprüft am 25.12.2026, siehe ADR 0011. Offen ist die Erinnerung nach einem Neustart.

**Zuerst nachweisen:**

- [x] Ein Empfänger für `CalendarContract.ACTION_EVENT_REMINDER` wird auch bei beendeter App und mit `dumpsys deviceidle force-idle` geweckt; Verspätung messen. Kommt er nicht oder mehr als eine Minute zu spät, mit Timo über eigene Wecker entscheiden, bevor 2.6 gebaut wird.
- [x] Ein in clearcal angelegter Termin kommt bei Google im Browser an (25.12.2026). Dafür braucht es einen eigenen, leeren Google-Testkalender von Timo.

### 2.1 Termin lesen und Detailansicht

**Files:** Create `core/EventDraft.kt`, `data/EventStore.kt`, `ui/EventScreen.kt`

```kotlin
data class EventDraft(val calendarId: Long, val title: String, val location: String, val description: String,
                      val span: Span, val zone: ZoneId, val rule: String?, val reminders: List<Int>, val color: Int?)  // minutes before
data class EventDetails(val eventId: Long, val occurrenceBegin: Instant, val draft: EventDraft,
                        val writable: Boolean, val isSeries: Boolean)
interface EventStore { suspend fun read(eventId: Long, occurrenceBegin: Instant): EventDetails? }
```

- [x] Antippen in allen Ansichten öffnet die Einzelheiten: Titel, Zeit, Wiederholung als Text, Ort, Beschreibung, Kalender, Erinnerungen.
- [x] Ort öffnet die Karten-App (`geo:0,0?q=…`), Links und Telefonnummern in der Beschreibung sind antippbar. Ohne passende App ein Hinweis, kein Absturz.
- [x] Ohne Schreibrecht fehlen Bearbeiten und Löschen.

### 2.2 Schreiben, Serien und Löschen

**Files:** Modify `data/EventStore.kt`; Create `core/SeriesEdit.kt`; Test `SeriesEditTest`, Gerätetest `EventStoreTest`

```kotlin
enum class SeriesScope { THIS, THIS_AND_FOLLOWING, ALL }
enum class SaveResult { SAVED, CHANGED_ELSEWHERE, GONE, NOT_WRITABLE }
// EventStore
suspend fun create(draft: EventDraft): Long
suspend fun update(original: EventDetails, changed: EventDraft, scope: SeriesScope): SaveResult
suspend fun delete(original: EventDetails, scope: SeriesScope): SaveResult
```

- [x] `update` schreibt nur geänderte Felder und liest den Termin direkt davor neu. Wurde dasselbe Feld anderswo geändert, kommt `CHANGED_ELSEWHERE`, und das Formular fragt.
- [x] Serien mit `DURATION` statt `DTEND`, ganztägig in UTC, einzelne Ausnahmen über `Events.CONTENT_EXCEPTION_URI`.
- [x] „Dieser und alle folgenden“: Die alte Serie endet mit `UNTIL` vor dem Schnitt, ab dort entsteht eine neue. Bei `COUNT` wird der Rest richtig aufgeteilt. Gehen dabei später einzeln geänderte Termine verloren, nennt die Rückfrage ihre Zahl.
- [x] Beim Wechsel in einen anderen Kalender erst anlegen, dann den alten löschen, nie umgekehrt.

Tests: `past occurrences stay after a split`, `split keeps the total count`, `split on the first occurrence changes the whole series`, `weekly series keeps its local time across the clock change`, `moving one occurrence leaves the others`, `a field changed elsewhere is reported`, `an unknown rule survives a title change`, `all-day event stays on its day in New York`.

### 2.3 Rückgängig nach dem Löschen

- [x] Der Termin verschwindet sofort aus den Ansichten, gelöscht wird erst nach 5 Sekunden. Endet die App vorher, bleibt er stehen.

Tests: `undo within five seconds writes nothing`, `deletes after five seconds`, `a second delete does not cancel the first`.

### 2.4 Texterkennung

**Files:** Create `core/QuickEntry.kt`; Test `QuickEntryTest`. Reine Regeln, Deutsch und Englisch, ohne Bibliothek; Muster aus cleartasks ansehen.

```kotlin
data class QuickEntry(val title: String, val day: LocalDate?, val start: LocalTime?, val end: LocalTime?, val marks: List<IntRange>)
fun parseQuickEntry(text: String, now: LocalDateTime): QuickEntry
```

Beispiele, alle mit jetzt = Dienstag, 22.12.2026, 14:00:

| Eingabe | Ergebnis |
| --- | --- |
| Zahnarzt Dienstag 15 Uhr | 29.12., 15:00 bis 16:00, Titel „Zahnarzt“ |
| Zahnarzt Freitag 15 Uhr | 25.12., 15:00 |
| Zahnarzt nächsten Freitag | 1.1.2027, ganztägig |
| Anruf 16 Uhr | heute, 16:00 |
| Anruf 9 Uhr | morgen, 9:00 |
| Meeting morgen 15 bis 17 Uhr | 23.12., 15:00 bis 17:00 |
| Lunch Friday 1pm | 25.12., 13:00 |
| Urlaub 3.2. | 3.2.2027, ganztägig |
| Sonntag kaufen (Markierung angetippt) | bleibt Titel, kein Datum |
| Raum 15 putzen | keine Uhrzeit |
| Party 23 bis 1 Uhr | heute 23:00 bis morgen 1:00 |

### 2.5 Formular und Plus-Knopf

**Files:** Create `ui/EventForm.kt`, `ui/EventFormViewModel.kt`

- [x] Die Titelzeile liest mit; von Hand geänderte Felder überschreibt sie nicht mehr. Ohne Erkennung: gewählter Tag, nächste volle Stunde, 1 Stunde.
- [x] Felder: ganztägig, Beginn, Ende, Kalender, Wiederholung (täglich, wöchentlich, monatlich, jährlich, mit Ende), Erinnerungen, Ort, Beschreibung, Farbe. Seltenes liegt unter „Mehr“. Eine Wiederholung, die das Formular nicht abbilden kann, steht dort als Text und bleibt erhalten.
- [x] Verschiebt man den Beginn, wandert das Ende mit. Ende vor Beginn lässt sich nicht sichern.
- [x] Verlassen mit Änderungen fragt nach; Drehen und kurzes Wegwechseln verlieren nichts.
- [x] Einstellungen: Standardkalender, Standard-Erinnerung getrennt für Termine mit Uhrzeit und ganztägige, ab Werk keine. Gibt es den Standardkalender nicht mehr, gilt der erste beschreibbare.
- [x] Farbe je Kalender: Bei fremden Konten merkt sich nur clearcal die Farbe, bei eigenen steht sie im Kalenderspeicher. **[Vorschlag]**

### 2.6 Erinnerungen

**Files:** Create `reminders/EventReminderReceiver.kt`, `core/DueReminders.kt`

- [x] Fällige Zeilen aus `CalendarContract.CalendarAlerts` lesen, eine Mitteilung je Termin, danach als gemeldet markieren. Antippen öffnet den Termin.
- [x] Nach Neustart und beim Öffnen Verpasstes nachholen, solange der Termin nicht vorbei ist.
- [x] Mitteilungen erst anfragen, wenn die erste Erinnerung gesetzt wird; ist die Erlaubnis verweigert, zeigt das Formular einen Hinweis.
- [x] Hinweis auf doppelte Erinnerungen, wenn Google Kalender installiert ist, mit Knopf zu dessen Mitteilungen.

Tests: `same alert notifies once`, `missed alert after restart still comes`, `finished event does not notify`, `hidden calendar does not notify`.

### 2.7 Aufrufe aus anderen Apps

- [x] `ACTION_VIEW` für Termin und Zeitpunkt (`content://com.android.calendar/events/…`, `/time/…`), `ACTION_INSERT` und `ACTION_EDIT` mit den Feldern aus `CalendarContract`. Ein Aufruf öffnet das Formular, er sichert nie von selbst.

**Abnahme:** Termin per Text anlegen, ändern, verschieben, löschen, Rückgängig, je Serie alle drei Varianten; Erinnerung bei schlafendem Gerät; clearlauncher öffnet einen Termin in clearcal. Danach ist clearcal im Alltag nutzbar. **Vorschlag:** ab hier als interner Test im Play Store, damit Timo sie auf dem Handy benutzt.

## Abschnitt 3: Eigene Kalender, ICS und Sicherung

**Zuerst nachweisen:** ical4j (BSD-3-Clause, geprüft am 22.12.2026) läuft auf Android 8.0 und liest Zeitzonen ohne Netzzugriff.

### 3.1 Lokaler Kalender

**Files:** Create `data/LocalCalendars.kt`

- [ ] Anlegen, umbenennen, Farbe ändern, löschen (Rückfrage mit Zahl der Termine). Konto-Typ `ACCOUNT_TYPE_LOCAL`, eigener Kontoname, damit clearcal fremde lokale Kalender nie anfasst.
- [ ] Nach einer Neuinstallation den vorhandenen Kalender übernehmen, statt einen zweiten anzulegen.

### 3.2 Feiertage

**Files:** Create `core/Holidays.kt`, `data/HolidayCalendar.kt`; Test `HolidaysTest`

```kotlin
data class Holiday(val day: LocalDate, val name: HolidayName, val regional: Boolean)
fun easterSunday(year: Int): LocalDate
fun germanHolidays(year: Int, state: GermanState): List<Holiday>
```

Ostern = O. In jedem Land: 1.1., O−2, O+1, 1.5., O+39, O+50, 3.10., 25.12., 26.12. Dazu:

| Feiertag | Länder |
| --- | --- |
| Heilige Drei Könige 6.1. | BW, BY, ST |
| Frauentag 8.3. | BE, MV |
| Ostersonntag O, Pfingstsonntag O+49 | BB |
| Fronleichnam O+60 | BW, BY, HE, NW, RP, SL; regional: SN, TH |
| Friedensfest 8.8. | regional: BY (Augsburg) |
| Mariä Himmelfahrt 15.8. | SL; regional: BY |
| Weltkindertag 20.9. | TH |
| Reformationstag 31.10. | BB, HB, HH, MV, NI, SH, SN, ST, TH |
| Allerheiligen 1.11. | BW, BY, NW, RP, SL |
| Buß- und Bettag, Mittwoch vor dem 23.11. | SN |

- [ ] Die Tabelle vor dem Bau an den Feiertagsgesetzen der Länder prüfen, auch auf einmalige Feiertage in den nächsten fünf Jahren (Berlin 2028). Erledigt am 23.12.2026: Es gilt die Tabelle im Einzelplan für Abschnitt 3.
- [ ] Vom Vorjahr bis fünf Jahre voraus schreiben, jährlich verlängern. Landwechsel ersetzt die Einträge. Nur lesbar, ohne Erinnerung.

Tests: Ostern 2026 = 5.4., 2027 = 28.3., 2028 = 16.4.; Buß- und Bettag 2026 = 18.11.; je Land die volle Liste für 2027; `Corpus Christi is regional in Saxony`.

### 3.3 Geburtstage

- [ ] Nach dem freigegebenen Einzelplan (6 Aufgaben), als eigener Zweig.

### 3.4 ICS lesen und schreiben

**Files:** Create `ics/IcsCodec.kt`; Test `IcsCodecTest` mit erfundenen Beispieldateien im Format von Google, Apple, Outlook und Nextcloud. Diese Schicht nutzt auch der Sync.

```kotlin
data class IcsEvent(val uid: String, val draft: EventDraft, val exceptions: List<IcsException>, val deletedOccurrences: List<Instant>)
data class IcsException(val originalBegin: Instant, val draft: EventDraft)
data class IcsReadResult(val events: List<IcsEvent>, val unreadable: Int)
fun readIcs(input: InputStream, fallbackZone: ZoneId): IcsReadResult
fun writeIcs(calendarName: String, events: List<IcsEvent>, output: OutputStream)
```

Tests: `round trip keeps every field`, `series with exception and deleted occurrence`, `all-day`, `own time zone names from Outlook`, `one broken event does not stop the rest`, `emoji and long lines`.

### 3.5 Importieren und exportieren

- [ ] Export eines Termins oder Kalenders über die Dateiauswahl von Android.
- [ ] Import zeigt vorher Anzahl, nicht lesbare Einträge und Zielkalender. Gleiche UID im Zielkalender wird übersprungen und gezählt. ICS-Dateien lassen sich mit clearcal öffnen.

### 3.6 Tägliche Sicherung

**Files:** Create `backup/Backup.kt`, `core/BackupRotation.kt`

- [ ] Ordner einmal wählen (dauerhafte Freigabe), täglich mit WorkManager. Je Kalender `clearcal-<Name>-<Kalender-ID>-<Datum>.ics`, die letzten 3 bleiben. Ohne Feiertage und Geburtstage.
- [ ] Erst die neue Datei vollständig schreiben und zurücklesen, dann die älteste löschen. Gelöscht werden nur Dateien, die clearcal selbst angelegt hat.
- [ ] Nach drei Tagen Fehlschlag eine Mitteilung. Die Einstellungen zeigen die letzte gelungene Sicherung.

Tests: `no calendar access writes and deletes nothing`, `failed write keeps the old three`, `two calendars with the same name`, `foreign files stay`, `third failed day notifies once`.

**Abnahme:** Kalender sichern, löschen, aus der Sicherung wieder importieren: alle Termine samt Serien und Ausnahmen gleich.

## Abschnitt 4: CalDAV-Sync

Der größte und riskanteste Teil. Entwickelt wird nur gegen Radicale auf dem PC und gegen einen nachgestellten Server in den Tests (MockWebServer).

**Entscheidung [Vorschlag]:** ein eigener kleiner CalDAV-Client auf OkHttp (Apache-2.0) mit dem XML-Leser von Android. clearcal braucht nur PROPFIND, REPORT, GET, PUT und DELETE. `dav4jvm` (MPL-2.0) wäre erlaubt, bringt seit Kurzem aber Ktor als zweite Netz-Bibliothek mit und kommt nur über JitPack. Reicht der eigene Client bei einem der vier Anbieter nicht, ist es die Reserve.

### 4.1 Konto und Anmeldung

**Files:** Create `sync/ClearcalAuthenticator.kt`, `sync/SyncAdapterService.kt`, `ui/AccountSetupScreen.kt`

- [ ] Eigener Kontotyp `eu.clearcal.app` (Debug mit eigener Endung), Passwort im AccountManager, nie in Logs, Sicherung oder Fehlermeldungen.
- [ ] Auswahl Hetzner, mailbox.org, GMX, WEB.DE, iCloud, Telekom, Nextcloud, „Anderer Server“ (ergänzt am 31.12.2026); Adresse nur bei den letzten beiden. Hinweis auf das App-Passwort bei Nextcloud, GMX, WEB.DE, iCloud und Telekom, bei Telekom auch darauf, dass CalDAV im E-Mail-Center eingeschaltet sein muss. Adressen, Einschränkungen und offene Punkte: `04 Recherche/2026-12-31-caldav-anbieter.md` im Projektordner, vor dem Einzelplan lesen.
- [ ] Mehrere Konten. Konto entfernen löscht seine Kalender auf dem Handy, auf dem Server nichts; das sagt die Rückfrage. Gibt es noch nicht hochgeladene Änderungen, nennt sie deren Zahl.

### 4.2 Verbindung und Verschlüsselung

**Files:** Create `sync/DavClient.kt`, `sync/TrustPolicy.kt`

- [ ] Anfragen nacheinander, nie parallel. Umleitungen folgt der Client selbst und schickt das Passwort nie an einen anderen Host oder von HTTPS nach HTTP.
- [ ] `http://` nur, wenn so eingegeben, nach Warnung. Selbst ausgestelltes Zertifikat nach Bestätigung des Fingerabdrucks; ändert es sich, hält der Sync an.

Tests: `no password before the confirmation`, `redirect to http is refused`, `redirect to another host gets no password`, `changed certificate stops the sync`, `password never appears in an error text`.

### 4.3 Kalender finden und auswählen

- [ ] Hetzner, GMX, WEB.DE, iCloud und Telekom mit fester Adresse, sonst `/.well-known/caldav`, dann Principal, Kalender-Ordner, Kalender. Nur Sammlungen mit VEVENT. Name, Farbe und Schreibrecht übernehmen.
- [ ] Keine geratenen Adressen: höchstens eine Suche je Eingabe, danach eine verständliche Meldung.

### 4.4 Herunterladen

**Files:** Create `sync/CalendarSync.kt`, `sync/EventMapping.kt`

- [ ] Änderungen über `sync-token`, sonst über den Vergleich aller ETags. Inhalte in Blöcken von 50 per `calendar-multiget`. `SYNC_ID` = Pfad, `SYNC_DATA1` = ETag. Schreiben als Sync-Adapter, damit nichts als eigene Änderung gilt.
- [ ] Auf dem Handy gelöscht wird nur nach einer vollständigen, gültigen Antwort. Fehlt ein ganzer Kalender auf dem Server, hält clearcal an und fragt.
- [ ] Zeitraum: alles. Bricht der erste Abgleich ab, geht es beim nächsten Mal weiter.

Tests: `server error deletes nothing`, `truncated answer deletes nothing`, `empty calendar after a complete answer deletes`, `expired sync token starts over without duplicates`, `one unreadable event does not stop the rest`, `second sync writes nothing`.

### 4.5 Hochladen

- [ ] Geänderte und gelöschte Termine (`DIRTY`, `DELETED`) sofort, sobald Netz da ist. PUT mit `If-Match`, neue mit `If-None-Match: *`.
- [ ] Vorher die Server-Fassung holen und nur die bearbeiteten Felder ändern. Hat sie noch das gemerkte ETag, ergeben sich diese Felder aus dem Vergleich mit dem Handy.
- [ ] Bricht die Verbindung nach dem PUT ab, erkennt der nächste Lauf den eigenen Stand und legt nichts doppelt an.

Tests: `attendees and unknown properties survive a title change`, `lost answer after PUT creates no duplicate`, `new event keeps its UID`, `series with exceptions goes up as one file`.

### 4.6 Konflikte

**Files:** Create `core/ConflictRule.kt`, `sync/ConflictStore.kt` (Room), `ui/ConflictScreen.kt`

```kotlin
enum class Side { UNCHANGED, CHANGED, DELETED }
enum class Resolution { NOTHING, DOWNLOAD, UPLOAD, DELETE_ON_PHONE, DELETE_ON_SERVER, SERVER_WINS_KEEP_COPY }
fun resolve(phone: Side, server: Side, sameContent: Boolean): Resolution
```

- [ ] Alle neun Kombinationen nach ADR 0006 als Test. Die eigene Fassung liegt in Room, bevor die des Servers geschrieben wird, und bleibt 30 Tage.
- [ ] Mitteilung mit „Meine Fassung nehmen“; offene Konflikte stehen beim Konto.

### 4.7 Zeitplan, Fehler und Anzeige

- [ ] Stündlich, einstellbar (15 Minuten, 1 Stunde, 4 Stunden, täglich, von Hand), beim Öffnen nach mehr als 15 Minuten, „Jetzt abgleichen“.
- [ ] Bei Fehlern wachsende Pausen: 1, 5, 15, 60 Minuten; `Retry-After` gilt vor. Bei falschem Passwort sofort anhalten und nachfragen, auch bei „Jetzt abgleichen“, denn Hetzner sperrt sonst die IP.
- [ ] Je Konto: letzter Abgleich, Fehler in einem verständlichen Satz, „Nicht verschlüsselt“, wenn es so ist.

Tests: `wrong password asks the server once only`, `pauses grow and reset after success`, `two triggers run one sync`.

### 4.8 Echte Server

- [ ] Vollständiger Durchlauf gegen Radicale in beide Richtungen, auch mit 2.000 Terminen und mit Netzabbruch.
- [ ] Hetzner ganz zum Schluss: ein Testkalender in Timos Postfach, ein Lauf, dazwischen Pausen, bei Zeitüberschreitung sofort aufhören. Timo gibt das Passwort selbst ein. Vorher absprechen, ob andere Sitzungen gerade auf Hetzner zugreifen.
- [ ] mailbox.org und Nextcloud nur, wenn Timo dort ein Konto hat. Sonst steht im Projektordner und in den Unterlagen „nicht mit echtem Server geprüft“.

**Abnahme:** Termin am Handy anlegen, im Hetzner-Webmail sehen, dort ändern, am Handy sehen. Konflikt auslösen und auflösen. Der Kalender erscheint auch in clearlauncher.

## Abschnitt 5: Suche, Widget, erster Start, Feinschliff

- [ ] **5.1 Suche:** Titel, Ort, Beschreibung, ohne Unterschied bei Groß-/Kleinschreibung und Umlauten. Treffer als Agenda ab heute, darüber die vergangenen. Eine Serie füllt die Liste nicht allein: nächster Termin, dazu „weitere anzeigen“. **[Vorschlag]**
- [ ] **5.2 Agenda-Widget** (Glance): nächste Termine nach Tagen, Antippen öffnet den Termin, Plus legt an. Neu gezeichnet bei Änderungen, um Mitternacht und nach Zeitzonenwechsel. Ohne Kalenderzugriff ein Hinweis statt einer leeren Fläche.
- [ ] **5.3 Erster Start:** Auswahlseite mit drei Wegen, kombinierbar; danach Kalenderzugriff, Geburtstage mit Kontakten, Mitteilungen, Hinweis auf doppelte Erinnerungen. Jeder Schritt lässt sich überspringen, nichts wird zweimal gefragt. Ersetzt `PermissionScreen` als Einstieg.
- [ ] **5.4 Feinschliff:** TalkBack, Schrift 200 %, von rechts nach links, Tablet und Querformat, 5.000 Termine ohne Ruckeln, Android 8.0 und die neueste Version. Übersetzungstexte auf Vollständigkeit prüfen.
- [ ] **5.5 Leere Stelle antippen** (Timo, 24.12.2026; vor 5.4 bauen): In Woche und Tag öffnet ein Tipp auf eine freie Stelle im Stundenraster das Formular mit diesem Tag und dieser Uhrzeit. Beginn auf die halbe Stunde abgerundet, Dauer 1 Stunde. Wischen und Scrollen lösen nichts aus, ein Tipp auf einen Termin öffnet weiter den Termin. Für TalkBack bleibt der Plus-Knopf der Weg. **[Vorschlag zu den Einzelheiten]**
- [ ] **5.6 Zu Datum springen** (Timo, 24.12.2026; vor 5.4 bauen): Antippen des Monatsnamens oben öffnet die Datumsauswahl, in allen vier Ansichten. Danach zeigt die aktuelle Ansicht den gewählten Tag, die Agenda beginnt dort. Der Titel ist als Knopf erkennbar, auch für TalkBack. **[Vorschlag zu den Einzelheiten]**

Tests: `umlauts match`, `past hits are above today`, `widget moves on at midnight`, `refused contacts are not asked again`, `tap on a free slot starts at the half hour`, `tap on an event still opens it`, `picked date is shown in every view`.

## Veröffentlichung 1.0 [Vorschlag]

- [ ] Datenschutzerklärung und Seite auf clearapps.eu: online nur zum eigenen Kalender-Server, Hinweis zu Sicherung und Kontakten.
- [ ] Play Console: Angaben zur Datensicherheit, Begründung für `READ_CONTACTS`, Store-Texte und Screenshots Deutsch und Englisch, nur mit erfundenen Terminen.
- [ ] Version 1.0 signieren, AAB-Pfad und Versionshinweise an Timo. Hochladen und Freigeben macht Timo.

## Was von Timo gebraucht wird

| Wann | Was |
| --- | --- |
| jetzt | Ansage, dass Abschnitt 1 gebaut werden soll |
| Abschnitt 2 | ein leerer Google-Testkalender, der im Dev-Emulator oder auf dem Handy sichtbar ist |
| Abschnitt 4 | ein Testkalender im Hetzner-Postfach, Passwort selbst eingeben; Auskunft, ob es Konten bei mailbox.org oder Nextcloud gibt |
| Veröffentlichung | Play Console |

## Nach 1.0

Weiter nach der Prio-Liste in `clearcal-funktionen.md`: erst die 15 Sprachen, dann die Losfahr-Erinnerung (`docs/superpowers/specs/2026-12-22-losfahr-erinnerung-design.md`, ADR 0009, freigegeben). Für 1.0 muss dafür nichts vorgebaut werden. Ihr Bauplan entsteht, wenn der MVP steht; er nutzt `EventStore`, das Formular (2.5) und Room (4.6).

## Abgleich mit dem Entwurf

| Teil des MVP-Entwurfs | Aufgabe |
| --- | --- |
| Erster Start | 5.3 |
| Ansichten | Abschnitt 1; Suche 5.1, Plus-Knopf 2.5; nachträglich dazu (24.12.2026) 5.5 und 5.6 |
| Termin anlegen und ändern | 2.1 bis 2.5, 2.7 |
| Erinnerungen | 2.6 |
| CalDAV-Sync, Konflikte, Verschlüsselung | 4.1 bis 4.8 |
| Lokale Kalender, Feiertage, Geburtstage | 3.1 bis 3.3 |
| ICS und Sicherung | 3.4 bis 3.6 |
| Suche und Widget | 5.1, 5.2 |
| Noch nachzuweisen | vorab in Abschnitt 2, 4.8 |
