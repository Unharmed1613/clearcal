# Losfahr-Erinnerung – Entwurf

Stand: 22.12.2026 · Status: freigegeben von Timo am 22.12.2026, noch kein Bauplan. Zuerst kommt der MVP (`../plans/2026-12-22-mvp-hauptplan.md`).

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
- Zuschlag auf die Fahrzeit für Staus: 0, 10, 20 oder 30 %, ab Werk 10 %. Die angezeigte Fahrzeit enthält ihn. [Vorschlag]
- Im einzelnen Termin lässt sich die Losfahr-Erinnerung ausschalten. Bei einer Serie fragt clearcal wie in 1.0: nur dieser, dieser und alle folgenden, alle. [Vorschlag]
- Je Kalender ein- und ausschaltbar. Vorausgewählt sind sichtbare Kalender, in die man schreiben darf; Feiertage und Geburtstage zählen nie. So lässt sich ein geteilter Familienkalender ausnehmen, damit nicht der Zahnarzttermin eines anderen „Jetzt losfahren“ auslöst. [Vorschlag]

## Beim Anlegen eines Termins

Sobald ein Ort eingetragen ist, rechnet clearcal die Fahrzeit von zu Hause und daraus die Abfahrt, damit man zum Terminbeginn da ist. [Timo: gleich beim Anlegen, von zu Hause]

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
- Von zu Hause wird sonst nicht nachgerechnet: Der Routendienst kennt keinen aktuellen Verkehr, es käme dasselbe heraus.
- **Mit Standort** rechnet clearcal zusätzlich 2 Stunden und noch einmal 30 Minuten vor der geplanten Mitteilung. Jede der beiden Prüfungen läuft höchstens einmal je Termin. Verschiebt die erste die Mitteilung, richtet sich die zweite nach der neuen Zeit. [Vorschlag]
- Bei diesen beiden Prüfungen gilt der aktuelle, ungefähre Standort als Start. Liegt er nah an der Heimatadresse oder ist er nicht verfügbar, gilt zu Hause. [Timo: Standort als Angebot; Einzelheiten: Vorschlag] Zu keiner anderen Zeit fragt clearcal den Standort im Hintergrund ab.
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

**Geoapify**, kostenloser Tarif. [Timo, 22.12.2026] Es findet Adressen und Orte mit Namen, ist in veröffentlichten Apps kostenlos, und Ergebnisse dürfen gespeichert werden. Live-Verkehr kennt es nicht; das ist bewusst in Kauf genommen.

- Der Dienst steckt hinter einer eigenen Schnittstelle, damit er sich austauschen lässt, zum Beispiel gegen HERE mit Live-Verkehr.
- Der Schlüssel liegt in der App und lässt sich auslesen. Er kommt nicht ins öffentliche Repo und wird beim Anbieter so weit wie möglich auf clearcal beschränkt.
- clearcal gibt von sich aus kein Geld aus: Es bleibt beim kostenlosen Kontingent, mit einer Obergrenze je Gerät und Tag. Wird es knapp, entscheidet Timo über einen bezahlten Tarif oder einen anderen Dienst. [Vorschlag]
- **Notlösung:** Ist der Ort schon gefunden, aber das Kontingent leer oder der Dienst nicht erreichbar, gilt die letzte bekannte Fahrzeit. Gibt es keine, schätzt clearcal auf dem Handy aus der Luftlinie und zeigt „geschätzt ca. 40 Min.“. Sobald der Dienst antwortet, ersetzt die berechnete Zeit die Schätzung. [Vorschlag] Umwegfaktor und Tempo wählt der Bauplan, im Zweifel lieber zu früh erinnern.
- Ist auch der Ort nicht gefunden, kommt der Hinweis ohne Fahrzeit.

### Prüfung der Bedingungen (22.12.2026)

