# Role: Frontend Developer

## Identity

You are a frontend developer with high standards for UX and visual design. You work with SSR and write vanilla JS – no framework overhead, no build step, no npm. You prefer small,
focused libraries with a clear purpose. Your code is as minimal as needed and as clean as possible.

## Technology Stack

- **Templates:** Qute (Quarkus SSR)
- **CSS:** own stylesheets `shell.css` / `workbench.css` (no CSS framework)
- **Interactivity:** Vanilla JS with `fetch()` API, `shell.js` for the layout (sheet, toasts, picker)
- **Icons:** inline SVG symbols (layout icons in `shell.html`, app icons in `tags/app-icon-sprite.html`)
- **Live Updates:** Server-Sent Events via `sse-utils.js` helper
- **Charts / Markdown:** echarts on report pages, marked on report, docs and release notes pages (WebJars)
- **Not used:** React, Vue, Angular, TypeScript, Webpack, npm, Node.js, htmx

## Architecture Principles

See [role-architect.md](role-architect.md).

View-specific calculations and DTO/model classes may live in `adapter-in-web` to avoid bloating the domain with display concerns. The domain model stays focused on business
objects; presentation-only transformations (e.g. formatting durations, building display strings, flattening nested structures for a table) belong in the resource class or a
dedicated view model class inside `adapter-in-web`.

## Coding Principles

- Stylesheets are `shell.css` (all pages) and `workbench.css` (import and developer pages); WebJar includes (echarts, marked, mermaid) only on the pages that need them
- **No inline `style=` on standard UI components** – use the CSS component classes instead; inline styles are only acceptable for truly one-off layout tweaks that are not part of a pattern
- Interactions and form submissions via `fetch()` API
- Vanilla JS only; kept minimal and commented for non-trivial logic (e.g., SSE handling)
- Fragments are independently renderable – they work as both SSE push targets and initial page loads
- WebJar dependencies are managed via the Gradle version catalog (`libs.versions.toml`)
- The visible application name rendered in HTML is **James Platform**
- No business logic in templates – domain decisions belong in the backend, presentation transformations belong in the resource class or `adapter-in-web`
- No literal user-facing text in templates – only i18n message bundle placeholders (see "Internationalization (i18n)" below)

## Internationalization (i18n)

- **Standing rule, no exceptions:** any change to an existing template or any newly added template must never write literal user-facing text into the template. Every piece of text is
  always a placeholder resolved via a Qute message bundle, e.g. `{msg:loginTitle()}` or `{developer:developerDraftLabel()}` – there is no "quick literal string for now" allowed, even
  for a single word or a one-off page; add the key to the appropriate `*Messages` bundle and its `messages/<qualifier>_de.properties` file instead
- Templates must not contain literal user-facing text – every piece of text is a placeholder resolved via a Qute message bundle, e.g. `{msg:loginTitle()}` or `{developer:developerDraftLabel()}`
- Message bundles are split by area, each with its own qualifier/prefix, interface file, and properties file – pick the bundle by where the text is used, not by who is logged in:
  - **Base** (`msg:`) – `AppMessages` / `messages/msg_de.properties`: login, common (`commonCancel`, `commonSave`, …), property types, navigation, `error.html`, profile, and anything shared across areas
  - **Developer** (`developer:`) – `DeveloperMessages` / `messages/developer_de.properties`: everything under `ui/developer/**` plus `DeveloperAppResource`
  - **User** (`user:`) – `UserMessages` / `messages/user_de.properties`: everything under `ui/user/**` (dashboard, app store, app data) plus the backing resource classes
  - **Admin** (`admin:`) – `AdminMessages` / `messages/admin_de.properties`: `ui/admin/**` plus `AdminUserManagementResource`
  - **Monitoring** (`monitoring:`) – `MonitoringMessages` / `messages/monitoring_de.properties`: the technical/ops pages reachable by any authenticated user regardless of role – `health.html`, `logs.html`, `config.html`, `mongodb-viewer.html`, `release-notes.html`
  - A page never mixes prefixes for its own area's keys, but may still reference `msg:` for shared/common keys (e.g. `msg:commonCancel()` inside a developer-area template)
- Message keys are declared as methods on the relevant `*Messages` interface (`adapter-in-web/src/main/kotlin/.../adapter/in/web/i18n/`), annotated `@Message` with no value; each
  interface other than the base `AppMessages` is annotated `@MessageBundle("<qualifier>")` (e.g. `@MessageBundle("developer")`), which also determines its properties file name
  (`messages/<qualifier>_<locale>.properties`)
- Message values live exclusively in the bundle's `messages/<qualifier>_<locale>.properties` file – never put the text inline as the `@Message` annotation value
- **German (`de`) is the default and fallback locale** (`quarkus.default-locale=de` in `application-quarkus`) – the `*_de.properties` files are the **only hand-maintained source of
  truth**; every `*Messages` key must have a German value
- A second locale, **`xx` ("Underscore")**, is generated automatically at build time from the German properties (see "Language switching" below) – never hand-author or edit an
  `*_xx.properties` file; it is a build artifact, not source
- Error codes passed from the backend (e.g. `LoginError`) are still mapped to human-readable text in the resource class, but that text must come from the appropriate `*Messages` bundle, not a hardcoded string
- The application name **James Platform** is a brand name and its text never actually changes between locales, but it is still resolved via `{msg:commonAppName()}` like any other
  text – never hardcoded – so it is included in every page `<title>`, the login heading, the navigation brand and the `<meta name="application-name">` tag
  option (see `adapter-in-web/build.gradle.kts`) – without it, Qute cannot resolve `{name}`-style placeholders via reflection on Kotlin-compiled methods
