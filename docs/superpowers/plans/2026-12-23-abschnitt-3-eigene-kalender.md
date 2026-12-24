# clearcal Abschnitt 3: Eigene Kalender, Feiertage, ICS, Sicherung – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (recommended here) or superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** clearcal ohne Konto benutzen, Feiertage sehen, Termine als ICS-Datei mitnehmen und jeden Tag automatisch sichern.

**Architecture:** Feiertage, ICS-Format und Sicherungsregeln sind reines Kotlin ohne Android. `data/OwnCalendars.kt` ist die einzige Stelle, die lokale Kalender anlegt und löscht; `data/EventTransfer.kt` liest und schreibt ganze Kalender. Import, Export und Sicherung benutzen dieselben beiden Bausteine, der CalDAV-Sync später den ICS-Teil.

**Tech Stack:** wie Abschnitt 2, dazu `org.mnode.ical4j:ical4j` 4.5.2 (BSD-3-Clause; zieht slf4j-api, commons-lang3, commons-codec, threeten-extra nach) und `androidx.work:work-runtime` 2.12.0 (Apache-2.0, wie clearsound).

**Spec:** `docs/superpowers/specs/2026-12-22-mvp-design.md`, Abschnitte „Lokale Kalender, Feiertage, Geburtstage“ und „ICS und Sicherung“; ADR 0002

**Status:** freigegeben von Timo am 24.12.2026, samt der sechs Punkte unten. Noch nicht gebaut. Rahmen: `2026-12-22-mvp-hauptplan.md`, Abschnitt 3.

**Voraussetzung:** Abschnitt 2 ist in `main`. Er wurde gebaut, während dieser Plan entstand. Vor Aufgabe 1 deshalb `EventDraft`, `EventDetails`, `EventStore`, `Screen`, `Settings`, `Stores.kt` und `CalendarsScreen` mit dem echten Code vergleichen und diesen Plan bei Abweichung anpassen.

**Reihenfolge:** erst dieser Plan, danach die Geburtstage (`2026-12-22-geburtstage.md`, eigener Zweig). Sie nutzen dann `OwnCalendars` und WorkManager von hier.

**Bauweise:** `superpowers:executing-plans`, alle Aufgaben nacheinander in einer Sitzung, am Ende eine unabhängige Prüfung des ganzen Zweigs.

## Neu gegenüber Entwurf und Hauptbauplan

Freigegeben von Timo am 24.12.2026.

1. **Gäste:** Sie stehen in Export und Sicherung. Beim Import trägt clearcal sie nicht ein, weil Google sonst Einladungen verschicken könnte. Die Vorschau sagt das.
2. **Leere Kalender sichert clearcal nicht.** Ist ein Kalender plötzlich leer, etwa weil das Konto neu abgeglichen wird, verdrängt keine leere Datei eine gute.
3. **Doppelte beim Import:** Übersprungen wird bei gleicher UID, aber auch bei gleichem Titel, Beginn und gleicher Wiederholung. Nicht jeder Kalender behält die UID.
4. **Importziel:** ein vorhandener Kalender oder „Neuer Kalender auf diesem Handy“. So lässt sich ein Import mit einem Handgriff wieder entfernen.
5. **Farbe eigener Kalender** steht im Kalenderspeicher, damit clearlauncher und andere Apps sie auch zeigen. Für fremde Kalender bleibt es bei der Farbe nur in clearcal (Abschnitt 2, Aufgabe 9).
6. **Feiertage kennen einmalige Feiertage**, zum Beispiel Berlin am 17.6.2028.

## Global Constraints

- Alle Vorgaben aus `2026-12-23-abschnitt-2-termine.md` zu Paket, Begriffen, Farben, Texten, Emulator, Gerätetests und virtuellem Bildschirm gelten weiter. Nie `connectedAndroidTest`.
- Keine neue Berechtigung, die der Nutzer sieht. WorkManager bringt `ACCESS_NETWORK_STATE`, `WAKE_LOCK` und `FOREGROUND_SERVICE` mit; sie bleiben, denn WorkManager setzt sie intern voraus. Kein `INTERNET`, kein `READ_CONTACTS`.
- Eigene Kalender: `ACCOUNT_TYPE_LOCAL`, `ACCOUNT_NAME = BuildConfig.APPLICATION_ID`. `Calendars.NAME` ist `local-<UUID>`, `holidays` oder `birthdays`. Kalender mit anderem Kontonamen legt clearcal weder an, noch ändert oder löscht es sie als Kalender.
- Kalender-IDs, Ordnerfreigabe und Stand der Sicherung liegen im Speicher `device`, der nicht in die Android-Sicherung geht. Das Bundesland liegt in `settings`.
- Beispieldateien und Testtermine sind erfunden. Nichts aus echten Kalendern ins öffentliche Repo.
- Testkalender beginnen mit `clearcal-test`. Eine echte Sicherung nur in einen eigenen Testordner auf dem Emulator, danach löschen: Sie enthält womöglich Timos Termine.
- Zweig `abschnitt-3`, Commit-Texte auf Englisch, Autor Timo Genzen.

## Review Focus

