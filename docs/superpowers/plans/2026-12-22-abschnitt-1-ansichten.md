# clearcal Abschnitt 1: Kalender lesen und vier Ansichten – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Eine installierbare Debug-App, die alle Termine der Handy-Kalender in Monat, Woche, Tag und Agenda zeigt; Kalender lassen sich einzeln ausblenden.

**Architecture:** Ein reiner Kotlin-Kern (`core/`, ohne Android-Importe) rechnet mit Tagen, Wochen und Überschneidungen. `data/` liest den Kalenderspeicher von Android und die Einstellungen. `CalendarViewModel` verbindet beides, die Compose-Ansichten in `ui/` holen sich je Seite ihren Datumsbereich.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, DataStore, `java.time`, JUnit 4, kotlinx-coroutines-test. Versionen aus `clearsum/gradle/libs.versions.toml`.

**Spec:** `docs/superpowers/specs/2026-12-22-mvp-design.md`

**Status:** freigegeben von Timo am 22.12.2026, noch nicht gebaut. Der Bau beginnt erst auf Timos Ansage. Rahmen: `2026-12-22-mvp-hauptplan.md`.

## Global Constraints

- Paket `eu.clearcal.app`, Debug-Version `eu.clearcal.app.debug` mit dem Namen „dev clearcal“; minSdk 26, targetSdk und compileSdk wie clearsum.
- Einzige Berechtigung in diesem Abschnitt: `READ_CALENDAR`. Kein `INTERNET`, kein `WRITE_CALENDAR`.
- Texte Englisch (`values`) und Deutsch (`values-de`), nie fest im Code. Layout mit start/end, `supportsRtl="true"`.
- Farben nur über `LocalClearColors` aus dem clear-design, hell und dunkel. Kalenderfarben kommen vom Kalender.
- Begriffe im Code nach `GLOSSARY.md`: Phone calendar, Event, Occurrence, Agenda.
- Kein Plus-Knopf, keine Suche und keine Detailansicht: Knöpfe erscheinen erst, wenn sie etwas tun (Abschnitte 2 und 5).
- Emulator `emulator-5582`, adb immer mit `-s emulator-5582`, vor dem Tippen die App im Vordergrund prüfen, Systemeinstellungen danach zurückstellen.
- Auf diesem Emulator ist das Google-Konto des Inhabers angemeldet. Kalender und Kontakte dort sind vermutlich echt: nie ändern oder löschen, Testtermine nur im eigenen lokalen Kalender `clearcal-test`. Screenshots mit echten Terminen nie committen.
- Arbeit auf dem Zweig `abschnitt-1`, Commit-Texte auf Englisch, Autor Timo Genzen.

## Review Focus

1. Ganztägiger Termin auf einem Handy westlich von UTC (New York): steht am richtigen Tag, nicht am Vortag (Aufgabe 2).
2. Termin in der Nacht der Zeitumstellung: sichtbar, mit positiver Höhe (Aufgabe 4).
3. Termin bis Mitternacht, ohne Dauer oder über mehrere Tage: erscheint an genau den richtigen Tagen (Aufgabe 2).
4. Kalenderzugriff dauerhaft abgelehnt oder im Betrieb entzogen: Hinweis mit Weg in die Einstellungen, kein Absturz (Aufgaben 5 und 6).
5. App bleibt über Mitternacht oder einen Zeitzonenwechsel offen: „Heute“ wandert mit (Aufgabe 6).

## Dateien

| Datei unter `app/src/main/java/eu/clearcal/app/` | Aufgabe |
| --- | --- |
| `core/Model.kt` | `PhoneCalendar`, `Occurrence`, `Span`, Gruppieren nach Tagen |
| `core/Weeks.kt` | Wochenstart, Kalenderwoche, Monatsraster, Seitenzahlen fürs Blättern |
| `core/DayLayout.kt` | Überschneidungen nebeneinander |
| `data/CalendarSource.kt` | Lesen aus `CalendarContract`, Änderungen melden |
| `data/Settings.kt` | Einstellungen in DataStore |
| `CalendarViewModel.kt`, `MainActivity.kt` | Zustand, Einstieg |
| `ui/AppScreen.kt`, `ui/PermissionScreen.kt` | Rahmen mit Leiste unten, Kalenderzugriff |
| `ui/MonthView.kt`, `ui/TimeGridView.kt`, `ui/AgendaView.kt` | Ansichten; Woche und Tag teilen sich das Stundenraster |
| `ui/OccurrenceRow.kt`, `ui/Format.kt` | Terminzeile, Datum und Uhrzeit |
| `ui/CalendarsScreen.kt` | Kalenderliste und Einstellungen |
| `ui/theme/Theme.kt` | Farben wie clearsum |