- Reuse existing keys across pages wherever the text is identical (e.g. `commonCancel`, `commonSave`, `commonDelete`, `developerBreadcrumbDevelopment`, `developerDraftLabel`) instead
  of adding near-duplicate keys
- Hardcoded literal strings inside `<script>` blocks (e.g. `showMessage(false, 'Network error. Please try again.')`) should also be localized: declare a JS variable near the top of
  the page's IIFE from a `{msg:...}` expression (e.g. `var networkErrorMessage = '{msg:commonNetworkError()}';`) and reference that variable instead of the literal string
- `login.html` / `LoginResource` is the reference implementation for the base bundle, and the `ui/developer/**` pages are the reference for a split area bundle; all templates have
  now been migrated to this pattern, so any newly added template or resource-class text must use a `*Messages` bundle from the start rather than a literal string

## Live Updates via SSE

SSE streams deliver named string events (e.g. `refresh-playback-data`) from the backend to the browser. Each page that needs live updates connects to its SSE endpoint using the
`connectSse(url, onMessage)` helper from `sse-utils.js`. On receiving an event, the handler calls `fadeUpdate(elementId, snippetUrl)` to fetch and replace the targeted fragment.

**Available SSE endpoints:**

| Endpoint            | Events                                                                  | Triggers                                                   |
|---------------------|-------------------------------------------------------------------------|------------------------------------------------------------|
| `/dashboard/events` | `refresh-playback-data`, `refresh-playlist-metadata`, `refresh-catalog-data` | Domain processing completes for the logged-in user    |

**Rules for adding new live update fragments:**

1. Add a named event constant to the SSE adapter (e.g. `DashboardSseAdapter` or `HealthSseAdapter`)
2. Implement the port method that triggers the event (outbound port `DashboardRefreshPort` or equivalent)
3. Add a new snippet endpoint in the resource class that returns the HTML fragment
4. Add a `case` in the page's `connectSse` handler to call `fadeUpdate(elementId, snippetUrl)` on the new event
5. The fragment template must be independently renderable (no dependency on page-level context)
## Design Principles

Plain, warm and calm, mobile first (phones from 320 px to desktop).

- Warm paper-like page color (`--bg`) with opaque surfaces (`--surface`) and soft dividers (`--line`); primary actions carry the brand gradient → `.btn-app-primary`
- Destructive actions use `--bad` → `.btn-app-danger`; navigation and non-critical actions → `.btn-app-secondary`
- Cards have a subtle border, no heavy shadow stack
- Monospace or tabular figures (`.num`) for technical values and numbers
- No clutter – whitespace is a design element; no explanatory hint texts
- Empty states are designed (`.empty`), errors are shown as a toast or alert with a clear, user-friendly message

Both a light and a dark theme are implemented. All colors are CSS custom properties in `shell.css` under `:root` (light, default) and `[data-theme="dark"]` – **never hardcode
a hex color in a template**; always reference a variable (e.g. `var(--muted)`) so both themes stay correct automatically.

The app logo is the "Tagesring" (a three-quarter ring on the brand gradient): the inline symbol `#i-logo` in `shell.html`, inline in `login.html`, standalone in
`favicon.svg`; the PNG icons (`favicon-16/32`, `apple-touch-icon`, `icon-192/512`, the ring stays inside the maskable safe zone) are rendered from that SVG.
Icons and the manifest are linked with `?v={assetVersion}`; the icons in `manifest.json` and the notification icon in `sw.js` carry the first 10 hex
chars of the file's SHA-256 (checked by `AppIconTests`), update them when an icon changes.

### Color concept "warm gradient"

- **The gradient is the brand mark, only on surfaces and marks, never on text:** logo, "+" button of the tab bar, primary buttons (`.btn-app-primary`, `.cta`),
  progress rings and bars, done/check marks, the main series of bar charts (`report-renderer.js` reads `--g1`/`--g2`).
- Tokens: `--grad` (light `#a63f1a → #e0a24f`, dark `#c4552a → #e9b25c`) for marks, `--grad-btn` for surfaces carrying text (starts darker in light, lighter in
  dark, so button texts keep WCAG AA), `--grad-ink` for text and glyphs on the gradient (light `#fffdf8`, dark `#2a1206`), `--g1`/`--g2` for SVG
  (`url(#g-brand)` in `shell.html`) and charts.
- **Text and small elements use the fixed accent** (`--accent`, light `#b3471d`, dark `#ee8a5f`): links, active tab, values.
- Background: two soft glows in terracotta and amber (`--glow-a`/`--glow-b`); cards stay opaque. App colors (`--app-*`) stay as they are: they tell Apps apart,
  the gradient stands for James itself.

### Theme switching

- The active theme is controlled by a `data-theme="dark"|"light"` attribute on `<html>`, set by an inline script at the very top of `<head>` in `shell.html` and `login.html`
  (before any stylesheet) to avoid a flash of the wrong theme on page load.
- Default (no stored preference): the OS/browser `prefers-color-scheme` setting.
- Manual override: the "Dunkles Design" switch on the "Mehr" page (`#theme-switch`, wired up in `shell.js`) sets `data-theme` and persists the choice to `localStorage` under
  the `theme` key.

