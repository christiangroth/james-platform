# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

Chris (primary) and a small number of invited users, each with their own installed apps. Developers build apps (data entities, properties, reports) in the
developer UI; users install them from the app store and record data. Facts marked *(inferred)* come from the repository and the redesign request, not from an
interview.

## Product Purpose

A personal data platform: small self-built apps (Arbeit, Sport, Body Metrics, Fahrrad, Konzerte, Finanzen, Journal, Energie, ...) define what gets recorded and
which reports and stats are computed from it. Success: recording an entry takes seconds, and the answer to "how am I doing?" is one tap away.

## Positioning

Apps are declarative (entities, properties, computed props, an own expression language for reports), so one generic UI renders every app. The UI never knows a
specific app; it renders schema, data and report panels.

## Operating Context

- Daily use on an iPhone SE (375 x 667 pt, older hardware; layouts must also hold at 320 pt) *(inferred from the redesign request "iPhone SE First")*; desktop for app
  development, imports and administration.
- Everyday jobs on the phone: record data (often right after the activity), look at reports and stats. Imports, app development and admin stay desktop work.
- Installed as a home-screen web app (manifest, service worker, Web Push notifications).

## Capabilities and Constraints

- Server-rendered Qute templates with vanilla JS; currently Bootstrap 5, Bootstrap Icons and marked are loaded on every page.
- Property types include text, number, unit values, date, time range, select (with `default: current`), boolean, references/lookups, lists of objects.
- Report panels: tables, aggregates (KPIs), line/bar charts with transforms (moving average, cumulative, forecast, goal), pie, heatmap; report notices with
  levels info/warning/error.
- German UI texts via message bundles; English exists as well.
- Performance on old hardware is a requirement: small payloads, little JS, no layout thrash *(inferred)*.

## Evidence on Hand

No real user data in mockups; sample data is fabricated and labelled as such.

## Product Principles

1. Capture first: the most frequent action, recording an entry, is reachable with one thumb in at most two taps.
2. The schema drives the UI: no app-specific screens.
3. Fast on old devices beats rich on new ones.
4. Phone shows everyday work; building and administering stays on desktop.
