# 0030 - Personal Dashboard "Mein Tag"

## Status

Accepted

## Context

The start page of the mobile redesign answers "what do I have to capture today, and how am I doing" across all of a User's Apps. App reports
deliberately read only their own installation (see [arc42 "Reports"](../arc42/arc42.md#reports), scope boundary), and Apps know nothing about
each other. The roadmap of the report toolkit planned step 8 for this: definitions owned by the *User* that may read the User's installations
directly. It left open questions: how such a definition addresses an installation and its Entities, where it is edited and validated, and what
happens when an App changes its structure. The page is opened many times a day on a phone, so it has to load with a small, fixed number of
database round trips (each costs 25-140 ms) and must not execute every report of every App on each visit.

## Decision

**One personal dashboard per User, "Mein Tag", is the start page** (`/ui/user/dashboard`). It belongs to the User (`app_personal_dashboard`,
keyed by username, deleted with the User) and is the only place that combines several Apps. Its first building blocks:

* **Regelmäßig erfassen** (`RegularCapture`): an installation id, an Entity id and a rhythm - daily, weekdays, weekly or n times per week. The
  status is a gap check over the objects of the last two weeks: the day an object counts for is its first top-level DATE/DATETIME property, else its
  creation day; periods before the entry was added (or its rhythm changed) are never missing. States: done, open, or missing (earliest missed day
  or week). Capturing opens the regular create form in the capture sheet.
* **Angeheftete Kennzahlen** (`PinnedStat`): a reference to a stat panel of an App report (installation id, report id, panel title), pinned with
  "In Mein Tag anheften" on the report page. The value is the App report's own result - the dashboard computes nothing itself.
* **Hinweise aus Reports**: the findings of the checks of all reports with checks of all installations, most severe first.

**Addressing and structural changes:** building blocks address installations and Entities by id, reports by id and panels by title. On every
view only entries whose installation, Entity, report and panel still exist are shown; customizing lists and removes the rest. No separate
validation step is needed because the dashboard has no own queries yet - it reuses App results and App Entities.

**Editing:** "Mein Tag anpassen" (`/ui/user/dashboard/customize`) adds, re-schedules and removes captures and removes pins with plain form posts;
pins are added on the report page. Every installation referenced must belong to the User.

**Fixed number of queries and cached report results:** a view loads the installed Apps (four queries), the dashboard, the objects of the regularly
captured Entities created in the last 15 days (one indexed query over `installedAppId, entityType, createdAt`) and a **data stamp** per installation
whose reports it needs (count and latest change of its objects, one aggregation over the index `installedAppId, lastChangedAt`). Report results with
default variables are cached per installation and report and stay valid while version, data stamp, day and definition are unchanged; any create,
edit, import, migration or delete changes the stamp, so there is no invalidation code at the many write paths and it works with several instances.
The App report page uses the same cache.

## Consequences

* The start page shows all Apps at a glance with a bounded cost; after a capture only the reports of the changed installation are recomputed.
* App reports keep their scope boundary; the cross-App view is the User's, not an App interface.
* Dashboard-owned queries (e.g. the Journal cross checks against runs and bike rides) are not part of this first step. They will need a
  validation against the referenced installations (failing visibly when an App removes a used property) and are a follow-up of #755.
* The cache lives in memory per instance and is lost on restart; the first view after a restart computes the needed reports once.