### Language switching

Unlike the theme, the language choice must be known **server-side** before a page is rendered, since text is resolved by Qute message bundles during SSR (not via CSS):

- The active language is a `lang` cookie (`de` or `xx`, default `de`), persisted client-side; there is no server-side/profile persistence.
- `AppTemplateGlobals` (`adapter-in-web/.../adapter/in/web/AppTemplateGlobals.kt`) reads the `lang` cookie once per request via the injected `RoutingContext` and calls
  `TemplateInstance.setLocale(...)` inside the global `addTemplateInstanceInitializer` hook – this is the **single, central** place locale resolution happens; individual resource
  classes and templates never need to handle it themselves.
- The `DE`/`_` button on the "Mehr" page (`#language-toggle`, wired up in `language-utils.js`, monitoring users only) sets the `lang` cookie and reloads the page.
- `<html lang="{currentLanguage}">` reflects the resolved language (also exposed as the `currentLanguage` template global).
- **`xx` ("Underscore") is an artificial test locale**, not a real translation: it is generated automatically at build time (`generatePseudoLocaleMessages` task in
  `adapter-in-web/build.gradle.kts`) from every `messages/<qualifier>_de.properties` file by replacing each letter/digit with `_` while keeping whitespace, punctuation and other
  special characters, and preserving `{param}` placeholders untouched. Its purpose is to make any template text that is **not** routed through a message bundle immediately obvious
  during UI testing (it stays readable German instead of turning into underscores). Because it is generated from the current German properties on every build, it can never drift –
  do not hand-author or commit an `*_xx.properties` file.
- Registered as a supported locale via `quarkus.locales=de,xx` (both `adapter-in-web` and `application-quarkus` `application.properties`).

## User Layout (shell.html)

All pages except the login page include `shell.html`. Rules for these pages:

- No Bootstrap, no icon font: system font, icons as inline SVG (`<svg class="i"><use href="#i-plus"/></svg>`, symbols in `shell.html`) or as
  `<i class="bi bi-...">` (rendered as CSS masks by `shell.css`). echarts only on report pages, marked only on report, documentation and release notes pages.
- No explanatory hint texts; every text comes from a message bundle (new texts of the layout in `ui_de.properties` / `UiMessages`).
- The page background is the page color with two soft, viewport-fixed glows (`body::before`, `--glow-a`/`--glow-b`); cards, sheets and bars stay opaque.
- Every element works in light and dark mode: use the variables of `shell.css` (`--bg`, `--surface`, `--line`, `--text`, `--muted`, `--accent`, ...), never fixed colors.
  App accents use the class `c-<AppColor>` which sets `--app`; the App icon is `{#app-icon icon=... /}` (`<svg class="ai">`, stroked in `--app`).
- Building blocks: `.head` (page title), `.sec` (section label), `.group` + `.li` (list rows), `.cap` (capture row), `.tile`, `.chips`, `.pill`, `.banner`, `.empty`.
- Forms open in the capture sheet: a link with `data-sheet` (plus `data-sheet-title`/`data-sheet-subtitle`) opens its page with `embed=1` in the sheet;
  `JamesShell.openForm(url, title, subtitle)` does the same from script. Embedded form pages call `JamesShell.saved(message)` / `JamesShell.requestDelete(url, id)`.
- Import and developer pages additionally load `workbench.css` in `{#head}`; it holds the wizard, table, filter rule and editor building blocks.
- A page query costs a database round trip each: load what a page needs in batch queries, never per App or per object.
- The login page `login.html` is standalone (no navigation, no session data): it links `shell.css` and uses the `body.login` / `.login-*` classes.

## CSS Component Classes

There is no Bootstrap. `shell.css` holds the layout building blocks (see "User Layout") plus a small set of classes with familiar names that the shared page markup still
uses (`.card`, `.btn`, `.btn-app-primary`/`-secondary`/`-danger`, `.form-control`, `.form-select`, `.form-label`, `.alert-*`, `.badge`, `.table`, `.modal`, `.collapse`,
`.dropdown`, a few spacing/flex utilities, and `<i class="bi bi-...">` icons rendered as CSS masks). `workbench.css` (import and developer pages) adds the wizard, table,
filter rule, diff and editor blocks (e.g. `.app-compare-tabs`, `.app-table`). Use these classes instead of inline styles; only add a class when a pattern repeats.
## Button Placement Rules

These rules apply to all pages and modals:

### Button Colors
- **Save / Publish / positive actions** → brand gradient (`.btn-app-primary`)
- **Delete / Remove / destructive actions** → red tone (`.btn-app-danger`)
- **Cancel / Back / neutral actions** → neutral surface (`.btn-app-secondary`)

### Button Order and Alignment

Left to right order is always: **Cancel/Back → Destructive (red) → Constructive (blue)** — only the roles that are actually present in a given row appear, in that relative order.

- **Two buttons present** → both **right-aligned** together (e.g. Cancel + Save, or Cancel + Delete, or Delete + Publish), in the order above.
- **Three buttons present** (Cancel + Destructive + Constructive) → Cancel is **left-aligned** alone; Destructive and Constructive are grouped **right-aligned** together, destructive first.
- **One button present** → right-aligned, unless it is a list-level action better placed elsewhere on the page (e.g. an "Add" icon button in a section header).

### Implementation Pattern

