-- TWINS-941: base twin fields get their own dedicated sorters, so TwinSearchService.createSortSpecification
-- can delegate every sort (base and dynamic alike) to the TwinSorter featurer configured on the field row.
-- Display behavior is preserved: the user sorter orders by user.name via the to-one join, the
-- status/class/flavor sorters order by the translated name in the requester locale — the same order
-- the removed service-side basic-field switch produced. TwinSorterTwinField (4107) keeps the plain
-- column fields (name, description, externalId, createdAt, id, sortOrder).

insert into featurer (id, featurer_type_id, class, name, description, deprecated)
values (1359, 13, 'org.twins.core.featurer.fieldtyper.FieldTyperBaseFlavorField', 'BaseFlavor', 'Field typer for base flavor twin field', false)
on conflict do nothing;

insert into featurer (id, featurer_type_id, class, name, description, deprecated)
values (4108, 41, 'org.twins.core.featurer.twin.sorter.TwinSorterBaseUserField', 'Twin Sorter Base User Field', 'Sort twins by the related user name (owner / assignee / creator base fields)', false)
on conflict do nothing;

insert into featurer (id, featurer_type_id, class, name, description, deprecated)
values (4109, 41, 'org.twins.core.featurer.twin.sorter.TwinSorterBaseStatusField', 'Twin Sorter Base Status Field', 'Sort twins by the translated status name (base status field)', false)
on conflict do nothing;

insert into featurer (id, featurer_type_id, class, name, description, deprecated)
values (4110, 41, 'org.twins.core.featurer.twin.sorter.TwinSorterBaseTwinClassField', 'Twin Sorter Base Twin Class Field', 'Sort twins by the translated twin class name (base twin class field)', false)
on conflict do nothing;

insert into featurer (id, featurer_type_id, class, name, description, deprecated)
values (4111, 41, 'org.twins.core.featurer.twin.sorter.TwinSorterBaseFlavorField', 'Twin Sorter Base Flavor Field', 'Sort twins by the translated flavor option name (base flavor field)', false)
on conflict do nothing;

-- base user fields (owner, assignee, creator): 4107 (column) -> 4108 (user name)
update twin_class_field
set twin_sorter_featurer_id = 4108
where id in ('00000000-0000-0000-0011-000000000006', -- owner
             '00000000-0000-0000-0011-000000000007', -- assignee
             '00000000-0000-0000-0011-000000000008') -- creator
  and twin_sorter_featurer_id = 4107;

-- base status field: 4107 (column) -> 4109 (translated status name)
update twin_class_field
set twin_sorter_featurer_id = 4109
where id = '00000000-0000-0000-0011-000000000010'
  and twin_sorter_featurer_id = 4107;

-- base twin class field: 4107 (column) -> 4110 (translated class name)
update twin_class_field
set twin_sorter_featurer_id = 4110
where id = '00000000-0000-0000-0011-000000000013'
  and twin_sorter_featurer_id = 4107;

-- base flavor field: 4101 (stub) -> 4111 (translated option name)
update twin_class_field
set twin_sorter_featurer_id = 4111
where id = '00000000-0000-0000-0011-000000000017'
  and twin_sorter_featurer_id = 4101;

-- base flavor field typer fix: it was wired to BaseHead (1323) which reads twin.head_twin_id —
-- the wrong source for flavor_data_list_option_id; the dedicated BaseFlavor typer (1359) owns it now
update twin_class_field
set field_typer_featurer_id = 1359
where id = '00000000-0000-0000-0011-000000000017'
  and field_typer_featurer_id = 1323;