---

### Task 1: Gerüst

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/`, `gradlew`, `gradlew.bat`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `keystore/debug.keystore`, `MainActivity.kt`, `ui/theme/Theme.kt`, `README.md`
- Create: `app/src/main/res/` mit `values/{strings,colors,themes}.xml`, `values-de/strings.xml`, `values-night/colors.xml`, `resources.properties`, `xml/{backup_rules,data_extraction_rules}.xml`; `app/src/debug/res/values/strings.xml`
- Vorhanden, nicht ändern: Launcher-Ressourcen unter `app/src/main/res`

**Interfaces:**
- Produces: `ClearCalTheme(darkTheme: Boolean, content)`, `LocalClearColors`, `ClearColors` wie in clearsum.

- [ ] **Step 1:** Zweig `abschnitt-1` anlegen. Gradle-Dateien und Wrapper aus `C:\Users\localuser\code\clearsum` übernehmen, Namen auf clearcal ändern. Room und KSP weglassen (kommen mit dem Sync), `libs.coroutines.test` als `testImplementation` ergänzen.
- [ ] **Step 2:** Eigenen Debug-Schlüssel mit `keytool` erzeugen (Alias `androiddebugkey`, Passwort `android`, 10000 Tage). Nicht den von clearsum kopieren.
- [ ] **Step 3:** Manifest mit `READ_CALENDAR`, `MainActivity` als Launcher, zusätzlich `CATEGORY_APP_CALENDAR`. `colors.xml` nur mit `page` wie clearsum, den Icon-Hintergrund bringen die vorhandenen Dateien mit.
- [ ] **Step 4:** Sicherungsregeln: Beide Dateien schließen `file`/`datastore/device.preferences_pb` aus, bei `data-extraction-rules` für Cloud und Geräteumzug. Grund: Darin stehen Kalender-IDs, die auf einem anderen Handy andere Kalender meinen.
- [ ] **Step 5:** `MainActivity` zeigt „clearcal“ im Theme. README nach dem Muster von clearsum, mit demselben Lizenzabsatz.
- [ ] **Step 6:** `./gradlew assembleDebug` → BUILD SUCCESSFUL. Mit `aapt2 dump badging` prüfen: Paket `eu.clearcal.app.debug`, Label „dev clearcal“, einzige `uses-permission` von uns `READ_CALENDAR`.
- [ ] **Step 7:** Commit `Add project scaffold`

### Task 2: Termine und Tage

**Files:** Create `core/Model.kt`; Test `app/src/test/java/eu/clearcal/app/core/ModelTest.kt`

**Interfaces:**
- Produces:

```kotlin
data class PhoneCalendar(val id: Long, val name: String, val accountName: String, val accountType: String, val color: Int, val visibleInSystem: Boolean)

sealed interface Span {
    data class AllDay(val first: LocalDate, val last: LocalDate) : Span   // last inclusive
    data class Timed(val begin: Instant, val end: Instant) : Span
}
data class Occurrence(val eventId: Long, val calendarId: Long, val title: String, val location: String,
                      val color: Int, val calendarColor: Int, val span: Span)