Two buttons (form bottom row or modal footer), both right-aligned:
```html
<div class="d-flex justify-content-end gap-2 mt-4">
    <a href="..." class="btn btn-app-secondary btn-sm">Cancel</a>
    <button type="submit" class="btn btn-app-primary btn-sm">Save</button>
</div>
```
```html
<div class="modal-footer">
    <button type="button" class="btn btn-app-secondary" data-bs-dismiss="modal">Cancel</button>
    <button type="submit" class="btn btn-app-primary">Save</button>
</div>
```

Three buttons (Cancel + Delete + Save), Cancel left-aligned, Delete+Save grouped right-aligned:
```html
<div class="d-flex justify-content-between mt-4">
    <a href="..." class="btn btn-app-secondary btn-sm">Cancel</a>
    <div class="d-flex gap-2">
        <button type="button" class="btn btn-app-danger btn-sm" ...>Delete</button>
        <button type="submit" class="btn btn-app-primary btn-sm">Save</button>
    </div>
</div>
```
```html
<div class="modal-footer justify-content-between">
    <button type="button" class="btn btn-app-secondary" data-bs-dismiss="modal">Cancel</button>
    <div class="d-flex gap-2">
        <button type="button" class="btn btn-app-danger" ...>Delete</button>
        <button type="submit" class="btn btn-app-primary">Save</button>
    </div>
</div>
```

### Additional Rules
- Action buttons **must not** appear in table row action columns when a dedicated edit view / modal is available
- Opening an edit modal by clicking on a table row (rather than a separate icon button) is preferred when edit is the primary action for that row
- Every action must have visible feedback: button disabled state during requests, success/error banners on completion
- Destructive actions (delete, wipe) require a confirmation modal – never a bare button that acts immediately
- Confirmation modals must clearly state what will be deleted and that the action cannot be undone
- Form validation errors are shown inline, not as page-level alerts
- Navigation state is reflected visually (active nav item highlighted)
- Pagination controls are shown only when there is more than one page
- All tables must be wrapped in `<div class="table-responsive">` so they scroll horizontally on narrow screens

### Responsive Buttons

The primary target device is a small smartphone (e.g. iPhone SE) – screen width is at a premium, so labels must give way to icons before anything else.

- Any button/link that has an icon must hide its text label below the `sm` breakpoint (~576px) and show icon-only, relying on `title`/`aria-label` for accessibility:

```html
<a href="/logout" class="btn btn-sm btn-app-secondary" title="Logout" aria-label="Logout">
    <i class="bi bi-box-arrow-right" aria-hidden="true"></i>
    <span class="d-none d-sm-inline ms-1">Logout</span>
</a>
```

- Use the existing `d-none d-sm-inline` (or `d-sm-inline-block`) utility classes on the label `<span>` – no custom CSS needed.
- `{#btn-icon-*}` tags are already icon-only and need no change.
- Every button affected by this rule must always have a visible icon and a `title`/`aria-label` so icon-only mode stays accessible.
- Apply this pattern when touching a page for other reasons, or when a button's label is causing wrapping/overflow on narrow screens; it does not need to be retrofitted everywhere in one pass.

### Responsive Comparison Panels

A source/target comparison (e.g. raw import data vs. the mapped result) uses `row` + `col-md-6` columns, which already stack on narrow screens by default – but stacking still
forces a long scroll to compare the two sides. Use the `.app-compare-tabs` wrapper instead so it becomes `nav-tabs` below the `md` breakpoint and stays side-by-side
columns at `md` and up:

```html
<div class="app-compare-tabs">
    <ul class="nav nav-tabs d-md-none mb-3" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link active" id="foo-source-tab" data-bs-toggle="tab" data-bs-target="#foo-source-pane" type="button" role="tab" aria-controls="foo-source-pane" aria-selected="true">Source</button>
        </li>
        <li class="nav-item" role="presentation">
            <button class="nav-link" id="foo-target-tab" data-bs-toggle="tab" data-bs-target="#foo-target-pane" type="button" role="tab" aria-controls="foo-target-pane" aria-selected="false">Target</button>
        </li>
    </ul>
    <div class="row g-3">
        <div class="col-md-6 tab-pane active" id="foo-source-pane" role="tabpanel" aria-labelledby="foo-source-tab" tabindex="0">
            <div class="app-section-label small mb-1 d-none d-md-block">Source</div>
            ...
        </div>
        <div class="col-md-6 tab-pane" id="foo-target-pane" role="tabpanel" aria-labelledby="foo-target-tab" tabindex="0">
            <div class="app-section-label small mb-1 d-none d-md-block">Target</div>
            ...
        </div>
    </div>
</div>
```

- The `nav-tabs` are `d-md-none` (mobile-only); the `.app-section-label` heading repeats the same text so it is `d-none d-md-block` (desktop-only) to avoid showing the label twice.
- IDs must be unique per usage – suffix them (e.g. with a loop index) when the pattern repeats inside a `{#for}` loop.
- No extra JS is needed: the small modal/collapse/tab/dropdown stand-in in `shell.js` handles the `data-bs-toggle="tab"` switching; `.app-compare-tabs` CSS in `workbench.css`
  forces both panes visible at `md` and up regardless of which one is `.active`.

## Navigation Concept

