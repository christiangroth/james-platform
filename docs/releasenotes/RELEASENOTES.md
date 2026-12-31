# 0.158.0 (2026.12.31)

## New Features
* While a page or a list loads, a thin loading bar runs at the top, also when switching between pages.
* Reports, documentation and release notes show the app icon as loader instead of an empty page; the content then fades in softly.
* With the system setting for reduced motion, all loading animations stay off.



---

# 0.157.0 (2026.12.28)

## New Features
* New app icon "Tagesring" in the browser tab, on the home screen and in the navigation.
* Warm color concept: primary buttons, the "+" button, done marks and highlighted chart bars carry the terracotta-to-amber gradient, the background glows match it.
* Mein Tag shows the progress of the regular captures as a ring.



---

# 0.156.1 (2026.12.28)

## Bugfixes / Chore
* Restliche feste Texte (Kalendermonate in Reports, Import-Intervalle, Größenangaben) kommen jetzt aus den Textbündeln, ungenutzte Texte entfernt.
* Ja/Nein-Auswahlen in Listen zeigen jetzt Ja und Nein statt true und false.
* Der Hintergrundverlauf nutzt jetzt die warmen Farben des neuen Layouts.
* Reports and "Mein Tag" open faster: report results are computed in the background after a restart, after midnight and shortly after new entries.



---

# 0.156.0 (2026.12.28)

## New Features
* Farbe und Icon einer installierten App lassen sich auch über die API lesen, setzen und zurücksetzen.
* Ändert ein Entwickler Name, Farbe oder Icon einer App, sehen alle Nutzer das sofort in der Navigation.



---

# 0.155.0 (2026.12.28)

## New Features
* Die Anmeldeseite nutzt jetzt das neue helle bzw. dunkle Layout.
* Alle Seiten haben wieder einen leichten Hintergrundverlauf.
* Bootstrap und Bootstrap Icons werden nicht mehr ausgeliefert.



---

# 0.154.0 (2026.12.27)

## New Features
* System status, configuration, logs, MongoDB viewer and documentation now use the light design as well.
* Every page below the entry level shows a back link to its parent page instead of breadcrumbs; the error page goes back to "Mein Tag" (admins: "Technik").



---

# 0.153.0 (2026.12.27)

## New Features
* Admins now use the light design too: "Technik" is their start page with user management, system status, configuration, logs and documentation, and "Mehr" is available to them.
* For monitoring users "Technik" is an entry under "Mehr"; user management and release notes show a back link instead of breadcrumbs.



---

# 0.152.0 (2026.12.27)

## New Features
* Developer pages show the context of a page (App, version, entity and nested objects) in a short line above the title; deep object paths are shortened.



---

# 0.151.0 (2026.12.27)

## New Features
* Import steps keep the job as title with the step bar below it; on phones only the current step shows its name.



---

# 0.150.0 (2026.12.27)

## New Features
* Pages of the user area show a back link to their parent page and a short context line instead of breadcrumbs.



---

# 0.149.0 (2026.12.27)

## New Features
* Der Entwicklungsbereich ist im neuen Design: Seitenköpfe mit Zurück-Link, Apps, Versionen und Test-Installationen als Listen, Aktionen im Menü.
* Kürzere Hilfetexte in den Editoren für Entitäten, Eigenschaften, Aggregationen und Reports.



---

# 0.148.1 (2026.12.27)

## Bugfixes / Chore
* Die Import-Übersicht und die Import-Historie laden deutlich schneller.
* Import-Seiten zeigen statt der Pfad-Navigation einen Zurück-Link zu "Import".



---

# 0.148.0 (2026.12.27)

## New Features
* Der Entwicklerbereich (App-Übersicht, Versions-Editor, Entitäten, Eigenschaften, Berichte) nutzt das neue, leichte Layout in Hell und Dunkel.



---

# 0.147.0 (2026.12.27)

## New Features
* Import und Entwicklung sind eigene Menüpunkte (auf dem Handy als Kacheln oben auf „Mehr“).
* Die Import-Seiten nutzen das neue, leichte Layout in Hell und Dunkel.



---

# 0.146.0 (2026.12.27)

## New Features
* Apps haben jetzt ein Icon: Entwickler wählen es neben der Farbe als Standard der App, angezeigt wird es in der Navigation, auf „Mein Tag“, in den Reports und auf den Kacheln.
* Farbe und Icon lassen sich pro installierter App selbst wählen (App-Seite, „Farbe und Icon“) und jederzeit auf den App-Standard zurücksetzen.



---

# 0.145.0 (2026.12.27)

## New Features
* Die Startseite „Mein Tag“ ist dein persönliches Dashboard: regelmäßig zu erfassende Einträge mit Rhythmus (täglich, werktags, wöchentlich oder mehrmals pro Woche) und ihrem Stand, angeheftete Kennzahlen aus Reports und die Hinweise aus den Reports aller Apps.
* Kennzahlen lassen sich auf Report-Seiten mit „In Mein Tag anheften“ übernehmen; „Mein Tag anpassen“ legt fest, was regelmäßig erfasst wird.
* Reports werden nur neu berechnet, wenn sich die Daten der App geändert haben, und laden dadurch schneller.



---

# 0.144.0 (2026.12.27)

## New Features
* Neue Einträge starten mit den Werten des letzten Eintrags („wie zuletzt“); Datum und Uhrzeit bleiben frei, Entwickler können die Vorbelegung pro Feld abschalten.
* Felder können Eingabe-Hinweise bekommen: Schrittweite für Plus/Minus, Schnellwerte zum Antippen und ein hervorgehobenes Feld, das groß oben im Formular steht.
* Report-Seiten im neuen Stil: große Kennzahl, Diagramme in den Farben der Seite (hell und dunkel), Einträge als Liste.
* Tabellenzeilen eines Reports, die einen Eintrag zeigen, öffnen diesen zum Bearbeiten.



---

# 0.143.0 (2026.12.27)

## New Features
* Neues, leichtes Layout für alle Nutzer-Seiten: auf dem Handy eine Tab-Leiste mit „+“, auf dem Tablet eine Leiste am Rand, auf dem Desktop eine Seitenleiste mit den installierten Apps.
* „+“ öffnet die Auswahl, was erfasst werden soll (nach App gruppiert, mit Suche); Erfassen und Bearbeiten laufen in einem Blatt, ohne die Seite zu verlassen.
* Gelöschte Einträge lassen sich für ein paar Sekunden rückgängig machen.
* Neue Seiten „Reports“ (alle Reports nach App) und „Mehr“ (Konto, Werkzeuge, Darstellung); Report-Seiten zeigen die anderen Reports der App als Chips.
* Apps haben eine Farbe, die Entwickler aus einer festen Palette wählen; ohne Auswahl bekommt jede App eine feste Farbe.
* Nutzer-Seiten laden ohne Bootstrap und Icon-Schrift, in hellem und dunklem Design.



---

# 0.142.2 (2026.12.27)

## Bugfixes / Chore
* Die Startseite mit den installierten Apps und der App Store laden deutlich schneller.
* Seiten werden komprimiert übertragen, Skripte, Styles und Bilder werden nach dem ersten Besuch aus dem Zwischenspeicher geladen.



---

# 0.142.1 (2026.12.26)

## Bugfixes / Chore
* Das Technik-Menü enthält keine Grafana-Links mehr.



---

# 0.142.0 (2026.12.22)

## New Features
* Die Benachrichtigungsseite ist in die Tabs Posteingang und Push aufgeteilt.



---

# 0.141.2 (2026.12.21)

## Bugfixes / Chore
* Push-Benachrichtigungen lassen sich auf der Benachrichtigungsseite wieder aktivieren, und der Test-Button funktioniert.



---

# 0.141.1 (2026.12.21)

## Bugfixes / Chore
* Benachrichtigungstexte kommen jetzt aus den Übersetzungen der Oberfläche, Push-Nachrichten in der Sprache des jeweiligen Geräts.



---

# 0.141.0 (2026.12.21)

## New Features
* Neuer Bereich Benachrichtigungen mit Glocke und Zähler für ungelesene Meldungen in der Navigation.
* Push-Benachrichtigungen aufs Handy (Home-Bildschirm-App) und im Browser, je Benachrichtigungstyp ein- und ausschaltbar, inklusive Test-Button.
* Geplante Importe melden Fehler und Datenänderungen jetzt als Benachrichtigung an den Besitzer statt per Slack.
* Benachrichtigung, wenn ein Administrator das eigene Passwort neu setzt.



---

# 0.140.8 (2026.12.20)

## Bugfixes / Chore
* The iOS home screen icon no longer shows black edges.



---

# 0.140.7 (2026.12.19)

## Bugfixes / Chore
* The app now shows its icon when added to the Android home screen.



---

# 0.140.6 (2026.12.14)

## Bugfixes / Chore
* Agent instructions consolidated into AGENTS.md, shared by all coding agents.



---

# 0.140.5 (2026.11.30)

## Bugfixes / Chore
* Automatische Importe laufen weiter, wenn die Quelle neue Felder bekommt; angehalten wird nur noch, wenn ein genutztes Feld fehlt.
* Die Slack-Meldung zu einem angehaltenen Import nennt die fehlenden Felder.



---

# 0.140.4 (2026.11.25)

## Bugfixes / Chore
* Automatische Importe, die wegen einer geänderten Datenstruktur der Quelle angehalten wurden, laufen wieder an, sobald ein manueller Import einmal übernommen wurde.



---

# 0.140.3 (2026.11.13)

## Bugfixes / Chore
* Dashboard: Das geöffnete Hinzufügen-Menü einer App-Kachel wird nicht mehr von den Plus-Buttons der folgenden Kacheln überdeckt.



---

# 0.140.2 (2026.11.12)

## Bugfixes / Chore
* Dashboard: Das Hinzufügen-Menü auf App-Kacheln wird nicht mehr von Report-Links überdeckt, folgt dem hellen/dunklen Design und ist auf kleinen Bildschirmen besser bedienbar.
* Kacheltitel laufen nicht mehr unter den Plus-Button.
* Reports: Der Hinweise-Dialog folgt dem hellen/dunklen Design.



---

# 0.140.1 (2026.11.12)

## Bugfixes / Chore
* Lokale Builds für Entwicklungs-Agenten vereinfacht.



---

# 0.140.0 (2026.11.12)

## New Features
* Neue Objekte lassen sich direkt über ein Plus oben rechts in den Kacheln der Übersicht und der Installationsseite anlegen; nach dem Speichern geht es dorthin zurück.
﻿* Release Notes einer veröffentlichten App-Version lassen sich nachträglich korrigieren, in der Entwickler-Ansicht der Version und über die API.
* Anzeigetexte von Objekten können jetzt Ausdrücke enthalten (etwa `${kommentar} ${format(start, "dd.MM")}`), auch mit optionalen und berechneten Eigenschaften; leere Werte lassen kein überflüssiges Leerzeichen zurück.
* Neue Funktion `format(datum, "dd.MM")` für Datums- und Zeitangaben in Ausdrücken.
* Jeder Report zeigt oben rechts einen Hinweise-Indikator mit Anzahl, eingefärbt nach dem schwersten Level; ein Klick öffnet alle Hinweise, Warnungen und Fehler des Reports.
* Prüfungen eines Reports haben optional ein Level (Hinweis, Warnung, Fehler).
* Auswahl-Variablen können mit `default: current` den aktuellen Zeitraum (z. B. das laufende Jahr) vorauswählen.
* Die Report-Ausführung der API liefert die Hinweise samt Level mit.

## Bugfixes / Chore
* Seiten der App-Oberfläche laden deutlich schneller, vor allem Bearbeiten-Formulare, Entitäts-Seiten und Berichte großer Installationen.



---

# 0.139.3 (2026.11.11)

## Bugfixes / Chore
* quarkus-outbox auf 0.10.2 aktualisiert: geplante Importe laufen nach einem Neustart wieder alle zuverlässig.



---

# 0.139.2 (2026.11.10)

## Bugfixes / Chore
* Auf der Seite einer installierten App stehen die Reports jetzt über den Entitäten, ohne eigene Überschrift.
* Neue Funktion `valid_at` in der Ausdruckssprache: liefert aus einer Liste (auch aus den Einstellungen) den Wert, der zu einem Datum gilt, z. B. die Sollzeit pro Tag ab einer Vertragsänderung.
* Listen mit Datums-, Zeit- und Zahlenwerten (z. B. Feiertage in den Einstellungen) werden aufsteigend sortiert gespeichert und angezeigt.
* Einheiten können eine größte Anzeige-Einheit bekommen, z. B. Stunden: Dauern erscheinen dann als „55h 15min“ statt „2d 7h 15min“, auch in Reports.
* Die App-Kacheln im Dashboard verlinken direkt die Reports der App und zeigen keine Entitäten und Objektanzahlen mehr.



---

# 0.139.1 (2026.11.07)

## Bugfixes / Chore
* Geplante Importe laufen wieder regelmäßig: bisher lief jeder Zeitplan nur einmal und danach nicht mehr.



---

# 0.139.0 (2026.11.04)

