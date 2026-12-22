# clearcal 1.0 – Entwurf

Stand: 22.12.2026 · Status: freigegeben von Timo am 22.12.2026

**[Timo]** = vom Inhaber gesagt oder ausgewählt. **[Vorschlag]** = von Claude ergänzt, gilt mit der Freigabe dieses Dokuments. Begriffe nach `GLOSSARY.md`, technische Gründe in `docs/adr/`.

## Worum es geht

Ein schlichter Kalender für Android, der Termine übersichtlich zeigt und schnell neue anlegt. Ohne Werbung, ohne clearcal-Konto. Er nutzt alle Kalender auf dem Handy und verbindet sich auf Wunsch selbst mit einem CalDAV-Server. [Timo]

## Nicht-Ziele für 1.0

Alles aus der Prio-Liste in `clearcal-funktionen.md`, vor allem: weitere Sprachen, Schlummern, besondere Wiederholungen anlegen, Schulferien, Monats-Widget, Ziehen, Aufgaben, Einladungen. [Timo]

## Anti-Ziele (Fehlschlag, auch wenn es technisch läuft)

- Ein Termin geht verloren oder ändert sich, ohne dass man es merkt.
- Ein Termin steht wegen Zeitzone, Sommerzeit oder ganztägig am falschen Tag.
- Eine Erinnerung kommt nicht.
- clearcal geht ins Internet, ohne dass ein CalDAV-Konto eingerichtet ist.

## Erster Start

Eine Auswahlseite mit drei Wegen, die sich kombinieren lassen und später auch in den Einstellungen stehen [Timo]:

1. **Kalender auf diesem Handy:** Google, DAVx⁵ und andere, die schon eingerichtet sind.
2. **Mit Server verbinden:** eigenes CalDAV-Konto.
3. **Ohne Konto:** legt einen lokalen Kalender an.

Danach fragt Android nach dem Kalenderzugriff. Anschließend bietet clearcal die Geburtstage an und fragt nach den Kontakten. [Timo] Wer ablehnt, wird nicht wieder gefragt und kann sie in der Kalenderliste einschalten. [Vorschlag] Zuletzt kommen die Mitteilungen (ab Android 13) und, falls Google Kalender installiert ist, der Hinweis auf doppelte Erinnerungen. [Vorschlag zur Reihenfolge]

## Ansichten

- Leiste unten mit Monat, Woche, Tag und Agenda. Oben Monat und Jahr, „Heute“ und die Suche. Plus-Knopf unten am Rand. [Timo]
- Beim allerersten Start der Monat, danach die zuletzt benutzte Ansicht, immer bei heute. [Timo]
- **Monat:** Punkte in der Farbe des Kalenders, darunter die Termine des angetippten Tages. [Timo] Höchstens drei Punkte je Tag. [Vorschlag]
- **Woche und Tag:** Stundenraster, ganztägige Termine oben, Linie für die aktuelle Uhrzeit. Überschneidungen stehen nebeneinander. [Vorschlag]
- **Agenda:** fortlaufend nach Tagen, ab heute; leere Tage fehlen. [Vorschlag]
- Wischen blättert in Monat, Woche und Tag. [Vorschlag]
- Wochenstart nach der Region des Handys, änderbar auf Montag, Samstag oder Sonntag. Kalenderwochen lassen sich ausblenden. [Timo] Beginnt die Woche am Montag, zählen sie nach ISO 8601, sonst nach der Region. [Vorschlag]

## Termin anlegen und ändern

Das Plus öffnet ein Formular, dessen Titelzeile mitliest: „Zahnarzt Dienstag 15 Uhr“ füllt Datum und Uhrzeit in die Felder darunter. [Timo] Der erkannte Teil wird markiert und beim Sichern aus dem Titel entfernt. Antippen der Markierung hebt die Erkennung auf. Ein von Hand geändertes Feld überschreibt die Texterkennung nicht mehr. [Vorschlag]

Regeln der Texterkennung (App-Sprache und Englisch, eigene Regeln ohne Bibliothek wie bei cleartasks):

| Eingabe | Ergebnis |
| --- | --- |
| Wochentag, auch wenn heute dieser Tag ist | der nächste, nie heute; an einem Dienstag meint „Dienstag“ den in einer Woche [Timo] |
| „nächsten Dienstag“ | der Dienstag der nächsten Kalenderwoche [Vorschlag] |
| nur Uhrzeit | heute, wenn sie noch kommt, sonst morgen [Vorschlag] |
| Datum ohne Uhrzeit | ganztägig [Vorschlag] |
| nichts erkannt | gewählter Tag, nächste volle Stunde [Vorschlag] |
| keine Dauer | 1 Stunde; „15 bis 17 Uhr“ wird erkannt [Vorschlag] |

