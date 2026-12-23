# clearcal Geburtstage – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** clearcal schreibt die Geburtstage aus den Kontakten als einstellbare Einträge in einen lokalen Kalender und erinnert selbst daran.

**Architecture:** Ein reiner Kotlin-Kern berechnet Einträge, Titel, Unterschiede und fällige Erinnerungen. `data/` liest Kontakte und schreibt den lokalen Kalender. Erinnerungen werden aus den geschriebenen Einträgen berechnet, nicht aus den Kontakten, und laufen deshalb auch ohne Kontaktzugriff weiter.

**Tech Stack:** wie Abschnitt 1, dazu WorkManager (Abgleich) und AlarmManager (Erinnerung).

**Spec:** `docs/superpowers/specs/2026-12-22-geburtstage-design.md`, dazu ADR 0008

**Status:** freigegeben von Timo am 22.12.2026, noch nicht gebaut. Der Bau beginnt erst auf Timos Ansage.

**Bauweise:** `superpowers:executing-plans`, alle Aufgaben nacheinander in einer Sitzung, am Ende eine unabhängige Prüfung des ganzen Zweigs.

**Voraussetzung:** Abschnitte 1 und 2 sind in `main`. Dieser Plan ist der Geburtstags-Teil von Abschnitt 3. Vor Beginn die unten genannten Signaturen aus Abschnitt 1 mit dem echten Code vergleichen und bei Abweichung diesen Plan anpassen.

## Global Constraints

- Alle Vorgaben aus `2026-12-22-abschnitt-1-ansichten.md` zu Paket, Sprachen, Farben, Begriffen und Emulator gelten weiter.
- Neue Berechtigung: `READ_CONTACTS`. `WRITE_CALENDAR`, `POST_NOTIFICATIONS` und `RECEIVE_BOOT_COMPLETED` gibt es seit Abschnitt 2.
- Schon da aus Abschnitt 2: `data/Stores.kt` mit den beiden DataStores (je Datei nur eine Instanz, auch Empfänger nehmen sie von dort), der Mitteilungskanal `event_reminders` in `reminders/EventNotifier.kt` (die Geburtstage bekommen einen eigenen) und `reminders/EventReminderReceiver.kt` für `EVENT_REMINDER`, `BOOT_COMPLETED` und `TIME_SET`. Nie `WRITE_CONTACTS`, `SCHEDULE_EXACT_ALARM` oder `USE_EXACT_ALARM`.
- Ab Werk: Emoji an, ganzer Name, Alter an, Geburtsjahr aus, eine Erinnerung am selben Tag um 10:00.
- Vorlauf 0 bis 28 Tage. Einträge vom Vorjahr bis fünf Jahre voraus.
- Kein Eintrag bekommt eine Zeile in `CalendarContract.Reminders`.
- clearcal schreibt und löscht nur in seinem eigenen Geburtstagskalender.
- Die Kontakte auf `emulator-5582` sind vermutlich echt: nie ändern oder löschen. Eigene lokale Testkontakte heißen `Cctest …`. Screenshots und Logs mit echten Namen nie committen.
- Zweig `geburtstage`, Commit-Texte auf Englisch, Autor Timo Genzen.

## Review Focus

1. Handy am Geburtstag erst um 15 Uhr eingeschaltet: Die Erinnerung kommt noch, einmal (Aufgabe 2).
2. Kontakt umbenannt, zusammengeführt oder Geburtstag verschoben: genau ein Eintrag je Jahr, kein alter bleibt (Aufgaben 1 und 3).
3. Kontaktzugriff entzogen: Der Abgleich hält das nicht für „keine Kontakte“ und löscht nichts (Aufgabe 3).
4. Erinnerung am 28. Dezember für den 11. Januar: Der Jahreswechsel stimmt, das Alter gehört zum neuen Jahr (Aufgabe 2).
5. Neue Erinnerungszeit, die heute schon vorbei ist: Es kommt nicht sofort eine Mitteilung (Aufgabe 4).

## Dateien

