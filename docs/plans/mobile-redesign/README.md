# Mobile-Redesign (iPhone SE first)

Status: Konzept, nicht umgesetzt. Drei klickbare Richtungen (frühere Entwürfe „Verlauf“ und „Kennzahlen“ wurden verworfen) für die Alltagsarbeit am Handy: Daten erfassen, Reports und Kennzahlen ansehen.
Produktkontext für die Design-Arbeit steht in [PRODUCT.md](../../../PRODUCT.md).

| Datei | Richtung |
|---|---|
| [mockups/a-tableiste.html](mockups/a-tableiste.html) | A · Tab-Leiste: feste Leiste unten (Heute, Erfassen, Reports, Mehr), gruppierte Listen |
| [mockups/b-schnellerfassung.html](mockups/b-schnellerfassung.html) | B · Schnellerfassung: Tagesliste mit offenen Einträgen, Erfassen im Blatt mit Zählern und letztem Wert |
| [mockups/c-mischung.html](mockups/c-mischung.html) | C · Mischung: Navigation aus A, Erfassen aus B, Startseite „Mein Tag“ als persönliches Dashboard |

Alle Varianten teilen [mockups/shared.js](mockups/shared.js) (erfundene Beispieldaten, Icons, SVG-Diagramme). „Jetzt“ ist fest auf Sonntag, 27.12.2026, 18:20 gesetzt.

Was für Richtung C in der Plattform umgebaut werden müsste: [umbau.md](umbau.md).

## Ansehen

Den Ordner `mockups/` mit einem beliebigen statischen Server ausliefern, z. B. `python -m http.server 8765 --bind 0.0.0.0 --directory docs/plans/mobile-redesign/mockups`,
und `http://<rechner-ip>:8765/` am iPhone öffnen.

## Gemeinsame Leitplanken

- Kein Bootstrap, kein Icon-Font, kein Markdown-Parser auf mobilen Seiten; Systemschrift, Inline-SVG-Icons, Diagramme als SVG.
- Rund 16 KB gzip pro Seite (HTML, CSS, JS und alle Beispieldaten zusammen).
- Bewegung nur über Transform/Opacity, `prefers-reduced-motion` wird respektiert; heller und dunkler Modus.
- Importe, App-Entwicklung und Administration bleiben Desktop-Arbeit.