- Neue Termine landen im einstellbaren Standardkalender, im Formular je Termin wechselbar. [Timo]
- Neue Termine haben keine Erinnerung. In den Einstellungen lässt sich ein Standard festlegen, getrennt für Termine mit Uhrzeit und ganztägige. [Timo; Trennung: Vorschlag]
- Bei einer Serie fragt clearcal: nur dieser Termin, dieser und alle folgenden, alle. [Vorschlag]
- Eine Regel, die das Formular nicht abbilden kann, wird als Text gezeigt und bleibt beim Ändern anderer Felder erhalten. [Vorschlag]
- Nach dem Löschen einige Sekunden „Rückgängig“. [Timo] Gelöscht wird erst danach. Endet die App vorher, bleibt der Termin stehen. [Vorschlag]
- Kalender ohne Schreibrecht zeigen Termine nur an. [Vorschlag]
- Farbe je Kalender und je Termin. Ort antippen öffnet die Karten-App, Links und Telefonnummern in der Beschreibung sind antippbar. [Timo, 21.12.2026]
- clearcal nimmt die normalen Android-Aufrufe für „Termin anzeigen“ und „Termin anlegen“ an, damit andere Apps es öffnen können. [Timo, 21.12.2026]

## Erinnerungen

- Der Kalenderspeicher von Android löst Erinnerungen aus und meldet sie an Kalender-Apps (`CalendarContract.ACTION_EVENT_REMINDER`, von den Einschränkungen für Hintergrund-Broadcasts ausgenommen). clearcal zeigt daraufhin die Mitteilung und braucht dafür keine Berechtigung für genaue Wecker. [Vorschlag, im Emulator zuerst nachweisen]
- Mit einer zweiten Kalender-App kämen Erinnerungen doppelt. clearcal erklärt das beim Einrichten, mit einem Knopf zu den Mitteilungs-Einstellungen der anderen App. [Timo]

## Eigener CalDAV-Sync

Grundlage ist ADR 0005: eigenes Android-Konto mit Sync-Adapter, mehrere Konten möglich. [Timo]

**Verbinden.** Der Nutzer wählt Hetzner, mailbox.org, Nextcloud oder „Anderer Server“, dann Anmeldename und Passwort, bei Nextcloud und „Anderer Server“ auch die Adresse. Danach wählt er die Kalender aus. [Vorschlag] Bei „Anderer Server“ sucht clearcal über `/.well-known/caldav`.

Für Hetzner ist die Adresse fest hinterlegt, laut DAVx⁵ `https://webmail.your-server.de/rpc.php/`, der Anmeldename ist die E-Mail-Adresse. Hetzners eigene Anleitung nennt nur Adressen je Kalender und keine automatische Suche. Deshalb rät clearcal nicht über die eigene Domain, sonst gingen Anfragen auf nicht vorhandene Seiten.

**Abgleichen.**
- Eigene Änderungen gehen sofort hoch, sobald Internet da ist. Abgeholt wird stündlich, einstellbar auf 15 Minuten, 1 Stunde, 4 Stunden, täglich oder nur von Hand; dazu beim Öffnen, wenn der letzte Abgleich älter als 15 Minuten ist, und mit „Jetzt abgleichen“. [Timo]
- Anfragen laufen nacheinander, nie parallel. Bei Fehlern wachsen die Pausen. Bei falschem Passwort hält der Sync an und fragt nach, statt es weiter zu versuchen. [Vorschlag]
- Vor dem Hochladen holt clearcal die aktuelle Server-Fassung und ändert darin nur die bearbeiteten Felder. So bleiben Angaben erhalten, die clearcal nicht kennt. [Vorschlag]

**Konflikte** (ADR 0006).

| Handy | Server | Ergebnis |
| --- | --- | --- |
| geändert | geändert | Server gilt, Mitteilung mit „Meine Fassung nehmen“ [Timo] |
| geändert | gelöscht | der geänderte Termin bleibt und wird wieder hochgeladen [Timo] |
| gelöscht | geändert | der geänderte Termin kommt zurück aufs Handy [Timo] |

Die eigene Fassung bleibt 30 Tage aufgehoben, auch wenn die Mitteilung weggewischt wird; offene Konflikte stehen beim Konto in den Einstellungen. Sind beide Fassungen gleich, gibt es keinen Konflikt. [Vorschlag]