## New Features
* Aggregationen können auch über berechnete Eigenschaften gebildet werden (z. B. Strecke pro Monat aus der berechneten Gesamtstrecke).
* Berechnete Eigenschaften und Smart-Standardwerte können über Listen rechnen: sum_of, avg_of, min_of, max_of und count_of (z. B. Gesamtstrecke aus Bahnlänge mal Bahnen aller Sessions).
* Listen von Objekten: Properties können wiederholbare Feldgruppen enthalten (z. B. mehrere Sessions mit Bahnlänge und Bahnen pro Schwimmtag), im Formular per „Hinzufügen“ erfasst.



---

# 0.138.1 (2026.11.03)

## Bugfixes / Chore
* Berechnete Eigenschaften behalten in Reports ihre Einheit (z. B. Pace als Zeit, Beträge in Euro).



---

# 0.138.0 (2026.11.03)

## New Features
* Berechnete Eigenschaften werden jetzt als Ausdruck geschrieben (z. B. `round(gewicht / (groesse / 100) ^ 2, 1)`), mit Ergebnistyp und optionaler Einheit, und funktionieren damit auch im Produktivbetrieb.
* Smart-Standardwerte sind Ausdrücke mit neuen Funktionen für die Erfassung: zuletzt verwendeter Wert `last(feld)`, Tag nach dem letzten Eintrag `next_day(feld)`, `end_of_month`, `add_days`, `now()` und Werktage `workdays(start, ende, config.feiertage)`.
* Smart-Standardwerte gibt es auch für Referenzen, z. B. die zuletzt verwendeten Laufschuhe.
* Smart-Standardwerte, die andere Felder lesen, rechnen im Formular mit, sobald sich diese Felder ändern (z. B. Urlaubsende = Start, Urlaubstage = Werktage).
* Ausdrücke werden beim Speichern geprüft, Fehler erscheinen mit verständlicher Meldung.
* Kotlin-Skripte werden nicht mehr unterstützt: Migrationsskripte und der Report-Schritt `kotlin` entfallen, gespeicherte Skripte werden im Editor als ungültig markiert.
* Der Bereich „Skripting“ im Monitoring entfällt.



---

# 0.137.0 (2026.11.03)

## New Features
* Berechnete Report-Felder kennen jetzt Bedingungen (`if`, `case`), Vergleiche, `and`/`or`/`not`, Texte und Ja/Nein-Werte (als 1/0 nutzbar).
* Berechnete Report-Felder rechnen mit Datum und Uhrzeit: Minuten zwischen Uhrzeiten, Tage zwischen Daten, Wochentag, Jahr, Monat, heute.
* Datumswerte aus der Konfiguration lassen sich in Report-Ausdrücken vergleichen.
* Berechnete Report-Felder können Text, Ja/Nein, Datum oder Zahl mit Einheit liefern (`type`).
* Neuer Report-Schritt `aggregate` gruppiert Zeilen nach Berechnungen erneut, z. B. Arbeitszeit pro Jahr und Art des Tages.
* Typfehler in Ausdrücken werden beim Speichern mit verständlichen Meldungen angezeigt.



---

# 0.136.0 (2026.11.03)

## New Features
* Reports können Kreisdiagramme (auch als Ring) mit den Anteilen pro Kategorie zeigen, z. B. die genutzten Verkehrsmittel.
* Reports können Heatmaps zeigen: als Kalender mit einem Feld pro Tag (z. B. Journal-Bewertungen oder Arbeitsstunden) oder als Matrix (z. B. Monat × Kategorie), mit Schwellwert-Farben wie bei Einzelwerten.
* Für Sonderfälle, die die vorgefertigten Umformungen nicht abdecken (z. B. den Break-even einer PV-Anlage), kann ein Report einen Kotlin-Schritt enthalten; schlägt er fehl oder dauert zu lange, zeigen nur die betroffenen Panels eine Fehlermeldung.



---

# 0.135.0 (2026.11.03)

## New Features
* Reports berechnen Verbräuche aus Zählerständen: Differenz zum vorherigen Stand, pro Tag oder anteilig auf Tage, Wochen, Monate oder Jahre verteilt.
* „Wert gültig am Datum“: Reports können Werte mit „gültig ab“-Datum (z. B. Wochenstunden oder Urlaubsanspruch) an Einträge, Monate oder Jahre anhängen.
* Zwei Abfragen eines Reports lassen sich über einen Schlüssel oder eine Referenz verknüpfen, z. B. Gehaltsabrechnungen mit ihrem Arbeitsvertrag.
* Rekorde und Bestenlisten (z. B. schnellster Lauf pro Strecke oder längste Läufe pro Jahr) und Ziele mit Fortschritt, z. B. ein Jahresziel als Wert mit Fortschrittsbalken oder als anteilige Soll-Linie im Diagramm.



---

# 0.134.0 (2026.11.03)

## New Features
* Reports können Prüfungen definieren: Lückenerkennung (z. B. fehlende monatliche Gehaltsabrechnungen oder Zählerstände, ein Eintrag pro Werktag, Woche oder Monat) mit Ausnahmen aus einem Kalender wie Feiertagen aus der Konfiguration oder Urlauben aus einer Entität.
* Wertregeln melden Werte außerhalb eines erlaubten Bereichs (auch mit Konfigurationswerten als Grenze) und fehlende Pflichtangaben.
* Ein neues Warnungs-Panel listet die gefundenen Hinweise auf, die Anzahl erscheint als Zähler am Tab des Reports.



---

# 0.133.0 (2026.11.03)

## New Features
* Reports können Variablen definieren, die oben im Report als Auswahlfelder erscheinen: ein Zeitraum oder eine Auswahl aus einer Abfrage (z. B. Jahr oder Arbeitgeber), die Abfragen und Filter steuert.
* Abfrageergebnisse lassen sich umformen: berechnete Felder über eine kleine, sichere Formelsprache (auch mit Konfigurationswerten, z. B. BMI), kumulierte Summen, gleitende Durchschnitte, Vorjahresvergleich, Prognose bis zum Periodenende und Resampling mit Fortschreibung.
* Die Report-Vorschau im Versionseditor und die Token-API (`var.<name>`) unterstützen die Variablenauswahl.



---

# 0.132.0 (2026.11.03)

## New Features
* Apps können eine Konfiguration definieren: eine Einzel-Entität mit genau einem Datensatz pro Installation, der beim Installieren aus den Defaults angelegt wird.
* Nutzer pflegen die Konfiguration einer App über den neuen Button „Einstellungen“; sie erscheint nicht mehr als normale Datenliste und kann nicht gelöscht werden.
* Reports lesen Konfigurationswerte als `config.<Feld>`: in Filterwerten, als Schwellwerte und als konstanter Einzelwert (z. B. Jahresziel).
* Berechnete Properties können über `config` auf die Konfigurationswerte zugreifen.
* Die Entwickler-API kann eine Entität per `PUT …/entities/{entityId}/configuration` als Konfiguration markieren.



---

# 0.131.1 (2026.11.02)

## Bugfixes / Chore
* Diagramme und Vorperioden-Vergleich in Reports werden in der Produktionsumgebung wieder angezeigt (vorher leer).
* Die Verweis-Suche einer Property wird über die API wieder vollständig ausgeliefert.



---

# 0.131.0 (2026.11.02)

## New Features
* Report-Abfragen können aggregieren: Summe, Durchschnitt, Anzahl, Minimum, Maximum und letzter Wert, gruppiert nach Tag, Woche, Monat, Quartal oder Jahr (mit Periodenbeginn) und/oder nach einer Referenz oder Property – auch über Felder in Objekt-Properties.
* Neue Report-Panels: Zeitreihen (Linie, Säule, Fläche, mehrere Serien, zweite Achse, Zoom), Balkendiagramme (z. B. pro Künstler oder Ort) und Einzelwerte mit Vergleich zur Vorperiode und Schwellwert-Farben.
* Diagramme und Einzelwerte zeigen Einheiten (z. B. km, €) an Achsen und Tooltips.
* Ja/Nein-Werte werden in Reports als „ja“/„nein“ angezeigt.
* Die API nennt beim Anlegen eines Reports dessen ID im Header `X-Report-Id`.



---

# 0.130.0 (2026.11.02)

## New Features
* Reports werden jetzt deklarativ als YAML pro App-Version definiert: Abfragen mit Filtern, Zeitraum, Feldern (auch über Referenzen), Sortierung und Limit.
* Report-Panels: Tabellen (Werte formatiert wie Anzeigetexte, inkl. Einheiten) und Markdown-Text, angeordnet in Tabs und Zeilen.
* Der Versionseditor prüft Report-Definitionen mit Zeilenangabe und zeigt eine Vorschau gegen eine Test-Installation.
* Installierte Apps zeigen ihre Reports; per API lassen sich Reports anlegen, bearbeiten und abrufen.
* Neue Abhängigkeit: Apache ECharts (Diagramm-Bibliothek, vorerst nur eingebunden).



---

# 0.129.1 (2026.11.02)

## Bugfixes / Chore
* Konzept für deklarative Low-Code-Reports dokumentiert.



---

# 0.129.0 (2026.11.02)

## New Features
* Dashboard, App-Seite und App-Store zeigen an, wenn ein App-Update im Hintergrund läuft; der Update-Button erscheint nur noch für Updates mit Breaking Changes.
* App-Updates sind schneller: Migrationsschritte einer Version werden nicht mehr bei jedem späteren Update erneut ausgeführt.
* Installationen, die mehrere Versionen zurückliegen, werden beim nächsten Release automatisch mit aktualisiert.

## Bugfixes / Chore
* Anzeigetexte zeigen bei Verweisen den Namen des verwiesenen Eintrags statt seiner ID.
* Anzeigetexte formatieren Datumswerte (TT.MM.JJJJ), Zahlen und Einheiten (z. B. 10km 234m).



---

# 0.128.1 (2026.11.02)

## Bugfixes / Chore
* Listen zeigen jetzt 25 statt 50 Einträge pro Seite (App-Daten und MongoDB-Viewer).
* Sortierung nach Verweisen erfolgt jetzt alphabetisch nach dem angezeigten Text; bei Gleichstand bleibt die Reihenfolge stabil.



---

# 0.128.0 (2026.11.02)

## New Features
* Auswertungen (Summe, Anzahl, Durchschnitt, Minimum, Maximum) funktionieren jetzt auch über Felder in Objekten, z. B. „bewertung > zufriedenheit“.



---

# 0.127.0 (2026.11.02)

## New Features
* Neue Einheiten für Zahlenfelder: Gewicht (mg, g, kg), Energie (kJ, kcal, Wh, kWh) und Volumen (ml, l, m³).



---

# 0.126.0 (2026.11.02)

## New Features
* Imports lassen sich umbenennen (Oberfläche und API); der Name wird auf der Import-Übersicht angezeigt und in den Slack-Meldungen verwendet.



---

# 0.125.1 (2026.11.02)

## Bugfixes / Chore
* Import: Die Prüfung der Feldzuordnung blockiert nicht mehr, wenn ein Wertebereich nur wegen eines als leer übernommenen Quellwerts 0 verletzt scheint.



---

# 0.125.0 (2026.11.02)

## New Features
* Neue Import-Umwandlung „Datum/Uhrzeit → Uhrzeit“ übernimmt die Uhrzeit eines Zeitpunkts in Berliner Zeit.
* Beim Import können auch Felder in Unterobjekten (Objekt-Feldern) zugeordnet werden.



---

# 0.124.0 (2026.11.02)

## New Features
* Import-Verbindungen können eine optionale Test-URL erhalten, die der Verbindungstest statt der Basis-URL abruft.
* Beim Import kann pro Zahlenfeld eingestellt werden, dass ein Quellwert 0 als leer übernommen wird.



---

# 0.123.0 (2026.11.02)

## New Features
* Referenzfelder können per Text erfasst werden: Statt einer Auswahlliste gibt es ein Textfeld mit Vorschlägen aus der Ziel-Entität, häufig genutzte Werte zuerst.
* Optional werden unbekannte Werte beim Speichern automatisch als neuer Eintrag angelegt; weitere Felder des neuen Eintrags werden direkt im Formular abgefragt.
* Entwickler konfigurieren das am Referenzfeld unter „Erfassung per Text“ (auch über die API).

## Bugfixes / Chore
* Pflichtfelder werden jetzt auch auf dem Server geprüft: Datensätze ohne Wert in einem Pflichtfeld werden beim Anlegen und Ändern abgelehnt, auch über die API.



---

# 0.122.1 (2026.11.01)

## Bugfixes / Chore
* Beim Import werden Zeitpunkte mit Zeitzone (z. B. UTC) in die lokale Uhrzeit umgerechnet und korrekt angezeigt.
* Beim Import lassen sich Felder mit gemischten Ganz- und Kommazahlen in Kommazahl-Felder übernehmen.



---

# 0.122.0 (2026.11.01)

## New Features
* Mehrere als eindeutig markierte Felder einer Entität bilden jetzt zusammen einen Schlüssel: eindeutig sein muss die Kombination, z. B. Zeitpunkt und Zähler.



---

# 0.121.3 (2026.11.01)

