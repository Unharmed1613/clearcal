# clearcal Abschnitt 2: Termine ansehen, anlegen, ändern, erinnern – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (recommended here) or superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Termine in clearcal ansehen, per Text oder Formular anlegen, ändern, löschen und daran erinnert werden, sodass clearcal im Alltag mit Google und DAVx⁵ nutzbar ist.

**Architecture:** Texterkennung, Wiederholungsregeln, Formularzustand, Abgleich fremder Änderungen und fällige Erinnerungen sind reines Kotlin in `core/`. Nur `data/EventStore.kt` schreibt in den Kalenderspeicher, zusammengehörige Schritte immer in einem `applyBatch`. Android weckt clearcal für Erinnerungen; welche fällig sind, rechnet clearcal selbst.

**Tech Stack:** wie Abschnitt 1, keine neue Bibliothek in der App. Nur für Gerätetests: `androidx.test:runner` und `rules` 1.7.0, `androidx.test.ext:junit` 1.3.0 (wie clearcontacts).

**Spec:** `docs/superpowers/specs/2026-12-22-mvp-design.md`, Abschnitte „Termin anlegen und ändern“ und „Erinnerungen“

**Status:** freigegeben von Timo am 23.12.2026, samt der sieben Punkte unten. Noch nicht gebaut. Rahmen: `2026-12-22-mvp-hauptplan.md`, Abschnitt 2.

**Bauweise:** wie bei den Geburtstagen `superpowers:executing-plans`, alle Aufgaben nacheinander in einer Sitzung, am Ende eine unabhängige Prüfung des ganzen Zweigs.

## Neu gegenüber Entwurf und Hauptbauplan

Freigegeben von Timo am 23.12.2026.

1. **Nur Uhrzeit getippt, anderer Tag gewählt:** Ist im Kalender der 30.12. gewählt und man tippt „Anruf 16 Uhr“, bleibt es beim 30.12. Der Entwurf sagt „heute“; das gilt weiter, solange heute gewählt ist. Sonst spränge der Termin unbemerkt vom gewählten Tag weg.
2. **Texterkennung nur bei neuen Terminen.** Beim Umbenennen eines vorhandenen Termins soll sich nie das Datum ändern.
3. **Schon einzeln geänderter Termin einer Serie:** Ändern gilt nur für ihn. Löschen bietet alle drei Möglichkeiten.
4. **Neue Zeit oder Wiederholung für „alle“ oder „alle folgenden“** setzt einzeln geänderte und einzeln gelöschte Termine dieses Teils zurück. Die Rückfrage nennt ihre Zahl.
5. **Termine mit Gästen:** Einladungen anderer zeigt clearcal nur an, außer Gäste dürfen ändern. Bei eigenen Terminen mit Gästen fehlen „dieser und alle folgenden“ und der Kalenderwechsel, weil dabei die Gästeliste verloren ginge.
6. **Fällige Erinnerungen rechnet clearcal aus Terminen und `Reminders`**, statt `CalendarAlerts` zu lesen und zu ändern. Diese Tabelle teilen sich alle Kalender-Apps, und sie ist nach langem Ausschalten womöglich lückenhaft.
7. **Terminfarbe** nur, wo sie erhalten bleibt: wenn das Konto eigene Terminfarben anbietet oder der Kalender lokal ist.

## Global Constraints