**Verschlüsselung** (ADR 0007). HTTPS ist der Normalfall. Ohne gültige Verschlüsselung geht es nur nach einer deutlichen Warnung. [Timo] Im Einzelnen [Vorschlag]:
- `http://` nur, wenn der Nutzer es selbst so eingibt. clearcal wechselt nie von sich aus dorthin, auch nicht bei einer Weiterleitung.
- Bei einem selbst ausgestellten Zertifikat zeigt clearcal den Fingerabdruck und vertraut danach nur genau diesem Zertifikat. Ändert es sich, hält der Sync an und fragt neu.
- Das Passwort geht erst nach der Bestätigung hinaus. Das Konto zeigt dauerhaft „Nicht verschlüsselt“.

## Lokale Kalender, Feiertage, Geburtstage

- **Lokaler Kalender:** ohne Konto, nur auf dem Handy. [Timo]
- **Feiertage:** gerechnet, als Kalender aufs Handy geschrieben (ADR 0002). [Timo] Vom Vorjahr bis fünf Jahre voraus, jährlich verlängert. Feiertage, die nur in einem Teil des Landes gelten (Mariä Himmelfahrt in Bayern, Fronleichnam in Sachsen und Thüringen), tragen den Zusatz „regional“. [Vorschlag]
- **Geburtstage:** aus den Kontakten gelesen und als lokaler Kalender aufs Handy geschrieben. Aussehen des Eintrags und Erinnerungen sind einstellbar, clearcal erinnert selbst (ADR 0008). Einzelheiten in `2026-12-22-geburtstage-design.md`. [Timo]

## ICS und Sicherung

- Einzelne Termine und ganze Kalender lassen sich exportieren, ICS-Dateien importieren; vor dem Import zeigt clearcal Anzahl und Zielkalender. Gleiche Termine (gleiche UID) werden nicht doppelt angelegt. [Vorschlag]
- Die tägliche Sicherung umfasst alle Kalender, auch Google und CalDAV. [Timo] Je Kalender eine Datei, jeweils die letzten 3. Feiertage und Geburtstage bleiben draußen, weil clearcal sie jederzeit neu erzeugt. [Vorschlag]
- Schlägt die Sicherung drei Tage nacheinander fehl, kommt eine Mitteilung. [Vorschlag]

## Suche und Widget

- Suche über Titel, Ort und Beschreibung, Treffer als Agenda, ab heute vorwärts und darüber die vergangenen. [Vorschlag]
- Agenda-Widget mit den nächsten Terminen; Antippen öffnet den Termin, Plus legt einen neuen an. [Vorschlag]

## Technik

Wie clearsum: Kotlin, Jetpack Compose, ab Android 8.0, Paket `eu.clearcal.app`, Debug-Version `eu.clearcal.app.debug`. [Timo] Name der Debug-App „dev clearcal“. [Timo, Regel für alle clear-Apps]

- Termine liegen nur im Kalenderspeicher von Android, eine zweite Kopie gibt es nicht. Room hält nur, was dort nicht hinpasst: aufgehobene Konfliktfassungen und Sync-Zustand. DataStore hält die Einstellungen.
- Reiner Kotlin-Kern ohne Android, mit Unit-Tests: Texterkennung, Feiertage, Konfliktregel, Kalenderwochen.
- Kandidaten, Lizenz vor Einbau prüfen: dav4jvm, ical4j, lib-recur, OkHttp, Glance (Widget).
- Berechtigungen: Kalender, Kontakte, Mitteilungen, Internet, Sync- und Konto-Rechte.
- Die Android-Sicherung nimmt nur Einstellungen mit, keine Passwörter und keine Konfliktfassungen.
- Sync-Tests gegen Radicale auf dem PC. Gegen Hetzner nur zum Schluss, einzelne Läufe mit Pausen.

## Bauabschnitte [Vorschlag]

Jeder Abschnitt endet mit einer Version, die im Emulator läuft.

1. Gerüst, Kalender lesen, vier Ansichten, Kalenderliste
2. Termin ansehen, anlegen und ändern, Texterkennung, Erinnerungen, Aufrufe aus anderen Apps
3. Lokaler Kalender, Feiertage, Geburtstage, ICS, Sicherung
4. CalDAV-Sync
5. Suche, Widget, erster Start, Feinschliff

Der Sync ist der größte und riskanteste Teil. Er kommt nach den Grundlagen, damit clearcal vorher schon mit Google und DAVx⁵ benutzbar ist.

## Noch nachzuweisen

- Erinnerungen über den Kalenderspeicher kommen auch bei schlafendem Gerät pünktlich (Abschnitt 2).
- Die Hetzner-Adresse von DAVx⁵ funktioniert mit einem echten Postfach (Abschnitt 4).
- Ein Schreibzugriff auf Google-Kalender aus clearcal wird von Google hochgeladen (Abschnitt 2).