1. Zwei Handys sichern in denselben Cloud-Ordner, die Kalender heißen gleich und haben dieselbe ID: Keines löscht die Dateien des anderen (Aufgabe 8).
2. Kalenderzugriff fehlt oder die Abfrage scheitert mittendrin: Es entsteht keine Datei mit einem Teil der Termine, und keine alte wird gelöscht (Aufgaben 6 und 8).
3. Eine ICS-Datei aus Outlook mit „W. Europe Standard Time“ oder einer selbst definierten Zeitzone: Der Termin steht zur richtigen Uhrzeit, im Sommer wie im Winter (Aufgabe 5).
4. Import bricht nach der Hälfte ab, App beendet: Noch einmal importieren ergänzt den Rest, nichts ist doppelt (Aufgaben 6 und 7).
5. Bundesland gewechselt, während der tägliche Lauf gerade schreibt: Am Ende stehen nur die Feiertage des neuen Landes (Aufgabe 4).

## Dateien

| Datei unter `app/src/main/java/eu/clearcal/app/` | Aufgabe |
| --- | --- |
| `core/Holidays.kt` (neu) | Ostern, Feiertage je Land, Unterschiede |
| `core/BackupRules.kt` (neu) | Dateinamen, welche Datei weg darf, wann gewarnt wird |
| `data/OwnCalendars.kt` (neu) | eigene lokale Kalender anlegen, finden, umbenennen, löschen |
| `data/HolidayCalendar.kt` (neu) | Feiertage in den Kalenderspeicher schreiben |
| `data/EventTransfer.kt` (neu) | alle Termine eines Kalenders lesen, viele einfügen |
| `ics/IcsModel.kt`, `ics/IcsCodec.kt`, `ics/IcsZones.kt` (neu) | ICS lesen und schreiben, Zeitzonen zuordnen |
| `backup/Backup.kt`, `backup/BackupFolder.kt` (neu) | Ablauf der Sicherung, Zugriff auf den Ordner |
| `DailyWork.kt` (neu) | der eine tägliche Auftrag: Feiertage, dann Sicherung |
| `ui/OwnCalendarDialogs.kt`, `ui/HolidaysScreen.kt`, `ui/ImportScreen.kt`, `ui/BackupScreen.kt` (neu) | Oberfläche |
| `data/Settings.kt`, `data/EventStore.kt`, `ui/Screen.kt`, `ui/CalendarsScreen.kt`, `ui/EventScreen.kt`, `MainActivity.kt`, `IntentRequest.kt`, Manifest, Texte | Ergänzungen |

## Annahmen

Belegt am 23.12.2026: Android bietet Apps keinen `java.time.zone.ZoneRulesProvider` an (`android.jar` 34 und 37.1); ical4j 4.5.2 hat dafür eine Weiche (`ZoneRulesProviderImpl.isAvailable()`). DAVx⁵ nutzte zuletzt ical4j 4.2.5 auf Android, mit Desugaring. ical4j 4.5.0 stürzte auf Android 8 ab, das ist behoben. Android übersetzt Outlooks Zeitzonennamen mit `android.icu.util.TimeZone.getIDForWindowsID`.

Noch offen, jeweils mit dem Schritt, der es belegt. Trifft etwas nicht zu, zuerst diesen Plan anpassen.

| Annahme | belegt in |
| --- | --- |
| ical4j 4.5.2 liest und schreibt auf Android 8.0 ohne Desugaring, auch nach R8 | Aufgabe 1 |
| Ohne Sync-Adapter lassen sich `UID_2445` und `EXDATE` beim Anlegen setzen | Aufgabe 6 |
| Google behält eine selbst gesetzte UID | Aufgabe 9; Punkt 3 oben fängt das Gegenteil ab |
| Ordner von Cloud-Apps lassen sich im Hintergrund beschreiben | Aufgabe 9 |

---

### Task 1: Nachweis ical4j

**Files:** nur auf dem Zweig `nachweis-3`, der nie zusammengeführt wird; Ergebnis in `docs/adr/0011-ics-through-ical4j.md`

- [ ] **Step 1:** ical4j ohne die optionalen Teile (Groovy, Caffeine, jparsec) einbinden, `META-INF/groovy/**` und `zoneinfo-global/**` aus dem Paket ausschließen.
- [ ] **Step 2:** Beim Start einer Testversion ausführen und ins Log schreiben: eine Datei mit `TZID=Europe/Berlin` ohne `VTIMEZONE`, eine mit selbst definierter `VTIMEZONE`, eine wöchentliche Serie mit `EXDATE` und `RECURRENCE-ID` lesen, wieder schreiben, wieder lesen.
- [ ] **Step 3:** Auf `emulator-5582` und einem Emulator mit Android 8.0 (API 26, siehe „Was von Timo gebraucht wird“) laufen lassen, jeweils als Debug-Version mit und ohne `isMinifyEnabled`, dazu im Flugmodus.
  Erwartet: gleiche Werte, kein `NoClassDefFoundError`, kein `NoSuchMethodError`. Nötige R8-Regeln und den Zuwachs der APK-Größe notieren.
- [ ] **Step 4:** Scheitert ical4j oder wächst die APK um mehr als 2 MB: anhalten und mit Timo entscheiden. Reserve ist ein eigener kleiner Leser und Schreiber hinter derselben Schnittstelle (Aufgabe 5); clearcal wertet Regeln nicht selbst aus, das macht der Kalenderspeicher. Die Aufgaben 2 bis 4 gehen unabhängig davon.
- [ ] **Step 5:** ADR 0011 schreiben, Commit auf `abschnitt-3`: `Record how ical4j runs on Android`

