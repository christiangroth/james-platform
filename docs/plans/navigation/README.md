# Konzept: Navigation statt Breadcrumbs (alle Bereiche)

Status: **Konzept, nicht umgesetzt.** Mockup: [mockups/navigation.html](mockups/navigation.html) (im Browser öffnen, Umschalter für hell/dunkel oben rechts).

Ziel: Die alten Bootstrap-Breadcrumbs verschwinden aus allen Bereichen. An ihre Stelle tritt ein einheitlicher Seitenkopf im Stil
des Mobile-Redesigns (`shell.html`): ein Zurück-Link `‹ Ziel` zur logischen Elternseite, darunter Kontextzeile und Titel.

## 1. Bestand

Ebene 0 = Einstieg aus der Navigation (Tab-Leiste, Rail, Sidebar). „alt" = Bootstrap-Breadcrumb (`page-breadcrumb`, `{#breadcrumb-home}`),
„neu" = `<a class="back">` mit `#i-back`.

### Nutzer (shell.html)

| Seite | Ebene | heute |
|---|---|---|
| Mein Tag `ui/user/dashboard` | 0 | – |
| Reports `ui/user/reports` | 0 | – |
| Mehr `ui/user/more` | 0 | – |
| Mein Tag anpassen `dashboard-customize` | 1 | neu: ‹ Mein Tag |
| App `app-detail` | 1 | neu: ‹ Mein Tag |
| Report `app-report` | 2 | neu: ‹ App |
| Farbe und Icon `app-appearance` | 2 | neu: ‹ App |
| Entitätsliste `app-entity-detail` | 2 | alt: App › Entität |
| Neuer Datensatz `app-data-new` | 3 | alt: App › Entität › Neu |
| Datensatz bearbeiten `app-data-edit` | 3 | alt: App › Entität › Datensatz (bei Einstellungen: App › Einstellungen) |
| App-Store `app-store` | 1 | alt: nur aktueller Eintrag |
| App-Store-Detail `app-store-detail` | 2 | alt: App-Store › App |
| Benachrichtigungen `ui/notifications` | 1 | – |
| Profil `ui/profile` | 1 | alt: nur aktueller Eintrag |

### Import (shell.html)

Hierarchie: **Importe › Job › Schritt** (Datenpfad, Filter, Mapping, Probelauf). Die Schritte sind Geschwister: `import-job` ist zugleich Schritt 1.

| Seite | Ebene | heute |
|---|---|---|
| Importe `imports` | 0 | – |
| Verbindungen `import-connections` | 1 | alt: Importe › Verbindungen |
| Verlauf `import-history` | 1 | – |
| Schritt Datenpfad `import-job` | 2 | alt: Importe › Job › Datenpfad + Wizard `{#import-steps}` |
| Schritt Filter / Mapping / Probelauf | 2 | alt: Importe › Job › Schritt + Wizard |

### Entwicklung (shell.html + workbench.css)

Hierarchie: **Entwicklung › App › Version › Entität › (Objekt-Pfad, beliebig tief) › Property**, daneben **Version › Report**, **Version › Veröffentlichen**, **Version › Vergleich**.

| Seite | Ebene | heute |
|---|---|---|
| Entwicklung `developer/dashboard` | 0 | – |
| App `app-overview` | 1 | alt: Mein Tag › Entwicklung › App |
| Version `version-editor` | 2 | alt: … › App › Version |
| Entität (Version-Editor mit Auswahl) | 3 | alt: … › Version › Entität |
| Verschachteltes Objekt `?path=` | 4+ | alt: … › Entität › Segment › … |
| Report (Version-Editor mit Auswahl) | 3 | alt: … › Version › Report |
| Property bearbeiten / anlegen `edit-property` | 4+ | alt: … › Entität › Segmente › Property bearbeiten |
| Veröffentlichen `publish-version` | 3 | alt: … › Version › Veröffentlichen |
| Vergleich `version-diff` | 3 | alt: … › Version › Vergleich |

Die Entwicklungs-Breadcrumbs beginnen bei „Mein Tag", obwohl Entwicklung ein eigener Menüpunkt ist. Tiefster Fall: 7+ Glieder,
auf dem Handy heute per CSS auf das vorletzte Glied gekürzt (`shell.css`, `.breadcrumb-item:nth-last-child(2)`), auf dem Desktop
per `breadcrumb-utils.js` mit „…" gekürzt.

### Admin / Monitoring (layout.html, Bootstrap)

| Seite | Ebene | heute |
|---|---|---|
| Admin-Dashboard `ui/admin/dashboard` | 0 | – (Kachel Benutzer, Menü Technik) |
| Benutzer `ui/admin/users` | 1 | alt: Admin › Benutzer |
| Health, Konfiguration, Logs, MongoDB-Viewer, Doku, Release Notes | 1 | alt: Admin bzw. Mein Tag › Seite (Wurzel je nach Rolle) |
| Doku-Unterseiten `docs/...` (arc42, ADRs) | 1–2 | alt: Wurzel › Titel |