## Bugfixes / Chore
* Beim Import lassen sich Kommazahlen in einer gröberen Einheit (z. B. 19,7 km) in ganzzahlige Felder mit feinerer Einheit (Meter) übernehmen.
* Die Bereichsprüfung beim Import berücksichtigt die Einheit der Quelldaten.



---

# 0.121.2 (2026.11.01)

## Bugfixes / Chore
* Beim Import landen Datumswerte mit Zeitzone (z. B. Mitternacht deutscher Zeit in UTC) nicht mehr auf dem Vortag.
* Import-Definitionen können bei jedem automatischen Lauf die vorhandenen Daten ersetzen statt sie zu ergänzen.
* Slack-Benachrichtigungen zu automatischen Importen kommen nur noch, wenn sich Daten geändert haben oder der Lauf fehlschlägt.
* Zeitpläne von Import-Definitionen lassen sich über die API setzen.



---

# 0.121.1 (2026.11.01)

## Bugfixes / Chore
* Beim Import blockiert ein ungültiger Datensatz keinen späteren gültigen Datensatz mit demselben eindeutigen Wert mehr.
* Neue Einheit Währung (Euro) für Zahlenfelder, z. B. für Preise.



---

# 0.121.0 (2026.10.31)

## New Features
* Im Profil lassen sich persönliche API-Tokens für Skripte und KI-Agenten anlegen, deaktivieren, wieder aktivieren und löschen.
* Tokens erhalten gezielte Berechtigungen: Benutzer lesen bzw. schreiben, Apps installieren und Importe verwalten (jeweils für alle oder ausgewählte Apps), Entwickler lesen (alle Apps, Versionen und Entwürfe), schreiben (Apps anlegen, Entwürfe anlegen, bearbeiten, löschen) und veröffentlichen.
* Importe lassen sich per API bis zum Probelauf vorbereiten und prüfen; das Übernehmen erfordert zusätzlich die Schreibberechtigung.
* Neue JSON-API unter /api/v1, die ausschließlich mit diesen Tokens nutzbar ist.



---

# 0.120.4 (2026.10.26)

## Bugfixes / Chore
* Redirects behind the reverse proxy keep https instead of falling back to http.



---

# 0.120.3 (2026.10.26)

## Bugfixes / Chore
* Health and metrics endpoints are no longer reachable from the internet.



---

# 0.120.2 (2026.10.15)

## Bugfixes / Chore
* Database health checks and statistics are now included in the database monitoring.
* Updated the outbox and starters libraries.



---

# 0.120.1 (2026.10.15)

## Bugfixes / Chore
* Applications are no longer restarted when the database is briefly unreachable.



---

# 0.120.0 (2026.09.26)

## New Features
* Der Versions-Editor bietet im Migrations-Abschnitt jetzt eine interaktive Vorschau.
* Sie zeigt Vorher-/Nachher-Werte und mögliche Validierungsfehler für ein Testobjekt, ohne dass dafür ein echter Dry-Run oder eine Veröffentlichung nötig ist.
* Mit Vor/Zurück lässt sich durch eine Stichprobe bestehender Objekte blättern.



---

# 0.119.0 (2026.09.26)

## New Features
* Version editor: for a breaking property change without a matching migration step yet, the Migration section now suggests one
  (type conversion, unit conversion, filling empty values, adjusting to constraints, or pairing a removed and a newly added
  property), ready to create with a single click.

## Bugfixes / Chore
* Fixed the breaking-change check assuming every installation is already on the latest published version; installations that
  fell behind auto-upgrade now have their own pending migrations applied first before the check runs.



---

# 0.118.0 (2026.09.26)

## New Features
* Version editor: Migration steps now also cover unit conversion, filling empty values, and adjusting values to
  tightened constraints, in addition to the existing type conversion and value takeover steps.
* Adding a unit, making a property non-nullable, or tightening a constraint no longer forces a mandatory major
  version bump if the existing data can be converted, filled, or adjusted successfully.



---

# 0.117.0 (2026.09.26)

## New Features
* Version editor: Entities can now have "migration steps" that convert a property's type or carry a value over
  to its replacement when an app version is published, without writing a migration script.
* A property type change or a deleted-and-replaced property no longer forces a mandatory major version bump if
  the existing data converts successfully.



---

# 0.116.0 (2026.09.26)

## New Features
* Grouped and time-bucketed Aggregations (e.g. per running shoe, or per month) are now shown as a compact table on the app installation page, in addition to the existing single-value display for ungrouped Aggregations.
* Large Aggregation tables are capped with a "showing X of Y" hint instead of growing unbounded.



---

# 0.115.0 (2026.09.26)

## New Features
* Aggregationen unterstützen jetzt den Zeitraum "Quartal".
* Bei den Zeiträumen "Jahr" und "Quartal" kann ein Periodenbeginn (Tag/Monat) festgelegt werden, z. B. für eine Saison ab dem 10.04. statt dem Kalenderjahr.

## Bugfixes / Chore
* Extracted the value-conversion logic used by the data import mapping into a shared, reusable component. No user-visible change.



---

# 0.114.1 (2026.09.25)

## Bugfixes / Chore
* Aggregationen: „Je referenziertem Objekt“ und „Gruppieren nach“ können nicht mehr gleichzeitig gewählt werden – bisher wurde „Gruppieren nach“ in diesem Fall stillschweigend ignoriert.



---

# 0.114.0 (2026.09.25)

## New Features
* Die Eigenschaften-Tabelle im Entitäts-Editor zeigt jetzt die Einheit samt Speicher- und Standardgranularität direkt hinter dem Typ an.
* Die Zielentität von Referenzen steht jetzt direkt hinter dem Typ, Standardwert und Smart-Standardwert teilen sich eine Spalte – die Tabelle ist dadurch kompakter.
* Breaking Changes eines Entwurfs werden jetzt direkt an den betroffenen Entitäten und Eigenschaften markiert statt nur pauschal oben auf der Seite.
* Seit der letzten veröffentlichten Version entfernte Entitäten und Eigenschaften werden im Entwurf weiterhin ausgegraut mit Hinweis „Entfernt“ angezeigt.



---

# 0.113.0 (2026.09.25)

## New Features
* Aggregations can now be added, edited and removed per entity in the version editor, with immediate validation feedback.
* Test installations of a draft recompute their aggregation values when an aggregation is changed.



---

# 0.112.0 (2026.09.25)

## New Features
* The import history now shows how many data objects each run added, replaced and discarded.
* Import schedules are now chosen from simple options (no schedule, daily at a fixed time, or a fixed interval) instead of typing a cron expression, and the import overview describes them in plain words.
* Schedule times and all displayed timestamps now use one shared time zone (Europe/Berlin by default), so "daily at 06:30" runs at 06:30 local time; existing schedules are now interpreted in this zone instead of UTC.
* Fixed unreadable text in dark mode in the data path overview and the mapping preview.
* Renamed the "Quelldaten anzeigen" button to "Quelldaten Schema".
* The version diff now also shows changes to an entity's display text, sort order, aggregations and migration script.

## Bugfixes / Chore
* Aggregations are now recomputed after generating test data and after manually upgrading an installed app.
* Aggregation values of an installation are removed when the installation, its app or its user is deleted.



---

# 0.111.1 (2026.09.22)

## Bugfixes / Chore
* Fixed the mapping-step live preview ("Vorschau ansehen") showing a network error even though the request succeeded, caused by a missing native-image reflection registration.



---

# 0.111.0 (2026.09.22)

## New Features
* Unrelated user deletions, app uninstalls/deletions, App-Version auto-upgrades and import accepts now run concurrently in the background instead of queueing behind each other; operations on the same entity still run in order.
* Scheduled imports now start right at their configured time instead of on the next poll cycle (previously up to 15 minutes late).

## Bugfixes / Chore
* Reordered the per-import action buttons (Run, Start job, Schedule, History) and put the schedule and last-run info on separate lines.



---

# 0.110.3 (2026.09.22)

## Bugfixes / Chore
* Fixed the import schedule dialog not showing the currently configured cron schedule or Slack notification setting when reopened for editing.



---

# 0.110.2 (2026.09.22)

## Bugfixes / Chore
* Import UI: starting a new job for an already fully configured definition ("Job starten") now correctly lands on the Dry-Run step ready to accept, instead of failing with a "Status READY" error when starting the import.



---

# 0.110.1 (2026.09.22)

## Bugfixes / Chore
* Import job table: removed the unlabeled "Aktionen" column header, matched the delete button's look to the definition delete button, made whole job rows clickable into the job wizard, and made the "Job starten" action more discoverable when a definition has no active job.



---

# 0.110.0 (2026.09.22)

## New Features
* The Import overview now shows each import definition with a dedicated table for its running jobs, instead of cramming them into a single shared table row.
* An import definition can now be reused to start a fresh import even if it was never fully configured (e.g. its last job was deleted mid-setup), via a new "Job starten" action.

## Bugfixes / Chore
* Updated the release-notes Gradle plugin to fix a bug where the release notes file could be deleted and generation could fail on Windows.
* Updated quarkus-outbox dependency to 0.8.5.
* Fixed the CI/CD pipeline so deployments to production run again after the recent native-build speedup change (GitHub Actions was skipping the deploy step entirely). No user-visible change.
* Removed a leftover redundant native build check that could intermittently fail the pipeline for unrelated reasons. No user-visible change.
* Sped up the CI/CD pipeline by removing a redundant native-image build step and avoiding unnecessary container overhead during native builds. No user-visible change.



---

# 0.109.0 (2026.09.21)

## New Features
* The "Import Jobs" and "Import Definitions" pages have been merged into a single Import overview, grouping each import's jobs under its source definition.
* Finished one-time imports no longer clutter the overview; each import definition now has a "Historie" button showing its past runs.
* A scheduled import definition now shows its next scheduled run time directly in the overview.



---

# 0.108.8 (2026.09.21)

## Bugfixes / Chore
* Internal refactor: Qute page/template rendering in the web UI now uses type-safe `@CheckedTemplate` bindings, so template-expression typos are caught at build time instead of at runtime. No user-facing behavior change.



---

# 0.108.7 (2026.09.13)

## Bugfixes / Chore
* Switched the deployed application image to Quarkus native mode, cutting memory usage significantly with no change in behavior. Hardened the CI pipeline with a dedicated native build/test job so native-only issues are caught before release, not after.



---

# 0.108.1 (2026.08.26)

## Bugfixes / Chore
* Fixed a Grafana dashboard ID clashing with another app's dashboard, and consolidated Grafana Cloud secrets into fewer, more clearly named values.
* Grafana dashboard links in the technical menu now adapt to the configured Grafana Cloud stack automatically.



---

# 0.108.0 (2026.08.23)

## New Features
* New "Import-Definitionen" overview lists every configured import, showing its source, target App/Entity, schedule and last/next run.
* Imports can now be re-run on demand ("Jetzt ausführen") without repeating the setup wizard.
* A schedule can be set, changed or paused directly from the overview, together with Slack notifications for automated runs.
* Import definitions that are no longer needed can be deleted from the overview.
* The import filter and mapping steps now mention that their settings are saved for later reuse.

## Bugfixes / Chore
* Fixed muted/secondary text (e.g. the connection URL postfix shown under imports) being nearly unreadable in dark mode.



---

# 0.107.0 (2026.08.23)

## New Features
* The "New Import" dialog now shows the selected connection's base URL, marks disabled apps in the app dropdown, and offers a button to test the resulting URL before creating the import.
* The "Import starten" button in that dialog was renamed to "Anlegen".
* The imports table's "Connection" column was renamed to "Quelle" and now also shows the URL postfix, not just the connection name.



---

# 0.106.0 (2026.08.20)

## New Features
* Scheduled data imports can now be configured to send a Slack notification after every automated run, summarizing how many objects were saved and discarded.
* If an automated run is aborted because the source data no longer matches the previously imported structure, the Slack notification explicitly calls out that the import's filter/mapping needs manual review.



---

# 0.105.0 (2026.08.20)

## New Features
* Data imports can now be scheduled to run automatically on a recurring cron schedule, reusing the previously configured connection, filter and mapping without any manual steps.
* A scheduled import run is automatically skipped (instead of importing possibly wrong data) if the source data's structure has changed since the last run.
* Import schedules can be set at most every 15 minutes.



---

# 0.104.1 (2026.08.20)

## Bugfixes / Chore
* Internal restructuring of the data import feature to prepare reusable import configurations for a later release; no visible change.



---

# 0.104.0 (2026.08.20)

## New Features
* The metadata panel of imported data entries now shows which import connection and source URL the data came from.

## Bugfixes / Chore
* Refreshed the README feature list to reflect the actual feature set of the app.
* Updated the architecture documentation with the Aggregations, App Version Migrations and Developer Test Data features, and fixed outdated cross-references.
* Removed outdated standalone design docs whose content is now covered elsewhere, and cleaned up their remaining cross-references.
* Accepting an import now fails with a clear error if the underlying import connection was deleted in the meantime, instead of importing the data without any origin information.



---

# 0.103.0 (2026.08.20)