### Task 2: Feiertage rechnen

**Files:** Create `core/Holidays.kt`; Test `core/HolidaysTest.kt`

**Interfaces:**
- Produces:

```kotlin
enum class GermanState { BW, BY, BE, BB, HB, HH, HE, MV, NI, NW, RP, SL, SN, ST, SH, TH }
enum class HolidayName { NEW_YEAR, EPIPHANY, WOMENS_DAY, GOOD_FRIDAY, EASTER_SUNDAY, EASTER_MONDAY, LABOUR_DAY, LIBERATION_DAY,
    ASCENSION, WHIT_SUNDAY, WHIT_MONDAY, CORPUS_CHRISTI, UPRISING_1953, PEACE_FESTIVAL, ASSUMPTION, CHILDRENS_DAY, GERMAN_UNITY,
    REFORMATION, ALL_SAINTS, REPENTANCE, CHRISTMAS_DAY, SECOND_CHRISTMAS_DAY }
data class Holiday(val day: LocalDate, val name: HolidayName, val regional: Boolean)
fun easterSunday(year: Int): LocalDate                                  // Gregorian, Meeus/Jones/Butcher
fun germanHolidays(year: Int, state: GermanState): List<Holiday>        // sorted by day

data class HolidayEntry(val key: String, val day: LocalDate, val title: String)   // key "ALL_SAINTS-2027"
data class StoredHoliday(val eventId: Long, val entry: HolidayEntry)
data class HolidayChanges(val insert: List<HolidayEntry>, val update: List<StoredHoliday>, val delete: List<Long>)
fun holidayChanges(stored: List<StoredHoliday>, wanted: List<HolidayEntry>): HolidayChanges
```

Ostern = O. Überall: 1.1., O−2, O+1, 1.5., O+39, O+50, 3.10., 25.12., 26.12. Dazu:

| Feiertag, deutscher Name | Länder |
| --- | --- |
| Heilige Drei Könige 6.1. | BW, BY, ST |
| Frauentag 8.3. | BE, MV |
| Ostersonntag O, Pfingstsonntag O+49 | BB |
| Fronleichnam O+60 | BW, BY, HE, NW, RP, SL; regional: SN, TH |
| Augsburger Friedensfest 8.8. | regional: BY |
| Mariä Himmelfahrt 15.8. | SL; regional: BY |
| Weltkindertag 20.9. | TH |
| Reformationstag 31.10. | BB, HB, HH, MV, NI, SH, SN, ST, TH |
| Allerheiligen 1.11. | BW, BY, NW, RP, SL |
| Buß- und Bettag, Mittwoch vor dem 23.11. | SN |
| einmalig: Tag der Befreiung 8.5.2025, Jahrestag des Aufstandes vom 17. Juni 1953 am 17.6.2028 | BE |

Übrige Namen: Neujahr, Karfreitag, Ostermontag, Tag der Arbeit, Christi Himmelfahrt, Pfingstmontag, Tag der Deutschen Einheit, 1. und 2. Weihnachtstag. Die Gesetze nennen manche Tage je Land etwas anders; clearcal nimmt überall dieselben Namen.

Geprüft am 23.12.2026 an den Feiertagsgesetzen aller 16 Länder in deren Rechtsdatenbanken; Berlins einmalige Tage stehen im GVBl. 2024, S. 460. Einschränkungen: Bei Bremen führt das Portal die gelesene Fassung als außer Kraft, eine neuere war nicht zu finden; eine Sekundärquelle nennt dieselben Tage. Bei Nordrhein-Westfalen wurde die Fassung von 2000 gelesen. In Hessen sind alle Sonntage gesetzliche Feiertage; Oster- und Pfingstsonntag nennt das Gesetz nicht eigens, deshalb fehlen sie dort.

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun `easter dates`()                    // 2025-04-20, 2026-04-05, 2027-03-28, 2028-04-16, 2038-04-25
@Test fun `number of holidays in 2027`() {    // nationwide in the state, without regional ones
    val expected = mapOf(BW to 12, BY to 12, BE to 10, BB to 12, HB to 10, HH to 10, HE to 10, MV to 11,
        NI to 10, NW to 11, RP to 11, SL to 12, SN to 11, ST to 11, SH to 10, TH to 11)
    for ((state, count) in expected) assertEquals("$state", count, germanHolidays(2027, state).count { !it.regional })
}
@Test fun `full list for Bavaria in 2027`()   // 1.1., 6.1., 26.3., 29.3., 1.5., 6.5., 17.5., 27.5., 8.8. regional, 15.8. regional, 3.10., 1.11., 25.12., 26.12.
@Test fun `full list for Brandenburg in 2027`()  // with 28.3. and 16.5.
@Test fun `repentance day`()                  // SN: 2026-11-18, 2027-11-17, 2028-11-22
@Test fun `Corpus Christi is regional in Saxony and Thuringia`()
@Test fun `one-off holidays in Berlin`()      // 2025-05-08 and 2028-06-17, neither in 2026, 2027 or 2029, nor in BB
@Test fun `unchanged holidays are not written again`()
@Test fun `another state replaces only what differs`()   // BY → HE: Epiphany deleted, New Year untouched
@Test fun `a new title updates in place`()    // same key, other title → update with the old eventId
@Test fun `stored duplicates are removed`()   // same key twice → the higher eventId is deleted
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*HolidaysTest'` → FAIL
- [ ] **Step 3:** Umsetzen, Tabelle als Daten, nicht als Verzweigungen → PASS
- [ ] **Step 4:** Commit `Compute German public holidays`