fun spanOf(beginMillis: Long, endMillis: Long, allDay: Boolean): Span      // all-day values are read in UTC
fun Span.days(zone: ZoneId): ClosedRange<LocalDate>
fun groupByDay(occurrences: List<Occurrence>, from: LocalDate, to: LocalDate, zone: ZoneId): Map<LocalDate, List<Occurrence>>
fun calendarDots(day: List<Occurrence>): List<Int>
```

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun `all-day stays on its day west of UTC`() {
    val s = spanOf(ms("2026-12-24T00:00:00Z"), ms("2026-12-25T00:00:00Z"), allDay = true)
    assertEquals(d("2026-12-24")..d("2026-12-24"), s.days(ZoneId.of("America/New_York")))
}
@Test fun `event ending at midnight does not touch the next day`() =
    assertEquals(d("2026-12-22")..d("2026-12-22"), timed("2026-12-22T20:00", "2026-12-23T00:00").days(BERLIN))
@Test fun `event without duration keeps its day, also at midnight`() =
    assertEquals(d("2026-12-22")..d("2026-12-22"), timed("2026-12-22T00:00", "2026-12-22T00:00").days(BERLIN))
@Test fun `end before begin counts as no duration`() =
    assertEquals(d("2026-12-22")..d("2026-12-22"), timed("2026-12-22T10:00", "2026-12-21T10:00").days(BERLIN))
@Test fun `multi-day event appears on every day inside the range only`() {
    val o = occ(timed("2026-12-22T22:00", "2026-12-25T01:00"))
    assertEquals(setOf(d("2026-12-23"), d("2026-12-24")), groupByDay(listOf(o), d("2026-12-23"), d("2026-12-24"), BERLIN).keys)
}
@Test fun `all-day first, then by begin, then by title`()   // input: "B" 09:00, "A" 09:00, "Z" 08:00, "Urlaub" all-day → Urlaub, Z, A, B
@Test fun `one dot per calendar, three at most`()           // calendars 1,1,2,3,4 → colors of 1,2,3
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*ModelTest'` → schlägt fehl (nicht auflösbar)
- [ ] **Step 3:** Signaturen oben umsetzen. Tage ohne Termin fehlen in der Map, die Schlüssel sind aufsteigend.
- [ ] **Step 4:** Test erneut → PASS
- [ ] **Step 5:** Commit `Add occurrence model and day grouping`

### Task 3: Wochen, Monatsraster, Blättern

**Files:** Create `core/Weeks.kt`; Test `core/WeeksTest.kt`

**Interfaces:**
- Produces:

```kotlin
data class WeekRule(val firstDay: DayOfWeek, val fields: WeekFields)
fun weekRule(chosen: DayOfWeek?, locale: Locale): WeekRule   // null = region
fun WeekRule.startOfWeek(day: LocalDate): LocalDate
fun WeekRule.weekNumber(day: LocalDate): Int                 // number of the week that contains day
fun WeekRule.monthGrid(month: YearMonth): List<LocalDate>    // always 42 days, so the list below never jumps

object Pages {                                               // 1900-01-01 to 2100-12-31
    fun monthPage(m: YearMonth): Int;             fun month(page: Int): YearMonth;             val monthCount: Int
    fun dayPage(d: LocalDate): Int;               fun day(page: Int): LocalDate;               val dayCount: Int
    fun weekPage(d: LocalDate, r: WeekRule): Int; fun weekStart(page: Int, r: WeekRule): LocalDate; val weekCount: Int
}
```

Montag als Wochenstart zählt nach ISO 8601, sonst gilt `WeekFields.of(firstDay, minimalDaysInFirstWeek der Region)`.

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun `region decides unless chosen`() {
    assertEquals(MONDAY, weekRule(null, Locale.GERMANY).firstDay)
    assertEquals(SUNDAY, weekRule(null, Locale.US).firstDay)
    assertEquals(MONDAY, weekRule(MONDAY, Locale.US).firstDay)
}
@Test fun `ISO weeks at the turn of the year`() {
    val r = weekRule(null, Locale.GERMANY)
    assertEquals(52, r.weekNumber(d("2026-12-22")))
    assertEquals(53, r.weekNumber(d("2027-01-03")))
    assertEquals(1, r.weekNumber(d("2027-01-04")))
}
@Test fun `Monday start counts ISO weeks even in the US`() =
    assertEquals(53, weekRule(MONDAY, Locale.US).weekNumber(d("2026-12-28")))
@Test fun `US weeks`() {
    val r = weekRule(null, Locale.US)
    assertEquals(52, r.weekNumber(d("2026-12-20"))); assertEquals(1, r.weekNumber(d("2026-12-27")))
}
@Test fun `month grid`() {
    val g = weekRule(null, Locale.GERMANY).monthGrid(YearMonth.of(2026, 12))
    assertEquals(42, g.size); assertEquals(d("2026-11-30"), g.first()); assertEquals(d("2027-01-10"), g.last())
}
@Test fun `pages go there and back`()   // month, day and week for 1900-01-01, 2026-12-22, 2100-12-31; week with Monday, Saturday, Sunday start
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*WeeksTest'` → FAIL
- [ ] **Step 3:** Umsetzen. Woche 0 ist die Woche, in der der 01.01.1900 liegt.
- [ ] **Step 4:** Test → PASS
- [ ] **Step 5:** Commit `Add week rules, month grid and paging`