## New Features
* Aggregationswerte (Kennzahlen) werden nun auf der Entitäts-Detailseite installierter Apps angezeigt.
* Bei einer ausstehenden Aktualisierung einer Kennzahl erscheint ein dezenter Hinweis, bis die Anzeige beim nächsten Laden der Seite wieder aktuell ist.



---

# 0.102.3 (2026.08.19)

## Bugfixes / Chore
* Aggregation time-bucketing (SUM per day/week/month/year) can now be based on a chosen date or date-time property of the entity instead of always using the creation timestamp.



---

# 0.102.1 (2026.08.19)

## Bugfixes / Chore
* Fixed the fallback for an Entity's Display Text: when no Display Text template is configured, the app data list and detail views now show the entity name, id and unique property values instead of the literal placeholder text "Display Text".



---

# 0.102.0 (2026.08.19)

## New Features
* Test installations on the Developer app overview now link directly to their data, using the same create/edit screens Users see.
* A "Test Installation" badge marks that data screen so it's clear it's test data, not a real User's data.



---

# 0.101.0 (2026.08.19)

## New Features
* Generating a large batch of test data for an Entity now runs in the background instead of blocking the request.
* The entity editor shows a "generating..." status while a large test data run is in progress, and refreshes automatically once it finishes.
* Small, bounded test data runs still complete immediately as before.



---

# 0.100.0 (2026.08.19)

## New Features
* Developers can now generate valid test data for an Entity directly from the entity editor, into one of their test installations.
* Generated test data respects every constraint configured on the Entity's Properties, including references to other Entities.
* An optional seed makes a generated test data set reproducible.



---

# 0.99.0 (2026.08.19)

## New Features
* Developers can now create test installations for any version of their own Apps (including drafts, before publishing), without needing a real User account.
* Test installations are excluded from installation counts and listings shown to real Users.



---

# 0.98.8 (2026.08.19)

## Bugfixes / Chore
* Publishing a non-breaking App Version now auto-upgrades installations in the background instead of migrating all of them inline as part of the publish request, so publishing no longer risks timing out for Apps with many installations.



---

# 0.98.7 (2026.08.19)

## Bugfixes / Chore
* Deleting a user now also removes that user's installed apps and their data, which was previously left behind.
* Deleting a user now runs in the background instead of blocking the request, so users with a lot of installed app data no longer risk timing out.
* The user management page shows a "wird gelöscht" notice while a user deletion is still being processed in the background.



---

# 0.98.4 (2026.08.18)

## Bugfixes / Chore
* Deleting an app now removes its versions in the background instead of blocking the request, so apps with many versions no longer risk timing out.
* The app overview page shows a "wird im Hintergrund gelöscht" notice while a deletion is still being processed in the background.



---

# 0.98.3 (2026.08.18)

## Bugfixes / Chore
* Uninstalling an app now deletes its data in the background instead of blocking the request, so large apps no longer risk timing out.
* The app detail page shows a "wird deinstalliert" notice while an uninstall is still being processed in the background.



---

# 0.98.2 (2026.08.18)

## Bugfixes / Chore
* Accepting an import's dry run now runs in the background instead of blocking the request, so large imports no longer risk timing out.
* The import list shows a "wird übernommen" status while an accepted import is still being processed.



---

# 0.98.1 (2026.08.18)

## Bugfixes / Chore
* Reintroduced a narrowly-scoped persistent outbox as internal infrastructure for upcoming long-running operations (data import, uninstall, deletion, migration); nothing user-facing changes yet.



---

# 0.98.0 (2026.08.17)

## New Features
* Publishing a Version with an otherwise-breaking change no longer forces a Major version bump if the Developer also supplies a migration script that successfully transforms all existing data — the change can now be published as a Feature or Bugfix instead.
* If the migration doesn't bring all existing data into a valid state, publishing still requires a Major bump, exactly as before.



---

# 0.97.0 (2026.08.17)

## New Features
* Developers can now attach a Kotlin migration script to an Entity within a Version, transforming existing data entries when a User upgrades past that Version.
* Migrations run automatically on upgrade and re-validate the transformed data against the current schema; if a migration fails, only that installation's upgrade is aborted and it stays on its previous Version.



---

# 0.96.2 (2026.08.17)

## Bugfixes / Chore
* Fixed an error that could prevent existing imports with a duration field mapping from loading.



---

# 0.96.0 (2026.08.17)

## New Features
* Data entries now record the app version they were last saved with, shown in the metadata section below "Zuletzt geändert". Existing entries are automatically migrated to the currently installed app version.



---

# 0.95.0 (2026.08.17)

## New Features
* The old standalone "duration" field type has been replaced by numeric fields with a time unit (e.g. entered as "1d 2h 30m"), consistent with all other units. Existing duration fields and their data are converted automatically.

## Bugfixes / Chore
* Fixed dark mode styling for several tables in the import UIs (schema panel, dry-run details, data path structure, mapping sample/reference lookup) that still showed a white background and black text.



---

# 0.94.1 (2026.08.17)

## Bugfixes / Chore
* Fixed dark mode styling for the "Quelldaten" panel and the dry-run object details in the import UIs.
* Fixed the dry-run page so at least one detail panel always stays open instead of allowing all of them to be collapsed.



---

# 0.94.0 (2026.08.17)

## New Features
* Data import mapping now supports Property Units: for target fields with a configured unit (e.g. distance or time), the granularity the source data is provided in can be selected, converting values automatically to the field's storage granularity.



---

# 0.93.0 (2026.08.16)

## New Features
* Property Units (measurement unit on `Long`/`Double` fields, e.g. distance or time) can now be configured in the property editor, choosing a category, storage granularity, and default granularity.
* Number fields with a configured unit now show a granularity dropdown when entering or editing data, with a text-mode toggle for typing values like "15km 400m" directly.

## Bugfixes / Chore
* Fixed the import mapping screen showing incorrect "missing" / "out of range" warnings for fields that a configured filter already excludes or narrows down.



---

# 0.92.3 (2026.08.16)

## Bugfixes / Chore
* Property Units (measurement unit on `long`/`Double` fields) are now shown in version diffs and correctly flagged as a breaking change when their unit family or storage granularity changes on an existing field. Not yet reachable through any UI or API.



---

# 0.92.2 (2026.08.16)

## Bugfixes / Chore
* Added internal domain model and persistence support for attaching a measurement unit (e.g. time or distance) to numeric properties. Not yet reachable through any UI or API.



---

# 0.92.1 (2026.08.16)

## Bugfixes / Chore
* Improved the Data Import wizard on narrow/mobile screens: the source-vs-result comparisons in the Dry-Run and Mapping preview now switch via tabs instead of stacking one below the other.
* The filter rule table now displays as a list of cards on narrow screens instead of a table that needs horizontal scrolling.



---

# 0.92.0 (2026.08.16)

## New Features
* Added a live before/after preview to the Mapping step of the Data Import wizard: browse a sample source record and see the mapped target object (including validation issues) recalculate immediately as a mapping rule is changed, without saving or leaving the step.



---

# 0.91.0 (2026.08.16)

## New Features
* Added a "Treffer ansehen" preview to the Filter step of the Data Import wizard: browse the actual matching or excluded source records one at a time (Prev/Next) directly below the rule table, without leaving the step.



---

# 0.90.0 (2026.08.16)

## New Features
* Added a "Quelldaten anzeigen" side panel to the Filter and Mapping steps of the Data Import wizard, showing the detected source schema (fields, types, mandatory flags) plus value ranges and string length hints, without leaving the current step.
* The import wizard's step indicator now shows just the icon and step number on narrow screens, keeping it usable on mobile.



---

# 0.89.5 (2026.08.16)

## Bugfixes / Chore
* Fixed the test connection button on the import connections page to use the neutral gray style instead of blue, matching the button color rules for non-concluding actions.
* Fixed poor visibility of the close button on some modal dialogs (deactivate app, delete app, delete app data, delete installed app) on their dark background.
* Import and import connection tables: the delete icon buttons now use the standard button style, matching the rest of the app.
* Fixed the two-button row alignment on the property editor (add mode) and the publish version page, where Cancel and Save/Publish were pushed apart instead of grouped together on the right.



---

# 0.89.4 (2026.08.16)

## Bugfixes / Chore
* No user-facing changes; internal test-suite maintenance only.
* Fixed the delete button on the app overview page showing the wrong (grey) color instead of red.
* Die Lösch-Bestätigung für Import-Aufträge weist nun darauf hin, dass die Aktion nicht rückgängig gemacht werden kann.
* Import connections: clicking a connection's table row now opens the edit dialog directly, instead of a separate edit button.



---

# 0.89.3 (2026.08.16)

## Bugfixes / Chore
* Fixed the dry-run detail panels so clicking the already-open section (e.g. "Fehler") no longer closes it and leaves nothing open; exactly one section always stays open, clicking a different section switches to it.



---

# 0.89.2 (2026.08.16)

## Bugfixes / Chore
* Editing an inactive app's name/description is now blocked as well, on the backend and via a disabled button.
* Shortened the notice explaining why an inactive app's actions are disabled.



---

# 0.89.1 (2026.08.16)

## Bugfixes / Chore
* Inactive apps now show a gray "Inactive" badge on the developer dashboard.
* Developer actions on an inactive app (creating, editing or deleting a draft version, and publishing a release) are now blocked, both as disabled buttons and enforced on the backend.
* The delete-app confirmation now shows the current number of installations up front, instead of only after a failed delete attempt.



---

# 0.89.0 (2026.08.15)

## New Features
* Import filter rules can now optionally include records with a missing/empty source value, so "field is empty or equals X" can be expressed in a single filter rule instead of two separate import jobs.



---

# 0.88.0 (2026.08.15)

## New Features
* Developers can now reactivate a deactivated app from its overview page, so it appears in the store again for new installations.



---

# 0.87.0 (2026.08.15)

## New Features
* Developers can now permanently delete an app from its overview page. This is blocked while active installations of the app still exist.



---

# 0.86.0 (2026.08.15)

## New Features
* Developers can now deactivate an app from its overview page; existing installations keep working unaffected, the developer just gets shown how many active installations exist.
* Users now see a hint when an installed app has been deactivated by its developer, both on the dashboard tile and as a banner on the app's pages, including its import job pages.



---

# 0.85.0 (2026.08.15)

## New Features
* Added `>`, `>=`, `<=`, `<` filter operators for number, date and date/time fields in the import filter step.
* Added `matches pattern` / `does not match pattern` filter operators for text fields.
* Filter operators are now only offered for the field types they make sense for.
* `EQUALS`/`NOT_EQUALS` filters on text fields now offer the values already seen in the data as picks, to avoid typos.



---

# 0.84.1 (2026.08.15)

## Bugfixes / Chore
* Import: the Dry-Run step is now reachable as soon as a mapping is saved, even if it still has open validation issues, so those issues can be debugged against the actual source records instead of being blocked until the mapping is fully valid. Accepting an import still requires a fully valid mapping.



---

# 0.84.0 (2026.08.15)

## New Features
* Import connections now hold a base URL. An import job can either use it unchanged or add a URL postfix to build its final import URL.
* The resolved import URL is shown on the import job's overview page.
* Import: added a new "Filter" wizard step between Quelle and Mapping, letting you define an ordered list of include/exclude rules (e.g. equals, contains, is empty/not empty) against the detected source fields, so only matching records reach mapping and dry-run.



---

# 0.83.0 (2026.08.15)

## New Features
* Import mapping now offers two additional conversions: Datum/Uhrzeit → Datum, and Ganzzahl → Dauer (mit wählbarer Einheit: Sekunden, Minuten, Stunden, Tage).

## Bugfixes / Chore
* New Import Job modal: fields are now ordered Connection, App, Entität, and the App/Entität fields are labeled to match the imports table's column headers.



---

# 0.82.2 (2026.08.15)

## Bugfixes / Chore
* Imports table: the target app and target entity are no longer links, since clicking the row already opens the import.
* Quelle, Mapping and Dry-Run pages now share one constant heading (`Connection: App Entity`) instead of separate titles, and no longer show a separate status badge.
* Dry-run detail sections (valid/invalid/skipped) now share the constant heading "Details" and the currently shown section is subtly highlighted on its count card.
* Dry-run page now always shows a detail section right away: invalid objects if there are any, otherwise the valid objects.
* Dry-run counter panels renamed: Valide → Imports, Invalide → Fehler, Verworfen → Ignoriert.



---

# 0.82.1 (2026.08.15)

## Bugfixes / Chore
* Import dry-run: invalid objects are shown expanded automatically; valid objects are shown as a reviewable table of target values instead of individual accordions.
* Import mapping and dry-run breadcrumbs no longer nest under Quelle, since it is a sibling step, not their parent.
* Import table made more compact: shorter column headers, a new Connection column, and blank headers for the status and actions columns.
* New Connection button is now icon-only.
* Connections table: the test and edit buttons are now blue icon-only buttons, and the URL/Bearer-Token columns and fields were renamed to Base URL/Auth.



---

# 0.82.0 (2026.08.15)