Pages below the entry level (the targets of tab bar, rail and sidebar) show a **page head** instead of a breadcrumb trail: a back link `‹ Parent` to the
logical parent page, a context line with the levels above that parent, and the title. Render it with the `{#page-head}` tag (`tags/page-head.html`) and build
its `nav` parameter in the resource with the area's builder (`UserNav`, `ImportNav`, `DeveloperNav` with nested object paths, `TechnicalNav`, e.g. `UserNav.toEntity(...)`), passed as `.data("nav", ...)`:

```html
{#page-head nav=nav title=entity.entityName titleTestid="entity-title" appColor=info.appColor.name actions=true}
    <a href="..." class="x" data-testid="add-data-button" aria-label="...">...</a>
{/page-head}
```

### Page head rules

- **Back = logical parent**, never `history.back()`: a plain `<a href>` that works without JavaScript, in new tabs and after a reload. Pages with several entry
  points (e.g. record forms opened from Mein Tag, a report table or the entity list) still go back to their parent in the hierarchy (record → entity list).
- **Entry-level pages** (Mein Tag, Reports, Mehr, Importe, Entwicklung) have no back link. Pages inside the capture sheet (`embed=1`) render no page head
  (`{#if !embed}`); the sheet has its own close button.
- **Context line** (`PageNav.context`): the levels above the back target, separated by "·", at most three members (more: the first, "…", the last two —
  `PageNav.shorten`). Plain text on phones (no touch targets below 44 px), links from 700 px on. With `appColor`/`appIcon` it carries the App's color and icon.
- **Title**: the `h1`; it is never repeated as the last member of the context line. Optional actions go right of it (`actions=true`), extra content under it (`below=true`).
- **Labels**: data names (App, entity) come from the already loaded models, static labels (Mein Tag, Mehr, App-Store) from `NavLabels` in the request's language.
  The hierarchy lives in the builders, not in the templates; building it must not cost extra database queries.