- Paket `eu.clearcal.app`, Debug `eu.clearcal.app.debug` („dev clearcal“), minSdk 26. Begriffe nach `GLOSSARY.md`: Event, Series, Occurrence, Reminder, Default calendar, Quick entry.
- Neue Berechtigungen, nur diese: `WRITE_CALENDAR`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`. Kein `INTERNET`, keine genauen Wecker.
- Texte Englisch (`values`) und Deutsch (`values-de`), nie fest im Code. Layout mit start/end. Farben über `LocalClearColors`. Antippbares mindestens 48 dp hoch.
- Kein Schreibzugriff ohne Test, der belegt, dass nichts anderes am Termin verändert wurde.
- Kalender-IDs und der Stand der Erinnerungen liegen im Speicher `device`, der nicht in die Android-Sicherung geht.
- Kalender und Kontakte auf `emulator-5582` sind vermutlich echt. Geschrieben wird nur in Kalender, deren Name mit `clearcal-test` beginnt. Nichts Echtes ins öffentliche Repo, auch keine Screenshots.
- adb immer mit `-s emulator-5582`. Sichtprüfung auf dem eigenen virtuellen Bildschirm (`.superpowers/emulator/v.sh`), weil andere Sitzungen denselben Emulator nutzen.
- **Nie `connectedAndroidTest`:** Es deinstalliert danach „dev clearcal“ samt Symbol auf dem Startbildschirm. Gerätetests laufen so:

```bash
./gradlew installDebug installDebugAndroidTest   # vorher ANDROID_SERIAL=emulator-5582 setzen
adb -s emulator-5582 shell am instrument -w eu.clearcal.app.debug.test/androidx.test.runner.AndroidJUnitRunner
```

- Zweig `abschnitt-2`, Commit-Texte auf Englisch, Autor Timo Genzen.

## Review Focus

1. Formular offen, der Sync ändert oder löscht denselben Termin: Beim Sichern fragt clearcal, nichts wird still überschrieben (Aufgaben 2, 4 und 6).
2. Serie aus Google mit `BYDAY=TU`, „alle“ auf Mittwoch verschoben: Sie findet danach mittwochs statt, nicht an beiden Tagen (Aufgabe 2).
3. Es gibt keinen beschreibbaren Kalender, wie am 23.12.2026 auf `emulator-5582`: Plus erklärt, was fehlt, statt ein Formular zu öffnen, das nicht sichern kann (Aufgabe 6).
4. Uhr zurückgestellt oder Handy tagelang aus: Erinnerungen kommen danach weiter, keine doppelt und keine für vorbeie Termine (Aufgabe 8).
5. Kalender im Handy ausgeblendet, in clearcal aber eingeblendet: Android weckt dafür vermutlich nicht. Das Formular sagt es, statt eine Erinnerung zu versprechen (Aufgaben 1 und 8).

## Dateien

| Datei unter `app/src/main/java/eu/clearcal/app/` | Aufgabe |
| --- | --- |
| `core/EventDraft.kt` (neu) | Termin zum Bearbeiten, Vergleich mit fremden Änderungen |
| `core/SeriesEdit.kt` (neu) | einfache Wiederholungen, Teilen und Verschieben von Serien |
| `core/QuickEntry.kt` (neu) | Texterkennung |
| `core/EventForm.kt` (neu) | Zustand und Regeln des Formulars |
| `core/DueReminders.kt` (neu) | welche Erinnerungen fällig sind |
| `data/EventStore.kt` (neu) | einen Termin lesen, anlegen, ändern, löschen |
| `data/Stores.kt` (neu) | die beiden DataStores, bisher privat in `MainActivity.kt`; der Empfänger braucht sie auch, und je Datei darf es nur eine Instanz geben |
| `data/CalendarSource.kt`, `data/Settings.kt`, `core/Model.kt` | neue Felder |
| `reminders/EventReminderReceiver.kt`, `reminders/ReminderCheck.kt` (neu) | Wecken, Mitteilungen |
| `ui/Screen.kt` (neu) | welche Seite offen ist |
| `ui/EventScreen.kt`, `ui/EventForm.kt`, `ui/EventFormViewModel.kt`, `ui/SeriesDialog.kt` (neu) | Einzelheiten, Formular, Rückfrage bei Serien |
| `IntentRequest.kt` (neu) | Aufrufe aus anderen Apps übersetzen |

## Annahmen über den Kalenderspeicher

Sie stammen aus Claudes Wissen über Android, nicht aus einer Messung. Jede hat einen Schritt, der sie belegt. Trifft eine nicht zu, zuerst diesen Plan anpassen.

| Annahme | belegt in |
| --- | --- |
| `ACTION_EVENT_REMINDER` weckt eine beendete App auch im Doze | Aufgabe 1 |
| Für Kalender mit `VISIBLE = 0` wird nicht geweckt | Aufgabe 1 |
| Ausnahmen über `CONTENT_EXCEPTION_URI` nehmen `DURATION`, aber kein `DTEND`, und übernehmen Erinnerungen und Gäste der Serie | Aufgabe 4 |
| `applyBatch` gilt ganz oder gar nicht | Aufgabe 4 |
| Terminfarben eines Kontos stehen in `CalendarContract.Colors` und werden über `EVENT_COLOR_KEY` gesetzt | Aufgabe 9 |

---

### Task 1: Nachweise

**Files:** nur auf dem Zweig `nachweis-2`, der nie zusammengeführt wird; Ergebnis in `docs/adr/0010-reminders-woken-by-calendar-provider.md`

- [x] **Step 1:** Zweig `nachweis-2`: ein Empfänger im Manifest (`exported="true"`, Aktion `android.intent.action.EVENT_REMINDER`, `<data android:scheme="content" />`), der nur Uhrzeit und `CalendarContract.EXTRA_ALARM_TIME` ins Log schreibt.
- [x] **Step 2:** Lokalen Kalender `clearcal-test` wie in Abschnitt 1 per `content insert` mit `caller_is_syncadapter=true` anlegen (`calendar_access_level=700`, `visible=1`, `sync_events=1`). Darin Termine mit Erinnerung (`method=1`) wenige Minuten voraus.
- [x] **Step 3:** Viermal messen: App offen; App mit `am kill` beendet; beendet und `dumpsys deviceidle force-idle`; beendet und Kalender mit `visible=0`. Danach `dumpsys deviceidle unforce`. Der Emulator wird geteilt: vorher prüfen, dass keine andere Sitzung Tests laufen hat.
  Erwartet: in den ersten drei Fällen höchstens 60 Sekunden Verspätung, im vierten kein Wecken.
- [x] **Step 4:** Kommt es in einem der ersten drei Fälle nicht oder später: anhalten und mit Timo über eigene Wecker entscheiden, bevor Aufgabe 8 beginnt. Die Aufgaben 2 bis 7 gehen unabhängig davon.
- [ ] **Step 5:** Google: Sobald Timos leerer Testkalender auf `emulator-5582` sichtbar ist, dort per `content insert` **ohne** `caller_is_syncadapter` einen Termin anlegen. Er erscheint bei Google im Browser; das prüft Timo. Fehlt der Kalender noch, weiterbauen und diesen Schritt spätestens in Aufgabe 11 nachholen. **[synchronisiert am 24.12.2026, Timos Blick in den Browser fehlt]**
- [x] **Step 6:** Messwerte in ADR 0010 festhalten. Commit auf `abschnitt-2`: `Record how reminders wake clearcal`

### Task 2: Terminmodell und Serien

**Files:** Create `core/EventDraft.kt`, `core/SeriesEdit.kt`; Modify `core/Model.kt`; Test `core/EventDraftTest.kt`, `core/SeriesEditTest.kt`

**Interfaces:**
- Produces (alle Datenklassen `java.io.Serializable`, auch `Span`, damit offene Seiten und Formulare ein Beenden der App überstehen):

```kotlin
data class EventDraft(
    val calendarId: Long, val title: String, val location: String, val description: String,
    val span: Span, val zone: ZoneId, val rule: String?, val reminders: List<Int>, val color: Int?,
)   // reminders: minutes before, sorted; color null = calendar color
data class EventDetails(
    val eventId: Long, val occurrenceBegin: Instant, val draft: EventDraft, val writable: Boolean,
    val isSeries: Boolean,          // also true for a changed occurrence
    val seriesId: Long?,            // set only for an occurrence that was changed on its own
    val originalBegin: Instant?,    // with seriesId: where the rule had put it, the cut for "following"
    val hasGuests: Boolean, val hasExtraDates: Boolean,   // RDATE, EXRULE or several RRULEs
)
enum class DraftField { CALENDAR, TITLE, LOCATION, DESCRIPTION, TIME, RULE, REMINDERS, COLOR }  // TIME = span and zone
fun changedFields(old: EventDraft, new: EventDraft): Set<DraftField>
/** Fields the user changed that meanwhile got another value elsewhere. */
fun clashingFields(original: EventDraft, stored: EventDraft, changed: EventDraft): Set<DraftField>
fun merge(original: EventDraft, stored: EventDraft, changed: EventDraft): EventDraft   // stored + fields the user changed

enum class Frequency { DAILY, WEEKLY, MONTHLY, YEARLY }
sealed interface RepeatEnd { data object Never; data class On(val last: LocalDate); data class After(val count: Int) }
data class SimpleRule(val frequency: Frequency, val end: RepeatEnd = RepeatEnd.Never)
/** null if the form cannot show the rule. */
fun parseSimpleRule(rule: String, firstDay: LocalDate): SimpleRule?
fun SimpleRule.toRule(allDay: Boolean, begin: ZonedDateTime): String