## New Features
* The delete action for an import job is now offered only in the imports table, not on the job's own pages.
* Renamed "Datenpfad" to "Quelle" as the label for the source-selection step.
* The Quelle/Mapping/Dry-Run steps are now shown as a full-width wizard progress bar instead of three separate buttons.
* Clicking the selected data path now expands the detected JSON structure inline instead of opening a modal, and shows the complete structure of the downloaded document, not just the fields of the selected array.
* Breadcrumbs now show an explicit "Quelle" entry, consistent with how the Mapping and Dry-Run steps are already shown.
* The dry-run "Ersetzen" and "Hinzufügen" buttons are now right-aligned and carry an icon in addition to their text.
* The valid/invalid/discarded detail panels on the dry-run page now behave like a real accordion: opening one closes the others.



---

# 0.81.0 (2026.08.15)

## New Features
* The dry-run page now offers two ways to accept an import: "Hinzufügen" adds the imported data to what's already there, and "Ersetzen" first deletes all existing data of the target entity and then imports, so records that only conflicted with data being replaced are no longer discarded.

## Bugfixes / Chore
* Opening an import now always shows the furthest step it has reached (Datenpfad, Mapping or Dry-Run) instead of always landing on the data path step.
* The target entity on the import overview page now links directly to the entity's own page within the app installation.
* The detected data path is now displayed and entered in a leading-slash form (e.g. `/data/items`) instead of the internal dot-notation.
* Clicking the selected data path now shows the automatically detected JSON structure (fields, types, mandatory flag).
* The dry-run page no longer shows the invalid-objects list open by default; the valid/invalid/discarded counts are now clickable to reveal their details, and the accept actions moved above the counts so they are reachable without scrolling past large fan-in reports.



---

# 0.80.0 (2026.08.15)

## New Features
* The "New Import" button now shows only a plus icon instead of text.
* Connections now live logically under Imports: the URL, breadcrumbs and the button to manage them only appear on the Imports page instead of the dashboard.
* The imports table now has an "Aktionen" column with an icon-only delete button, confirmed via a modal.
* Clicking anywhere on an import row now opens it.



---

# 0.79.0 (2026.08.15)

## New Features
* Added a dedicated page per import job, with the job's id in the URL, showing status, target app installation, target entity, dates, and data path selection.
* The import job page visualizes and navigates the Datenpfad / Mapping / Dry-Run steps, replacing the scattered action buttons and buried "back" links from before.
* The imports overview is now a top-level page (next to Connections) listing status, target app installation, target entity, created at and last action across all apps; data path and actions now live only on the import job's own page.
* Breadcrumbs across the imports, import job, mapping and dry-run pages are now consistent with this structure.



---

# 0.78.0 (2026.08.15)

## New Features
* Import dry-run: the target entity's name is now shown in the breadcrumbs, so it stays visible while working through mapping and dry-run.
* Import dry-run: the four counts (total, valid, invalid, discarded) are now shown in one row, in a clearer order, with two per row on small screens.
* Import dry-run: the "Accept" button now sits right below the list of problems, so it can be reached without scrolling past a long fan-in report.
* Import dry-run: records discarded by design (fan-in) are now summarized by field and reason instead of listing every single record, cutting down noise for large imports.



---

# 0.77.0 (2026.08.15)

## New Features
* Import dry-run now distinguishes records that are skipped by design (fan-in mappings: no value, or a value already used by an earlier record for a unique property) from genuinely invalid records.
* The dry-run report shows a separate "Skipped" count and section for these expected fan-in skips, so real validation problems are no longer buried in noise.



---

# 0.76.1 (2026.08.14)

## Bugfixes / Chore
* Removed the mapping name field from the import job mapping form; it was no longer needed.
* Fan-in import mappings (many source records into few target objects identified by a unique field) can now be saved without a static fallback value.
* Source records without a value for such a field, or whose value was already used by an earlier record, are skipped instead of being reported as an error.



---

# 0.76.0 (2026.08.14)

## New Features
* Health page now shows HTTP response times per page/fragment/endpoint over the last 24 hours, with slow responses flagged, mirroring the existing MongoDB query stats.



---

# 0.75.0 (2026.08.14)

## New Features
* Data imports now use reusable connections: save a source's URL and optional Bearer token once under "Connections", then start as many import jobs against it as you like without re-entering credentials.
* Connections can be tested, edited, and deleted independently of any import job, and stay available until you delete them yourself.
* When starting a new import, you now pick the target entity type up front instead of choosing it later during mapping.



---

# 0.74.3 (2026.07.26)

## Bugfixes / Chore
* Fixed the Release Notes page so expanding one minor version group no longer collapses the others; each group now expands and collapses independently.



---

# 0.74.0 (2026.07.25)

## New Features
* Added a dedicated Release Notes page grouping all changes by minor version in a collapsible accordion, instead of one long markdown file.
* The version number shown in the top navbar now links to this new Release Notes page.

## Bugfixes / Chore
* Added Docker `HEALTHCHECK` instructions to the JVM, legacy-jar and native container images so orchestrators can detect and restart unhealthy application instances automatically.
* Fixed the Quarkus Grafana dashboards permanently showing "No Data": the log explorer link now matches the actual log selector, log events per level are now exported correctly, and the broken app version panel was removed.



---

# 0.73.2 (2026.07.25)

## Bugfixes / Chore
* Documented the Data Import (ETL) feature and its security design in the architecture docs.



---

# 0.73.1 (2026.07.25)

## Bugfixes / Chore
* Removed the unused "Find" / "Find or Create" selector from the import mapping screen, since it had no effect on how imports run.
* The import dry-run now also checks directly mapped reference fields (without a lookup) for whether they actually point to an existing record, instead of only checking this for lookup-based reference fields.



---

# 0.73.0 (2026.07.25)

## New Features
* Import mappings can now fill reference fields by looking up a matching instance of the referenced entity (based on one or more source fields), instead of requiring a direct value mapping.
* For mandatory reference fields, a static fallback value can be configured for the case where the lookup finds no match.
* Fallback values are now checked against the target field's constraints already when saving the mapping, not only during the dry-run.



---

# 0.72.1 (2026.07.24)

## Bugfixes / Chore
* Fixed import error messages being hidden behind the still-open "New Import" dialog instead of shown inside it.
* Import errors now include the technical reason (e.g. HTTP status code or connection failure) so users can debug a failing import URL.



---

# 0.72.0 (2026.07.24)

## New Features
* Imports mit vollständigem Mapping (Status "Bereit") können nun per Dry-Run geprüft werden, bevor sie übernommen werden.
* Der Dry-Run-Report zeigt an, wie viele der erzeugten Objekte gültig sind und listet ungültige Objekte im Detail auf, jeweils mit den zugehörigen Quelldaten zum Vergleich.
* Jede gefundene Verletzung zeigt an, ob sie bereits beim Mapping geprüft wurde oder neu im Dry-Run erkannt wurde (insbesondere Format-/Regex-Prüfungen).
* Nach der Übernahme werden alle gültigen Objekte gespeichert, ungültige verworfen und das Import-Dokument samt Rohdaten gelöscht.
* Alternativ kann vor der Übernahme jederzeit zum Mapping zurückgesprungen werden, um es weiter anzupassen.



---

# 0.71.0 (2026.07.24)

## New Features
* Import documents can now be mapped to an app entity: pick a target entity and mapping type (find or find-or-create), then map each source field to a target property.
* Mappings are validated automatically for matching types, mandatory fields, and value/length constraints against the source data's detected schema, with issues shown directly on the mapping page.
* Simple type conversions and static fallback values can be configured to resolve small type mismatches.
* Format/pattern constraints on target fields are flagged as not yet checked here; they are validated later during the dry run.
* Incomplete mappings are saved automatically; the import document becomes "Ready" once its mapping is complete and valid.



---

# 0.70.0 (2026.07.24)

## New Features
* Detected import schemas now also record, per property, the observed minimum/maximum value for numbers and the frequency of occurring lengths for strings, laying the groundwork for validating source data against target constraints.



---

# 0.69.0 (2026.07.24)

## New Features
* Import documents now automatically derive a schema of the identified source objects, listing every property (including nested ones) with its occurring value types and whether it is always present.
* Detected schema types now distinguish whole numbers from decimal numbers, and recognize date and date-time formatted text values instead of treating them as plain strings.



---

# 0.68.0 (2026.07.24)

## New Features
* Import documents now automatically detect the JSON array holding the actual data to import.
* If exactly one matching array is found it is selected automatically; otherwise you can pick from the detected candidates or enter a path manually.
* Import documents that have not been updated for 14 days are now automatically deleted by a daily cleanup job, with its metrics visible on the system health page.



---

# 0.67.0 (2026.07.24)

## New Features
* Added a new `DATA_IMPORT` user role, assignable only by administrators.
* Users with the `DATA_IMPORT` role now see an Import entry point on each installed app, leading to a new (still empty) page for managing import documents.
* Users with the `DATA_IMPORT` role can now trigger an import by entering a URL and a Bearer token on the app's import page.
* The server fetches the URL, requires the response to be a JSON object, and stores it as an import document (status "Downloaded").
* The Bearer token is stored encrypted, never in plain text.
* The import page now shows a table of import documents (created date, last activity date, status, delete button).



---

# 0.66.1 (2026.07.18)

## Bugfixes / Chore
* Fixed the build: the pinned mermaid WebJar version did not exist on Maven Central, breaking every build since the Mermaid diagram rendering was added.
* Fixed a flaky test failure caused by parallel test forks racing to bind application-quarkus's fixed test port; tests now run single-forked.
* Refreshed docs/backport.md with commits merged since it was first written, and verified each historical fix against the template project's current state.
* Reviewed arc42 documentation and ADRs for staleness: filled in placeholder sections with actual current-state content, corrected descriptions of already-implemented features that still read as "planned", and added ADRs for local cookie-based authentication and computed-property script execution.
* Fixed inconsistent page width across the app: the Docs page was capped at 860px while every other page went edge-to-edge full width. All pages now share one responsive container — full width below 992px, two thirds of the viewport (centered) at 992px and above.
* Further arc42 cleanup: removed the private-project Stakeholders section, the redundant Building Block View "Level 2" subsection, the empty Scheduler Jobs subsection, and the Quality Requirements chapter; corrected the deployment secrets description (GitHub Actions secrets, not a `.env` file) and the External Dependencies list (added the release-notes plugin, clarified the outbox pattern was fully removed); documented previously-missing features (Smart Defaults, display text templates, value proposals); added diagrams for Whitebox Overall System, Runtime View, and Deployment View.
* Switched arc42 diagrams from hand-drawn ASCII art to Mermaid, rendered natively by GitHub and now also in-app: added the `mermaid` WebJar and a theme-aware rendering script to the Docs page (ADR 0009).



---

# 0.66.0 (2026.07.04)

## New Features
* Cancel, delete and save buttons on the data entry, property, version and report editing screens are now icon-only instead of showing text labels.
* The App Store install button is now icon-only and sits right-aligned in the app info card instead of its own full-width button.
* The profile page now shows a breadcrumb trail, and its save buttons are icon-only and right-aligned in each section heading.
* The New App, Add Entity and Add Report dialogs now use icon-only Cancel/Save buttons.
* Added breadcrumbs to the Health, Config, Log Viewer, MongoDB Viewer and Docs pages.

## Bugfixes / Chore
* Fixed the breadcrumb separator being invisible in dark mode.



---

# 0.65.3 (2026.07.04)

## Bugfixes / Chore
* The snapshot button on the new-data form is now highlighted the same way as the multi/focus buttons while a snapshot is active.



---

# 0.65.2 (2026.07.04)

## Bugfixes / Chore
* Shortened the constraint hint texts shown under data entry fields and fixed their order so the minimum is always shown before the maximum.
* Removed the constraint info icon next to field labels, since it didn't work on touch devices; all constraint hints (including pattern, step and unique key) are now shown directly under the input instead.



---

# 0.65.1 (2026.07.04)

## Bugfixes / Chore
* Icons throughout the app now render from the official Bootstrap Icons font instead of hand-recreated shapes, so they match the real icon set exactly.



---

# 0.65.0 (2026.07.04)

## New Features
* Added a Fokus mode to the new data form, available once a Snapshot is active, which hides fields carried over from the snapshot so only the remaining fields need to be filled in.
* Refined icons for the Multi and Snapshot header buttons on the new data form.



---

# 0.64.1 (2026.07.04)

## Bugfixes / Chore
* Snapshot mode no longer stores field values that still match their default, so only intentional overrides are carried over to the next entry.
* Updated the header icons for the new-data-form's Multi, Snapshot and Snapshot-delete buttons.



---

# 0.64.0 (2026.07.04)

## New Features
* Added a Snapshot mode to the new data form, available once Multi mode is active. Creating a snapshot captures the current field values so future saves reopen the form pre-filled with them instead of blank defaults; the snapshot can be replaced with the current values at any time or deleted to return to Multi mode.
* The new data form always opens in Standard mode; a Multi or Snapshot mode selection is no longer remembered once you leave or reload the page.
* In Multi/Snapshot mode, each new entry now freshly recomputes smart defaults instead of reusing the ones from the initial page load, unless a field's value was explicitly captured in the snapshot.
* Fields carrying a value from the active snapshot are now visually highlighted in the form.