Erreichbar sind sie über das Dropdown „Technik" der alten Navbar bzw. den Link „Technik" in der Sidebar (`/health`).

## 2. Konzept

### Grundregel: ein Zurück-Link zur logischen Elternseite

- Jede Seite unterhalb von Ebene 0 hat genau einen Zurück-Link `‹ Elternseite` oben links, auf allen Breiten gleich.
- „Zurück" ist die **logische Elternseite** aus der Hierarchie oben, nie die Browser-History (`history.back()`). Der Link ist ein normales
  `<a href>`, funktioniert ohne JavaScript, in neuen Tabs und nach einem Reload. Die Browser-Zurück-Taste bleibt davon unberührt.
- Beschriftung = Name der Elternseite (App-Name, Entitätsname, „Importe", „Technik"). Lange Namen werden mit „…" gekürzt.
- Ebene 0 hat keinen Zurück-Link; dort führt die Navigation.
- Im Erfassen-Sheet (`embed=1`) gibt es keinen Zurück-Link, das Sheet hat „Schließen".

### Seitenkopf mit Kontextzeile

```
‹ Bahnen                                  ← Zurück-Link (Elternseite)
Schwimmen · Entwurf · Training            ← Kontextzeile (Ebenen über der Elternseite), klein, gedämpft
Dauer bearbeiten                    [⋯]   ← Titel h1, rechts optionale Aktion
```

- Die **Kontextzeile** zeigt, wo die Seite liegt, ohne eine zweite Navigation aufzumachen: die Ebenen oberhalb der Elternseite,
  getrennt durch „·", höchstens drei Glieder (bei mehr: das erste, „…", die letzten zwei).
- Auf dem Handy ist die Kontextzeile reiner Text (keine kleinen Ziele unter 44 px). Ab Tablet (≥ 700 px) sind die Glieder Links,
  damit man auf dem großen Bildschirm mehrere Ebenen auf einmal springen kann.
- Bei App-Seiten trägt die Kontextzeile Icon und Farbe der App (wie heute auf der Report-Seite).
- Bei flachen Seiten (Ebene 1) entfällt die Kontextzeile, oder sie zeigt eine Eigenschaft statt eines Ortes (z. B. Version im Report).

### Wizard-Schritte (Import)

- Die Schritte sind Geschwister, deshalb geht „zurück" von jedem Schritt zu **Importe**, nicht zum vorherigen Schritt.
- Titel = Name des Jobs (bleibt beim Durchklicken stehen), darunter eine Schrittleiste aus vier Segmenten.
  - Handy: vier gleich breite Segmente mit Nummer bzw. Haken; nur der aktuelle Schritt zeigt seinen Namen, darüber „Schritt 2 von 4" klein in der Kontextzeile.
  - Ab Tablet: Segmente mit Nummer und Namen.