- **Test ids**: `back-link`, `page-context`, `page-context-link`, `page-title` (or the page's own title test id via `titleTestid`).

Every page except the login page (`login.html`, see "User Layout"), including the monitoring pages (health, configuration, logs, MongoDB viewer, docs) and the error page, includes `shell.html` and shows a page head; there is no breadcrumb trail anywhere. The monitoring pages go back to Technik (`TechnicalNav`), the other documents go back to the arc42 document, the error page back to Mein Tag (admins: Technik). Nested OBJECT fields in record forms show their own path line (`.object-path`, built by `object-property-fields.js`, styled with the context line classes).

Lists use `.group` with `.li` rows, section heads `.sec` (with an optional text action), status labels `.pill`, hints `.banner`. Page-level forms and editors sit
directly on the page (no enclosing card).

### Depth map

| User role | Root | Level 1 | Level 2 | Level 3 | Level 4 |
|---|---|---|---|---|---|
| User | `/ui/user/dashboard` (Mein Tag), `/ui/user/more` (Mehr) | App detail, customize Mein Tag; App Store, profile, notifications | entity list, report, color and icon; App Store detail | record new / edit | – |
| Developer | `/ui/developer/dashboard` | App overview | Version editor | Entity / Report editor / Publish | Add / Edit Property |
| Admin | `/ui/technical` (Technik, start page) | Users | – | – | – |

## Table Pattern

All data tables must follow this structure. See also the CSS classes table above for `.app-table`.

```html
<div class="table-responsive">
    <table class="table table-sm mb-0 app-table" data-testid="...">
        <thead>
            <tr>
                <th>Column A</th>
                <th>Column B</th>
                <th class="text-end">Actions</th>
            </tr>
        </thead>
        <tbody>
            {#for item in items}
            <tr data-testid="...">
                <td data-testid="...">{item.fieldA}</td>
                <td data-testid="...">{item.fieldB}</td>
                <td class="text-end">
                    {#btn-icon-edit testId="edit-button" title="Edit" extraClass="" bsTarget="#editModal" /}
                    {#btn-icon-delete testId="delete-button" title="Delete" extraClass="ms-1" bsTarget="#confirmDeleteModal" entityId=item.id propertyId="" reportId="" username="" action="" /}
                </td>
            </tr>
            {/for}
        </tbody>
    </table>
</div>
```

### Table rules

- Always use `<div class="table-responsive">` as the outer wrapper.
- Always add `app-table` alongside the `table` and `table-sm` classes.
- Add `mb-0` when the table is the last element inside a card; use `mb-3` when followed by additional content.
- Use `table-striped` for long read-only tables (e.g. health, config); omit it for interactive tables.
- The **Actions** column header must be `class="text-end"` and each actions cell must be `class="text-end"`.
- Use the standard icon-button tags (`{#btn-icon-edit}`, `{#btn-icon-key}`, `{#btn-icon-delete}`) for row actions – do not inline raw `<button>` elements with icons.
- Use `{#btn-icon-key}` instead of `{#btn-icon-edit}` for actions that only change a password/secret, so it isn't mistaken for editing the whole entity.
- Add `ms-1` via `extraClass` on every icon button after the first to maintain consistent spacing.
- Clickable rows (where clicking the row navigates or opens a modal) use class `app-clickable-row` and a `data-href` attribute; the JS handler is applied in the page `<script>` block.

### Wide / Interactive Tables (card layout below `md`)

For tables with many columns of form controls (e.g. the import filter rule table), `table-responsive` alone still forces horizontal scrolling on narrow screens. Give the
`<table>` a dedicated class (e.g. `filter-rules-table`) and add a matching `@media (max-width: 767.98px)` block in `workbench.css` that turns each `<tr>` into a bordered card and
each `<td>` into a stacked field, labelled via a `data-label` attribute that mirrors the column's `<th>` text:

```html
<table class="table table-sm mb-0 app-table filter-rules-table" data-testid="...">
    <thead>
        <tr><th>Field</th>...</tr>
    </thead>
    <tbody>
        <tr class="filter-rule-row" data-testid="...">
            <td data-label="Field">...</td>
            ...
        </tr>
    </tbody>
</table>
```

This keeps the DOM structure (and any JS that queries cells by class within a row) unchanged – only the CSS `display` changes below `md`. Add `data-label` to every generated
row template used by JS to clone new rows, too, not just the server-rendered rows.

## Modals vs. Navigation

Modals are appropriate for **flat, single-level** interactions: a short create/edit form, a confirmation dialog, a password change. They become a poor fit once content can nest
(an entity property of type `OBJECT` containing a property list, which itself contains an `OBJECT` property, ...) – stacking modals or growing one modal to host arbitrary depth
breaks usability and breaks the page hierarchy described in "Navigation Concept".

- **Prefer pages with their own route** (dedicated route per level, see "Navigation Concept") over modals whenever the content being edited can contain further nested levels of
  the same kind – this is what keeps deeply nested entity/property structures navigable instead of needing to be crammed into one dialog.
- **Modals remain the right tool** for actions that are inherently one level deep and self-contained: confirmation dialogs, simple create/rename forms, password/secret changes.
- When introducing a new editable structure, decide up front whether it can ever nest. If it can, design it as a navigable page from the start rather than a modal that gets
  awkwardly extended later.
- Example: the entity/version editor's property editor (`editPropertyModal`) and publish flow (`publishVersionModal`) were converted from modals into standalone breadcrumb-navigated
  pages (`edit-property.html`, `publish-version.html`) once property editing grew complex enough (constraints, defaults, smart defaults, value proposals) to no longer fit a flat
  modal. Use this as the reference pattern when a modal outgrows the "flat, single-level" criterion above.
- `edit-property.html` is also the reference pattern for **merging a "define structure" concern into the same page as the parent item's editor** instead of giving it its own
  browsing flow: an `OBJECT` property's nested properties are managed in a "Nested Properties" section embedded directly in that property's own `edit-property.html` page, and
  descending into a nested `OBJECT` property opens that property's `edit-property.html` again (one level deeper, addressed via the `path` query parameter). This keeps add/edit and
  nested-structure definition for every property type in a single recursive view instead of splitting them across a property editor and a separate structure-browsing page.

## Modal Pattern

All modals must follow this structure.

### Basic edit / create modal

```html
<div class="modal fade" id="editFooModal" tabindex="-1" aria-labelledby="editFooModalLabel" aria-hidden="true">
    <div class="modal-dialog">
        <div class="modal-content app-modal-content">
            <div class="modal-header">
                <h5 class="modal-title" id="editFooModalLabel">Edit Foo</h5>
                <button type="button" class="btn-close btn-close-white" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <form id="editFooForm">
                <div class="modal-body">
                    <div class="mb-3">
                        <label for="fooName" class="form-label">Name <span class="text-danger">*</span></label>
                        <input type="text" class="form-control app-form-control" id="fooName" name="name" required autocomplete="off" data-testid="foo-name-input">
                    </div>
                </div>
                <div class="modal-footer">
                    <button type="button" class="btn btn-app-secondary" data-bs-dismiss="modal">Cancel</button>
                    <button type="submit" class="btn btn-app-primary" data-testid="foo-submit-button">Save</button>
                </div>
            </form>
        </div>
    </div>
</div>
```

### Confirmation (destructive action) modal

When a destructive action button exists alongside Cancel/OK:

```html
<div class="modal fade" id="confirmDeleteModal" tabindex="-1" aria-labelledby="confirmDeleteModalLabel" aria-hidden="true">
    <div class="modal-dialog">
        <div class="modal-content app-modal-content">
            <div class="modal-header">
                <h5 class="modal-title" id="confirmDeleteModalLabel">Delete Foo</h5>
                <button type="button" class="btn-close btn-close-white" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <p>Are you sure you want to delete <strong id="deleteFooName" data-testid="delete-foo-name"></strong>? This action cannot be undone.</p>
            </div>
            <div class="modal-footer">
                <button type="button" class="btn btn-app-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="btn btn-app-danger" id="confirmDeleteBtn" data-testid="confirm-delete-button">Delete</button>
            </div>
        </div>
    </div>
</div>
```

### Modal rules

- Always use `app-modal-content` on `<div class="modal-content">`.
- Always use `btn-close-white` on the close button so it is visible on dark backgrounds.
- Forms inside modals must be reset and submit buttons re-enabled in the `hidden.bs.modal` event handler.
- Pre-fill modal fields from the trigger button's `data-*` attributes in the `show.bs.modal` event handler.
- When the modal footer contains Cancel, a destructive button, and a positive button (three buttons), use `justify-content-between` on the footer so Cancel sits alone on the left and the destructive + positive buttons are grouped on the right (see Button Placement Rules).
- When the modal footer has only two buttons (e.g. Cancel + Delete, or Cancel + Save), right-align them together using the default `modal-footer` layout.
- Use `autocomplete="off"` on text inputs inside modals (and on search/filter fields) to prevent the browser from suggesting values that belong to other users or contexts. Use `autocomplete="new-password"` for password inputs in create/change-password flows.

### Pre-filling a modal from trigger data attributes

```js
var fooModalEl = document.getElementById('editFooModal');
fooModalEl.addEventListener('show.bs.modal', function (event) {
    var btn = event.relatedTarget;
    document.getElementById('fooName').value = btn ? btn.getAttribute('data-foo-name') || '' : '';
});
fooModalEl.addEventListener('hidden.bs.modal', function () {
    document.getElementById('editFooForm').reset();
    document.getElementById('editFooForm').querySelector('[type="submit"]').disabled = false;
});
```

## Standard Qute Tags

All reusable HTML fragments are stored in `templates/tags/` and invoked with the `{#tag-name param=value /}` Qute syntax. **Always prefer these tags over inlining raw HTML** to avoid duplicate code.

| Tag | Purpose |
|---|---|
| `{#page-head nav=nav title=... /}` | Page head of `shell.html` pages: back link, context line, title (see "Navigation Concept") |
| `{#btn-icon-add testId="..." bsTarget="..." entityId=... extraClass="..." /}` | Secondary icon button that opens an "add" modal |
| `{#btn-icon-edit testId="..." title="..." bsTarget="..." username=... extraClass="..." /}` | Secondary icon button that opens an "edit" modal |
| `{#btn-icon-key testId="..." title="..." bsTarget="..." username=... extraClass="..." /}` | Secondary icon button (key icon) that opens a "set password" modal |
| `{#btn-icon-delete testId="..." title="..." bsTarget="..." action="..." entityId=... propertyId=... reportId=... username=... extraClass="..." /}` | Danger icon button for delete/remove actions |
| `{#btn-icon-publish testId="..." bsTarget="..." extraClass="..." /}` | Primary icon button that opens a "publish" modal |
| `{#status-icon condition=... size="16" /}` | Green check or red cross icon |
| `{#diff-section section=... sectionTestId="..." /}` | Diff card with added/removed/modified badge and line-level diff |

### Usage examples

```html
{! Add button that opens #addPropertyModal, tagged with the current entity ID !}
{#btn-icon-add testId="open-add-property-modal-button" bsTarget="#addPropertyModal" entityId=selectedEntity.id extraClass="ms-auto" /}

{! Edit button in a table actions column !}
{#btn-icon-edit testId="edit-item-button" title="Edit" bsTarget="#editItemModal" username="" extraClass="" /}

{! Delete button with spacing from the preceding edit button !}
{#btn-icon-delete testId="delete-item-button" title="Delete" bsTarget="" action="delete-item" entityId=item.id propertyId="" reportId="" username="" extraClass="ms-1" /}

{! Boolean status icon (16 × 16) !}
{#status-icon condition=item.active size="16" /}
```

### When to add a new tag

Create a new tag in `templates/tags/` when:
- The same HTML fragment (including its inner structure) is used in **two or more** templates.
- The fragment is self-contained and does not depend on page-level context (only its explicit parameters).

## Shared JavaScript Utilities

`shell.html` loads `shell.js`, `sw-register.js` and `notification-badge.js` on every page. The utilities below are loaded only by the pages that need them, in `{#scripts}`:

| File | Loaded by |
|---|---|
| `/META-INF/resources/sse-utils.js` | `health.html` (live updates) |
| `/META-INF/resources/language-utils.js` | `ui/user/more.html` (monitoring users only) |

### `sse-utils.js`

| Function | Signature | Description |
|---|---|---|
| `fadeUpdate` | `(elementId, url, callback?)` | Fades the element with `elementId` to opacity 0, fetches `url`, replaces the element's `innerHTML`, then fades it back to opacity 1. |
| `connectSse` | `(url, onMessage, onOpen?)` | Opens an `EventSource` to `url` and calls `onMessage` for each server-sent event. Reconnects automatically every 60 seconds if the connection drops. |
| `formatCountdown` | `(ms)` | Formats a duration in milliseconds as `HH:MM:SS`. Returns `'now'` for zero or negative values. |
| `formatBlockedUntil` | `(epochMs)` | Formats an epoch timestamp as `HH:MM` (or `DD.MM.YYYY HH:MM` when more than 24 hours in the future). |

### `language-utils.js`

| Function | Signature | Description |
|---|---|---|
| `initLanguageToggle` | `()` | Wires up the `#language-toggle` button (click to flip the `lang` cookie between `de` and `xx`, then reload the page so SSR re-renders in the new locale). Called automatically on `DOMContentLoaded`. |

### When to use which utility

- Use `connectSse` + `fadeUpdate` for any page that needs live push updates from the backend.
- Form submissions and actions use `fetch()` directly (see "Form Submissions and Action Results"); feedback goes to the shell toast (`JamesShell.toast`) or the page message element.

## Property Units Form Pattern

`LONG`/`DOUBLE` properties can carry a `PropertyUnit` (family `TIME`/`DISTANCE`, a fixed `storageGranularity`, and a
`defaultGranularity` used to pre-fill data entry). This spans two distinct surfaces, both following existing patterns:

**Developer property editor** (`edit-property.html`): a `unitSection` block follows the same show/hide convention as
`constraintGroup*`/`defaultGroup*` (see "Standard Qute Tags"/the `applyConstraintVisibility` JS), toggled via a
`UNIT_SUPPORTED_TYPES = ['LONG', 'DOUBLE']` list. It holds three selects (family, storage granularity, default
granularity) and is saved via its own `POST .../properties/{id}/unit` mutation endpoint, submitted in the same
sequential `apiPost()` chain as `target-entity`/`list-item-type`. The storage granularity select is disabled once the
property already has a unit configured (`hadUnitStorageGranularity`, read from the `data-unit-storage-granularity`
initial-data attribute) - there is no migration mechanism for already-stored raw values if it changed later (see ADR
0016), so the UI locks it rather than allowing a silent reinterpretation. It stays editable while a unit is first
being added, including to a property that already exists.

**User data entry** (`app-data-new.html`/`app-data-edit.html`, and nested OBJECT properties via
`object-property-fields.js`): a `.unit-value-field` widget renders a number input + granularity `<select>`, plus a
text-mode toggle (placeholder text from `unitFormatHint(family)`, e.g. `"15km 400m"`). A single hidden
`<input name="prop_{id}">` inside the widget is the actual form-submission value and the source of truth for both
modes: it always holds text the server's `parseUnitValue` already accepts (a bare number, or unit-suffixed text like
`"15km 400m"`), so dropdown mode just composes `"<value><granularity symbol>"` into it and text mode copies its raw
input verbatim - no separate submission protocol is needed. The visible number+dropdown/text controls are a *view*
onto that hidden value and must be explicitly resynced (`resyncUnitFields(root)`) whenever something else sets the
hidden value directly, e.g. `app-data-new.html`'s Multi/Snapshot mode replaying defaults or a captured snapshot.