| Datei unter `app/src/main/java/eu/clearcal/app/` | Aufgabe |
| --- | --- |
| `core/Birthdays.kt` | Datum, Titel, Einträge, Unterschiede |
| `core/BirthdayReminders.kt` | nächste und fällige Erinnerungen |
| `data/BirthdayContacts.kt` | Kontakte lesen |
| `data/BirthdayCalendar.kt` | lokaler Kalender: anlegen, lesen, schreiben, löschen |
| `birthdays/BirthdaySync.kt` | Abgleich und seine Auslöser |
| `birthdays/BirthdayAlarm.kt` | Wecker, Empfänger, Mitteilung |
| `ui/BirthdaysScreen.kt` | Einstellungen mit Vorschau |

---

### Task 1: Datum, Titel und Einträge

**Files:** Create `core/Birthdays.kt`; Test `core/BirthdaysTest.kt`

**Interfaces:**
- Produces:

```kotlin
data class BirthDate(val month: Int, val day: Int, val year: Int?)
fun parseBirthDate(raw: String): BirthDate?                 // yyyy-MM-dd, --MM-dd, yyyyMMdd, each also with a trailing T…
fun BirthDate.inYear(year: Int): LocalDate                  // 29 Feb becomes 1 Mar in other years
fun bestBirthDate(dates: List<BirthDate>): BirthDate?       // first one with a year, else the first

data class BirthdayPerson(val key: String, val displayName: String, val givenName: String, val date: BirthDate)
data class TitleStyle(val emoji: Boolean = true, val firstNameOnly: Boolean = false, val age: Boolean = true, val birthYear: Boolean = false)
fun shownName(person: BirthdayPerson, style: TitleStyle): String
fun birthdayTitle(person: BirthdayPerson, year: Int, style: TitleStyle): String

data class BirthdayEntry(val key: String, val day: LocalDate, val title: String, val name: String, val age: Int?)
fun birthdayEntries(people: List<BirthdayPerson>, hidden: Set<String>, style: TitleStyle, years: IntRange): List<BirthdayEntry>

data class StoredEntry(val eventId: Long, val entry: BirthdayEntry)
data class EntryChanges(val insert: List<BirthdayEntry>, val update: List<StoredEntry>, val delete: List<Long>)
fun entryChanges(stored: List<StoredEntry>, wanted: List<BirthdayEntry>): EntryChanges
```

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun `reads dates with and without year`() {
    assertEquals(BirthDate(3, 15, 2019), parseBirthDate("2019-03-15"))
    assertEquals(BirthDate(3, 15, 2019), parseBirthDate("20190315"))
    assertEquals(BirthDate(3, 15, 2019), parseBirthDate("2019-03-15T00:00:00Z"))
    assertEquals(BirthDate(3, 15, null), parseBirthDate("--03-15"))
    assertEquals(BirthDate(2, 29, null), parseBirthDate("--02-29"))
    assertEquals(BirthDate(3, 15, null), parseBirthDate("1604-03-15"))
}
@Test fun `unreadable dates are null`() =
    listOf("", "15. März", "2019-13-01", "2019-02-29", "--02-30").forEach { assertNull(it, parseBirthDate(it)) }
@Test fun `leap day`() {
    assertEquals(d("2027-03-01"), BirthDate(2, 29, 2000).inYear(2027))
    assertEquals(d("2028-02-29"), BirthDate(2, 29, 2000).inYear(2028))
}
@Test fun `a date with a year wins`() =
    assertEquals(BirthDate(3, 15, 2019), bestBirthDate(listOf(BirthDate(3, 15, null), BirthDate(3, 15, 2019))))
@Test fun titles() {   // mia = "Mia Muster", given name "Mia", 2019-03-15; year 2026
    assertEquals("🎂 Mia Muster (7)", birthdayTitle(mia, 2026, TitleStyle()))
    assertEquals("🎂 Mia (7)", birthdayTitle(mia, 2026, TitleStyle(firstNameOnly = true)))
    assertEquals("🎂 Mia (2019)", birthdayTitle(mia, 2026, TitleStyle(firstNameOnly = true, age = false, birthYear = true)))
    assertEquals("🎂 Mia (7, 2019)", birthdayTitle(mia, 2026, TitleStyle(firstNameOnly = true, birthYear = true)))
    assertEquals("Mia Muster", birthdayTitle(mia, 2026, TitleStyle(emoji = false, age = false)))
    assertEquals("🎂 Mia", birthdayTitle(miaWithoutYear, 2026, TitleStyle(firstNameOnly = true, birthYear = true)))
}
@Test fun `without given name the display name is used`()   // givenName "" , firstNameOnly → "🎂 Oma (80)"
@Test fun `no entry before the first birthday`()            // born 2026-05-01, years 2025..2028 → 2027 and 2028 only
@Test fun `hidden people have no entries`()
@Test fun `unchanged entries are not written again`()       // stored == wanted → three empty lists
@Test fun `new style updates in place`()                    // same key and year, other title → update with the old eventId
@Test fun `moved birthday updates in place`()               // 15 Mar → 16 Mar, same year → one update, nothing else
@Test fun `new contact key replaces the entry`()            // key a → b → one delete, one insert
@Test fun `stored duplicates are removed`()                 // two stored for the same key and year → the higher eventId is deleted
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*BirthdaysTest'` → FAIL (nicht auflösbar)
- [ ] **Step 3:** Umsetzen. Zuordnung über `key` und `day.year`.
- [ ] **Step 4:** Test → PASS
- [ ] **Step 5:** Commit `Add birthday entries and titles`