enum class SeriesScope { THIS, THIS_AND_FOLLOWING, ALL }
fun editScopes(details: EventDetails, changed: EventDraft): List<SeriesScope>
fun deleteScopes(details: EventDetails): List<SeriesScope>
data class RuleSplit(val before: String, val after: String)
/** [passed]: occurrences of the rule before [cut], also deleted and changed ones. */
fun splitRule(rule: String, cut: Instant, allDay: Boolean, passed: Int): RuleSplit
/** Moves the first occurrence like the edited one, in local time. */
fun moveSeries(first: Span, old: Span, new: Span, zone: ZoneId): Span
val Span.beginInstant: Instant   // all-day: midnight UTC of the first day, as Android stores it
```

- [x] **Step 1: Tests schreiben**

```kotlin
@Test fun `a field changed elsewhere is reported`()            // both titles differ → {TITLE}
@Test fun `the same change on both sides is no clash`()        // → empty
@Test fun `a change elsewhere to another field is kept`()      // user: title, stored: location → merge has both
@Test fun `rules the form can show`() {   // firstDay = Tuesday 2026-12-22
    assertEquals(SimpleRule(WEEKLY), parseSimpleRule("FREQ=WEEKLY", tuesday))
    assertEquals(SimpleRule(WEEKLY), parseSimpleRule("FREQ=WEEKLY;WKST=MO;INTERVAL=1;BYDAY=TU", tuesday))
    assertEquals(SimpleRule(MONTHLY, After(5)), parseSimpleRule("FREQ=MONTHLY;COUNT=5;BYMONTHDAY=22", tuesday))
    assertEquals(SimpleRule(YEARLY), parseSimpleRule("FREQ=YEARLY;BYMONTH=12;BYMONTHDAY=22", tuesday))
}
@Test fun `rules the form cannot show`() = listOf(
    "FREQ=WEEKLY;INTERVAL=2", "FREQ=WEEKLY;BYDAY=TU,TH", "FREQ=WEEKLY;BYDAY=FR", "FREQ=MONTHLY;BYDAY=2TU", "FREQ=HOURLY", "nonsense", "",
).forEach { assertNull(it, parseSimpleRule(it, tuesday)) }
@Test fun `an end date includes that day`()   // On(2027-01-05), 15:00 Berlin → UNTIL=20270105T140000Z; all-day → UNTIL=20270105
@Test fun `split keeps the total count`() =   // cut 2027-01-05T14:00Z
    assertEquals(
        RuleSplit("FREQ=WEEKLY;UNTIL=20270105T135959Z", "FREQ=WEEKLY;COUNT=8"),
        splitRule("FREQ=WEEKLY;COUNT=10", cut, allDay = false, passed = 2),
    )
@Test fun `split keeps UNTIL and unknown parts for the new series`()   // INTERVAL=2;BYDAY=TU,TH stay in both
@Test fun `an all-day split ends on the day before`()                  // UNTIL=20270104
@Test fun `moving all to another weekday moves the first one too`()    // Tue → Wed 16:00: first span one day later, 16:00
@Test fun `a series keeps its local time across the clock change`()    // first in July, edited in December 15:00→16:00 → July 16:00 local
@Test fun `a rule the form cannot show offers only this occurrence for another day`()  // same day, other time → all three
@Test fun `scopes with guests, extra dates and changed occurrences`()
    // guests or extra dates: no THIS_AND_FOLLOWING; seriesId set: editScopes = [THIS]
    // rule changed: no THIS; calendar changed: [ALL]; not a series: [ALL]
