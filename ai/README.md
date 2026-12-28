# AI Working Area — Index

Documents of the branches in progress. Finished branches are in the [archive](archive/README.md) (65 documents).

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
| `TWINS-992-plan.md` | 12 KB | 2026-12-27 | TWINS-992 | Base fields under per-field EDIT rules | Plan, all owner decisions taken (§2); execution not started; §11 = small defaults to veto at review |

## Handoffs (`ai/handoff/`)

| Document | Size | Date | Ticket | Area | Status |
|---|---|---|---|---|---|
| `TWINS-956-handoff.md` | 18 KB | 2026-12-11 | TWINS-956 | FE migration: count / group API split | FE migration guide for the count / group API split; active until FE confirms the migration |
| `TWINS-961-handoff-2.md` | 7 KB | 2026-12-18 | TWINS-961 | FE migration: BC001 merged into the NB001 navbar | FE migration guide: BC001 merged into NB001; active until FE confirms the migration (the first handoff of TWINS-961 is archived) |
| `TWINS-980-handoff.md` | 9 KB | 2026-12-21 | TWINS-980 | Twin search by link-typed field (FieldTyperLink 1310) | Active: branch TWINS-980 in progress; implementation status as stated |
| `TWINS-981-handoff.md` | 5 KB | 2026-12-24 | TWINS-981 | FE migration: face config contract (schema renames FaceConfig*, params, fields, icons) | FE migration guide: face config DTOs renamed to FaceConfig*, show-params dropped, admin fields removed; active until FE confirms the migration |
| `TWINS-988-fe-handoff.md` | 7 KB | 2026-12-27 | TWINS-988, 991 | FE: WT012 worklog widget + the *SearchId ↔ *SearchParams convention | FE migration guide: new WT012 widget (rows, add-entry form), search context now travels as *SearchParams on every widget (WT008/006/TC001/WT010), WT001 `contextId` → `searchContextId` (breaking); active until FE confirms the migration |

## Reviews (`ai/review/`)

None at the moment: no branch in progress has been reviewed yet.