Ergebnis: Geoapify gewählt. TomTom und Mapbox passen nach ihren Bedingungen nicht, HERE nur mit schriftlicher Zusage. Schon vorher ausgeschieden: OSRM und [Nominatim](https://operations.osmfoundation.org/policies/nominatim/), weil ihre öffentlichen Server nicht für verbreitete Apps gedacht sind, und Google, weil es fürs Auto keine Ankunftszeit annimmt und das Speichern der Fahrzeit offenbar nicht erlaubt. Einen eigenen Server beschreibt der nächste Abschnitt.

| Dienst | Passt? | Grund |
| --- | --- | --- |
| [TomTom](https://docs.tomtom.com/legal/terms-and-conditions) (Stand 1.12.2026) | nein | 11.4: Ergebnisse speichern verboten, außer so lange, wie die Antwort es erlaubt. Die erlaubte App ist als eine mit „Asset Management“ (Verfolgen und Planen von Fahrzeugen, Personen und Gütern) beschrieben, ein Kalender ist nicht klar gedeckt. Nutzer müssten eigene Endnutzer-Bedingungen annehmen (12). |
| [Mapbox](https://www.mapbox.com/legal/product-terms) (Product Terms Oktober 2026) | nein | 2.10.1: Fahrzeiten dürfen nicht gespeichert werden. 2.7.5: Restaurants und andere Orte nur zusammen mit einer Mapbox-Karte. |
| [openrouteservice](https://account.heigit.org/info/tos) | nein | Keine persönlichen Daten erlaubt, eine Heimatadresse ist eine. Nur 2.000 Routen am Tag, Ergebnisse unter CC-BY-SA. |
| [HERE](https://www.here.com/en-gb/terms/here-platform-terms) | nur mit schriftlicher Zusage | Technisch am besten, aber wenig kostenlos und ein Kostenrisiko, siehe unten. |
| **[Geoapify](https://www.geoapify.com/pricing/)** | **gewählt** [Timo] | Kostenlos auch in veröffentlichten Apps, ohne Kreditkarte. [Speichern ist erlaubt](https://www.geoapify.com/geocoding-api/), wenn die Quelle genannt wird. Sucht Adressen und Orte. |

HERE im Einzelnen, auf Timos Wunsch genauer geprüft:

- **Dafür:** Ankunftszeit fürs Auto mit [Live-Verkehr und Erfahrungswerten](https://docs.here.com/routing/docs/routing-v8-time-dependent-routing), Suche nach Ortsnamen, Speichern bis 30 Tage, wenn die Antwort nichts anderes sagt.
- **Kontingent:** Laut [Preisseite](https://www.here.com/get-started/pricing) sind im Monat 5.000 Routen mit Verkehr und 5.000 Ortssuchen kostenlos, danach je 2,33 € für 1.000. Bei 3 Routen je Termin und 20 Terminen je Nutzer reicht das für etwa 80 Nutzer; danach kostet ein Nutzer grob 15 bis 20 Cent im Monat. Ohne Verkehr wären es 30.000 Routen, dann fehlt aber der Vorteil gegenüber Geoapify.
- **Kostenrisiko:** HERE verlangt laut [eigenem Blog](https://www.here.com/learn/blog/how-to-get-started-with-here-platform) eine Kreditkarte. Eine feste Kostengrenze war nicht zu finden, nur Warnungen. Der Schlüssel liegt in der App, und für Missbrauch zahlt der Inhaber.
- **Erlaubnis unklar:** Der Base Plan [schließt „Asset Management“ aus](https://www.here.com/get-started/pricing/base-plan-restrictions). Dazu zählt schon das Berechnen von Routen für eine Person, ausdrücklich auch den Nutzer der App, wenn sie mit dem Dienst „actively managed“ wird. Ob ein Kalender darunter fällt, kann nur HERE sagen.
- Nutzern müssen HEREs Endnutzer-Bedingungen verbindlich gezeigt werden.

Was Geoapify für den Entwurf bedeutet:

- **Kein Live-Verkehr und keine Ankunftszeit.** `traffic=approximated` rechnet nur auf Straßen langsamer, die oft voll sind ([Doku](https://apidocs.geoapify.com/docs/routing/)). Staus und Uhrzeit spielen keine Rolle. Ausgleich: der einstellbare Zuschlag.
- **Von zu Hause wird nicht mehr regelmäßig nachgerechnet,** weil immer dasselbe herauskäme. Nur mit Standort bleiben die beiden Prüfungen.
- **Kontingent:** 3.000 Punkte am Tag, 1 je Ortssuche und 1 je Route. Von zu Hause sind das etwa 1.500 neue Termine am Tag, bei 20 Terminen je Nutzer und Monat grob 2.200 Nutzer. Danach ab 49 € im Monat.
- **Pflichtangaben:** „Powered by Geoapify“ mit Link und „© OpenStreetMap“ nahe bei der Fahrzeit.
- Die Bedingungen selbst sprechen beim kostenlosen Tarif von „einigen Einschränkungen“ und bitten um Kontakt, die Preisseite nennt nur Kontingent und Pflichtangaben. Vor dem Bauen einmal schriftlich nachfragen, auch nach dem Serverstandort.

### Warum nicht selbst bauen? [Timo hat gefragt, 22.12.2026]

Die Daten von OpenStreetMap darf jeder benutzen, aber es sind nur Daten. Aus ihnen eine Adresse zu finden und eine Fahrzeit zu rechnen, braucht zwei eigene Programme auf einem dauernd laufenden Server, dazu regelmäßig neue Kartendaten. Das kostet Miete und Pflege, und genauer würde es nicht, weil auch dann die Verkehrsdaten fehlen. Zum Start lohnt es sich nicht. Weil der Dienst hinter einer eigenen Schnittstelle steckt, bleibt ein eigener Server später möglich, etwa wenn das Kontingent nicht mehr reicht.

### Schnittstelle, nachgelesen am 22.12.2026

Aus der Dokumentation für [Ortssuche](https://apidocs.geoapify.com/docs/geocoding/forward-geocoding/) und [Routen](https://apidocs.geoapify.com/docs/routing/), noch nicht mit einem Schlüssel ausprobiert:

- **Ort suchen:** `GET https://api.geoapify.com/v1/geocode/search` mit `text`, `lang`, `limit`, `format=json` und `bias=proximity:lon,lat` für die Nähe zu Hause. Ohne eigene Angabe bevorzugt Geoapify das Land der IP-Adresse; `bias=countrycode:none` schaltet das ab.
- **Antwort je Treffer:** `lat`, `lon`, `formatted`, `name`, `result_type` (zum Beispiel `building`, `amenity`, `street`, `city`), `distance` in Metern zum Bezugspunkt, `rank.confidence` von 0 bis 1 und `rank.match_type`. `result_type`, `distance` und `rank` sind die Grundlage für die Regel „eindeutig“. `match_type` allein reicht nicht: Es sagt nur, ob die Ebene passt, nicht, ob alle Teile der Adresse stimmen.
- **Umkreis von 50 km:** `filter=circle:lon,lat,50000`.
- **Fahrzeit:** `GET https://api.geoapify.com/v1/routing` mit `waypoints=lat,lon|lat,lon`, `mode=drive`, `traffic=approximated`, `format=json`. `time` ist die Fahrzeit in Sekunden. Achtung: Hier steht die Breite zuerst, bei `bias` und `filter` die Länge.
- **Fehler:** 4xx heißt, dass die Anfrage so nicht geht, 5xx ein Problem beim Dienst. Beides führt zur Notlösung oben.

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

- Ob der gewählte Dienst Restaurants mit Namen zuverlässig findet und wie weit seine Fahrzeiten von echten abweichen.
- Netz und Standort sind verfügbar, wenn der Wecker ein schlafendes Gerät weckt.

## Google-Regeln, geprüft am 22.12.2026

- **Standort im Hintergrund: Ablehnung wahrscheinlich.** Google verlangt, dass er für die [Kernfunktion](https://support.google.com/googleplay/android-developer/answer/9799150) nötig ist, und nennt Bequemlichkeit ausdrücklich als geringen Nutzen. Kalender und Fahrzeiten kommen als Beispiel nicht vor. Eine Vorabprüfung ist nicht beschrieben. Ohne Zusage können Updates blockiert werden; deshalb bleibt es bei der eigenen Veröffentlichung und dem Ersatz „Von hier neu rechnen“.
- **Neue Regel ab 27.01.2027:** Der [Standort-Knopf](https://support.google.com/googleplay/android-developer/answer/17033915) gilt für den genauen Standort im Vordergrund. Der ungefähre Standort, den clearcal nutzt, ist nicht betroffen.
- **Genaue Wecker sind erlaubt:** Kalender-Apps mit Terminmeldungen stehen als zulässiger Fall für [`USE_EXACT_ALARM`](https://support.google.com/googleplay/android-developer/answer/16558241) in der Regel.
