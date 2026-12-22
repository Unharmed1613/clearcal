# Losfahr-Erinnerung – Entwurf

Stand: 22.12.2026 · Status: freigegeben von Timo am 22.12.2026

Kommt nach 1.0 und ergänzt `2026-12-22-mvp-design.md`. **[Timo]** = vom Inhaber gesagt oder ausgewählt. **[Vorschlag]** = von Claude ergänzt, gilt mit der Freigabe. Begriffe nach `GLOSSARY.md`.

## Worum es geht

Bei einem Termin mit Ort meldet clearcal rechtzeitig, dass man losfahren muss, passend zur Fahrzeit und mit einem Knopf „Navigation starten“. Heute erledigt das ein selbst gebautes MacroDroid-Makro; clearcal soll es von alleine können. [Timo] Bequemlichkeit geht hier vor, aber nur für den, der es einschaltet. [Timo]

## Nicht-Ziele [Vorschlag]

- Bahn, Fahrrad und zu Fuß. Gerechnet wird mit dem Auto.
- Fahrt vom vorigen Termin aus, Rückfahrt, Fahrzeit als eigener Block im Kalender.
- Karte oder Navigation in clearcal.
- „Nicht stören“ im Termin; das bleibt bei clearautomate.

## Anti-Ziele

- Die Meldung kommt zu spät oder gar nicht, obwohl clearcal eine Fahrzeit kannte.
- clearcal fragt den Routendienst oder den Standort ab, ohne dass man es eingeschaltet hat.
- Ein falsch erkannter Ort führt unbemerkt zu einer falschen Abfahrtszeit.

## Auswahl

Ab Werk ist alles aus. [Timo] Die Einrichtung erklärt einmal, was es gibt; dieselbe Auswahl steht in den Einstellungen. [Timo]

> **Rechtzeitig losfahren?**
> clearcal kann dich bei Terminen mit Ort passend zur Fahrzeit erinnern.
>
> - Nein, danke
> - Von zu Hause aus: *Adresse eingeben*
> - Von dort, wo ich gerade bin: *Adresse eingeben und Standort erlauben*

- Wem ein fester Abstand reicht, zum Beispiel immer 1 Stunde vorher, stellt wie in 1.0 die Standard-Erinnerung ein. [Timo] Die Seite verweist darauf. Beides geht auch zusammen. [Vorschlag]
- Unter der Auswahl steht, was an wen geht: Start und Ziel an den Routendienst, mit Namen und Link zu dessen Datenschutz. Titel, Beschreibung und Gäste werden nie gesendet. [Vorschlag]
- Wer clearcal schon benutzt, bekommt die Seite nach dem Update nicht aufgedrängt, sondern findet sie in den Einstellungen. [Vorschlag]
- Vorlauf vor der Abfahrt: 10 Minuten, einstellbar. [Vorschlag nach dem Makro]
- Im einzelnen Termin lässt sich die Losfahr-Erinnerung ausschalten. Bei einer Serie fragt clearcal wie in 1.0: nur dieser, dieser und alle folgenden, alle. [Vorschlag]
- Je Kalender ein- und ausschaltbar. Vorausgewählt sind sichtbare Kalender, in die man schreiben darf; Feiertage und Geburtstage zählen nie. So lässt sich ein geteilter Familienkalender ausnehmen, damit nicht der Zahnarzttermin eines anderen „Jetzt losfahren“ auslöst. [Vorschlag]

## Beim Anlegen eines Termins

Sobald ein Ort eingetragen ist, rechnet clearcal die Fahrzeit von zu Hause, für die Ankunft zum Terminbeginn. [Timo: gleich beim Anlegen, von zu Hause]

```
Essen mit Anna
Fr 19:00
Ort: Trattoria Roma, Hauptstr. 5, Bremen   ✓ gefunden

Fahrzeit   ca. 35 Min. von zu Hause
Losfahren  18:25, Erinnerung um 18:15
```

- Adressen und Namen wie ein Restaurant gehen beide. [Timo] Gesucht wird, wenn das Ortsfeld verlassen wird, nicht bei jedem Buchstaben. Gesucht wird bevorzugt in der Nähe von zu Hause, ohne Beschränkung auf ein Land. [Vorschlag]
- clearcal zeigt die gefundene Adresse. Bei mehreren passenden Treffern wählt man aus. [Vorschlag]
- Sichern geht immer, auch ohne Internet oder Treffer. Die Fahrzeit wird dann nachgeholt. [Vorschlag]
- Fahrzeit und Abfahrt stehen in clearcal beim Termin, nicht in der Beschreibung des Kalendereintrags. Sonst würden sie zu Google oder zum Server hochgeladen, wären für Gäste sichtbar und veralteten dort. [Vorschlag]

## Andere Termine