### Task 4: Überschneidungen im Stundenraster

**Files:** Create `core/DayLayout.kt`; Test `core/DayLayoutTest.kt`

**Interfaces:**
- Consumes: `Occurrence`, `Span` (Task 2)
- Produces:

```kotlin
data class Placed(val occurrence: Occurrence, val startMinute: Int, val endMinute: Int, val column: Int, val columns: Int)
fun layoutDay(occurrences: List<Occurrence>, day: LocalDate, zone: ZoneId): List<Placed>   // timed ones only
```

Minuten sind Uhrzeit am Tag (0 bis 1440), am Tagesrand abgeschnitten, mindestens 30 Minuten hoch. Termine, die sich direkt oder über andere überlappen, bilden eine Gruppe und teilen sich `columns`. Jeder Termin nimmt die erste freie Spalte.

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun `side by side when overlapping`()        // 9–11, 10–12 → columns 2, column 0 and 1
@Test fun `touching events do not overlap`()       // 9–10, 10–11 → columns 1 each
@Test fun `free column is used again`()            // 9–12, 9–10, 10–11 → columns 2, third in column 1
@Test fun `cut at midnight`()                      // 22.12. 22:00 – 23.12. 02:00 → on 22: 1320..1440, on 23: 0..120
@Test fun `short event at the end of the day`()    // 23:50–23:55 → 1410..1440
@Test fun `spring clock change`()                  // Berlin 2027-03-28 01:30–03:30 → 90..210
@Test fun `autumn clock change`()                  // Berlin 2026-10-25 02:30+02:00 – 02:15+01:00 → 150..180
@Test fun `all-day events are left out`()
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*DayLayoutTest'` → FAIL
- [ ] **Step 3:** Umsetzen
- [ ] **Step 4:** Test → PASS
- [ ] **Step 5:** Commit `Lay out overlapping occurrences`

### Task 5: Kalender lesen und Einstellungen

**Files:** Create `data/CalendarSource.kt`, `data/Settings.kt`; Test `data/SettingsTest.kt`

**Interfaces:**
- Consumes: Task 2
- Produces:

```kotlin
interface CalendarSource {
    val changes: Flow<Unit>                               // emits once at the start, then on every provider change
    suspend fun calendars(): List<PhoneCalendar>
    suspend fun occurrences(from: LocalDate, to: LocalDate, zone: ZoneId): List<Occurrence>
}
class PhoneCalendarSource(context: Context) : CalendarSource

enum class ViewKind { MONTH, WEEK, DAY, AGENDA }
data class Settings(val lastView: ViewKind = ViewKind.MONTH, val weekStart: DayOfWeek? = null,
                    val showWeekNumbers: Boolean = true, val hiddenCalendars: Set<Long>? = null)   // null = never chosen
interface SettingsStore { val settings: Flow<Settings>; suspend fun update(change: (Settings) -> Settings) }
class DataStoreSettings(settings: DataStore<Preferences>, device: DataStore<Preferences>) : SettingsStore
```

- [ ] **Step 1: Test schreiben:** `settings survive a round trip` (alle Felder gesetzt), `unknown stored view falls back to MONTH`, `hidden calendars go to the device store only`. DataStore dafür mit `PreferenceDataStoreFactory` auf eine Datei aus `TemporaryFolder`.
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*SettingsTest'` → FAIL
- [ ] **Step 3:** `Settings.kt` umsetzen: `hiddenCalendars` in den Speicher `device`, alles andere in `settings`. Test → PASS
- [ ] **Step 4:** `PhoneCalendarSource` umsetzen:
  - `CalendarContract.Instances`, Bereich an beiden Enden um einen Tag erweitert (ganztägige Termine stehen in UTC), danach über `Span.days` auf `from..to` gefiltert.
  - Farbe aus `DISPLAY_COLOR`, Kalenderfarbe aus `CALENDAR_COLOR`, beide mit voller Deckkraft (`or 0xFF000000`). Abgesagte Termine (`STATUS_CANCELED`) fallen weg. Fehlender Titel oder Ort wird `""`.
  - `changes` über einen `ContentObserver` auf `CalendarContract.CONTENT_URI`, mehrere Meldungen innerhalb von 300 ms zusammengefasst.
  - Lesen auf `Dispatchers.IO`. `SecurityException` und ein leerer Cursor (`null`) ergeben eine leere Liste.
