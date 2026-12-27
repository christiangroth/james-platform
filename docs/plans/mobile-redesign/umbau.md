# Umbau für das Mobile-Redesign (Richtung C)

Status: Konzept, nicht umgesetzt. Ordnet die Bausteine der Mockups B und C den Grenzen der Plattform zu und leitet daraus ab, was gebaut werden muss.

## Grenzen der Plattform

- **Apps besitzen ihre Daten und Reports.** Ein App-Report liest nur die eigene Installation und deren Konfiguration ([arc42](../../arc42/arc42.md),
  Abschnitt Reports, "Scope boundary"). Apps kennen einander nicht, es gibt bewusst keine App-Schnittstellen oder Exporte.
- **App-übergreifendes gehört dem Nutzer.** Persönliche Dashboards (Roadmap Schritt 8, #755) sind Definitionen des Nutzers mit demselben
  Werkzeugkasten (Queries, Transformationen, Checks, Panels) und dürfen die installierten Apps direkt lesen.
- **Erfassen ist pro App und Entität.** Ein Eintrag gehört genau einer Installation und einer Entität; berechnete Werte kommen aus der Entitätsdefinition.

Variante B hat diese Ebenen auf der Startseite vermischt. Variante C trennt sie sichtbar: **Erfassen** (Blatt, pro App/Entität), **Reports** (pro App,
nach App gruppiert, mit App-Seite) und **Mein Tag** (persönliches Dashboard, gehört dem Nutzer).

## Bausteine und ihr Platz

| Baustein im Mockup | Ebene | Passt heute? | Was fehlt |
|---|---|---|---|
| Erfassen im Blatt (Zähler, Sterne, Zeitraum, Chips) | App-Daten | ja, gleiche Daten wie die Seite `data/new` | Formular als Fragment oder aus dem Schema renderbar, statt nur als ganze Seite |
| Vorbelegung "wie zuletzt" | App-Daten | teilweise: nur über `last(field)` in Smart Defaults | Plattform-Default "letzter Eintrag" pro Entität, abschaltbar pro Property |
| Schrittweite und Schnellwerte der Zähler | App-Definition | nein | optionale Property-Metadaten (`step`, `quick`), sonst aus der Einheit ableiten |
| Hauptfelder groß, Rest kompakt | App-Definition | nein | Markierung wichtiger Properties (`hero`) oder Heuristik (erste Zahl/Zeitraum/Bewertung) |
| Report-Seite mit großer Zahl, Diagramm, Einträgen | App-Report | ja, Panels gibt es | Report-Tabellen verlinken nach meiner Suche keine Einträge; Zeilen bräuchten Objekt-Id für "Bearbeiten" |
| Chips "andere Reports dieser App" | App-Report | ja, reine Navigation | – |
| App-Seite (Erfassen, Einträge, Reports einer App) | App | ja, entspricht der heutigen App-Seite | mobiles Layout |
| **Mein Tag: Regelmäßig erfassen** mit Rhythmus und Status | persönliches Dashboard | nein | Dashboard-Definition des Nutzers; Status je Entität aus einem Check mit `every`/`exclude` (gibt es für Reports schon) |
| **Mein Tag: angeheftete Kennzahlen** | persönliches Dashboard | nein | Stat-Panel eines App-Reports einzeln berechenbar und referenzierbar ("anheften"); Berechnung bleibt beim App-Report |
| **Mein Tag: Hinweise aus Reports** | persönliches Dashboard | nein | Checks der Reports aller Installationen lesen; gecacht oder nach Erfassen neu berechnet, nicht bei jedem Seitenaufruf |
| Hinweis "Sport vom Schwimmen" im Journal (frühere Mockups) | – | **nein, widerspricht der Architektur** | entfernt: eine App leitet keine Werte aus einer anderen App ab |

## Neu zu bauen, in releasbaren Schritten

1. **Mobiles Grundgerüst:** leichtes Layout ohne Bootstrap für Nutzer-Seiten, Navigation (Tab-Leiste, Seitenleiste ab Tablet), Report-Seite und
   App-Seite im neuen Stil. Keine Backend-Änderung.
2. **Erfassen im Blatt:** Formular-Fragment (Qute) für eine Entität, geöffnet von App-Seite und Report; gleiche Validierung und Endpunkte wie heute.
3. **Vorbelegung und Eingabehilfen:** Default "letzter Eintrag", Property-Metadaten `step`/`quick`/`hero` im App-Schema (Version-Editor, API, Doku).
4. **Report-Zeilen mit Objektbezug:** Tabellenzeilen tragen Installation, Entität und Objekt-Id, damit Einträge aus dem Report bearbeitet werden können.
5. **Persönliches Dashboard (#755), Teil 1 "Mein Tag":** Definition gehört dem Nutzer, Bausteine "Regelmäßig erfassen" (Entität + Rhythmus) und
   "Kennzahl aus Report" (Referenz auf ein Stat-Panel). Klärt die offenen Fragen aus arc42 (Adressierung von Installation/Entität, Bearbeitung,
   Verhalten bei Strukturänderungen einer App).
6. **Hinweise auf Mein Tag:** Ergebnisse der Report-Checks vorberechnen (nach Erfassen, Import oder zeitgesteuert) und für alle Installationen lesbar machen.

Schritte 1 bis 4 sind reine App-Ebene und lassen sich unabhängig von #755 ausliefern; "Mein Tag" kann bis dahin die App-Seiten bzw. die heutige
Kachel-Übersicht als Startseite verwenden.