```

- [x] **Step 2:** `./gradlew testDebugUnitTest --tests '*EventDraftTest' --tests '*SeriesEditTest'` → FAIL
- [x] **Step 3:** Umsetzen. Regeln als geordnete Liste von Teilen behandeln, damit unbekannte Teile unverändert bleiben. `toRule` schreibt ohne `BYDAY` und `BYMONTHDAY`; dadurch folgt eine einfache Regel dem verschobenen Beginn. Tests → PASS
- [x] **Step 4:** Commit `Add event draft and series rules`

### Task 3: Termin lesen und Einzelheiten zeigen

**Files:** Create `data/EventStore.kt`, `ui/Screen.kt`, `ui/EventScreen.kt`, `app/src/androidTest/java/eu/clearcal/app/data/EventStoreTest.kt`, `…/data/TestCalendar.kt`; Modify `core/Model.kt`, `data/CalendarSource.kt`, `CalendarViewModel.kt`, `MainActivity.kt`, `ui/{AppScreen,MonthView,TimeGridView,AgendaView,OccurrenceRow,PermissionScreen}.kt`, Manifest, Gradle-Dateien, Texte

**Interfaces:**
- Consumes: `EventDetails`, `parseSimpleRule`, `beginInstant`
- Produces:

```kotlin
interface EventStore { suspend fun read(eventId: Long, occurrenceBegin: Instant): EventDetails? }   // null: gone or no access
class PhoneEventStore(context: Context) : EventStore
// Occurrence gets  val seriesId: Long? = null   (Instances.ORIGINAL_ID)
// PhoneCalendar gets  val writable: Boolean = true, val maxReminders: Int = 5
sealed interface Screen : Serializable {
    data object Main; data object Calendars
    data class Event(val eventId: Long, val occurrenceBegin: Instant)
}   // task 6 adds  data class Form(val start: FormStart)
// CalendarViewModel gets the parameter `events: EventStore` and
fun event(eventId: Long, occurrenceBegin: Instant): Flow<EventDetails?>   // reads again on every provider change
// MonthView, TimeGridView, AgendaView, OccurrenceRow get  onOpen: (Occurrence) -> Unit
```

- [x] **Step 1: Gerätetests schreiben.** `TestCalendar` legt als Sync-Adapter einen lokalen Kalender `clearcal-test-<UUID>` an und löscht in `@After` genau diesen über seine ID. Zugriff über `GrantPermissionRule`.

```kotlin
@Test fun readsEveryField()                      // title, place, text, 15:00–16:00 Berlin, reminders 10 and 60, rule null
@Test fun readsTheOccurrenceOfASeries()          // third week → span of that week, isSeries, rule kept
@Test fun readsAChangedOccurrence()              // seriesId = id of the series
@Test fun allDayStaysOnItsDayInNewYork()
@Test fun readOnlyCalendarIsNotWritable()        // access level 200
@Test fun someoneElsesInvitationIsNotWritable()  // guests, organizer ≠ owner, GUESTS_CAN_MODIFY = 0
@Test fun missingEventOrOccurrenceIsNull()
```

- [x] **Step 2:** Test-Bibliotheken und `testInstrumentationRunner` eintragen, Gerätetests ausführen → FAIL
- [x] **Step 3:** `read` umsetzen: `Events`, `Reminders`, `Attendees` und die Instanz mit genau diesem Beginn. In `reminders` nur `METHOD_ALERT` und `METHOD_DEFAULT` mit Minuten ab 0; E-Mail-Erinnerungen fasst clearcal nie an. Beschreibbar ab `CAL_ACCESS_CONTRIBUTOR`. Tests → PASS
- [x] **Step 4:** Manifest `WRITE_CALENDAR`. `PermissionScreen` fragt Lesen und Schreiben zusammen, `hasAccess` verlangt beides. Text: „clearcal needs access to the calendar to show and save the events on this phone. …“ / „clearcal braucht Zugriff auf den Kalender, um die Termine auf diesem Handy zu zeigen und zu speichern. …“, der Rest bleibt.
- [x] **Step 5:** `MainActivity`: statt `showCalendars` ein Stapel `ArrayList<Screen>` in `rememberSaveable`; Zurück nimmt die oberste Seite weg. Der Agenda-Zustand bleibt wie bisher außerhalb.
- [x] **Step 6:** Antippen in Monatsliste, Stundenraster, ganztägigen Zeilen und Agenda öffnet `Screen.Event(eventId, span.beginInstant)`. Wo `clearAndSetSemantics` steht, die Klickaktion dort mit angeben, sonst fehlt sie in TalkBack.
- [x] **Step 7:** `EventScreen`: Titel, Datum und Zeit, Wiederholung, Ort, Beschreibung, Kalender mit Farbe, Erinnerungen; leere Angaben fehlen. Einfache Regeln als Satz („Every week until 5 January 2027“ / „Jede Woche bis 5. Januar 2027“), andere als „Repeats by a special rule“ / „Wiederholt sich nach einer besonderen Regel“ und darunter die Regel selbst. Verschwindet der Termin, schließt sich die Seite mit „This event no longer exists“ / „Diesen Termin gibt es nicht mehr“.
- [x] **Step 8:** Ort öffnet `geo:0,0?q=<Uri.encode(Ort)>`, ist er selbst ein Link, diesen Link. Links, Mail-Adressen und Telefonnummern der Beschreibung mit `Linkify` erkennen; Telefonnummern öffnen `ACTION_DIAL`, rufen also nie direkt an. Enthält die Beschreibung HTML (Google), als Text ohne Tags zeigen. `ActivityNotFoundException` → „No app can open this“ / „Keine App kann das öffnen“.
- [x] **Step 9:** Unit-Tests anpassen, `./gradlew testDebugUnitTest` → PASS. Sichtprüfung: aus allen vier Ansichten öffnen, hell und dunkel, Schrift 200 %, Drehen.
- [x] **Step 10:** Commit `Show event details`

### Task 4: Schreiben

**Files:** Modify `data/EventStore.kt`; Test `EventStoreTest.kt` (Gerätetest)

**Interfaces:**
- Consumes: alles aus Aufgabe 2
- Produces:

```kotlin
enum class SaveResult { SAVED, CHANGED_ELSEWHERE, GONE, NOT_WRITABLE, FAILED }
// EventStore
suspend fun create(draft: EventDraft): Long?                      // null: not stored
suspend fun update(original: EventDetails, changed: EventDraft, scope: SeriesScope): SaveResult
suspend fun delete(original: EventDetails, scope: SeriesScope): SaveResult
/** Changed or deleted occurrences that this scope would reset. */
suspend fun resetCount(original: EventDetails, changed: EventDraft?, scope: SeriesScope): Int   // changed null: deletion, always 0
```

- [x] **Step 1: Gerätetests schreiben.** Hilfsfunktion `rowOf(eventId)` liest alle Spalten außer `DIRTY`, `MUTATORS`, `LAST_DATE`, damit jeder Test vergleichen kann, was sich sonst geändert hat.

```kotlin
@Test fun titleChangeTouchesOnlyTheTitle()                 // also availability, access level, e-mail reminder and guests stay
@Test fun unknownRuleSurvivesATitleChange()                // FREQ=MONTHLY;BYDAY=2TU, scope ALL
@Test fun onlyChangedRemindersAreWritten()                 // 10, 60 → 10, 30: row of 10 keeps its _ID
@Test fun changedElsewhereIsReportedAndNothingWritten()
@Test fun deletedElsewhereIsGone()
@Test fun deleteStopsWhenChangedElsewhere()                // any field, the event stays
@Test fun movingOneOccurrenceLeavesTheOthers()
@Test fun changingAnAlreadyChangedOccurrenceAgain()        // still one exception row
@Test fun deletingOneOccurrenceLeavesTheOthers()
@Test fun pastOccurrencesStayAfterASplit()                 // instances before the cut identical before and after
@Test fun splitKeepsTheTotalCount()                        // COUNT=10, one deleted and one moved before the cut → same 9 in total
@Test fun splitOnTheFirstOccurrenceChangesTheWholeSeries() // no second event row
@Test fun deletingThisAndFollowingKeepsThePast()
@Test fun newTimeForAllResetsChangedOccurrences()          // resetCount says 2 first, no leftover rows
@Test fun titleForAllKeepsChangedOccurrences()             // resetCount = 0
@Test fun weeklySeriesKeepsItsLocalTimeAcrossTheClockChange()
@Test fun addingAndRemovingARepetition()                   // DTEND ↔ DURATION, never both
@Test fun switchBetweenAllDayAndTimed()                    // all-day: zone UTC, DTEND = day after the last at 00:00 UTC
@Test fun anotherCalendarCreatesFirstThenDeletes()         // target read-only → original still there
@Test fun aFailingBatchChangesNothing()
```

- [x] **Step 2:** Gerätetests ausführen → FAIL
- [x] **Step 3:** `create`, `update`, `delete` umsetzen:
  - Vor jedem Schreiben `read`. `null` → `GONE`, `!writable` → `NOT_WRITABLE`, `clashingFields` nicht leer → `CHANGED_ELSEWHERE`; beim Löschen genügt dafür jede Änderung seit `original`. Geschrieben werden nur `changedFields`.
  - `THIS` auf einer Serie: Einfügen über `CONTENT_EXCEPTION_URI` mit `ORIGINAL_INSTANCE_TIME`, Länge als `DURATION`; Löschen genauso mit `STATUS_CANCELED`. Schon geänderter Termin: beim Ändern seine eigene Zeile aktualisieren, beim Löschen sie auf `STATUS_CANCELED` setzen, sonst erschiene der ursprüngliche Termin wieder.
  - `THIS_AND_FOLLOWING`: `passed` = Instanzen der Serie vor dem Schnitt + Ausnahmen mit `ORIGINAL_INSTANCE_TIME` vor dem Schnitt + `EXDATE` vor dem Schnitt. Ist `passed` 0, gilt `ALL`. Sonst in einem Batch: neue Serie mit Erinnerungen, alte Regel kürzen, Ausnahmen ab dem Schnitt löschen. Die neue Serie übernimmt auch `AVAILABILITY` und `ACCESS_LEVEL` sowie, bei gleicher Zeit, `EXDATE` ab dem Schnitt.
  - `ALL` mit neuer Zeit oder Regel: `moveSeries`, Ausnahmen löschen, `EXDATE` leeren, alles in einem Batch.
  - Anderer Kalender: erst anlegen, bei Erfolg den alten löschen.
  - `SecurityException`, `RemoteException`, `OperationApplicationException`, `IllegalArgumentException` und SQLite-Fehler → `FAILED`, nie ein Absturz.
- [x] **Step 4:** Gerätetests → PASS, alle
- [x] **Step 5:** Commit `Create, change and delete events`

### Task 5: Texterkennung

**Files:** Create `core/QuickEntry.kt`; Test `core/QuickEntryTest.kt`

**Interfaces:**
- Produces:

```kotlin
enum class QuickLanguage { ENGLISH, GERMAN }
/** [day] null: nothing recognized. [start] null with a day: all-day. [endDay] is set when a time range passes midnight. */
data class QuickEntry(val title: String, val day: LocalDate?, val start: LocalTime?, val end: LocalTime?, val endDay: LocalDate?, val marks: List<IntRange>)
fun parseQuickEntry(
    text: String, now: LocalDateTime, selected: LocalDate, firstDayOfWeek: DayOfWeek,
    languages: Set<QuickLanguage>, ignored: Set<String> = emptySet(),   // lowercase phrases whose mark was tapped
): QuickEntry
```

- [x] **Step 1: Tests schreiben**, ein Test je Zeile. Jetzt = Dienstag, 22.12.2026, 14:00, gewählt = heute, Wochenbeginn Montag, beide Sprachen:

| Eingabe | Titel | Ergebnis |
| --- | --- | --- |
| Zahnarzt Dienstag 15 Uhr | Zahnarzt | 29.12., 15:00 bis 16:00 |
| Zahnarzt am Freitag um 15:30 | Zahnarzt | 25.12., 15:30 bis 16:30 |
| Zahnarzt nächsten Freitag | Zahnarzt | 1.1.2027, ganztägig |
| dentist next friday | dentist | 1.1.2027, ganztägig |
| Anruf 16 Uhr | Anruf | heute, 16:00 |
| Anruf 9 Uhr | Anruf | morgen, 9:00 |
| Anruf 16 Uhr, gewählt 30.12. | Anruf | 30.12., 16:00 |
| Meeting morgen 15 bis 17 Uhr | Meeting | 23.12., 15:00 bis 17:00 |
| Meeting übermorgen 9-10:30 Uhr | Meeting | 24.12., 9:00 bis 10:30 |
| Lunch Friday 1pm | Lunch | 25.12., 13:00 |
| Call tomorrow from 9 to 11 am | Call | 23.12., 9:00 bis 11:00 |
| Urlaub 3.2. | Urlaub | 3.2.2027, ganztägig |
| Urlaub 3. Februar 2028 | Urlaub | 3.2.2028, ganztägig |
| Trip Feb 3 | Trip | 3.2.2027, ganztägig |
| Essen Freitag 25.12. 18 Uhr | Essen | 25.12., 18:00 (das Datum gilt, beides markiert) |
| Party 23 bis 1 Uhr | Party | heute 23:00 bis morgen 1:00 |
| Sonntag kaufen, `ignored = {"sonntag"}` | Sonntag kaufen | nichts erkannt |
| 15 Uhr | leer | heute, 15:00 |

Nichts erkannt, Titel unverändert: „Raum 15 putzen“, „Guten Morgen Runde“, „Version 3.2 testen“, „Kapitel 31.2. lesen“, „25 Uhr“, „May call“, „Sonntagsbrunch“. Mit nur `ENGLISH` bleibt „Zahnarzt Dienstag“ ganz Titel. Dazu `marks cover exactly the recognized text` und `now at 23:30 on New Year's Eve, "9 Uhr" is 1 January`.

