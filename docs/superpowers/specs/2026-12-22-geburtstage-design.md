# Geburtstage – Entwurf

Stand: 22.12.2026 · Status: freigegeben von Timo am 22.12.2026

Ergänzt `2026-12-22-mvp-design.md` und ersetzt dort die Zeile „Geburtstage“. Gebaut wird in Bauabschnitt 3. **[Timo]** = vom Inhaber gesagt oder ausgewählt. **[Vorschlag]** = von Claude ergänzt, gilt mit der Freigabe.

## Worum es geht

Niemand soll einen Geburtstagskalender von Hand pflegen müssen. clearcal nimmt die Geburtstage aus den Kontakten, und jeder bestimmt selbst, wie der Eintrag aussieht und wann er erinnert wird. Auslöser: Google schreibt fest „🎂 Name hat Geburtstag“, ohne Alter und ohne Auswahl. [Timo]

## Nicht-Ziele

- Geburtstage ohne Kontakt anlegen. Wer jemanden sehen will, legt einen Kontakt an, der auch nur ein Geburtsdatum haben kann. [Timo]
- Geburtstage im Browser oder in einem Online-Kalender. [Timo]
- Ein Baustein „hat Geburtstag“ im Eintrag; das Emoji sagt es schon. [Timo]
- Kontakte ändern, andere Jahrestage, eigene Titel oder Erinnerungen je Person, freie Titelvorlage mit Platzhaltern. [Vorschlag]

## Anti-Ziele

- Ein Geburtstag steht am falschen Tag oder mit falschem Alter.
- Eine Erinnerung kommt gar nicht oder von clearcal doppelt.
- Ein geänderter oder gelöschter Kontakt hinterlässt alte Einträge.

## Eintrag

Schalter in den Einstellungen, darüber eine Live-Vorschau:

| Baustein | Auswahl [Timo] | Ab Werk [Vorschlag] |
| --- | --- | --- |
| Emoji 🎂 | an, aus | an |
| Name | ganzer Name, nur Vorname | ganzer Name |
| Alter | an, aus | an |
| Geburtsjahr | an, aus | aus |

Beispiele [Vorschlag]:

- ab Werk: `🎂 Mia Muster (7)`
- nur Vorname: `🎂 Mia (7)`
- Geburtsjahr statt Alter: `🎂 Mia (2019)`
- beides: `🎂 Mia (7, 2019)`
- Jahr unbekannt: `🎂 Mia`, die Klammer fällt weg [Timo: das Jahr kann fehlen]

Das Alter ist das an diesem Geburtstag erreichte. Hat ein Kontakt keinen Vornamen, gilt der Anzeigename. [Vorschlag]

## Erinnerungen

- Mehrere Erinnerungen, je mit Vorlauf (am selben Tag bis 4 Wochen vorher) und Uhrzeit. Sie gelten für alle Geburtstage. [Timo: einstellbar; Einzelheiten: Vorschlag]
- Ab Werk eine: am selben Tag um 10 Uhr. [Vorschlag nach Timos eigenem Wunsch] Erinnerungen lassen sich ganz ausschalten.
- clearcal erinnert selbst, nicht über den Kalenderspeicher. [Timo]
- Text: „Mia wird heute 8“, „Mia wird in 2 Wochen 8“, ohne Jahr „Mia hat heute Geburtstag“. Der Name folgt der Einstellung oben. Fallen mehrere auf denselben Zeitpunkt, kommt eine gemeinsame Mitteilung. Antippen öffnet den Tag in clearcal. [Vorschlag]
- War das Handy zur Zeit der Erinnerung aus, kommt sie nach dem Einschalten noch, solange der Geburtstag nicht vorbei ist. [Vorschlag]
- cleardays und clearcontacts dürfen auch erinnern; jede App wird einzeln eingestellt (Entscheidung bei cleardays vom 22.12.2026).

## Kalender auf dem Handy

- Eigener lokaler Kalender „Geburtstage“, damit clearlauncher, Widgets und andere Kalender-Apps ihn sehen. [Timo: nur auf dem Handy] Folge: Apps mit Kalenderzugriff sehen auch Namen und Alter.
- Für andere Apps nur lesbar. Antippen eines Geburtstags in clearcal zeigt die Einzelheiten mit einem Knopf zum Kontakt. [Vorschlag]
- Ganztägige Einzeltermine statt einer Serie, weil sich das Alter jedes Jahr ändert. Vom Vorjahr bis fünf Jahre voraus, laufend verlängert, wie bei den Feiertagen. Keine Einträge vor dem ersten Geburtstag. [Vorschlag]
- 29. Februar: in anderen Jahren am 1. März, wie bei cleardays. [Vorschlag]
- Die Einträge tragen keine Kalender-Erinnerung, damit keine zweite App erinnert.
- Einzelne Personen lassen sich ausblenden und in den Einstellungen wieder einblenden. Ausgeblendete werden auch nicht erinnert. [Vorschlag]
- Nicht in der ICS-Sicherung, weil clearcal den Kalender jederzeit neu erzeugt (wie in der MVP-Spec).