- [ ] **Step 5:** `./gradlew assembleDebug` → BUILD SUCCESSFUL. Der Provider-Zugriff selbst wird in Aufgabe 6 im Emulator geprüft.
- [ ] **Step 6:** Commit `Read phone calendars and store settings`

### Task 6: Zustand, Kalenderzugriff, Rahmen

**Files:** Create `CalendarViewModel.kt`, `ui/AppScreen.kt`, `ui/PermissionScreen.kt`, `ui/Format.kt`; Modify `MainActivity.kt`, Texte; Test `CalendarViewModelTest.kt`

**Interfaces:**
- Consumes: Tasks 2, 3, 5
- Produces:

```kotlin
data class Now(val time: Instant, val zone: ZoneId) { val today: LocalDate }
class CalendarViewModel(source: CalendarSource, store: SettingsStore, now: () -> Now) : ViewModel() {
    val settings: StateFlow<Settings?>            // null until loaded, so the start view does not flicker
    val calendars: StateFlow<List<PhoneCalendar>>
    val now: StateFlow<Now>
    val selectedDay: StateFlow<LocalDate>         // shared by all views
    fun days(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, List<Occurrence>>>
    fun isShown(calendar: PhoneCalendar, settings: Settings): Boolean
    fun select(day: LocalDate); fun goToToday(); fun show(view: ViewKind)
    fun setCalendarShown(id: Long, shown: Boolean); fun setWeekStart(day: DayOfWeek?); fun setShowWeekNumbers(show: Boolean)
    fun refresh()                                 // reads time, zone and calendars again
}
@Composable fun AppScreen(viewModel: CalendarViewModel, onOpenCalendars: () -> Unit)
```

- [ ] **Step 1: Tests schreiben** (mit Fakes für Quelle und Speicher, `Dispatchers.setMain`)

```kotlin
@Test fun `hidden calendars are left out`()
@Test fun `calendars hidden in the system start hidden, own choice wins afterwards`()   // hiddenCalendars == null → visibleInSystem decides
@Test fun `a provider change reloads the days`()
@Test fun `today moves on after midnight and follows when it was selected`()            // 23:59 → 00:01, selectedDay was today
@Test fun `another selected day stays after midnight`()
@Test fun `a new time zone regroups the days`()                                         // event 2026-12-22T23:30Z: Berlin 23rd, New York 22nd
@Test fun `the last view is stored`()
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*CalendarViewModelTest'` → FAIL
- [ ] **Step 3:** ViewModel umsetzen. clearcal ändert `VISIBLE` im Kalenderspeicher nie, sonst verschwänden Kalender auch in Google Kalender. Test → PASS
- [ ] **Step 4:** `PermissionScreen`: ein Satz, wozu der Zugriff dient, und der Knopf „Allow access“ / „Zugriff erlauben“. Lehnt der Nutzer so ab, dass Android nicht mehr fragt, öffnet der Knopf die App-Einstellungen und heißt „Open settings“ / „Einstellungen öffnen“. Bei jedem `onResume` neu prüfen. Die Auswahlseite mit drei Wegen kommt in Abschnitt 5.
- [ ] **Step 5:** `AppScreen`: oben Monat und Jahr, „Today“ / „Heute“ und ein Menü mit „Calendars“ / „Kalender“; unten vier Einträge Month, Week, Day, Agenda / Monat, Woche, Tag, Agenda mit eigenen Vektor-Icons. Start mit `lastView`, Ansichten zunächst als leere Flächen. `refresh()` bei `onResume`, zu jeder vollen Minute und bei `ACTION_TIMEZONE_CHANGED`.
- [ ] **Step 6:** `Format.kt`: Uhrzeit nach der 12/24-Stunden-Einstellung des Handys, Datum nach App-Sprache.
- [ ] **Step 7:** Im Emulator installieren und prüfen: Zugriff erlauben, ablehnen, zweimal ablehnen, bei laufender App per `adb -s emulator-5582 shell pm revoke eu.clearcal.app.debug android.permission.READ_CALENDAR` entziehen und wieder öffnen → kein Absturz (`logcat` ohne `FATAL EXCEPTION`).
- [ ] **Step 8:** „dev clearcal“ nach der ersten Installation über den App-Drawer von clearlauncher auf den Startbildschirm legen, oben ins Raster hinter die letzte Dev-App. Vorhandene Symbole nicht verschieben, per Screenshot prüfen.
- [ ] **Step 9:** Commit `Add app frame, calendar permission and state`

