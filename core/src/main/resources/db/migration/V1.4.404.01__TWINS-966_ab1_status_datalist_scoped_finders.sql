-- Scoped finders for configured status / data-list-option searches (WT001 filter dropdowns).

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6102, 61, '', 'By class id (given)', 'Scope twin status search by given twin class ids', false)
on conflict (id) do update set name = excluded.name,
                               description = excluded.description,
                               deprecated = excluded.deprecated;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (5104, 51, '', 'By data list id (given)', 'Scope data list option search by given data list ids', false)
on conflict (id) do update set name = excluded.name,
                               description = excluded.description,
                               deprecated = excluded.deprecated;