### Task 3: Eigene lokale Kalender

**Files:** Create `data/OwnCalendars.kt`, `ui/OwnCalendarDialogs.kt`; Modify `core/Model.kt`, `data/CalendarSource.kt`, `CalendarViewModel.kt`, `ui/CalendarsScreen.kt`, `ui/AppScreen.kt`, Texte; Test `CalendarViewModelTest.kt`, Gerätetest `data/OwnCalendarsTest.kt`

**Interfaces:**
- Consumes: `CalendarSource`, `Settings.defaultCalendar`, Farbpalette und `setCalendarColor` (Abschnitt 2)
- Produces:

```kotlin
enum class OwnKind(val fixedName: String?) { LOCAL(null), HOLIDAYS("holidays"), BIRTHDAYS("birthdays") }
// PhoneCalendar gets  val own: OwnKind? = null
class OwnCalendars(context: Context, accountName: String = BuildConfig.APPLICATION_ID) {
    suspend fun create(name: String, color: Int): Long?                       // LOCAL, CAL_ACCESS_OWNER; null: not stored
    suspend fun findOrCreate(kind: OwnKind, name: String, color: Int): Long?  // HOLIDAYS, BIRTHDAYS: CAL_ACCESS_READ, renamed if name differs
    suspend fun rename(id: Long, name: String): Boolean
    suspend fun setColor(id: Long, color: Int): Boolean
    suspend fun delete(id: Long): Boolean                                     // refuses a calendar of another account
    suspend fun eventCount(id: Long): Int                                     // series count once
}
```

- [ ] **Step 1: Tests schreiben**

```kotlin
// device tests, account name "cctest"
@Test fun createdCalendarIsWritableAndLocal()
@Test fun generatedCalendarIsReadOnlyAndCreatedOnce()        // two findOrCreate in parallel → one row
@Test fun foreignCalendarIsNeitherRenamedNorDeleted()        // local calendar of another account name → false, unchanged
@Test fun deletingRemovesOnlyThisCalendarAndItsEvents()
@Test fun existingCalendarsAreFoundByANewInstance()          // as after a reinstall
// CalendarViewModelTest
@Test fun `the first own calendar becomes the default when none is writable`()
@Test fun `deleting the default calendar clears the choice`()
```

- [ ] **Step 2:** Tests ausführen → FAIL
- [ ] **Step 3:** Umsetzen, alle Kalenderzeilen mit `CALLER_IS_SYNCADAPTER`; Finden und Anlegen hinter einem Mutex. Tests → PASS
- [ ] **Step 4:** `CalendarsScreen`, Abschnitt „On this phone“ / „Auf diesem Handy“: „New calendar“ / „Neuer Kalender“ (Name und Farbe, Vorschlag „Personal“ / „Privat“). Er steht auch da, wenn es dort noch keinen Kalender gibt. Je eigenem Kalender ein Menü mit Umbenennen, Farbe, Löschen; dasselbe Menü nimmt in Aufgabe 7 den Export auf. Darunter: „Calendars on this phone are not synced. A backup protects them.“ / „Kalender auf diesem Handy werden nicht abgeglichen. Eine Sicherung schützt sie.“
- [ ] **Step 5:** Löschen fragt mit der Zahl (`plurals`): „Delete “%1$s” with %2$d events? This cannot be undone.“ / „„%1$s“ mit %2$d Terminen löschen? Das lässt sich nicht rückgängig machen.“
- [ ] **Step 6:** Der Hinweis hinter dem Plus-Knopf ohne beschreibbaren Kalender (Abschnitt 2, Aufgabe 6) bekommt den Knopf „Create a calendar on this phone“ / „Kalender auf diesem Handy anlegen“; danach öffnet sich gleich das Formular.
- [ ] **Step 7:** Commit `Add local calendars`

### Task 4: Feiertagskalender

**Files:** Create `data/HolidayCalendar.kt`, `ui/HolidaysScreen.kt`, `DailyWork.kt`; Modify `data/Settings.kt`, `ui/Screen.kt`, `ui/CalendarsScreen.kt`, `MainActivity.kt`, Manifest, `libs.versions.toml`, `app/build.gradle.kts`, Texte; Test `data/HolidaySyncTest.kt`, `data/SettingsTest.kt`, Gerätetest `data/HolidayCalendarTest.kt`

**Interfaces:**
- Consumes: Aufgaben 2 und 3
- Produces:

