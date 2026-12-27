# AI Working Area — Index

Documents of the branches in progress. Finished branches are in the [archive](archive/README.md) (71 documents).

## Rules

- **Name:** `<JIRA-KEY>-plan.md` in `plans/`, `<JIRA-KEY>-review.md` in `review/`, `<JIRA-KEY>-handoff.md` in
  `handoff/` (e.g. `TWINS-980-handoff.md`). A repeated document of the same ticket has a number
  (`TWINS-961-handoff-2.md`). `./gradlew checkDocLinks` reports a name that does not match; the task is not part of `build`.
- **Index:** add a row here for every new document. `checkDocLinks` warns about documents missing from this index.
- **Lifecycle:** when the branch is finished (merged), move its documents to `archive/` and their rows to
  `archive/README.md`. Nothing is deleted — only a superseded version of a document is.
- **Archive:** do not open or search it by default. Go there only to understand the reason of an older
  change, and start from the row in `archive/README.md`.
- **Reading:** the row is usually enough (status as stated in the document, not re-verified against the code);
  open the document only when it is not. `~` in Date marks the file date where the document states none.

## Plans (`ai/plans/`)

| Document | Size | Date | Ticket | Area | Status |
|---|---|---|---|---|---|
| `TWINS-854-plan.md` | 73 KB | 2026-06-17 | TWINS-854 | Glossary as Twins | Design doc, 'Draft'; format reference for the glossary bootstrap — 15 linked entity pages still unwritten |
| `LVL-8862-plan.md` | 17 KB | 2026-12-23 | LVL-8862 | Timesheet widget WT012 over the worklog API | Draft, discussion stage — model locked; scope delivery (`narrow` vs `params`) and 4 more decisions open; no TWINS ticket yet |

## Handoffs (`ai/handoff/`)

| Document | Size | Date | Ticket | Area | Status |
|---|---|---|---|---|---|
| `TWINS-956-handoff.md` | 18 KB | 2026-12-11 | TWINS-956 | FE migration: count / group API split | FE migration guide for the count / group API split; active until FE confirms the migration |
| `TWINS-961-handoff-2.md` | 7 KB | 2026-12-18 | TWINS-961 | FE migration: BC001 merged into the NB001 navbar | FE migration guide: BC001 merged into NB001; active until FE confirms the migration (the first handoff of TWINS-961 is archived) |
| `TWINS-980-handoff.md` | 9 KB | 2026-12-21 | TWINS-980 | Twin search by link-typed field (FieldTyperLink 1310) | Active: branch TWINS-980 in progress; implementation status as stated |
| `TWINS-983-handoff.md` | 7 KB | 2026-12-22 | TWINS-983 | Documentation for AI agents: what is on `main`, staged fix, open decisions, next steps | Handoff for a fresh session — start here |
| `TWINS-981-handoff.md` | 5 KB | 2026-12-24 | TWINS-981 | FE migration: face config contract (schema renames FaceConfig*, params, fields, icons) | FE migration guide: face config DTOs renamed to FaceConfig*, show-params dropped, admin fields removed; active until FE confirms the migration |

## Reviews (`ai/review/`)

| Document | Size | Date | Ticket | Area | Status |
|---|---|---|---|---|---|
| `TWINS-983-review.md` | 7 KB | 2026-12-22 | TWINS-983 | Review of the `checkDocLinks` gate task | MERGE WITH MUST-FIXES, already on `main` — fix forward; must-fix 1 resolved, 2–4 open; owner decisions listed inside |
