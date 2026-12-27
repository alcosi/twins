# Face Widget and Form Configuration Flow

How a domain screen is assembled from TwinFaces configuration: the page, the table widget, the detail form, and the create and filter forms. The runtime model of faces is described in [twinfaces_core_architecture.md](../architecture/twinfaces_core_architecture.md). This flow is the configuration sequence that uses that model.

Related documents:

- [twinfaces_core_architecture.md](../architecture/twinfaces_core_architecture.md) — face registry, variants, pointed configs, component inventory
- [configured_search_architecture.md](../architecture/configured_search_architecture.md) — configured searches referenced by widgets and filter fields
- [api_counting_architecture.md](../architecture/api_counting_architecture.md) — group dimensions used by table grouping
- [glossary/entities/twin-class-field.md](../glossary/entities/twin-class-field.md) — field metadata that every column and form field points to
- [glossary/entities/i18n.md](../glossary/entities/i18n.md) — labels stored as translation keys
- [ui_element_design_system.md](../conventions/ui_element_design_system.md) — UI elements in JIRA, when the screen itself is being designed

---

## 1. What is configured

A face is a domain-owned configuration handle. The frontend renders a fixed component; the backend supplies the content of that component.

| Surface | Component | Config tables | What the configuration decides |
|---|---|---|---|
| Page | `PG001` | `face_pg001`, `face_pg001_widget` | Which widget faces are placed on the page |
| Page | `PG002` | `face_pg002`, `face_pg002_tab`, `face_pg002_widget` | Which widget faces are placed on which tab |
| Table | `WT001` | `face_wt001`, `face_wt001_column`, `face_wt001_grouping`, `face_wt001_filter_form`, `face_wt001_filter_form_field`, `face_wt001_create_form`, `face_wt001_create_form_field` | Twin class, search, target twin, columns, grouping, filter forms, create forms |
| Detail form | `WT011` | `face_wt011`, `face_wt011_column`, `face_wt011_section`, `face_wt011_row`, `face_wt011_field` | Layout of the pointed twin |
| Other widgets | `WT002`–`WT010` | see the component inventory | Buttons, messages, attachments, transitions, and similar chrome |

Configuration is data. A column, a form field, or a filter field points at a twin class field by id. The class field defines the key, the type, and whether the value can be edited. The face row defines order, visibility, and the label shown on that surface.

Child rows carry `active`. A new row is written with `active = true`. An inactive row stays in the database and is omitted from the face response.

Child rows, page slots, and the widget config itself are variants. `twin_pointer_validator_rule_id` selects the row for the current twin. A null rule matches every twin. A row with a rule appears in the face response only when that rule is valid for the `twinId` of the request.

## 2. Read the current configuration first

Before adding or changing a surface, collect the facts the configuration depends on:

1. The page face and the slot that places the widget. On `PG001` the slot is a `face_pg001_widget` row with `widget_face_id`. On `PG002` the slot belongs to a tab (`face_pg002_tab`, then `face_pg002_widget`). A table that has no slot on the page is unreachable from that screen.
2. The twin class of the widget, including inherited fields. Base fields belong to the ancestor class and are available on every twin.
3. The table search, the widget target pointer, and the search context. Together they decide which twins the table lists. A column does not widen that set.
4. The detail form of the same class, when one exists. It shows which fields the product already treats as part of the twin.
5. Whether the class is abstract. A table may list an abstract class. A create form has to target a concrete class.
6. Whether the class requires a head twin (`headTwinClassId` is set). Creation then needs `headTwinId`, separately from the field values.
7. Existing columns, filters, groupings, create forms, and the validator rule of each row. A new row is added to this set. A row whose rule does not match the current twin stays out of the response.

A referenced face, class, field, search, or pointer that is missing is a failed configuration. The script stops instead of inserting a partial screen.

## 3. Table widget

The table row `face_wt001` names the twin class (`twin_class_id`) and the search (`twin_search_id`). `target_twin_pointer_id` resolves the twin the widget shows data for. A null pointer means the twin the user is currently viewing.

The frontend loads rows with `POST /private/twin/search/{searchId}/v1` and passes the widget's `searchParams` map from the face response as `params` as is. When the widget has `search_context_id`, the map carries the named values the context collected from the current twin; without a context the response carries no `searchParams` and the FE sends no params. The search, the pointed twin, and the search context together select the initial set. (The `*_search_context_id` column exists next to every face config search reference, WT001 included — `FaceSearchContextService` collects the values.)

### Columns

Each column is a `face_wt001_column` row and points at one twin class field.

- `order` is the position in the table.
- `visibility` decides whether the column is visible before the user changes the column set: `SHOW`, `HIDE`, or `PIN` — pinned, i.e. shown and staying visible to the client during horizontal scrolling.
- `label_i18n_id` overrides the field name. A null label uses the name of the twin class field.