```kotlin
// Settings, settings store
val holidayState: GermanState? = null                    // null: holidays off
interface HolidayCalendar {
    suspend fun entries(): List<StoredHoliday>?          // null: no access or query failed; no calendar yet = empty list
    suspend fun apply(changes: HolidayChanges): Boolean
    suspend fun remove(): Boolean
}
class HolidaySync(calendar: HolidayCalendar, settings: SettingsStore, title: (Holiday) -> String, today: () -> LocalDate) {
    suspend fun run(): Boolean                           // reads the state inside the mutex
}
fun updateDailyWork(context: Context, settings: Settings)   // one unique periodic job (24 h), cancelled when nothing needs it
```

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun `writes last year to five years ahead`()                  // today 2026-12-23 → 2025..2031
@Test fun `second run writes nothing`()
@Test fun `without calendar access nothing changes`()               // entries() null → no apply, no remove, false
@Test fun `turned off removes the calendar`()
@Test fun `a state changed during a run wins`()                     // two run() at once → only holidays of the new state
@Test fun `the state survives a round trip and is in the settings store`()
// device test
@Test fun holidaysAreFreeAllDayAndWithoutReminder()                 // DTEND next day UTC, AVAILABILITY_FREE, no Reminders row
```

- [ ] **Step 2:** Tests → FAIL
- [ ] **Step 3:** Umsetzen: Schlüssel in `SYNC_DATA1`, `applyBatch` in Blöcken von 100, Läufe hinter einem Mutex. Titel aus den Texten der App; Zusatz „(regional)“. In Deutsch gelten die Namen aus Aufgabe 2, in Englisch „Good Friday“, „Ascension Day“ und so weiter. Tests → PASS
- [ ] **Step 4:** `DailyWork` ruft `HolidaySync.run()`; dasselbe beim Öffnen der App, dadurch folgen die Titel auch der Sprache.
- [ ] **Step 5:** Zeile „Public holidays“ / „Feiertage“ in der Kalenderliste öffnet die Auswahl: „Off“ / „Aus“ und die 16 Länder mit Namen. Darunter: „Regional: only in some places of the state.“ / „Regional: gilt nur in Teilen des Landes.“ Der Feiertagskalender steht wie jeder andere in der Liste und lässt sich ausblenden.
- [ ] **Step 6:** Commit `Add public holiday calendar`

### Task 5: ICS lesen und schreiben

**Files:** Create `ics/IcsModel.kt`, `ics/IcsCodec.kt`, `ics/IcsZones.kt`; Modify Gradle-Dateien, `proguard-rules.pro`; Test `ics/IcsCodecTest.kt`, `ics/IcsZonesTest.kt`, Beispieldateien in `app/src/test/resources/ics/`

**Interfaces:**
- Consumes: `EventDraft`, `Span`, `beginInstant`
- Produces:

```kotlin
data class IcsGuest(val email: String, val name: String, val organizer: Boolean)
/** What EventDraft does not hold but a backup must keep. */
data class IcsExtras(val free: Boolean = false, val private: Boolean = false, val extraDates: String? = null,   // RDATE as Android stores it
                     val excludedRule: String? = null, val guests: List<IcsGuest> = emptyList())
data class IcsException(val originalBegin: Instant, val draft: EventDraft, val extras: IcsExtras)
data class IcsEvent(val uid: String, val draft: EventDraft, val extras: IcsExtras,
                    val exceptions: List<IcsException>, val deletedOccurrences: List<Instant>)
data class IcsReadResult(val calendarName: String?, val events: List<IcsEvent>, val unreadable: Int)
class NotAnIcsFile : IOException()

class IcsCodec(windowsZone: (String) -> String?) {         // on the phone android.icu getIDForWindowsID
    fun read(input: InputStream, fallbackZone: ZoneId): IcsReadResult          // draft.calendarId = 0
    fun write(calendarName: String, events: List<IcsEvent>, output: OutputStream, now: Instant)
}
/** IANA zone of a TZID, see the order below. */
fun zoneOf(tzid: String, definition: ZoneRules?, at: Instant, fallback: ZoneId, windowsZone: (String) -> String?): ZoneId
```

- [ ] **Step 1: Tests schreiben.** Beispieldateien erfunden, im Format von Google, Apple, Outlook und Nextcloud.

```kotlin
@Test fun `round trip keeps every field`()                          // also reminders 10 and 1440, color, extras, guests
@Test fun `series with changed and deleted occurrence`()
@Test fun `unknown rule survives word for word`()                   // FREQ=MONTHLY;BYDAY=2TU
@Test fun `all-day event stays on its day in New York`()            // DTEND is the day after the last
@Test fun `event without end`()                                     // all-day: one day; timed: no duration
@Test fun `event with DURATION instead of DTEND`()
@Test fun `floating time uses the phone zone`()
@Test fun `one broken event does not stop the rest`()               // unreadable = 1
@Test fun `a changed occurrence without its series becomes an event of its own`()
@Test fun `emoji, commas, line breaks and long lines`()
@Test fun `a file in Latin-1 without declaration`()                 // invalid UTF-8 → read as Windows-1252
@Test fun `tasks and notes are ignored, not counted as unreadable`()
@Test fun `something else than ICS throws NotAnIcsFile`()           // empty file, HTML page, picture
@Test fun `a cancelled event is left out`()
// IcsZonesTest
@Test fun `known zone, Outlook name and path prefix`()              // Europe/Berlin; W. Europe Standard Time; /example.org/Europe/Berlin
@Test fun `own definition with the rules of the phone zone gets the phone zone`()   // summer and winter event
@Test fun `own definition with other rules gets a zone with the same offsets`()
@Test fun `unknown name without definition uses the fallback`()
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests 'eu.clearcal.app.ics.*'` → FAIL
- [ ] **Step 3:** Umsetzen, Bibliothek und R8-Regeln aus Aufgabe 1 übernehmen. Android braucht je Termin eine IANA-Zeitzone. Reihenfolge in `zoneOf`: bekannte IANA-Zone; Windows-Name; Ende des Namens nach einem `/` als IANA-Zone; bei eigener Definition die Zone des Handys, wenn sie bei `at` und 182 Tage danach dieselben Abstände zu UTC hat, sonst die alphabetisch erste IANA-Zone mit denselben beiden Abständen; sonst `fallback`.
  Erinnerungen als `VALARM` mit `ACTION:DISPLAY`; E-Mail-Erinnerungen fallen weg. Terminfarbe als `X-CLEARCAL-COLOR:#RRGGBB`. Jede benutzte Zeitzone steht als `VTIMEZONE` in der Datei. Gelesen wird Termin für Termin, damit ein kaputter die anderen nicht mitreißt. Tests → PASS