---

# 0.63.0 (2026.07.04)

## New Features
* Added a "Mehrfacherfassung" (multi create) toggle to the new data form. When active, saving keeps you in the form with a fresh, empty entry instead of returning to the data list.

## Bugfixes / Chore
* Added a concept document for future Developer test data and Report testing support (no behavior change yet).* Added a concept document for App Version Migrations.


---

# 0.62.1 (2026.07.04)

## Bugfixes / Chore
* Fixed the breadcrumbs on the entity data create and edit pages, which were missing the entity name.* Fixed unreadable hint text below data entry input fields in Dark Mode.
* Fixed the info icon next to constrained fields not reacting to clicks - it now shows the hint on click/tap as well as on hover.



---

# 0.62.0 (2026.07.04)

## New Features
* The pseudo language used to spot missing translations is now only available to users with the monitoring permission, and is hidden from everyone else in the language switcher.
* When only one language is available, the language switcher is greyed out and no longer clickable.
* The pseudo language is now shown as "_" instead of "XX" in the language switcher.

## Bugfixes / Chore
* When saving app data fails constraint checks, the error message now lists every failing property (including ones nested inside object properties) together with its exact error, instead of just a generic "one or more values violate constraints" message.
* The required-field asterisk is now shown in red for properties nested inside object properties, matching top-level fields.
* The metadata section of the app data edit page now lists entity, display text, reference text, created and last-modified/version information in a clearer order.
* Technical data types are no longer shown next to input fields when creating or editing app data.
* Fixed an error page shown for installed apps in the App Store when viewing an app's detail page.
* Min/max, length, and size constraints are now shown as a hint under the input field when creating or editing app data.
* Pattern, step, and other advanced constraints are now shown via an info icon next to the field label instead of being hidden.



---

# 0.61.4 (2026.07.04)

## Bugfixes / Chore
* Installed apps can now be deleted from their detail page.
* Entities within an installed app are now opened via dedicated pages and breadcrumbs instead of tabs.
* Opening an installed app now shows its data directly when it has only one entity, or a tile overview when it has several.
* The "add" button for new entries now sits above the table instead of inside it.
* The breadcrumb for creating a new entry now just says "Neu" instead of repeating the entity name.
* The breadcrumb when editing an entry now shows the entry's display text instead of a generic label.
* Saving an edited entry now returns to the entry list instead of staying on the edit page.



---

# 0.61.3 (2026.07.04)

## Bugfixes / Chore
* The admin area breadcrumb home icon now links directly to the admin dashboard, and the separate "Administration" breadcrumb entry was removed so admins can no longer accidentally navigate into the user area.
* Fixed a missing translation for the "Smart Default" badge in the system status scripting table.
* Added missing secret masking for additional TLS keystore and Slack webhook configuration keys.
* Fixed an error in the MongoDB Viewer when the total document count was very large.
* The version diff now shows all property details, including list item type, list item constraints, referenced entity and nested object properties.
* Fixed the version status badge (Draft/Published) not being translated.
* Property data types and constraints shown in the read-only property tables are now translated instead of showing raw internal values.
* Fixed untranslated hover texts on the "set password" and "delete user" action buttons in the admin user management page.
* Fixed several other untranslated breadcrumb and button labels caused by the same underlying template issue.



---

# 0.61.2 (2026.07.03)

## Bugfixes / Chore
* Fixed the browser tab icon not showing up on mobile Safari-based browsers (e.g. Firefox on iOS), which don't support SVG favicons, by adding PNG fallback icons.



---

# 0.61.1 (2026.07.03)

## Bugfixes / Chore
* Reordered the navigation bar: profile, language switch and theme switch are now left-aligned, while app store, tools and logout are right-aligned.
* The page background now stretches over the full page height without repeating, no matter the screen resolution.
* Login page now shows the app name, tagline and feature highlights on small screens too, not just on wider screens.
* Fixed several texts in the nested object property editor (data entry forms) that were shown in English instead of being translated.
* The breadcrumb navigation label is now translated instead of always showing the English word "breadcrumb".
* Admin accounts no longer have access to the App Store, in the navigation or directly via URL.
* Admin now always lands on the Admin Dashboard, and can no longer open the User Dashboard directly; non-admins can no longer open the Admin Dashboard directly.
* Deleting a user now shows a confirmation dialog inside the app instead of a browser popup.
* Health, logs, MongoDB viewer and configuration pages now use their own translation texts, separate from user administration.
* The app name "James Platform" shown in the browser tab title, the login page heading and the navigation logo now comes from the translation files instead of being hardcoded.
* Added a browser tab description and app name to the page metadata.



---

# 0.61.0 (2026.07.02)

## New Features
* Added a language switch to the navbar. German remains the default; the second option is an artificial "Underscore" test locale, generated automatically from the German texts, that replaces every letter and digit with `_` while keeping spaces and punctuation - useful for spotting texts that are not yet translatable.
* The chosen language is remembered in the browser (cookie) so it stays selected across visits.



---

# 0.60.1 (2026.07.02)

## Bugfixes / Chore
* Fixed a few remaining English texts and labels that were not yet translated to German (breadcrumb links, close buttons, version and diff page titles).
* Fixed the admin navigation menu showing inconsistent labels (e.g. "Health" instead of "Systemstatus") depending on which admin page was open.



---

# 0.60.0 (2026.07.02)

## New Features
* Translated the shared layout (navigation, footer), error page, and the admin area (dashboard, user management, health, logs, MongoDB viewer, configuration) into German.



---

# 0.59.0 (2026.07.02)

## New Features
* Translated the app store, app dashboard, app data forms, and profile pages into German.



---

# 0.58.0 (2026.07.02)

## New Features
* Added German as the default language, starting with the login page and the developer app/version/property management screens.



---

# 0.57.0 (2026.07.02)

## New Features
* Added the foundation for translated texts (i18n); the login page is the first page migrated to it.
* The login page (labels, headings, buttons, error messages) is now displayed consistently in German instead of a mix of English and German.



---

# 0.56.0 (2026.07.02)

## New Features
* The subtle gradient background from the login page is now used as the default background on every page.



---

# 0.55.1 (2026.07.01)

## Bugfixes / Chore
* Fixed the app logo/brand mark not rendering in light mode on some browsers.
* Removed the unused Spotify-green color and button style left over from the starting template.



---

# 0.55.0 (2026.07.01)

## New Features
* Added a new app icon/logo, used in the browser tab (favicon), the navbar, and the login page.
* Redesigned the login page with a landing-page-style layout: a short product introduction next to the login form on wider screens, and a subtle background instead of a flat color.



---

# 0.54.0 (2026.07.01)

## New Features
* Added a light theme alongside the existing dark theme.
* Added a theme toggle in the navbar to switch between light and dark mode.
* The app now follows your OS/browser color scheme by default, and remembers a manual choice for future visits.



---

# 0.53.5 (2026.07.01)

## Bugfixes / Chore
* The button for adding a new data entry now uses the primary action color for better visibility.



---

# 0.53.4 (2026.07.01)

## Bugfixes / Chore
* Improved contrast of borders and dividers on dark cards, tables and form controls for better readability.



---

# 0.53.3 (2026.07.01)

## Bugfixes / Chore
* Hid the browser's native number input up/down arrows so they no longer appear next to the custom step +/- buttons.



---

# 0.53.2 (2026.07.01)

## Bugfixes / Chore
* Breadcrumbs now only shorten when there isn't enough space to show every entry on one line, and only as many entries as needed are hidden behind the "…" instead of always collapsing down to home, "…" and the last two entries.



---

# 0.53.1 (2026.07.01)

## Bugfixes / Chore
* Breadcrumb truncation now only kicks in with more items, so wide breadcrumbs stay fully visible on desktop screens more often.
* Moved the Nested Properties section on the property editor page below the constraints and above the action buttons.



---

# 0.53.0 (2026.07.01)

## New Features
* Merged adding/editing a property and defining its nested structure (for Object properties) into a single, unified property editor view.
* The Object property editor now lets you add and edit nested properties directly, including further nesting, without leaving the page.



---

# 0.52.0 (2026.06.29)

## New Features
* The property editor and the version publish dialog are now dedicated pages with breadcrumb navigation, instead of modals.



---

# 0.51.1 (2026.06.28)

## Bugfixes / Chore
* The "add new entry" button on data entry tables now spans the full width of the table.



---

# 0.51.0 (2026.06.28)

## New Features
* Improved contrast of borders and table dividers in the dark theme, making tables and cards easier to read.
* Logout button now shows an icon and hides its text label on small screens to save space.



---

# 0.50.2 (2026.06.28)

## Bugfixes / Chore
* Fixed an issue where browsers could keep serving an outdated, cached version of JavaScript files (e.g. after an update) by appending a cache-busting version parameter to all custom script URLs.
* Nested OBJECT properties in data entry forms are now visually set apart with a bordered card, and the breadcrumb showing the current nesting level is more clearly highlighted.
* Moved the delete button for entities in the app version draft editor into the header row, now shown as an icon-only button.
* Aligned the buttons in the "New App" creation dialog to the right.
* Right-aligned the buttons on the "new data entry" form, with Cancel on the left and Save on the right.
* Replaced the round "add data" button with a standard button styled like the other action buttons.



---

# 0.50.1 (2026.06.28)

## Bugfixes / Chore
* Standardized button order and alignment across all pages and modals: Cancel/Back, then destructive (red), then save/positive (blue) actions.



---

# 0.50.0 (2026.06.28)

## New Features
* Data entry for Object properties now uses the same breadcrumb-based navigation as the developer area: nested structures are entered by drilling into a property, with a breadcrumb trail to navigate back, instead of deeply nested boxes.



---

# 0.49.0 (2026.06.28)

## New Features
* Breadcrumbs now collapse responsively on narrower screens, keeping the home icon and the last two entries visible and replacing hidden entries with "…".



---

# 0.48.0 (2026.06.28)

## New Features
* Object properties can now be edited by descending into them via breadcrumbs instead of a nested popup editor.
* Nested properties support the same constraints, defaults and other settings as top-level properties.
* Editing a nested property level now only shows its properties table; computed properties, sort order and display text are only available on the entity's top level.



---

# 0.47.4 (2026.06.28)

## Bugfixes / Chore
* Moved the "add data" button into the top row of the data table for a more compact display.
* Fixed step buttons on numeric fields so they actually add or subtract the configured step from the current value.
* Step buttons now respect configured minimum/maximum constraints and no longer go below or above them.



---

# 0.47.3 (2026.06.28)

## Bugfixes / Chore
* Fixed step increment/decrement buttons on numeric fields not responding to clicks when creating or editing objects.
* New properties in the developer area no longer default to "Nullable" being checked.
* Fixed the "Define structure" button for Object properties not opening the structure editor.
* Cleaned up the entity data table on the app detail page.
* Removed the table header row.
* Replaced the "add more data" link with a centered gray plus button below the table.



---

# 0.47.2 (2026.06.28)

## Bugfixes / Chore
* Duration property min/max constraints now accept the same textual format as duration values (e.g. `1d 2h 30m 15s` or `02:30:15`) instead of requiring ISO-8601 notation.



---

# 0.47.1 (2026.06.28)

## Bugfixes / Chore
* Fixed increment/decrement step buttons not showing up on numeric fields when editing existing data entries.



---

# 0.47.0 (2026.06.28)

## New Features
* Numeric input fields with a configured Step constraint now show plus/minus buttons and use the native HTML step behavior for entering values.



---

# 0.46.0 (2026.06.28)

## New Features
* Duration property values now show an input hint for the accepted text format (e.g. `1d 2h 30m 15s` or `02:30:15`).
* Duration values entered in app data and property defaults are now validated against this format and rejected if invalid.



---

# 0.45.0 (2026.06.28)

## New Features
* Added min/max constraints for date, time, datetime and duration properties.
* Added a step constraint for integer and decimal properties.
* The "Add Property" and "Edit Property" dialogs are now unified into a single dialog, so constraints, defaults, smart defaults and value proposals can be configured directly when creating a new property.



---

# 0.44.0 (2026.06.27)

## New Features
* Object properties can now define their own nested structure, including nested objects, and are validated recursively when entering or saving data.
* Reference properties nested inside object properties are now supported in data entry forms.



---

# 0.43.1 (2026.06.27)

## Bugfixes / Chore
* Replaced the pencil icon with a key icon on the "Set Password" action in the admin User Management table, to avoid suggesting that the whole user can be edited.



---

# 0.43.0 (2026.06.27)

## New Features
* Admin area now shows breadcrumb navigation for easier orientation.
* Removed the App Store and Profile links from the top menu in the admin area, since they are not relevant for administrators.



---

# 0.42.2 (2026.06.27)

## Bugfixes / Chore
* Fixed list properties losing their configured list item type after being saved and reloaded.



---

# 0.42.1 (2026.06.27)

## Bugfixes / Chore
* Fixed an issue where the list item type could not be properly set when editing a List property.
* The list item type is now required and must be set directly when creating a List property, just like the target entity for Reference properties.



---