- [x] **Step 2:** Test ausführen → FAIL
- [x] **Step 3:** Umsetzen, eigene Regeln je Sprache wie in cleartasks ADR 0003 beschrieben (dort gibt es noch keinen Code zum Ansehen):
  - Nur ganze Wörter, Groß-/Kleinschreibung egal. Füllwörter davor (am, um, von, ab, on, at, from) gehören zur Markierung. Wochentage nur ausgeschrieben, denn „Do“, „Sun“ und „Fr“ sind zu oft etwas anderes.
  - Uhrzeit nur mit „Uhr“, Doppelpunkt, am/pm oder nach „um“. Nummerndatum nur mit Punkt nach dem Monat; „2/3“ wird nicht erkannt, weil es je nach Land etwas anderes heißt.
  - „morgen“ nicht nach „guten“, „am“ oder „heute“. Ein vergangenes Datum ohne Jahr meint das nächste Jahr. Mehrere Daten oder Uhrzeiten: Die erste gilt, der Rest bleibt Titel.
  - Ohne Ende 1 Stunde.
- [x] **Step 4:** Test → PASS
- [x] **Step 5:** Commit `Read date and time from the title line`

### Task 6: Formular und Plus-Knopf

**Files:** Create `core/EventForm.kt`, `ui/EventForm.kt`, `ui/EventFormViewModel.kt`, `ui/SeriesDialog.kt`, `data/Stores.kt`; Modify `data/Settings.kt`, `CalendarViewModel.kt`, `MainActivity.kt`, `ui/{AppScreen,EventScreen,CalendarsScreen}.kt`, `backup_rules` nur prüfen, Texte; Test `core/EventFormTest.kt`, `ui/EventFormViewModelTest.kt`, `data/SettingsTest.kt`

**Interfaces:**
- Consumes: `parseQuickEntry`, `EventStore`, `editScopes`, `SimpleRule`
- Produces:

```kotlin
// Settings, first one in the device store
val defaultCalendar: Long? = null, val timedReminder: Int? = null, val allDayReminder: Int? = null
fun defaultCalendar(calendars: List<PhoneCalendar>, chosen: Long?): PhoneCalendar?   // chosen if writable, else the first writable shown one, else the first writable

enum class FormField { TIME, CALENDAR, REPEAT, REMINDERS, LOCATION, DESCRIPTION, COLOR }
data class FormState(
    val text: String, val ignored: Set<String>, val touched: Set<FormField>, val allDay: Boolean,
    val firstDay: LocalDate, val lastDay: LocalDate, val begin: LocalTime, val end: LocalTime, val zone: ZoneId,
    val calendarId: Long, val repeat: SimpleRule?, val specialRule: String?, val reminders: List<Int>,
    val location: String, val description: String, val color: Int?, val marks: List<IntRange>,
) : Serializable
val FormState.endsBeforeBegin: Boolean
fun FormState.toDraft(isNew: Boolean): EventDraft
sealed interface FormStart : Serializable {
    data class New(val day: LocalDate, val prefilled: EventDraft? = null)
    data class Edit(val details: EventDetails)
}
class EventFormViewModel(start: FormStart, events: EventStore, source: CalendarSource, settings: SettingsStore, saved: SavedStateHandle, clock: () -> Now)
//   val state: StateFlow<FormState?>;  val step: StateFlow<FormStep>;  fun save(scope: SeriesScope? = null, overwrite: Boolean = false)
sealed interface FormStep { Editing; AskScope(scopes, resets: Map<SeriesScope, Int>); AskOverwrite; Gone; Failed; Done(day: LocalDate) }
```

