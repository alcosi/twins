# API/DTO Changes Flow: BE change → JIRA UI elements → FE handoff

**Status:** Accepted
**Date:** 2026-12-09

Workflow that follows any backend change affecting the REST contract visible to the frontend.
Pure internal refactorings (no contract change) skip this flow. Can be entered directly or from
[entity_changes_flow.md](entity_changes_flow.md) when an entity change propagated up to the DTO level.

Related documents:

- [ui_element_design_system.md](../conventions/ui_element_design_system.md) — how the UI is modelled in JIRA (`TWINFACES` project)
- [api_create_flow.md](api_create_flow.md) — step-by-step creation of the BE API endpoints/DTOs
- [twinfaces_core_architecture.md](../architecture/twinfaces_core_architecture.md) — face components served to the FE
- [entity_changes_flow.md](entity_changes_flow.md) — upstream flow for entity-level changes

---

## 1. Trigger

The flow activates when the task adds or modifies anything the frontend consumes:

- REST endpoints (new, removed, changed URL / method / permission)
- DTO fields (added / removed / renamed / retyped), new show modes
- Face configs served to the FE (new component configs, changed resolution rules)

## 2. Flow

### Step 1 — BE implementation

Complete the backend work first, following the conventions (routing: [README.md](../README.md)).
The delivery flow starts only after the BE part is done.

### Step 2 — Offer JIRA UI elements

After the BE work is complete, the agent **must offer** to create/update UI elements in the
`TWINFACES` JIRA project. Nothing is created without an explicit user go-ahead.

### Step 3 — Present the change list, confirm per element

On confirmation, output a structured list of all proposed JIRA changes **before** touching JIRA:

- **Create** — each new UI element: type (parent Epic), proposed summary, target container(s),
  link type (`UI element` = composition, `UI pointer` = navigation), backend binding
  (API endpoint, permission).
- **Update** — existing elements whose description changes (e.g. a container's parts table when
  a new part is linked into it).
- **Link** — new links between existing elements.

Then each element is described and confirmed **individually** before creation
(see [ui_element_design_system.md](../conventions/ui_element_design_system.md)). After editing an existing
issue, post a short changelog comment on it.

### Step 4 — Offer the FE handoff file

After JIRA is settled (or declined), the agent **must offer** to write an FE implementation
handoff file for the FE developer.

**Location:** `ai/handoff/<JIRA-KEY>-handoff.md` — the ticket of the BE change
(e.g. `ai/handoff/TWINS-956-handoff.md`). Add a row for it to `ai/README.md`.

**Content rules:**

- Describe **concrete API calls and JSON fields** — never DTO inheritance chains
  (the FE sees Swagger schemas, not Java class hierarchies).
- Include: endpoints (method + URL), request/response field tables or examples, show-mode
  parameters and their defaults, permissions, migration notes (old → new), open questions.
- Reference the JIRA issue keys of the UI elements from step 3.

## 3. Agent checklist

1. BE work finished and follows the conventions.
2. JIRA UI elements **offered** explicitly (a question, not silent creation).
3. Full create/update/link list presented; each element confirmed individually.
4. Changelog comments posted on edited JIRA issues.
5. FE handoff file **offered**; on confirmation written to `ai/handoff/`.
6. Handoff describes API calls + fields (no DTO inheritance) and links the JIRA issues.