# 0.42.0 (2026.06.27)

## New Features
* List properties can now define the type of their contained items (String, Long, Double, Date, Time, Datetime, Duration, Reference, Object) in the Developer area.
* For scalar item types, constraints for the individual list items can be configured alongside the list's own min/max length constraints.
* The configured list item type is now shown directly under the property's type, both in the developer area and in data entry forms.
* Data entry forms now support adding and removing multiple values for a list property, with each value validated against the configured item constraints on save.



---

# 0.41.1 (2026.06.27)

## Bugfixes / Chore
* The target entity for a Reference property is now selected directly when adding or editing the property, right below its type.
* The target entity is now mandatory for Reference properties; saving without one shows a validation error.



---

# 0.41.0 (2026.06.27)

## New Features
* Reference properties can now be configured with a target entity in the Developer area.
* Data entry forms now show a dropdown to select a reference to an existing entity instance, displayed using its configured Display Text or, if none is defined, its generic reference text.



---

# 0.40.0 (2026.06.27)

## New Features
* Added a generic reference text for objects without a display text, composed of entity name, ID, and the values of all unique properties.
* The reference text and the display text are now shown in the metadata panel of object views and edit views in app installations.

## Bugfixes / Chore
* Completed the project's CLAUDE.md by linking the test engineer guidelines and architecture decision records.



---

# 0.39.0 (2026.05.08)

## New Features
* Added a second Logs view that groups entries by class and log level.
* Logs now support switching between chronological and grouped views directly in the UI.



---

# 0.38.0 (2026.05.07)

## New Features
* Added a new Logs UI in the tools menu to view recent WARN and ERROR application logs.



---

# 0.37.0 (2026.05.06)

## New Features
* Added a new `monitoring` role that grants access to the Tools menu in the navigation bar.
* The Tools menu is now visible to users with the `monitoring` role in addition to the `admin` role.
* The user `chris` is automatically assigned the `monitoring` role on startup.
* A property can no longer have both a static default value and a smart default set at the same time.
* Properties can now be reordered via drag-and-drop in the version editor, giving developers control over the order in which smart defaults are evaluated.
* Smart default scripts now receive a pre-populated map that includes all static default values from other properties, allowing smart defaults to reference them.

## Bugfixes / Chore
* Updated frontend coding guide with complete table pattern, modal pattern, standard Qute tags reference, and shared JS utilities documentation.



---

# 0.36.0 (2026.05.06)

## New Features
* Computed properties are now displayed on the data object edit page as a collapsed panel below Metadata.
* Added execution metrics (count, error count, total duration) for Kotlin smart default and computed property script evaluations.
* Prometheus metrics are exported under the `script.execution` metric with tags for type, entity, and property.
* Added Scripting section to the health UI overview, listing script executions categorised by type, entity, and property.
* Added configurable execution timeout (default 500 ms, `app.script.timeout-ms`) for all Kotlin script evaluations.



---

# 0.35.1 (2026.05.06)

## Bugfixes / Chore
* Added missing MongoDB indexes on `app.developerId` and `app_user.username` to reduce slow queries.



---

# 0.35.0 (2026.05.06)

## New Features
* Developers can now define computed properties on entities.
* Computed properties have a name, a type (String, Boolean, Long, Double, Date, Time, DateTime, Duration), and an optional Kotlin script.
* The script is evaluated in the order of the computed properties and may access entity data via `it`, previously computed values via `computed`, and the current instant via `now`.
* Computed properties can be reordered via drag-and-drop in the version editor.
* App installations are now automatically upgraded when a new non-breaking version is published.
* Breaking version upgrades require manual confirmation by the user.
* Clicking the upgrade button now opens a confirmation dialog showing the old and new version numbers and the release notes before upgrading.
* Entity property editor now only shows the Default Value, Smart Default, and Value Proposals sections when they are applicable for the selected property type.



---

# 0.34.1 (2026.05.06)

## Bugfixes / Chore
* Application startup now creates MongoDB indexes for frequently queried fields, reducing query times.
* Smart default evaluation no longer recreates the Kotlin script engine on every form load.
* Loading a single installed app page no longer queries every installed app of the user.



---

# 0.34.0 (2026.05.06)

## New Features
* Developer dashboard now shows a breadcrumb trail (User Dashboard → Development) instead of a page heading.
* Developer dashboard link moved from the navigation bar to the user dashboard, displayed right-aligned next to the "My Apps" heading (visible only for users with the developer role).
* User dashboard heading changed to "My Apps"; installed app tiles now show data object counts per entity.
* App data view: "add more data ..." link added as the first row in the data table instead of a separate button above the table.
* Action buttons are now consistently placed at the bottom of pages and modals.
* Destructive actions (Delete) are left-aligned; positive actions (Save, Publish) and neutral actions (Cancel) are right-aligned.
* Delete button removed from entity and report table rows in the draft editor; use the dedicated edit view to delete.
* Property rows in the entity editor are now clickable to open the edit modal.
* Delete button added to the entity edit view, entity property edit modal, and report edit view.
* Delete and Publish buttons moved to the bottom of the draft version overview.



---

# 0.33.0 (2026.05.06)

## New Features
* String properties can now have value proposals configured.
* When editing or creating data, String fields with value proposals show autocomplete suggestions based on previously entered values.
* Value proposals can be filtered by other property values, so suggestions are context-sensitive.



---

# 0.32.1 (2026.05.06)

## Bugfixes / Chore
* Smart defaults (predefined date/time/datetime Kotlin scripts) are now reliably calculated when opening the "New" data form.
* Fixed a performance issue where the Kotlin scripting engine was re-initialised on every request, causing the form to load slowly.



---

# 0.32.0 (2026.05.06)

## New Features
* Predefined smart defaults are now available for DATE, TIME, and DATETIME property types in the version editor.
* DATE properties offer a "Today" predefined option that automatically fills in the current UTC date.
* TIME properties offer "Now", "Now (Current Second)", "Now (Current Minute)", and "Now (Current Hour)" options.
* DATETIME properties offer the same four predefined options as TIME.
* Predefined options appear as quick-fill buttons in the Edit Property modal and set the smart default script automatically.
* Clicking a data entry now opens the edit form directly instead of a separate read-only detail view.
* The delete button is now available directly in the edit form.

## Bugfixes / Chore
* Fixed application not starting in Docker container.
* Fixed Kotlin scripting engine not found at runtime due to classloader isolation in Quarkus.
* Disabled Quarkus dev services in production (were incorrectly enabled globally).
* Removed unused HTTP_AUTH_ENCRYPTION_KEY from deployment configuration.
* Property edit modal now shows validation errors (e.g. default value violating constraints) inline instead of hiding them behind the modal.
* Editing a property with a type that does not support default values (e.g. Reference, List, Object) no longer fails silently.



---

# 0.31.0 (2026.05.05)

## New Features
* Entity properties in app version definitions may now define smart defaults: Kotlin script expressions that are evaluated when a user opens the "create new item" form, pre-filling field values automatically.
* Smart defaults have access to the accumulated data object (`it`) and current timestamp (`now`), enabling computed defaults such as today's date or derived values.
* Smart defaults are evaluated in property order, allowing later properties to reference earlier computed values.



---

# 0.30.0 (2026.05.05)

## New Features
* Developer breadcrumb home icon now links to the User Dashboard.
* A 'Development' breadcrumb item linking to the Developer Dashboard has been added after the home icon on all developer sub-pages.



---

# 0.29.0 (2026.05.05)

## New Features
* Entity property definitions may now include a default value.
* Default values are validated against configured constraints when saved.
* The new item form is pre-filled with default values when creating data entries.

## Bugfixes / Chore
* Fix CI build: Grafana dashboard provisioning no longer blocks the pipeline.



---

# 0.28.1 (2026.05.05)

## Bugfixes / Chore
* Navigating back to an app's data view with a `?tab=` URL parameter now correctly pre-selects the matching entity tab on the server side.



---

# 0.28.0 (2026.05.05)

## New Features
* Sort order of app entities is now displayed as readable text (comma-separated property name and direction).
* Sort order can now be edited in a dedicated modal dialog, consistent with the display text editing pattern.
* Fixed HTTP 500 error when saving the sort order of an app entity.



---

# 0.27.0 (2026.05.05)

## New Features
* Each tab on the data page now has its own URL, so refreshing or sharing the link preserves the active tab.
* Navigating back from a data detail page or after creating/deleting a record now returns to the correct tab.



---

# 0.26.1 (2026.05.05)

## Bugfixes / Chore
* Inserting a placeholder token into the Display Text field now inserts at the cursor position (or end), not at the beginning.
* Publishing a draft version is now possible even when only the entity order was changed.
* The Sort Order field dropdown now shows all available properties even when no sort criteria have been defined yet.
* Removed the "Data" heading from the app detail page.
* Data table display text column header is now blank.
* Entity tab titles are no longer blue and tabs are more compact.
* The active entity tab is now remembered when navigating to and from the new data dialog.



---

# 0.26.0 (2026.05.05)

## New Features
* Deleting a data record now checks for references from other records via reference properties.
* Deletion is rejected if the record is referenced by a required (non-nullable) reference property in another record.
* If all referencing properties are nullable, those references are automatically cleared before deleting the record.
* The delete confirmation message reports how many references were cleared.



---

# 0.25.0 (2026.05.05)

## New Features
* Developer can reorder entities via drag-and-drop in the app version editor.
* Developer can define sort criteria (property and direction) per entity in the app version editor.
* User app data view shows separate tabs per entity type when multiple entities are defined; single-entity apps keep the flat view.
* Each entity tab has its own add button and displays data sorted according to the developer-defined sort order.
* Data tables support client-side pagination with 50 rows per page; navigation buttons are only shown when more than one page exists.



---

# 0.24.1 (2026.05.05)

## Bugfixes / Chore
* App version published view now shows constraint text representations (e.g. "min:0", "max:100") instead of constraint count in entity property rows.
* App version published view: HTML and Script labels for reports are now clearly readable.
* App version draft view: Display Text editing is now done via a modal; the template is shown as plain text with an edit button.
* App version draft view: Entity properties table now shows constraint text per line instead of a count badge; shows "n/a" when no constraints are defined.
* App version draft view: Entity overview table now shows property names (comma-separated) instead of a count badge.
* App version draft view: Entity and report table rows are now fully clickable (no blue link text).



---

# 0.24.0 (2026.05.05)

## New Features
* Display text placeholders now use property names instead of internal IDs, making templates more readable for developers.
* Already used property tokens are hidden from the placeholder badge list in the display text editor.
* Unknown property references in display texts are rendered as `<?>` at runtime.
* Publishing a version is now blocked when any entity's display text references unknown or nullable properties.



---

# 0.23.0 (2026.05.05)

## New Features
* Developers can now define a display text template for each entity.
* The template may include the entity ID and any non-nullable property as clickable badge placeholders.
* The computed display text is shown in the user app data table.



---

# 0.22.1 (2026.05.04)

## Bugfixes / Chore
* Delete report action now uses a confirmation modal instead of the browser's native confirmation dialog.
* Constraint violations during app data creation and editing now show specific error messages per field instead of only a generic message.
* Field-level constraint errors are displayed persistently next to the affected input, while the generic error banner continues to auto-dismiss.



---

# 0.22.0 (2026.05.04)

## New Features
* App data entries are now clickable and navigate to a detail view.
* The detail view shows all properties and metadata (ID, entity type, version, timestamps).
* An edit button allows updating property values directly from the detail view.
* A delete button with confirmation allows removing a data entry.



---

# 0.21.0 (2026.05.04)

## New Features
* Added app data list view to installed app detail page, showing stored objects with ID, entity type, and last modified date.
* Added an Add button to create new data entries for an installed app's entities.
* If an app has only one entity, the Add button opens the form directly; otherwise a dropdown lets you choose the entity.
* A generic form generates inputs for all entity properties and validates constraints before saving.
* App data is persisted in MongoDB in the `app_data` collection.



---

# 0.20.0 (2026.05.04)

## New Features
* Replaced text-only edit, add, delete, and publish buttons in developer UIs with consistent icon-only buttons (pencil, plus, trash, upload).
* Merged the separate "Edit Property" and "Edit Constraints" actions into a single combined modal.
* Removed the diff button from the draft version header; removed delete-draft and publish-version buttons from entity and report edit views.
* Applied the new reusable button components in the admin user management area.



---

# 0.19.1 (2026.05.03)

## Bugfixes / Chore
* Fixed entity property Edit and Constraints modals not opening in the draft version editor.



---

# 0.19.0 (2026.05.03)

## New Features
* Entity property type is now shown as plain text with a `?` suffix for nullable properties (e.g. `STRING?`).
* The separate Nullable column has been removed from entity property tables.
* Editing a property or its constraints now correctly closes the modal and reloads the view on success.



---

# 0.18.0 (2026.05.03)

## New Features
* Add edit button and modal on App UI to update name and description.
* Remove status badge from App UI and App List UI.
* Add Draft badge and latest version with publish date to App List UI.
* Change entity property action buttons to small blue buttons, red for delete, in Draft Version UI.
* Show entity properties table always expanded (non-collapsible) in Published Version UI.