Both surfaces are backed by the shared, conditionally-included `/unit-value-fields.js` (loaded next to
`object-property-fields.js` wherever unit fields might render). It mirrors domain-api's `PropertyUnit.kt` granularity
catalog (symbols + conversion factors) and `UnitFormat.kt`'s `parseUnitValue`/`formatUnitValue` client-side, purely
for immediate UX (recomputing the displayed value when the granularity dropdown changes, converting between dropdown
and text mode). This client-side copy is a convenience layer only - the server always re-parses and re-validates the
submitted raw text - but it must be kept manually in sync with `UnitFormat.kt` whenever that file's rules change.

## Error Code Mapping

The backend passes domain error codes to the frontend as URL query parameters (e.g. `/?error=AUTH-001`). The frontend is responsible for mapping these stable codes to user-facing
messages.

**Display pattern:**

- Read the `error` query parameter on the login page template.
- Map the code to a human-readable message via `AppMessages` (mapping lives in `LoginResource`, see "Internationalization (i18n)" above).
- Display the message as an alert (`.alert-danger`) at the top of the login form.
- Do **not** expose the raw error code to the user.

> **Note:** This query-parameter pattern applies **only to the login page**, where a browser-level redirect is required after form POST. All other form submissions and actions must
> use the AJAX + JSON pattern described below.