### Task 2: Erinnerungen berechnen

**Files:** Create `core/BirthdayReminders.kt`; Test `core/BirthdayRemindersTest.kt`

**Interfaces:**
- Consumes: `BirthdayEntry` (Task 1)
- Produces:

```kotlin
data class ReminderRule(val daysBefore: Int, val time: LocalTime)
data class UpcomingBirthday(val entry: BirthdayEntry, val daysLeft: Int)
fun nextReminderAt(entries: List<BirthdayEntry>, rules: List<ReminderRule>, after: Instant, zone: ZoneId): Instant?
fun dueBirthdays(entries: List<BirthdayEntry>, rules: List<ReminderRule>, after: Instant, now: Instant, zone: ZoneId): List<UpcomingBirthday>
```

`dueBirthdays` nimmt Zeitpunkte nach `after` bis einschließlich `now`. `daysLeft` zählt ab heute, nicht ab dem geplanten Zeitpunkt. Vergangene Geburtstage fallen weg. Jede Person kommt je Geburtstag einmal vor, sortiert nach Tag, dann Name.

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun `same day at ten`()                       // 15 Mar, rule 0/10:00, after 14 Mar 12:00 → 15 Mar 10:00 Berlin
@Test fun `the earliest rule comes first`()         // rules 0/10:00 and 14/09:00, after 20 Feb → 1 Mar 09:00
@Test fun `no rules or entries means no alarm`()    // null
@Test fun `reminder across the turn of the year`()  // entry 11 Jan 2027 age 8, rule 14 → 28 Dec 2026 10:00; daysLeft 14, age 8
@Test fun `phone was off at ten`()                  // after 14 Mar 20:00, now 15 Mar 15:00 → one, daysLeft 0
@Test fun `nothing twice`()                         // after = 15 Mar 10:00 exactly → empty
@Test fun `birthday is over`()                      // now 16 Mar 08:00, phone off since 14 Mar → empty
@Test fun `late reminder counts from today`()       // rule 14 missed, now 11 days before → daysLeft 11
@Test fun `two missed rules give one line`()        // rules 14 and 7 missed → person once
@Test fun `several people together`()               // two entries on the same day → two items
@Test fun `clock change`()                          // rule 0/02:30 on 2027-03-28 Berlin → 03:30 local, not skipped
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*BirthdayRemindersTest'` → FAIL
- [ ] **Step 3:** Umsetzen → Test PASS
- [ ] **Step 4:** Commit `Compute birthday reminders`

### Task 3: Kontakte lesen, Kalender schreiben, abgleichen

**Files:** Create `data/BirthdayContacts.kt`, `data/BirthdayCalendar.kt`, `birthdays/BirthdaySync.kt`; Modify `data/Settings.kt`, `SettingsTest.kt`, Manifest, `libs.versions.toml`, `app/build.gradle.kts`; Test `birthdays/BirthdaySyncTest.kt`, `app/src/androidTest/java/eu/clearcal/app/data/BirthdayCalendarTest.kt`

**Interfaces:**
- Consumes: Tasks 1 und 2, `SettingsStore` (Abschnitt 1)
- Produces:

```kotlin
data class ContactsResult(val people: List<BirthdayPerson>, val unreadable: Int)
interface BirthdayContacts { suspend fun read(): ContactsResult?                    // null = no access or query failed
                             suspend fun currentKeys(keys: Set<String>): Set<String> }
interface BirthdayCalendar { suspend fun entries(): List<StoredEntry>?              // null = no access or no calendar
                             suspend fun apply(changes: EntryChanges, name: String) // creates the calendar when missing
                             suspend fun remove() }
class BirthdaySync(contacts: BirthdayContacts, calendar: BirthdayCalendar, store: SettingsStore, today: () -> LocalDate) {
    suspend fun run(): SyncResult
}
enum class SyncResult { DONE, OFF, NO_CONTACTS_ACCESS, NO_CALENDAR_ACCESS }

// new fields in Settings
val birthdays: Boolean = false; val birthdayStyle: TitleStyle = TitleStyle()
val birthdayRules: List<ReminderRule> = listOf(ReminderRule(0, LocalTime.of(10, 0)))
val hiddenBirthdays: Set<String> = emptySet(); val birthdaysCheckedAt: Instant? = null; val unreadableBirthdays: Int = 0
```

`birthdays`, `birthdayStyle` und `birthdayRules` liegen im Speicher `settings`, die drei übrigen in `device`. `birthdays` bleibt aus, bis der Nutzer zustimmt; das Angebot beim ersten Start kommt in Abschnitt 5.

- [ ] **Step 1: Tests schreiben** (mit Fakes)

```kotlin
@Test fun `writes last year to five years ahead`()               // today 2026-12-22 → years 2025..2031
@Test fun `second run changes nothing`()
@Test fun `lost contact access keeps the calendar`()             // read() == null → NO_CONTACTS_ACCESS, apply and remove never called
@Test fun `deleted contact removes its entries`()                // read() returns an empty list → all deleted
@Test fun `turned off removes the calendar`()                    // birthdays = false → remove(), OFF
@Test fun `hidden person stays hidden after the key changed`()   // currentKeys maps a → b, settings then hold b
@Test fun `parallel runs do not write twice`()                   // two run() at once → one insert per year
```

Dazu in `SettingsTest`: `birthday settings survive a round trip`, `birthday device values go to the device store only`.

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*BirthdaySyncTest' --tests '*SettingsTest'` → FAIL
- [ ] **Step 3:** `Settings` und `BirthdaySync` umsetzen, Läufe mit `Mutex` hintereinander → PASS
- [ ] **Step 4:** `PhoneBirthdayContacts`: `ContactsContract.Data` mit `Event.TYPE_BIRTHDAY`, nach Kontakt (`LOOKUP_KEY`) zusammengefasst, Vorname aus `StructuredName.GIVEN_NAME`. `currentKeys` löst alte Schlüssel über `Contacts.lookupContact` auf; nicht mehr auffindbare bleiben unverändert. `SecurityException` und `null`-Cursor ergeben `null`.
- [ ] **Step 5:** `LocalBirthdayCalendar`:
  - Alle Schreibzugriffe mit `CALLER_IS_SYNCADAPTER`, `ACCOUNT_TYPE_LOCAL`, `ACCOUNT_NAME = BuildConfig.APPLICATION_ID`, `Calendars.NAME = "birthdays"`. Einen vorhandenen Kalender mit diesen Werten übernehmen. Anzeigename „Birthdays“ / „Geburtstage“, `CAL_ACCESS_READ`, sichtbar.
  - Eintrag: ganztägig in `UTC`, `DTEND` am Folgetag, `AVAILABILITY_FREE`, `HAS_ALARM = 0`. `SYNC_DATA1` = `key`, `SYNC_DATA2` = `name`, `SYNC_DATA3` = `age` oder leer.
  - Schreiben mit `applyBatch` in Blöcken von 200.
- [ ] **Step 6:** Gerätetest `BirthdayCalendarTest` mit eigenem Kontonamen `cctest`: anlegen, ändern, lesen (alle Felder gleich), `Reminders` leer, zweites `apply` legt keinen zweiten Kalender an, `remove()` löscht nur diesen. Danach aufräumen. Nur diese Klasse auf `emulator-5582` ausführen → PASS.
- [ ] **Step 7:** Auslöser mit WorkManager: einmal täglich und nach Kontaktänderungen (`addContentUriTrigger(ContactsContract.AUTHORITY_URI, true)`, 5 s gesammelt, stellt sich nach jedem Lauf neu), dazu beim Öffnen der App. Bei `birthdays = false` sind beide Aufträge abgemeldet.
- [ ] **Step 8:** Commit `Sync birthdays from contacts into a local calendar`