The first column is the identifier the user reads in the row, when the screen needs one. Later columns follow the reading order of the table. A field may be a column without being a filter or a grouping.

### Grouping

Grouping is a separate list, `face_wt001_grouping`. A field is added there only when the table must group by it, and only when its storage returns a group expression. `/group` rejects a field whose storage returns none.

Base `name`, `description`, `externalId`, `createdAt`, `id`, alias, and `sortOrder` return none. Attachments, calculated fields, non-indexed text, i18n, spirit, twin-class lists, space-role users, and dependent fields return none. A timestamp class field returns a group expression, and `/group` accepts it. A date whose values are almost unique still makes a weak grouping. Indexed text, decimal, boolean, user, data list, link, tags, and markers return a group expression. A column stays a column until a grouping row names the same field.

Each grouping row has `order`, an optional `label_i18n_id`, and `by_default`. `by_default` pre-applies that grouping when the widget loads.

### Filters

A root filter form is a `face_wt001_filter_form` row with a null `chain_face_wt001_filter_form_field_id`. Its fields are `face_wt001_filter_form_field` rows of the widget class. A widget may have more than one root form. Each form has `order` and an optional `label_i18n_id`.

A link field may carry a chain filter form: the chain row points at that field, and the form fields belong to the linked class and narrow the dropdown. The chain is linear: one form per field, and a field of the chain form may open a further chain. The chain form stays on the same widget. The link field has to point at a twin of the class whose fields the chain form lists.

- Filter order is independent of column order.
- A scalar field needs no search. `search_id` stays null.
- A field whose dropdown is narrowed by a search stores that search id on the filter field. The reference has no foreign key: the field type selects `twin_search`, `user_search`, or `data_list_option_search`. The search has to exist, and its type has to match the field, before the filter field points at it.
- A table that must offer a filter needs a root filter form. The form is created when the widget does not have one yet.

### Create availability

The table offers creation only when it has at least one active top-level create form. A list that must not create twins has no create form. The absence of a form is the configuration. `modal_face_id` is a navigation link and does not turn creation on.

## 4. Detail form

The detail form is `face_wt011`. It lays out the pointed twin: `target_twin_pointer_id` selects that twin, and a null pointer means the current twin. The layout is a tree: form, columns, sections, rows, fields.

- A column has `order`, `width_weight`, and `adaptive_order`.
- A section has `order` and an optional `label_i18n_id`.
- A row has `order` and `allow_wrap`.
- A field points at a twin class field and has `order`, `width_weight`, and an optional `label_i18n_id`.

Every level of that tree is a variant, so a column, section, row, or field can be limited by a validator rule.

The detail form may show fields that the user does not enter on create: identifiers, computed values, and other values the server maintains. Those fields stay on the detail form and are left out of the create form.

A label on the detail field overrides the class field name on that form only. The same override is not implied for the table or the create form.

## 5. Create form

A create form is a `face_wt001_create_form` row of the table widget. It names the class of the twin being created (`twin_class_id`). One widget may have several top-level forms when the table can create more than one class. Each top-level form has `order`. A null `label_i18n_id` uses the twin class name. The form stays on that widget.

### Fields

The create form contains the values the user supplies to create the twin. Each value is a `face_wt001_create_form_field` row.

Start from the fields of the detail form, then leave out:

- values the server assigns or computes;
- fields that are not part of creation for that screen;
- a field the class does not have.

Include a base field when creation writes it. The display name of a twin is the base name field.

Each create field has:

| Setting | Meaning |
|---|---|
| `order` | Position on the form |
| `mode` | Configured role of the field: `HIDDEN`, `EDITABLE`, `TRANSIENT`, `IMMUTABLE` |
| `force_required` | Makes a class-optional field required on this form. The delivered `required` flag is the class flag or this flag. A class-required field stays required |
| `field_initializer_featurer_id`, `field_initializer_params` | Preset evaluated on the draft twin |
| `label_i18n_id` | Label override; null uses the class field name |

Configured mode:

| Mode | Rendered | Sent on create |
|---|---|---|
| `HIDDEN` | no | the preset, as is |
| `EDITABLE` | input, prefilled with the preset | the value entered by the user |
| `TRANSIENT` | read-only, with the preset | nothing |
| `IMMUTABLE` | read-only, with the preset | the preset, as is |

`EDITABLE` is the mode of a value the user enters. The delivered mode is the configured mode, except when the current user cannot edit the twin class field. That check includes a field that is immutable for every user. In that case the response delivers `TRANSIENT`, whatever was configured: `EDITABLE`, `HIDDEN`, or `IMMUTABLE`. The create API rejects a value sent for such a field, so a preset on it is shown and is not sent. Configured `IMMUTABLE` keeps sending its preset only while the field stays editable for the current user.