- [ ] **Step 4:** Commit `Read and write ICS files`

### Task 6: Ganze Kalender lesen und schreiben

**Files:** Create `data/EventTransfer.kt`; Modify `data/EventStore.kt`; Test Gerätetest `data/EventTransferTest.kt`, `EventStoreTest.kt`

**Interfaces:**
- Consumes: Aufgabe 5, `TestCalendar` (Abschnitt 2)
- Produces:

```kotlin
data class ImportCount(val added: Int, val skipped: Int, val failed: Int)
interface EventTransfer {
    suspend fun readAll(calendarId: Long): List<IcsEvent>?                   // null: any query failed, never a part
    suspend fun readOne(eventId: Long): IcsEvent?                            // the whole series, also from a changed occurrence
    suspend fun insertAll(calendarId: Long, events: List<IcsEvent>, onProgress: (Int) -> Unit): ImportCount
}
```

- [ ] **Step 1: Gerätetests schreiben**

```kotlin
@Test fun calendarSurvivesExportAndImport()       // plain, all-day, three days, series with changed, moved and deleted occurrence,
                                                  // COUNT, UNTIL, RDATE, reminders, color: same instances and fields in a second calendar
@Test fun secondImportAddsNothing()
@Test fun sameEventWithAnotherUidIsSkipped()      // same title, begin and rule
@Test fun sameTitleOnAnotherDayIsAdded()
@Test fun aBrokenEventLeavesNothingHalfWritten()  // failing exception → series removed again, failed = 1, the rest is there
@Test fun guestsAreReadButNotWritten()
@Test fun remindersBeyondTheMaximumOfTheCalendarAreCut()   // the smallest minutes stay
@Test fun twoThousandEventsInUnderAMinute()
// EventStoreTest
@Test fun createdEventGetsAUid()                  // UID_2445 set; a split series gets a new one
```

- [ ] **Step 2:** Gerätetests → FAIL
- [ ] **Step 3:** Umsetzen:
  - UID beim Lesen: `UID_2445`, sonst eine aus Kontoname und `_SYNC_ID` gerechnete, sonst eine aus Titel, Beginn, Zeitzone und Regel gerechnete (`UUID.nameUUIDFromBytes`). Nie aus der Termin-ID: Die vergibt ein anderes Handy noch einmal.
  - `EventStore.create` setzt ab jetzt eine zufällige UID; ebenso die neue Serie beim Teilen.
  - Lesen: alle Zeilen in einem Durchgang je Tabelle, nicht je Termin; `DELETED = 1` fällt weg, abgesagte Ausnahmen werden `deletedOccurrences`.
  - Schreiben: ein Termin mit Erinnerungen je `applyBatch`, gelöschte Termine einer Serie als `EXDATE`, geänderte danach über `CONTENT_EXCEPTION_URI` wie in Abschnitt 2. Scheitert eine Ausnahme, die eben angelegte Serie wieder löschen.
- [ ] **Step 4:** Gerätetests → PASS
- [ ] **Step 5:** Commit `Copy whole calendars out of and into Android`

### Task 7: Importieren und exportieren

**Files:** Create `ui/ImportScreen.kt`, `ui/ImportViewModel.kt`; Modify `ui/Screen.kt`, `ui/EventScreen.kt`, `ui/CalendarsScreen.kt`, `IntentRequest.kt`, `MainActivity.kt`, Manifest, Texte; Test `ui/ImportViewModelTest.kt`, Gerätetest `IntentRequestTest.kt`

**Interfaces:**
- Consumes: `IcsCodec`, `EventTransfer`, `OwnCalendars`, `defaultCalendar(…)`
- Produces:

```kotlin
sealed interface ImportTarget { data class Existing(val calendarId: Long); data class NewCalendar(val name: String) }
sealed interface ImportStep {
    data object Reading
    data class Preview(val total: Int, val unreadable: Int, val withGuests: Int, val target: ImportTarget)
    data class Running(val done: Int, val total: Int)
    data class Done(val count: ImportCount)
    data class Failed(val reason: ImportFailure)
}
enum class ImportFailure { NOT_ICS, EMPTY, TOO_LARGE, CANNOT_OPEN, NOT_STORED }     // over 20 MB: TOO_LARGE
// Screen gets  data class Import(val uri: String);  IntentRequest gets  data class ImportFile(val uri: Uri)
```

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun `preview writes nothing`()
@Test fun `a new calendar is only created when the import starts`()
@Test fun `a new calendar without a single event is removed again`()
@Test fun `starting twice imports once`()
@Test fun `without a writable calendar the target is a new one`()      // name from X-WR-CALNAME, else the file name
@Test fun `every failure has its own reason`()
// device test
@Test fun viewIcsFileOpensTheImport()                                  // content:// only; file:// and http:// → null
```

- [ ] **Step 2:** Tests → FAIL, umsetzen → PASS. Der Import läuft im ViewModel weiter, wenn man die Seite dreht.
- [ ] **Step 3:** Import: „Import ICS file“ / „ICS-Datei importieren“ in `CalendarsScreen` (`OpenDocument` mit `text/calendar`, `application/ics` und `application/octet-stream`) und Intent-Filter `VIEW` für `content` mit `text/calendar` und `application/ics`. Vorschau zeigt Anzahl, nicht lesbare, Zielkalender und bei Gästen „Guests are not added, so nobody gets an invitation.“ / „Gäste werden nicht eingetragen, damit niemand eine Einladung bekommt.“ Ergebnis: „12 added, 3 already there, 1 failed“ / „12 hinzugefügt, 3 schon vorhanden, 1 fehlgeschlagen“, Teile mit 0 fehlen.
- [ ] **Step 4:** Export: „Export as ICS“ / „Als ICS exportieren“ im Menü von `EventScreen` und je Kalender in `CalendarsScreen`, auch bei nur lesbaren. `CreateDocument("text/calendar")`, Vorschlag für den Dateinamen aus Titel oder Kalendername. Scheitert das Schreiben, die angefangene Datei löschen und es sagen.
- [ ] **Step 5:** Sichtprüfung: Datei aus der Dateien-App öffnen, in neuen Kalender importieren, Kalender wieder löschen; hell und dunkel, Schrift 200 %, Deutsch und Englisch.
- [ ] **Step 6:** Commit `Import and export ICS files`

### Task 8: Tägliche Sicherung

**Files:** Create `core/BackupRules.kt`, `backup/Backup.kt`, `backup/BackupFolder.kt`, `ui/BackupScreen.kt`; Modify `data/Settings.kt`, `DailyWork.kt`, `ui/Screen.kt`, `ui/CalendarsScreen.kt`, Texte; Test `core/BackupRulesTest.kt`, `backup/BackupTest.kt`, `data/SettingsTest.kt`

**Interfaces:**
- Consumes: `CalendarSource.calendars()`, `EventTransfer.readAll`, `IcsCodec.write`, `Notifier`-Muster aus Abschnitt 2
- Produces:

```kotlin
data class BackupFile(val calendarId: Long, val uri: String, val day: LocalDate)
data class BackupState(val folder: String? = null, val files: List<BackupFile> = emptyList(), val lastSuccess: Instant? = null,
                       val failingSince: LocalDate? = null, val warned: Boolean = false)      // device store
fun backupFileName(calendar: String, calendarId: Long, day: LocalDate): String   // clearcal-Privat-3-2026-12-23.ics
fun outdated(files: List<BackupFile>, calendarId: Long): List<BackupFile>        // all but the three newest days
fun shouldWarn(state: BackupState, today: LocalDate): Boolean                    // third failed day, once

interface BackupFolder {
    suspend fun create(name: String, content: ByteArray): String?   // null: failed; an unfinished file is removed
    suspend fun read(uri: String): ByteArray?
    suspend fun delete(uri: String): Boolean
}
class Backup(source: CalendarSource, transfer: EventTransfer, codec: IcsCodec, folder: (String) -> BackupFolder, state: BackupStore, warn: () -> Unit, now: () -> Now) {
    suspend fun run(manual: Boolean = false): BackupResult
}
interface BackupStore { val state: Flow<BackupState>; suspend fun update(change: (BackupState) -> BackupState) }
enum class BackupResult { DONE, OFF, ALREADY_TODAY, NO_CALENDAR_ACCESS, FOLDER_GONE, FAILED }
```

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun `file names are safe`()                       // "Arbeit/Büro: *neu*" → clearcal-Arbeit-Büro-neu-3-2026-12-23.ics; name over 60 characters cut; empty → "calendar"
@Test fun `the three newest days stay`()
@Test fun `the old file goes only after the new one was read back`()   // read differs → new file deleted, all old ones stay, FAILED
@Test fun `no calendar access writes and deletes nothing`()
@Test fun `a query failing halfway writes no file for that calendar`()  // readAll null → the others are still saved, result FAILED
@Test fun `an empty calendar keeps its old files`()
@Test fun `files of another phone stay`()               // same name and id in the folder, not in state.files → never deleted
@Test fun `two calendars with the same name`()
@Test fun `holidays and birthdays are left out, hidden calendars are not`()
@Test fun `a second run on the same day does nothing, by hand it replaces the file of the day`()
@Test fun `third failed day warns once`()               // days 1, 2 no, 3 yes, 4 no; after a success it can warn again
@Test fun `a file already gone counts as deleted`()
@Test fun `another folder starts with an empty list`()  // files in the old folder stay
@Test fun `backup state is kept in the device store`()
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*Backup*' --tests '*SettingsTest'` → FAIL
- [ ] **Step 3:** Umsetzen → PASS. `BackupFolder` über `DocumentsContract` ohne weitere Bibliothek, Freigabe mit `takePersistableUriPermission`. Verglichen wird Byte für Byte. Der Stand wird nach jedem Kalender gespeichert, damit ein Abbruch keine Datei vergisst.
- [ ] **Step 4:** `DailyWork` ruft nach den Feiertagen `Backup.run()`; ein Fehler im einen Teil hält den anderen nicht auf. Beim Öffnen der App zusätzlich, wenn die letzte Sicherung älter als 24 Stunden ist, denn manche Handys halten Hintergrundaufträge zurück.
- [ ] **Step 5:** `BackupScreen`: Schalter, Ordner mit „Change“ / „Ändern“, „Back up now“ / „Jetzt sichern“, letzte gelungene Sicherung, Fehler als Satz. Erklärung: „Every day clearcal saves each calendar as an ICS file and keeps the last 3. Anyone who can open the folder can read your events.“ / „clearcal sichert jeden Tag jeden Kalender als ICS-Datei und behält die letzten 3. Wer den Ordner öffnen kann, kann deine Termine lesen.“ Dazu, wie man wiederherstellt: über „ICS-Datei importieren“.
- [ ] **Step 6:** Mitteilung im Kanal „Backup“ / „Sicherung“: „No backup for 3 days“ / „Seit 3 Tagen keine Sicherung“, Antippen öffnet `BackupScreen`. `POST_NOTIFICATIONS` beim Einschalten anfragen, wenn sie noch fehlt; eine Ablehnung verhindert die Sicherung nicht.
- [ ] **Step 7:** Emulator, eigener Testordner: Lauf mit `adb -s emulator-5582 shell cmd jobscheduler run` auslösen; Ordner löschen → verständlicher Fehler; Kalenderzugriff entziehen → alte Dateien bleiben.
- [ ] **Step 8:** Commit `Back up calendars every day`