### Task 4: Wecker und Mitteilung

**Files:** Create `birthdays/BirthdayAlarm.kt`; Modify `birthdays/BirthdaySync.kt`, `MainActivity.kt`, Manifest, Texte; Test `birthdays/BirthdayAlarmTest.kt`

**Interfaces:**
- Consumes: `nextReminderAt`, `dueBirthdays`, `BirthdayCalendar.entries()`, `SettingsStore`
- Produces:

```kotlin
class BirthdayReminder(calendar: BirthdayCalendar, store: SettingsStore, alarm: (Instant?) -> Unit,
                       notify: (List<UpcomingBirthday>) -> Unit, now: () -> Now) {
    suspend fun check()                                  // notifies what is due, stores birthdaysCheckedAt = now, sets the next alarm
    suspend fun setRules(rules: List<ReminderRule>)      // check() with the old rules, then stores and sets the alarm
}
fun birthdayLine(context: Context, birthday: UpcomingBirthday): String
```

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun `first check only sets the alarm`()                  // birthdaysCheckedAt null → no notification
@Test fun `due birthday notifies once`()                       // check() twice → notify once
@Test fun `new rule in the past does not notify`()             // 11:00 on the birthday, setRules(0/09:00) → no notification
@Test fun `clock set back starts from now`()                   // checkedAt in the future → stored as now, no crash
@Test fun `turned off cancels the alarm`()                     // alarm(null)
@Test fun `unreadable calendar keeps the last check`()         // entries() null → birthdaysCheckedAt unchanged
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*BirthdayAlarmTest'` → FAIL
- [ ] **Step 3:** `BirthdayReminder` umsetzen → PASS. Wecker mit `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP)`.
- [ ] **Step 4:** Empfänger (nicht exportiert) für den eigenen Wecker, `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`; jeder ruft `check()` mit `goAsync()`. Auch nach jedem Abgleich und beim Öffnen der App.
- [ ] **Step 5:** Eigener Mitteilungskanal „Birthdays“ / „Geburtstage“. Eine Person: ihre Zeile als Titel. Mehrere: „3 birthdays“ / „3 Geburtstage“ mit einer Zeile je Person. Antippen öffnet den Tag des ersten Geburtstags in der Tagesansicht. Texte:

| Abstand | mit Alter | ohne Jahr |
| --- | --- | --- |
| 0 | Mia wird heute 8 / Mia turns 8 today | Mia hat heute Geburtstag / It's Mia's birthday today |
| 1 | Mia wird morgen 8 / Mia turns 8 tomorrow | Mia hat morgen Geburtstag / It's Mia's birthday tomorrow |
| 7, 14, 21, 28 | Mia wird in 2 Wochen 8 / Mia turns 8 in 2 weeks | Mia hat in 2 Wochen Geburtstag / Mia's birthday is in 2 weeks |
| sonst | Mia wird in 3 Tagen 8 / Mia turns 8 in 3 days | Mia hat in 3 Tagen Geburtstag / Mia's birthday is in 3 days |

Wochen und Tage als `plurals`. Das Alter steht hier immer, wenn das Jahr bekannt ist, auch wenn es im Eintrag ausgeschaltet ist.

- [ ] **Step 6:** Commit `Remind of birthdays`

### Task 5: Einstellungen und Einzelheiten

**Files:** Create `ui/BirthdaysScreen.kt`; Modify `ui/CalendarsScreen.kt`, `MainActivity.kt`, die Detailansicht aus Abschnitt 2, Texte; Test `ui/BirthdaysViewModelTest.kt`

**Interfaces:**
- Consumes: Tasks 1 bis 4
- Produces: `@Composable fun BirthdaysScreen(viewModel: BirthdaysViewModel, onBack: () -> Unit)`, `BirthdaysViewModel` mit `turnOn()`, `turnOff()`, `setStyle(TitleStyle)`, `setRules(List<ReminderRule>)`, `hide(key: String)`, `unhide(key: String)`