- Erledigte Schritte = Haken und Link, gesperrte Schritte (noch nicht möglich) = gedämpft ohne Link, wie heute in `{#import-steps}`.
- Weiter/Zurück zwischen Schritten bleibt über die Buttons am Formularende („Weiter zu Mapping").

### Markierung in der Navigation

- Tab-Leiste, Rail und Sidebar markieren den **Bereich**, nicht die Ebene: auf jeder Entwicklungs-Seite ist „Entwicklung" markiert,
  auf jeder Import-Seite „Import", auf Admin-Seiten „Technik", auf App-Seiten die App in der App-Liste (heute schon so per Skript in `shell.html`).
- Auf dem Handy bleibt „Mehr" markiert, wenn Import, Entwicklung oder Technik aktiv sind (heute schon für Import/Entwicklung).
- Kein aufklappender Baum in der Sidebar: die Tiefe zeigt der Seitenkopf. Das hält die Sidebar ruhig und gleich hoch.

### Admin und Monitoring

- Admin-/Monitoring-Seiten ziehen auf `shell.html` um. Neuer Bereich **Technik** (Icon, eigener Menüpunkt in Rail/Sidebar für Admin
  und Monitoring; Handy: Kachel oben in „Mehr", wie Import und Entwicklung).
- Ebene 0 ist eine Übersicht „Technik" (aus dem Admin-Dashboard): Benutzer (nur Admin), Health, Konfiguration, Logs, MongoDB-Viewer, Doku.
- Jede Werkzeugseite: `‹ Technik`. Doku-Unterseiten: `‹ Doku`.
- Release Notes gehören allen Nutzern: Ebene 1 unter „Mehr" (`‹ Mehr`), der Versions-Link führt dorthin.
- Breite Werkzeugseiten (Logs, MongoDB-Viewer, Konfiguration) bekommen die breite Arbeitsfläche aus `workbench.css` statt 760 px.

### Ziele des Zurück-Links

| Seite | Zurück |
|---|---|
| App, Mein Tag anpassen | ‹ Mein Tag |
| Report, Farbe und Icon, Entitätsliste | ‹ App |
| Neuer / bearbeiteter Datensatz | ‹ Entität (bei App-Einstellungen: ‹ App) |
| App-Store-Detail | ‹ App-Store |
| App-Store, Profil, Benachrichtigungen, Release Notes | ‹ Mehr |
| Verbindungen, Verlauf, Job-Schritte | ‹ Importe |
| App (Entwicklung) | ‹ Entwicklung |
| Version | ‹ App |
| Entität, Report, Veröffentlichen, Vergleich | ‹ Version |
| Verschachteltes Objekt | ‹ übergeordnetes Objekt bzw. Entität |
| Property bearbeiten / anlegen | ‹ Objekt bzw. Entität, in dem die Property liegt |
| Benutzer, Health, Konfiguration, Logs, MongoDB-Viewer, Doku | ‹ Technik |
| Fehlerseite | ‹ Mein Tag |

### Texte, Barrierefreiheit, Theme

- Alle Texte über Message-Bundles; neu sind nur `uiNavBack` (aria-label „Zurück zu {0}"), `uiNavContext` (aria-label der Kontextzeile),
  `uiStepOf` („Schritt {0} von {1}") und `uiNavTechnical` (bzw. Wiederverwendung von `layoutNavTechnicalTitle`). Keine Hinweistexte.
- Zurück-Link: Trefferfläche mind. 44 px hoch, `aria-label` mit Ziel. Kontextzeile als `<nav aria-label>` mit `<ol>`; der Titel steht im h1, nicht als letztes Glied der Kontextzeile.
- Farben nur über die Variablen aus `shell.css` (`--accent`, `--muted`, `--line`), dadurch hell und dunkel ohne Sonderfälle.

## 3. Umsetzung

### Gemeinsames Qute-Tag statt Pro-Seite-Markup

- `tags/page-head.html`: Parameter `back` (`NavLink` oder null), `context` (Liste `NavLink`), `title`, `titleTestid`, optional `appColor`/`appIcon`,
  `{nested-content}` für Aktionen rechts und die Schrittleiste. Rendert Zurück-Link, Kontextzeile und h1.
- `PageNav`/`NavLink` (`adapter-in-web`, Kotlin, `label` + `href`): je Bereich ein kleiner Builder (`UserNav`, `ImportNav`, `DeveloperNav`, `TechnicalNav`),
  der aus den bereits geladenen Modellen (App, Version, Entität, Pfad) die Elternseite und die Kontextglieder baut. Damit steht die
  Hierarchie an einer Stelle statt in 30 Templates; keine zusätzlichen DB-Abfragen.
- `tags/wizard-steps.html` ersetzt `{#import-steps}` (Liste von Schritten mit Zustand done/active/locked).
- Einheitliche testids: `back-link`, `page-context`, `page-context-link`, `page-title`, `wizard-step-<id>`; bestehende Titel-testids bleiben am h1.

### Schritte (je einzeln releasbar)

1. **Tag + Nutzer-Seiten:** `page-head`, `PageNav`, CSS in `shell.css`; Umstellung der Nutzer-Seiten (App, Report, Farbe und Icon, Entitätsliste,
   Datensatz neu/bearbeiten, App-Store, Store-Detail, Profil, Mein Tag anpassen). Tests: Unit-Tests der Builder (Elternseite je Seite),
   Seiten-Tests auf `back-link`-href statt `breadcrumb-*`. Frontend-Guideline: Abschnitt „Breadcrumb Navigation" durch „Seitenkopf" ersetzen.
2. **Import:** Seitenkopf + `wizard-steps` auf allen Import-Seiten. Tests: `back-link` → `/ui/user/imports`, Schrittzustände.
3. **Entwicklung:** `DeveloperNav` inkl. verschachtelter Pfade, Property-Editor, Veröffentlichen, Vergleich. Tests: Elternseite bei Pfadtiefe 0/1/2.
4. **Technik:** Admin-/Monitoring-Seiten auf `shell.html`, Bereich „Technik" mit Übersicht, Release Notes unter „Mehr".
   Danach entfernen: `{#breadcrumb-home}`, `breadcrumb-utils.js`, Breadcrumb-CSS in `layout.html`/`shell.css`, `commonBreadcrumbAriaLabel`,
   Seite für Seite die Bootstrap-Reste. Falls zu groß: 4a Admin (Dashboard, Benutzer), 4b Monitoring-Seiten.

Nach Schritt 4 wird dieses Konzept gelöscht; die Regeln (logische Elternseite, Kontextzeile) wandern in die Frontend-Guideline.

## Offene Entscheidungen

1. **Kontextzeile als Links ab Tablet** (Vorschlag) oder überall nur Text?
2. **Formular-Seiten mit mehreren Einstiegen** (Datensatz aus Mein Tag, Report-Tabelle, Entitätsliste): Zurück immer zur Entität (Vorschlag),
   oder ein geprüfter `back`-Parameter für die Herkunft?
3. **Technik als eigener Menüpunkt** mit Übersicht (Vorschlag) oder weiter nur ein Link in der Sidebar auf Health?
4. **Release Notes** unter „Mehr" für alle (Vorschlag) oder unter Technik?
5. **Import-Titel:** Job-Name als h1 und Schritt in der Leiste (Vorschlag) oder Schritt als h1 und Job in der Kontextzeile?