### Task 7: Monat

**Files:** Create `ui/MonthView.kt`, `ui/OccurrenceRow.kt`; Modify `ui/AppScreen.kt`

**Interfaces:**
- Consumes: `days`, `selectedDay`, `monthGrid`, `Pages`, `calendarDots`
- Produces: `@Composable fun MonthView(viewModel: CalendarViewModel)`, `@Composable fun OccurrenceRow(occurrence: Occurrence, day: LocalDate, zone: ZoneId)`

- [ ] **Step 1:** `HorizontalPager` über `Pages.month`; Raster mit 6 Zeilen, Wochentage oben, Kalenderwoche am Zeilenanfang nur bei `showWeekNumbers`. Tage anderer Monate blasser, heute gefüllt mit `action`/`onAction`, gewählter Tag mit Rahmen `mark`.
- [ ] **Step 2:** Unter dem Raster Datum und Termine des gewählten Tages, für sich scrollbar; ohne Termine „No events“ / „Keine Termine“. Blättern wählt den Ersten des neuen Monats, im aktuellen Monat heute. Antippen eines Tages aus dem Nachbarmonat blättert dorthin.
- [ ] **Step 3:** `OccurrenceRow`: Farbstrich, Uhrzeit oder „All day“ / „Ganztägig“, Titel (leer: „(No title)“ / „(Ohne Titel)“), Ort. Bei mehrtägigen Terminen zeigt der erste Tag den Beginn, der letzte „until 01:00“ / „bis 01:00“, die Tage dazwischen „All day“.
- [ ] **Step 4:** Jeder Tag hat eine Ansage für TalkBack: volles Datum und Zahl der Termine (`plurals`), dazu heute und gewählt.
- [ ] **Step 5:** Testdaten im Emulator anlegen: lokaler Kalender `clearcal-test` per `adb shell content insert` mit `caller_is_syncadapter=true`, darin je ein Termin normal, ganztägig, über drei Tage, ohne Titel und drei sich überschneidende. Screenshot hell und dunkel ansehen, Termine und Punkte mit den Testdaten vergleichen.
- [ ] **Step 6:** Commit `Add month view`

### Task 8: Woche und Tag

**Files:** Create `ui/TimeGridView.kt`; Modify `ui/AppScreen.kt`

**Interfaces:**
- Consumes: `layoutDay`, `Pages`, `days`, `now`
- Produces: `@Composable fun TimeGridView(viewModel: CalendarViewModel, dayCount: Int)` mit `dayCount` 7 oder 1

- [ ] **Step 1:** Pager über `Pages.weekStart` oder `Pages.day`. Kopf mit Wochentag und Datum, in der Woche bei `showWeekNumbers` die Kalenderwoche. Darunter ganztägige Termine: höchstens drei Zeilen, danach „+2“, Antippen klappt auf.
- [ ] **Step 2:** Raster 0 bis 24 Uhr, 56 dp je Stunde, Uhrzeiten am Anfang. Start bei der aktuellen Uhrzeit minus einer Stunde; die Scroll-Position bleibt beim Blättern gleich.
- [ ] **Step 3:** Termine nach `Placed` zeichnen, Fläche in Terminfarbe, Schrift schwarz oder weiß, je nachdem, was mehr Kontrast hat. Linie für jetzt nur am heutigen Tag, in `error`.
- [ ] **Step 4:** Antippen eines Tageskopfs in der Woche öffnet diesen Tag.
- [ ] **Step 5:** Emulator: Testdaten in Woche und Tag, Überschneidungen nebeneinander, dreitägiger Termin an allen Tagen. Screenshots ansehen.
- [ ] **Step 6:** Commit `Add week and day view`