- Termine aus Google, vom Server oder aus anderen Apps rechnet clearcal, sobald sie in den nächsten 7 Tagen liegen. [Vorschlag]
- Eindeutig ist eine vollständige Adresse mit einem Treffer oder ein Name, zu dem es im Umkreis von 50 km um zu Hause genau einen passenden Treffer gibt. Der Termin zeigt dann die gefundene Adresse mit „automatisch gefunden“; antippen ändert sie. [Vorschlag]
- Ist der Ort nicht eindeutig, rät clearcal nicht: lieber einmal nachfragen als am falschen Ort ankommen. Der Termin zeigt „Ort prüfen“, und statt der Losfahr-Erinnerung kommt der Hinweis ohne Fahrzeit (siehe Mitteilung). [Vorschlag]
- Übersprungen werden ganztägige und abgesagte Termine, selbst abgelehnte Einladungen, Orte, die nur ein Link oder ein Online-Raum sind (Teams, Zoom, Meet), und Fahrten unter 3 Minuten. [Vorschlag nach dem Makro] Mit Standort entscheidet über die 3 Minuten erst die letzte Prüfung, denn wer unterwegs ist, muss auch zum Termin neben der eigenen Wohnung losfahren.
- Über 6 Stunden Fahrzeit gibt es keine Losfahr-Erinnerung, weil dann meist kein Auto oder ein anderer Startort im Spiel ist. Der Termin zeigt die Fahrzeit und diesen Grund. [Vorschlag]
- Bei Serien wird jeder Termin einzeln behandelt, der gefundene Ort aber wiederverwendet. [Vorschlag]

## Nachrechnen

- Ändern sich Ort, Beginn oder Heimatadresse, rechnet clearcal neu. [Timo: regelmäßig prüfen; Einzelheiten: Vorschlag]
- Zusätzlich 2 Stunden und noch einmal 30 Minuten vor der geplanten Mitteilung, weil sich der Verkehr ändert. Jede der beiden Prüfungen läuft höchstens einmal je Termin. Verschiebt die erste die Mitteilung, richtet sich die zweite nach der neuen Zeit. [Vorschlag]
- **Mit Standort** gilt bei diesen beiden Prüfungen der aktuelle, ungefähre Standort als Start. Liegt er nah an der Heimatadresse oder ist er nicht verfügbar, gilt zu Hause. [Timo: Standort als Angebot; Einzelheiten: Vorschlag] Zu keiner anderen Zeit fragt clearcal den Standort im Hintergrund ab.
- Wer unterwegs weiter weg ist, als die 2 Stunden reichen, bekommt die Meldung erst bei dieser Prüfung, dann mit „Jetzt losfahren“. Diese Grenze ist bewusst: Häufigere Standortabfragen wären dafür der Preis.
- Der Wecker steht ab der ersten Berechnung. Schlägt eine Prüfung fehl, bleibt die letzte bekannte Zeit gültig.

## Mitteilung

> **In 10 Min. losfahren: Essen mit Anna**
> Ca. 35 Min. von zu Hause · Trattoria Roma, Hauptstr. 5
> [Navigation starten]

- Zur Abfahrtszeit wechselt dieselbe Mitteilung ohne neuen Ton auf „Jetzt losfahren“. Mit Beginn des Termins verschwindet sie. [Vorschlag]
- Ist die Zeit schon vorbei, etwa bei einem kurzfristig angelegten Termin, kommt sofort „Jetzt losfahren“. [Vorschlag]
- „Navigation starten“ öffnet die Karten-App mit dem Ziel genau dieses Termins. [Timo: der Knopf] Sie rechnet ab dem echten Standort.
- Gibt es keine Fahrzeit, kommt 2 Stunden vorher „Termin mit Ort, Fahrzeit unbekannt“ mit demselben Knopf. [Vorschlag nach dem Makro]
- clearcal erinnert selbst mit eigenem Wecker, wie bei Geburtstagen (ADR 0008), und schreibt keine Erinnerung in den Termin. So meldet sich keine zweite App, es geht auch in Kalendern ohne Schreibrecht, und die Zeit darf sich noch verschieben. [Vorschlag; im Gespräch war zuerst eine Erinnerung im Termin vorgesehen]

## Ansätze

| Ansatz | Dafür | Dagegen |
| --- | --- | --- |
| Fahrzeit je Ort selbst eintragen | kein Routendienst | nicht von alleine |
| Nur von zu Hause | kein Standort, keine Freigabe von Google | falsch, wenn man woanders ist |
| **Von zu Hause, Standort als Zusatz** – gewählt [Timo] | jeder wählt selbst, stimmt auch unterwegs | Google muss den Standort im Hintergrund freigeben |

## Routendienst