- [x] **Step 1: Tests schreiben**

```kotlin
// EventFormTest
@Test fun `a new event starts at the next full hour for one hour`()     // 14:00 → 15:00–16:00; 14:20 → 15:00; 23:20 → next day 00:00
@Test fun `another selected day also gets the next full hour`()
@Test fun `the title line fills day and time`()
@Test fun `a time changed by hand is not overwritten by the title line`()
@Test fun `removing the phrase brings back the start values`()
@Test fun `tapping a mark keeps the phrase in the title`()
@Test fun `moving the begin moves the end along`()                       // also across midnight
@Test fun `an end before the begin cannot be saved`()
@Test fun `the default reminder follows the all-day switch until changed by hand`()
@Test fun `editing never reads the title line`()                         // "Zahnarzt Dienstag" stays a title
@Test fun `an unchanged form gives back the same draft`()                // every field, special rule and foreign time zone included
// EventFormViewModelTest, with a fake store
@Test fun `a deleted default calendar falls back to the first writable one`()
@Test fun `a changed event elsewhere asks, and overwriting keeps their other fields`()
@Test fun `an event deleted elsewhere can be saved as a new one`()
@Test fun `a series asks for the scope and names the resets`()
@Test fun `saving twice creates one event`()
@Test fun `the form survives the end of the process`()                   // new view model with the same SavedStateHandle
// SettingsTest
@Test fun `the default calendar is kept in the device store`()
```

- [x] **Step 2:** `./gradlew testDebugUnitTest` → FAIL
- [x] **Step 3:** `data/Stores.kt` anlegen, Einstellungen, `core/EventForm.kt` und ViewModel umsetzen → PASS. Uhrzeiten zeigt das Formular in der Zeitzone des Handys; die Zone eines vorhandenen Termins bleibt gespeichert.
- [x] **Step 4:** `ui/EventForm.kt` als ganze Seite: oben Schließen und „Save“ / „Sichern“. Titelzeile mit Fokus und Tastatur bei neuen Terminen, Platzhalter „Dentist Tuesday 3 pm“ / „Zahnarzt Dienstag 15 Uhr“, Markierungen in `soft`, darunter je Markierung ein antippbares Feld mit × zum Aufheben, auch für TalkBack. Dann ganztägig, Beginn, Ende, Kalender, Wiederholung, Erinnerungen, Ort, Beschreibung. Unter „More“ / „Mehr“: Ende der Wiederholung und Farbe (Aufgabe 9).
- [x] **Step 5:** Datum und Uhrzeit mit den Dialogen von Material 3, 12/24 Stunden nach `Formats`. Erinnerungen mit Uhrzeit: 0, 5, 10, 15, 30 Minuten, 1 und 2 Stunden, 1 und 2 Tage, 1 Woche. Ganztägig, in Minuten vor Mitternacht: Vortag 18 Uhr (360), Vortag 9 Uhr (900), 2 Tage vorher 9 Uhr (2340), 1 Woche vorher 9 Uhr (9540). Am selben Tag geht nicht, weil Google keine negativen Werte kennt. Andere vorhandene Werte bleiben und werden als Text gezeigt; höchstens `maxReminders`.
- [x] **Step 6:** Rückfragen:
  - Serie: „Only this event“, „This and all following“, „All events“ / „Nur dieser Termin“, „Dieser und alle folgenden“, „Alle Termine“; bei Rücksetzungen „%d events changed or deleted on their own are reset“ / „%d einzeln geänderte oder gelöschte Termine werden zurückgesetzt“ (`plurals`).
  - Anderswo geändert: „This event was changed elsewhere in the meantime.“ mit „Keep mine“ und „Discard mine“ / „Dieser Termin wurde inzwischen woanders geändert.“ mit „Meine Fassung nehmen“ und „Meine verwerfen“.
  - Verlassen mit Änderungen: „Discard changes?“ / „Änderungen verwerfen?“
- [x] **Step 7:** Plus-Knopf unten am Ende über der Leiste in allen Ansichten, Farbe `action`/`onAction`, Ansage „New event“ / „Neuer Termin“; die Listen bekommen unten so viel Platz, dass er nichts verdeckt. Tag: der gewählte, in der Agenda heute. Ohne beschreibbaren Kalender ein Dialog: „There is no calendar you can add events to. Add an account in the Android settings, for example Google.“ / „Es gibt keinen Kalender, in den du Termine eintragen kannst. Füge in den Android-Einstellungen ein Konto hinzu, zum Beispiel Google.“ Nach dem Sichern springt die Ansicht zum Tag des Termins.
- [x] **Step 8:** `EventScreen` bekommt „Edit“ / „Bearbeiten“, nur bei `writable`. `CalendarsScreen` bekommt Standardkalender und die beiden Standard-Erinnerungen, ab Werk „None“ / „Keine“.
- [ ] **Step 9:** Sichtprüfung mit `clearcal-test`: per Text anlegen, ändern, Serie mit allen drei Möglichkeiten, Drehen mitten im Formular, `am kill` im Hintergrund und zurück, Schrift 200 %, Tastatur verdeckt kein Feld, von rechts nach links.
- [x] **Step 10:** Commit `Add event form with quick entry`

### Task 7: Löschen mit Rückgängig

**Files:** Modify `CalendarViewModel.kt`, `ui/EventScreen.kt`, `ui/AppScreen.kt`, Texte; Test `CalendarViewModelTest.kt`

**Interfaces:**
- Consumes: `EventStore.delete`, `deleteScopes`, `Occurrence.seriesId`
- Produces: `fun delete(details: EventDetails, scope: SeriesScope)`, `fun undoDelete()`, `val undoable: StateFlow<EventDetails?>`, `val deleteFailed: StateFlow<Boolean>`

- [x] **Step 1: Tests schreiben** (virtuelle Zeit)