### Task 9: Agenda

**Files:** Create `ui/AgendaView.kt`; Modify `ui/AppScreen.kt`, `CalendarViewModel.kt`, `CalendarViewModelTest.kt`

**Interfaces:**
- Consumes: `days`, `OccurrenceRow`
- Produces: `val agendaEnd: StateFlow<LocalDate>`, `fun extendAgenda()`, `@Composable fun AgendaView(viewModel: CalendarViewModel)`

- [ ] **Step 1: Test schreiben:** `agenda starts with 90 days and grows by 90`, `agenda stops after five years`
- [ ] **Step 2:** Test ausführen → FAIL
- [ ] **Step 3:** `agendaEnd` umsetzen → PASS
- [ ] **Step 4:** `LazyColumn` ab heute mit haftenden Tagesköpfen („Today“ / „Heute“, „Tomorrow“ / „Morgen“, sonst Datum). Leere Tage fehlen. Am Ende der Liste `extendAgenda()`; ein leerer Zeitraum lädt weiter, bis Termine kommen oder fünf Jahre erreicht sind. Gibt es gar keine Termine: „No upcoming events“ / „Keine kommenden Termine“.
- [ ] **Step 5:** Emulator: ein Testtermin in 200 Tagen erscheint beim Scrollen. „Heute“ springt an den Anfang.
- [ ] **Step 6:** Commit `Add agenda view`

### Task 10: Kalenderliste und Einstellungen

**Files:** Create `ui/CalendarsScreen.kt`; Modify `MainActivity.kt`, Texte

**Interfaces:**
- Consumes: `calendars`, `isShown`, `setCalendarShown`, `setWeekStart`, `setShowWeekNumbers`
- Produces: `@Composable fun CalendarsScreen(viewModel: CalendarViewModel, onBack: () -> Unit)`

- [ ] **Step 1:** Kalender nach Konto gruppiert (Kontoname als Überschrift, `ACCOUNT_TYPE_LOCAL` als „On this phone“ / „Auf diesem Handy“), je Zeile Farbe, Name und Schalter. Die ganze Zeile ist antippbar.
- [ ] **Step 2:** Ohne Kalender ein Hinweis, dass auf dem Handy noch keiner eingerichtet ist. Anlegen kommt in Abschnitt 3.
- [ ] **Step 3:** Darunter „Week starts on“ / „Woche beginnt am“ (Region, Montag, Samstag, Sonntag) und „Week numbers“ / „Kalenderwochen“. Dann Version, Copyright und Lizenztext wie in clearsum.
- [ ] **Step 4:** Zurück-Geste und Zurück-Pfeil führen zur vorherigen Ansicht.
- [ ] **Step 5:** Emulator: `clearcal-test` ausblenden → Termine fehlen in allen vier Ansichten, App neu starten → bleibt ausgeblendet. Wochenstart Sonntag → Monat und Woche beginnen mit Sonntag.
- [ ] **Step 6:** Commit `Add calendar list and settings`

### Task 11: Abnahme und Unterlagen

**Files:** Modify `README.md`; in Drive `clearcal-changelog.md`, `clearcal-funktionen.md`, `clearcal-entscheidungen.md`, `clearcal.md`

- [ ] **Step 1:** `./gradlew testDebugUnitTest lintDebug assembleRelease` → alles grün, Lint ohne neue Fehler.
- [ ] **Step 2:** Im Emulator jede Ansicht prüfen: Deutsch und Englisch, hell und dunkel, Schriftgröße 200 %, Querformat, 12-Stunden-Uhr, `America/New_York` (Testtermin am 24.12. ganztägig bleibt am 24.) und Layout von rechts nach links. Danach alles zurückstellen.
- [ ] **Step 3:** Nur den Testkalender `clearcal-test` wieder löschen, andere Kalender im Emulator nicht anfassen.
- [ ] **Step 4:** Changelog, Funktionsliste, Steckbrief und „Nächste Schritte“ nachführen; Commit `Document section 1`.
- [ ] **Step 5:** `superpowers:finishing-a-development-branch`: Zusammenführen in `main` und Push erst nach Timos Ja.