## Abgleich mit den Kontakten [Vorschlag]

- Beim Öffnen, nach Änderungen an den Kontakten und einmal täglich. Geschrieben wird nur, was sich geändert hat.
- Ein zusammengeführter Kontakt ergibt einen Eintrag, auch wenn mehrere Konten denselben Geburtstag liefern. Bei Abweichungen gilt ein Datum mit Jahr vor einem ohne.
- Gelesen werden Daten mit und ohne Jahr. Das Jahr 1604, mit dem manche Apps „unbekannt“ speichern, gilt als fehlend. Nicht lesbare Daten werden übersprungen und in den Einstellungen gezählt.
- Wird der Kontaktzugriff entzogen, bleiben die Einträge stehen, und die Einstellungen weisen darauf hin. Schaltet der Nutzer die Geburtstage aus, löscht clearcal den Kalender.
- Wird clearcal deinstalliert, bleibt ein lokaler Kalender auf dem Handy stehen. Die Einstellungen sagen deshalb, dass man die Geburtstage vorher ausschaltet. Nach einer Neuinstallation übernimmt clearcal den vorhandenen Kalender, statt einen zweiten anzulegen.

## Umstieg von Google [Vorschlag]

Findet clearcal Googles Geburtstagskalender auf dem Handy, bietet es einmal an, ihn in clearcal auszublenden. Andere Apps wie clearlauncher haben eine eigene Auswahl, darauf weist clearcal hin. Es löscht keinen fremden Kalender, auch nicht „Geburtstage manuell“.

## Ansätze

| Ansatz | Dafür | Dagegen |
| --- | --- | --- |
| **Lokaler Kalender, clearcal erinnert selbst** – gewählt [Timo] | in Widgets sichtbar, eine Mitteilung, freie Zeiten und Texte | eigene Wecker nötig |
| Lokaler Kalender, Android erinnert | ein Weg für alle Erinnerungen | andere Kalender-Apps können dieselbe Erinnerung melden |
| Zusätzlich in einen Online-Kalender schreiben | auch im Browser sichtbar | Geburtstage in der Cloud, Schutz vor doppelten Einträgen nötig |

## Technik

- Kotlin-Kern ohne Android, mit Unit-Tests: Datum lesen, Alter, 29. Februar, Titel, nächste Erinnerungen, Unterschied zwischen Soll und Bestand.
- Nur der jeweils nächste Wecker ist gestellt. Neu berechnet wird nach dem Auslösen, Neustart, App-Update, Zeit- oder Zeitzonenwechsel und nach jedem Abgleich.
- Ohne Berechtigung für genaue Wecker. Eine Erinnerung darf deshalb einige Minuten später kommen. [Vorschlag]
- Tests im Dev-Emulator nur mit eigenen lokalen Testkontakten; echte Kontakte bleiben unberührt.

## Noch nachzuweisen

- Wie pünktlich der Wecker bei schlafendem Gerät kommt. Reicht es nicht, wird die Berechtigung für genaue Wecker neu entschieden.
- clearlauncher und Google Kalender zeigen den lokalen Kalender richtig an.
- Google Play verlangt ab API-Ziel 37 eine Begründung für `READ_CONTACTS` (Pflicht ab 27.01.2027). Geprüft am 22.12.2026: Unter „Contact Management“ steht das Verwalten aller Geburtstage als Beispiel. Kalender-Apps nennt die Seite nicht, eine Zusage ist das also nicht. Quelle: [Play-Console-Hilfe](https://support.google.com/googleplay/android-developer/answer/16935362).

## Nach der Freigabe nachzuführen

MVP-Spec (Geburtstage, erster Start), `GLOSSARY.md` (**Birthday calendar** ist dann ein **Local calendar**, **Backup** nimmt ihn aus), ADR zur eigenen Erinnerung, Funktionen und Entscheidungen im Projektordner sowie die überholte Rangfolge bei clearcontacts.