Er muss Orte mit Namen finden, eine Ankunftszeit annehmen und Verkehr kennen. Die Server aus dem Makro scheiden aus: OSRM ist ein Demo-Server, und [Nominatim](https://operations.osmfoundation.org/policies/nominatim/) begrenzt die Anfragen für die ganze App zusammen und rät von regelmäßigen App-Abfragen stark ab.

| Dienst | Kostenlos im Monat | Befund (22.12.2026) |
| --- | --- | --- |
| **[TomTom](https://docs.tomtom.com/pricing)** – Kandidat [Vorschlag] | 20.000 Routen, 20.000 Adressen, Ortssuche 5.000 bis 10.000, ohne Kreditkarte | rechnet mit Verkehr und Ankunftszeit; Nutzungsbedingungen waren nicht lesbar |
| [Mapbox](https://www.mapbox.com/pricing) – Ersatz | 100.000 Routen, 100.000 Adressen | mit Ankunftszeit nur Erfahrungswerte; Orte aus der kostenlosen Suche darf man nicht speichern |
| [Google](https://developers.google.com/maps/billing-and-pricing/pricing) | 5.000 bis 10.000 Routen | keine Ankunftszeit fürs Auto; Speichern der Fahrzeit offenbar nicht erlaubt |

- Mit einer Berechnung und zwei Prüfungen je Termin reichen 20.000 Routen für rund 6.600 Termine im Monat, alle Nutzer zusammen. Bei 20 Terminen mit Ort je Nutzer sind das höchstens etwa 330 Nutzer. Änderungen kommen dazu, und die Ortssuche mit Namen kann früher leer sein.
- clearcal gibt von sich aus kein Geld aus: Es bleibt beim kostenlosen Kontingent, mit einer Obergrenze je Gerät und Tag. Wird es knapp, entscheidet Timo über einen bezahlten Tarif oder einen anderen Dienst. [Vorschlag]
- Der Dienst steckt hinter einer eigenen Schnittstelle, damit er sich austauschen lässt.
- Der Schlüssel liegt in der App und lässt sich auslesen. Er kommt nicht ins öffentliche Repo und wird beim Anbieter so weit wie möglich auf clearcal beschränkt.
- Ist das Kontingent leer, gilt die letzte bekannte Fahrzeit, sonst der Hinweis ohne Fahrzeit.

## Technik

- Kotlin-Kern ohne Android, mit Unit-Tests: Welche Termine zählen, Online-Orte erkennen, Abfahrt und nächster Wecker, wann nachgerechnet wird, Ersatz bei Fehlern.
- Fahrzeit, gefundener Ort und „aus für diesen Termin“ liegen in Room. Die Heimatadresse bleibt auf dem Handy und kommt nicht in die Android-Sicherung.
- Genaue Wecker sind hier nötig: Ohne sie lässt Android sich bis zu etwa eine Stunde Zeit (bei clearautomate gemessen). Google nennt Kalender-Apps als Beispiel für `USE_EXACT_ALARM` (ab Android 13); für Android 12 gilt `SCHEDULE_EXACT_ALARM`.
- Neu gestellt werden die Wecker nach Neustart, App-Update, Zeit- oder Zeitzonenwechsel und nach Änderungen im Kalender.
- Standort: nur der ungefähre (`ACCESS_COARSE_LOCATION`) mit `ACCESS_BACKGROUND_LOCATION`. Vor der Android-Abfrage erklärt clearcal, dass der Standort auch bei geschlossener App benutzt wird und wofür.
- Wird der Standort entzogen, rechnet clearcal von zu Hause weiter und sagt es in den Einstellungen.

## Bauabschnitte [Vorschlag]

1. **Von zu Hause:** Auswahl, Ortssuche, Fahrzeit, Wecker, Mitteilung. Eigene Veröffentlichung.
2. **Aktueller Standort:** eigene Veröffentlichung danach, damit eine Ablehnung durch Google Abschnitt 1 nicht aufhält.

Google erlaubt den Standort im Hintergrund nur, wenn er [zur Kernfunktion gehört](https://support.google.com/googleplay/android-developer/answer/9799150), und will Erklärung, Video, Hinweis in der App und Datenschutzerklärung. Eine abschaltbare Zusatzfunktion kann abgelehnt werden. Dann kommt stattdessen ein Knopf „Von hier neu rechnen“ in die Mitteilung, der clearcal öffnet und den Standort nur in diesem Moment liest.

## Noch nachzuweisen

- TomToms Bedingungen: Fahrzeit ohne TomTom-Karte zeigen, auf dem Handy speichern, an eine andere Karten-App übergeben, kostenlos in einer veröffentlichten App, Pflichtangaben. Passt etwas nicht, wird Mapbox genauso geprüft.
- Ob TomTom Restaurants mit Namen zuverlässig findet und ob der Verkehr auch für Tage im Voraus geschätzt wird.
- Netz und Standort sind verfügbar, wenn der Wecker ein schlafendes Gerät weckt.
- Die neuen Standortregeln für Apps ab API-Ziel 37 (ab 27.01.2027): ob sie Abfragen im Hintergrund einschränken.