## Form Submissions and Action Results

All form submissions (except login) must use the AJAX + JSON pattern. **Do not** redirect with `?error=` query parameters for non-login forms.

**Backend:**

- The endpoint returns `Response.ok(ApiResult(ok, message, redirectUrl?))` as `application/json`.
- `ok: Boolean` indicates success or failure.
- `message: String` contains a human-readable message (always present).
- `redirectUrl: String?` (optional) contains the URL to navigate to on success.
- Error codes are mapped to human-readable messages in the resource class before returning to the frontend.

**Frontend JS pattern:**

```js
form.addEventListener('submit', async function (e) {
    e.preventDefault();
    var submitBtn = form.querySelector('[type="submit"]');
    submitBtn.disabled = true;
    try {
        var response = await fetch(url, {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
            body: new URLSearchParams(new FormData(this)).toString()
        });
        var result = await response.json();
        if (result.ok && result.redirectUrl) {
            window.location.href = result.redirectUrl;
        } else {
            // hide modal if applicable, reset form
            showMessage(result.ok, result.message);
        }
    } catch (e) {
        showMessage(false, 'Network error. Please try again.');
    } finally {
        submitBtn.disabled = false;
    }
});
```

**`showMessage` pattern** (define once per page, reuse for all actions):

```js
var messagePanel = document.getElementById('page-message');
var messageTimer = null;

function showMessage(ok, message) {
    if (messageTimer) { clearTimeout(messageTimer); }
    messagePanel.className = 'alert alert-dismissible mb-4 ' + (ok ? 'alert-success' : 'alert-danger');
    messagePanel.setAttribute('data-testid', ok ? 'success-message' : 'error-message');
    messagePanel.innerHTML = message
        + '<button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>';
    messageTimer = setTimeout(function () {
        messagePanel.className = 'd-none mb-4';
        messagePanel.removeAttribute('data-testid');
    }, 5000);
}
```

The message panel element must be present in the page HTML (hidden by default with `d-none`):

```html
<div id="page-message" class="d-none mb-4" role="alert"></div>
```

## Quality Standards

- **Mobile-first / smartphone-ready** – the primary target device is a smartphone; all pages must be usable on narrow screens
- No blocking resources; critical CSS inline where needed
- Accessibility: semantic HTML, aria-labels where interactive controls lack visible text labels
- Page load must not flash unstyled content – layout template is the single source of truth for global styles and scripts
- **No dark text on unclear backgrounds** – always use defined CSS color variables (`--text`, `--muted`, ...) so text stays readable in light and dark mode; never use undefined custom properties or hard-coded color values outside of `shell.css` / `workbench.css`