```kotlin
@Test fun `a deleted event disappears at once and is deleted after five seconds`()
@Test fun `undo within five seconds writes nothing`()
@Test fun `a second delete does not cancel the first`()        // undo brings back the second only
@Test fun `this and following hides later occurrences only, also changed ones`()   // seriesId
@Test fun `a failed delete brings the event back and says so`()
@Test fun `an event changed within the five seconds is not deleted`()   // CHANGED_ELSEWHERE from the store
```

- [x] **Step 2:** Test → FAIL. **Step 3:** Umsetzen in `viewModelScope`; `days` filtert ausstehende Löschungen, bis der Speicher den Termin wirklich nicht mehr liefert. Alles außer `SAVED` und `GONE` gilt als fehlgeschlagen. Tests → PASS
- [x] **Step 4:** Papierkorb in `EventScreen`, nur bei `writable`; Serien fragen über `SeriesDialog`. Danach zurück zur Ansicht und dort 5 Sekunden „Event deleted“ mit „Undo“ / „Termin gelöscht“ mit „Rückgängig“, für TalkBack als Live-Region, oberhalb des Plus-Knopfs.
- [x] **Step 5:** Emulator: löschen und zurückholen; löschen und innerhalb der 5 Sekunden `am force-stop` → Termin steht noch.
- [x] **Step 6:** Commit `Delete events with undo`

### Task 8: Erinnerungen

**Files:** Create `core/DueReminders.kt`, `reminders/EventReminderReceiver.kt`, `reminders/ReminderCheck.kt`; Modify Manifest, `data/CalendarSource.kt`, `MainActivity.kt`, `ui/{EventForm,CalendarsScreen}.kt`, Texte; Test `core/DueRemindersTest.kt`, `reminders/ReminderCheckTest.kt`

**Interfaces:**
- Produces:

```kotlin
data class ReminderSource(val occurrence: Occurrence, val minutes: List<Int>)
fun reminderTime(span: Span, minutes: Int, zone: ZoneId): Instant          // all-day: before local midnight of the first day
/** Reminder time after [checked] and up to [now], event not over; one entry per occurrence. */
fun dueReminders(sources: List<ReminderSource>, checked: Instant, now: Instant, zone: ZoneId): List<Occurrence>
// CalendarSource, null without calendar access
suspend fun reminders(from: Instant, zone: ZoneId): List<ReminderSource>?
class ReminderCheck(source, settings, state: ReminderState, notifier: Notifier, clock) { suspend fun run() }
interface ReminderState { suspend fun checked(): Instant?; suspend fun setChecked(time: Instant) }   // device store
interface Notifier { fun show(occurrence: Occurrence) }
```

- [x] **Step 1: Tests schreiben**

```kotlin
@Test fun `same reminder notifies once`()                          // run twice at the same time
@Test fun `two reminders of one event notify at both times`()
@Test fun `missed reminder after restart still comes`()            // phone off for three days, event still ahead
@Test fun `finished event does not notify`()
@Test fun `hidden calendar does not notify`()
@Test fun `the first run ever notifies nothing`()                  // checked() == null → set to now
@Test fun `a clock set back does not silence later reminders`()    // checked after now → set to now
@Test fun `without calendar access the check does not move on`()
@Test fun `an all-day reminder uses the local midnight in New York`()   // 900 minutes, 24 Dec → 23 Dec 09:00 local
```

- [x] **Step 2:** `./gradlew testDebugUnitTest --tests '*Reminder*'` → FAIL
- [x] **Step 3:** Umsetzen, `run` hinter einem Mutex: `checked` lesen, Mitteilungen zeigen, `checked = now` schreiben. `reminders` fragt Instanzen mit `HAS_ALARM` ab `from` bis `now` plus größter vorhandener Vorlaufzeit, höchstens 366 Tage. Tests → PASS
- [x] **Step 4:** Empfänger mit `goAsync()` für `EVENT_REMINDER` (`<data android:scheme="content" />`) und `BOOT_COMPLETED`; außerdem `run()` in `onResume`. Er muss `exported` sein und verlässt sich deshalb auf nichts aus dem Intent. Manifest: `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`.
- [x] **Step 5:** Mitteilung: Kanal „Event reminders“ / „Terminerinnerungen“ mit hoher Wichtigkeit, Titel des Termins, darunter Zeit und Ort, eine je `eventId` und Beginn. Antippen öffnet den Termin (`PendingIntent` mit `FLAG_IMMUTABLE`), auf dem Sperrbildschirm gilt die Einstellung des Handys. Einfarbiges Symbol aus `ic_launcher_monochrome` ableiten.
- [x] **Step 6:** `POST_NOTIFICATIONS` ab Android 13 anfragen, wenn die erste Erinnerung gesetzt wird, im Formular oder als Standard. Unter den Erinnerungen im Formular ein Hinweis, wenn
  - Mitteilungen aus sind: „Notifications are off, so clearcal cannot remind you.“ / „Mitteilungen sind aus, clearcal kann dich nicht erinnern.“ mit Knopf in die Einstellungen;
  - der Kalender `visibleInSystem = false` hat: „This calendar is hidden on the phone, so Android does not remind you of its events.“ / „Dieser Kalender ist im Handy ausgeblendet, deshalb erinnert Android nicht an seine Termine.“ Entfällt, falls Aufgabe 1 anderes ergibt.
- [x] **Step 7:** Doppelte Erinnerungen: Ist `com.google.android.calendar` installiert (`<queries>` im Manifest), steht in `CalendarsScreen` dauerhaft und im Formular bei der ersten Erinnerung einmal: „Google Calendar may remind you too.“ / „Google Kalender erinnert vielleicht zusätzlich.“ mit Knopf zu dessen Mitteilungen (`ACTION_APP_NOTIFICATION_SETTINGS`).
- [ ] **Step 8:** Emulator: Erinnerung bei offener App, nach `am kill`, im Doze und mit zwei Erinnerungen → je genau eine Mitteilung, höchstens 60 Sekunden zu spät. Den Neustart nur prüfen, wenn keine andere Sitzung den Emulator nutzt; sonst in Aufgabe 11 nachholen und bis dahin als offen führen. **[offen: Neustart]**
- [x] **Step 9:** Commit `Remind of events`

### Task 9: Farben

**Files:** Modify `data/EventStore.kt`, `data/Settings.kt`, `CalendarViewModel.kt`, `ui/{CalendarsScreen,EventForm,EventScreen}.kt`, Texte; Test `CalendarViewModelTest.kt`, `SettingsTest.kt`, `EventStoreTest.kt`

**Interfaces:**
- Produces: `Settings.calendarColors: Map<Long, Int>` (Speicher `device`), `EventStore.eventColors(calendarId: Long): List<Int>`, `fun setCalendarColor(id: Long, color: Int?)`

- [x] **Step 1: Tests schreiben**