- [ ] **Step 1: Tests schreiben:** `style change rewrites the titles`, `hidden person disappears and comes back`, `the same reminder twice is stored once`, `turning off removes calendar and alarm`
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests '*BirthdaysViewModelTest'` → FAIL, ViewModel umsetzen → PASS
- [ ] **Step 3:** Zeile „Birthdays“ / „Geburtstage“ in der Kalenderliste öffnet die Seite. Ganz oben der Hauptschalter. Beim Einschalten kommt die Frage nach den Kontakten, danach die nach den Mitteilungen, wenn sie noch fehlt. Bei Ablehnung bleibt der Schalter aus, mit Weg in die App-Einstellungen wie in Abschnitt 1. Darunter der Hinweis, dass man die Geburtstage vor dem Deinstallieren ausschaltet.
- [ ] **Step 4:** Vorschau mit dem nächsten Geburtstag aus den Kontakten, sonst „🎂 Mia Muster (7)“. Darunter Schalter für Emoji, „First name only“ / „Nur Vorname“, Alter und Geburtsjahr. Die Vorschau ändert sich sofort.
- [ ] **Step 5:** Erinnerungen als Liste mit Löschen und „Add reminder“ / „Erinnerung hinzufügen“: Auswahl am selben Tag, 1, 2, 3 Tage, 1, 2, 3, 4 Wochen vorher, dazu die Uhrzeit. Leere Liste heißt keine Erinnerung.
- [ ] **Step 6:** Ausgeblendete Personen mit „Show again“ / „Wieder einblenden“. Hinweise nur bei Bedarf: Kontaktzugriff fehlt, Mitteilungen sind aus, „2 birthdays could not be read“ / „2 Geburtstage nicht lesbar“.
- [ ] **Step 7:** Detailansicht eines Geburtstags: Datum, Alter, „Open contact“ / „Kontakt öffnen“ und „Hide“ / „Ausblenden“, kein Bearbeiten und Löschen.
- [ ] **Step 8:** Umstieg von Google: Auf `emulator-5582` war am 22.12.2026 kein Google-Konto mehr angemeldet. Ist dort keines, Timo um eine kurze Prüfung auf dem Handy bitten. Nur lesend prüfen, wie Googles Geburtstage im Kalenderspeicher stehen (erwartet: `OWNER_ACCOUNT` endet auf `#contacts@group.v.calendar.google.com`). Bei Treffer nach dem Einschalten einmal anbieten, ihn in clearcal auszublenden, mit dem Hinweis auf die eigene Auswahl anderer Apps. Liegen sie stattdessen im Hauptkalender, nur einen Hinweistext zeigen und nichts ausblenden. Ergebnis in die Spec schreiben.
- [ ] **Step 9:** Commit `Add birthday settings`

### Task 6: Abnahme und Unterlagen

**Files:** Modify `README.md`, Spec (Abschnitt „Noch nachzuweisen“); im Projektordner Changelog, Funktionen, Entscheidungen

- [ ] **Step 1:** `./gradlew testDebugUnitTest lintDebug assembleRelease` → grün. `aapt2 dump badging`: keine der verbotenen Berechtigungen.
- [ ] **Step 2:** Testkontakte im Emulator von Hand im Gerätespeicher anlegen: `Cctest Mia` heute mit Jahr, `Cctest Ohnejahr` heute, `Cctest Schalttag` 29.02.2000. Verweigert Android den Gerätespeicher, weil ein Google-Konto Standard ist, nicht ins Google-Konto ausweichen, sondern Timo fragen.
- [ ] **Step 3:** Prüfen: Einträge in allen vier Ansichten, in clearlauncher und in Google Kalender. Namen ändern → Eintrag folgt. Kontaktzugriff entziehen → Einträge bleiben.
- [ ] **Step 4:** Erinnerung wenige Minuten voraus stellen, mit `adb -s emulator-5582 shell dumpsys deviceidle force-idle` prüfen, Verspätung notieren, danach `unforce`. Mehr als 15 Minuten Verspätung: mit Timo über genaue Wecker entscheiden. Emulator neu starten und Wecker mit `dumpsys alarm` prüfen; vorher sicherstellen, dass keine andere Sitzung ihn nutzt.
- [ ] **Step 5:** Einstellungsseite in Deutsch und Englisch, hell und dunkel, Schrift 200 %, von rechts nach links. Danach alles zurückstellen.
- [ ] **Step 6:** Geburtstage ausschalten → Kalender ist weg. Nur die eigenen `Cctest`-Kontakte löschen.
- [ ] **Step 7:** Unterlagen nachführen, Commit `Document birthdays`. Danach `superpowers:finishing-a-development-branch`: Zusammenführen und Push erst nach Timos Ja.
