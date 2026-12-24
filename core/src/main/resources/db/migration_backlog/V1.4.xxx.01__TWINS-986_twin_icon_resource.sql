-- twin.icon_resource_id: optional per-twin icon resource overriding the twin class icon.
-- When the column is empty, the twin DTO resolves the icon from the twin class
-- (icon_light_resource_id first, then icon_dark_resource_id).

alter table twin
    add column if not exists icon_resource_id uuid
        constraint twin_icon_resource_id_fk
            references resource (id)
                on update cascade
                on delete set null;

create index if not exists idx_twin_icon_resource_id on twin(icon_resource_id);