```kotlin
@Test fun `an own calendar color replaces the one of the phone`()     // occurrences, dots and calendar list
@Test fun `an event with its own color keeps it`()
@Test fun `calendar colors are kept in the device store`()
// device tests
@Test fun eventColorIsStoredAndRemoved()                              // local calendar
@Test fun accountColorsAreWrittenByKey()                              // rows in Colors → EVENT_COLOR_KEY set
```

- [x] **Step 2:** Tests → FAIL
- [x] **Step 3:** Umsetzen. `eventColors`: Farben des Kontos aus `Colors` (`TYPE_EVENT`), bei lokalen Kalendern die eigene Palette, sonst leer; dann fehlt die Farbe im Formular. Palette, 8 Farben: `#A4161A`, `#C2570C`, `#B08900`, `#2E7D32`, `#00796B`, `#2D628C`, `#5E4B9C`, `#8E3B6E`. Die Kalenderfarbe ändert clearcal nur bei sich, nie im Kalenderspeicher. Tests → PASS
- [x] **Step 4:** Farbpunkt in `CalendarsScreen` öffnet die Auswahl, dazu „Color from the phone“ / „Farbe des Handys“. Jede Farbe hat eine Ansage für TalkBack, die gewählte einen Haken.
- [x] **Step 5:** Commit `Choose calendar and event colors`

### Task 10: Aufrufe aus anderen Apps

**Files:** Create `IntentRequest.kt`; Modify Manifest, `MainActivity.kt`; Test `app/src/androidTest/java/eu/clearcal/app/IntentRequestTest.kt`

**Interfaces:**
- Produces: `sealed interface IntentRequest { ShowEvent(eventId, begin: Instant?); ShowDay(day); NewEvent(prefilled: EventDraft); EditEvent(eventId, begin: Instant?) }`, `fun readIntent(intent: Intent, now: Now): IntentRequest?`

- [x] **Step 1: Gerätetests schreiben**

```kotlin
@Test fun viewEventWithAndWithoutBeginTime()     // without: first occurrence from now on, else the last one
@Test fun viewTime()                             // content://com.android.calendar/time/1797952500000
@Test fun insertWithAllFields()                  // title, place, text, begin, end, all-day, FREQ=WEEKLY
@Test fun insertWithNothing()                    // like the plus button
@Test fun brokenExtrasDoNotCrash()               // end before begin, text instead of a number, RRULE "nonsense" → ignored
@Test fun unknownIntentIsNull()
```

- [x] **Step 2:** Tests → FAIL
- [x] **Step 3:** Intent-Filter: `VIEW` und `EDIT` für `vnd.android.cursor.item/event`, `INSERT` und `EDIT` für `vnd.android.cursor.dir/event`, `VIEW` für `time/epoch` und für `content://com.android.calendar/time…`. `readIntent` umsetzen → PASS
- [x] **Step 4:** `MainActivity` legt daraus den Seitenstapel an, nur bei `savedInstanceState == null`; Zurück führt zur aufrufenden App. Ein Aufruf öffnet nur das Formular und sichert nie von selbst. Der Titel eines Aufrufs wird nicht nach Datum durchsucht. Fehlt der Kalenderzugriff, kommt erst `PermissionScreen`, danach die gewünschte Seite.
- [ ] **Step 5:** Emulator: `am start -a android.intent.action.INSERT -t vnd.android.cursor.dir/event -n eu.clearcal.app.debug/eu.clearcal.app.MainActivity --es title Test`, ebenso `VIEW` für Termin und Zeitpunkt; dann aus clearlauncher einen Testtermin öffnen. **[Aufruf von clearlauncher nachgestellt, nicht aus clearlauncher selbst angetippt]**
- [x] **Step 6:** Commit `Open and create events for other apps`

### Task 11: Abnahme und Unterlagen

**Files:** Modify `README.md`, `docs/superpowers/plans/2026-12-22-mvp-hauptplan.md`, `docs/superpowers/plans/2026-12-22-geburtstage.md`; im Projektordner `clearcal-changelog.md`, `clearcal-funktionen.md`, `clearcal-entscheidungen.md`, `clearcal.md`

- [x] **Step 1:** `./gradlew testDebugUnitTest lintDebug assembleRelease` und alle Gerätetests → grün, Lint ohne neue Fehler. `aapt2 dump badging` zeigt genau `READ_CALENDAR`, `WRITE_CALENDAR`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`.
- [ ] **Step 2:** Ablauf im Emulator, Deutsch und Englisch, hell und dunkel: per Text anlegen, ändern, verschieben, löschen, Rückgängig, Serie mit allen drei Möglichkeiten, Erinnerung bei schlafendem Gerät und nach Neustart, clearlauncher öffnet einen Termin. **[offen: Neustart]**
- [ ] **Step 3:** Google-Testkalender: in clearcal anlegen und ändern, Timo sieht beides im Browser. Dort ändern, während das Formular offen ist → clearcal fragt. Ohne Testkalender steht in den Unterlagen „mit Google nicht geprüft“, und der Abschnitt gilt nicht als abgenommen. **[24.12.2026: Anlegen, Ändern und Serien mit Google synchronisiert, siehe ADR 0011; offen: Blick in den Browser und Konflikt]**
- [x] **Step 4:** Unabhängige Prüfung des ganzen Zweigs (`superpowers:requesting-code-review`), Befunde beheben.
- [x] **Step 5:** Nur Kalender, deren Name mit `clearcal-test` beginnt, wieder löschen, den Google-Testkalender nie. Zweig `nachweis-2` löschen.
- [x] **Step 6:** Unterlagen nachführen: Stand im Hauptbauplan; im Geburtstagsplan `data/Stores.kt`, den Mitteilungskanal und die schon vorhandene Berechtigung `RECEIVE_BOOT_COMPLETED` eintragen. Commit `Document section 2`.
- [ ] **Step 7:** `superpowers:finishing-a-development-branch`: Zusammenführen und Push erst nach Timos Ja. Danach mit Timo über den internen Test im Play Store sprechen. **[offen]**

## Abgleich mit Entwurf und Hauptbauplan

| Teil | Aufgabe |
| --- | --- |
| Nachweise, 2.1, 2.2 | 1, 3, 2 und 4 |
| 2.3 Rückgängig | 7 |
| 2.4 Texterkennung | 5 |
| 2.5 Formular, Einstellungen, Farben | 6 und 9 |
| 2.6 Erinnerungen, Hinweis auf doppelte | 8 |
| 2.7 Aufrufe aus anderen Apps | 10 |

Nicht hier: lokalen Kalender anlegen (3.1), Suche und geführter erster Start (Abschnitt 5), Schlummern, besondere Wiederholungen anlegen und andere Zeitzonen wählen (nach 1.0).