---

# 0.17.0 (2026.05.03)

## New Features
* Deleting an entity now shows a confirmation modal instead of a browser alert.
* Removing a property now shows a confirmation modal instead of a browser alert.
* Adding a new property now uses a modal dialog instead of an inline form below the properties table.

## Bugfixes / Chore
* App version view: entity and report accordion items are now expandable.
* App version view: removed the published status badge and read-only banner.
* App draft version view: removed the draft status badge, version number placeholder, and creation date.



---

# 0.16.0 (2026.05.03)

## New Features
* Tables scroll horizontally on narrow screens (smartphone-friendly).
* Fixed invisible text on dark background caused by undefined CSS variable.
* Added standard CSS component classes for modals, accordions, and breadcrumb links.
* Removed scattered inline styles; all dark-theme components now use shared CSS classes.
* Updated coding guidelines with navigation/breadcrumb concept and mobile-first quality standard.



---

# 0.15.0 (2026.05.02)

## New Features
* App store app detail page now shows the installation status or install button between the app info and the latest version info.



---

# 0.14.0 (2026.05.02)

## New Features
* App Store detail page now shows a version history section with release notes for each published version, sorted by most recently published.
* Draft versions now show a Diff button, allowing comparison against the latest published version from the app overview and the version editor.



---

# 0.13.0 (2026.05.02)

## New Features
* The red delete button is no longer shown on draft versions in the app versions list; deletion is only available from within the draft version editor.
* A Diff button is now shown for released versions that have a predecessor version, allowing comparison of entity and report changes between releases.
* The diff view highlights added lines in green and removed lines in red, using a DSL representation for entities and line-based comparison for reports.
* App Store pages now use a consistent breadcrumb navigation with a home icon, matching the rest of the developer and user views.



---

# 0.12.1 (2026.05.02)

## Bugfixes / Chore
* Fixed deployment stability: Grafana Alloy container no longer crashes on startup due to invalid River syntax (hyphens in component labels are now underscores).
* Added health check for the Quarkus service in the Docker Swarm stack so deployments reliably wait for the application to be ready.



---

# 0.12.0 (2026.05.02)

## New Features
* Replace back-to-dashboard button with a house icon breadcrumb in user and developer views.
* Add breadcrumb navigation with "/" separation across all app views, showing entity and report names.
* Remove the sideboard from the Developer App Draft view for better mobile support.
* Show entity and report lists as alphabetically sorted tables in the Draft version view.
* Add new entity or report via a small name-input modal instead of an inline form.
* Creating a new draft version now navigates directly to the editor without showing a modal.
* Draft versions can now be deleted with a confirmation modal (button next to Publish).
* Fix table text colors to avoid black text on dark backgrounds.



---

# 0.11.0 (2026.05.02)

## New Features
* App Store link added to the navigation menu, to the left of the developer dashboard link.
* App Store tile removed from the user dashboard.
* App versions are now sorted by release date, with the newest on top and the draft version always first.
* Release notes are now required when publishing a new version.
* Release notes are shown in the version list and the version detail view.
* Publishing is no longer possible when there are no changes in entities or reports compared to the previous version.
* Fixed the version type selection buttons incorrectly displaying `:null` instead of the version number.
* The version detail view now shows all entity properties and reports in expandable accordions.



---

# 0.10.2 (2026.05.02)

## Bugfixes / Chore
* Fixed app store not showing developer name correctly.
* Fixed dashboard error when displaying installed apps.



---

# 0.10.1 (2026.05.02)

## Bugfixes / Chore
* Fixed app store and dashboard version number display error.



---

# 0.10.0 (2026.05.01)

## New Features
* Users now have a unique real identifier (UUID) in addition to their username.
* Username changes no longer require re-authentication after the change.
* App collection renamed for consistency; all existing apps are removed as part of migration.
* App version collection renamed for consistency.
* Developer apps now reference the developer's unique user identifier instead of their username.



---

# 0.9.0 (2026.05.01)

## New Features
* App version entity editor now supports editing existing properties to change their name, type and nullability.
* App version entity editor now supports managing constraints per property (unique key, min/max values, length limits, patterns, size limits).

## Bugfixes / Chore
* Fixed publish dialog for the first app version: no bump type selection is required when publishing the first version of an app.



---

# 0.8.0 (2026.04.18)

## New Features
* Version numbers are now assigned automatically on publish using semver rules.
* When publishing without breaking changes, a choice between feature and bugfix release type is presented.
* Breaking changes in a draft version are now highlighted with a red badge in the version editor.



---

# 0.7.0 (2026.04.18)

## New Features
* Added `DURATION` as a new property type for durations. UI input format is `[[h:]m:]s`.
* User dashboard now shows an App Store tile as the first tile, followed by one tile per installed app showing the app name and version.
* If a newer version of an installed app is available, an upgrade button is shown on the dashboard tile.
* Clicking an installed app tile leads to the app's page.
* New App Store page lists all available apps ordered by name, showing name, version, and developer.
* App Store detail page shows app info, current version release notes, entities, and reports; an install button is shown if the app is not yet installed.



---

# 0.6.2 (2026.04.18)

## Bugfixes / Chore
* Fixed entity editor UI crashing with a template error when displaying properties.
* Report editor now shows a single page editor with a save button.



---

# 0.6.1 (2026.04.18)

## Bugfixes / Chore
* Removed the outbox feature and related UI (outbox viewer page, health page outbox section).



---

# 0.6.0 (2026.04.15)

## New Features
* App versions are now created without a version number (as a draft).
* Version numbers are assigned when publishing a draft version.
* New publish workflow includes automatic version bump suggestions.
* Added entity editor: add and remove entities and properties in draft versions.
* Added report editor: add and remove reports and pages in draft versions.



---

# 0.5.0 (2026.04.15)

## New Features
* Each app is now associated with the developer who created it.
* Developers can only see and manage their own apps on the developer dashboard.



---

# 0.4.0 (2026.04.15)

## New Features
* Developer Dashboard: new page listing all your apps, with a tile per app and a "New App" shortcut tile.
* App Overview: per-app page listing all versions, with a "New Version" shortcut tile when no unpublished version exists.
* Version Editor: draft versions show a left vertical navigation menu with entries for each entity and report; published versions are read-only.



---

# 0.3.0 (2026.04.15)

## New Features
* Introduce apps domain with support for apps and app versions.
* Apps can be created, updated, and deleted; names must be unique.
* App versions follow semantic versioning and progress through draft, published, and deprecated states.



---

# 0.2.0 (2026.04.15)

## New Features
* Ensure only one user can have the admin role at a time.
* After login, admin users are redirected to the admin dashboard. All other users are redirected to the user dashboard.
* Users with the developer role see a coding icon in the navigation bar linking to the developer dashboard.
* Updated README with project description and features overview.
* Password confirmation field removed from the "Set Password" dialog in user management.



---

# 0.1.22 (2026.04.14)

## Bugfixes / Chore
* Fixed user management page: create user, set password and manage roles actions now work correctly.
* Fixed user management page: status badge and role changes now show feedback and re-render the user table after changes.
* Fixed user management page: set password modal now correctly displays the username in the header.



---

# 0.1.21 (2026.04.14)

## Bugfixes / Chore
* Improved user management: username in "Set Password" dialog is now shown in the title instead of a readonly form field.
* User management action buttons replaced with icons: key icon for Set Password, trash icon for Delete.
* Fixed user table refresh after status toggle and role changes to always fetch fresh data.



---

# 0.1.20 (2026.04.14)

## Bugfixes / Chore
* Removed app title text from the navigation bar.



---

# 0.1.19 (2026.04.14)

## Bugfixes / Chore
* Version is now automatically bumped to the correct semver level (minor for features, major for breaking changes) based on snippet types when releasing, even when snippets were created manually.



---

# 0.1.18 (2026.04.14)

## Bugfixes / Chore
* Removed outbox status badge from the navigation bar.



---

# 0.1.17 (2026.04.14)

## Bugfixes / Chore
* Removed unused OAuth redirect URI configuration parameter.
* Masked HTTP auth encryption key in the Config UI.



---

# 0.1.16 (2026.04.14)

## Bugfixes / Chore
* Fixed Grafana logs dashboard provisioning by removing the numeric id from the dashboard definition.



---

# 0.1.15 (2026.04.14)

## New Features
* Extended arc42 documentation with requirements overview, quality goals, architecture constraints, context and scope, solution strategy, and glossary.



---

# 0.1.14 (2026.04.14)

## New Features
* Status badge on user management page is now clickable to toggle active/inactive status.
* Role badges on user management page are now clickable to open the manage roles dialog.
* User actions replaced by two dedicated buttons: set password and delete.
* User management actions now show immediate feedback with messages that auto-dismiss after 5 seconds.
* Users table refreshes in place after each action without a full page reload.



---

# 0.1.13 (2026.04.14)

## New Features
* Changed application logo to a stylized person in a dark circle, inspired by the GitHub logo style.



---

# 0.1.12 (2026.04.14)

## Bugfixes / Chore
* Fixed striped table text color in dark theme so all rows display readable light text.



---

# 0.1.11 (2026.04.13)

## New Features
* User management table now shows "Since" column before "Last Login".
* User management actions button now displays a gear icon instead of text.
* User management actions dropdown no longer clips inside the scrollable table area.
* User management table is now striped for better readability.



---

# 0.1.10 (2026.04.13)

## New Features
* Admins can now assign roles (USER, DEVELOPER, ADMIN) to users from the User Management UI.
* Added password confirmation field when setting a user's password in the User Management UI.

## Bugfixes / Chore
* Fixed HTTP 405 error when creating or deleting users in the User Management UI.
* Fixed HTTP 405 error when changing username or password in the Profile UI.



---

# 0.1.9 (2026.04.12)

## Bugfixes / Chore
* Session cookies are now persistent and survive browser restarts (14-day lifetime).
* Session cookies are automatically renewed when the user is active within the last 5 days before expiry, keeping active users logged in without interruption.



---

# 0.1.8 (2026.04.12)

## Bugfixes / Chore
* Fixed user management page not rendering usernames correctly.



---

# 0.1.7 (2026.04.12)

## New Features
* Added a custom HTML error page that displays the exception type, message, and stack trace when an unhandled error occurs.

## Bugfixes / Chore
* Fixed user count on admin dashboard not being readable due to poor text contrast on the dark card background.



---

# 0.1.6 (2026.04.12)

## New Features
* Added user administration to the admin dashboard: the greeting has been replaced by a user count tile that links to the user management page.
* User management page shows all users with their status, last login, and creation date, plus an action menu to activate, deactivate, set password, or delete users.
* New users can be created by admins directly from the user management page.
* The profile icon in the navigation menu has been moved to the left of the Tools dropdown.
* The Tools dropdown in the navigation menu is now only visible to admin users.



---

# 0.1.5 (2026.04.12)

## New Features
* Introduced basic dark-theme CSS component classes: blue primary action buttons, red destructive buttons, muted secondary buttons, dark form controls and select dropdowns, and status badge helpers.
* Applied consistent button and form styling across login, profile, MongoDB viewer, and outbox viewer pages.

## Bugfixes / Chore
* Fixed white page displayed after login by using the correct HTTP 303 redirect, so the browser navigates to the dashboard with a GET request.



---

# 0.1.4 (2026.04.12)

## New Features
* Add profile page for authenticated users to view and change their profile details.
* Users can change their username (must be unique) and password from the profile page.
* Profile page shows read-only account metadata: creation date and last login time.
* Last login time is now recorded in the database on each successful login.



---

# 0.1.3 (2026.04.12)

## New Features
* Added a butler app icon (serving tray with bow tie) used as favicon, in the navigation bar, and on the login page.



---

# 0.1.2 (2026.04.12)

## Bugfixes / Chore
* Slack notifications now report as James Platform instead of SpCtl.
* Page titles in admin/developer pages now consistently show James Platform instead of SpCtl.



---

# 0.1.0 (2026.04.12)

## Bugfixes / Chore
* Added `copilot-setup-steps.yml` workflow to pre-install Java 25 and Gradle dependencies for the Copilot agent environment.
* Updated in-app documentation to reflect current project state.
* Fixed module overview, authentication description, and error code examples in arc42.
* Corrected SSE event list and application name in coding guidelines.



---

# 0.1.0 (2026.04.12)

## New Features
* Rebranded application from SpCtl to James Platform.
* Changed authentication from Spotify OAuth to local username/password login.
* Admin user is automatically created on first startup with a random password sent to Slack.
* Added user role support: USER, DEVELOPER, ADMIN.
* Login redirects to a role-specific dashboard (/ui/{role}/dashboard).
* Updated navigation links: GitHub, Grafana, and MongoDB Atlas point to new James Platform resources.
* Removed Spotify API documentation link from navigation.
* Replaced Spotify icon with a question mark placeholder icon.

## Bugfixes / Chore
* Removed obsolete migration and cleanup starters.
* Removed playback event viewer and aggregation features.
* Renamed cookie auth mechanism class to `CookieAuthMechanism`.
* Simplified MongoDB index initializer.



---