### Head

When the class has `headTwinClassId`, create needs `headTwinId`. A missing head fails with `HEAD_TWIN_NOT_SPECIFIED`. The form stores `head_twin_pointer_id` so the face response can resolve that twin. The pointer is set when the page context supplies the head. A null pointer means the form does not resolve a head; `headTwinId` then has to be supplied by the user or by the surrounding screen. In grouped mode the client sends the group twin as the head.

The base head field may be shown on the form so the user can see the head. That field is immutable, so the response delivers it as `TRANSIENT` and the create call does not send it as a field value. The head used for create is `headTwinId`. Showing the head field does not fill `headTwinId`.

### Chain create

A link field on a create form may open a chain create form. The chain row stores `chain_face_wt001_create_form_field_id` and stays on the same widget. The twin created through it becomes the value of that link field. The link field has to point at a twin of the chain form's class. A field of the chain form may open a further chain. The chain is linear: one form per field. The chain graph stays free of cycles.

The chain form is configured like any other create form of its own class: its fields, its required flags, and its head rule.

## 6. Labels

Display text is an i18n id, not a string on the face row.

- Leave the label empty when the class field name, or the class name on a create form, is the right caption.
- Add an override when the surface needs a different caption.
- Insert `i18n` with type `faceElement` and the `domain_id` of the domain, then insert `i18n_translation` for every locale the domain uses.
- Reuse an existing i18n row when the same caption is already defined for that surface. Create a new row when the caption is specific to the face element.

A column label, a grouping label, a filter label, a create-form label, a create-field label, and a detail-field label are independent. Changing one does not change the others.

## 7. Searches

The table search and the searches used by filter dropdowns are configured searches. The widget stores the table search id. The table search runs with the pointed twin and, when configured, the widget context params. A filter field stores the dropdown search id when the field type needs one: a twin link uses `twin_search`, a user field uses `user_search`, a data-list field uses `data_list_option_search`.

The search of the table and the filters of the table work together: the search selects the initial set, the filter narrows it. Adding a filter field does not change the table search.

## 8. Writing the configuration

1. Allocate ids for every new face row, page slot, form, field, pointer rule, and i18n row.
2. Insert `i18n` rows, then `i18n_translation` rows, before the face rows that reference them.
3. Insert the page slot when the widget is new on that screen.
4. Insert the final order, label, mode, required flag, `active = true`, and validator rule. A null rule is the row that every twin sees. A later correction pass is not part of the first configuration.
5. Shift existing orders only when the new row must occupy a position already taken. Keep the relative order of the rows that move.
6. Keep the script failing when a required face, class, field, search, or pointer is absent.
7. After the write, read `GET /private/face/wt001/{faceId}/v1` with the `twinId` of the screen. `twinId` is required on that endpoint, and on `GET /private/face/wt011/{faceId}/v1`. The response is the whole rendered config — the columns, filters, groupings, and create forms need no show mode. Check the rendered columns, filters, groupings, and create forms: field, order, label, required flag, and effective mode. Check the same face again with a twin that should hide a ruled row, when the configuration uses variants.

Domain face configuration is applied as a data migration of that domain. The platform migration set owns schema and shared face behaviour; it does not own the screens of one domain.

## 9. Checklist

- [ ] The widget is placed on the page slot, and on the tab when the page is `PG002`
- [ ] The table class, search, target pointer, and context match the twins the screen lists
- [ ] Columns point at existing fields and have an explicit order
- [ ] Grouping contains only groupable fields, with order and `by_default` set
- [ ] Filters sit on a root filter form; a link dropdown that needs narrowing has a chain filter form on the same widget, fields of the linked class, and an existing search of the matching type
- [ ] The detail form remains the layout of the pointed twin, with the field placed on its row
- [ ] A create form exists only when the table creates twins, and it targets a concrete class
- [ ] Create fields are values the user supplies; computed and server-assigned fields are omitted
- [ ] Required flags and configured modes match what create must accept, and the delivered mode is checked for a user who can edit the field
- [ ] A class with a head sends `headTwinId`; the form pointer is set when the form resolves that head; a shown head field is delivered as `TRANSIENT`
- [ ] A chain create form stays on the same widget, matches the link class, and fills the link field that opened it
- [ ] Labels are `faceElement` i18n ids of the domain, with translations for the locales in use
- [ ] Rows that every twin must see have a null validator rule; ruled rows were checked with a matching `twinId`
- [ ] The face response for that required `twinId` shows the configured columns, filters, groupings, and forms