### Task 9: Abnahme und Unterlagen

**Files:** Modify `README.md`, `GLOSSARY.md`, `docs/superpowers/plans/2026-12-22-mvp-hauptplan.md`, `docs/superpowers/plans/2026-12-22-geburtstage.md`; im Projektordner Changelog, Funktionen, Entscheidungen, Steckbrief

- [ ] **Step 1:** `./gradlew testDebugUnitTest lintDebug assembleRelease` und alle Gerätetests → grün. `aapt2 dump badging`: gegenüber Abschnitt 2 neu nur `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE` und die von AndroidX selbst erzeugte `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- [ ] **Step 2:** Rundlauf: Testkalender mit Serien und Ausnahmen sichern, Kalender löschen, aus der Sicherung in einen neuen importieren → alle Termine gleich. Dasselbe mit einer verkleinerten Debug-Version (`isMinifyEnabled` vorübergehend an, nicht committen).
- [ ] **Step 3:** Eine exportierte Datei in Google Kalender im Browser und in Thunderbird öffnen: Uhrzeiten, Serie und Ausnahme stimmen. In den Google-Testkalender importieren, abgleichen lassen, noch einmal importieren → nichts doppelt.
- [ ] **Step 4:** Sicherung in einen Ordner einer Cloud-App, wenn eine auf dem Emulator eingerichtet ist; sonst bittet die Sitzung Timo, es auf dem Handy zu prüfen. Bis dahin steht in den Unterlagen „mit Cloud-Ordner nicht geprüft“.
- [ ] **Step 5:** Bremens und Nordrhein-Westfalens Feiertagsgesetz noch einmal in der geltenden Fassung nachlesen (siehe Aufgabe 2). Feiertage in allen vier Ansichten und in clearlauncher; Landwechsel; aus → Kalender ist weg.
- [ ] **Step 6:** Unabhängige Prüfung des ganzen Zweigs (`superpowers:requesting-code-review`), Befunde beheben.
- [ ] **Step 7:** Testkalender, Testordner und Zweig `nachweis-3` löschen. Unterlagen nachführen: Stand im Hauptbauplan; im Geburtstagsplan `OwnCalendars.findOrCreate(BIRTHDAYS, …)`, vorhandenes WorkManager und `DailyWork` eintragen; in `GLOSSARY.md` bei Backup ergänzen, dass leere Kalender ausgelassen werden. Commit `Document section 3`.
- [ ] **Step 8:** `superpowers:finishing-a-development-branch`: Zusammenführen und Push erst nach Timos Ja.

## Was von Timo gebraucht wird

| Wann | Was |
| --- | --- |
| Aufgabe 1 | Ja zum Herunterladen des Android-8.0-Abbilds für einen eigenen, dritten Emulator; auf dem PC liegt nur Android 16. Die Größe nennt die Sitzung vorher. |
| Aufgabe 9 | der Google-Testkalender aus Abschnitt 2; ein Blick auf die Sicherung im Cloud-Ordner |

## Abgleich mit Entwurf und Hauptbauplan

| Teil | Aufgabe |
| --- | --- |
| Nachweis ical4j | 1 |
| 3.1 Lokaler Kalender | 3 |
| 3.2 Feiertage | 2 und 4 |
| 3.3 Geburtstage | eigener Plan, danach |
| 3.4 ICS lesen und schreiben | 5 und 6 |
| 3.5 Importieren und exportieren | 7 |
| 3.6 Tägliche Sicherung | 8 |

Nicht hier: Schulferien und Feiertage anderer Länder (nach 1.0), geführter erster Start (Abschnitt 5), Termin teilen (nach 1.0).
